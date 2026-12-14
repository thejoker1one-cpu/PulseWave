package com.example.musicplayer.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.musicplayer.ai.AiActionIntent
import com.example.musicplayer.ai.AiAssistantUiState
import com.example.musicplayer.ai.AiChatMessage
import com.example.musicplayer.ai.AiConversationContext
import com.example.musicplayer.ai.AiMoodPreset
import com.example.musicplayer.ai.AiPlaybackCommand
import com.example.musicplayer.ai.DeepLyricsBreakdown
import com.example.musicplayer.ai.GeminiAiClient
import com.example.musicplayer.ai.LyricsFollowUpAspect
import com.example.musicplayer.ai.PulseWaveAiEngine
import com.example.musicplayer.ai.SongHistoryCardData
import com.example.musicplayer.ai.SongKnowledgeAndTranslateClient
import com.example.musicplayer.ai.SongTranslationResult
import com.example.musicplayer.data.download.DuplicateCleanupManager
import com.example.musicplayer.data.download.StorageSpaceChecker
import com.example.musicplayer.data.download.TrackDownloadManager
import com.example.musicplayer.data.local.dao.DownloadedTrackDao
import com.example.musicplayer.data.local.entities.DownloadedTrackEntity
import com.example.musicplayer.data.media.PermissionManager
import com.example.musicplayer.data.remote.AudiusMusicProvider
import com.example.musicplayer.data.remote.DeezerWorldMusicProvider
import com.example.musicplayer.data.remote.LrclibResponseParser
import com.example.musicplayer.data.remote.LyricsSearchCandidate
import com.example.musicplayer.data.remote.NetworkConnectivity
import com.example.musicplayer.data.remote.OnlineResult
import com.example.musicplayer.data.remote.SpotifyAuthManager
import com.example.musicplayer.data.remote.SpotifyAuthUiState
import com.example.musicplayer.data.remote.SpotifyMusicProvider
import com.example.musicplayer.data.repository.FavoritesRepository
import com.example.musicplayer.data.repository.FavoritesSortOption
import com.example.musicplayer.data.repository.HistoryRepository
import com.example.musicplayer.data.repository.LyricsLoadOutcome
import com.example.musicplayer.data.repository.LyricsRepository
import com.example.musicplayer.data.repository.MusicRepository
import com.example.musicplayer.data.repository.OnlineCatalogRepository
import com.example.musicplayer.data.repository.PlaylistRepository
import com.example.musicplayer.data.repository.RecommendationRepository
import com.example.musicplayer.domain.model.Album
import com.example.musicplayer.domain.model.AppLanguage
import com.example.musicplayer.domain.model.AppSettings
import com.example.musicplayer.domain.model.AppThemeMode
import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.CoverQuality
import com.example.musicplayer.domain.model.DownloadStatus
import com.example.musicplayer.domain.model.DownloadedDuplicateGroup
import com.example.musicplayer.domain.model.DuplicateDeleteResult
import com.example.musicplayer.domain.model.GenreCategory
import com.example.musicplayer.domain.model.ListeningHistoryItem
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.PlaybackState
import com.example.musicplayer.domain.model.Playlist
import com.example.musicplayer.domain.model.RecommendationBundle
import com.example.musicplayer.domain.model.SmartPlaylist
import com.example.musicplayer.domain.model.SpotifyDevice
import com.example.musicplayer.domain.model.SpotifyLibrarySnapshot
import com.example.musicplayer.domain.model.SpotifyPodcastShow
import com.example.musicplayer.domain.model.SpotifyRemotePlaylist
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.model.TrackDownloadState
import com.example.musicplayer.domain.repository.SettingsRepository
import com.example.musicplayer.domain.usecase.DownloadedDuplicateDetector
import com.example.musicplayer.domain.usecase.LibraryCategory
import com.example.musicplayer.domain.usecase.LibrarySearchEngine
import com.example.musicplayer.domain.usecase.LrcParser
import com.example.musicplayer.domain.usecase.SearchFilter
import com.example.musicplayer.domain.usecase.SearchResults
import com.example.musicplayer.domain.usecase.SmartPlaylistGenerator
import com.example.musicplayer.domain.usecase.SourceFilter
import com.example.musicplayer.domain.usecase.TrackSortOption
import com.example.musicplayer.playback.PlaybackManager
import com.example.musicplayer.playback.RestoredSession
import com.example.musicplayer.ui.screens.lyrics.LyricsUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MainUiState(
    val settings: AppSettings = AppSettings(),
    val isOnline: Boolean = true,
    val catalogLoadState: CatalogLoadState = CatalogLoadState.Idle,
    val allCatalogTracks: List<Track> = emptyList(),
    val worldChartTracks: List<Track> = emptyList(),
    val audiusTrendingTracks: List<Track> = emptyList(),
    val archiveOpenTracks: List<Track> = emptyList(),
    val newestTracks: List<Track> = emptyList(),
    val genreTracks: List<Track> = emptyList(),
    val selectedHomeGenre: String? = null,
    val isLoadingGenre: Boolean = false,
    val downloadedTracks: List<Track> = emptyList(),
    val downloadStates: Map<String, TrackDownloadState> = emptyMap(),
    val activeOrFailedDownloads: List<Pair<Track, TrackDownloadState>> = emptyList(),
    val usedDownloadBytes: Long = 0L,
    val availableStorageBytes: Long = 0L,
    val artists: List<Artist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val userPlaylists: List<Playlist> = emptyList(),
    val genresAndMoods: List<GenreCategory> = emptyList(),
    val favoriteTrackIds: Set<String> = emptySet(),
    val favoriteAddedAtMap: Map<String, Long> = emptyMap(),
    val favoritesSortOption: FavoritesSortOption = FavoritesSortOption.DATE_ADDED_DESC,
    val favoriteArtistIds: Set<String> = emptySet(),
    val recentHistory: List<ListeningHistoryItem> = emptyList(),
    val recentlyPlayedTracks: List<Track> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val searchQuery: String = "",
    val searchFilter: SearchFilter = SearchFilter.ALL,
    val searchUiState: OnlineSearchUiState = OnlineSearchUiState(),
    val searchResults: SearchResults = SearchResults(),
    val libraryCategory: LibraryCategory = LibraryCategory.PLAYLISTS,
    val librarySortOption: TrackSortOption = TrackSortOption.TITLE_ASC,
    val librarySourceFilter: SourceFilter = SourceFilter.ALL,
    val libraryInlineQuery: String = "",
    val artistProfileState: ArtistProfileUiState = ArtistProfileUiState(),
    val lyricsUiState: LyricsUiState = LyricsUiState(),
    val recommendationBundle: RecommendationBundle = RecommendationBundle(),
    val smartPlaylists: List<SmartPlaylist> = emptyList(),
    val duplicateGroups: List<DownloadedDuplicateGroup> = emptyList(),
    val isScanningDuplicates: Boolean = false,
    val spotifyAuthState: SpotifyAuthUiState = SpotifyAuthUiState(),
    val popularAlbums: List<Album> = emptyList(),
    val newReleaseAlbums: List<Album> = emptyList(),
    val savedAlbums: List<Album> = emptyList(),
    val followedArtists: List<Artist> = emptyList(),
    val spotifyUserPlaylists: List<SpotifyRemotePlaylist> = emptyList(),
    val spotifyLikedTracks: List<Track> = emptyList(),
    val availableDevices: List<SpotifyDevice> = emptyList(),
    val isLoadingDevices: Boolean = false,
    val playbackState: PlaybackState = PlaybackState(),
    val aiState: AiAssistantUiState = AiAssistantUiState(),
    val pendingRestoreSession: RestoredSession? = null,
    val snackbarNotice: String? = null
) {
    val favoriteTracks: List<Track>
        get() {
            val allKnown = (downloadedTracks + allCatalogTracks + spotifyLikedTracks)
                .distinctBy { it.id }
            val raw = allKnown.filter { it.id in favoriteTrackIds }
            return FavoritesRepository.sortFavorites(raw, favoriteAddedAtMap, favoritesSortOption)
        }

    /**
     * Genuine on-device recommendations computed strictly from real listening history and favorites.
     */
    val recommendedTracks: List<Track>
        get() {
            val pool = if (isOnline) {
                (allCatalogTracks + downloadedTracks).distinctBy { it.id }
            } else {
                downloadedTracks
            }
            if (pool.isEmpty()) return emptyList()
            val historyIds = recentHistory.map { it.trackId }.toSet()
            val seedTracks = pool.filter { it.id in favoriteTrackIds || it.id in historyIds }
            if (seedTracks.isEmpty()) return emptyList()

            val preferredGenres = seedTracks.map { it.genre.lowercase() }.toSet()
            val preferredArtists = seedTracks.map { it.artistId }.toSet()

            return pool.sortedByDescending { track ->
                var score = 0
                if (track.genre.lowercase() in preferredGenres) score += 3
                if (track.artistId in preferredArtists) score += 2
                if (track.id in favoriteTrackIds) score += 2
                if (track.isDownloadedLocally) score += 1
                score
            }.take(10)
        }
}

private data class LiveCatalogData(
    val loadState: CatalogLoadState = CatalogLoadState.Idle,
    val liveTracks: List<Track> = emptyList(),
    val liveArtists: List<Artist> = emptyList(),
    val selectedGenre: String? = null,
    val genreTracks: List<Track> = emptyList(),
    val isLoadingGenre: Boolean = false,
    val searchUiState: OnlineSearchUiState = OnlineSearchUiState(),
    val artistProfileState: ArtistProfileUiState = ArtistProfileUiState(),
    val spotifyLibrary: SpotifyLibrarySnapshot = SpotifyLibrarySnapshot()
)

private data class LocalUiControls(
    val searchQuery: String = "",
    val searchFilter: SearchFilter = SearchFilter.ALL,
    val libraryCategory: LibraryCategory = LibraryCategory.PLAYLISTS,
    val librarySortOption: TrackSortOption = TrackSortOption.TITLE_ASC,
    val librarySourceFilter: SourceFilter = SourceFilter.ALL,
    val libraryInlineQuery: String = "",
    val favoritesSortOption: FavoritesSortOption = FavoritesSortOption.DATE_ADDED_DESC,
    val favoriteArtistIds: Set<String> = emptySet(),
    val unlikedSpotifyTrackIds: Set<String> = emptySet(),
    val lyricsUiState: LyricsUiState = LyricsUiState(),
    val duplicateGroups: List<DownloadedDuplicateGroup> = emptyList(),
    val isScanningDuplicates: Boolean = false,
    val spotifyAuthState: SpotifyAuthUiState = SpotifyAuthUiState(),
    val aiState: AiAssistantUiState = AiAssistantUiState(),
    val localNotice: String? = null
)

class MainUiViewModel(
    private val musicRepository: MusicRepository,
    private val onlineCatalogRepository: OnlineCatalogRepository,
    private val playlistRepository: PlaylistRepository,
    private val favoritesRepository: FavoritesRepository,
    private val historyRepository: HistoryRepository,
    private val lyricsRepository: LyricsRepository,
    private val recommendationRepository: RecommendationRepository,
    private val duplicateCleanupManager: DuplicateCleanupManager,
    private val downloadedTrackDao: DownloadedTrackDao,
    private val settingsRepository: SettingsRepository,
    private val permissionManager: PermissionManager,
    private val playbackManager: PlaybackManager,
    private val downloadManager: TrackDownloadManager,
    private val storageSpaceChecker: StorageSpaceChecker,
    private val networkConnectivity: NetworkConnectivity,
    private val spotifyAuthManager: SpotifyAuthManager? = null,
    private val spotifyProvider: SpotifyMusicProvider? = null,
    private val deezerProvider: DeezerWorldMusicProvider? = null,
    private val audiusProvider: AudiusMusicProvider? = null,
    private val geminiAiClient: GeminiAiClient? = null,
    private val songKnowledgeClient: SongKnowledgeAndTranslateClient? = null,
    private val searchDebounceMs: Long = 350L
) : ViewModel() {

    private val controls = MutableStateFlow(LocalUiControls())
    private val liveCatalog = MutableStateFlow(LiveCatalogData())
    private val completedDownloadEntities = MutableStateFlow<List<DownloadedTrackEntity>>(emptyList())

    private var searchJob: Job? = null
    private var genreJob: Job? = null
    private var artistJob: Job? = null
    private var lyricsJob: Job? = null
    private var duplicateScanJob: Job? = null
    private var aiJob: Job? = null
    private var aiDjJob: Job? = null
    private var aiTrackAnalysisJob: Job? = null

    private val userDataFlow = combine(
        settingsRepository.settings,
        favoritesRepository.favoriteAddedAtMap,
        historyRepository.observeHistory(500),
        musicRepository.recentSearchQueries,
        playlistRepository.playlists
    ) { settings, favAddedAtMap, history, searchQueries, userPlaylists ->
        UserDataSnapshot(settings, favAddedAtMap.keys, favAddedAtMap, history, searchQueries, userPlaylists)
    }

    private val playbackBundleFlow = combine(
        playbackManager.playbackState,
        playbackManager.playbackMessage,
        playbackManager.pendingRestoreSession,
        playbackManager.availableDevices,
        playbackManager.isLoadingDevices
    ) { playbackState, playbackMsg, restoreSession, devices, loadingDevices ->
        PlaybackBundle(playbackState, playbackMsg, restoreSession, devices, loadingDevices)
    }

    private val downloadBundleFlow = combine(
        onlineCatalogRepository.cachedTracks,
        downloadManager.downloadStates,
        networkConnectivity.isOnline
    ) { cachedTracks, downloadStates, isOnline ->
        DownloadBundle(
            cachedTracks = cachedTracks,
            downloadStates = downloadStates,
            isOnline = isOnline,
            usedBytes = storageSpaceChecker.getUsedDownloadsBytes(),
            availableBytes = storageSpaceChecker.getAvailableBytes()
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        liveCatalog,
        userDataFlow,
        controls,
        playbackBundleFlow,
        downloadBundleFlow
    ) { live, userData, ui, pb, dl ->
        val completedPaths = dl.downloadStates.values
            .filter { it.status == DownloadStatus.COMPLETED && !it.localFilePath.isNullOrBlank() }
            .associate { it.trackId to it }

        fun Track.withDownloadOverlay(): Track {
            val done = completedPaths[id]
            return if (done != null) {
                copy(localFilePath = done.localFilePath, fileSizeBytes = done.totalBytes)
            } else {
                copy(localFilePath = null)
            }
        }

        val overlaidLiveTracks = live.liveTracks
            .filter { it.sourceProvider == MusicSourceProvider.SPOTIFY }
            .map { it.withDownloadOverlay() }
        val overlaidLikedTracks = live.spotifyLibrary.likedTracks
            .map { it.withDownloadOverlay() }
        val overlaidRecentSpotifyTracks = live.spotifyLibrary.recentTracks
            .map { it.withDownloadOverlay() }
        val overlaidCachedTracks = dl.cachedTracks
            .filter { it.sourceProvider == MusicSourceProvider.SPOTIFY || it.id in completedPaths }
            .map { it.withDownloadOverlay() }
        val overlaidGenreTracks = live.genreTracks
            .filter { it.sourceProvider == MusicSourceProvider.SPOTIFY }
            .map { it.withDownloadOverlay() }

        val mergedAllTracks = (overlaidLiveTracks + overlaidLikedTracks + overlaidRecentSpotifyTracks + overlaidCachedTracks)
            .distinctBy { it.id }

        val trackById = mergedAllTracks.associateBy { it.id }

        val downloadedTracks = completedPaths.values.mapNotNull { state ->
            trackById[state.trackId]?.copy(
                localFilePath = state.localFilePath,
                fileSizeBytes = state.totalBytes
            )
        }

        val activeOrFailed = dl.downloadStates.values
            .filter {
                it.status == DownloadStatus.QUEUED ||
                    it.status == DownloadStatus.DOWNLOADING ||
                    it.status == DownloadStatus.FAILED ||
                    it.status == DownloadStatus.CANCELLED
            }
            .mapNotNull { state ->
                trackById[state.trackId]?.let { track -> track to state }
            }

        val likedIds = overlaidLikedTracks.map { it.id }.toSet()
        // Prioritize fresh global Spotify tracks (not already in Liked Songs) for Popular Tracks
        val worldCharts = (
            overlaidLiveTracks.filter { it.id !in likedIds } +
                overlaidLiveTracks.filter { it.id in likedIds }
            ).distinctBy { it.id }
        val audiusTrending = overlaidLiveTracks.filter {
            it.sourceProvider == MusicSourceProvider.JAMENDO ||
                it.sourceProvider == MusicSourceProvider.SOUNDCLOUD ||
                it.sourceProvider == MusicSourceProvider.AUDIUS
        }
        val archiveOpen = overlaidLiveTracks.filter { it.sourceProvider == MusicSourceProvider.INTERNET_ARCHIVE }
        val newest = overlaidLiveTracks
            .filter { it.dateAddedSec > 0L }
            .sortedByDescending { it.dateAddedSec }
            .ifEmpty { overlaidLiveTracks.take(10) }

        val localRecent = userData.history.mapNotNull { trackById[it.trackId] }
        val recentlyPlayed = (localRecent + overlaidRecentSpotifyTracks)
            .distinctBy { it.id }
            .take(15)

        // Derive fallback albums ONLY for real albums (not single tracks with album == title)
        val derivedMultiTrackAlbums = mergedAllTracks
            .filter {
                it.album.isNotBlank() &&
                    !it.album.equals(it.genre, ignoreCase = true) &&
                    !it.album.equals(it.title, ignoreCase = true)
            }
            .groupBy { it.albumId }
            .filter { (_, group) -> group.size >= 2 || group.first().album != group.first().title }
            .map { (albumId, group) ->
                val first = group.first()
                Album(
                    id = albumId,
                    title = first.album,
                    artistName = first.artist,
                    artistId = first.artistId,
                    year = 0,
                    trackCount = group.size,
                    artworkUri = first.artworkUrl,
                    isDemo = false,
                    accentColorHex = first.accentColorHex
                )
            }

        val allArtists = (live.spotifyLibrary.followedArtists + live.liveArtists + mergedAllTracks.groupBy { it.artistId }.map { (artistId, group) ->
            val first = group.first()
            Artist(
                id = artistId,
                name = first.artist,
                country = "",
                genre = first.genre,
                bio = "",
                region = first.regionTag,
                isDemo = false,
                accentColorHex = first.accentColorHex,
                secondaryColorHex = first.secondaryColorHex,
                artworkUrl = first.artworkUrl,
                sourceProvider = first.sourceProvider,
                trackCount = group.size
            )
        }).distinctBy { it.id }

        // Keep Popular Albums distinct from the top Popular Tracks carousel
        val topTrackAlbumIds = worldCharts.take(10).map { it.albumId }.toSet()
        val distinctPopularAlbums = (
            live.spotifyLibrary.popularAlbums +
                live.spotifyLibrary.newReleaseAlbums.filter { it.trackCount >= 4 } +
                live.spotifyLibrary.savedAlbums +
                derivedMultiTrackAlbums.filter { it.id !in topTrackAlbumIds }
            ).distinctBy { it.id }
            .ifEmpty {
                (live.spotifyLibrary.savedAlbums + live.spotifyLibrary.newReleaseAlbums + derivedMultiTrackAlbums)
                    .distinctBy { it.id }
            }

        val mergedAlbums = (
            live.spotifyLibrary.savedAlbums +
                live.spotifyLibrary.popularAlbums +
                live.spotifyLibrary.newReleaseAlbums +
                derivedMultiTrackAlbums
            ).distinctBy { it.id }

        // Search results strictly respect online vs offline availability!
        val effectiveSearchResults = if (ui.searchQuery.isBlank()) {
            SearchResults()
        } else if (!dl.isOnline) {
            LibrarySearchEngine.search(
                query = ui.searchQuery,
                filter = ui.searchFilter,
                tracks = downloadedTracks,
                artists = emptyList(),
                albums = emptyList(),
                playlists = userData.userPlaylists
            )
        } else {
            val remoteTracks = live.searchUiState.remoteTracks.map { it.withDownloadOverlay() }
            val matchedLocalPlaylists = userData.userPlaylists.filter { pl ->
                pl.name.contains(ui.searchQuery.trim(), ignoreCase = true) ||
                    pl.description.contains(ui.searchQuery.trim(), ignoreCase = true)
            }
            val matchedAlbums = (live.searchUiState.remoteAlbums + mergedAlbums.filter {
                it.title.contains(ui.searchQuery.trim(), ignoreCase = true) ||
                    it.artistName.contains(ui.searchQuery.trim(), ignoreCase = true)
            }).distinctBy { it.id }
            SearchResults(
                tracks = if (ui.searchFilter == SearchFilter.ALL || ui.searchFilter == SearchFilter.SONGS) remoteTracks else emptyList(),
                artists = if (ui.searchFilter == SearchFilter.ALL || ui.searchFilter == SearchFilter.ARTISTS) live.searchUiState.remoteArtists else emptyList(),
                albums = if (ui.searchFilter == SearchFilter.ALL || ui.searchFilter == SearchFilter.ALBUMS) matchedAlbums else emptyList(),
                playlists = if (ui.searchFilter == SearchFilter.ALL || ui.searchFilter == SearchFilter.PLAYLISTS) matchedLocalPlaylists else emptyList(),
                remotePlaylists = if (ui.searchFilter == SearchFilter.ALL || ui.searchFilter == SearchFilter.PLAYLISTS) live.searchUiState.remotePlaylists else emptyList(),
                podcasts = if (ui.searchFilter == SearchFilter.ALL || ui.searchFilter == SearchFilter.PODCASTS) live.searchUiState.remotePodcasts else emptyList()
            )
        }

        val resolvedArtistProfile = live.artistProfileState.copy(
            tracks = live.artistProfileState.tracks.map { it.withDownloadOverlay() }
        )

        val recommendations = recommendationRepository.computeRecommendations(
            catalogTracks = mergedAllTracks,
            history = userData.history,
            favoriteTrackIds = userData.favoriteIds,
            favoriteArtistIds = ui.favoriteArtistIds,
            currentTrack = pb.playbackState.currentTrack,
            isOnline = dl.isOnline
        )

        val smartPlaylists = SmartPlaylistGenerator.generateAll(
            catalogTracks = mergedAllTracks,
            downloadedTracks = downloadedTracks,
            history = userData.history,
            favoriteTrackIds = userData.favoriteIds,
            favoriteArtistIds = ui.favoriteArtistIds,
            recommendations = recommendations,
            isOnline = dl.isOnline
        )

        val effectiveFavoriteIds = (userData.favoriteIds + overlaidLikedTracks.map { it.id }) - ui.unlikedSpotifyTrackIds

        val computedTasteDna = PulseWaveAiEngine.computeTasteDna(
            allTracks = mergedAllTracks,
            favoriteIds = effectiveFavoriteIds,
            downloadedIds = downloadedTracks.map { it.id }.toSet(),
            history = userData.history,
            followedArtists = live.spotifyLibrary.followedArtists
        )
        val resolvedAiState = ui.aiState.copy(
            tasteDna = computedTasteDna,
            djTracks = ui.aiState.djTracks.map { it.withDownloadOverlay() },
            geminiKeyConfigured = userData.settings.geminiApiKey.isNotBlank()
        )

        MainUiState(
            settings = userData.settings,
            isOnline = dl.isOnline,
            catalogLoadState = if (!dl.isOnline && overlaidLiveTracks.isEmpty()) CatalogLoadState.Offline else live.loadState,
            allCatalogTracks = mergedAllTracks,
            worldChartTracks = worldCharts,
            audiusTrendingTracks = audiusTrending,
            archiveOpenTracks = archiveOpen,
            newestTracks = newest,
            genreTracks = overlaidGenreTracks,
            selectedHomeGenre = live.selectedGenre,
            isLoadingGenre = live.isLoadingGenre,
            downloadedTracks = downloadedTracks,
            downloadStates = dl.downloadStates,
            activeOrFailedDownloads = activeOrFailed,
            usedDownloadBytes = dl.usedBytes,
            availableStorageBytes = dl.availableBytes,
            artists = allArtists,
            albums = mergedAlbums,
            userPlaylists = userData.userPlaylists,
            genresAndMoods = musicRepository.genresAndMoods,
            favoriteTrackIds = effectiveFavoriteIds,
            favoriteAddedAtMap = userData.favoriteAddedAtMap,
            favoritesSortOption = ui.favoritesSortOption,
            favoriteArtistIds = ui.favoriteArtistIds,
            recentHistory = userData.history,
            recentlyPlayedTracks = recentlyPlayed,
            searchHistory = userData.searchQueries,
            searchQuery = ui.searchQuery,
            searchFilter = ui.searchFilter,
            searchUiState = live.searchUiState.copy(isOfflineSearch = !dl.isOnline),
            searchResults = effectiveSearchResults,
            libraryCategory = ui.libraryCategory,
            librarySortOption = ui.librarySortOption,
            librarySourceFilter = ui.librarySourceFilter,
            libraryInlineQuery = ui.libraryInlineQuery,
            artistProfileState = resolvedArtistProfile,
            lyricsUiState = ui.lyricsUiState,
            recommendationBundle = recommendations,
            smartPlaylists = smartPlaylists,
            duplicateGroups = ui.duplicateGroups,
            isScanningDuplicates = ui.isScanningDuplicates,
            spotifyAuthState = ui.spotifyAuthState,
            popularAlbums = distinctPopularAlbums,
            newReleaseAlbums = live.spotifyLibrary.newReleaseAlbums,
            savedAlbums = live.spotifyLibrary.savedAlbums,
            followedArtists = live.spotifyLibrary.followedArtists,
            spotifyUserPlaylists = live.spotifyLibrary.userPlaylists,
            spotifyLikedTracks = overlaidLikedTracks,
            availableDevices = pb.availableDevices,
            isLoadingDevices = pb.isLoadingDevices,
            playbackState = pb.playbackState,
            aiState = resolvedAiState,
            pendingRestoreSession = pb.restoreSession,
            snackbarNotice = pb.playbackMessage ?: ui.localNotice
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState(
            genresAndMoods = musicRepository.genresAndMoods,
            isOnline = networkConnectivity.isOnlineNow(),
            catalogLoadState = if (networkConnectivity.isOnlineNow()) CatalogLoadState.Loading else CatalogLoadState.Offline,
            usedDownloadBytes = storageSpaceChecker.getUsedDownloadsBytes(),
            availableStorageBytes = storageSpaceChecker.getAvailableBytes()
        )
    )

    init {
        loadOnlineCatalog()

        // Re-fetch online catalog automatically if device comes back online while catalog is empty
        viewModelScope.launch {
            networkConnectivity.isOnline.collect { online ->
                if (online && liveCatalog.value.liveTracks.isEmpty() && liveCatalog.value.loadState !is CatalogLoadState.Loading) {
                    loadOnlineCatalog()
                }
            }
        }

        // Offer non-intrusive session restoration from cached/downloaded tracks
        viewModelScope.launch {
            onlineCatalogRepository.cachedTracks.collect { cached ->
                if (cached.isNotEmpty()) {
                    playbackManager.checkAndOfferSessionRestore(cached)
                }
            }
        }

        // Keep completed downloads synced for on-device duplicate scanning (strictly app downloads only)
        viewModelScope.launch {
            downloadedTrackDao.observeCompletedDownloads().collect { entities ->
                completedDownloadEntities.value = entities
                scanDownloadedDuplicates()
            }
        }

        // Restore persisted Spotify PKCE session and keep UI state synced
        spotifyAuthManager?.let { auth ->
            viewModelScope.launch {
                auth.restoreSession()
                if (auth.isConnected) {
                    val autoConnect = runCatching { settingsRepository.settings.first().autoConnectSpotify }.getOrDefault(true)
                    if (autoConnect) {
                        auth.refreshUserProfile()
                        loadOnlineCatalog()
                        loadSpotifyLibrarySnapshot()
                        playbackManager.refreshSpotifyDevices()
                        playbackManager.syncLiveSpotifyPlaybackState()
                    }
                }
            }
            viewModelScope.launch {
                auth.authState.collect { st ->
                    controls.update { it.copy(spotifyAuthState = st) }
                }
            }
        }
    }

    fun loadSpotifyLibrarySnapshot() {
        val provider = spotifyProvider ?: return
        if (spotifyAuthManager?.isConnected != true) return
        viewModelScope.launch {
            val snapshot = provider.fetchLibrarySnapshot()
            liveCatalog.update { it.copy(spotifyLibrary = snapshot) }
            // Persist liked and recent tracks in Room cache so favorites & playlists never lose metadata
            onlineCatalogRepository.cacheTracks(snapshot.likedTracks + snapshot.recentTracks)
        }
    }

    fun refreshSpotifyDevices() = playbackManager.refreshSpotifyDevices()

    fun selectSpotifyDevice(deviceId: String) = playbackManager.selectSpotifyDevice(deviceId)

    fun playSpotifyAlbum(album: Album) {
        val cached = uiState.value.allCatalogTracks.filter { it.albumId == album.id }
        if (cached.size >= 2) {
            selectTrackList(cached)
            return
        }
        val provider = spotifyProvider
        if (provider != null && album.id.startsWith("spotify_alb_")) {
            viewModelScope.launch {
                val tracks = provider.fetchAlbumTracks(album)
                if (tracks.isNotEmpty()) {
                    onlineCatalogRepository.cacheTracks(tracks)
                    selectTrackList(tracks)
                } else if (cached.isNotEmpty()) {
                    selectTrackList(cached)
                } else {
                    val rawId = album.id.removePrefix("spotify_alb_")
                    playbackManager.playSpotifyContextUri("spotify:album:$rawId", album.title, "album")
                }
            }
        } else if (cached.isNotEmpty()) {
            selectTrackList(cached)
        }
    }

    fun playSpotifyRemotePlaylist(playlist: SpotifyRemotePlaylist) {
        val provider = spotifyProvider
        if (provider != null) {
            viewModelScope.launch {
                val tracks = provider.fetchRemotePlaylistTracks(playlist.id)
                if (tracks.isNotEmpty()) {
                    onlineCatalogRepository.cacheTracks(tracks)
                    selectTrackList(tracks)
                } else if (playlist.uri.isNotBlank()) {
                    playbackManager.playSpotifyContextUri(playlist.uri, playlist.name, "playlist")
                }
            }
        } else if (playlist.uri.isNotBlank()) {
            playbackManager.playSpotifyContextUri(playlist.uri, playlist.name, "playlist")
        }
    }

    fun playSpotifyPodcast(show: SpotifyPodcastShow) {
        if (show.uri.isNotBlank()) {
            playbackManager.playSpotifyContextUri(show.uri, show.name, "show")
        }
    }

    fun setAutoConnectSpotify(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoConnectSpotify(enabled) }
    }

    suspend fun buildSpotifyAuthUrl(): String? = spotifyAuthManager?.buildAuthorizationUrl()

    fun handleSpotifyAuthCallback(callbackUri: String) {
        val auth = spotifyAuthManager ?: return
        viewModelScope.launch {
            val result = auth.handleAuthCallback(callbackUri)
            result.onSuccess { userName ->
                controls.update { it.copy(localNotice = "Spotify подключён: $userName", unlikedSpotifyTrackIds = emptySet()) }
                loadOnlineCatalog()
                loadSpotifyLibrarySnapshot()
                playbackManager.refreshSpotifyDevices()
                playbackManager.syncLiveSpotifyPlaybackState()
            }.onFailure { err ->
                controls.update { it.copy(localNotice = err.message ?: "Не удалось войти в Spotify.") }
            }
        }
    }

    fun disconnectSpotify() {
        val auth = spotifyAuthManager ?: return
        viewModelScope.launch {
            auth.disconnect()
            liveCatalog.update { it.copy(spotifyLibrary = SpotifyLibrarySnapshot()) }
            controls.update { it.copy(localNotice = "Аккаунт Spotify отключён.") }
            loadOnlineCatalog()
        }
    }

    fun scanDownloadedDuplicates() {
        duplicateScanJob?.cancel()
        duplicateScanJob = viewModelScope.launch {
            controls.update { it.copy(isScanningDuplicates = true) }
            val entities = completedDownloadEntities.value
            val snapshot = uiState.value
            val tracksById = (snapshot.downloadedTracks + snapshot.allCatalogTracks).associateBy { it.id }
            val activeQueueIds = buildSet {
                snapshot.playbackState.currentTrack?.id?.let { add(it) }
                snapshot.playbackState.queue.forEach { add(it.id) }
            }
            val groups = withContext(Dispatchers.IO) {
                DownloadedDuplicateDetector.detectDuplicates(
                    downloadedEntities = entities,
                    tracksById = tracksById,
                    activeQueueTrackIds = activeQueueIds,
                    favoriteTrackIds = snapshot.favoriteTrackIds
                )
            }
            controls.update {
                it.copy(
                    duplicateGroups = groups,
                    isScanningDuplicates = false
                )
            }
        }
    }

    fun deleteDuplicateCopies(group: DownloadedDuplicateGroup, trackIdsToDelete: Set<String>) {
        viewModelScope.launch {
            val pb = playbackManager.playbackState.value
            val activeQueueIds = buildSet {
                pb.currentTrack?.id?.let { add(it) }
                pb.queue.forEach { add(it.id) }
            }
            when (val res = duplicateCleanupManager.deleteSelectedCopies(group, trackIdsToDelete, activeQueueIds)) {
                is DuplicateDeleteResult.Success -> {
                    val freedFormatted = StorageSpaceChecker.formatBytes(res.freedBytes)
                    controls.update {
                        it.copy(localNotice = "Удалено копий: ${res.deletedTrackIds.size} (освобождено $freedFormatted).")
                    }
                    scanDownloadedDuplicates()
                }
                is DuplicateDeleteResult.Blocked -> {
                    controls.update { it.copy(localNotice = res.reason) }
                }
            }
        }
    }

    fun startSleepTimerMinutes(minutes: Int) {
        if (!playbackManager.startSleepTimerMinutes(minutes)) {
            controls.update { it.copy(localNotice = "Укажите время от 1 до 480 минут.") }
        }
    }

    fun setSleepTimerEndOfTrack() = playbackManager.setSleepTimerEndOfTrack()

    fun cancelSleepTimer() = playbackManager.cancelSleepTimer()

    fun optionalNotificationPermissions(): Array<String> =
        permissionManager.optionalNotificationPermissions()

    fun loadOnlineCatalog() {
        viewModelScope.launch {
            if (!networkConnectivity.isOnlineNow()) {
                liveCatalog.update { it.copy(loadState = CatalogLoadState.Offline) }
                return@launch
            }
            if (spotifyAuthManager != null && !spotifyAuthManager.isConnected) {
                liveCatalog.update { it.copy(loadState = CatalogLoadState.Idle, liveTracks = emptyList(), liveArtists = emptyList()) }
                return@launch
            }
            liveCatalog.update { it.copy(loadState = CatalogLoadState.Loading) }
            when (val res = onlineCatalogRepository.fetchTrending(limitPerProvider = 20)) {
                is OnlineResult.Success -> {
                    liveCatalog.update {
                        it.copy(
                            loadState = CatalogLoadState.Loaded(res.warningMessage),
                            liveTracks = res.data.tracks,
                            liveArtists = res.data.artists
                        )
                    }
                }
                is OnlineResult.NetworkUnavailable -> {
                    liveCatalog.update { it.copy(loadState = CatalogLoadState.Offline) }
                }
                is OnlineResult.Error -> {
                    liveCatalog.update { it.copy(loadState = CatalogLoadState.Error(res.userMessage)) }
                }
            }
        }
    }

    fun selectHomeGenre(genre: String?) {
        genreJob?.cancel()
        if (genre == null || genre == liveCatalog.value.selectedGenre) {
            liveCatalog.update { it.copy(selectedGenre = null, genreTracks = emptyList(), isLoadingGenre = false) }
            return
        }
        liveCatalog.update { it.copy(selectedGenre = genre, isLoadingGenre = true) }
        genreJob = viewModelScope.launch {
            when (val res = onlineCatalogRepository.fetchByGenre(genre, limitPerProvider = 15)) {
                is OnlineResult.Success -> {
                    liveCatalog.update {
                        it.copy(genreTracks = res.data.tracks, isLoadingGenre = false)
                    }
                }
                is OnlineResult.NetworkUnavailable -> {
                    liveCatalog.update { it.copy(genreTracks = emptyList(), isLoadingGenre = false) }
                    controls.update { it.copy(localNotice = "Нет интернета для загрузки жанра «$genre».") }
                }
                is OnlineResult.Error -> {
                    liveCatalog.update { it.copy(genreTracks = emptyList(), isLoadingGenre = false) }
                    controls.update { it.copy(localNotice = res.userMessage) }
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        controls.update { it.copy(searchQuery = query) }
        searchJob?.cancel()

        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            liveCatalog.update {
                it.copy(searchUiState = OnlineSearchUiState(isOfflineSearch = !networkConnectivity.isOnlineNow()))
            }
            return
        }

        if (!networkConnectivity.isOnlineNow()) {
            liveCatalog.update {
                it.copy(searchUiState = OnlineSearchUiState(isSearching = false, isOfflineSearch = true))
            }
            return
        }

        searchJob = viewModelScope.launch {
            liveCatalog.update {
                it.copy(searchUiState = it.searchUiState.copy(isSearching = true, errorMessage = null, isOfflineSearch = false))
            }
            delay(searchDebounceMs)
            executeOnlineSearch(trimmed)
        }
    }

    fun submitSearchQuery(query: String = controls.value.searchQuery) {
        val trimmed = query.trim()
        controls.update { it.copy(searchQuery = trimmed) }
        if (trimmed.isEmpty()) return

        viewModelScope.launch { musicRepository.saveSearchQuery(trimmed) }
        searchJob?.cancel()

        if (!networkConnectivity.isOnlineNow()) {
            liveCatalog.update {
                it.copy(searchUiState = OnlineSearchUiState(isSearching = false, isOfflineSearch = true))
            }
            return
        }

        searchJob = viewModelScope.launch {
            liveCatalog.update {
                it.copy(searchUiState = it.searchUiState.copy(isSearching = true, errorMessage = null, isOfflineSearch = false))
            }
            executeOnlineSearch(trimmed)
        }
    }

    private suspend fun executeOnlineSearch(query: String) {
        when (val res = onlineCatalogRepository.searchOnline(query, limitPerProvider = 20)) {
            is OnlineResult.Success -> {
                liveCatalog.update {
                    it.copy(
                        searchUiState = OnlineSearchUiState(
                            isSearching = false,
                            isOfflineSearch = false,
                            errorMessage = res.warningMessage,
                            remoteTracks = res.data.tracks,
                            remoteArtists = res.data.artists,
                            remoteAlbums = res.data.albums,
                            remotePlaylists = res.data.remotePlaylists,
                            remotePodcasts = res.data.podcasts
                        )
                    )
                }
            }
            is OnlineResult.NetworkUnavailable -> {
                liveCatalog.update {
                    it.copy(
                        searchUiState = OnlineSearchUiState(
                            isSearching = false,
                            isOfflineSearch = true,
                            remoteTracks = emptyList(),
                            remoteArtists = emptyList()
                        )
                    )
                }
            }
            is OnlineResult.Error -> {
                liveCatalog.update {
                    it.copy(
                        searchUiState = OnlineSearchUiState(
                            isSearching = false,
                            isOfflineSearch = false,
                            errorMessage = res.userMessage,
                            remoteTracks = emptyList(),
                            remoteArtists = emptyList()
                        )
                    )
                }
            }
        }
    }

    fun loadArtistProfile(artistId: String) {
        artistJob?.cancel()
        val currentSnapshot = uiState.value
        val existingArtist = (currentSnapshot.artists + currentSnapshot.searchResults.artists + currentSnapshot.followedArtists)
            .firstOrNull { it.id == artistId }
        val existingTracks = (currentSnapshot.downloadedTracks + currentSnapshot.allCatalogTracks + currentSnapshot.searchResults.tracks)
            .distinctBy { it.id }
            .filter {
                it.artistId == artistId ||
                    (existingArtist != null && it.artist.contains(existingArtist.name, ignoreCase = true))
            }
        val existingAlbums = (currentSnapshot.albums + currentSnapshot.popularAlbums + currentSnapshot.savedAlbums)
            .distinctBy { it.id }
            .filter {
                it.artistId == artistId ||
                    (existingArtist != null && it.artistName.contains(existingArtist.name, ignoreCase = true))
            }

        val providerType = existingArtist?.sourceProvider ?: when {
            artistId.startsWith("spotify_artist_") -> MusicSourceProvider.SPOTIFY
            artistId.startsWith("deezer_artist_") -> MusicSourceProvider.DEEZER
            artistId.startsWith("sc_user_") -> MusicSourceProvider.SOUNDCLOUD
            artistId.startsWith("audius_user_") -> MusicSourceProvider.AUDIUS
            artistId.startsWith("jamendo_artist_") -> MusicSourceProvider.JAMENDO
            else -> MusicSourceProvider.SPOTIFY
        }

        liveCatalog.update {
            it.copy(
                artistProfileState = ArtistProfileUiState(
                    artistId = artistId,
                    artist = existingArtist,
                    tracks = existingTracks,
                    albums = existingAlbums,
                    isLoading = networkConnectivity.isOnlineNow() && providerType != MusicSourceProvider.INTERNET_ARCHIVE,
                    errorMessage = null
                )
            )
        }

        if (!networkConnectivity.isOnlineNow() || providerType == MusicSourceProvider.INTERNET_ARCHIVE) {
            return
        }

        artistJob = viewModelScope.launch {
            when (val res = onlineCatalogRepository.fetchArtistProfile(providerType, artistId)) {
                is OnlineResult.Success -> {
                    val (artist, tracks) = res.data
                    val fetchedAlbums = if (providerType == MusicSourceProvider.SPOTIFY && spotifyProvider != null) {
                        spotifyProvider.fetchArtistAlbums(artist.id, artist.name)
                    } else {
                        emptyList()
                    }
                    val combinedAlbums = (fetchedAlbums + existingAlbums).distinctBy { it.id }
                    liveCatalog.update {
                        it.copy(
                            artistProfileState = ArtistProfileUiState(
                                artistId = artistId,
                                artist = artist,
                                tracks = tracks.ifEmpty { existingTracks },
                                albums = combinedAlbums,
                                isLoading = false,
                                errorMessage = null
                            )
                        )
                    }
                }
                is OnlineResult.NetworkUnavailable -> {
                    liveCatalog.update {
                        it.copy(
                            artistProfileState = it.artistProfileState.copy(
                                isLoading = false,
                                errorMessage = if (existingTracks.isEmpty()) "Нет подключения к интернету." else null
                            )
                        )
                    }
                }
                is OnlineResult.Error -> {
                    // Fallback: if Spotify artist endpoint failed (e.g. hashed ID), search by primary artist name so page is never empty!
                    val fallbackName = existingArtist?.name?.split(",")?.firstOrNull()?.trim()
                    if (providerType == MusicSourceProvider.SPOTIFY && !fallbackName.isNullOrBlank()) {
                        val searchFallback = onlineCatalogRepository.searchOnline(fallbackName, limitPerProvider = 20)
                        val fbTracks = if (searchFallback is OnlineResult.Success) {
                            searchFallback.data.tracks.filter { it.artist.contains(fallbackName, ignoreCase = true) }
                                .ifEmpty { searchFallback.data.tracks.take(12) }
                        } else emptyList()
                        val fbArtist = if (searchFallback is OnlineResult.Success) {
                            searchFallback.data.artists.firstOrNull { it.name.equals(fallbackName, ignoreCase = true) }
                                ?: existingArtist
                        } else existingArtist
                        val fbAlbums = if (searchFallback is OnlineResult.Success) {
                            (searchFallback.data.albums + existingAlbums).distinctBy { it.id }
                        } else existingAlbums

                        liveCatalog.update {
                            it.copy(
                                artistProfileState = ArtistProfileUiState(
                                    artistId = artistId,
                                    artist = fbArtist,
                                    tracks = fbTracks.ifEmpty { existingTracks },
                                    albums = fbAlbums,
                                    isLoading = false,
                                    errorMessage = if (fbTracks.isEmpty() && existingTracks.isEmpty()) res.userMessage else null
                                )
                            )
                        }
                    } else {
                        liveCatalog.update {
                            it.copy(
                                artistProfileState = it.artistProfileState.copy(
                                    isLoading = false,
                                    errorMessage = if (existingTracks.isEmpty()) res.userMessage else null
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    fun setSearchFilter(filter: SearchFilter) {
        controls.update { it.copy(searchFilter = filter) }
    }

    fun saveSearchQueryOnly(query: String) {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            viewModelScope.launch { musicRepository.saveSearchQuery(trimmed) }
        }
    }

    fun removeSearchHistoryItem(query: String) {
        viewModelScope.launch { musicRepository.removeSearchQuery(query) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { musicRepository.clearSearchHistory() }
    }

    fun applyGenreSearch(genreName: String) {
        controls.update { it.copy(searchFilter = SearchFilter.ALL) }
        submitSearchQuery(genreName)
    }

    fun selectLibraryCategory(category: LibraryCategory) {
        controls.update { it.copy(libraryCategory = category) }
    }

    fun setLibrarySortOption(option: TrackSortOption) {
        controls.update { it.copy(librarySortOption = option) }
    }

    fun setLibrarySourceFilter(filter: SourceFilter) {
        controls.update { it.copy(librarySourceFilter = filter) }
    }

    fun updateLibraryInlineQuery(query: String) {
        controls.update { it.copy(libraryInlineQuery = query) }
    }

    fun refreshCatalogAndDownloads() {
        viewModelScope.launch {
            downloadManager.syncAndValidateStoredDownloads()
        }
        loadOnlineCatalog()
        loadSpotifyLibrarySnapshot()
        playbackManager.refreshSpotifyDevices()
    }

    fun startDownload(track: Track) {
        if (track.isDownloadedLocally) {
            controls.update { it.copy(localNotice = "Трек «${track.title}» уже скачан.") }
            return
        }
        if (track.isDownloadable && !track.downloadUrl.isNullOrBlank()) {
            downloadManager.startDownload(track)
            return
        }
        if (!networkConnectivity.isOnlineNow()) {
            controls.update { it.copy(localNotice = "Нет подключения к интернету для скачивания.") }
            return
        }
        viewModelScope.launch {
            val resolved = resolveLegalDownloadableTrack(track)
            if (resolved != null) {
                onlineCatalogRepository.cacheTracks(listOf(resolved))
                downloadManager.startDownload(resolved)
                controls.update { it.copy(localNotice = "Скачивание «${track.title}» начато.") }
            } else {
                controls.update { it.copy(localNotice = "Не удалось найти аудиофайл для скачивания «${track.title}».") }
            }
        }
    }

    fun downloadAllFavorites() {
        val favorites = uiState.value.favoriteTracks
        if (favorites.isEmpty()) {
            controls.update { it.copy(localNotice = "Нет любимых треков для скачивания.") }
            return
        }
        downloadTrackBatch(favorites, "Любимые треки")
    }

    fun downloadPlaylist(playlist: Playlist) {
        val snap = uiState.value
        val byId = (
            snap.downloadedTracks +
                snap.allCatalogTracks +
                snap.spotifyLikedTracks +
                snap.recentlyPlayedTracks +
                snap.searchUiState.remoteTracks
            ).associateBy { it.id }
        val tracks = playlist.trackIds.mapNotNull { byId[it] }
        if (tracks.isEmpty()) {
            controls.update { it.copy(localNotice = "В плейлисте «${playlist.name}» пока нет треков.") }
            return
        }
        downloadTrackBatch(tracks, "плейлист «${playlist.name}»")
    }

    fun downloadRemotePlaylist(playlist: SpotifyRemotePlaylist) {
        val provider = spotifyProvider
        if (provider == null) {
            controls.update { it.copy(localNotice = "Войдите в Spotify для скачивания плейлиста.") }
            return
        }
        if (!networkConnectivity.isOnlineNow()) {
            controls.update { it.copy(localNotice = "Нет интернета для загрузки плейлиста.") }
            return
        }
        viewModelScope.launch {
            controls.update { it.copy(localNotice = "Подготовка плейлиста «${playlist.name}» к скачиванию…") }
            val tracks = provider.fetchRemotePlaylistTracks(playlist.id)
            if (tracks.isEmpty()) {
                controls.update { it.copy(localNotice = "Не удалось получить треки плейлиста «${playlist.name}».") }
            } else {
                onlineCatalogRepository.cacheTracks(tracks)
                downloadTrackBatch(tracks, "плейлист «${playlist.name}»")
            }
        }
    }

    private fun downloadTrackBatch(tracks: List<Track>, label: String) {
        if (!networkConnectivity.isOnlineNow()) {
            controls.update { it.copy(localNotice = "Нет подключения к интернету для скачивания.") }
            return
        }
        val states = uiState.value.downloadStates
        val pending = tracks.filter { t ->
            !t.isDemo &&
                !t.isDownloadedLocally &&
                states[t.id]?.status != DownloadStatus.COMPLETED &&
                states[t.id]?.status != DownloadStatus.DOWNLOADING &&
                states[t.id]?.status != DownloadStatus.QUEUED
        }.take(25)

        if (pending.isEmpty()) {
            controls.update { it.copy(localNotice = "Все треки из «$label» уже скачаны!") }
            return
        }

        controls.update { it.copy(localNotice = "Скачивание: $label (${pending.size} тр.)…") }
        viewModelScope.launch {
            var startedCount = 0
            for (track in pending) {
                val target = if (track.isDownloadable && !track.downloadUrl.isNullOrBlank()) {
                    track
                } else {
                    resolveLegalDownloadableTrack(track)
                }
                if (target != null) {
                    onlineCatalogRepository.cacheTracks(listOf(target))
                    downloadManager.startDownload(target)
                    startedCount++
                }
            }
            if (startedCount == 0) {
                controls.update { it.copy(localNotice = "Не удалось подобрать аудиофайлы для скачивания.") }
            } else {
                controls.update { it.copy(localNotice = "В загрузку добавлено треков: $startedCount (раздел «Скачанные»).") }
            }
        }
    }

    private suspend fun resolveLegalDownloadableTrack(track: Track): Track? = withContext(Dispatchers.IO) {
        val (cleanTitle, cleanArtist) = LrclibResponseParser.cleanQueryMetadata(track.title, track.artist)
        val primaryArtist = cleanArtist.split(",", "&").firstOrNull()?.trim().orEmpty()
        val query = "$cleanTitle $primaryArtist".trim()
        if (query.isBlank()) return@withContext null

        // 1) Official public Deezer API legal HTTPS MP3 preview
        val deezerCandidate = deezerProvider?.let { dz ->
            val res = runCatching { dz.search(query, limit = 5) }.getOrNull()
            if (res is OnlineResult.Success) {
                res.data.tracks.firstOrNull { cand ->
                    val url = cand.downloadUrl ?: cand.streamUrl
                    url.startsWith("http") &&
                        (cand.title.contains(cleanTitle, ignoreCase = true) || cleanTitle.contains(cand.title, ignoreCase = true))
                } ?: res.data.tracks.firstOrNull { (it.downloadUrl ?: it.streamUrl).startsWith("http") }
            } else null
        }
        val deezerUrl = deezerCandidate?.downloadUrl?.takeIf { it.startsWith("http") }
            ?: deezerCandidate?.streamUrl?.takeIf { it.startsWith("http") }
        if (deezerUrl != null) {
            return@withContext track.copy(
                downloadUrl = deezerUrl,
                isDownloadable = true,
                licenseName = "Offline Preview (Deezer)"
            )
        }

        // 2) Fallback: open-licensed Audius catalog
        val audiusCandidate = audiusProvider?.let { au ->
            val res = runCatching { au.search(query, limit = 3) }.getOrNull()
            if (res is OnlineResult.Success) {
                res.data.tracks.firstOrNull { (it.downloadUrl ?: it.streamUrl).startsWith("http") }
            } else null
        }
        val audiusUrl = audiusCandidate?.downloadUrl?.takeIf { it.startsWith("http") }
            ?: audiusCandidate?.streamUrl?.takeIf { it.startsWith("http") }
        if (audiusUrl != null) {
            return@withContext track.copy(
                downloadUrl = audiusUrl,
                isDownloadable = true,
                licenseName = "Offline Audio (Audius)"
            )
        }

        null
    }

    fun cancelDownload(trackId: String) = downloadManager.cancelDownload(trackId)

    fun retryDownload(track: Track) = startDownload(track)

    fun deleteDownload(trackId: String) {
        viewModelScope.launch {
            downloadManager.deleteDownload(trackId)
            controls.update { it.copy(localNotice = "Скачанный файл удалён из памяти приложения.") }
        }
    }

    fun toggleFavoriteTrack(trackId: String) {
        viewModelScope.launch {
            val snap = uiState.value
            val isCurrentlyFavorite = trackId in snap.favoriteTrackIds
            val isSpotifyLiked = snap.spotifyLikedTracks.any { it.id == trackId }

            // Cache track metadata before favoriting so it never disappears across restarts
            val knownTrack = (
                snap.allCatalogTracks +
                    snap.searchUiState.remoteTracks +
                    snap.artistProfileState.tracks +
                    snap.playbackState.queue +
                    snap.spotifyLikedTracks
                ).firstOrNull { it.id == trackId }
            if (knownTrack != null && !isCurrentlyFavorite) {
                onlineCatalogRepository.cacheTracks(listOf(knownTrack))
            }

            if (isCurrentlyFavorite) {
                if (isSpotifyLiked) {
                    controls.update { it.copy(unlikedSpotifyTrackIds = it.unlikedSpotifyTrackIds + trackId) }
                }
                if (favoritesRepository.favoriteTrackIds.first().contains(trackId)) {
                    favoritesRepository.toggleFavoriteById(trackId)
                }
                spotifyProvider?.setTrackSaved(trackId, saved = false)
            } else {
                controls.update { it.copy(unlikedSpotifyTrackIds = it.unlikedSpotifyTrackIds - trackId) }
                if (!favoritesRepository.favoriteTrackIds.first().contains(trackId)) {
                    favoritesRepository.toggleFavoriteById(trackId)
                }
                spotifyProvider?.setTrackSaved(trackId, saved = true)
            }
        }
    }

    fun setFavoritesSortOption(option: FavoritesSortOption) {
        controls.update { it.copy(favoritesSortOption = option) }
    }

    fun clearListeningHistory() {
        viewModelScope.launch {
            historyRepository.clearHistory()
            controls.update { it.copy(localNotice = "История прослушивания очищена.") }
        }
    }

    fun loadLyricsForCurrentTrack(forceRefresh: Boolean = false) {
        val track = playbackManager.playbackState.value.currentTrack
        lyricsJob?.cancel()
        if (track == null || track.isDemo) {
            controls.update { it.copy(lyricsUiState = LyricsUiState(trackId = track?.id)) }
            return
        }
        lyricsJob = viewModelScope.launch {
            controls.update {
                it.copy(lyricsUiState = LyricsUiState(trackId = track.id, isLoading = true))
            }
            when (val outcome = lyricsRepository.getOrFetchLyrics(track, forceRemoteRefresh = forceRefresh)) {
                is LyricsLoadOutcome.Available -> {
                    controls.update {
                        it.copy(lyricsUiState = LyricsUiState(trackId = track.id, lyrics = outcome.lyrics, isLoading = false))
                    }
                }
                is LyricsLoadOutcome.Unavailable -> {
                    controls.update {
                        it.copy(lyricsUiState = LyricsUiState(trackId = track.id, lyrics = null, isLoading = false))
                    }
                }
                is LyricsLoadOutcome.Error -> {
                    controls.update {
                        it.copy(lyricsUiState = LyricsUiState(trackId = track.id, lyrics = null, isLoading = false, errorMessage = outcome.message))
                    }
                }
            }
        }
    }

    fun saveManualLyrics(rawText: String, offsetMs: Long = 0L) {
        val track = playbackManager.playbackState.value.currentTrack ?: return
        if (track.isDemo) return
        viewModelScope.launch {
            val saved = lyricsRepository.saveManualLyrics(track.id, rawText, offsetMs)
            controls.update {
                it.copy(
                    lyricsUiState = LyricsUiState(trackId = track.id, lyrics = saved, isLoading = false),
                    localNotice = if (saved != null) "Текст песни сохранён." else "Текст песни удалён."
                )
            }
        }
    }

    fun adjustLyricsOffset(newOffsetMs: Long) {
        val track = playbackManager.playbackState.value.currentTrack ?: return
        val current = controls.value.lyricsUiState.lyrics ?: return
        val clamped = newOffsetMs.coerceIn(-10_000L, 10_000L)
        viewModelScope.launch {
            lyricsRepository.updateSyncOffset(track.id, clamped)
            controls.update {
                it.copy(
                    lyricsUiState = it.lyricsUiState.copy(
                        lyrics = current.copy(offsetMs = clamped)
                    )
                )
            }
        }
    }

    fun stampLyricsLineTimestamp(lineIndex: Int, positionMs: Long) {
        val track = playbackManager.playbackState.value.currentTrack ?: return
        val current = controls.value.lyricsUiState.lyrics ?: return
        val nonBlankRaw = current.rawText.lines().filter { it.isNotBlank() }.joinToString("\n")
        val updatedRaw = LrcParser.stampLineWithTimestamp(nonBlankRaw, lineIndex, positionMs)
        saveManualLyrics(updatedRaw, current.offsetMs)
    }

    fun searchLyricsCandidates(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            controls.update {
                it.copy(lyricsUiState = it.lyricsUiState.copy(searchCandidates = emptyList(), isSearchingCandidates = false))
            }
            return
        }
        viewModelScope.launch {
            controls.update {
                it.copy(lyricsUiState = it.lyricsUiState.copy(isSearchingCandidates = true))
            }
            val found = lyricsRepository.searchRemoteCandidates(trimmed)
            controls.update {
                it.copy(
                    lyricsUiState = it.lyricsUiState.copy(
                        searchCandidates = found,
                        isSearchingCandidates = false
                    )
                )
            }
        }
    }

    fun applyLyricsCandidate(candidate: LyricsSearchCandidate) {
        val track = playbackManager.playbackState.value.currentTrack ?: return
        if (track.isDemo) return
        viewModelScope.launch {
            val saved = lyricsRepository.applySearchCandidate(track.id, candidate)
            controls.update {
                it.copy(
                    lyricsUiState = LyricsUiState(trackId = track.id, lyrics = saved, isLoading = false),
                    localNotice = if (saved != null) "Субтитры «${candidate.trackName}» применены." else null
                )
            }
        }
    }

    fun createPlaylist(name: String, description: String = "", coverColorHex: Long = 0xFF1ED760) {
        viewModelScope.launch {
            playlistRepository.createPlaylist(name, description, coverColorHex)
            controls.update { it.copy(localNotice = "Плейлист «${name.trim()}» создан.") }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String, newDescription: String = "") {
        viewModelScope.launch {
            playlistRepository.renamePlaylist(playlistId, newName, newDescription)
            controls.update { it.copy(localNotice = "Плейлист обновлён.") }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            playlistRepository.deletePlaylist(playlistId)
            controls.update { it.copy(localNotice = "Плейлист удалён.") }
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch {
            playlistRepository.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun moveTrackInPlaylist(playlistId: Long, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            playlistRepository.moveTrackInPlaylist(playlistId, fromIndex, toIndex)
        }
    }

    fun toggleFavoriteArtist(artistId: String) {
        controls.update { state ->
            val updated = if (artistId in state.favoriteArtistIds) {
                state.favoriteArtistIds - artistId
            } else {
                state.favoriteArtistIds + artistId
            }
            state.copy(favoriteArtistIds = updated)
        }
    }

    fun selectTrack(track: Track, queue: List<Track> = uiState.value.allCatalogTracks) {
        val enrichedQueue = if (queue.size <= 1) {
            val fallback = uiState.value.allCatalogTracks
            if (fallback.size > 1) {
                if (fallback.any { it.id == track.id }) fallback else listOf(track) + fallback
            } else {
                queue.ifEmpty { listOf(track) }
            }
        } else {
            queue
        }
        playbackManager.playTrack(track, enrichedQueue)
    }

    fun selectTrackList(tracks: List<Track>, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        playbackManager.playTrackList(tracks, shuffle)
    }

    fun togglePlayPause() = playbackManager.togglePlayPause()

    fun nextTrack() = playbackManager.nextTrack(userInitiated = true)

    fun previousTrack() = playbackManager.previousTrack()

    fun seekTo(positionMs: Long) = playbackManager.seekTo(positionMs)

    fun toggleShuffle() = playbackManager.toggleShuffle()

    fun cycleRepeatMode() = playbackManager.cycleRepeatMode()

    fun setVolume(volume: Float) = playbackManager.setVolume(volume)

    fun addToQueue(track: Track) = playbackManager.addToQueue(track)

    fun jumpToQueueIndex(index: Int) = playbackManager.jumpToQueueIndex(index)

    fun removeFromQueue(index: Int) = playbackManager.removeFromQueue(index)

    fun moveQueueItem(fromIndex: Int, toIndex: Int) = playbackManager.moveQueueItem(fromIndex, toIndex)

    fun resumeRestoredSession() = playbackManager.resumeRestoredSession()

    fun dismissRestorePrompt() = playbackManager.dismissRestorePrompt()

    fun addTrackToPlaylist(playlistId: Long, track: Track) {
        viewModelScope.launch {
            if (!track.isDemo) {
                onlineCatalogRepository.cacheTracks(listOf(track))
            }
            val added = playlistRepository.addTrackToPlaylist(playlistId, track)
            controls.update {
                it.copy(
                    localNotice = if (added) {
                        "Трек «${track.title}» добавлен в плейлист."
                    } else if (track.isDemo) {
                        "DEMO-треки нельзя добавлять в плейлисты."
                    } else {
                        "Трек «${track.title}» уже есть в этом плейлисте."
                    }
                )
            }
        }
    }

    fun createPlaylistAndAddTrack(playlistName: String, track: Track) {
        viewModelScope.launch {
            if (track.isDemo) {
                controls.update { it.copy(localNotice = "DEMO-треки нельзя добавлять в плейлисты.") }
                return@launch
            }
            onlineCatalogRepository.cacheTracks(listOf(track))
            val id = playlistRepository.createPlaylist(playlistName)
            playlistRepository.addTrackToPlaylist(id, track)
            controls.update { it.copy(localNotice = "Создан плейлист «${playlistName.trim()}» и добавлен трек.") }
        }
    }

    fun clearNotice() {
        playbackManager.clearMessage()
        controls.update { it.copy(localNotice = null) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsRepository.setLanguage(language) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setCoverQuality(quality: CoverQuality) {
        viewModelScope.launch { settingsRepository.setCoverQuality(quality) }
    }

    fun setAutoPlay(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoPlay(enabled) }
    }

    fun setSmartNext(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSmartNext(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setNotificationsEnabled(enabled) }
    }

    fun setMinecraftAmbientMusicEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setMinecraftAmbientMusicEnabled(enabled)
            controls.update {
                it.copy(
                    localNotice = if (enabled) {
                        "Пиксельная фоновая музыка включена"
                    } else {
                        "Пиксельная фоновая музыка выключена"
                    }
                )
            }
        }
    }

    fun setGeminiApiKey(apiKey: String) {
        viewModelScope.launch {
            settingsRepository.setGeminiApiKey(apiKey.trim())
            val enabled = apiKey.trim().isNotBlank()
            controls.update {
                it.copy(
                    localNotice = if (enabled) {
                        "Gemini AI подключён — ответы и подборки усилены нейросетью!"
                    } else {
                        "Ключ Gemini удалён. Работает встроенный PulseWave AI."
                    }
                )
            }
        }
    }

    fun clearAiChat() {
        aiJob?.cancel()
        controls.update {
            it.copy(
                aiState = it.aiState.copy(
                    messages = emptyList(),
                    isThinking = false,
                    thinkingStatus = null,
                    conversationContext = AiConversationContext()
                )
            )
        }
    }

    fun cancelAiThinking() {
        aiJob?.cancel()
        controls.update {
            it.copy(
                aiState = it.aiState.copy(
                    isThinking = false,
                    thinkingStatus = null
                )
            )
        }
    }

    fun showNotice(message: String) {
        controls.update { it.copy(localNotice = message) }
    }

    fun openTrackDiscussionInChat(track: Track) {
        sendAiPrompt("Разбери текст песни ${track.artist} - ${track.title}")
    }

    fun dismissTrackAnalysis() {
        aiTrackAnalysisJob?.cancel()
        controls.update {
            it.copy(aiState = it.aiState.copy(activeTrackAnalysis = null, isAnalyzingTrack = false))
        }
    }

    fun saveAiPlaylist(
        title: String,
        description: String,
        accentColorHex: Long,
        tracks: List<Track>
    ) {
        val playable = tracks.filter { !it.isDemo }.distinctBy { it.id }
        if (playable.isEmpty()) {
            controls.update { it.copy(localNotice = "Нет треков для сохранения в плейлист.") }
            return
        }
        viewModelScope.launch {
            onlineCatalogRepository.cacheTracks(playable)
            val id = playlistRepository.createPlaylist(title, description, accentColorHex)
            playable.forEach { tr ->
                playlistRepository.addTrackToPlaylist(id, tr)
            }
            controls.update {
                it.copy(localNotice = "Плейлист «${title.trim()}» (${playable.size} тр.) сохранён в «Мою медиатеку»!")
            }
        }
    }

    fun downloadAiTracks(tracks: List<Track>, label: String) {
        downloadTrackBatch(tracks, label)
    }

    fun addAiTracksToQueue(tracks: List<Track>) {
        val valid = tracks.filter { !it.isDemo && it.hasPlayableMedia }.distinctBy { it.id }.take(15)
        if (valid.isEmpty()) return
        valid.forEach { playbackManager.addToQueue(it) }
        controls.update { it.copy(localNotice = "Добавлено в очередь: ${valid.size} тр.") }
    }

    fun launchAiDj(mood: AiMoodPreset? = null) {
        val snap = uiState.value
        val preset = mood ?: PulseWaveAiEngine.getTimeBasedDjPreset(
            java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        )
        aiDjJob?.cancel()
        aiDjJob = viewModelScope.launch {
            controls.update {
                it.copy(aiState = it.aiState.copy(activeDjMood = preset, isLoadingDj = true))
            }

            val topArtistQuery = snap.aiState.tasteDna.topArtists.firstOrNull()?.takeIf { it.isNotBlank() }
            val queries = buildList {
                addAll(preset.spotifyQueries)
                if (topArtistQuery != null && preset == AiMoodPreset.DISCOVERY) {
                    add("$topArtistQuery similar hits")
                }
            }.take(3)

            val candidates = fetchAiCandidateTracks(queries)
            val ranked = PulseWaveAiEngine.rankTracksForVibe(
                candidates = candidates,
                targetMood = preset.targetMood,
                targetEnergy = preset.targetEnergy,
                targetTempoBpm = preset.targetTempoBpm,
                keywords = preset.keywords,
                history = snap.recentHistory,
                favoriteIds = snap.favoriteTrackIds,
                limit = 16
            )

            val commentary = if (ranked.isNotEmpty()) {
                PulseWaveAiEngine.buildDjCommentary(preset, snap.aiState.tasteDna, ranked.size)
            } else {
                "Не удалось подобрать треки для «${preset.titleRu}». Проверьте подключение к Spotify или скачайте треки."
            }

            controls.update {
                it.copy(
                    aiState = it.aiState.copy(
                        activeDjMood = preset,
                        djCommentary = commentary,
                        djTracks = ranked,
                        isLoadingDj = false
                    ),
                    localNotice = if (ranked.isNotEmpty()) "ИИ-Диджей запустил «${preset.shortChip}» (${ranked.size} тр.)" else null
                )
            }

            if (ranked.isNotEmpty()) {
                playbackManager.playTrackList(ranked, shuffle = false)
            }
        }
    }

    fun pivotAiDjVibe() {
        val current = controls.value.aiState.activeDjMood
        val all = AiMoodPreset.entries
        val next = if (current == null) {
            all.first()
        } else {
            all[(all.indexOf(current) + 1) % all.size]
        }
        launchAiDj(next)
    }

    fun startAiRadioForTrack(track: Track) {
        aiDjJob?.cancel()
        aiDjJob = viewModelScope.launch {
            controls.update {
                it.copy(localNotice = "ИИ собирает радио по треку «${track.title}»…")
            }
            val snap = uiState.value
            val queries = buildList {
                if (track.artist.isNotBlank()) add(track.artist)
                val cleanGenre = track.genre.takeIf {
                    it.isNotBlank() && !it.equals("Unknown", ignoreCase = true) && !it.equals("Spotify", ignoreCase = true)
                }
                if (cleanGenre != null) {
                    add("$cleanGenre hits")
                } else {
                    add("${track.artist} mix")
                }
            }
            val candidates = fetchAiCandidateTracks(queries)
            val radioTracks = PulseWaveAiEngine.rankTracksForVibe(
                candidates = candidates,
                targetMood = track.mood,
                targetEnergy = track.energy,
                targetTempoBpm = track.tempoBpm,
                keywords = listOf(track.artist.lowercase(), track.genre.lowercase()).filter { it.length >= 3 },
                history = snap.recentHistory,
                favoriteIds = snap.favoriteTrackIds,
                excludeTrackId = track.id,
                limit = 14
            )
            if (radioTracks.isEmpty()) {
                controls.update { it.copy(localNotice = "Не удалось подобрать похожие треки для радио.") }
            } else {
                val fullQueue = listOf(track) + radioTracks
                playbackManager.playTrack(radioTracks.first(), fullQueue)
                controls.update {
                    it.copy(
                        aiState = it.aiState.copy(
                            djCommentary = "ИИ-радио по треку «${track.title}» (${track.artist}) — подобрано ${radioTracks.size} похожих композиций.",
                            djTracks = radioTracks
                        ),
                        localNotice = "ИИ-радио по «${track.title}» запущено (${radioTracks.size} тр.)!"
                    )
                }
            }
        }
    }

    fun analyzeTrackWithAi(track: Track) {
        aiTrackAnalysisJob?.cancel()
        aiTrackAnalysisJob = viewModelScope.launch {
            controls.update {
                it.copy(aiState = it.aiState.copy(isAnalyzingTrack = true))
            }
            val snap = uiState.value
            val cachedRawLyrics = controls.value.lyricsUiState
                .takeIf { it.trackId == track.id }
                ?.lyrics?.rawText
                ?: when (val out = lyricsRepository.getOrFetchLyrics(track, forceRemoteRefresh = false)) {
                    is LyricsLoadOutcome.Available -> out.lyrics.rawText
                    else -> null
                }

            val remoteSimilarPool = if (networkConnectivity.isOnlineNow() && spotifyProvider != null) {
                fetchAiCandidateTracks(listOf(track.artist, "${track.genre.takeIf { it != "Spotify" && it != "Unknown" } ?: track.mood.labelEn} hits"))
            } else {
                snap.allCatalogTracks + snap.downloadedTracks
            }

            var analysis = PulseWaveAiEngine.analyzeTrackLocally(
                track = track,
                rawLyrics = cachedRawLyrics,
                catalogTracks = remoteSimilarPool,
                history = snap.recentHistory,
                favoriteIds = snap.favoriteTrackIds
            )

            val geminiKey = snap.settings.geminiApiKey
            if (geminiKey.isNotBlank() && geminiAiClient != null && networkConnectivity.isOnlineNow()) {
                val enriched = geminiAiClient.enrichTrackAnalysis(
                    apiKey = geminiKey,
                    track = track,
                    lyricsSnippet = cachedRawLyrics
                )
                if (!enriched.isNullOrBlank()) {
                    analysis = analysis.copy(
                        lyricsInsight = enriched,
                        poweredByGemini = true
                    )
                }
            }

            controls.update {
                it.copy(
                    aiState = it.aiState.copy(
                        activeTrackAnalysis = analysis,
                        isAnalyzingTrack = false
                    )
                )
            }
        }
    }

    fun sendAiPrompt(rawPrompt: String) {
        val trimmed = rawPrompt.trim()
        if (trimmed.isEmpty()) return

        val now = System.currentTimeMillis()
        val priorMessages = controls.value.aiState.messages
        val userMsg = AiChatMessage(
            id = "u_$now",
            isUser = true,
            text = trimmed,
            timestampMs = now
        )
        controls.update {
            it.copy(
                aiState = it.aiState.copy(
                    messages = it.aiState.messages + userMsg,
                    isThinking = true,
                    thinkingStatus = "Анализирую запрос и контекст диалога…"
                )
            )
        }

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            try {
            val snap = uiState.value
            val currentTrack = snap.playbackState.currentTrack
            val currentCtx = controls.value.aiState.conversationContext
            val parsed = PulseWaveAiEngine.parsePromptIntent(trimmed, currentTrack, currentCtx)
            val replyId = "ai_${System.currentTimeMillis()}"
            val geminiKey = snap.settings.geminiApiKey
            var updatedCtx = currentCtx
            val thoughtSteps = mutableListOf<String>()

            fun recordThought(step: String) {
                thoughtSteps.add(step)
                controls.update {
                    it.copy(aiState = it.aiState.copy(thinkingStatus = step))
                }
            }

            recordThought("Понял запрос: «${trimmed.take(56)}»")

            val aiReply: AiChatMessage = when (val intent = parsed.intent) {
                is AiActionIntent.TranslateSong -> {
                    val targetLangLabel = PulseWaveAiEngine.languageCodeToRussianLabel(intent.targetLangCode)
                    recordThought("Определяю песню и готовлю построчный перевод на $targetLangLabel язык")

                    val targetTrack: Track?
                    val targetTitle: String
                    val targetArtist: String
                    val rawLyrics: String?

                    when {
                        !intent.pastedLyrics.isNullOrBlank() -> {
                            targetTrack = null
                            targetTitle = "Присланный фрагмент текста"
                            targetArtist = "Перевод текста"
                            rawLyrics = intent.pastedLyrics
                        }
                        !intent.songQuery.isNullOrBlank() -> {
                            recordThought("Ищу «${intent.songQuery}» в Spotify и загружаю оригинал текста из LRCLIB…")
                            val resolved = resolveSongAndLyricsByQuery(intent.songQuery)
                            targetTrack = resolved.track
                            targetTitle = resolved.title
                            targetArtist = resolved.artist
                            rawLyrics = resolved.rawLyrics
                        }
                        currentTrack != null && (trimmed.contains("эт", ignoreCase = true) || trimmed.contains("текущ", ignoreCase = true) || currentCtx.discussedSongTitle.isNullOrBlank()) -> {
                            recordThought("Беру текущий трек «${currentTrack.title}» и загружаю его текст…")
                            targetTrack = currentTrack
                            targetTitle = currentTrack.title
                            targetArtist = currentTrack.artist
                            rawLyrics = controls.value.lyricsUiState
                                .takeIf { it.trackId == currentTrack.id }
                                ?.lyrics?.rawText
                                ?: when (val out = lyricsRepository.getOrFetchLyrics(currentTrack, forceRemoteRefresh = false)) {
                                    is LyricsLoadOutcome.Available -> out.lyrics.rawText
                                    else -> null
                                }
                        }
                        !currentCtx.discussedSongTitle.isNullOrBlank() -> {
                            targetTrack = currentCtx.discussedTrack
                            targetTitle = currentCtx.discussedSongTitle
                            targetArtist = currentCtx.discussedArtistName.orEmpty().ifBlank { "Исполнитель" }
                            rawLyrics = currentCtx.discussedRawLyrics ?: targetTrack?.let { tr ->
                                when (val out = lyricsRepository.getOrFetchLyrics(tr, forceRemoteRefresh = false)) {
                                    is LyricsLoadOutcome.Available -> out.lyrics.rawText
                                    else -> null
                                }
                            }
                        }
                        currentTrack != null -> {
                            recordThought("Беру текущий трек «${currentTrack.title}» и загружаю его текст…")
                            targetTrack = currentTrack
                            targetTitle = currentTrack.title
                            targetArtist = currentTrack.artist
                            rawLyrics = controls.value.lyricsUiState
                                .takeIf { it.trackId == currentTrack.id }
                                ?.lyrics?.rawText
                                ?: when (val out = lyricsRepository.getOrFetchLyrics(currentTrack, forceRemoteRefresh = false)) {
                                    is LyricsLoadOutcome.Available -> out.lyrics.rawText
                                    else -> null
                                }
                        }
                        else -> {
                            targetTrack = null
                            targetTitle = ""
                            targetArtist = ""
                            rawLyrics = null
                        }
                    }

                    if (targetTitle.isBlank()) {
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = "Назови песню для перевода (например: «Переведи песню Blinding Lights») или просто вставь строчки текста после слова «Переведи:»!",
                            actionBadge = "Перевод песен",
                            thinkingSteps = thoughtSteps.toList(),
                            followUpPrompts = listOf("Переведи песню Blinding Lights", "Переведи песню Starboy", "История песни Bohemian Rhapsody")
                        )
                    } else {
                        val parsedLrc = LrcParser.parse(rawLyrics)
                        val cleanLines = parsedLrc.plainLines.map { it.trim() }.filter { it.length >= 2 && !it.startsWith("[") }

                        if (cleanLines.isEmpty()) {
                            AiChatMessage(
                                id = replyId,
                                isUser = false,
                                text = "Не удалось найти текст песни «$targetTitle» ($targetArtist) в базе LRCLIB для построчного перевода. Вставь строчки сюда (начиная со слова «Переведи:»), и я переведу их прямо сейчас!",
                                actionBadge = "Перевод",
                                thinkingSteps = thoughtSteps.toList(),
                                followUpPrompts = listOf("История песни $targetTitle", "Переведи песню Blinding Lights")
                            )
                        } else {
                            val (srcCode, srcLabel) = PulseWaveAiEngine.detectLanguageCodeAndLabel(cleanLines.joinToString(" "))
                            val effectiveTargetCode = if (srcCode == intent.targetLangCode) {
                                if (srcCode == "ru") "en" else "ru"
                            } else {
                                intent.targetLangCode
                            }
                            val effectiveTargetLabel = PulseWaveAiEngine.languageCodeToRussianLabel(effectiveTargetCode)
                            recordThought("Определил язык оригинала ($srcLabel). Выполняю построчный перевод → $effectiveTargetLabel…")

                            updatedCtx = currentCtx.copy(
                                discussedTrack = targetTrack ?: currentCtx.discussedTrack,
                                discussedSongTitle = targetTitle,
                                discussedArtistName = targetArtist,
                                discussedRawLyrics = rawLyrics
                            )

                            val geminiTr = if (geminiKey.isNotBlank() && geminiAiClient != null && networkConnectivity.isOnlineNow()) {
                                recordThought("Подключаю Gemini 2.5 Flash Thinking для литературного перевода с сохранением образов…")
                                geminiAiClient.translateLyricsWithGemini(
                                    apiKey = geminiKey,
                                    songTitle = targetTitle,
                                    artistName = targetArtist,
                                    lines = cleanLines,
                                    targetLangLabel = effectiveTargetLabel
                                )
                            } else null

                            val pairs = geminiTr?.pairs?.takeIf { it.isNotEmpty() }
                                ?: songKnowledgeClient?.translateLyricsLineByLine(
                                    lines = cleanLines,
                                    sourceLangCode = srcCode,
                                    targetLangCode = effectiveTargetCode
                                ).orEmpty()

                            val localMeaning = PulseWaveAiEngine.deepAnalyzeLyrics(targetTitle, targetArtist, rawLyrics, targetTrack).coreMeaning
                            recordThought("Готово: переведено строк — ${pairs.size}")

                            if (pairs.isNotEmpty()) {
                                val translationCard = SongTranslationResult(
                                    songTitle = targetTitle,
                                    artistName = targetArtist,
                                    track = targetTrack,
                                    sourceLangLabel = srcLabel,
                                    targetLangLabel = effectiveTargetLabel,
                                    pairs = pairs,
                                    meaningSummary = geminiTr?.meaningSummary ?: localMeaning,
                                    poweredByGemini = geminiTr != null
                                )
                                AiChatMessage(
                                    id = replyId,
                                    isUser = false,
                                    text = "Сделал построчный перевод «$targetTitle» ($targetArtist) — $srcLabel → $effectiveTargetLabel:",
                                    actionBadge = "Перевод песни",
                                    poweredByGemini = geminiTr != null,
                                    songTranslation = translationCard,
                                    thinkingSteps = thoughtSteps.toList(),
                                    thinkingSummary = geminiTr?.thoughts,
                                    tracks = listOfNotNull(targetTrack),
                                    suggestedPlaylistTitle = targetTrack?.title,
                                    suggestedPlaylistDescription = targetTrack?.artist,
                                    followUpPrompts = listOf("Объясни историю песни $targetTitle", "Объясни припев", "Какие образы и метафоры?")
                                )
                            } else {
                                AiChatMessage(
                                    id = replyId,
                                    isUser = false,
                                    text = "Текст «$targetTitle» загружен, но сервис перевода временно недоступен (проверь интернет). Вот краткий смысловой разбор на русском:\n\n$localMeaning",
                                    actionBadge = "Смысл песни",
                                    thinkingSteps = thoughtSteps.toList(),
                                    followUpPrompts = listOf("Объясни историю песни $targetTitle", "Покажи полный текст")
                                )
                            }
                        }
                    }
                }

                is AiActionIntent.ExplainSongHistory -> {
                    val targetTrack: Track?
                    val targetTitle: String
                    val targetArtist: String
                    val rawLyrics: String?

                    when {
                        !intent.songQuery.isNullOrBlank() -> {
                            recordThought("Ищу песню «${intent.songQuery}» в Spotify и базе текстов…")
                            val resolved = resolveSongAndLyricsByQuery(intent.songQuery)
                            targetTrack = resolved.track
                            targetTitle = resolved.title
                            targetArtist = resolved.artist
                            rawLyrics = resolved.rawLyrics
                        }
                        currentTrack != null && (trimmed.contains("эт", ignoreCase = true) || trimmed.contains("текущ", ignoreCase = true) || currentCtx.discussedSongTitle.isNullOrBlank()) -> {
                            targetTrack = currentTrack
                            targetTitle = currentTrack.title
                            targetArtist = currentTrack.artist
                            rawLyrics = controls.value.lyricsUiState
                                .takeIf { it.trackId == currentTrack.id }
                                ?.lyrics?.rawText
                        }
                        !currentCtx.discussedSongTitle.isNullOrBlank() -> {
                            targetTrack = currentCtx.discussedTrack
                            targetTitle = currentCtx.discussedSongTitle
                            targetArtist = currentCtx.discussedArtistName.orEmpty().ifBlank { "Исполнитель" }
                            rawLyrics = currentCtx.discussedRawLyrics
                        }
                        currentTrack != null -> {
                            targetTrack = currentTrack
                            targetTitle = currentTrack.title
                            targetArtist = currentTrack.artist
                            rawLyrics = controls.value.lyricsUiState
                                .takeIf { it.trackId == currentTrack.id }
                                ?.lyrics?.rawText
                        }
                        else -> {
                            targetTrack = null
                            targetTitle = ""
                            targetArtist = ""
                            rawLyrics = null
                        }
                    }

                    if (targetTitle.isBlank()) {
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = "Назови любую песню или включи трек — например, напиши: «Расскажи историю песни Bohemian Rhapsody» или «История песни Blinding Lights»!",
                            actionBadge = "История песни",
                            thinkingSteps = thoughtSteps.toList(),
                            followUpPrompts = listOf("История песни Blinding Lights", "История песни Bohemian Rhapsody", "История песни Lose Yourself")
                        )
                    } else {
                        recordThought("Изучаю историю создания «$targetTitle» ($targetArtist) в Wikipedia (RU / EN)…")
                        val wiki = if (networkConnectivity.isOnlineNow()) {
                            songKnowledgeClient?.fetchSongHistory(targetTitle, targetArtist)
                        } else null

                        if (wiki != null) {
                            recordThought("Найдена статья энциклопедии: «${wiki.title}» (${wiki.lang.uppercase()})")
                        } else {
                            recordThought("Отдельной статьи о треке в Wikipedia нет — проверяю биографию артиста и музыкальный контекст…")
                        }

                        val artistWiki = if (wiki == null && targetArtist.isNotBlank() && targetArtist != "Исполнитель" && networkConnectivity.isOnlineNow()) {
                            songKnowledgeClient?.fetchArtistBiography(targetArtist)
                        } else null

                        updatedCtx = currentCtx.copy(
                            discussedTrack = targetTrack ?: currentCtx.discussedTrack,
                            discussedSongTitle = targetTitle,
                            discussedArtistName = targetArtist,
                            discussedRawLyrics = rawLyrics ?: currentCtx.discussedRawLyrics
                        )

                        val geminiHistory = if (geminiKey.isNotBlank() && geminiAiClient != null && networkConnectivity.isOnlineNow()) {
                            recordThought("Осмысляю собранные факты через Gemini 2.5 Flash Thinking…")
                            geminiAiClient.explainSongHistoryWithGemini(
                                apiKey = geminiKey,
                                songTitle = targetTitle,
                                artistName = targetArtist,
                                wikiArticle = wiki ?: artistWiki,
                                lyricsSnippet = rawLyrics
                            )
                        } else null

                        val historyCard = when {
                            geminiHistory != null -> SongHistoryCardData(
                                songTitle = targetTitle,
                                artistName = targetArtist,
                                track = targetTrack,
                                overview = geminiHistory.overview,
                                creationStory = geminiHistory.creationStory,
                                impactAndFacts = geminiHistory.impactAndFacts,
                                sourceLabel = if (wiki != null) "Gemini 2.5 Thinking + Wikipedia" else "Gemini 2.5 Thinking",
                                poweredByGemini = true
                            )
                            wiki != null -> SongHistoryCardData(
                                songTitle = targetTitle,
                                artistName = targetArtist,
                                track = targetTrack,
                                overview = wiki.summary,
                                creationStory = wiki.creationHistory,
                                impactAndFacts = wiki.impactAndFacts,
                                sourceLabel = if (wiki.lang == "ru") "Wikipedia (RU) + PulseWave AI" else "Wikipedia (EN → RU) + PulseWave AI",
                                poweredByGemini = false
                            )
                            artistWiki != null -> SongHistoryCardData(
                                songTitle = targetTitle,
                                artistName = targetArtist,
                                track = targetTrack,
                                overview = "Отдельной энциклопедической статьи про «$targetTitle» пока нет, но вот контекст об авторе ($targetArtist):\n\n${artistWiki.summary}",
                                creationStory = artistWiki.creationHistory,
                                impactAndFacts = targetTrack?.album?.takeIf { it.isNotBlank() }?.let { "Композиция вошла в релиз «$it»." },
                                sourceLabel = "Wikipedia + PulseWave AI",
                                poweredByGemini = false
                            )
                            else -> {
                                val localMeaning = PulseWaveAiEngine.deepAnalyzeLyrics(targetTitle, targetArtist, rawLyrics, targetTrack).coreMeaning
                                SongHistoryCardData(
                                    songTitle = targetTitle,
                                    artistName = targetArtist,
                                    track = targetTrack,
                                    overview = "Подробная энциклопедическая статья о «$targetTitle» ($targetArtist) не найдена в открытой Wikipedia. Вот что известно по музыкальному профилю и тексту:\n\n$localMeaning",
                                    creationStory = targetTrack?.album?.takeIf { it.isNotBlank() }?.let { "Релиз / альбом: «$it»." },
                                    impactAndFacts = "Совет: подключи бесплатный ключ Gemini 2.5 (иконка ключа сверху), чтобы ИИ мог глубоко рассуждать об истории даже редких треков.",
                                    sourceLabel = "PulseWave AI",
                                    poweredByGemini = false
                                )
                            }
                        }

                        recordThought("Собрал структурированный рассказ об истории песни.")
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = "Вот история и факты о песне «$targetTitle» — $targetArtist:",
                            actionBadge = "История песни",
                            poweredByGemini = historyCard.poweredByGemini,
                            songHistory = historyCard,
                            thinkingSteps = thoughtSteps.toList(),
                            thinkingSummary = geminiHistory?.thoughts,
                            tracks = listOfNotNull(targetTrack),
                            suggestedPlaylistTitle = targetTrack?.title,
                            suggestedPlaylistDescription = targetTrack?.artist,
                            followUpPrompts = listOf("Переведи текст песни $targetTitle", "Разбери текст $targetTitle", "Похожее на текущий трек")
                        )
                    }
                }

                is AiActionIntent.SmallTalk -> {
                    val geminiReply = if (geminiKey.isNotBlank() && geminiAiClient != null && networkConnectivity.isOnlineNow()) {
                        recordThought("Формулирую живой ответ через Gemini 2.5 Flash Thinking…")
                        geminiAiClient.chatTurnWithThinking(geminiKey, priorMessages, trimmed, currentTrack, currentCtx, snap.aiState.tasteDna)
                    } else null
                    AiChatMessage(
                        id = replyId,
                        isUser = false,
                        text = geminiReply?.answer ?: intent.reply,
                        actionBadge = "Чат-бот",
                        poweredByGemini = geminiReply != null,
                        thinkingSteps = if (geminiReply != null) thoughtSteps.toList() else emptyList(),
                        thinkingSummary = geminiReply?.thoughts,
                        followUpPrompts = intent.followUps
                    )
                }

                is AiActionIntent.MusicKnowledge -> {
                    val geminiReply = if (geminiKey.isNotBlank() && geminiAiClient != null && networkConnectivity.isOnlineNow()) {
                        recordThought("Осмысляю музыкальный вопрос через Gemini 2.5 Flash Thinking…")
                        geminiAiClient.chatTurnWithThinking(geminiKey, priorMessages, trimmed, currentTrack, currentCtx, snap.aiState.tasteDna)
                    } else null
                    AiChatMessage(
                        id = replyId,
                        isUser = false,
                        text = geminiReply?.answer ?: intent.answer,
                        actionBadge = "База знаний",
                        poweredByGemini = geminiReply != null,
                        thinkingSteps = thoughtSteps.toList(),
                        thinkingSummary = geminiReply?.thoughts,
                        followUpPrompts = intent.followUps
                    )
                }

                is AiActionIntent.AnalyzeSongByQuery -> {
                    recordThought("Ищу песню «${intent.songQuery}» в Spotify и загружаю текст из LRCLIB…")
                    val (matchedTrack, songTitle, artistName, rawLyrics) = resolveSongAndLyricsByQuery(intent.songQuery)
                    recordThought("Разбираю сюжет, припев, метафоры и эмоциональную дугу «$songTitle»…")
                    val breakdown = buildEnrichedDeepBreakdown(
                        songTitle = songTitle,
                        artistName = artistName,
                        rawLyrics = rawLyrics,
                        track = matchedTrack,
                        geminiKey = geminiKey
                    )
                    updatedCtx = currentCtx.copy(
                        discussedTrack = matchedTrack ?: currentCtx.discussedTrack,
                        discussedSongTitle = breakdown.songTitle,
                        discussedArtistName = breakdown.artistName,
                        discussedRawLyrics = rawLyrics ?: currentCtx.discussedRawLyrics
                    )
                    val relatedTracks = buildList {
                        matchedTrack?.let { add(it) }
                        val pool = fetchAiCandidateTracks(listOf(breakdown.artistName.ifBlank { intent.songQuery }))
                        addAll(
                            PulseWaveAiEngine.rankTracksForVibe(
                                candidates = pool,
                                targetMood = matchedTrack?.mood ?: com.example.musicplayer.domain.model.MusicMood.ENERGETIC,
                                targetEnergy = matchedTrack?.energy ?: 0.6f,
                                targetTempoBpm = matchedTrack?.tempoBpm ?: 112f,
                                keywords = listOf(breakdown.artistName.lowercase()),
                                history = snap.recentHistory,
                                favoriteIds = snap.favoriteTrackIds,
                                excludeTrackId = matchedTrack?.id,
                                limit = 5
                            )
                        )
                    }.distinctBy { it.id }

                    AiChatMessage(
                        id = replyId,
                        isUser = false,
                        text = "Разобрал песню «${breakdown.songTitle}» — ${breakdown.artistName}:",
                        actionBadge = if (breakdown.hasRealLyrics) "Разбор текста" else "Разбор трека",
                        poweredByGemini = breakdown.poweredByGemini,
                        lyricsBreakdown = breakdown,
                        thinkingSteps = thoughtSteps.toList(),
                        tracks = relatedTracks,
                        suggestedPlaylistTitle = "«${breakdown.songTitle}» и похожие",
                        suggestedPlaylistDescription = breakdown.artistName,
                        suggestedAccentHex = matchedTrack?.accentColorHex ?: 0xFF1ED760L,
                        followUpPrompts = if (breakdown.hasRealLyrics) {
                            listOf("Переведи песню ${breakdown.songTitle}", "История песни ${breakdown.songTitle}", "Объясни припев", "Покажи полный текст")
                        } else {
                            listOf("История песни ${breakdown.songTitle}", "Расскажи про ${breakdown.artistName}")
                        }
                    )
                }

                is AiActionIntent.AnalyzePastedLyrics -> {
                    val firstLineSnippet = intent.lyricsText.lines().firstOrNull { it.trim().length >= 8 }?.trim().orEmpty()
                    val candidate = if (firstLineSnippet.length >= 8) {
                        lyricsRepository.searchRemoteCandidates(firstLineSnippet).firstOrNull()
                    } else null
                    val detectedTitle = candidate?.trackName ?: "Присланный фрагмент текста"
                    val detectedArtist = candidate?.artistName ?: "Пользовательский текст"
                    val matchedTrack = if (candidate != null) {
                        fetchAiCandidateTracks(listOf("${candidate.artistName} ${candidate.trackName}")).firstOrNull()
                    } else null

                    val breakdown = buildEnrichedDeepBreakdown(
                        songTitle = detectedTitle,
                        artistName = detectedArtist,
                        rawLyrics = intent.lyricsText,
                        track = matchedTrack,
                        geminiKey = geminiKey
                    )
                    updatedCtx = currentCtx.copy(
                        discussedTrack = matchedTrack ?: currentCtx.discussedTrack,
                        discussedSongTitle = breakdown.songTitle,
                        discussedArtistName = breakdown.artistName,
                        discussedRawLyrics = intent.lyricsText
                    )
                    AiChatMessage(
                        id = replyId,
                        isUser = false,
                        text = if (candidate != null) {
                            "Узнал текст! Это «${candidate.trackName}» — ${candidate.artistName}. Вот подробный разбор:"
                        } else {
                            "Разобрал присланный тобой текст — вот его смысл, образы и эмоциональная дуга:"
                        },
                        actionBadge = "Разбор текста",
                        poweredByGemini = breakdown.poweredByGemini,
                        lyricsBreakdown = breakdown,
                        tracks = listOfNotNull(matchedTrack),
                        suggestedPlaylistTitle = matchedTrack?.title,
                        suggestedPlaylistDescription = matchedTrack?.artist,
                        followUpPrompts = listOf("Объясни припев", "Какие образы и метафоры?", "Эмоциональная дуга")
                    )
                }

                is AiActionIntent.FindSongByLyrics -> {
                    val candidates = lyricsRepository.searchRemoteCandidates(intent.snippet)
                    val top = candidates.firstOrNull()
                    if (top == null) {
                        val spotifyMatches = fetchAiCandidateTracks(listOf(intent.snippet)).take(5)
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = if (spotifyMatches.isNotEmpty()) {
                                "В базе текстов точного совпадения для «${intent.snippet}» не нашлось, но вот самые близкие треки в Spotify:"
                            } else {
                                "Не удалось найти песню по строчке «${intent.snippet}». Попробуй ввести чуть более длинный фрагмент (4–6 слов)."
                            },
                            actionBadge = "Поиск по словам",
                            tracks = spotifyMatches,
                            suggestedPlaylistTitle = "Найденное по запросу",
                            suggestedPlaylistDescription = intent.snippet,
                            followUpPrompts = listOf("Разбери текущий трек", "Новые открытия")
                        )
                    } else {
                        val spotifyMatches = fetchAiCandidateTracks(listOf("${top.artistName} ${top.trackName}")).take(4)
                        val bestTrack = spotifyMatches.firstOrNull()
                        updatedCtx = currentCtx.copy(
                            discussedTrack = bestTrack ?: currentCtx.discussedTrack,
                            discussedSongTitle = top.trackName,
                            discussedArtistName = top.artistName,
                            discussedRawLyrics = top.bestRawText.takeIf { it.isNotBlank() }
                        )
                        val othersText = candidates.drop(1).take(2)
                            .joinToString("\n") { "• ${it.trackName} — ${it.artistName}" }
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = buildString {
                                append("Нашёл! По строчке «${intent.snippet}» это «${top.trackName}» — ${top.artistName}.")
                                if (othersText.isNotBlank()) {
                                    append("\n\nПохожие совпадения:\n$othersText")
                                }
                            },
                            actionBadge = "Найдено по словам",
                            tracks = spotifyMatches,
                            suggestedPlaylistTitle = top.trackName,
                            suggestedPlaylistDescription = top.artistName,
                            followUpPrompts = listOf("Разбери текст ${top.trackName}", "Покажи полный текст", "Объясни припев")
                        )
                    }
                }

                is AiActionIntent.DiscussLyricsAspect -> {
                    val targetTrack: Track?
                    val targetTitle: String
                    val targetArtist: String
                    val targetRawLyrics: String?

                    if (!intent.songQueryOverride.isNullOrBlank()) {
                        val resolved = resolveSongAndLyricsByQuery(intent.songQueryOverride)
                        targetTrack = resolved.track
                        targetTitle = resolved.title
                        targetArtist = resolved.artist
                        targetRawLyrics = resolved.rawLyrics
                    } else if (!currentCtx.discussedSongTitle.isNullOrBlank()) {
                        targetTrack = currentCtx.discussedTrack
                        targetTitle = currentCtx.discussedSongTitle
                        targetArtist = currentCtx.discussedArtistName.orEmpty().ifBlank { "Исполнитель" }
                        targetRawLyrics = currentCtx.discussedRawLyrics
                            ?: targetTrack?.let { tr ->
                                when (val out = lyricsRepository.getOrFetchLyrics(tr, forceRemoteRefresh = false)) {
                                    is LyricsLoadOutcome.Available -> out.lyrics.rawText
                                    else -> null
                                }
                            }
                    } else if (currentTrack != null) {
                        targetTrack = currentTrack
                        targetTitle = currentTrack.title
                        targetArtist = currentTrack.artist
                        targetRawLyrics = controls.value.lyricsUiState
                            .takeIf { it.trackId == currentTrack.id }
                            ?.lyrics?.rawText
                            ?: when (val out = lyricsRepository.getOrFetchLyrics(currentTrack, forceRemoteRefresh = false)) {
                                is LyricsLoadOutcome.Available -> out.lyrics.rawText
                                else -> null
                            }
                    } else {
                        targetTrack = null
                        targetTitle = ""
                        targetArtist = ""
                        targetRawLyrics = null
                    }

                    if (targetTitle.isBlank()) {
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = "Сначала назови песню или включи трек — например, напиши: «Разбери текст Blinding Lights», и потом сможем обсудить припев, метафоры и текст!",
                            followUpPrompts = listOf("Разбери текст Blinding Lights", "Разбери текущий трек")
                        )
                    } else {
                        updatedCtx = currentCtx.copy(
                            discussedTrack = targetTrack ?: currentCtx.discussedTrack,
                            discussedSongTitle = targetTitle,
                            discussedArtistName = targetArtist,
                            discussedRawLyrics = targetRawLyrics ?: currentCtx.discussedRawLyrics
                        )
                        val breakdown = PulseWaveAiEngine.deepAnalyzeLyrics(targetTitle, targetArtist, targetRawLyrics, targetTrack)
                        val geminiFollowUp = if (
                            intent.aspect != LyricsFollowUpAspect.FULL_TEXT &&
                            geminiKey.isNotBlank() &&
                            geminiAiClient != null &&
                            networkConnectivity.isOnlineNow()
                        ) {
                            geminiAiClient.chatTurn(geminiKey, priorMessages, trimmed, currentTrack, updatedCtx, snap.aiState.tasteDna)
                        } else null

                        val (localText, followUps) = PulseWaveAiEngine.answerLyricsAspect(intent.aspect, breakdown)
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = geminiFollowUp ?: localText,
                            actionBadge = when (intent.aspect) {
                                LyricsFollowUpAspect.CHORUS -> "Разбор припева"
                                LyricsFollowUpAspect.METAPHORS -> "Образы и метафоры"
                                LyricsFollowUpAspect.EMOTIONS -> "Эмоции текста"
                                LyricsFollowUpAspect.STRUCTURE -> "Структура текста"
                                LyricsFollowUpAspect.TRANSLATION_MEANING -> "Перевод смысла"
                                LyricsFollowUpAspect.FULL_TEXT -> "Текст песни"
                            },
                            poweredByGemini = geminiFollowUp != null,
                            expandableLyricsText = if (intent.aspect == LyricsFollowUpAspect.FULL_TEXT) breakdown.fullCleanLyrics else null,
                            followUpPrompts = followUps
                        )
                    }
                }

                is AiActionIntent.ArtistInfo -> {
                    recordThought("Ищу треки и биографию исполнителя «${intent.artistQuery}» в Spotify и Wikipedia…")
                    val artistTracks = fetchAiCandidateTracks(listOf(intent.artistQuery))
                        .filter { it.artist.contains(intent.artistQuery, ignoreCase = true) || intent.artistQuery.contains(it.artist, ignoreCase = true) }
                        .ifEmpty { fetchAiCandidateTracks(listOf(intent.artistQuery)) }
                        .take(10)
                    val matchedArtistName = artistTracks.firstOrNull()?.artist ?: intent.artistQuery
                    updatedCtx = currentCtx.copy(discussedArtistQuery = matchedArtistName)

                    val wikiBio = if (networkConnectivity.isOnlineNow()) {
                        songKnowledgeClient?.fetchArtistBiography(matchedArtistName)
                    } else null
                    if (wikiBio != null) {
                        recordThought("Нашёл биографию «${wikiBio.title}» в Wikipedia")
                    }

                    val avgBpm = artistTracks.map { it.tempoBpm }.average().takeIf { !it.isNaN() }?.toInt() ?: 114
                    val avgEnergy = artistTracks.map { it.energy }.average().takeIf { !it.isNaN() }?.times(100)?.toInt() ?: 65
                    val albums = artistTracks.map { it.album }.filter { it.isNotBlank() }.distinct().take(4)
                    val topSong = artistTracks.firstOrNull()?.title

                    val geminiBio = if (geminiKey.isNotBlank() && geminiAiClient != null && networkConnectivity.isOnlineNow()) {
                        recordThought("Синтезирую досье артиста через Gemini 2.5 Flash Thinking…")
                        geminiAiClient.chatTurnWithThinking(
                            apiKey = geminiKey,
                            history = priorMessages,
                            userMessage = trimmed,
                            currentTrack = currentTrack,
                            context = updatedCtx,
                            tasteDna = snap.aiState.tasteDna,
                            extraReferenceFacts = wikiBio?.summary
                        )
                    } else null

                    val localBio = buildString {
                        if (wikiBio != null) {
                            appendLine(wikiBio.summary)
                            appendLine()
                        }
                        if (artistTracks.isNotEmpty()) {
                            append("Звучание в Spotify: средняя энергия $avgEnergy%, темп ~$avgBpm BPM.")
                            if (albums.isNotEmpty()) {
                                append(" Релизы: ${albums.joinToString(", ")}.")
                            }
                        } else if (wikiBio == null) {
                            append("Пока не удалось загрузить данные про «${intent.artistQuery}». Проверь подключение к сети или уточни имя артиста.")
                        }
                    }.trim()

                    AiChatMessage(
                        id = replyId,
                        isUser = false,
                        text = geminiBio?.answer ?: localBio,
                        actionBadge = "Профиль артиста",
                        poweredByGemini = geminiBio != null,
                        thinkingSteps = thoughtSteps.toList(),
                        thinkingSummary = geminiBio?.thoughts,
                        tracks = artistTracks,
                        suggestedPlaylistTitle = "Лучшее: $matchedArtistName",
                        suggestedPlaylistDescription = "Главные треки исполнителя",
                        suggestedAccentHex = artistTracks.firstOrNull()?.accentColorHex ?: 0xFF1ED760L,
                        followUpPrompts = buildList {
                            if (!topSong.isNullOrBlank()) add("История песни $matchedArtistName - $topSong")
                            if (!topSong.isNullOrBlank()) add("Переведи песню $matchedArtistName - $topSong")
                            add("Сравни $matchedArtistName и The Weeknd")
                        }
                    )
                }

                is AiActionIntent.CompareArtists -> {
                    recordThought("Сравниваю звучание и хиты ${intent.firstArtist} и ${intent.secondArtist}…")
                    val tracksA = fetchAiCandidateTracks(listOf(intent.firstArtist)).take(5)
                    val tracksB = fetchAiCandidateTracks(listOf(intent.secondArtist)).take(5)
                    val nameA = tracksA.firstOrNull()?.artist ?: intent.firstArtist
                    val nameB = tracksB.firstOrNull()?.artist ?: intent.secondArtist
                    val energyA = tracksA.map { it.energy }.average().takeIf { !it.isNaN() }?.times(100)?.toInt() ?: 60
                    val energyB = tracksB.map { it.energy }.average().takeIf { !it.isNaN() }?.times(100)?.toInt() ?: 60
                    val bpmA = tracksA.map { it.tempoBpm }.average().takeIf { !it.isNaN() }?.toInt() ?: 112
                    val bpmB = tracksB.map { it.tempoBpm }.average().takeIf { !it.isNaN() }?.toInt() ?: 112

                    val geminiComp = if (geminiKey.isNotBlank() && geminiAiClient != null && networkConnectivity.isOnlineNow()) {
                        recordThought("Анализирую различия через Gemini 2.5 Flash Thinking…")
                        geminiAiClient.chatTurnWithThinking(geminiKey, priorMessages, trimmed, currentTrack, currentCtx, snap.aiState.tasteDna)
                    } else null

                    val localComp = buildString {
                        appendLine("Сравнение $nameA vs $nameB:")
                        appendLine("• $nameA — энергия ~$energyA%, средний темп ~$bpmA BPM, заметный трек: ${tracksA.firstOrNull()?.title ?: "—"}")
                        appendLine("• $nameB — энергия ~$energyB%, средний темп ~$bpmB BPM, заметный трек: ${tracksB.firstOrNull()?.title ?: "—"}")
                        append(
                            when {
                                energyA > energyB + 8 -> "$nameA звучит драйвовее и плотнее, а $nameB — атмосфернее и спокойнее."
                                energyB > energyA + 8 -> "$nameB даёт больше энергии и напора, а $nameA берёт атмосферой."
                                else -> "Оба артиста близки по энергетике и отлично сочетаются в одном совместном миксе!"
                            }
                        )
                    }
                    val combined = (tracksA.take(4) + tracksB.take(4)).distinctBy { it.id }
                    AiChatMessage(
                        id = replyId,
                        isUser = false,
                        text = geminiComp?.answer ?: localComp,
                        actionBadge = "Сравнение артистов",
                        poweredByGemini = geminiComp != null,
                        thinkingSteps = thoughtSteps.toList(),
                        thinkingSummary = geminiComp?.thoughts,
                        tracks = combined,
                        suggestedPlaylistTitle = "Микс: $nameA × $nameB",
                        suggestedPlaylistDescription = "Совместная подборка двух артистов",
                        followUpPrompts = listOf("Расскажи про $nameA", "Расскажи про $nameB")
                    )
                }

                is AiActionIntent.GeneralMusicChat -> {
                    val wikiTopic = if (networkConnectivity.isOnlineNow()) {
                        recordThought("Ищу проверенную информацию по теме в Wikipedia…")
                        songKnowledgeClient?.fetchGeneralTopicSummary(trimmed)
                    } else null
                    if (wikiTopic != null) {
                        recordThought("Нашёл статью: «${wikiTopic.title}» (${wikiTopic.lang.uppercase()})")
                    }

                    val geminiReply = if (geminiKey.isNotBlank() && geminiAiClient != null && networkConnectivity.isOnlineNow()) {
                        recordThought("Размышляю над вопросом через Gemini 2.5 Flash Thinking…")
                        geminiAiClient.chatTurnWithThinking(
                            apiKey = geminiKey,
                            history = priorMessages,
                            userMessage = trimmed,
                            currentTrack = currentTrack,
                            context = currentCtx,
                            tasteDna = snap.aiState.tasteDna,
                            extraReferenceFacts = wikiTopic?.summary
                        )
                    } else null

                    val spotifyBonusTracks = if (wikiTopic != null && networkConnectivity.isOnlineNow()) {
                        fetchAiCandidateTracks(listOf(wikiTopic.title)).take(4)
                    } else {
                        emptyList()
                    }

                    val smartLocalReply = if (wikiTopic != null) {
                        buildString {
                            appendLine(wikiTopic.summary)
                            wikiTopic.creationHistory?.takeIf { it.isNotBlank() }?.let { hist ->
                                appendLine()
                                append(hist)
                            }
                        }.trim()
                    } else {
                        buildString {
                            append("По этому вопросу у меня нет точной статьи в открытой базе, но я могу мгновенно помочь с музыкой")
                            if (currentTrack != null) {
                                append(" — сейчас играет «${currentTrack.title}» (${currentTrack.artist})")
                            }
                            append(":\n• Напиши «Переведи песню …» или «Переведи: твоя фраза»\n")
                            append("• Спроси «История песни …» или «В каком году вышла …»\n")
                            append("• Попроси «Включи песню …», «Похожее на …» или «Интересный факт о музыке»")
                        }
                    }

                    AiChatMessage(
                        id = replyId,
                        isUser = false,
                        text = geminiReply?.answer ?: smartLocalReply,
                        actionBadge = when {
                            geminiReply != null -> "Gemini 2.5 Thinking"
                            wikiTopic != null -> "Wikipedia + AI"
                            else -> "PulseWave Чат"
                        },
                        poweredByGemini = geminiReply != null,
                        thinkingSteps = thoughtSteps.toList(),
                        thinkingSummary = geminiReply?.thoughts,
                        tracks = spotifyBonusTracks,
                        suggestedPlaylistTitle = wikiTopic?.title?.takeIf { spotifyBonusTracks.isNotEmpty() },
                        suggestedPlaylistDescription = "Подборка по теме".takeIf { spotifyBonusTracks.isNotEmpty() },
                        followUpPrompts = buildList {
                            if (currentTrack != null) add("Переведи эту песню")
                            if (currentTrack != null) add("История этой песни")
                            add("Расскажи интересный факт о музыке")
                            add("Что такое автотюн?")
                        }
                    )
                }

                is AiActionIntent.PlaySpecificSong -> {
                    recordThought("Ищу трек «${intent.songQuery}» в Spotify и собираю очередь…")
                    val resolved = resolveSongAndLyricsByQuery(intent.songQuery)
                    val matched = resolved.track
                    if (matched != null) {
                        val similarPool = fetchAiCandidateTracks(listOf(matched.artist, matched.title))
                        val related = PulseWaveAiEngine.rankTracksForVibe(
                            candidates = similarPool,
                            targetMood = matched.mood,
                            targetEnergy = matched.energy,
                            targetTempoBpm = matched.tempoBpm,
                            keywords = listOf(matched.artist.lowercase()),
                            history = snap.recentHistory,
                            favoriteIds = snap.favoriteTrackIds,
                            excludeTrackId = matched.id,
                            limit = 8
                        )
                        val queue = (listOf(matched) + related).distinctBy { it.id }
                        playbackManager.playTrack(matched, queue)
                        updatedCtx = currentCtx.copy(
                            discussedTrack = matched,
                            discussedSongTitle = matched.title,
                            discussedArtistName = matched.artist,
                            discussedRawLyrics = resolved.rawLyrics ?: currentCtx.discussedRawLyrics
                        )
                        recordThought("Запустил «${matched.title}» (${matched.artist}) + ${related.size} похожих в очередь.")
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = "Включаю «${matched.title}» — ${matched.artist}! В очередь также добавил похожие треки, чтобы музыка не останавливалась.",
                            actionBadge = "Воспроизведение",
                            thinkingSteps = thoughtSteps.toList(),
                            tracks = queue.take(6),
                            suggestedPlaylistTitle = matched.title,
                            suggestedPlaylistDescription = matched.artist,
                            suggestedAccentHex = matched.accentColorHex,
                            followUpPrompts = listOf(
                                "Переведи песню ${matched.artist} - ${matched.title}",
                                "История песни ${matched.artist} - ${matched.title}",
                                "Разбери текст песни ${matched.artist} - ${matched.title}"
                            )
                        )
                    } else {
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = "Не удалось найти трек «${intent.songQuery}» — проверь название или подключение к Spotify.",
                            actionBadge = "Поиск трека",
                            thinkingSteps = thoughtSteps.toList(),
                            followUpPrompts = listOf("Фонк для тренировки в зале", "Новые открытия")
                        )
                    }
                }

                is AiActionIntent.SetSleepTimer -> {
                    if (intent.endOfTrack) {
                        setSleepTimerEndOfTrack()
                    } else {
                        startSleepTimerMinutes(intent.minutes ?: 20)
                    }
                    AiChatMessage(
                        id = replyId,
                        isUser = false,
                        text = parsed.assistantIntroReply,
                        actionBadge = if (intent.endOfTrack) "Таймер: до конца трека" else "Таймер: ${intent.minutes ?: 20} мин",
                        followUpPrompts = listOf("Спокойный чилл", "Разбери текущий трек")
                    )
                }

                is AiActionIntent.ControlPlayback -> {
                    when (intent.command) {
                        AiPlaybackCommand.PAUSE -> if (snap.playbackState.isPlaying) playbackManager.togglePlayPause()
                        AiPlaybackCommand.PLAY -> if (!snap.playbackState.isPlaying) playbackManager.togglePlayPause()
                        AiPlaybackCommand.NEXT -> playbackManager.nextTrack(userInitiated = true)
                        AiPlaybackCommand.PREVIOUS -> playbackManager.previousTrack()
                        AiPlaybackCommand.SHUFFLE_ON -> if (!snap.playbackState.isShuffleEnabled) playbackManager.toggleShuffle()
                    }
                    AiChatMessage(
                        id = replyId,
                        isUser = false,
                        text = parsed.assistantIntroReply,
                        actionBadge = "Управление плеером",
                        followUpPrompts = listOf("Разбери текущий трек", "Похожее на текущий трек")
                    )
                }

                AiActionIntent.ShowTasteDna -> {
                    AiChatMessage(
                        id = replyId,
                        isUser = false,
                        text = parsed.assistantIntroReply,
                        actionBadge = "ДНК твоего вкуса",
                        tasteDna = snap.aiState.tasteDna,
                        followUpPrompts = listOf("Новые открытия", "Фонк для тренировки в зале", "Разбери текущий трек")
                    )
                }

                AiActionIntent.AnalyzeCurrentTrack -> {
                    if (currentTrack == null) {
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = parsed.assistantIntroReply,
                            followUpPrompts = listOf("Разбери текст Blinding Lights", "Разбери текст Starboy", "Фонк для тренировки в зале")
                        )
                    } else {
                        val rawLyrics = controls.value.lyricsUiState
                            .takeIf { it.trackId == currentTrack.id }
                            ?.lyrics?.rawText
                            ?: when (val out = lyricsRepository.getOrFetchLyrics(currentTrack, forceRemoteRefresh = false)) {
                                is LyricsLoadOutcome.Available -> out.lyrics.rawText
                                else -> null
                            }
                        val breakdown = buildEnrichedDeepBreakdown(
                            songTitle = currentTrack.title,
                            artistName = currentTrack.artist,
                            rawLyrics = rawLyrics,
                            track = currentTrack,
                            geminiKey = geminiKey
                        )
                        updatedCtx = currentCtx.copy(
                            discussedTrack = currentTrack,
                            discussedSongTitle = currentTrack.title,
                            discussedArtistName = currentTrack.artist,
                            discussedRawLyrics = rawLyrics
                        )
                        val pool = fetchAiCandidateTracks(listOf(currentTrack.artist))
                        val similar = PulseWaveAiEngine.rankTracksForVibe(
                            candidates = pool,
                            targetMood = currentTrack.mood,
                            targetEnergy = currentTrack.energy,
                            targetTempoBpm = currentTrack.tempoBpm,
                            keywords = listOf(currentTrack.artist.lowercase(), currentTrack.genre.lowercase()).filter { it.length >= 3 },
                            history = snap.recentHistory,
                            favoriteIds = snap.favoriteTrackIds,
                            excludeTrackId = currentTrack.id,
                            limit = 6
                        )
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = "Сделал подробный разбор «${currentTrack.title}» — ${currentTrack.artist}:",
                            actionBadge = if (breakdown.hasRealLyrics) "Разбор текста" else "ИИ-разбор трека",
                            poweredByGemini = breakdown.poweredByGemini,
                            lyricsBreakdown = breakdown,
                            tracks = similar,
                            suggestedPlaylistTitle = if (similar.isNotEmpty()) "Похожее на «${currentTrack.title}»" else null,
                            suggestedPlaylistDescription = "Подобрано PulseWave AI по звучанию и атмосфере",
                            suggestedAccentHex = currentTrack.accentColorHex,
                            followUpPrompts = listOf("Объясни припев", "Какие образы и метафоры?", "Покажи полный текст", "Похожее на текущий трек")
                        )
                    }
                }

                is AiActionIntent.PlayFavorites -> {
                    val favs = snap.favoriteTracks
                    if (favs.isEmpty()) {
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = "В «Любимых треках» пока пусто — поставь лайк нескольким песням, и я сразу их включу!"
                        )
                    } else {
                        playbackManager.playTrackList(favs, shuffle = intent.shuffle)
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = parsed.assistantIntroReply,
                            suggestedPlaylistTitle = "Любимые треки",
                            suggestedPlaylistDescription = "${favs.size} любимых композиций",
                            suggestedAccentHex = 0xFF450AF5L,
                            tracks = favs.take(10),
                            actionBadge = if (intent.shuffle) "Перемешано и запущено" else "Воспроизведение запущено",
                            followUpPrompts = listOf("Скачай 5 любимых треков", "Покажи ДНК моего вкуса")
                        )
                    }
                }

                is AiActionIntent.DownloadFavorites -> {
                    val favs = snap.favoriteTracks.take(intent.maxTracks)
                    if (favs.isEmpty()) {
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = "Нет любимых треков для скачивания — добавь песни в «Любимые»."
                        )
                    } else {
                        downloadTrackBatch(favs, "Любимые треки (ИИ)")
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = "Поставил в загрузку до ${favs.size} любимых треков — они появятся в разделе «Скачанные».",
                            actionBadge = "Скачивание запущено",
                            tracks = favs.take(6)
                        )
                    }
                }

                is AiActionIntent.SimilarToCurrentTrack -> {
                    val namedTrack = if (!intent.queryOverride.isNullOrBlank()) {
                        recordThought("Ищу ориентир «${intent.queryOverride}» для подбора похожих треков…")
                        resolveSongAndLyricsByQuery(intent.queryOverride).track
                    } else null

                    val explicitlyCurrent = trimmed.contains("текущ", ignoreCase = true) ||
                        trimmed.contains("эт", ignoreCase = true)
                    val anchor = namedTrack ?: if (explicitlyCurrent && currentTrack != null) {
                        currentTrack
                    } else {
                        currentCtx.discussedTrack
                            ?: currentTrack
                            ?: snap.favoriteTracks.firstOrNull()
                            ?: snap.recentlyPlayedTracks.firstOrNull()
                    }
                    if (anchor == null) {
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = "Сначала включи или назови хотя бы один трек, чтобы я подобрал максимально похожие композиции."
                        )
                    } else {
                        val queries = listOfNotNull(
                            anchor.artist.takeIf { it.isNotBlank() },
                            anchor.genre.takeIf { it.isNotBlank() && it != "Spotify" && it != "Unknown" }?.let { "$it hits" }
                        )
                        val pool = fetchAiCandidateTracks(queries)
                        val similar = PulseWaveAiEngine.rankTracksForVibe(
                            candidates = pool,
                            targetMood = anchor.mood,
                            targetEnergy = anchor.energy,
                            targetTempoBpm = anchor.tempoBpm,
                            keywords = listOf(anchor.artist.lowercase(), anchor.genre.lowercase()).filter { it.length >= 3 },
                            history = snap.recentHistory,
                            favoriteIds = snap.favoriteTrackIds,
                            excludeTrackId = anchor.id,
                            limit = 12
                        )
                        if (intent.autoPlay && similar.isNotEmpty()) {
                            playbackManager.playTrackList(similar, shuffle = false)
                        }
                        AiChatMessage(
                            id = replyId,
                            isUser = false,
                            text = if (similar.isNotEmpty()) {
                                "Подобрал ${similar.size} треков, близких по атмосфере и звучанию к «${anchor.title}» (${anchor.artist})."
                            } else {
                                "Сейчас не удалось загрузить похожие треки — проверь подключение к Spotify."
                            },
                            suggestedPlaylistTitle = "ИИ-радио: ${anchor.title}",
                            suggestedPlaylistDescription = "Похожее на ${anchor.artist}",
                            suggestedAccentHex = anchor.accentColorHex,
                            tracks = similar,
                            actionBadge = if (intent.autoPlay && similar.isNotEmpty()) "Радио запущено" else "ИИ-радио готово",
                            followUpPrompts = listOf("Разбери текст ${anchor.title}", "Ночная поездка на машине")
                        )
                    }
                }

                is AiActionIntent.AddVibeToQueue -> {
                    val pool = fetchAiCandidateTracks(intent.spotifyQueries)
                    val picked = PulseWaveAiEngine.rankTracksForVibe(
                        candidates = pool,
                        targetMood = intent.targetMood,
                        targetEnergy = 0.65f,
                        targetTempoBpm = 115f,
                        keywords = intent.keywords,
                        history = snap.recentHistory,
                        favoriteIds = snap.favoriteTrackIds,
                        limit = 8
                    )
                    picked.forEach { playbackManager.addToQueue(it) }
                    AiChatMessage(
                        id = replyId,
                        isUser = false,
                        text = if (picked.isNotEmpty()) {
                            "Добавил ${picked.size} треков (${intent.vibeLabel}) в очередь воспроизведения!"
                        } else {
                            "Не нашёл подходящих треков для добавления в очередь."
                        },
                        tracks = picked,
                        actionBadge = if (picked.isNotEmpty()) "+${picked.size} в очередь" else null
                    )
                }

                is AiActionIntent.BuildPlaylist -> {
                    val geminiPlan = if (geminiKey.isNotBlank() && geminiAiClient != null && networkConnectivity.isOnlineNow()) {
                        geminiAiClient.planMusicPrompt(
                            apiKey = geminiKey,
                            userPrompt = trimmed,
                            currentTrack = currentTrack,
                            tasteDna = snap.aiState.tasteDna
                        )
                    } else {
                        null
                    }

                    val effectiveTitle = geminiPlan?.playlistTitle ?: intent.title
                    val effectiveDesc = geminiPlan?.playlistDescription ?: intent.description
                    val effectiveQueries = geminiPlan?.spotifyQueries?.takeIf { it.isNotEmpty() } ?: intent.spotifyQueries
                    val effectiveMood = geminiPlan?.targetMood ?: intent.targetMood
                    val effectiveSleepMins = intent.sleepTimerMinutes ?: geminiPlan?.sleepTimerMinutes
                    val effectiveReply = geminiPlan?.reply ?: parsed.assistantIntroReply

                    val pool = fetchAiCandidateTracks(effectiveQueries)
                    val curated = PulseWaveAiEngine.rankTracksForVibe(
                        candidates = pool,
                        targetMood = effectiveMood,
                        targetEnergy = intent.targetEnergy,
                        targetTempoBpm = intent.targetTempoBpm,
                        keywords = intent.keywords,
                        history = snap.recentHistory,
                        favoriteIds = snap.favoriteTrackIds,
                        limit = 14
                    )

                    if (effectiveSleepMins != null) {
                        startSleepTimerMinutes(effectiveSleepMins)
                    }
                    if (intent.autoPlay && curated.isNotEmpty()) {
                        playbackManager.playTrackList(curated, shuffle = false)
                    }
                    if (intent.downloadAfter && curated.isNotEmpty()) {
                        downloadTrackBatch(curated.take(10), effectiveTitle)
                    }

                    val badge = buildList {
                        if (intent.autoPlay && curated.isNotEmpty()) add("Включено")
                        if (effectiveSleepMins != null) add("Таймер $effectiveSleepMins мин")
                        if (intent.downloadAfter && curated.isNotEmpty()) add("Скачивание")
                    }.joinToString(" • ").ifBlank { if (curated.isNotEmpty()) "${curated.size} треков" else null }

                    val firstTrack = curated.firstOrNull()
                    AiChatMessage(
                        id = replyId,
                        isUser = false,
                        text = if (curated.isNotEmpty()) {
                            effectiveReply
                        } else {
                            "$effectiveReply Не удалось загрузить онлайн-треки — проверь подключение к Spotify или интернету."
                        },
                        suggestedPlaylistTitle = effectiveTitle,
                        suggestedPlaylistDescription = effectiveDesc,
                        suggestedAccentHex = intent.accentColorHex,
                        tracks = curated,
                        actionBadge = badge,
                        poweredByGemini = geminiPlan != null,
                        followUpPrompts = buildList {
                            if (firstTrack != null) add("Разбери текст ${firstTrack.title}")
                            add("Поставь таймер сна на 20 минут")
                            add("Покажи ДНК моего вкуса")
                        }
                    )
                }
            }

            val finalReply = if (aiReply.thinkingSteps.isEmpty() && thoughtSteps.size > 1) {
                aiReply.copy(thinkingSteps = thoughtSteps.toList())
            } else {
                aiReply
            }

            controls.update {
                it.copy(
                    aiState = it.aiState.copy(
                        messages = it.aiState.messages + finalReply,
                        isThinking = false,
                        thinkingStatus = null,
                        conversationContext = updatedCtx
                    )
                )
            }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                controls.update {
                    it.copy(
                        aiState = it.aiState.copy(
                            messages = it.aiState.messages + AiChatMessage(
                                id = "ai_err_${System.currentTimeMillis()}",
                                isUser = false,
                                text = "Не удалось обработать запрос из-за временного сбоя сети. Попробуй отправить ещё раз.",
                                actionBadge = "Сбой сети",
                                followUpPrompts = listOf("Разбери текущий трек", "Переведи эту песню")
                            ),
                            isThinking = false,
                            thinkingStatus = null
                        )
                    )
                }
            }
        }
    }

    private data class ResolvedSongLyrics(
        val track: Track?,
        val title: String,
        val artist: String,
        val rawLyrics: String?
    )

    private suspend fun resolveSongAndLyricsByQuery(songQuery: String): ResolvedSongLyrics = withContext(Dispatchers.IO) {
        val cleaned = songQuery.trim()
        val snap = uiState.value

        // Support "Artist - Title" and "Artist — Title" seamlessly so quick-action buttons hit local cache immediately!
        val dashParts = cleaned.split(Regex("""\s+[-—–]\s+"""), limit = 2).map { it.trim() }.filter { it.isNotBlank() }
        val normalizedQuerySpaces = cleaned.replace(Regex("""\s*[-—–]\s*"""), " ").trim()

        // Check local/cached catalog first (including currently playing track!)
        val localPool = buildList {
            snap.playbackState.currentTrack?.let { add(it) }
            addAll(snap.allCatalogTracks)
            addAll(snap.spotifyLikedTracks)
            addAll(snap.downloadedTracks)
        }.distinctBy { it.id }

        val localHit = localPool.firstOrNull { tr ->
            val combinedAT = "${tr.artist} ${tr.title}"
            val combinedTA = "${tr.title} ${tr.artist}"
            tr.title.equals(cleaned, ignoreCase = true) ||
                tr.title.contains(cleaned, ignoreCase = true) ||
                combinedAT.contains(normalizedQuerySpaces, ignoreCase = true) ||
                combinedTA.contains(normalizedQuerySpaces, ignoreCase = true) ||
                (dashParts.size == 2 && (
                    (tr.artist.contains(dashParts[0], ignoreCase = true) && tr.title.contains(dashParts[1], ignoreCase = true)) ||
                        (tr.title.contains(dashParts[0], ignoreCase = true) && tr.artist.contains(dashParts[1], ignoreCase = true))
                    ))
        }

        val remoteHit = if (localHit == null && spotifyProvider != null && networkConnectivity.isOnlineNow()) {
            val res = runCatching { spotifyProvider.search(normalizedQuerySpaces, limit = 5) }.getOrNull()
            if (res is OnlineResult.Success) {
                val found = res.data.tracks.firstOrNull()
                if (found != null) onlineCatalogRepository.cacheTracks(listOf(found))
                found
            } else null
        } else null

        val track = localHit ?: remoteHit

        // Fetch lyrics: prefer track-based lookup, then direct LRCLIB query search!
        var rawLyrics: String? = null
        var fallbackTitle = track?.title ?: cleaned
        var fallbackArtist = track?.artist ?: ""

        if (track != null) {
            when (val out = lyricsRepository.getOrFetchLyrics(track, forceRemoteRefresh = false)) {
                is LyricsLoadOutcome.Available -> rawLyrics = out.lyrics.rawText
                else -> Unit
            }
        }

        if (rawLyrics.isNullOrBlank()) {
            val lrcQuery = if (track != null) "${track.title} ${track.artist}" else cleaned
            val lrcCandidates = lyricsRepository.searchRemoteCandidates(lrcQuery)
                .ifEmpty { if (track != null) lyricsRepository.searchRemoteCandidates(cleaned) else emptyList() }
            val best = lrcCandidates.firstOrNull()
            if (best != null) {
                rawLyrics = best.bestRawText.takeIf { it.isNotBlank() }
                if (track == null) {
                    fallbackTitle = best.trackName.ifBlank { cleaned }
                    fallbackArtist = best.artistName
                }
            }
        }

        ResolvedSongLyrics(
            track = track,
            title = fallbackTitle,
            artist = fallbackArtist.ifBlank { "Исполнитель" },
            rawLyrics = rawLyrics
        )
    }

    private suspend fun buildEnrichedDeepBreakdown(
        songTitle: String,
        artistName: String,
        rawLyrics: String?,
        track: Track?,
        geminiKey: String
    ): DeepLyricsBreakdown {
        var breakdown = PulseWaveAiEngine.deepAnalyzeLyrics(
            songTitle = songTitle,
            artistName = artistName,
            rawLyrics = rawLyrics,
            track = track
        )
        // Auto-translate chorus lines into Russian when analyzing a foreign-language song!
        if (
            breakdown.hasRealLyrics &&
            breakdown.chorusLines.isNotEmpty() &&
            networkConnectivity.isOnlineNow() &&
            songKnowledgeClient != null
        ) {
            val (srcCode, _) = PulseWaveAiEngine.detectLanguageCodeAndLabel(breakdown.chorusLines.joinToString(" "))
            if (srcCode != "ru") {
                val translatedPairs = songKnowledgeClient.translateLyricsLineByLine(
                    lines = breakdown.chorusLines.take(4),
                    sourceLangCode = srcCode,
                    targetLangCode = "ru",
                    maxUniqueLines = 4
                )
                if (translatedPairs.isNotEmpty()) {
                    breakdown = breakdown.copy(translatedChorusLines = translatedPairs.map { it.translated })
                }
            }
        }
        if (
            breakdown.hasRealLyrics &&
            !breakdown.fullCleanLyrics.isNullOrBlank() &&
            geminiKey.isNotBlank() &&
            geminiAiClient != null &&
            networkConnectivity.isOnlineNow()
        ) {
            val enriched = geminiAiClient.deepAnalyzeLyricsWithGemini(
                apiKey = geminiKey,
                songTitle = breakdown.songTitle,
                artistName = breakdown.artistName,
                cleanLyrics = breakdown.fullCleanLyrics
            )
            if (enriched != null) {
                breakdown = breakdown.copy(
                    coreMeaning = enriched.coreMeaning,
                    emotionalArc = enriched.emotionalArc.ifBlank { breakdown.emotionalArc },
                    chorusMeaning = enriched.chorusMeaning ?: breakdown.chorusMeaning,
                    motifs = enriched.motifs.ifEmpty { breakdown.motifs },
                    poweredByGemini = true
                )
            }
        }
        return breakdown
    }

    private suspend fun fetchAiCandidateTracks(queries: List<String>): List<Track> = withContext(Dispatchers.IO) {
        val snap = uiState.value
        val localPool = if (networkConnectivity.isOnlineNow()) {
            snap.allCatalogTracks + snap.spotifyLikedTracks + snap.downloadedTracks + snap.recentlyPlayedTracks
        } else {
            snap.downloadedTracks
        }
        val provider = spotifyProvider
        if (provider == null || !networkConnectivity.isOnlineNow()) {
            return@withContext localPool.distinctBy { it.id }
        }
        val fetched = mutableListOf<Track>()
        for (q in queries.distinct().take(3)) {
            val res = runCatching { provider.search(q, limit = 10) }.getOrNull()
            if (res is OnlineResult.Success) {
                fetched.addAll(res.data.tracks)
            }
        }
        if (fetched.isNotEmpty()) {
            onlineCatalogRepository.cacheTracks(fetched.distinctBy { it.id })
        }
        (fetched + localPool).distinctBy { it.id }
    }

    private data class UserDataSnapshot(
        val settings: AppSettings,
        val favoriteIds: Set<String>,
        val favoriteAddedAtMap: Map<String, Long>,
        val history: List<ListeningHistoryItem>,
        val searchQueries: List<String>,
        val userPlaylists: List<Playlist>
    )

    private data class PlaybackBundle(
        val playbackState: PlaybackState,
        val playbackMessage: String?,
        val restoreSession: RestoredSession?,
        val availableDevices: List<SpotifyDevice> = emptyList(),
        val isLoadingDevices: Boolean = false
    )

    private data class DownloadBundle(
        val cachedTracks: List<Track>,
        val downloadStates: Map<String, TrackDownloadState>,
        val isOnline: Boolean,
        val usedBytes: Long,
        val availableBytes: Long
    )

    companion object {
        fun factory(
            musicRepository: MusicRepository,
            onlineCatalogRepository: OnlineCatalogRepository,
            playlistRepository: PlaylistRepository,
            favoritesRepository: FavoritesRepository,
            historyRepository: HistoryRepository,
            lyricsRepository: LyricsRepository,
            recommendationRepository: RecommendationRepository,
            duplicateCleanupManager: DuplicateCleanupManager,
            downloadedTrackDao: DownloadedTrackDao,
            settingsRepository: SettingsRepository,
            permissionManager: PermissionManager,
            playbackManager: PlaybackManager,
            downloadManager: TrackDownloadManager,
            storageSpaceChecker: StorageSpaceChecker,
            networkConnectivity: NetworkConnectivity,
            spotifyAuthManager: SpotifyAuthManager? = null,
            spotifyProvider: SpotifyMusicProvider? = null,
            deezerProvider: DeezerWorldMusicProvider? = null,
            audiusProvider: AudiusMusicProvider? = null,
            geminiAiClient: GeminiAiClient? = null,
            songKnowledgeClient: SongKnowledgeAndTranslateClient? = null
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainUiViewModel(
                    musicRepository = musicRepository,
                    onlineCatalogRepository = onlineCatalogRepository,
                    playlistRepository = playlistRepository,
                    favoritesRepository = favoritesRepository,
                    historyRepository = historyRepository,
                    lyricsRepository = lyricsRepository,
                    recommendationRepository = recommendationRepository,
                    duplicateCleanupManager = duplicateCleanupManager,
                    downloadedTrackDao = downloadedTrackDao,
                    settingsRepository = settingsRepository,
                    permissionManager = permissionManager,
                    playbackManager = playbackManager,
                    downloadManager = downloadManager,
                    storageSpaceChecker = storageSpaceChecker,
                    networkConnectivity = networkConnectivity,
                    spotifyAuthManager = spotifyAuthManager,
                    spotifyProvider = spotifyProvider,
                    deezerProvider = deezerProvider,
                    audiusProvider = audiusProvider,
                    geminiAiClient = geminiAiClient,
                    songKnowledgeClient = songKnowledgeClient
                ) as T
            }
        }
    }
}
