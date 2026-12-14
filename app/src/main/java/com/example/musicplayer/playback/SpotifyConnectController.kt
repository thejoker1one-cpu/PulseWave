package com.example.musicplayer.playback

import com.example.musicplayer.data.remote.SpotifyAuthManager
import com.example.musicplayer.data.remote.SpotifyResponseParser
import com.example.musicplayer.domain.model.RepeatMode
import com.example.musicplayer.domain.model.SpotifyDevice
import com.example.musicplayer.domain.model.SpotifyPlaybackContext
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.utils.AppLogger
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class SpotifyLivePlaybackStatus(
    val isPlaying: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val trackSpotifyId: String?,
    val activeDevice: SpotifyDevice? = null,
    val context: SpotifyPlaybackContext? = null,
    val currentTrack: Track? = null
)

sealed interface SpotifyPlayCommandResult {
    data object Playing : SpotifyPlayCommandResult
    data class NoActiveDevice(val spotifyUri: String) : SpotifyPlayCommandResult
    data class Error(val userMessage: String) : SpotifyPlayCommandResult
}

/**
 * Pure JSON parsers for Spotify Connect Web API (`/v1/me/player`, `/v1/me/player/devices`).
 */
object SpotifyConnectParser {

    fun parseDevices(json: String): List<SpotifyDevice> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val arr = root.getAsJsonArray("devices") ?: return emptyList()
        return arr.mapNotNull { el ->
            if (!el.isJsonObject) return@mapNotNull null
            parseDeviceObject(el.asJsonObject)
        }
    }

    fun parseLiveStatus(json: String): SpotifyLivePlaybackStatus? {
        if (json.isBlank()) return null
        val obj = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return null
        val isPlaying = obj.get("is_playing")?.takeIf { !it.isJsonNull }?.asBoolean ?: false
        val progressMs = obj.get("progress_ms")?.takeIf { !it.isJsonNull }?.asLong ?: 0L
        val item = obj.get("item")?.takeIf { it.isJsonObject }?.asJsonObject
        val durationMs = item?.get("duration_ms")?.takeIf { !it.isJsonNull }?.asLong ?: 0L
        val trackId = item?.get("id")?.takeIf { !it.isJsonNull }?.asString?.let { "spotify_$it" }
        val albumName = item?.get("album")?.takeIf { it.isJsonObject }?.asJsonObject
            ?.get("name")?.takeIf { !it.isJsonNull }?.asString

        val device = obj.get("device")?.takeIf { it.isJsonObject }?.asJsonObject
            ?.let { parseDeviceObject(it) }

        val ctxObj = obj.get("context")?.takeIf { it.isJsonObject }?.asJsonObject
        val context = if (ctxObj != null) {
            val type = ctxObj.get("type")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
            val uri = ctxObj.get("uri")?.takeIf { !it.isJsonNull }?.asString
            val title = when (type.lowercase()) {
                "album" -> albumName ?: "Альбом Spotify"
                "playlist" -> "Плейлист Spotify"
                "artist" -> item?.getAsJsonArray("artists")?.firstOrNull()?.takeIf { it.isJsonObject }
                    ?.asJsonObject?.get("name")?.takeIf { !it.isJsonNull }?.asString ?: "Исполнитель"
                "show" -> "Подкаст Spotify"
                else -> albumName ?: "Spotify Connect"
            }
            SpotifyPlaybackContext(type = type, title = title, uri = uri)
        } else if (!albumName.isNullOrBlank()) {
            SpotifyPlaybackContext(type = "album", title = albumName)
        } else {
            null
        }

        val parsedTrack = item?.let { SpotifyResponseParser.parseTrackObject(it) }

        return SpotifyLivePlaybackStatus(
            isPlaying = isPlaying,
            positionMs = progressMs,
            durationMs = durationMs,
            trackSpotifyId = trackId,
            activeDevice = device,
            context = context,
            currentTrack = parsedTrack
        )
    }

    private fun parseDeviceObject(d: JsonObject): SpotifyDevice? {
        val id = d.get("id")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() } ?: return null
        val name = d.get("name")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() } ?: "Spotify Device"
        val type = d.get("type")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        val isActive = d.get("is_active")?.takeIf { !it.isJsonNull }?.asBoolean ?: false
        val isRestricted = d.get("is_restricted")?.takeIf { !it.isJsonNull }?.asBoolean ?: false
        val volumePercent = d.get("volume_percent")?.takeIf { !it.isJsonNull }?.let {
            runCatching { it.asInt }.getOrNull()
        }
        return SpotifyDevice(
            id = id,
            name = name,
            type = type,
            isActive = isActive,
            isRestricted = isRestricted,
            volumePercent = volumePercent
        )
    }
}

/**
 * Official Spotify Connect Web API Playback & Device Controller for Spotify Premium / Student accounts.
 * Controls full-length playback, device discovery & switching, and live playback state synchronization.
 */
class SpotifyConnectController(
    private val httpClient: OkHttpClient,
    private val authManager: SpotifyAuthManager
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val emptyBody = ByteArray(0).toRequestBody(null)

    suspend fun playUris(
        uris: List<String>,
        offsetIndex: Int = 0,
        deviceId: String? = null
    ): SpotifyPlayCommandResult = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken()
            ?: return@withContext SpotifyPlayCommandResult.Error("Войдите в аккаунт Spotify в профиле.")
        if (uris.isEmpty()) return@withContext SpotifyPlayCommandResult.Error("Нет трека для воспроизведения.")

        // Window up to 40 URIs around offsetIndex so offset.position is ALWAYS valid (never HTTP 400 on index >= 40!)
        val safeOffset = offsetIndex.coerceIn(0, uris.lastIndex)
        val windowStart = (safeOffset - 15).coerceAtLeast(0)
        val windowUris = uris.drop(windowStart).take(40)
        val windowOffset = (safeOffset - windowStart).coerceIn(0, windowUris.lastIndex)

        val payload = JsonObject().apply {
            val arr = JsonArray()
            windowUris.forEach { arr.add(it) }
            add("uris", arr)
            add("offset", JsonObject().apply { addProperty("position", windowOffset) })
            addProperty("position_ms", 0)
        }.toString()

        var activeToken = token
        var firstCode = sendPlayRequest(activeToken, payload, deviceId = deviceId)
        if (firstCode == 401) {
            val refreshed = authManager.getValidAccessToken(forceRefresh = true)
            if (refreshed != null) {
                activeToken = refreshed
                firstCode = sendPlayRequest(activeToken, payload, deviceId = deviceId)
            }
        }
        if (firstCode in 200..299) {
            return@withContext SpotifyPlayCommandResult.Playing
        }

        // If passed device was stale or no device is active, discover live Spotify devices and target one!
        if (firstCode == 404) {
            val preferredId = findPreferredDeviceId(activeToken)
            if (preferredId != null) {
                val secondCode = sendPlayRequest(activeToken, payload, deviceId = preferredId)
                if (secondCode in 200..299) {
                    return@withContext SpotifyPlayCommandResult.Playing
                }
            }
            val targetUri = uris.getOrElse(offsetIndex) { uris.first() }
            return@withContext SpotifyPlayCommandResult.NoActiveDevice(targetUri)
        }

        if (firstCode == 403) {
            return@withContext SpotifyPlayCommandResult.Error(
                "Для полного воспроизведения через Spotify Connect требуется активная подписка Spotify Premium."
            )
        }

        AppLogger.w("SpotifyConnect", "playUris failed with HTTP $firstCode")
        SpotifyPlayCommandResult.Error("Не удалось запустить воспроизведение Spotify (HTTP $firstCode).")
    }

    suspend fun playContextUri(
        contextUri: String,
        deviceId: String? = null
    ): SpotifyPlayCommandResult = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken()
            ?: return@withContext SpotifyPlayCommandResult.Error("Войдите в аккаунт Spotify в профиле.")
        val payload = JsonObject().apply {
            addProperty("context_uri", contextUri)
            addProperty("position_ms", 0)
        }.toString()

        val firstCode = sendPlayRequest(token, payload, deviceId = deviceId)
        if (firstCode in 200..299) return@withContext SpotifyPlayCommandResult.Playing
        if (firstCode == 404) {
            val preferredId = findPreferredDeviceId(token)
            if (preferredId != null) {
                val secondCode = sendPlayRequest(token, payload, deviceId = preferredId)
                if (secondCode in 200..299) return@withContext SpotifyPlayCommandResult.Playing
            }
            return@withContext SpotifyPlayCommandResult.NoActiveDevice(contextUri)
        }
        SpotifyPlayCommandResult.Error("Не удалось запустить контекст Spotify (HTTP $firstCode).")
    }

    suspend fun fetchDevices(): List<SpotifyDevice> = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken() ?: return@withContext emptyList()
        fun executeFetch(t: String): Pair<Int, String> {
            val req = Request.Builder()
                .url("https://api.spotify.com/v1/me/player/devices")
                .header("Authorization", "Bearer $t")
                .header("Accept", "application/json")
                .build()
            return httpClient.newCall(req).execute().use { it.code to it.body?.string().orEmpty() }
        }
        runCatching {
            var (code, body) = executeFetch(token)
            if (code == 401) {
                authManager.getValidAccessToken(forceRefresh = true)?.let { refreshed ->
                    val retry = executeFetch(refreshed)
                    code = retry.first
                    body = retry.second
                }
            }
            if (code !in 200..299) emptyList() else SpotifyConnectParser.parseDevices(body)
        }.getOrDefault(emptyList())
    }

    suspend fun transferPlayback(deviceId: String, play: Boolean = true): Boolean = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken() ?: return@withContext false
        val payload = JsonObject().apply {
            add("device_ids", JsonArray().apply { add(deviceId) })
            addProperty("play", play)
        }.toString()
        val req = Request.Builder()
            .url("https://api.spotify.com/v1/me/player")
            .put(payload.toRequestBody(jsonMediaType))
            .header("Authorization", "Bearer $token")
            .header("Content-Type", "application/json")
            .build()
        runCatching {
            httpClient.newCall(req).execute().use { resp ->
                val ok = resp.code in 200..299
                AppLogger.i("SpotifyConnect", "transferPlayback(device=$deviceId) -> HTTP ${resp.code}")
                ok
            }
        }.getOrDefault(false)
    }

    suspend fun resume(): Boolean = sendSimpleCommand("PUT", "https://api.spotify.com/v1/me/player/play")

    suspend fun pause(): Boolean = sendSimpleCommand("PUT", "https://api.spotify.com/v1/me/player/pause")

    suspend fun skipNext(): Boolean = sendSimpleCommand("POST", "https://api.spotify.com/v1/me/player/next")

    suspend fun skipPrevious(): Boolean = sendSimpleCommand("POST", "https://api.spotify.com/v1/me/player/previous")

    suspend fun seekTo(positionMs: Long): Boolean =
        sendSimpleCommand("PUT", "https://api.spotify.com/v1/me/player/seek?position_ms=${positionMs.coerceAtLeast(0L)}")

    suspend fun setShuffle(enabled: Boolean): Boolean =
        sendSimpleCommand("PUT", "https://api.spotify.com/v1/me/player/shuffle?state=$enabled")

    suspend fun setRepeatMode(mode: RepeatMode): Boolean {
        val state = when (mode) {
            RepeatMode.OFF -> "off"
            RepeatMode.ALL -> "context"
            RepeatMode.ONE -> "track"
        }
        return sendSimpleCommand("PUT", "https://api.spotify.com/v1/me/player/repeat?state=$state")
    }

    suspend fun setVolume(volumeFraction: Float): Boolean {
        val percent = (volumeFraction.coerceIn(0f, 1f) * 100f).toInt()
        return sendSimpleCommand("PUT", "https://api.spotify.com/v1/me/player/volume?volume_percent=$percent")
    }

    suspend fun fetchLiveStatus(): SpotifyLivePlaybackStatus? = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken() ?: return@withContext null
        val req = Request.Builder()
            .url("https://api.spotify.com/v1/me/player")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .build()
        runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 204 || !resp.isSuccessful) return@use null
                SpotifyConnectParser.parseLiveStatus(resp.body?.string().orEmpty())
            }
        }.getOrNull()
    }

    private fun sendPlayRequest(token: String, jsonPayload: String, deviceId: String?): Int {
        val url = if (deviceId != null) {
            "https://api.spotify.com/v1/me/player/play?device_id=$deviceId"
        } else {
            "https://api.spotify.com/v1/me/player/play"
        }
        val req = Request.Builder()
            .url(url)
            .put(jsonPayload.toRequestBody(jsonMediaType))
            .header("Authorization", "Bearer $token")
            .header("Content-Type", "application/json")
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { it.code }
        }.getOrDefault(500)
    }

    private fun findPreferredDeviceId(token: String): String? {
        val req = Request.Builder()
            .url("https://api.spotify.com/v1/me/player/devices")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val devices = SpotifyConnectParser.parseDevices(resp.body?.string().orEmpty())
                devices.firstOrNull { it.isActive }?.id
                    ?: devices.firstOrNull { it.type.equals("Smartphone", ignoreCase = true) }?.id
                    ?: devices.firstOrNull()?.id
            }
        }.getOrNull()
    }

    private suspend fun sendSimpleCommand(method: String, url: String): Boolean = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken() ?: return@withContext false
        val builder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
        val req = when (method) {
            "POST" -> builder.post(emptyBody).build()
            else -> builder.put(emptyBody).build()
        }
        runCatching {
            httpClient.newCall(req).execute().use { it.code in 200..299 }
        }.getOrDefault(false)
    }
}
