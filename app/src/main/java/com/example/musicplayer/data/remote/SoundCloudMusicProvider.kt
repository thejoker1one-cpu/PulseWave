package com.example.musicplayer.data.remote

import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.RegionTag
import com.example.musicplayer.domain.model.Track
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * Pure JSON parser for official SoundCloud REST API responses.
 * Strictly validates `access == "playable"` (or `streamable == true`) and `downloadable == true`.
 */
object SoundCloudResponseParser {

    fun parseTracks(json: String, oauthToken: String = ""): List<Track> {
        val parsed = runCatching { JsonParser.parseString(json) }.getOrNull() ?: return emptyList()
        val array = when {
            parsed.isJsonArray -> parsed.asJsonArray
            parsed.isJsonObject -> parsed.asJsonObject.getAsJsonArray("collection")
            else -> null
        } ?: return emptyList()

        val result = mutableListOf<Track>()
        for (el in array) {
            if (!el.isJsonObject) continue
            parseSingleTrack(el.asJsonObject, oauthToken)?.let { result += it }
        }
        return result
    }

    private fun parseSingleTrack(obj: JsonObject, oauthToken: String): Track? {
        val rawId = obj.get("id")?.asStringOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val title = obj.get("title")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val durationMs = obj.get("duration")?.asLongOrDefault(0L) ?: 0L
        if (durationMs < 10_000L) return null

        val access = obj.get("access")?.asStringOrNull()?.lowercase().orEmpty()
        val streamable = obj.get("streamable")?.asBooleanOrDefault(access == "playable") ?: false
        if (access == "blocked" || access == "preview" || !streamable) return null

        val streamUrlBase = obj.get("stream_url")?.asStringOrNull()?.trim()
            ?.takeIf { it.startsWith("https://") }
            ?: return null
        val streamUrl = if (oauthToken.isNotBlank() && !streamUrlBase.contains("oauth_token=")) {
            val sep = if (streamUrlBase.contains("?")) "&" else "?"
            "$streamUrlBase${sep}oauth_token=$oauthToken"
        } else {
            streamUrlBase
        }

        val downloadable = obj.get("downloadable")?.asBooleanOrDefault(false) ?: false
        val downloadUrlBase = obj.get("download_url")?.asStringOrNull()?.trim()
            ?.takeIf { downloadable && it.startsWith("https://") }
        val downloadUrl = if (downloadUrlBase != null && oauthToken.isNotBlank() && !downloadUrlBase.contains("oauth_token=")) {
            val sep = if (downloadUrlBase.contains("?")) "&" else "?"
            "$downloadUrlBase${sep}oauth_token=$oauthToken"
        } else {
            downloadUrlBase
        }

        val userObj = obj.getAsJsonObject("user")
        val rawArtistId = userObj?.get("id")?.asStringOrNull().orEmpty()
        val artistName = userObj?.get("username")?.asStringOrNull()?.trim()
            ?.takeIf { it.isNotEmpty() } ?: "SoundCloud Artist"
        val userAvatar = userObj?.get("avatar_url")?.asStringOrNull()?.replace("-large", "-t500x500")

        val artworkUrl = obj.get("artwork_url")?.asStringOrNull()
            ?.replace("-large", "-t500x500")
            ?: userAvatar

        val genre = obj.get("genre")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: "Pop"
        val (mood, bpm, energy) = LicenseValidator.estimateAudioProfile(genre, null)
        val (accent, secondary) = LicenseValidator.accentPairForKey("$artistName:$genre")
        val license = obj.get("license")?.asStringOrNull()?.trim()?.ifBlank { "SoundCloud Stream" } ?: "SoundCloud Stream"

        return Track(
            id = "sc_$rawId",
            title = title,
            artist = artistName,
            artistId = if (rawArtistId.isNotBlank()) "sc_user_$rawArtistId" else "sc_user_${artistName.hashCode()}",
            album = genre,
            albumId = "sc_alb_$rawId",
            durationMs = durationMs,
            genre = genre,
            mood = mood,
            tempoBpm = bpm,
            energy = energy,
            isDemo = false,
            accentColorHex = accent,
            secondaryColorHex = secondary,
            regionTag = RegionTag.WORLD,
            streamUrl = streamUrl,
            downloadUrl = downloadUrl,
            isStreamable = true,
            isDownloadable = downloadable && downloadUrl != null,
            artworkUrl = artworkUrl,
            sourceProvider = MusicSourceProvider.SOUNDCLOUD,
            licenseName = license
        )
    }

    private fun JsonElement.asStringOrNull(): String? =
        if (isJsonNull || !isJsonPrimitive) null else runCatching { asString }.getOrNull()

    private fun JsonElement.asBooleanOrDefault(default: Boolean): Boolean =
        if (isJsonNull || !isJsonPrimitive) default else runCatching { asBoolean }.getOrDefault(default)

    private fun JsonElement.asLongOrDefault(default: Long): Long =
        if (isJsonNull || !isJsonPrimitive) default else runCatching { asLong }.getOrDefault(default)
}

/**
 * Official SoundCloud REST API provider using documented OAuth 2.1 Client Credentials flow.
 *
 * Requires valid `SOUNDCLOUD_CLIENT_ID` and `SOUNDCLOUD_CLIENT_SECRET` in `local.properties`.
 * When credentials are not configured, `isConfigured` is false and PulseWave falls back
 * transparently to Audius (open SoundCloud-ecosystem top charts) and Internet Archive.
 */
class SoundCloudMusicProvider(
    private val httpClient: OkHttpClient,
    private val clientIdProvider: () -> String?,
    private val clientSecretProvider: () -> String?
) : OnlineMusicProvider {

    override val providerType: MusicSourceProvider = MusicSourceProvider.SOUNDCLOUD
    override val displayName: String = "SoundCloud"
    override val isConfigured: Boolean
        get() = !clientIdProvider().isNullOrBlank() && !clientSecretProvider().isNullOrBlank()

    @Volatile
    private var cachedAccessToken: String? = null
    @Volatile
    private var tokenExpiresAtMs: Long = 0L

    override suspend fun getTrending(limit: Int): OnlineResult<OnlineCatalogPage> =
        withContext(Dispatchers.IO) {
            if (!isConfigured) {
                return@withContext OnlineResult.Error(displayName, "SoundCloud API не настроен.")
            }
            executeAuthorized { token ->
                val url = "https://api.soundcloud.com/tracks".toHttpUrl().newBuilder()
                    .addQueryParameter("access", "playable")
                    .addQueryParameter("linked_partitioning", "true")
                    .addQueryParameter("limit", limit.coerceIn(1, 50).toString())
                    .build()
                val tracks = SoundCloudResponseParser.parseTracks(getJson(url.toString(), token), token)
                OnlineCatalogPage(tracks = tracks, artists = deriveArtists(tracks))
            }
        }

    override suspend fun search(query: String, limit: Int): OnlineResult<OnlineCatalogPage> =
        withContext(Dispatchers.IO) {
            if (!isConfigured) {
                return@withContext OnlineResult.Error(displayName, "SoundCloud API не настроен.")
            }
            val q = query.trim()
            if (q.isEmpty()) return@withContext OnlineResult.Success(OnlineCatalogPage(), displayName)
            executeAuthorized { token ->
                val url = "https://api.soundcloud.com/tracks".toHttpUrl().newBuilder()
                    .addQueryParameter("q", q)
                    .addQueryParameter("access", "playable")
                    .addQueryParameter("linked_partitioning", "true")
                    .addQueryParameter("limit", limit.coerceIn(1, 50).toString())
                    .build()
                val tracks = SoundCloudResponseParser.parseTracks(getJson(url.toString(), token), token)
                OnlineCatalogPage(tracks = tracks, artists = deriveArtists(tracks))
            }
        }

    override suspend fun getByGenre(genre: String, limit: Int): OnlineResult<OnlineCatalogPage> =
        withContext(Dispatchers.IO) {
            if (!isConfigured) {
                return@withContext OnlineResult.Error(displayName, "SoundCloud API не настроен.")
            }
            executeAuthorized { token ->
                val url = "https://api.soundcloud.com/tracks".toHttpUrl().newBuilder()
                    .addQueryParameter("genres", genre)
                    .addQueryParameter("access", "playable")
                    .addQueryParameter("linked_partitioning", "true")
                    .addQueryParameter("limit", limit.coerceIn(1, 50).toString())
                    .build()
                val tracks = SoundCloudResponseParser.parseTracks(getJson(url.toString(), token), token)
                OnlineCatalogPage(tracks = tracks, artists = deriveArtists(tracks))
            }
        }

    override suspend fun getArtistProfile(artistId: String): OnlineResult<Pair<Artist, List<Track>>> =
        withContext(Dispatchers.IO) {
            if (!isConfigured) {
                return@withContext OnlineResult.Error(displayName, "SoundCloud API не настроен.")
            }
            val rawId = artistId.removePrefix("sc_user_")
            if (rawId.isBlank()) return@withContext OnlineResult.Error(displayName, "Исполнитель не найден.")
            executeAuthorized { token ->
                val tracksUrl = "https://api.soundcloud.com/users/$rawId/tracks?access=playable&limit=25"
                val tracks = SoundCloudResponseParser.parseTracks(getJson(tracksUrl, token), token)
                val first = tracks.firstOrNull() ?: throw IOException("No tracks")
                val artist = Artist(
                    id = artistId,
                    name = first.artist,
                    country = "",
                    genre = first.genre,
                    bio = "",
                    region = RegionTag.WORLD,
                    isDemo = false,
                    accentColorHex = first.accentColorHex,
                    secondaryColorHex = first.secondaryColorHex,
                    artworkUrl = first.artworkUrl,
                    sourceProvider = MusicSourceProvider.SOUNDCLOUD,
                    trackCount = tracks.size
                )
                artist to tracks
            }
        }

    private fun <T> executeAuthorized(block: (String) -> T): OnlineResult<T> {
        return try {
            val token = obtainAccessToken() ?: return OnlineResult.Error(
                providerName = displayName,
                userMessage = "Не удалось авторизоваться в официальном SoundCloud API."
            )
            OnlineResult.Success(block(token), displayName)
        } catch (_: Throwable) {
            OnlineResult.Error(
                providerName = displayName,
                userMessage = "SoundCloud API временно недоступен."
            )
        }
    }

    private fun obtainAccessToken(): String? {
        val now = System.currentTimeMillis()
        cachedAccessToken?.let { token ->
            if (now < tokenExpiresAtMs - 30_000L) return token
        }
        val clientId = clientIdProvider()?.takeIf { it.isNotBlank() } ?: return null
        val clientSecret = clientSecretProvider()?.takeIf { it.isNotBlank() } ?: return null

        val formBody = FormBody.Builder()
            .add("grant_type", "client_credentials")
            .add("client_id", clientId)
            .add("client_secret", clientSecret)
            .build()

        val request = Request.Builder()
            .url("https://secure.soundcloud.com/oauth/token")
            .post(formBody)
            .header("Accept", "application/json")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty()
            val obj = runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull() ?: return null
            val token = obj.get("access_token")?.asString?.takeIf { it.isNotBlank() } ?: return null
            val expiresInSec = obj.get("expires_in")?.asLong ?: 3600L
            cachedAccessToken = token
            tokenExpiresAtMs = now + expiresInSec * 1000L
            return token
        }
    }

    private fun getJson(url: String, token: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "OAuth $token")
            .header("Accept", "application/json")
            .header("User-Agent", "PulseWave-Android/1.0")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            return response.body?.string().orEmpty()
        }
    }

    private fun deriveArtists(tracks: List<Track>): List<Artist> {
        return tracks.groupBy { it.artistId }.map { (artistId, group) ->
            val first = group.first()
            Artist(
                id = artistId,
                name = first.artist,
                country = "",
                genre = first.genre,
                bio = "",
                region = RegionTag.WORLD,
                isDemo = false,
                accentColorHex = first.accentColorHex,
                secondaryColorHex = first.secondaryColorHex,
                artworkUrl = first.artworkUrl,
                sourceProvider = MusicSourceProvider.SOUNDCLOUD,
                trackCount = group.size
            )
        }
    }
}
