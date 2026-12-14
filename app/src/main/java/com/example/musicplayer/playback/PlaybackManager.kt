package com.example.musicplayer.playback

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.musicplayer.data.download.TrackDownloadManager
import com.example.musicplayer.data.local.dao.DownloadedTrackDao
import com.example.musicplayer.data.remote.NetworkConnectivity
import com.example.musicplayer.data.repository.HistoryRepository
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.PlaybackSourceMode
import com.example.musicplayer.domain.model.PlaybackState
import com.example.musicplayer.domain.model.RepeatMode
import com.example.musicplayer.domain.model.SleepTimerMode
import com.example.musicplayer.domain.model.SpotifyDevice
import com.example.musicplayer.domain.model.SpotifyPlaybackContext
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.repository.SettingsRepository
import com.example.musicplayer.utils.AppLogger
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Unified Media3 playback controller handling BOTH online HTTPS streaming and offline playback
 * of downloaded internal-storage files via [TrackSourceResolver].
 */
class PlaybackManager(
    private val context: Context,
    private val historyRepository: HistoryRepository,
    private val settingsRepository: SettingsRepository,
    private val downloadedTrackDao: DownloadedTrackDao,
    private val downloadManager: TrackDownloadManager,
    private val sourceResolver: TrackSourceResolver,
    private val networkConnectivity: NetworkConnectivity,
    private val sleepTimerController: SleepTimerController = SleepTimerController(),
    private val spotifyConnectController: SpotifyConnectController? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val queueManager = PlaybackQueueManager()
    private val sessionTracker = ListeningSessionTracker()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var positionTickerJob: Job? = null
    private var spotifySyncJob: Job? = null
    private var isSpotifyRemoteActive = false
    private var spotifyCommandGuardUntilMs: Long = 0L
    private val playedHistoryStack = ArrayDeque<Track>()
    private var lastSavedPositionMs: Long = -1L
    private var hasAttemptedRestore = false

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _playbackMessage = MutableStateFlow<String?>(null)
    val playbackMessage: StateFlow<String?> = _playbackMessage.asStateFlow()

    private val _pendingRestoreSession = MutableStateFlow<RestoredSession?>(null)
    val pendingRestoreSession: StateFlow<RestoredSession?> = _pendingRestoreSession.asStateFlow()

    private val _availableDevices = MutableStateFlow<List<SpotifyDevice>>(emptyList())
    val availableDevices: StateFlow<List<SpotifyDevice>> = _availableDevices.asStateFlow()

    private val _isLoadingDevices = MutableStateFlow(false)
    val isLoadingDevices: StateFlow<Boolean> = _isLoadingDevices.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val pos = controller?.currentPosition?.coerceAtLeast(0L) ?: _playbackState.value.positionMs
            sessionTracker.onPlayingChanged(isPlaying, pos)
            _playbackState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                startPositionTicker()
            } else {
                stopPositionTicker()
                persistCurrentPosition()
                commitSessionIfEligible(sessionTracker.flushIfEligible(wasCompletedNaturally = false))
            }
        }

        override fun onPlaybackStateChanged(state: Int) {
            val activeController = controller ?: return
            val duration = activeController.duration.takeIf { it > 0L }
                ?: queueManager.currentTrack?.durationMs
                ?: 0L
            val position = activeController.currentPosition.coerceAtLeast(0L)
            val isBuffering = state == Player.STATE_BUFFERING

            _playbackState.update { current ->
                current.copy(
                    durationMs = duration,
                    positionMs = position,
                    isPlaying = activeController.isPlaying,
                    isBuffering = isBuffering
                )
            }

            if (state == Player.STATE_ENDED) {
                handleTrackCompleted()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val activeController = controller ?: return
            val transitionedId = mediaItem?.mediaId ?: return
            val idx = queueManager.queue.indexOfFirst { it.id == transitionedId }
            if (idx >= 0 && idx != queueManager.currentIndex) {
                queueManager.jumpTo(idx)
                syncStateFromQueue(
                    positionMs = activeController.currentPosition.coerceAtLeast(0L),
                    isPlaying = activeController.isPlaying,
                    isBuffering = activeController.playbackState == Player.STATE_BUFFERING,
                    sourceMode = _playbackState.value.sourceMode
                )
                queueManager.currentTrack?.let { startTrackingTrack(it, activeController.currentPosition.coerceAtLeast(0L)) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val friendly = translatePlaybackError(error)
            _playbackMessage.value = friendly
            _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
            stopPositionTicker()
        }
    }

    init {
        connectToService()
        observeInitialPreferences()
        attachSleepTimer()
    }

    private fun attachSleepTimer() {
        sleepTimerController.setOnTimerExpiredListener {
            scope.launch {
                stopPlaybackForSleepTimer()
            }
        }
        scope.launch {
            sleepTimerController.restorePersistedState()
        }
        scope.launch {
            sleepTimerController.state.collect { timerState ->
                _playbackState.update { current ->
                    current.copy(
                        sleepTimerState = timerState,
                        sleepTimerRemainingMs = if (timerState.mode == SleepTimerMode.COUNTDOWN) {
                            timerState.remainingMs
                        } else {
                            null
                        }
                    )
                }
            }
        }
    }

    fun startSleepTimerMinutes(minutes: Int): Boolean {
        val started = sleepTimerController.startCountdownMinutes(minutes)
        if (started) {
            _playbackMessage.value = "Таймер сна установлен на $minutes мин."
        }
        return started
    }

    fun setSleepTimerEndOfTrack() {
        sleepTimerController.setStopAfterCurrentTrack()
        _playbackMessage.value = "Таймер сна: остановка после текущего трека."
    }

    fun cancelSleepTimer() {
        sleepTimerController.cancel()
        _playbackMessage.value = "Таймер сна отменён."
    }

    fun onAppForegrounded() {
        sleepTimerController.evaluateNow()
        if (spotifyConnectController != null) {
            refreshSpotifyDevices()
            syncLiveSpotifyPlaybackState()
        }
    }

    /**
     * Pulls the current Spotify Connect playback state (even if playback started externally in Spotify)
     * so MiniPlayer, Now Playing, Device Indicator, and Live Lyrics stay synchronized.
     */
    fun syncLiveSpotifyPlaybackState() {
        val spotifyController = spotifyConnectController ?: return
        scope.launch {
            val live = spotifyController.fetchLiveStatus() ?: return@launch
            val liveTrack = live.currentTrack
            if (liveTrack != null) {
                val existingIdx = queueManager.queue.indexOfFirst { it.id == liveTrack.id }
                if (existingIdx >= 0) {
                    queueManager.jumpTo(existingIdx)
                } else if (queueManager.queue.isEmpty() || isSpotifyRemoteActive) {
                    queueManager.setQueue(listOf(liveTrack), 0)
                }
                isSpotifyRemoteActive = true
                _playbackState.update { state ->
                    state.copy(
                        currentTrack = queueManager.currentTrack ?: liveTrack,
                        queue = queueManager.queue.ifEmpty { listOf(liveTrack) },
                        currentIndex = queueManager.currentIndex.coerceAtLeast(0),
                        isPlaying = live.isPlaying,
                        isBuffering = false,
                        sourceMode = PlaybackSourceMode.ONLINE,
                        positionMs = live.positionMs,
                        durationMs = live.durationMs.takeIf { it > 0L } ?: liveTrack.durationMs,
                        activeDevice = live.activeDevice ?: state.activeDevice,
                        playbackContext = live.context ?: state.playbackContext
                    )
                }
                if (live.isPlaying) {
                    startSpotifySyncTicker()
                }
            } else if (live.activeDevice != null) {
                _playbackState.update { it.copy(activeDevice = live.activeDevice) }
            }
        }
    }

    fun refreshSpotifyDevices() {
        val spotifyController = spotifyConnectController ?: return
        scope.launch {
            _isLoadingDevices.value = true
            val devices = spotifyController.fetchDevices()
            _availableDevices.value = devices
            val active = devices.firstOrNull { it.isActive }
            if (active != null) {
                _playbackState.update { it.copy(activeDevice = active) }
            }
            _isLoadingDevices.value = false
        }
    }

    fun selectSpotifyDevice(deviceId: String) {
        val spotifyController = spotifyConnectController ?: return
        scope.launch {
            val target = _availableDevices.value.firstOrNull { it.id == deviceId }
            val ok = spotifyController.transferPlayback(deviceId, play = true)
            if (ok) {
                val updatedDevices = _availableDevices.value.map {
                    it.copy(isActive = it.id == deviceId)
                }
                _availableDevices.value = updatedDevices
                _playbackState.update { state ->
                    state.copy(activeDevice = updatedDevices.firstOrNull { it.isActive } ?: target)
                }
                _playbackMessage.value = "Воспроизведение переключено на: ${target?.name ?: "Spotify"}"
                delay(400L)
                refreshSpotifyDevices()
            } else {
                _playbackMessage.value = "Не удалось переключить устройство. Убедитесь, что Spotify открыт на выбранном устройстве."
            }
        }
    }

    fun playSpotifyContextUri(uri: String, contextTitle: String, contextType: String) {
        val spotifyController = spotifyConnectController ?: return
        if (!networkConnectivity.isOnlineNow()) {
            _playbackMessage.value = "Требуется подключение к интернету."
            return
        }
        controller?.pause()
        stopPositionTicker()
        isSpotifyRemoteActive = true
        _playbackState.update {
            it.copy(
                isBuffering = true,
                sourceMode = PlaybackSourceMode.ONLINE,
                playbackContext = SpotifyPlaybackContext(type = contextType, title = contextTitle, uri = uri)
            )
        }
        scope.launch {
            when (val res = spotifyController.playContextUri(uri, deviceId = _playbackState.value.activeDevice?.id)) {
                is SpotifyPlayCommandResult.Playing -> {
                    _playbackState.update { it.copy(isPlaying = true, isBuffering = false) }
                    startSpotifySyncTicker()
                    refreshSpotifyDevices()
                }
                is SpotifyPlayCommandResult.NoActiveDevice -> {
                    _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                    openSpotifyFallbackUri(res.spotifyUri)
                }
                is SpotifyPlayCommandResult.Error -> {
                    _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                    _playbackMessage.value = res.userMessage
                }
            }
        }
    }

    private fun openSpotifyFallbackUri(spotifyUri: String) {
        val opened = runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(spotifyUri)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        _playbackMessage.value = if (opened) {
            "Открываем Spotify на устройстве. После запуска вернитесь в PulseWave для управления и субтитров."
        } else {
            "Откройте приложение Spotify на телефоне или ПК, чтобы активировать воспроизведение."
        }
    }

    fun stopPlaybackForSleepTimer() {
        stopPositionTicker()
        stopSpotifySyncTicker()
        commitSessionIfEligible(sessionTracker.finishCurrentSession(wasCompletedNaturally = false))
        persistCurrentPosition()
        if (isSpotifyRemoteActive) {
            scope.launch { spotifyConnectController?.pause() }
        }
        val activeController = controller
        if (activeController != null) {
            activeController.pause()
        } else {
            MusicService.pauseActivePlayerIfRunning()
        }
        _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
        _playbackMessage.value = "Таймер сна: воспроизведение остановлено."
    }

    private fun connectToService() {
        val sessionToken = SessionToken(context, ComponentName(context, MusicService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val mediaController = future.get()
                    controller = mediaController
                    mediaController.addListener(playerListener)
                    mediaController.volume = _playbackState.value.volume
                    applyMedia3Modes(mediaController)
                }.onFailure {
                    _playbackMessage.value = "Не удалось подключиться к сервису воспроизведения."
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun observeInitialPreferences() {
        scope.launch {
            val prefs = settingsRepository.settings.first()
            queueManager.setShuffle(prefs.shuffleEnabled)
            queueManager.setRepeatMode(prefs.repeatMode)
            _playbackState.update {
                it.copy(
                    isShuffleEnabled = prefs.shuffleEnabled,
                    repeatMode = prefs.repeatMode,
                    volume = prefs.playerVolume.coerceIn(0f, 1f),
                    isSmartNextEnabled = prefs.smartNextEnabled
                )
            }
            controller?.let {
                it.volume = prefs.playerVolume.coerceIn(0f, 1f)
                applyMedia3Modes(it)
            }
        }
    }

    /**
     * Safely restores the last saved playback session (downloaded or cached online track)
     * paused at the saved timestamp without unexpected loud autoplay.
     */
    fun checkAndOfferSessionRestore(availableTracks: List<Track>) {
        if (hasAttemptedRestore || availableTracks.isEmpty() || queueManager.currentTrack != null) return
        hasAttemptedRestore = true
        scope.launch {
            val settings = settingsRepository.settings.first()
            val restored = PlaybackSessionRestorer.resolve(settings, availableTracks) ?: return@launch
            val resolved = resolveTrackWithCleanup(restored.track)
            val mode = when (resolved) {
                is ResolvedPlaybackSource.LocalOffline -> PlaybackSourceMode.OFFLINE
                is ResolvedPlaybackSource.OnlineStream -> PlaybackSourceMode.ONLINE
                else -> return@launch
            }

            queueManager.setShuffle(restored.shuffleEnabled)
            queueManager.setRepeatMode(restored.repeatMode)
            queueManager.setQueue(restored.queue, restored.startIndex)
            _pendingRestoreSession.value = restored

            _playbackState.update {
                it.copy(
                    currentTrack = restored.track,
                    queue = queueManager.queue,
                    currentIndex = queueManager.currentIndex,
                    isPlaying = false,
                    isBuffering = false,
                    sourceMode = mode,
                    positionMs = restored.positionMs,
                    durationMs = restored.track.durationMs,
                    isShuffleEnabled = restored.shuffleEnabled,
                    repeatMode = restored.repeatMode,
                    volume = restored.volume
                )
            }

            prepareResolvedSource(
                resolved = resolved,
                startPositionMs = restored.positionMs,
                playImmediately = false
            )
        }
    }

    fun resumeRestoredSession() {
        val session = _pendingRestoreSession.value ?: return
        _pendingRestoreSession.value = null
        scope.launch {
            val resolved = resolveTrackWithCleanup(session.track)
            when (resolved) {
                is ResolvedPlaybackSource.LocalOffline,
                is ResolvedPlaybackSource.OnlineStream -> {
                    prepareResolvedSource(resolved, session.positionMs, playImmediately = true)
                }
                is ResolvedPlaybackSource.UnavailableOffline -> {
                    _playbackMessage.value = resolved.userMessage
                }
                is ResolvedPlaybackSource.UnavailableError -> {
                    _playbackMessage.value = resolved.userMessage
                }
                is ResolvedPlaybackSource.DemoNotPlayable -> {
                    _playbackMessage.value = resolved.userMessage
                }
            }
        }
    }

    fun dismissRestorePrompt() {
        _pendingRestoreSession.value = null
    }

    fun playTrack(track: Track, requestedQueue: List<Track>) {
        _pendingRestoreSession.value = null
        recordHistoryBeforeSwitchingTo(track)

        // If the track is downloaded locally and we are offline, play the verified local file via Media3!
        val preferLocalOffline = track.isDownloadedLocally && !networkConnectivity.isOnlineNow()

        // Route Spotify tracks through official Spotify Connect controller when online
        if (!preferLocalOffline && track.sourceProvider == MusicSourceProvider.SPOTIFY && spotifyConnectController != null) {
            playSpotifyTrack(track, requestedQueue)
            return
        }

        // Switching back to Media3 ExoPlayer -> pause Spotify Connect if it was active
        if (isSpotifyRemoteActive) {
            isSpotifyRemoteActive = false
            stopSpotifySyncTicker()
            scope.launch { spotifyConnectController?.pause() }
        }

        scope.launch {
            val resolved = resolveTrackWithCleanup(track)
            when (resolved) {
                is ResolvedPlaybackSource.DemoNotPlayable -> {
                    val demoQueue = if (requestedQueue.any { it.id == track.id }) requestedQueue else listOf(track) + requestedQueue
                    val idx = demoQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                    controller?.pause()
                    queueManager.setQueue(demoQueue, idx)
                    syncStateFromQueue(0L, isPlaying = false, isBuffering = false, sourceMode = PlaybackSourceMode.UNAVAILABLE)
                    _playbackMessage.value = resolved.userMessage
                }

                is ResolvedPlaybackSource.UnavailableOffline -> {
                    _playbackMessage.value = resolved.userMessage
                }

                is ResolvedPlaybackSource.UnavailableError -> {
                    _playbackMessage.value = resolved.userMessage
                }

                is ResolvedPlaybackSource.LocalOffline,
                is ResolvedPlaybackSource.OnlineStream -> {
                    val playableQueue = requestedQueue.filter { !it.isDemo && it.hasPlayableMedia }
                        .ifEmpty { listOf(track) }
                    val effectiveQueue = if (playableQueue.any { it.id == track.id }) playableQueue else listOf(track) + playableQueue
                    val startIndex = effectiveQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)

                    queueManager.setQueue(effectiveQueue, startIndex)
                    val mode = if (resolved is ResolvedPlaybackSource.LocalOffline) {
                        PlaybackSourceMode.OFFLINE
                    } else {
                        PlaybackSourceMode.ONLINE
                    }
                    syncStateFromQueue(
                        positionMs = 0L,
                        isPlaying = false,
                        isBuffering = mode == PlaybackSourceMode.ONLINE,
                        sourceMode = mode
                    )
                    prepareResolvedSource(resolved, startPositionMs = 0L, playImmediately = true)
                    startTrackingTrack(track, 0L)
                    settingsRepository.saveLastPlayback(track.id, 0L)
                }
            }
        }
    }

    fun playTrackList(tracks: List<Track>, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        if (shuffle) {
            queueManager.setShuffle(true)
            persistModes()
        }
        val startTrack = if (shuffle) tracks.random() else tracks.first()
        playTrack(startTrack, tracks)
    }

    fun togglePlayPause() {
        val current = queueManager.currentTrack ?: return
        _pendingRestoreSession.value = null

        if (isSpotifyRemoteActive && current.sourceProvider == MusicSourceProvider.SPOTIFY && spotifyConnectController != null) {
            val currentlyPlaying = _playbackState.value.isPlaying
            scope.launch {
                val ok = if (currentlyPlaying) {
                    spotifyConnectController.pause()
                } else {
                    spotifyConnectController.resume()
                }
                if (ok) {
                    val nowPlaying = !currentlyPlaying
                    sessionTracker.onPlayingChanged(nowPlaying, _playbackState.value.positionMs)
                    _playbackState.update { it.copy(isPlaying = nowPlaying, isBuffering = false) }
                    if (nowPlaying) startSpotifySyncTicker() else stopSpotifySyncTicker()
                } else {
                    playSpotifyTrack(current, queueManager.queue)
                }
            }
            return
        }

        val activeController = controller
        if (activeController == null) {
            _playbackMessage.value = "Инициализация аудиоплеера… Повторите нажатие через секунду."
            return
        }

        if (activeController.isPlaying) {
            activeController.pause()
            persistCurrentPosition()
            return
        }

        scope.launch {
            val resolved = resolveTrackWithCleanup(current)
            when (resolved) {
                is ResolvedPlaybackSource.DemoNotPlayable -> {
                    _playbackMessage.value = resolved.userMessage
                    _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                }

                is ResolvedPlaybackSource.UnavailableOffline -> {
                    _playbackMessage.value = resolved.userMessage
                    _playbackState.update { it.copy(isPlaying = false, isBuffering = false, sourceMode = PlaybackSourceMode.UNAVAILABLE) }
                }

                is ResolvedPlaybackSource.UnavailableError -> {
                    _playbackMessage.value = resolved.userMessage
                    _playbackState.update { it.copy(isPlaying = false, isBuffering = false, sourceMode = PlaybackSourceMode.UNAVAILABLE) }
                }

                is ResolvedPlaybackSource.LocalOffline,
                is ResolvedPlaybackSource.OnlineStream -> {
                    val targetMode = if (resolved is ResolvedPlaybackSource.LocalOffline) {
                        PlaybackSourceMode.OFFLINE
                    } else {
                        PlaybackSourceMode.ONLINE
                    }
                    val currentMediaId = activeController.currentMediaItem?.mediaId
                    val switchedToOffline = targetMode == PlaybackSourceMode.OFFLINE &&
                        _playbackState.value.sourceMode == PlaybackSourceMode.ONLINE

                    if (currentMediaId != current.id || switchedToOffline) {
                        prepareResolvedSource(
                            resolved = resolved,
                            startPositionMs = _playbackState.value.positionMs,
                            playImmediately = true
                        )
                    } else {
                        if (activeController.playbackState == Player.STATE_ENDED) {
                            activeController.seekTo(0L)
                        }
                        activeController.play()
                    }
                }
            }
        }
    }

    fun nextTrack(userInitiated: Boolean = true) {
        val currentBefore = queueManager.currentTrack
        // If controlling an external/context Spotify session with <= 1 track in local queue, skip natively on Spotify!
        if (isSpotifyRemoteActive && spotifyConnectController != null && queueManager.queue.size <= 1) {
            if (currentBefore != null) recordHistoryBeforeSwitchingTo(null, explicitCurrent = currentBefore)
            triggerRemoteSpotifySkip(forward = true)
            return
        }

        val next = queueManager.moveToNext(userInitiated = userInitiated)
        if (next == null) {
            if (isSpotifyRemoteActive && spotifyConnectController != null && userInitiated) {
                triggerRemoteSpotifySkip(forward = true)
                return
            }
            commitSessionIfEligible(sessionTracker.finishCurrentSession(wasCompletedNaturally = !userInitiated))
            if (isSpotifyRemoteActive) {
                stopSpotifySyncTicker()
                scope.launch { spotifyConnectController?.pause() }
            }
            controller?.pause()
            _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
            return
        }

        if (currentBefore != null && currentBefore.id != next.id) {
            recordHistoryBeforeSwitchingTo(next, explicitCurrent = currentBefore)
        }

        val preferLocalOffline = next.isDownloadedLocally && !networkConnectivity.isOnlineNow()
        if (!preferLocalOffline && next.sourceProvider == MusicSourceProvider.SPOTIFY && spotifyConnectController != null) {
            playSpotifyTrack(next, queueManager.queue)
            return
        }

        if (isSpotifyRemoteActive) {
            isSpotifyRemoteActive = false
            stopSpotifySyncTicker()
            scope.launch { spotifyConnectController?.pause() }
        }

        scope.launch {
            val resolved = resolveTrackWithCleanup(next)
            when (resolved) {
                is ResolvedPlaybackSource.LocalOffline,
                is ResolvedPlaybackSource.OnlineStream -> {
                    val mode = if (resolved is ResolvedPlaybackSource.LocalOffline) {
                        PlaybackSourceMode.OFFLINE
                    } else {
                        PlaybackSourceMode.ONLINE
                    }
                    syncStateFromQueue(0L, isPlaying = false, isBuffering = mode == PlaybackSourceMode.ONLINE, sourceMode = mode)
                    prepareResolvedSource(resolved, startPositionMs = 0L, playImmediately = true)
                    startTrackingTrack(next, 0L)
                    settingsRepository.saveLastPlayback(next.id, 0L)
                }

                is ResolvedPlaybackSource.UnavailableOffline -> {
                    controller?.pause()
                    syncStateFromQueue(0L, isPlaying = false, isBuffering = false, sourceMode = PlaybackSourceMode.UNAVAILABLE)
                    _playbackMessage.value = resolved.userMessage
                }

                is ResolvedPlaybackSource.DemoNotPlayable -> {
                    controller?.pause()
                    syncStateFromQueue(0L, isPlaying = false, isBuffering = false, sourceMode = PlaybackSourceMode.UNAVAILABLE)
                    _playbackMessage.value = resolved.userMessage
                }

                is ResolvedPlaybackSource.UnavailableError -> {
                    controller?.pause()
                    syncStateFromQueue(0L, isPlaying = false, isBuffering = false, sourceMode = PlaybackSourceMode.UNAVAILABLE)
                    _playbackMessage.value = resolved.userMessage
                }
            }
        }
    }

    fun previousTrack() {
        val currentBefore = queueManager.currentTrack

        // 1. If controlling a Spotify context / synced external session with <= 1 track in local queue,
        //    use history if we have a prior song or invoke Spotify Connect's native Skip Previous endpoint!
        if (isSpotifyRemoteActive && spotifyConnectController != null && queueManager.queue.size <= 1) {
            val fromHistory = popDistinctFromHistory(currentBefore?.id)
            if (fromHistory != null) {
                val combinedQueue = buildList {
                    add(fromHistory)
                    if (currentBefore != null && currentBefore.id != fromHistory.id) add(currentBefore)
                }
                playSpotifyTrack(fromHistory, combinedQueue)
            } else {
                triggerRemoteSpotifySkip(forward = false)
            }
            return
        }

        // 2. Resolve the actual previous track immediately on 1 tap (no frustrating restart loop!).
        val targetTrack: Track? = when (val result = queueManager.moveToPrevious(currentPositionMs = 0L)) {
            is PlaybackQueueManager.PreviousResult.Empty -> {
                popDistinctFromHistory(currentBefore?.id)
            }
            is PlaybackQueueManager.PreviousResult.RestartCurrent -> {
                popDistinctFromHistory(currentBefore?.id) ?: result.track
            }
            is PlaybackQueueManager.PreviousResult.MovedTo -> {
                if (currentBefore != null && result.track.id == currentBefore.id) {
                    // Already at index 0 with RepeatMode.OFF -> check played history first, else wrap to end of queue!
                    val fromHistory = popDistinctFromHistory(currentBefore.id)
                    if (fromHistory != null) {
                        val existingIdx = queueManager.queue.indexOfFirst { it.id == fromHistory.id }
                        if (existingIdx >= 0) {
                            queueManager.jumpTo(existingIdx)
                        } else {
                            val updatedQueue = listOf(fromHistory) + queueManager.queue
                            queueManager.setQueue(updatedQueue, 0)
                        }
                        fromHistory
                    } else if (queueManager.queue.size > 1) {
                        queueManager.jumpTo(queueManager.queue.lastIndex)
                    } else {
                        null
                    }
                } else {
                    result.track
                }
            }
        }

        // 3. Only if literally no other track exists anywhere, cleanly restart the current track from 0:00
        if (targetTrack == null || (currentBefore != null && targetTrack.id == currentBefore.id && queueManager.queue.size <= 1)) {
            if (currentBefore != null) {
                seekTo(0L)
                if (!currentBefore.isDemo) {
                    if (isSpotifyRemoteActive && currentBefore.sourceProvider == MusicSourceProvider.SPOTIFY) {
                        scope.launch { spotifyConnectController?.resume() }
                    } else {
                        controller?.play()
                    }
                }
            }
            return
        }

        val preferLocalOffline = targetTrack.isDownloadedLocally && !networkConnectivity.isOnlineNow()
        if (!preferLocalOffline && targetTrack.sourceProvider == MusicSourceProvider.SPOTIFY && spotifyConnectController != null) {
            playSpotifyTrack(targetTrack, queueManager.queue)
            return
        }
        if (isSpotifyRemoteActive) {
            isSpotifyRemoteActive = false
            stopSpotifySyncTicker()
            scope.launch { spotifyConnectController?.pause() }
        }
        scope.launch {
            val resolved = resolveTrackWithCleanup(targetTrack)
            when (resolved) {
                is ResolvedPlaybackSource.LocalOffline,
                is ResolvedPlaybackSource.OnlineStream -> {
                    val mode = if (resolved is ResolvedPlaybackSource.LocalOffline) {
                        PlaybackSourceMode.OFFLINE
                    } else {
                        PlaybackSourceMode.ONLINE
                    }
                    syncStateFromQueue(0L, isPlaying = false, isBuffering = mode == PlaybackSourceMode.ONLINE, sourceMode = mode)
                    prepareResolvedSource(resolved, startPositionMs = 0L, playImmediately = true)
                    startTrackingTrack(targetTrack, 0L)
                    settingsRepository.saveLastPlayback(targetTrack.id, 0L)
                }
                is ResolvedPlaybackSource.UnavailableOffline -> {
                    controller?.pause()
                    _playbackMessage.value = resolved.userMessage
                }
                is ResolvedPlaybackSource.DemoNotPlayable -> {
                    controller?.pause()
                    _playbackMessage.value = resolved.userMessage
                }
                is ResolvedPlaybackSource.UnavailableError -> {
                    controller?.pause()
                    _playbackMessage.value = resolved.userMessage
                }
            }
        }
    }

    private fun recordHistoryBeforeSwitchingTo(nextTrack: Track?, explicitCurrent: Track? = queueManager.currentTrack) {
        val current = explicitCurrent ?: return
        if (nextTrack != null && current.id == nextTrack.id) return
        if (playedHistoryStack.lastOrNull()?.id != current.id) {
            playedHistoryStack.addLast(current)
            while (playedHistoryStack.size > 50) {
                playedHistoryStack.removeFirst()
            }
        }
    }

    private fun popDistinctFromHistory(excludeTrackId: String?): Track? {
        while (playedHistoryStack.isNotEmpty()) {
            val candidate = playedHistoryStack.removeLast()
            if (candidate.id != excludeTrackId) return candidate
        }
        return null
    }

    private fun triggerRemoteSpotifySkip(forward: Boolean) {
        val spotifyController = spotifyConnectController ?: return
        val posBeforeSkip = _playbackState.value.positionMs
        stopSpotifySyncTicker()
        spotifyCommandGuardUntilMs = System.currentTimeMillis() + 1_600L
        _playbackState.update { it.copy(isBuffering = true, positionMs = 0L) }
        scope.launch {
            val ok = if (forward) {
                spotifyController.skipNext()
            } else {
                // On Spotify remote, calling previous twice if progress > 3s guarantees moving to the prior track
                val first = spotifyController.skipPrevious()
                if (first && posBeforeSkip > 3_000L) {
                    delay(180L)
                    spotifyController.skipPrevious()
                } else {
                    first
                }
            }
            if (ok) {
                delay(450L)
                spotifyCommandGuardUntilMs = 0L
                syncLiveSpotifyPlaybackState()
            } else {
                spotifyCommandGuardUntilMs = 0L
                _playbackState.update { it.copy(isBuffering = false) }
                _playbackMessage.value = "Не удалось переключить трек в Spotify. Проверьте активное устройство."
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val track = queueManager.currentTrack ?: return
        if (track.isDemo) return
        val clamped = positionMs.coerceIn(0L, _playbackState.value.durationMs.coerceAtLeast(track.durationMs))
        sessionTracker.onSeek(clamped)
        if (isSpotifyRemoteActive && track.sourceProvider == MusicSourceProvider.SPOTIFY) {
            spotifyCommandGuardUntilMs = System.currentTimeMillis() + 1_500L
            _playbackState.update { it.copy(positionMs = clamped) }
            scope.launch { spotifyConnectController?.seekTo(clamped) }
            return
        }
        controller?.seekTo(clamped)
        _playbackState.update { it.copy(positionMs = clamped) }
        scope.launch { settingsRepository.saveLastPlayback(track.id, clamped) }
    }

    fun toggleShuffle() {
        val enabled = queueManager.toggleShuffle()
        _playbackState.update { it.copy(isShuffleEnabled = enabled) }
        controller?.let { applyMedia3Modes(it) }
        if (isSpotifyRemoteActive) {
            scope.launch { spotifyConnectController?.setShuffle(enabled) }
        }
        persistModes()
    }

    fun cycleRepeatMode() {
        val mode = queueManager.cycleRepeatMode()
        _playbackState.update { it.copy(repeatMode = mode) }
        controller?.let { applyMedia3Modes(it) }
        if (isSpotifyRemoteActive) {
            scope.launch { spotifyConnectController?.setRepeatMode(mode) }
        }
        persistModes()
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        controller?.volume = clamped
        _playbackState.update { it.copy(volume = clamped) }
        if (isSpotifyRemoteActive) {
            scope.launch { spotifyConnectController?.setVolume(clamped) }
        }
        persistModes()
    }

    fun addToQueue(track: Track) {
        if (track.isDemo || !track.hasPlayableMedia) {
            _playbackMessage.value = "Эта композиция недоступна для добавления в очередь воспроизведения."
            return
        }
        queueManager.addToQueue(track)
        syncStateFromQueue(
            positionMs = _playbackState.value.positionMs,
            isPlaying = _playbackState.value.isPlaying,
            isBuffering = _playbackState.value.isBuffering,
            sourceMode = _playbackState.value.sourceMode
        )
        _playbackMessage.value = "Добавлено в очередь: ${track.title}"
    }

    fun jumpToQueueIndex(index: Int) {
        val target = queueManager.jumpTo(index) ?: return
        playTrack(target, queueManager.queue)
    }

    fun removeFromQueue(index: Int) {
        val wasCurrent = index == queueManager.currentIndex
        if (!queueManager.removeAt(index)) return
        if (queueManager.queue.isEmpty()) {
            controller?.stop()
            controller?.clearMediaItems()
            _playbackState.update {
                it.copy(
                    currentTrack = null,
                    queue = emptyList(),
                    currentIndex = -1,
                    isPlaying = false,
                    isBuffering = false,
                    sourceMode = PlaybackSourceMode.UNAVAILABLE,
                    positionMs = 0L,
                    durationMs = 0L
                )
            }
            return
        }
        if (wasCurrent) {
            val replacement = queueManager.currentTrack ?: return
            playTrack(replacement, queueManager.queue)
        } else {
            syncStateFromQueue(
                positionMs = _playbackState.value.positionMs,
                isPlaying = _playbackState.value.isPlaying,
                isBuffering = _playbackState.value.isBuffering,
                sourceMode = _playbackState.value.sourceMode
            )
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (queueManager.moveItem(fromIndex, toIndex)) {
            syncStateFromQueue(
                positionMs = _playbackState.value.positionMs,
                isPlaying = _playbackState.value.isPlaying,
                isBuffering = _playbackState.value.isBuffering,
                sourceMode = _playbackState.value.sourceMode
            )
        }
    }

    fun clearMessage() {
        _playbackMessage.value = null
    }

    fun release() {
        stopPositionTicker()
        stopSpotifySyncTicker()
        commitSessionIfEligible(sessionTracker.finishCurrentSession(wasCompletedNaturally = false))
        persistCurrentPosition()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        controllerFuture = null
    }

    private fun playSpotifyTrack(track: Track, requestedQueue: List<Track>) {
        val spotifyController = spotifyConnectController ?: return
        if (!networkConnectivity.isOnlineNow()) {
            _playbackMessage.value = "Для воспроизведения Spotify требуется подключение к интернету."
            return
        }
        // Pause local Media3 player and cancel any stale Spotify poll before issuing new play command
        controller?.pause()
        stopPositionTicker()
        stopSpotifySyncTicker()
        spotifyCommandGuardUntilMs = System.currentTimeMillis() + 2_000L

        val spotifyQueue = requestedQueue
            .filter { it.sourceProvider == MusicSourceProvider.SPOTIFY && it.streamUrl.startsWith("spotify:track:") }
            .ifEmpty { listOf(track) }
        val effectiveQueue = if (spotifyQueue.any { it.id == track.id }) spotifyQueue else listOf(track) + spotifyQueue
        val startIndex = effectiveQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)

        queueManager.setQueue(effectiveQueue, startIndex)
        isSpotifyRemoteActive = true
        syncStateFromQueue(
            positionMs = 0L,
            isPlaying = false,
            isBuffering = true,
            sourceMode = PlaybackSourceMode.ONLINE
        )

        scope.launch {
            val uris = effectiveQueue.map { it.streamUrl }
            val targetDeviceId = _playbackState.value.activeDevice?.id
            when (val res = spotifyController.playUris(uris, offsetIndex = startIndex, deviceId = targetDeviceId)) {
                is SpotifyPlayCommandResult.Playing -> {
                    _playbackState.update {
                        it.copy(
                            isPlaying = true,
                            isBuffering = false,
                            positionMs = 0L,
                            playbackContext = SpotifyPlaybackContext(
                                type = "album",
                                title = track.album.ifBlank { track.artist }
                            )
                        )
                    }
                    startTrackingTrack(track, 0L)
                    sessionTracker.onPlayingChanged(true, 0L)
                    settingsRepository.saveLastPlayback(track.id, 0L)
                    startSpotifySyncTicker()
                    refreshSpotifyDevices()
                }
                is SpotifyPlayCommandResult.NoActiveDevice -> {
                    if (track.isDownloadedLocally) {
                        isSpotifyRemoteActive = false
                        stopSpotifySyncTicker()
                        val resolved = resolveTrackWithCleanup(track)
                        if (resolved is ResolvedPlaybackSource.LocalOffline) {
                            syncStateFromQueue(0L, isPlaying = false, isBuffering = false, sourceMode = PlaybackSourceMode.OFFLINE)
                            prepareResolvedSource(resolved, startPositionMs = 0L, playImmediately = true)
                            startTrackingTrack(track, 0L)
                            settingsRepository.saveLastPlayback(track.id, 0L)
                            _playbackMessage.value = "Воспроизведение скачанной копии «${track.title}» офлайн."
                            return@launch
                        }
                    }
                    _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                    openSpotifyFallbackUri(res.spotifyUri)
                }
                is SpotifyPlayCommandResult.Error -> {
                    AppLogger.w("PlaybackManager", "Spotify play error: ${res.userMessage}")
                    _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                    _playbackMessage.value = res.userMessage
                }
            }
        }
    }

    private fun startSpotifySyncTicker() {
        spotifySyncJob?.cancel()
        val spotifyController = spotifyConnectController ?: return
        spotifySyncJob = scope.launch {
            var pollCounter = 0
            while (isActive && isSpotifyRemoteActive) {
                if (pollCounter % 4 == 0 && System.currentTimeMillis() >= spotifyCommandGuardUntilMs) {
                    val live = spotifyController.fetchLiveStatus()
                    if (live != null && System.currentTimeMillis() >= spotifyCommandGuardUntilMs) {
                        val currentTrack = queueManager.currentTrack
                        // If Spotify moved to a different track (e.g., track finished naturally or changed on another device), sync UI!
                        if (live.trackSpotifyId != null && live.trackSpotifyId != currentTrack?.id) {
                            val idxInQueue = queueManager.queue.indexOfFirst { it.id == live.trackSpotifyId }
                            if (idxInQueue >= 0) {
                                queueManager.jumpTo(idxInQueue)
                                queueManager.currentTrack?.let { startTrackingTrack(it, live.positionMs) }
                            } else if (live.currentTrack != null) {
                                queueManager.setQueue(listOf(live.currentTrack), 0)
                                startTrackingTrack(live.currentTrack, live.positionMs)
                            }
                        }
                        val resolvedTrack = queueManager.currentTrack ?: live.currentTrack
                        val dur = live.durationMs.takeIf { it > 0L } ?: resolvedTrack?.durationMs ?: 0L
                        sessionTracker.onPlayingChanged(live.isPlaying, live.positionMs)
                        sessionTracker.onPositionUpdated(live.positionMs)
                        _playbackState.update { state ->
                            state.copy(
                                currentTrack = resolvedTrack ?: state.currentTrack,
                                queue = queueManager.queue.ifEmpty { state.queue },
                                currentIndex = if (queueManager.currentIndex >= 0) queueManager.currentIndex else state.currentIndex,
                                isPlaying = live.isPlaying,
                                isBuffering = false,
                                positionMs = live.positionMs,
                                durationMs = dur,
                                activeDevice = live.activeDevice ?: state.activeDevice,
                                playbackContext = live.context ?: state.playbackContext
                            )
                        }
                        // Detect END_OF_TRACK sleep timer on Spotify playback
                        if (dur > 0L && live.positionMs >= dur - 1_500L && sleepTimerController.consumeEndOfTrackTrigger()) {
                            spotifyController.pause()
                            _playbackState.update { it.copy(isPlaying = false) }
                            _playbackMessage.value = "Таймер сна: трек завершён, воспроизведение остановлено."
                            break
                        }
                    }
                } else if (_playbackState.value.isPlaying) {
                    // Smooth local interpolation between polls so Spotify subtitles highlight with 0 jitter
                    _playbackState.update { state ->
                        val nextPos = (state.positionMs + 350L).coerceAtMost(state.durationMs.coerceAtLeast(state.positionMs))
                        state.copy(positionMs = nextPos)
                    }
                }
                pollCounter++
                delay(350L)
            }
        }
    }

    private fun stopSpotifySyncTicker() {
        spotifySyncJob?.cancel()
        spotifySyncJob = null
    }

    private suspend fun resolveTrackWithCleanup(track: Track): ResolvedPlaybackSource =
        withContext(Dispatchers.IO) {
            val record = downloadedTrackDao.getByTrackId(track.id)
            val resolved = sourceResolver.resolve(track, record)
            val staleDetected = when (resolved) {
                is ResolvedPlaybackSource.OnlineStream -> resolved.staleDownloadDetected
                is ResolvedPlaybackSource.UnavailableOffline -> resolved.staleDownloadDetected
                is ResolvedPlaybackSource.UnavailableError -> resolved.staleDownloadDetected
                else -> false
            }
            if (staleDetected) {
                downloadManager.deleteDownload(track.id)
            }
            resolved
        }

    private fun prepareResolvedSource(
        resolved: ResolvedPlaybackSource,
        startPositionMs: Long,
        playImmediately: Boolean
    ) {
        val activeController = controller ?: return
        val (track, uriString, mode) = when (resolved) {
            is ResolvedPlaybackSource.LocalOffline ->
                Triple(resolved.track, resolved.uriString, PlaybackSourceMode.OFFLINE)
            is ResolvedPlaybackSource.OnlineStream ->
                Triple(resolved.track, resolved.streamUrl, PlaybackSourceMode.ONLINE)
            else -> return
        }

        val mediaItem = track.toMediaItem(uriString)
        _playbackState.update {
            it.copy(
                sourceMode = mode,
                isBuffering = playImmediately && mode == PlaybackSourceMode.ONLINE
            )
        }
        activeController.setMediaItem(mediaItem, startPositionMs.coerceAtLeast(0L))
        activeController.volume = _playbackState.value.volume
        applyMedia3Modes(activeController)
        activeController.prepare()
        if (playImmediately) {
            activeController.play()
        } else {
            activeController.pause()
        }
    }

    private fun handleTrackCompleted() {
        commitSessionIfEligible(sessionTracker.onTrackCompleted())

        if (sleepTimerController.consumeEndOfTrackTrigger()) {
            stopPositionTicker()
            val activeController = controller
            if (activeController != null) {
                activeController.pause()
                activeController.seekTo(0L)
            } else {
                MusicService.pauseActivePlayerIfRunning()
            }
            _playbackState.update { it.copy(isPlaying = false, isBuffering = false, positionMs = 0L) }
            _playbackMessage.value = "Таймер сна: трек завершён, воспроизведение остановлено."
            return
        }

        if (queueManager.repeatMode == RepeatMode.ONE) {
            queueManager.currentTrack?.let { startTrackingTrack(it, 0L) }
            controller?.seekTo(0L)
            controller?.play()
            return
        }

        nextTrack(userInitiated = false)
    }

    private fun applyMedia3Modes(player: Player) {
        player.repeatMode = when (queueManager.repeatMode) {
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    private fun syncStateFromQueue(
        positionMs: Long,
        isPlaying: Boolean,
        isBuffering: Boolean,
        sourceMode: PlaybackSourceMode
    ) {
        val current = queueManager.currentTrack
        _playbackState.update { state ->
            state.copy(
                currentTrack = current,
                queue = queueManager.queue,
                currentIndex = queueManager.currentIndex,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                sourceMode = sourceMode,
                positionMs = positionMs,
                durationMs = current?.durationMs ?: 0L,
                isShuffleEnabled = queueManager.shuffleEnabled,
                repeatMode = queueManager.repeatMode
            )
        }
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch {
            while (isActive) {
                val activeController = controller
                if (activeController != null && activeController.isPlaying) {
                    val pos = activeController.currentPosition.coerceAtLeast(0L)
                    sessionTracker.onPositionUpdated(pos)
                    val dur = activeController.duration.takeIf { it > 0L }
                        ?: queueManager.currentTrack?.durationMs
                        ?: 0L
                    _playbackState.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = dur,
                            isPlaying = true,
                            isBuffering = activeController.playbackState == Player.STATE_BUFFERING
                        )
                    }

                    if (kotlin.math.abs(pos - lastSavedPositionMs) >= 4_000L) {
                        persistCurrentPosition()
                    }
                }
                delay(500L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun persistCurrentPosition() {
        val track = queueManager.currentTrack ?: return
        if (track.isDemo) return
        val pos = controller?.currentPosition?.coerceAtLeast(0L) ?: _playbackState.value.positionMs
        lastSavedPositionMs = pos
        scope.launch { settingsRepository.saveLastPlayback(track.id, pos) }
    }

    private fun persistModes() {
        scope.launch {
            settingsRepository.savePlaybackPreferences(
                shuffleEnabled = queueManager.shuffleEnabled,
                repeatMode = queueManager.repeatMode,
                volume = _playbackState.value.volume
            )
        }
    }

    private fun startTrackingTrack(track: Track, initialPositionMs: Long) {
        val previous = sessionTracker.onTrackSelected(track, initialPositionMs)
        commitSessionIfEligible(previous)
    }

    private fun commitSessionIfEligible(session: CompletedListeningSession?) {
        if (session == null) return
        scope.launch {
            historyRepository.recordEffectiveListening(
                track = session.track,
                playedAtMs = session.startedAtMs,
                listenDurationMs = session.listenDurationMs,
                lastPositionMs = session.lastPositionMs,
                wasSkipped = session.wasSkipped
            )
        }
    }

    private fun Track.toMediaItem(resolvedUri: String): MediaItem {
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setGenre(genre)
        val art = artworkUrl ?: albumArtUri
        art?.takeIf { it.isNotBlank() }?.let {
            metadataBuilder.setArtworkUri(Uri.parse(it))
        }
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(resolvedUri))
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    private fun translatePlaybackError(error: PlaybackException): String {
        if (!networkConnectivity.isOnlineNow() && _playbackState.value.sourceMode == PlaybackSourceMode.ONLINE) {
            return "Потеряно подключение к интернету. Для офлайн-прослушивания откройте раздел «Загрузки»."
        }
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "Сетевая ошибка при потоковом воспроизведении. Проверьте интернет и попробуйте снова."

            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                "Аудиопоток временно недоступен на сервере источника."

            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ->
                "Локальный файл не найден или был удалён."

            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED ->
                "Файл повреждён или формат аудио не поддерживается устройством."

            else ->
                "Не удалось воспроизвести композицию. Попробуйте снова или выберите другой трек."
        }
    }
}
