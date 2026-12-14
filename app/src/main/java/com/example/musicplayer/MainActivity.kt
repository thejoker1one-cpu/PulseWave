package com.example.musicplayer

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.musicplayer.ui.MainUiViewModel
import com.example.musicplayer.ui.navigation.MusicAppRoot
import com.example.musicplayer.ui.theme.IntelligentMusicPlayerTheme
import com.example.musicplayer.utils.LocaleHelper
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private var isAppInForeground by mutableStateOf(false)

    private val mainViewModel: MainUiViewModel by viewModels {
        val container = (application as MusicPlayerApp).container
        MainUiViewModel.factory(
            musicRepository = container.musicRepository,
            onlineCatalogRepository = container.onlineCatalogRepository,
            playlistRepository = container.playlistRepository,
            favoritesRepository = container.favoritesRepository,
            historyRepository = container.historyRepository,
            lyricsRepository = container.lyricsRepository,
            recommendationRepository = container.recommendationRepository,
            duplicateCleanupManager = container.duplicateCleanupManager,
            downloadedTrackDao = container.database.downloadedTrackDao(),
            settingsRepository = container.settingsRepository,
            permissionManager = container.permissionManager,
            playbackManager = container.playbackManager,
            downloadManager = container.trackDownloadManager,
            storageSpaceChecker = container.storageSpaceChecker,
            networkConnectivity = container.networkMonitor,
            spotifyAuthManager = container.spotifyAuthManager,
            spotifyProvider = container.spotifyProvider,
            deezerProvider = container.deezerProvider,
            audiusProvider = container.audiusProvider,
            geminiAiClient = container.geminiAiClient,
            songKnowledgeClient = container.songKnowledgeClient
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        // Ensure ViewTreeNavigationEventDispatcherOwner is registered for Navigation Compose 2.10+
        initializeViewTreeOwners()

        handleSpotifyDeepLink(intent)

        setContent {
            val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
            val ambientPlayer = (application as MusicPlayerApp).container.minecraftAmbientMusicPlayer

            LaunchedEffect(
                uiState.settings.minecraftAmbientMusicEnabled,
                isAppInForeground,
                uiState.playbackState.isPlaying
            ) {
                ambientPlayer.updateConditions(
                    enabled = uiState.settings.minecraftAmbientMusicEnabled,
                    isAppInForeground = isAppInForeground,
                    isMainMusicPlaying = uiState.playbackState.isPlaying
                )
            }

            IntelligentMusicPlayerTheme(themeMode = uiState.settings.themeMode) {
                MusicAppRoot(
                    uiState = uiState,
                    viewModel = mainViewModel,
                    onLanguageSelected = { language ->
                        mainViewModel.setLanguage(language)
                        LocaleHelper.applyLanguage(language)
                    },
                    onThemeSelected = mainViewModel::setThemeMode,
                    onCoverQualitySelected = mainViewModel::setCoverQuality,
                    onStartSpotifyLogin = ::launchSpotifyAuthorization
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSpotifyDeepLink(intent)
    }

    override fun onStart() {
        super.onStart()
        isAppInForeground = true
    }

    override fun onResume() {
        super.onResume()
        isAppInForeground = true
        (application as MusicPlayerApp).container.playbackManager.onAppForegrounded()
    }

    override fun onStop() {
        isAppInForeground = false
        (application as MusicPlayerApp).container.minecraftAmbientMusicPlayer.updateConditions(
            enabled = false,
            isAppInForeground = false,
            isMainMusicPlaying = false
        )
        super.onStop()
    }

    private fun launchSpotifyAuthorization() {
        lifecycleScope.launch {
            val url = mainViewModel.buildSpotifyAuthUrl()
            if (!url.isNullOrBlank()) {
                runCatching {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }
        }
    }

    private fun handleSpotifyDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "pulsewave" && data.host == "callback") {
            mainViewModel.handleSpotifyAuthCallback(data.toString())
        }
    }
}
