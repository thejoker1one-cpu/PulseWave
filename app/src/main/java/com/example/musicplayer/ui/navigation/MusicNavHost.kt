package com.example.musicplayer.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.musicplayer.R
import com.example.musicplayer.domain.model.AppLanguage
import com.example.musicplayer.domain.model.AppThemeMode
import com.example.musicplayer.domain.model.CoverQuality
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.usecase.LibraryCategory
import com.example.musicplayer.domain.usecase.SearchFilter
import com.example.musicplayer.ui.MainUiState
import com.example.musicplayer.ui.MainUiViewModel
import com.example.musicplayer.ui.components.DevicePickerSheet
import com.example.musicplayer.ui.components.MinecraftHotbarNav
import com.example.musicplayer.ui.components.MiniPlayerBar
import com.example.musicplayer.ui.components.PulseWaveSplashOverlay
import com.example.musicplayer.ui.components.SleepTimerSheet
import com.example.musicplayer.ui.components.SpotifyProfileSheet
import com.example.musicplayer.ui.components.minecraftStoneBackground
import com.example.musicplayer.ui.screens.artist.ArtistDetailScreen
import com.example.musicplayer.ui.screens.downloads.DownloadsScreen
import com.example.musicplayer.ui.screens.favorites.FavoritesScreen
import com.example.musicplayer.ui.screens.history.HistoryScreen
import com.example.musicplayer.ui.screens.home.HomeScreen
import com.example.musicplayer.ui.screens.library.DuplicatesScreen
import com.example.musicplayer.ui.screens.library.LibraryScreen
import com.example.musicplayer.ui.screens.lyrics.LyricsScreen
import com.example.musicplayer.ui.screens.player.PlayerScreen
import com.example.musicplayer.ui.screens.playlists.PlaylistDetailScreen
import com.example.musicplayer.ui.screens.playlists.PlaylistsScreen
import com.example.musicplayer.ui.screens.playlists.SmartPlaylistDetailScreen
import com.example.musicplayer.ui.screens.playlists.SmartPlaylistsScreen
import com.example.musicplayer.ui.screens.profile.ProfileScreen
import com.example.musicplayer.ui.screens.recommendations.RecommendationsScreen
import com.example.musicplayer.ui.screens.search.SearchDetailScreen
import com.example.musicplayer.ui.screens.search.SearchScreen
import com.example.musicplayer.ui.screens.settings.SettingsScreen
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicAppRoot(
    uiState: MainUiState,
    viewModel: MainUiViewModel,
    onLanguageSelected: (AppLanguage) -> Unit,
    onThemeSelected: (AppThemeMode) -> Unit,
    onCoverQualitySelected: (CoverQuality) -> Unit,
    onStartSpotifyLogin: () -> Unit = {}
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route
    val snackbarHostState = remember { SnackbarHostState() }

    // Shared track-to-playlist picker target accessible from every screen
    var pendingPlaylistTrack by remember { mutableStateOf<Track?>(null) }
    // Shared Sleep Timer Bottom Sheet accessible from Home, Library, and Player
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    // Shared Spotify Profile & Tools Sheet opened from top-left avatar
    var showProfileSheet by remember { mutableStateOf(false) }
    // Shared Spotify Connect Device Picker Sheet accessible from Player, Profile, Drawer & Settings
    var showDevicePickerSheet by remember { mutableStateOf(false) }
    // Launch Heartbeat + PulseWave Splash Animation shown once on app startup
    var showSplash by remember { mutableStateOf(true) }

    // Auto-load synced Spotify-style lyrics whenever the active track changes
    val activeTrackIdForLyrics = uiState.playbackState.currentTrack?.id
    LaunchedEffect(activeTrackIdForLyrics) {
        if (activeTrackIdForLyrics != null) {
            viewModel.loadLyricsForCurrentTrack(forceRefresh = false)
        }
    }

    LaunchedEffect(uiState.snackbarNotice) {
        val message = uiState.snackbarNotice
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearNotice()
        }
    }

    val allKnownTracksById = remember(
        uiState.downloadedTracks,
        uiState.allCatalogTracks,
        uiState.spotifyLikedTracks,
        uiState.recentlyPlayedTracks,
        uiState.searchUiState.remoteTracks,
        uiState.artistProfileState.tracks,
        uiState.playbackState.queue,
        uiState.aiState.djTracks,
        uiState.aiState.messages
    ) {
        val aiMsgTracks = uiState.aiState.messages.flatMap { it.tracks }
        (
            uiState.allCatalogTracks +
                uiState.spotifyLikedTracks +
                uiState.recentlyPlayedTracks +
                uiState.searchUiState.remoteTracks +
                uiState.artistProfileState.tracks +
                uiState.playbackState.queue +
                uiState.aiState.djTracks +
                aiMsgTracks +
                uiState.downloadedTracks
            ).associateBy { it.id }
    }

    val showChrome = currentRoute != AppDestination.Player.route &&
        currentRoute != AppDestination.Lyrics.route

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .minecraftStoneBackground(MaterialTheme.colorScheme.background)
    ) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(2.dp),
                    containerColor = Color(0xFF23262D),
                    contentColor = Color.White,
                    actionColor = VibrantGreen
                )
            }
        },
        bottomBar = {
            if (showChrome) {
                Column {
                    val miniTrack = uiState.playbackState.currentTrack
                    AnimatedVisibility(
                        visible = miniTrack != null,
                        enter = slideInVertically(tween(260)) { it } + fadeIn(tween(220)),
                        exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(180))
                    ) {
                        MiniPlayerBar(
                            playbackState = uiState.playbackState,
                            isFavorite = miniTrack != null && miniTrack.id in uiState.favoriteTrackIds,
                            onOpenPlayer = { navController.navigate(AppDestination.Player.route) },
                            onToggleFavorite = { miniTrack?.let { viewModel.toggleFavoriteTrack(it.id) } },
                            onPreviousClick = viewModel::previousTrack,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onNextClick = viewModel::nextTrack
                        )
                    }
                    MinecraftHotbarNav(
                        currentDestination = currentDestination,
                        onSelectTab = ::navigateToTab
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppDestination.Home.route,
            enterTransition = { fadeIn(animationSpec = tween(240)) },
            exitTransition = { fadeOut(animationSpec = tween(180)) },
            popEnterTransition = { fadeIn(animationSpec = tween(220)) },
            popExitTransition = { fadeOut(animationSpec = tween(180)) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(AppDestination.Home.route) {
                HomeScreen(
                    uiState = uiState,
                    onRetryCatalog = viewModel::refreshCatalogAndDownloads,
                    onSelectHomeGenre = viewModel::selectHomeGenre,
                    onTrackClick = viewModel::selectTrack,
                    onDownloadTrack = viewModel::startDownload,
                    onCancelDownload = viewModel::cancelDownload,
                    onRetryDownload = viewModel::retryDownload,
                    onToggleFavorite = viewModel::toggleFavoriteTrack,
                    onAddToPlaylistClick = { pendingPlaylistTrack = it },
                    onAddToQueueClick = viewModel::addToQueue,
                    onArtistClick = { artistId ->
                        navController.navigate(AppDestination.ArtistDetail.createRoute(artistId))
                    },
                    onAlbumClick = viewModel::playSpotifyAlbum,
                    onRemotePlaylistClick = viewModel::playSpotifyRemotePlaylist,
                    onGenreSearchClick = { genreName ->
                        viewModel.applyGenreSearch(genreName)
                        navigateToTab(AppDestination.Search.route)
                    },
                    onResumeRestoredSession = viewModel::resumeRestoredSession,
                    onDismissRestorePrompt = viewModel::dismissRestorePrompt,
                    onOpenDownloads = { navController.navigate(AppDestination.Downloads.route) },
                    onOpenSettings = { navController.navigate(AppDestination.Settings.route) },
                    onOpenLibrary = {
                        viewModel.selectLibraryCategory(LibraryCategory.ALL_SONGS)
                        navigateToTab(AppDestination.Library.route)
                    },
                    onOpenAi = { navigateToTab(AppDestination.Ai.route) },
                    onLaunchAiDj = {
                        viewModel.launchAiDj(null)
                        navigateToTab(AppDestination.Ai.route)
                    },
                    onOpenSmartPlaylists = { navController.navigate(AppDestination.SmartPlaylists.route) },
                    onOpenSmartPlaylistDetail = { smartId ->
                        navController.navigate(AppDestination.SmartPlaylistDetail.createRoute(smartId))
                    },
                    onOpenFavorites = { navController.navigate(AppDestination.Favorites.route) },
                    onOpenHistory = { navController.navigate(AppDestination.History.route) },
                    onOpenSleepTimer = { showSleepTimerSheet = true },
                    onOpenProfileDrawer = { showProfileSheet = true },
                    onOpenDevices = { showDevicePickerSheet = true },
                    onConnectSpotify = onStartSpotifyLogin,
                    onToggleMinecraftAmbientMusic = {
                        viewModel.setMinecraftAmbientMusicEnabled(!uiState.settings.minecraftAmbientMusicEnabled)
                    }
                )
            }
            composable(AppDestination.Search.route) {
                SearchScreen(
                    uiState = uiState,
                    onQueryChange = viewModel::updateSearchQuery,
                    onSubmitQuery = viewModel::submitSearchQuery,
                    onSaveSearchQuery = viewModel::saveSearchQueryOnly,
                    onFilterSelected = viewModel::setSearchFilter,
                    onRemoveHistoryItem = viewModel::removeSearchHistoryItem,
                    onClearHistory = viewModel::clearSearchHistory,
                    onGenreClick = viewModel::applyGenreSearch,
                    onTrackClick = viewModel::selectTrack,
                    onDownloadTrack = viewModel::startDownload,
                    onCancelDownload = viewModel::cancelDownload,
                    onRetryDownload = viewModel::retryDownload,
                    onToggleFavorite = viewModel::toggleFavoriteTrack,
                    onAddToPlaylistClick = { pendingPlaylistTrack = it },
                    onAddToQueueClick = viewModel::addToQueue,
                    onArtistClick = { artistId ->
                        navController.navigate(AppDestination.ArtistDetail.createRoute(artistId))
                    },
                    onAlbumClick = viewModel::playSpotifyAlbum,
                    onPlaylistClick = { playlist ->
                        navController.navigate(AppDestination.PlaylistDetail.createRoute(playlist.id))
                    },
                    onRemotePlaylistClick = viewModel::playSpotifyRemotePlaylist,
                    onPodcastClick = viewModel::playSpotifyPodcast,
                    onOpenDetailedResults = { filter ->
                        navController.navigate(AppDestination.SearchDetail.createRoute(filter.name))
                    },
                    onOpenSmartPlaylistDetail = { smartId ->
                        navController.navigate(AppDestination.SmartPlaylistDetail.createRoute(smartId))
                    },
                    onOpenProfileDrawer = { showProfileSheet = true }
                )
            }
            composable(
                route = AppDestination.SearchDetail.route,
                arguments = listOf(navArgument("filter") { type = NavType.StringType })
            ) { entry ->
                val filterName = entry.arguments?.getString("filter").orEmpty()
                val category = runCatching { SearchFilter.valueOf(filterName) }.getOrDefault(SearchFilter.SONGS)
                SearchDetailScreen(
                    category = category,
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onTrackClick = viewModel::selectTrack,
                    onDownloadTrack = viewModel::startDownload,
                    onCancelDownload = viewModel::cancelDownload,
                    onRetryDownload = viewModel::retryDownload,
                    onToggleFavorite = viewModel::toggleFavoriteTrack,
                    onAddToPlaylistClick = { pendingPlaylistTrack = it },
                    onAddToQueueClick = viewModel::addToQueue,
                    onArtistClick = { artistId ->
                        navController.navigate(AppDestination.ArtistDetail.createRoute(artistId))
                    },
                    onAlbumClick = viewModel::playSpotifyAlbum,
                    onPlaylistClick = { playlist ->
                        navController.navigate(AppDestination.PlaylistDetail.createRoute(playlist.id))
                    },
                    onRemotePlaylistClick = viewModel::playSpotifyRemotePlaylist,
                    onPodcastClick = viewModel::playSpotifyPodcast
                )
            }
            composable(AppDestination.Library.route) {
                LibraryScreen(
                    uiState = uiState,
                    onSelectCategory = viewModel::selectLibraryCategory,
                    onSelectSortOption = viewModel::setLibrarySortOption,
                    onSelectSourceFilter = viewModel::setLibrarySourceFilter,
                    onInlineQueryChange = viewModel::updateLibraryInlineQuery,
                    onRefreshCatalog = viewModel::refreshCatalogAndDownloads,
                    onTrackClick = viewModel::selectTrack,
                    onDownloadTrack = viewModel::startDownload,
                    onCancelDownload = viewModel::cancelDownload,
                    onRetryDownload = viewModel::retryDownload,
                    onToggleFavorite = viewModel::toggleFavoriteTrack,
                    onAddToPlaylistClick = { pendingPlaylistTrack = it },
                    onAddToQueueClick = viewModel::addToQueue,
                    onArtistClick = { artistId ->
                        navController.navigate(AppDestination.ArtistDetail.createRoute(artistId))
                    },
                    onAlbumClick = viewModel::playSpotifyAlbum,
                    onPlaylistClick = { playlist ->
                        navController.navigate(AppDestination.PlaylistDetail.createRoute(playlist.id))
                    },
                    onRemotePlaylistClick = viewModel::playSpotifyRemotePlaylist,
                    onDownloadFavorites = viewModel::downloadAllFavorites,
                    onDownloadPlaylist = viewModel::downloadPlaylist,
                    onDownloadRemotePlaylist = viewModel::downloadRemotePlaylist,
                    onOpenPlaylists = { navController.navigate(AppDestination.Playlists.route) },
                    onOpenSmartPlaylists = { navController.navigate(AppDestination.SmartPlaylists.route) },
                    onOpenSmartPlaylistDetail = { smartId ->
                        navController.navigate(AppDestination.SmartPlaylistDetail.createRoute(smartId))
                    },
                    onOpenFavorites = { navController.navigate(AppDestination.Favorites.route) },
                    onOpenHistory = { navController.navigate(AppDestination.History.route) },
                    onOpenDuplicates = { navController.navigate(AppDestination.Duplicates.route) },
                    onOpenDownloads = { navController.navigate(AppDestination.Downloads.route) },
                    onOpenSleepTimer = { showSleepTimerSheet = true },
                    onOpenProfileDrawer = { showProfileSheet = true }
                )
            }
            composable(AppDestination.Downloads.route) {
                DownloadsScreen(
                    downloadedTracks = uiState.downloadedTracks,
                    downloadStates = uiState.downloadStates,
                    activeOrFailedItems = uiState.activeOrFailedDownloads,
                    usedBytes = uiState.usedDownloadBytes,
                    availableBytes = uiState.availableStorageBytes,
                    currentTrackId = uiState.playbackState.currentTrack?.id,
                    favoriteTrackIds = uiState.favoriteTrackIds,
                    onBack = { navController.popBackStack() },
                    onPlayAllOffline = { viewModel.selectTrackList(uiState.downloadedTracks) },
                    onTrackClick = viewModel::selectTrack,
                    onToggleFavorite = viewModel::toggleFavoriteTrack,
                    onCancelDownload = viewModel::cancelDownload,
                    onRetryDownload = viewModel::retryDownload,
                    onDeleteDownload = viewModel::deleteDownload
                )
            }
            composable(AppDestination.Ai.route) {
                RecommendationsScreen(
                    uiState = uiState,
                    onTrackClick = viewModel::selectTrack,
                    onPlayTrackList = viewModel::selectTrackList,
                    onToggleFavorite = viewModel::toggleFavoriteTrack,
                    onDownloadTrack = viewModel::startDownload,
                    onCancelDownload = viewModel::cancelDownload,
                    onRetryDownload = viewModel::retryDownload,
                    onAddToPlaylistClick = { pendingPlaylistTrack = it },
                    onAddToQueueClick = viewModel::addToQueue,
                    onOpenSmartPlaylists = { navController.navigate(AppDestination.SmartPlaylists.route) },
                    onSendAiPrompt = viewModel::sendAiPrompt,
                    onClearAiChat = viewModel::clearAiChat,
                    onCancelAiThinking = viewModel::cancelAiThinking,
                    onShowNotice = viewModel::showNotice,
                    onLaunchAiDj = viewModel::launchAiDj,
                    onPivotAiDjVibe = viewModel::pivotAiDjVibe,
                    onSaveAiPlaylist = viewModel::saveAiPlaylist,
                    onDownloadAiTracks = viewModel::downloadAiTracks,
                    onAddAiTracksToQueue = viewModel::addAiTracksToQueue,
                    onSaveGeminiKey = viewModel::setGeminiApiKey
                )
            }
            composable(
                route = AppDestination.ArtistDetail.route,
                arguments = listOf(navArgument("artistId") { type = NavType.StringType })
            ) { entry ->
                val rawArtistArg = entry.arguments?.getString("artistId").orEmpty()
                val artistId = android.net.Uri.decode(rawArtistArg)
                LaunchedEffect(artistId) {
                    viewModel.loadArtistProfile(artistId)
                }
                val isCurrentArtistLoaded = uiState.artistProfileState.artistId == artistId
                val effectiveProfileState = if (isCurrentArtistLoaded) {
                    uiState.artistProfileState
                } else {
                    com.example.musicplayer.ui.ArtistProfileUiState(artistId = artistId, isLoading = true)
                }
                val artistAlbums = if (isCurrentArtistLoaded) {
                    uiState.artistProfileState.albums
                        .ifEmpty { uiState.albums.filter { it.artistId == artistId } }
                } else {
                    emptyList()
                }

                ArtistDetailScreen(
                    profileState = effectiveProfileState,
                    albums = artistAlbums,
                    currentTrackId = uiState.playbackState.currentTrack?.id,
                    favoriteTrackIds = uiState.favoriteTrackIds,
                    downloadStates = uiState.downloadStates,
                    isArtistFavorited = artistId in uiState.favoriteArtistIds,
                    onBack = { navController.popBackStack() },
                    onPlayAll = { viewModel.selectTrackList(effectiveProfileState.tracks, shuffle = false) },
                    onShufflePlay = { viewModel.selectTrackList(effectiveProfileState.tracks, shuffle = true) },
                    onToggleFavoriteArtist = { viewModel.toggleFavoriteArtist(artistId) },
                    onTrackClick = { track -> viewModel.selectTrack(track, effectiveProfileState.tracks) },
                    onDownloadTrack = viewModel::startDownload,
                    onCancelDownload = viewModel::cancelDownload,
                    onRetryDownload = viewModel::retryDownload,
                    onToggleFavoriteTrack = viewModel::toggleFavoriteTrack,
                    onAddToPlaylistClick = { pendingPlaylistTrack = it },
                    onAddToQueueClick = viewModel::addToQueue,
                    onAlbumClick = viewModel::playSpotifyAlbum,
                    onRetry = { viewModel.loadArtistProfile(artistId) }
                )
            }
            composable(
                route = AppDestination.Player.route,
                enterTransition = {
                    slideInVertically(tween(320)) { it / 3 } + fadeIn(tween(260))
                },
                exitTransition = { fadeOut(tween(200)) },
                popEnterTransition = { fadeIn(tween(220)) },
                popExitTransition = {
                    slideOutVertically(tween(260)) { it / 3 } + fadeOut(tween(200))
                }
            ) {
                val currentTrack = uiState.playbackState.currentTrack
                val currentArtist = currentTrack?.let { tr ->
                    (uiState.artists + uiState.followedArtists + uiState.searchResults.artists)
                        .firstOrNull { it.id == tr.artistId || it.name.equals(tr.artist, ignoreCase = true) }
                }
                val currentAlbum = currentTrack?.let { tr ->
                    (uiState.albums + uiState.popularAlbums + uiState.savedAlbums)
                        .firstOrNull { it.id == tr.albumId || it.title.equals(tr.album, ignoreCase = true) }
                }
                PlayerScreen(
                    playbackState = uiState.playbackState,
                    lyricsUiState = uiState.lyricsUiState,
                    coverQuality = uiState.settings.coverQuality,
                    isFavorite = currentTrack != null && currentTrack.id in uiState.favoriteTrackIds,
                    userPlaylists = uiState.userPlaylists,
                    currentArtist = currentArtist,
                    currentAlbum = currentAlbum,
                    currentDownloadState = currentTrack?.let { uiState.downloadStates[it.id] },
                    onBack = { navController.popBackStack() },
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onNextTrack = viewModel::nextTrack,
                    onPreviousTrack = viewModel::previousTrack,
                    onSeekTo = viewModel::seekTo,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeatMode = viewModel::cycleRepeatMode,
                    onVolumeChange = viewModel::setVolume,
                    onToggleFavorite = {
                        currentTrack?.let { viewModel.toggleFavoriteTrack(it.id) }
                    },
                    onDownloadTrack = viewModel::startDownload,
                    onCancelDownload = viewModel::cancelDownload,
                    onJumpToQueueIndex = viewModel::jumpToQueueIndex,
                    onRemoveFromQueue = viewModel::removeFromQueue,
                    onMoveQueueItem = viewModel::moveQueueItem,
                    onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                    onCreatePlaylistAndAdd = viewModel::createPlaylistAndAddTrack,
                    onOpenLyrics = { navController.navigate(AppDestination.Lyrics.route) },
                    onOpenSleepTimer = { showSleepTimerSheet = true },
                    onOpenDevices = { showDevicePickerSheet = true },
                    onOpenArtist = { artistId ->
                        navController.navigate(AppDestination.ArtistDetail.createRoute(artistId))
                    },
                    onPlayAlbum = viewModel::playSpotifyAlbum,
                    aiTrackAnalysis = uiState.aiState.activeTrackAnalysis,
                    isAnalyzingTrack = uiState.aiState.isAnalyzingTrack,
                    onStartAiRadio = viewModel::startAiRadioForTrack,
                    onAnalyzeTrack = viewModel::analyzeTrackWithAi,
                    onDiscussTrackInChat = { tr ->
                        viewModel.openTrackDiscussionInChat(tr)
                        navController.popBackStack()
                        navigateToTab(AppDestination.Ai.route)
                    },
                    onDismissTrackAnalysis = viewModel::dismissTrackAnalysis,
                    onPlaySimilarTrack = viewModel::selectTrack
                )
            }
            composable(
                route = AppDestination.Lyrics.route,
                enterTransition = {
                    slideInVertically(tween(300)) { it / 4 } + fadeIn(tween(240))
                },
                popExitTransition = {
                    slideOutVertically(tween(240)) { it / 4 } + fadeOut(tween(180))
                }
            ) {
                val activeTrackId = uiState.playbackState.currentTrack?.id
                LaunchedEffect(activeTrackId) {
                    viewModel.loadLyricsForCurrentTrack(forceRefresh = false)
                }
                LyricsScreen(
                    playbackState = uiState.playbackState,
                    lyricsUiState = uiState.lyricsUiState,
                    onBack = { navController.popBackStack() },
                    onRetryFetch = { viewModel.loadLyricsForCurrentTrack(forceRefresh = true) },
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSeekTo = viewModel::seekTo,
                    onSaveManualLyrics = viewModel::saveManualLyrics,
                    onAdjustOffset = viewModel::adjustLyricsOffset,
                    onStampLineTimestamp = viewModel::stampLyricsLineTimestamp,
                    onSearchLyricsCandidates = viewModel::searchLyricsCandidates,
                    onApplyLyricsCandidate = viewModel::applyLyricsCandidate
                )
            }
            composable(AppDestination.Playlists.route) {
                PlaylistsScreen(
                    playlists = uiState.userPlaylists,
                    smartPlaylists = uiState.smartPlaylists,
                    onBack = { navController.popBackStack() },
                    onOpenPlaylist = { playlistId ->
                        navController.navigate(AppDestination.PlaylistDetail.createRoute(playlistId))
                    },
                    onOpenSmartPlaylists = { navController.navigate(AppDestination.SmartPlaylists.route) },
                    onOpenSmartPlaylistDetail = { smartId ->
                        navController.navigate(AppDestination.SmartPlaylistDetail.createRoute(smartId))
                    },
                    onPlayPlaylist = { playlist ->
                        val tracks = playlist.trackIds.mapNotNull { allKnownTracksById[it] }
                        viewModel.selectTrackList(tracks)
                    },
                    onDownloadPlaylist = viewModel::downloadPlaylist,
                    onCreatePlaylist = viewModel::createPlaylist,
                    onRenamePlaylist = viewModel::renamePlaylist,
                    onDeletePlaylist = viewModel::deletePlaylist
                )
            }
            composable(AppDestination.SmartPlaylists.route) {
                SmartPlaylistsScreen(
                    smartPlaylists = uiState.smartPlaylists,
                    onBack = { navController.popBackStack() },
                    onOpenSmartPlaylist = { smartId ->
                        navController.navigate(AppDestination.SmartPlaylistDetail.createRoute(smartId))
                    },
                    onPlaySmartPlaylist = { smart, shuffle ->
                        viewModel.selectTrackList(smart.tracks, shuffle = shuffle)
                    }
                )
            }
            composable(
                route = AppDestination.SmartPlaylistDetail.route,
                arguments = listOf(navArgument("smartId") { type = NavType.StringType })
            ) { entry ->
                val smartId = entry.arguments?.getString("smartId").orEmpty()
                val smart = uiState.smartPlaylists.firstOrNull { it.id == smartId }
                SmartPlaylistDetailScreen(
                    smartPlaylist = smart,
                    currentTrackId = uiState.playbackState.currentTrack?.id,
                    favoriteTrackIds = uiState.favoriteTrackIds,
                    downloadStates = uiState.downloadStates,
                    onBack = { navController.popBackStack() },
                    onPlayAll = { smart?.let { viewModel.selectTrackList(it.tracks, shuffle = false) } },
                    onShufflePlay = { smart?.let { viewModel.selectTrackList(it.tracks, shuffle = true) } },
                    onTrackClick = viewModel::selectTrack,
                    onToggleFavorite = viewModel::toggleFavoriteTrack,
                    onDownloadTrack = viewModel::startDownload,
                    onCancelDownload = viewModel::cancelDownload,
                    onRetryDownload = viewModel::retryDownload,
                    onAddToPlaylistClick = { pendingPlaylistTrack = it },
                    onAddToQueueClick = viewModel::addToQueue
                )
            }
            composable(
                route = AppDestination.PlaylistDetail.route,
                arguments = listOf(navArgument("playlistId") { type = NavType.LongType })
            ) { entry ->
                val playlistId = entry.arguments?.getLong("playlistId") ?: -1L
                val playlist = uiState.userPlaylists.firstOrNull { it.id == playlistId }
                val tracks = playlist?.trackIds?.mapNotNull { allKnownTracksById[it] }.orEmpty()
                val availableToAdd = (
                    uiState.downloadedTracks +
                        uiState.allCatalogTracks +
                        uiState.spotifyLikedTracks +
                        uiState.recentlyPlayedTracks +
                        uiState.searchUiState.remoteTracks
                    ).distinctBy { it.id }

                PlaylistDetailScreen(
                    playlist = playlist,
                    tracks = tracks,
                    availableTracksToAdd = availableToAdd,
                    currentTrackId = uiState.playbackState.currentTrack?.id,
                    downloadStates = uiState.downloadStates,
                    onBack = { navController.popBackStack() },
                    onPlayAll = { viewModel.selectTrackList(tracks, shuffle = false) },
                    onShufflePlay = { viewModel.selectTrackList(tracks, shuffle = true) },
                    onDownloadAll = { playlist?.let(viewModel::downloadPlaylist) },
                    onDownloadTrack = viewModel::startDownload,
                    onCancelDownload = viewModel::cancelDownload,
                    onTrackClick = { track -> viewModel.selectTrack(track, tracks) },
                    onAddTrack = { track -> viewModel.addTrackToPlaylist(playlistId, track) },
                    onRemoveTrack = { trackId -> viewModel.removeTrackFromPlaylist(playlistId, trackId) },
                    onMoveTrack = { from, to -> viewModel.moveTrackInPlaylist(playlistId, from, to) },
                    onRenamePlaylist = { name, desc -> viewModel.renamePlaylist(playlistId, name, desc) },
                    onDeletePlaylist = { viewModel.deletePlaylist(playlistId) }
                )
            }
            composable(AppDestination.Favorites.route) {
                val similarToFavs = uiState.recommendationBundle.similarTracks
                    .ifEmpty { uiState.recommendationBundle.byGenres }
                FavoritesScreen(
                    favoriteTracks = uiState.favoriteTracks,
                    similarRecommendations = similarToFavs,
                    sortOption = uiState.favoritesSortOption,
                    currentTrackId = uiState.playbackState.currentTrack?.id,
                    downloadStates = uiState.downloadStates,
                    onSortChange = viewModel::setFavoritesSortOption,
                    onPlayAll = { viewModel.selectTrackList(uiState.favoriteTracks, shuffle = false) },
                    onShufflePlay = { viewModel.selectTrackList(uiState.favoriteTracks, shuffle = true) },
                    onDownloadAll = viewModel::downloadAllFavorites,
                    onTrackClick = viewModel::selectTrack,
                    onDownloadTrack = viewModel::startDownload,
                    onCancelDownload = viewModel::cancelDownload,
                    onRetryDownload = viewModel::retryDownload,
                    onToggleFavorite = viewModel::toggleFavoriteTrack,
                    onAddToPlaylistClick = { pendingPlaylistTrack = it },
                    onAddToQueueClick = viewModel::addToQueue,
                    onArtistClick = { artistId ->
                        navController.navigate(AppDestination.ArtistDetail.createRoute(artistId))
                    },
                    onOpenRecommendations = { navigateToTab(AppDestination.Ai.route) },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(AppDestination.History.route) {
                HistoryScreen(
                    historyItems = uiState.recentHistory,
                    tracksById = allKnownTracksById,
                    spotifyRecentTracks = uiState.recentlyPlayedTracks,
                    currentTrackId = uiState.playbackState.currentTrack?.id,
                    favoriteTrackIds = uiState.favoriteTrackIds,
                    onTrackClick = viewModel::selectTrack,
                    onToggleFavorite = viewModel::toggleFavoriteTrack,
                    onClearHistory = viewModel::clearListeningHistory,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(AppDestination.Duplicates.route) {
                LaunchedEffect(Unit) {
                    viewModel.scanDownloadedDuplicates()
                }
                DuplicatesScreen(
                    duplicateGroups = uiState.duplicateGroups,
                    downloadedTracksCount = uiState.downloadedTracks.size,
                    isScanning = uiState.isScanningDuplicates,
                    onRescan = viewModel::scanDownloadedDuplicates,
                    onConfirmDeleteCopies = viewModel::deleteDuplicateCopies,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(AppDestination.Profile.route) {
                ProfileScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onConnectSpotify = onStartSpotifyLogin,
                    onDisconnectSpotify = viewModel::disconnectSpotify,
                    onOpenDevices = { showDevicePickerSheet = true },
                    onArtistClick = { artistId ->
                        navController.navigate(AppDestination.ArtistDetail.createRoute(artistId))
                    },
                    onPlaylistClick = { playlist ->
                        navController.navigate(AppDestination.PlaylistDetail.createRoute(playlist.id))
                    },
                    onRemotePlaylistClick = viewModel::playSpotifyRemotePlaylist
                )
            }
            composable(AppDestination.Settings.route) {
                SettingsScreen(
                    settings = uiState.settings,
                    spotifyAuthState = uiState.spotifyAuthState,
                    activeDevice = uiState.playbackState.activeDevice,
                    onLanguageSelected = onLanguageSelected,
                    onThemeSelected = onThemeSelected,
                    onCoverQualitySelected = onCoverQualitySelected,
                    onAutoPlayChanged = viewModel::setAutoPlay,
                    onSmartNextChanged = viewModel::setSmartNext,
                    onNotificationsChanged = viewModel::setNotificationsEnabled,
                    onAutoConnectSpotifyChanged = viewModel::setAutoConnectSpotify,
                    onMinecraftAmbientMusicChanged = viewModel::setMinecraftAmbientMusicEnabled,
                    onOpenDevices = { showDevicePickerSheet = true },
                    onConnectSpotify = onStartSpotifyLogin,
                    onDisconnectSpotify = viewModel::disconnectSpotify,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }

    if (showProfileSheet) {
        SpotifyProfileSheet(
            spotifyAuthState = uiState.spotifyAuthState,
            activeDevice = uiState.playbackState.activeDevice,
            downloadsCount = uiState.downloadedTracks.size,
            isSleepTimerActive = uiState.playbackState.sleepTimerState.isActive,
            onDismiss = { showProfileSheet = false },
            onOpenProfile = { navController.navigate(AppDestination.Profile.route) },
            onOpenDevices = { showDevicePickerSheet = true },
            onConnectSpotify = onStartSpotifyLogin,
            onDisconnectSpotify = viewModel::disconnectSpotify,
            onOpenHistory = { navController.navigate(AppDestination.History.route) },
            onOpenDownloads = { navController.navigate(AppDestination.Downloads.route) },
            onOpenSleepTimer = { showSleepTimerSheet = true },
            onOpenSettings = { navController.navigate(AppDestination.Settings.route) }
        )
    }

    if (showDevicePickerSheet) {
        DevicePickerSheet(
            devices = uiState.availableDevices,
            activeDevice = uiState.playbackState.activeDevice,
            isLoading = uiState.isLoadingDevices,
            isSpotifyConnected = uiState.spotifyAuthState.isConnected,
            onRefresh = viewModel::refreshSpotifyDevices,
            onSelectDevice = viewModel::selectSpotifyDevice,
            onDismiss = { showDevicePickerSheet = false }
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            sleepTimerState = uiState.playbackState.sleepTimerState,
            onDismiss = { showSleepTimerSheet = false },
            onSelectMinutes = viewModel::startSleepTimerMinutes,
            onSelectEndOfTrack = viewModel::setSleepTimerEndOfTrack,
            onCancelTimer = viewModel::cancelSleepTimer
        )
    }

    // Shared Add-to-Playlist Bottom Sheet usable from any screen
    val targetTrack = pendingPlaylistTrack
    if (targetTrack != null) {
        var newName by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { pendingPlaylistTrack = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Добавить «${targetTrack.title}» в плейлист",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = { Text("Новый плейлист…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(2.dp)
                    )
                    Button(
                        onClick = {
                            if (newName.isNotBlank()) {
                                viewModel.createPlaylistAndAddTrack(newName, targetTrack)
                                pendingPlaylistTrack = null
                            }
                        },
                        enabled = newName.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                        shape = RoundedCornerShape(2.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                    }
                }
                uiState.userPlaylists.forEach { playlist ->
                    Surface(
                        onClick = {
                            viewModel.addTrackToPlaylist(playlist.id, targetTrack)
                            pendingPlaylistTrack = null
                        },
                        shape = RoundedCornerShape(2.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(playlist.name, style = MaterialTheme.typography.titleSmall)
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

    // Launch Heartbeat + PulseWave Splash Animation
    if (showSplash) {
        PulseWaveSplashOverlay(
            onFinished = { showSplash = false }
        )
    }
    }
}
