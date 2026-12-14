package com.example.musicplayer.di

import android.content.Context
import com.example.musicplayer.BuildConfig
import com.example.musicplayer.ai.GeminiAiClient
import com.example.musicplayer.ai.SongKnowledgeAndTranslateClient
import com.example.musicplayer.data.download.DuplicateCleanupManager
import com.example.musicplayer.data.download.OkHttpDownloadClient
import com.example.musicplayer.data.download.StorageSpaceChecker
import com.example.musicplayer.data.download.TrackDownloadManager
import com.example.musicplayer.data.local.database.MusicDatabase
import com.example.musicplayer.data.local.datastore.PlayerPreferencesDataStore
import com.example.musicplayer.data.media.AlbumArtLoader
import com.example.musicplayer.data.media.PermissionManager
import com.example.musicplayer.data.remote.AndroidNetworkMonitor
import com.example.musicplayer.data.remote.AudiusMusicProvider
import com.example.musicplayer.data.remote.DeezerWorldMusicProvider
import com.example.musicplayer.data.remote.InternetArchiveMusicProvider
import com.example.musicplayer.data.remote.JamendoMusicProvider
import com.example.musicplayer.data.remote.LrclibLyricsProvider
import com.example.musicplayer.data.remote.NetworkConnectivity
import com.example.musicplayer.data.remote.SoundCloudMusicProvider
import com.example.musicplayer.data.remote.SpotifyAuthManager
import com.example.musicplayer.data.remote.SpotifyMusicProvider
import com.example.musicplayer.data.repository.FavoritesRepository
import com.example.musicplayer.data.repository.HistoryRepository
import com.example.musicplayer.data.repository.LyricsRepository
import com.example.musicplayer.data.repository.MusicRepository
import com.example.musicplayer.data.repository.OnlineCatalogRepository
import com.example.musicplayer.data.repository.PlaylistRepository
import com.example.musicplayer.data.repository.RecommendationRepository
import com.example.musicplayer.data.repository.SettingsRepositoryImpl
import com.example.musicplayer.domain.repository.SettingsRepository
import com.example.musicplayer.playback.MinecraftAmbientMusicPlayer
import com.example.musicplayer.playback.PlaybackManager
import com.example.musicplayer.playback.SleepTimerController
import com.example.musicplayer.playback.SpotifyConnectController
import com.example.musicplayer.playback.TrackSourceResolver
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Clean dependency container for PulseWave's online streaming, downloads, lyrics,
 * playlists, favorites, and listening history architecture.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: MusicDatabase by lazy { MusicDatabase.getInstance(appContext) }

    val preferencesDataStore: PlayerPreferencesDataStore by lazy {
        PlayerPreferencesDataStore(appContext)
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepositoryImpl(preferencesDataStore)
    }

    val permissionManager: PermissionManager by lazy {
        PermissionManager(appContext)
    }

    val playlistRepository: PlaylistRepository by lazy {
        PlaylistRepository(database.playlistDao())
    }

    val favoritesRepository: FavoritesRepository by lazy {
        FavoritesRepository(database.favoriteDao())
    }

    val historyRepository: HistoryRepository by lazy {
        HistoryRepository(database.historyDao())
    }

    val recommendationRepository: RecommendationRepository by lazy {
        RecommendationRepository(
            historyRepository = historyRepository,
            favoritesRepository = favoritesRepository
        )
    }

    val sleepTimerController: SleepTimerController by lazy {
        SleepTimerController(persistence = preferencesDataStore)
    }

    val duplicateCleanupManager: DuplicateCleanupManager by lazy {
        DuplicateCleanupManager(
            deleteDownloadAction = { trackId -> trackDownloadManager.deleteDownload(trackId) }
        )
    }

    val musicRepository: MusicRepository by lazy {
        MusicRepository(
            favoriteDao = database.favoriteDao(),
            playlistDao = database.playlistDao(),
            historyDao = database.historyDao(),
            searchHistoryDao = database.searchHistoryDao()
        )
    }

    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
            .also { client ->
                AlbumArtLoader.configure(appContext, client)
            }
    }

    val networkMonitor: NetworkConnectivity by lazy {
        AndroidNetworkMonitor(appContext)
    }

    val lyricsProvider: LrclibLyricsProvider by lazy {
        LrclibLyricsProvider(httpClient = httpClient)
    }

    val geminiAiClient: GeminiAiClient by lazy {
        GeminiAiClient(httpClient = httpClient)
    }

    val songKnowledgeClient: SongKnowledgeAndTranslateClient by lazy {
        SongKnowledgeAndTranslateClient(httpClient = httpClient)
    }

    val lyricsRepository: LyricsRepository by lazy {
        LyricsRepository(
            lyricsDao = database.lyricsDao(),
            remoteProvider = lyricsProvider,
            networkConnectivity = networkMonitor
        )
    }

    val downloadsDir: File by lazy {
        File(appContext.filesDir, "downloads").apply { mkdirs() }
    }

    val storageSpaceChecker: StorageSpaceChecker by lazy {
        StorageSpaceChecker(downloadsDir = downloadsDir)
    }

    val trackDownloadManager: TrackDownloadManager by lazy {
        TrackDownloadManager(
            downloadsDir = downloadsDir,
            storageChecker = storageSpaceChecker,
            downloadedTrackDao = database.downloadedTrackDao(),
            cachedTrackDao = database.cachedTrackDao(),
            networkConnectivity = networkMonitor,
            downloadHttpClient = OkHttpDownloadClient(httpClient)
        )
    }

    val trackSourceResolver: TrackSourceResolver by lazy {
        TrackSourceResolver(networkConnectivity = networkMonitor)
    }

    val spotifyAuthManager: SpotifyAuthManager by lazy {
        SpotifyAuthManager(
            httpClient = httpClient,
            clientIdProvider = { BuildConfig.SPOTIFY_CLIENT_ID.takeIf { it.isNotBlank() } },
            persistence = preferencesDataStore
        )
    }

    val spotifyConnectController: SpotifyConnectController by lazy {
        SpotifyConnectController(
            httpClient = httpClient,
            authManager = spotifyAuthManager
        )
    }

    val minecraftAmbientMusicPlayer: MinecraftAmbientMusicPlayer by lazy {
        MinecraftAmbientMusicPlayer()
    }

    val playbackManager: PlaybackManager by lazy {
        PlaybackManager(
            context = appContext,
            historyRepository = historyRepository,
            settingsRepository = settingsRepository,
            downloadedTrackDao = database.downloadedTrackDao(),
            downloadManager = trackDownloadManager,
            sourceResolver = trackSourceResolver,
            networkConnectivity = networkMonitor,
            sleepTimerController = sleepTimerController,
            spotifyConnectController = spotifyConnectController
        )
    }

    val spotifyProvider: SpotifyMusicProvider by lazy {
        SpotifyMusicProvider(
            httpClient = httpClient,
            authManager = spotifyAuthManager
        )
    }

    val deezerProvider: DeezerWorldMusicProvider by lazy {
        DeezerWorldMusicProvider(httpClient = httpClient)
    }

    val soundCloudProvider: SoundCloudMusicProvider by lazy {
        SoundCloudMusicProvider(
            httpClient = httpClient,
            clientIdProvider = { BuildConfig.SOUNDCLOUD_CLIENT_ID.takeIf { it.isNotBlank() } },
            clientSecretProvider = { BuildConfig.SOUNDCLOUD_CLIENT_SECRET.takeIf { it.isNotBlank() } }
        )
    }

    val audiusProvider: AudiusMusicProvider by lazy {
        AudiusMusicProvider(httpClient = httpClient)
    }

    val internetArchiveProvider: InternetArchiveMusicProvider by lazy {
        InternetArchiveMusicProvider(httpClient = httpClient)
    }

    val jamendoProvider: JamendoMusicProvider by lazy {
        JamendoMusicProvider(
            httpClient = httpClient,
            clientIdProvider = { BuildConfig.JAMENDO_CLIENT_ID.takeIf { it.isNotBlank() } }
        )
    }

    val onlineCatalogRepository: OnlineCatalogRepository by lazy {
        OnlineCatalogRepository(
            providers = listOf(spotifyProvider),
            cachedTrackDao = database.cachedTrackDao(),
            networkConnectivity = networkMonitor
        )
    }
}
