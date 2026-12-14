package com.example.musicplayer.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.musicplayer.data.remote.SpotifySessionSnapshot
import com.example.musicplayer.data.remote.SpotifyTokenPersistence
import com.example.musicplayer.domain.model.AppLanguage
import com.example.musicplayer.domain.model.AppSettings
import com.example.musicplayer.domain.model.AppThemeMode
import com.example.musicplayer.domain.model.CoverQuality
import com.example.musicplayer.domain.model.RepeatMode
import com.example.musicplayer.domain.model.SleepTimerMode
import com.example.musicplayer.playback.PersistedSleepTimer
import com.example.musicplayer.playback.SleepTimerPersistence
import androidx.datastore.preferences.core.emptyPreferences
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.playerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "intelligent_player_prefs"
)

class PlayerPreferencesDataStore(private val context: Context) :
    SleepTimerPersistence,
    SpotifyTokenPersistence {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_tag")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COVER_QUALITY = stringPreferencesKey("cover_quality")
        val AUTO_PLAY = booleanPreferencesKey("auto_play_enabled")
        val SMART_NEXT = booleanPreferencesKey("smart_next_enabled")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val GAPLESS = booleanPreferencesKey("gapless_playback")
        val DEMO_FALLBACK = booleanPreferencesKey("use_demo_catalog_fallback")
        val LAST_TRACK_ID = stringPreferencesKey("last_track_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val PLAYER_VOLUME = floatPreferencesKey("player_volume")
        val SLEEP_TIMER_MODE = stringPreferencesKey("sleep_timer_mode")
        val SLEEP_TIMER_TOTAL_MS = longPreferencesKey("sleep_timer_total_ms")
        val SLEEP_TIMER_TARGET_END_MS = longPreferencesKey("sleep_timer_target_end_ms")
        val SPOTIFY_ACCESS_TOKEN = stringPreferencesKey("spotify_access_token")
        val SPOTIFY_REFRESH_TOKEN = stringPreferencesKey("spotify_refresh_token")
        val SPOTIFY_EXPIRES_AT_MS = longPreferencesKey("spotify_expires_at_ms")
        val SPOTIFY_USER_NAME = stringPreferencesKey("spotify_user_name")
        val SPOTIFY_USER_ID = stringPreferencesKey("spotify_user_id")
        val SPOTIFY_USER_EMAIL = stringPreferencesKey("spotify_user_email")
        val SPOTIFY_USER_COUNTRY = stringPreferencesKey("spotify_user_country")
        val SPOTIFY_USER_PRODUCT = stringPreferencesKey("spotify_user_product")
        val SPOTIFY_USER_AVATAR = stringPreferencesKey("spotify_user_avatar")
        val SPOTIFY_USER_FOLLOWERS = longPreferencesKey("spotify_user_followers")
        val SPOTIFY_AUTO_CONNECT = booleanPreferencesKey("spotify_auto_connect")
        val SPOTIFY_PKCE_VERIFIER = stringPreferencesKey("spotify_pkce_verifier")
        val SPOTIFY_PKCE_STATE = stringPreferencesKey("spotify_pkce_state")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val MINECRAFT_AMBIENT_MUSIC = booleanPreferencesKey("minecraft_ambient_music_enabled")
    }

    val settingsFlow: Flow<AppSettings> = context.playerDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
        AppSettings(
            language = AppLanguage.fromTag(prefs[Keys.LANGUAGE] ?: AppLanguage.RUSSIAN.tag),
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                runCatching { AppThemeMode.valueOf(name) }.getOrNull()
            } ?: AppThemeMode.DARK_SPOTIFY,
            coverQuality = prefs[Keys.COVER_QUALITY]?.let { name ->
                runCatching { CoverQuality.valueOf(name) }.getOrNull()
            } ?: CoverQuality.HIGH,
            autoPlayEnabled = prefs[Keys.AUTO_PLAY] ?: true,
            smartNextEnabled = prefs[Keys.SMART_NEXT] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
            gaplessPlayback = prefs[Keys.GAPLESS] ?: true,
            useDemoCatalogFallback = prefs[Keys.DEMO_FALLBACK] ?: true,
            lastTrackId = prefs[Keys.LAST_TRACK_ID],
            lastPositionMs = (prefs[Keys.LAST_POSITION_MS] ?: 0L).coerceAtLeast(0L),
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            repeatMode = prefs[Keys.REPEAT_MODE]?.let { name ->
                runCatching { RepeatMode.valueOf(name) }.getOrNull()
            } ?: RepeatMode.OFF,
            playerVolume = (prefs[Keys.PLAYER_VOLUME] ?: 1.0f).coerceIn(0f, 1f),
            autoConnectSpotify = prefs[Keys.SPOTIFY_AUTO_CONNECT] ?: true,
            geminiApiKey = prefs[Keys.GEMINI_API_KEY].orEmpty(),
            minecraftAmbientMusicEnabled = prefs[Keys.MINECRAFT_AMBIENT_MUSIC] ?: true
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.playerDataStore.edit { it[Keys.LANGUAGE] = language.tag }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.playerDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setCoverQuality(quality: CoverQuality) {
        context.playerDataStore.edit { it[Keys.COVER_QUALITY] = quality.name }
    }

    suspend fun setAutoPlay(enabled: Boolean) {
        context.playerDataStore.edit { it[Keys.AUTO_PLAY] = enabled }
    }

    suspend fun setSmartNext(enabled: Boolean) {
        context.playerDataStore.edit { it[Keys.SMART_NEXT] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.playerDataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }

    suspend fun setAutoConnectSpotify(enabled: Boolean) {
        context.playerDataStore.edit { it[Keys.SPOTIFY_AUTO_CONNECT] = enabled }
    }

    suspend fun setGeminiApiKey(apiKey: String) {
        val cleaned = apiKey.trim()
        context.playerDataStore.edit { prefs ->
            if (cleaned.isNotEmpty()) {
                prefs[Keys.GEMINI_API_KEY] = cleaned
            } else {
                prefs.remove(Keys.GEMINI_API_KEY)
            }
        }
    }

    suspend fun setMinecraftAmbientMusicEnabled(enabled: Boolean) {
        context.playerDataStore.edit { it[Keys.MINECRAFT_AMBIENT_MUSIC] = enabled }
    }

    suspend fun saveLastPlayback(trackId: String, positionMs: Long) {
        context.playerDataStore.edit { prefs ->
            prefs[Keys.LAST_TRACK_ID] = trackId
            prefs[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun savePlaybackPreferences(
        shuffleEnabled: Boolean,
        repeatMode: RepeatMode,
        volume: Float
    ) {
        context.playerDataStore.edit { prefs ->
            prefs[Keys.SHUFFLE_ENABLED] = shuffleEnabled
            prefs[Keys.REPEAT_MODE] = repeatMode.name
            prefs[Keys.PLAYER_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    override suspend fun load(): PersistedSleepTimer {
        val prefs = context.playerDataStore.data
            .catch { exception ->
                if (exception is IOException) emit(emptyPreferences()) else throw exception
            }
            .first()
        val mode = prefs[Keys.SLEEP_TIMER_MODE]?.let { name ->
            runCatching { SleepTimerMode.valueOf(name) }.getOrNull()
        } ?: SleepTimerMode.OFF
        return PersistedSleepTimer(
            mode = mode,
            totalDurationMs = prefs[Keys.SLEEP_TIMER_TOTAL_MS] ?: 0L,
            targetEndEpochMs = prefs[Keys.SLEEP_TIMER_TARGET_END_MS]
        )
    }

    override suspend fun save(snapshot: PersistedSleepTimer) {
        context.playerDataStore.edit { prefs ->
            prefs[Keys.SLEEP_TIMER_MODE] = snapshot.mode.name
            prefs[Keys.SLEEP_TIMER_TOTAL_MS] = snapshot.totalDurationMs.coerceAtLeast(0L)
            if (snapshot.targetEndEpochMs != null) {
                prefs[Keys.SLEEP_TIMER_TARGET_END_MS] = snapshot.targetEndEpochMs
            } else {
                prefs.remove(Keys.SLEEP_TIMER_TARGET_END_MS)
            }
        }
    }

    override suspend fun clear() {
        context.playerDataStore.edit { prefs ->
            prefs.remove(Keys.SLEEP_TIMER_MODE)
            prefs.remove(Keys.SLEEP_TIMER_TOTAL_MS)
            prefs.remove(Keys.SLEEP_TIMER_TARGET_END_MS)
        }
    }

    override suspend fun loadSpotifySession(): SpotifySessionSnapshot {
        val prefs = context.playerDataStore.data
            .catch { exception ->
                if (exception is IOException) emit(emptyPreferences()) else throw exception
            }
            .first()
        return SpotifySessionSnapshot(
            accessToken = prefs[Keys.SPOTIFY_ACCESS_TOKEN],
            refreshToken = prefs[Keys.SPOTIFY_REFRESH_TOKEN],
            expiresAtMs = prefs[Keys.SPOTIFY_EXPIRES_AT_MS] ?: 0L,
            userDisplayName = prefs[Keys.SPOTIFY_USER_NAME],
            userId = prefs[Keys.SPOTIFY_USER_ID],
            userEmail = prefs[Keys.SPOTIFY_USER_EMAIL],
            userCountry = prefs[Keys.SPOTIFY_USER_COUNTRY],
            userProduct = prefs[Keys.SPOTIFY_USER_PRODUCT],
            userAvatarUrl = prefs[Keys.SPOTIFY_USER_AVATAR],
            userFollowersCount = (prefs[Keys.SPOTIFY_USER_FOLLOWERS] ?: 0L).toInt(),
            pendingCodeVerifier = prefs[Keys.SPOTIFY_PKCE_VERIFIER],
            pendingState = prefs[Keys.SPOTIFY_PKCE_STATE]
        )
    }

    override suspend fun saveSpotifySession(snapshot: SpotifySessionSnapshot) {
        context.playerDataStore.edit { prefs ->
            if (snapshot.accessToken != null) prefs[Keys.SPOTIFY_ACCESS_TOKEN] = snapshot.accessToken else prefs.remove(Keys.SPOTIFY_ACCESS_TOKEN)
            if (snapshot.refreshToken != null) prefs[Keys.SPOTIFY_REFRESH_TOKEN] = snapshot.refreshToken else prefs.remove(Keys.SPOTIFY_REFRESH_TOKEN)
            prefs[Keys.SPOTIFY_EXPIRES_AT_MS] = snapshot.expiresAtMs
            if (snapshot.userDisplayName != null) prefs[Keys.SPOTIFY_USER_NAME] = snapshot.userDisplayName else prefs.remove(Keys.SPOTIFY_USER_NAME)
            if (snapshot.userId != null) prefs[Keys.SPOTIFY_USER_ID] = snapshot.userId else prefs.remove(Keys.SPOTIFY_USER_ID)
            if (snapshot.userEmail != null) prefs[Keys.SPOTIFY_USER_EMAIL] = snapshot.userEmail else prefs.remove(Keys.SPOTIFY_USER_EMAIL)
            if (snapshot.userCountry != null) prefs[Keys.SPOTIFY_USER_COUNTRY] = snapshot.userCountry else prefs.remove(Keys.SPOTIFY_USER_COUNTRY)
            if (snapshot.userProduct != null) prefs[Keys.SPOTIFY_USER_PRODUCT] = snapshot.userProduct else prefs.remove(Keys.SPOTIFY_USER_PRODUCT)
            if (snapshot.userAvatarUrl != null) prefs[Keys.SPOTIFY_USER_AVATAR] = snapshot.userAvatarUrl else prefs.remove(Keys.SPOTIFY_USER_AVATAR)
            prefs[Keys.SPOTIFY_USER_FOLLOWERS] = snapshot.userFollowersCount.toLong()
            if (snapshot.pendingCodeVerifier != null) prefs[Keys.SPOTIFY_PKCE_VERIFIER] = snapshot.pendingCodeVerifier else prefs.remove(Keys.SPOTIFY_PKCE_VERIFIER)
            if (snapshot.pendingState != null) prefs[Keys.SPOTIFY_PKCE_STATE] = snapshot.pendingState else prefs.remove(Keys.SPOTIFY_PKCE_STATE)
        }
    }

    override suspend fun clearSpotifySession() {
        context.playerDataStore.edit { prefs ->
            prefs.remove(Keys.SPOTIFY_ACCESS_TOKEN)
            prefs.remove(Keys.SPOTIFY_REFRESH_TOKEN)
            prefs.remove(Keys.SPOTIFY_EXPIRES_AT_MS)
            prefs.remove(Keys.SPOTIFY_USER_NAME)
            prefs.remove(Keys.SPOTIFY_USER_ID)
            prefs.remove(Keys.SPOTIFY_USER_EMAIL)
            prefs.remove(Keys.SPOTIFY_USER_COUNTRY)
            prefs.remove(Keys.SPOTIFY_USER_PRODUCT)
            prefs.remove(Keys.SPOTIFY_USER_AVATAR)
            prefs.remove(Keys.SPOTIFY_USER_FOLLOWERS)
            prefs.remove(Keys.SPOTIFY_PKCE_VERIFIER)
            prefs.remove(Keys.SPOTIFY_PKCE_STATE)
        }
    }
}
