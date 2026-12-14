package com.example.musicplayer.data.repository

import com.example.musicplayer.data.local.datastore.PlayerPreferencesDataStore
import com.example.musicplayer.domain.model.AppLanguage
import com.example.musicplayer.domain.model.AppSettings
import com.example.musicplayer.domain.model.AppThemeMode
import com.example.musicplayer.domain.model.CoverQuality
import com.example.musicplayer.domain.model.RepeatMode
import com.example.musicplayer.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

class SettingsRepositoryImpl(
    private val dataStore: PlayerPreferencesDataStore
) : SettingsRepository {
    override val settings: Flow<AppSettings> = dataStore.settingsFlow

    override suspend fun setLanguage(language: AppLanguage) = dataStore.setLanguage(language)

    override suspend fun setThemeMode(mode: AppThemeMode) = dataStore.setThemeMode(mode)

    override suspend fun setCoverQuality(quality: CoverQuality) = dataStore.setCoverQuality(quality)

    override suspend fun setAutoPlay(enabled: Boolean) = dataStore.setAutoPlay(enabled)

    override suspend fun setSmartNext(enabled: Boolean) = dataStore.setSmartNext(enabled)

    override suspend fun setNotificationsEnabled(enabled: Boolean) =
        dataStore.setNotificationsEnabled(enabled)

    override suspend fun setAutoConnectSpotify(enabled: Boolean) =
        dataStore.setAutoConnectSpotify(enabled)

    override suspend fun setGeminiApiKey(apiKey: String) =
        dataStore.setGeminiApiKey(apiKey)

    override suspend fun setMinecraftAmbientMusicEnabled(enabled: Boolean) =
        dataStore.setMinecraftAmbientMusicEnabled(enabled)

    override suspend fun saveLastPlayback(trackId: String, positionMs: Long) =
        dataStore.saveLastPlayback(trackId, positionMs)

    override suspend fun savePlaybackPreferences(
        shuffleEnabled: Boolean,
        repeatMode: RepeatMode,
        volume: Float
    ) = dataStore.savePlaybackPreferences(shuffleEnabled, repeatMode, volume)
}
