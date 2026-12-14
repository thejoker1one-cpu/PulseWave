package com.example.musicplayer.domain.repository

import com.example.musicplayer.domain.model.AppLanguage
import com.example.musicplayer.domain.model.AppSettings
import com.example.musicplayer.domain.model.AppThemeMode
import com.example.musicplayer.domain.model.CoverQuality
import com.example.musicplayer.domain.model.RepeatMode
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setLanguage(language: AppLanguage)
    suspend fun setThemeMode(mode: AppThemeMode)
    suspend fun setCoverQuality(quality: CoverQuality)
    suspend fun setAutoPlay(enabled: Boolean)
    suspend fun setSmartNext(enabled: Boolean)
    suspend fun setNotificationsEnabled(enabled: Boolean)
    suspend fun setAutoConnectSpotify(enabled: Boolean) = Unit
    suspend fun setGeminiApiKey(apiKey: String) = Unit
    suspend fun setMinecraftAmbientMusicEnabled(enabled: Boolean) = Unit
    suspend fun saveLastPlayback(trackId: String, positionMs: Long)
    suspend fun savePlaybackPreferences(shuffleEnabled: Boolean, repeatMode: RepeatMode, volume: Float)
}

interface MusicCatalogSource {
    fun observeAllTracks(): Flow<List<Track>>
}
