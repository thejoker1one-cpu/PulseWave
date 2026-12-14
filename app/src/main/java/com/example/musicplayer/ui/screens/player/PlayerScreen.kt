package com.example.musicplayer.ui.screens.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicplayer.R
import com.example.musicplayer.ai.AiTrackAnalysis
import com.example.musicplayer.domain.model.Album
import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.CoverQuality
import com.example.musicplayer.domain.model.DownloadStatus
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.PlaybackSourceMode
import com.example.musicplayer.domain.model.PlaybackState
import com.example.musicplayer.domain.model.Playlist
import com.example.musicplayer.domain.model.RepeatMode
import com.example.musicplayer.domain.model.SleepTimerMode
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.model.TrackDownloadState
import com.example.musicplayer.domain.usecase.LrcParser
import com.example.musicplayer.ui.components.AlbumArtwork
import com.example.musicplayer.ui.components.MinecraftFloatingNotesOverlay
import com.example.musicplayer.ui.components.MinecraftXpProgressBar
import com.example.musicplayer.ui.components.minecraftPanel
import com.example.musicplayer.ui.screens.lyrics.LyricsUiState
import com.example.musicplayer.ui.screens.lyrics.SpotifyIntroBeatDots
import com.example.musicplayer.ui.screens.lyrics.spotifyLyricsCanvasColor
import com.example.musicplayer.ui.screens.recommendations.AiTrackAnalysisCard
import com.example.musicplayer.ui.screens.recommendations.DeepLyricsBreakdownCard
import com.example.musicplayer.ui.theme.McDiamond
import com.example.musicplayer.ui.theme.McEnchantPurple
import com.example.musicplayer.ui.theme.McOakWood
import com.example.musicplayer.ui.theme.McXpGreen
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextMuted
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen
import com.example.musicplayer.utils.TimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    playbackState: PlaybackState,
    lyricsUiState: LyricsUiState = LyricsUiState(),
    coverQuality: CoverQuality,
    isFavorite: Boolean,
    userPlaylists: List<Playlist>,
    currentArtist: Artist? = null,
    currentAlbum: Album? = null,
    currentDownloadState: TrackDownloadState? = null,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleFavorite: () -> Unit,
    onDownloadTrack: (Track) -> Unit = {},
    onCancelDownload: (String) -> Unit = {},
    onJumpToQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onAddTrackToPlaylist: (Long, Track) -> Unit,
    onCreatePlaylistAndAdd: (String, Track) -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenSleepTimer: () -> Unit = {},
    onOpenDevices: () -> Unit = {},
    onOpenArtist: (String) -> Unit = {},
    onPlayAlbum: (Album) -> Unit = {},
    aiTrackAnalysis: AiTrackAnalysis? = null,
    isAnalyzingTrack: Boolean = false,
    onStartAiRadio: (Track) -> Unit = {},
    onAnalyzeTrack: (Track) -> Unit = {},
    onDiscussTrackInChat: (Track) -> Unit = {},
    onDismissTrackAnalysis: () -> Unit = {},
    onPlaySimilarTrack: (Track, List<Track>) -> Unit = { _, _ -> }
) {
    val track = playbackState.currentTrack
    val targetAccent = track?.let { Color(it.accentColorHex).copy(alpha = 0.44f) }
        ?: VibrantGreen.copy(alpha = 0.16f)
    val animatedBgAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 650),
        label = "player_bg_accent"
    )
    val artworkScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 1.0f else 0.94f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessLow
        ),
        label = "player_artwork_scale"
    )

    var showQueueSheet by remember { mutableStateOf(false) }
    var showPlaylistSheet by remember { mutableStateOf(false) }
    var showMoreActionsSheet by remember { mutableStateOf(false) }

    var isDraggingSeekBar by remember(track?.id) { mutableStateOf(false) }
    var dragPositionFraction by remember(track?.id) { mutableFloatStateOf(0f) }

    val durationMs = playbackState.durationMs.coerceAtLeast(track?.durationMs ?: 0L)
    val liveFraction = if (durationMs > 0L) {
        (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val sliderValue = if (isDraggingSeekBar) dragPositionFraction else liveFraction
    val displayedPositionMs = if (isDraggingSeekBar) {
        (dragPositionFraction * durationMs).toLong()
    } else {
        playbackState.positionMs
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        animatedBgAccent,
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Bar: Back + Context Info + Top Device Connect Button + More Actions (⋮)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(30.dp)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                val ctx = playbackState.playbackContext
                Text(
                    text = ctx?.headerLabelRu ?: stringResource(R.string.now_playing).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val contextTitle = ctx?.title?.takeIf { it.isNotBlank() }
                    ?: track?.album?.takeIf { it.isNotBlank() }
                if (!contextTitle.isNullOrBlank()) {
                    Text(
                        text = contextTitle,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (playbackState.sourceMode == PlaybackSourceMode.OFFLINE) {
                    Text(
                        text = "Офлайн",
                        style = MaterialTheme.typography.labelSmall,
                        color = VibrantGreen
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val hasActiveDevice = playbackState.activeDevice != null
                IconButton(onClick = onOpenDevices) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(
                            imageVector = Icons.Rounded.SpeakerGroup,
                            contentDescription = "Подключить устройство",
                            tint = if (hasActiveDevice) VibrantGreen else MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(24.dp)
                        )
                        if (hasActiveDevice) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(VibrantGreen)
                            )
                        }
                    }
                }
                IconButton(onClick = { showMoreActionsSheet = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Дополнительные действия",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (track == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.no_track_selected),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextSecondary
                )
            }
            return
        }

        // Large Minecraft Jukebox / Painting Framed Artwork with floating pixel music notes!
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .graphicsLayer {
                    scaleX = artworkScale
                    scaleY = artworkScale
                }
                .minecraftPanel(
                    backgroundColor = McOakWood,
                    lightBevel = Color(0xFFB38659),
                    darkBevel = Color(0xFF4F341D),
                    bevelWidth = 4.dp
                )
                .padding(8.dp)
        ) {
            AnimatedContent(
                targetState = track,
                transitionSpec = {
                    (fadeIn(tween(320)) + scaleIn(initialScale = 0.96f, animationSpec = tween(320))) togetherWith
                        (fadeOut(tween(220)) + scaleOut(targetScale = 0.96f, animationSpec = tween(220)))
                },
                label = "player_artwork"
            ) { current ->
                AlbumArtwork(
                    title = current.title,
                    accentColorHex = current.accentColorHex,
                    secondaryColorHex = current.secondaryColorHex,
                    artworkUrl = current.artworkUrl,
                    albumArtUri = current.albumArtUri,
                    contentUri = current.contentUri.takeIf { !current.isDemo },
                    coverQuality = coverQuality,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(0.dp),
                    iconSize = 86.dp
                )
            }
            MinecraftFloatingNotesOverlay(
                isPlaying = playbackState.isPlaying,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .align(Alignment.TopCenter)
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Track Title, Artist (clickable -> Artist page!), Album + Favorite Heart
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(enabled = track.artistId.isNotBlank()) {
                        onOpenArtist(track.artistId)
                    }
                )
                if (track.album.isNotBlank() && !track.album.equals(track.title, ignoreCase = true)) {
                    Text(
                        text = track.album,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(R.string.favorites),
                    tint = if (isFavorite) VibrantGreen else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Unified Interactive Minecraft XP SeekBar (single clean XP bar + draggable thumb!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
            contentAlignment = Alignment.Center
        ) {
            MinecraftXpProgressBar(
                progress = sliderValue,
                height = 10.dp,
                segments = 18,
                fillColor = McXpGreen
            )
            Slider(
                value = sliderValue,
                onValueChange = { fraction ->
                    if (!track.isDemo && durationMs > 0L) {
                        isDraggingSeekBar = true
                        dragPositionFraction = fraction
                    }
                },
                onValueChangeFinished = {
                    if (isDraggingSeekBar && durationMs > 0L) {
                        onSeekTo((dragPositionFraction * durationMs).toLong())
                        isDraggingSeekBar = false
                    }
                },
                enabled = !track.isDemo && durationMs > 0L,
                modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(
                    thumbColor = McXpGreen,
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent,
                    disabledActiveTrackColor = Color.Transparent,
                    disabledInactiveTrackColor = Color.Transparent
                )
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = TimeFormatter.formatDuration(displayedPositionMs),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Text(
                text = TimeFormatter.formatDuration(durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 5-Button Transport Controls with animated Play/Pause icon
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleShuffle) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = stringResource(R.string.shuffle),
                    tint = if (playbackState.isShuffleEnabled) VibrantGreen else TextSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(onClick = onPreviousTrack) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = stringResource(R.string.previous_track),
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(38.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .minecraftPanel(
                        backgroundColor = VibrantGreen,
                        lightBevel = Color(0xFF9BFF9F),
                        darkBevel = Color(0xFF1B6922),
                        bevelWidth = 2.5.dp
                    )
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                if (playbackState.isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = Color.Black,
                        strokeWidth = 3.dp
                    )
                } else {
                    AnimatedContent(
                        targetState = playbackState.isPlaying,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.8f)) togetherWith
                                (fadeOut(tween(150)) + scaleOut(targetScale = 0.8f))
                        },
                        label = "play_pause_icon"
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(
                                if (playing) R.string.pause else R.string.play
                            ),
                            tint = Color.Black,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
            }
            IconButton(onClick = onNextTrack) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.next_track),
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(38.dp)
                )
            }
            IconButton(onClick = onCycleRepeatMode) {
                val repeatIcon = if (playbackState.repeatMode == RepeatMode.ONE) {
                    Icons.Rounded.RepeatOne
                } else {
                    Icons.Rounded.Repeat
                }
                val repeatTint = if (playbackState.repeatMode == RepeatMode.OFF) {
                    TextSecondary
                } else {
                    VibrantGreen
                }
                Icon(
                    imageVector = repeatIcon,
                    contentDescription = stringResource(R.string.repeat),
                    tint = repeatTint,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Utility Strip: Active Device Chip, Add to Playlist, Sleep Timer, Queue
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val activeDev = playbackState.activeDevice
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenDevices)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SpeakerGroup,
                    contentDescription = "Выбор устройства",
                    tint = if (activeDev != null) VibrantGreen else TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = activeDev?.name ?: "Устройства",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (activeDev != null) VibrantGreen else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (track.isDownloadable || track.sourceProvider == MusicSourceProvider.SPOTIFY) {
                    val dlStatus = currentDownloadState?.status
                        ?: if (track.isDownloadedLocally) DownloadStatus.COMPLETED else DownloadStatus.NOT_DOWNLOADED
                    when (dlStatus) {
                        DownloadStatus.COMPLETED -> IconButton(onClick = {}) {
                            Icon(Icons.Rounded.DownloadDone, contentDescription = "Скачано", tint = VibrantGreen)
                        }
                        DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> IconButton(
                            onClick = { onCancelDownload(track.id) }
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = VibrantGreen, strokeWidth = 2.dp)
                        }
                        else -> IconButton(onClick = { onDownloadTrack(track) }) {
                            Icon(Icons.Rounded.Download, contentDescription = "Скачать", tint = TextSecondary)
                        }
                    }
                }

                IconButton(onClick = { showPlaylistSheet = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = stringResource(R.string.add_to_playlist),
                        tint = TextSecondary
                    )
                }

                val sleepTimer = playbackState.sleepTimerState
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenSleepTimer)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = "Таймер сна",
                        tint = if (sleepTimer.isActive) VibrantGreen else TextSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                    if (sleepTimer.isActive) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when (sleepTimer.mode) {
                                SleepTimerMode.COUNTDOWN -> TimeFormatter.formatDuration(sleepTimer.remainingMs)
                                SleepTimerMode.END_OF_TRACK -> "Конец"
                                SleepTimerMode.OFF -> ""
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = VibrantGreen
                        )
                    }
                }

                IconButton(onClick = { showQueueSheet = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = stringResource(R.string.queue),
                        tint = TextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Quick Minecraft Enchantment AI Action Blocks: AI Radio & Track Breakdown
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minecraftPanel(
                        backgroundColor = Color(0xFF1D3322),
                        lightBevel = VibrantGreen.copy(alpha = 0.7f),
                        bevelWidth = 2.dp
                    )
                    .clickable { onStartAiRadio(track) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = VibrantGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ИИ-радио",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = VibrantGreen,
                        maxLines = 1
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minecraftPanel(
                        backgroundColor = Color(0xFF231B36),
                        lightBevel = McEnchantPurple.copy(alpha = 0.7f),
                        bevelWidth = 2.dp
                    )
                    .clickable { onAnalyzeTrack(track) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isAnalyzingTrack) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            color = McDiamond,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = McDiamond,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ИИ-разбор",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Expandable Spotify-Style Live Lyrics Card ("Развёрнутые тексты песен")
        SpotifyInlineLyricsCard(
            track = track,
            positionMs = playbackState.positionMs,
            isPlaying = playbackState.isPlaying,
            lyricsUiState = lyricsUiState,
            onExpandFullScreen = onOpenLyrics,
            onSeekTo = onSeekTo
        )

        Spacer(modifier = Modifier.height(16.dp))

        // "Об исполнителе" Card ("Информация об исполнителе")
        PlayerArtistInfoCard(
            track = track,
            artist = currentArtist,
            onOpenArtist = { onOpenArtist(track.artistId) }
        )

        Spacer(modifier = Modifier.height(12.dp))

        // "Об альбоме" Card ("Информация об альбоме")
        PlayerAlbumInfoCard(
            track = track,
            album = currentAlbum,
            onPlayAlbum = {
                val targetAlbum = currentAlbum ?: Album(
                    id = track.albumId,
                    title = track.album.ifBlank { track.title },
                    artistName = track.artist,
                    artistId = track.artistId,
                    year = 0,
                    trackCount = 1,
                    artworkUri = track.artworkUrl,
                    isDemo = false,
                    accentColorHex = track.accentColorHex
                )
                onPlayAlbum(targetAlbum)
            }
        )

        Spacer(modifier = Modifier.height(28.dp))
    }

    // More Actions Modal Bottom Sheet ("Меню дополнительных действий")
    if (showMoreActionsSheet && track != null) {
        ModalBottomSheet(
            onDismissRequest = { showMoreActionsSheet = false },
            containerColor = Color(0xFF1E1E1E)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 26.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AlbumArtwork(
                        title = track.title,
                        accentColorHex = track.accentColorHex,
                        secondaryColorHex = track.secondaryColorHex,
                        artworkUrl = track.artworkUrl,
                        modifier = Modifier.size(52.dp),
                        shape = RoundedCornerShape(6.dp),
                        iconSize = 22.dp
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.artist} • ${track.album}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = Color.White.copy(alpha = 0.08f)
                )

                MoreActionSheetRow(
                    icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    title = if (isFavorite) "Убрать из любимых" else "Добавить в любимые",
                    tint = if (isFavorite) VibrantGreen else Color.White,
                    onClick = { showMoreActionsSheet = false; onToggleFavorite() }
                )
                MoreActionSheetRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    title = "Добавить в плейлист",
                    onClick = { showMoreActionsSheet = false; showPlaylistSheet = true }
                )
                if (track.isDownloadable || track.sourceProvider == MusicSourceProvider.SPOTIFY) {
                    val dlStatus = currentDownloadState?.status
                        ?: if (track.isDownloadedLocally) DownloadStatus.COMPLETED else DownloadStatus.NOT_DOWNLOADED
                    MoreActionSheetRow(
                        icon = if (dlStatus == DownloadStatus.COMPLETED) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                        title = when (dlStatus) {
                            DownloadStatus.COMPLETED -> "Скачано для офлайна"
                            DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING -> "Отменить скачивание"
                            else -> "Скачать для офлайна"
                        },
                        tint = if (dlStatus == DownloadStatus.COMPLETED) VibrantGreen else Color.White,
                        onClick = {
                            showMoreActionsSheet = false
                            when (dlStatus) {
                                DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING -> onCancelDownload(track.id)
                                DownloadStatus.COMPLETED -> Unit
                                else -> onDownloadTrack(track)
                            }
                        }
                    )
                }
                MoreActionSheetRow(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    title = "Очередь воспроизведения (${playbackState.queue.size})",
                    onClick = { showMoreActionsSheet = false; showQueueSheet = true }
                )
                MoreActionSheetRow(
                    icon = Icons.Rounded.Person,
                    title = "Перейти к исполнителю",
                    onClick = { showMoreActionsSheet = false; onOpenArtist(track.artistId) }
                )
                MoreActionSheetRow(
                    icon = Icons.Rounded.Album,
                    title = "Слушать альбом «${track.album.ifBlank { track.title }}»",
                    onClick = {
                        showMoreActionsSheet = false
                        val targetAlbum = currentAlbum ?: Album(
                            id = track.albumId,
                            title = track.album.ifBlank { track.title },
                            artistName = track.artist,
                            artistId = track.artistId,
                            year = 0,
                            trackCount = 1,
                            artworkUri = track.artworkUrl,
                            isDemo = false,
                            accentColorHex = track.accentColorHex
                        )
                        onPlayAlbum(targetAlbum)
                    }
                )
                MoreActionSheetRow(
                    icon = Icons.Rounded.Lyrics,
                    title = "Развёрнутый текст песни",
                    onClick = { showMoreActionsSheet = false; onOpenLyrics() }
                )
                MoreActionSheetRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Запустить ИИ-радио по треку",
                    tint = VibrantGreen,
                    onClick = { showMoreActionsSheet = false; onStartAiRadio(track) }
                )
                MoreActionSheetRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "ИИ-разбор трека и текста",
                    onClick = { showMoreActionsSheet = false; onAnalyzeTrack(track) }
                )
                MoreActionSheetRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Обсудить песню в ИИ-чате",
                    tint = VibrantGreen,
                    onClick = { showMoreActionsSheet = false; onDiscussTrackInChat(track) }
                )
                MoreActionSheetRow(
                    icon = Icons.Rounded.SpeakerGroup,
                    title = playbackState.activeDevice?.let { "Устройство: ${it.name}" } ?: "Подключить устройство",
                    tint = if (playbackState.activeDevice != null) VibrantGreen else Color.White,
                    onClick = { showMoreActionsSheet = false; onOpenDevices() }
                )
                MoreActionSheetRow(
                    icon = Icons.Rounded.Bedtime,
                    title = "Таймер сна",
                    onClick = { showMoreActionsSheet = false; onOpenSleepTimer() }
                )
            }
        }
    }

    // Queue Modal Bottom Sheet
    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "${stringResource(R.string.queue)} (${playbackState.queue.size})",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (playbackState.queue.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_track_selected),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(playbackState.queue, key = { idx, t -> "${idx}_${t.id}" }) { index, item ->
                            val isCurrent = index == playbackState.currentIndex
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isCurrent) VibrantGreen.copy(alpha = 0.14f) else Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onJumpToQueueIndex(index) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AlbumArtwork(
                                        title = item.title,
                                        accentColorHex = item.accentColorHex,
                                        secondaryColorHex = item.secondaryColorHex,
                                        artworkUrl = item.artworkUrl,
                                        albumArtUri = item.albumArtUri,
                                        contentUri = item.contentUri.takeIf { !item.isDemo },
                                        modifier = Modifier.size(40.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        iconSize = 18.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isCurrent) VibrantGreen else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.artist,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onMoveQueueItem(index, index - 1) },
                                        enabled = index > 0,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowUp,
                                            contentDescription = null,
                                            tint = if (index > 0) TextSecondary else TextMuted.copy(alpha = 0.3f)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onMoveQueueItem(index, index + 1) },
                                        enabled = index < playbackState.queue.lastIndex,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = if (index < playbackState.queue.lastIndex) TextSecondary else TextMuted.copy(alpha = 0.3f)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onRemoveFromQueue(index) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = null,
                                            tint = TextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add to Playlist Modal Bottom Sheet
    if (showPlaylistSheet && track != null) {
        var newPlaylistName by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showPlaylistSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.add_to_playlist),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        placeholder = { Text("Новый плейлист…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Button(
                        onClick = {
                            if (newPlaylistName.isNotBlank()) {
                                onCreatePlaylistAndAdd(newPlaylistName, track)
                                showPlaylistSheet = false
                            }
                        },
                        enabled = newPlaylistName.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VibrantGreen,
                            contentColor = OnAccentBlack
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                    }
                }

                userPlaylists.forEach { playlist ->
                    Surface(
                        onClick = {
                            onAddTrackToPlaylist(playlist.id, track)
                            showPlaylistSheet = false
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = playlist.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.tracks_count, playlist.trackIds.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // AI Track & Lyrics Analysis Bottom Sheet
    if (aiTrackAnalysis != null || isAnalyzingTrack) {
        ModalBottomSheet(
            onDismissRequest = onDismissTrackAnalysis,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = VibrantGreen
                    )
                    Text(
                        text = if (aiTrackAnalysis?.poweredByGemini == true) "Gemini AI-разбор трека" else "PulseWave AI-разбор трека",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }

                if (isAnalyzingTrack && aiTrackAnalysis == null) {
                    Row(
                        modifier = Modifier.padding(vertical = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = VibrantGreen,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Анализирую звучание, текст и ищу похожие треки…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                } else if (aiTrackAnalysis != null) {
                    val deep = aiTrackAnalysis.deepBreakdown
                    if (deep != null) {
                        DeepLyricsBreakdownCard(breakdown = deep)
                    } else {
                        Text(
                            text = "${aiTrackAnalysis.track.title} — ${aiTrackAnalysis.track.artist}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = VibrantGreen
                        )
                        AiTrackAnalysisCard(analysis = aiTrackAnalysis)
                    }

                    OutlinedButton(
                        onClick = {
                            onDismissTrackAnalysis()
                            onDiscussTrackInChat(aiTrackAnalysis.track)
                        },
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = VibrantGreen, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Обсудить песню в ИИ-чате", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }

                    if (aiTrackAnalysis.similarTracks.isNotEmpty()) {
                        Text(
                            text = "Похожие по атмосфере треки",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        aiTrackAnalysis.similarTracks.forEach { sim ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onPlaySimilarTrack(sim, aiTrackAnalysis.similarTracks)
                                        onDismissTrackAnalysis()
                                    }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AlbumArtwork(
                                    title = sim.title,
                                    accentColorHex = sim.accentColorHex,
                                    secondaryColorHex = sim.secondaryColorHex,
                                    artworkUrl = sim.artworkUrl,
                                    modifier = Modifier.size(44.dp),
                                    shape = RoundedCornerShape(6.dp),
                                    iconSize = 20.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = sim.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = sim.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Включить",
                                    tint = VibrantGreen
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onDismissTrackAnalysis()
                            onStartAiRadio(aiTrackAnalysis.track)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Запустить ИИ-радио по этому треку", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun MoreActionSheetRow(
    icon: ImageVector,
    title: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(imageVector = icon, contentDescription = title, tint = tint, modifier = Modifier.size(23.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PlayerArtistInfoCard(
    track: Track,
    artist: Artist?,
    onOpenArtist: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenArtist),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF1E1E1E)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Об исполнителе",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbumArtwork(
                    title = artist?.name ?: track.artist,
                    accentColorHex = artist?.accentColorHex ?: track.accentColorHex,
                    secondaryColorHex = artist?.secondaryColorHex ?: track.secondaryColorHex,
                    artworkUrl = artist?.artworkUrl ?: track.artworkUrl,
                    modifier = Modifier.size(62.dp),
                    shape = CircleShape,
                    showMonogram = true
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artist?.name ?: track.artist,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val details = buildList {
                        artist?.monthlyListenersLabel?.takeIf { it.isNotBlank() }?.let { add(it) }
                        artist?.genre?.takeIf { it.isNotBlank() }?.let { add(it) }
                    }.joinToString(" • ").ifBlank { "Исполнитель Spotify" }
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onOpenArtist,
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text("Профиль", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun PlayerAlbumInfoCard(
    track: Track,
    album: Album?,
    onPlayAlbum: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onPlayAlbum),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF1E1E1E)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Об альбоме",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbumArtwork(
                    title = album?.title ?: track.album,
                    accentColorHex = album?.accentColorHex ?: track.accentColorHex,
                    secondaryColorHex = track.secondaryColorHex,
                    artworkUrl = album?.artworkUri ?: track.artworkUrl,
                    modifier = Modifier.size(62.dp),
                    shape = RoundedCornerShape(10.dp),
                    iconSize = 26.dp
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = album?.title?.takeIf { it.isNotBlank() } ?: track.album.ifBlank { track.title },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        add(album?.artistName ?: track.artist)
                        if ((album?.year ?: 0) > 0) add("${album?.year}")
                        if ((album?.trackCount ?: 0) > 1) add("${album?.trackCount} тр.")
                        else add(TimeFormatter.formatDuration(track.durationMs))
                    }.joinToString(" • ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onPlayAlbum) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Слушать альбом",
                        tint = VibrantGreen,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

/**
 * Spotify-style colorful expandable Live Lyrics Card embedded directly inside Now Playing.
 * Supports smooth inline expansion ("Развернуть / Свернуть") AND full-screen karaoke mode.
 */
@Composable
private fun SpotifyInlineLyricsCard(
    track: Track,
    positionMs: Long,
    isPlaying: Boolean,
    lyricsUiState: LyricsUiState,
    onExpandFullScreen: () -> Unit,
    onSeekTo: (Long) -> Unit
) {
    var isExpandedInline by remember(track.id) { mutableStateOf(false) }

    val cardColor = spotifyLyricsCanvasColor(track.accentColorHex)
    val lyrics = lyricsUiState.lyrics
    val parsed = remember(lyrics?.rawText) { LrcParser.parse(lyrics?.rawText) }
    val activeIdx = remember(parsed.lines, positionMs, lyrics?.offsetMs) {
        if (parsed.isSynced) {
            LrcParser.findActiveLineIndex(
                lines = parsed.lines,
                positionMs = positionMs,
                offsetMs = lyrics?.offsetMs ?: 0L
            )
        } else {
            -1
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
        shape = RoundedCornerShape(2.dp),
        color = cardColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Текст песни",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!parsed.isEmpty) {
                        Surface(
                            onClick = { isExpandedInline = !isExpandedInline },
                            shape = RoundedCornerShape(2.dp),
                            color = Color.Black.copy(alpha = 0.25f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isExpandedInline) "Свернуть" else "Развернуть",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                                Icon(
                                    imageVector = if (isExpandedInline) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onExpandFullScreen,
                        shape = RoundedCornerShape(2.dp),
                        color = Color.Black.copy(alpha = 0.25f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "На весь экран",
                            tint = Color.White,
                            modifier = Modifier.padding(8.dp).size(16.dp)
                        )
                    }
                }
            }

            when {
                lyricsUiState.isLoading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Загрузка субтитров…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                parsed.isSynced -> {
                    val windowStart = if (isExpandedInline) 0 else (activeIdx - 1).coerceAtLeast(0)
                    val windowEnd = if (isExpandedInline) {
                        parsed.lines.size.coerceAtMost(36)
                    } else {
                        (windowStart + 4).coerceAtMost(parsed.lines.size)
                    }
                    val visibleSlice = parsed.lines.subList(windowStart, windowEnd)

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (activeIdx == -1 && isPlaying) {
                            SpotifyIntroBeatDots(modifier = Modifier.padding(bottom = 4.dp))
                        }
                        visibleSlice.forEachIndexed { offset, line ->
                            val absoluteIndex = windowStart + offset
                            val isActive = absoluteIndex == activeIdx
                            val isPast = activeIdx >= 0 && absoluteIndex < activeIdx
                            val lineColor by animateColorAsState(
                                targetValue = when {
                                    isActive -> Color.White
                                    isPast -> Color.White.copy(alpha = 0.48f)
                                    else -> Color.Black.copy(alpha = 0.50f)
                                },
                                animationSpec = tween(220),
                                label = "inline_lyric_color"
                            )
                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = if (isActive) 21.sp else 18.sp,
                                    lineHeight = 26.sp
                                ),
                                color = lineColor,
                                maxLines = if (isExpandedInline) 4 else 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSeekTo(line.timestampMs) }
                            )
                        }
                    }
                }

                !parsed.isEmpty -> {
                    val maxLinesToShow = if (isExpandedInline) 40 else 4
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        parsed.plainLines.take(maxLinesToShow).forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                ),
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = if (isExpandedInline) 4 else 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                else -> {
                    Text(
                        text = "Субтитры не найдены • Нажмите, чтобы найти или добавить текст песни",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onExpandFullScreen)
                            .padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}
