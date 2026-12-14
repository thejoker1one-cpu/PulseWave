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
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * Pure JSON parser for Audius Public API v1 responses.
 * Strictly enforces streamable/downloadable and access-condition checks via [LicenseValidator].
 */
object AudiusResponseParser {

    fun parseDiscoveryHosts(json: String): List<String> {
        return runCatching {
            val root = JsonParser.parseString(json).asJsonObject
            val arr = root.getAsJsonArray("data") ?: return emptyList()
            arr.mapNotNull { el ->
                el.asStringOrNull()?.trim()?.trimEnd('/')?.takeIf { it.startsWith("https://") }
            }
        }.getOrDefault(emptyList())
    }

    fun parseTracks(json: String, baseHost: String, appName: String): List<Track> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val data = root.getAsJsonArray("data") ?: return emptyList()
        val tracks = mutableListOf<Track>()

        for (element in data) {
            if (!element.isJsonObject) continue
            val obj = element.asJsonObject
            parseSingleTrack(obj, baseHost, appName)?.let { tracks.add(it) }
        }
        return tracks
    }

    fun parseUsers(json: String): List<Artist> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val data = root.getAsJsonArray("data") ?: return emptyList()
        return data.mapNotNull { el ->
            if (!el.isJsonObject) null else parseArtistObject(el.asJsonObject)
        }
    }

    fun parseSingleUser(json: String): Artist? {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return null
        val data = root.getAsJsonObject("data") ?: return null
        return parseArtistObject(data)
    }

    private fun parseSingleTrack(obj: JsonObject, baseHost: String, appName: String): Track? {
        val rawId = obj.get("id")?.asStringOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val title = obj.get("title")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val durationSec = obj.get("duration")?.asIntOrDefault(0) ?: 0

        val isStreamable = obj.get("is_streamable")?.asBooleanOrDefault(true) ?: true
        val isDownloadable = obj.get("is_downloadable")?.asBooleanOrDefault(false) ?: false
        val isStreamGated = obj.get("is_stream_gated")?.asBooleanOrDefault(false) ?: false
        val isDownloadGated = obj.get("is_download_gated")?.asBooleanOrDefault(false) ?: false
        val hasStreamConditions = obj.get("stream_conditions")?.isJsonObject == true
        val hasDownloadConditions = obj.get("download_conditions")?.isJsonObject == true
        val isDeleted = obj.get("is_delete")?.asBooleanOrDefault(false) ?: false
        val isUnlisted = obj.get("is_unlisted")?.asBooleanOrDefault(false) ?: false

        val rights = LicenseValidator.evaluateAudiusRights(
            isStreamable = isStreamable,
            isDownloadable = isDownloadable,
            isStreamGated = isStreamGated,
            hasStreamConditions = hasStreamConditions,
            isDownloadGated = isDownloadGated,
            hasDownloadConditions = hasDownloadConditions,
            isDeleted = isDeleted,
            isUnlisted = isUnlisted,
            durationSec = durationSec
        )
        if (!rights.isAllowedInCatalog) return null

        val userObj = obj.getAsJsonObject("user")
        val rawArtistId = userObj?.get("id")?.asStringOrNull().orEmpty()
        val artistName = userObj?.get("name")?.asStringOrNull()?.trim()
            ?.takeIf { it.isNotEmpty() } ?: "Audius Artist"

        val genre = obj.get("genre")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: "Electronic"
        val moodHint = obj.get("mood")?.asStringOrNull()
        val (mood, bpm, energy) = LicenseValidator.estimateAudioProfile(genre, moodHint)

        val artworkObj = obj.getAsJsonObject("artwork")
        val artworkUrl = artworkObj?.get("480x480")?.asStringOrNull()
            ?: artworkObj?.get("1000x1000")?.asStringOrNull()
            ?: artworkObj?.get("150x150")?.asStringOrNull()

        val cleanHost = baseHost.trimEnd('/')
        val streamUrl = "$cleanHost/v1/tracks/$rawId/stream?app_name=$appName"
        val downloadUrl = if (rights.isDownloadable) {
            "$cleanHost/v1/tracks/$rawId/download?app_name=$appName"
        } else {
            null
        }

        val (accent, secondary) = LicenseValidator.accentPairForKey("$artistName:$genre")
        val releaseEpochSec = parseReleaseTimestampSec(
            obj.get("release_date")?.asStringOrNull() ?: obj.get("created_at")?.asStringOrNull()
        )

        return Track(
            id = "audius_$rawId",
            title = title,
            artist = artistName,
            artistId = if (rawArtistId.isNotBlank()) "audius_user_$rawArtistId" else "audius_user_${artistName.hashCode()}",
            album = genre,
            albumId = "audius_alb_$rawId",
            durationMs = durationSec * 1000L,
            genre = genre,
            mood = mood,
            tempoBpm = bpm,
            energy = energy,
            dateAddedSec = releaseEpochSec,
            isDemo = false,
            accentColorHex = accent,
            secondaryColorHex = secondary,
            regionTag = RegionTag.WORLD,
            streamUrl = streamUrl,
            downloadUrl = downloadUrl,
            isStreamable = rights.isStreamable,
            isDownloadable = rights.isDownloadable,
            artworkUrl = artworkUrl,
            sourceProvider = MusicSourceProvider.AUDIUS,
            licenseName = rights.licenseName,
            licenseUrl = rights.licenseUrl
        )
    }

    private fun parseArtistObject(obj: JsonObject): Artist? {
        val rawId = obj.get("id")?.asStringOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val name = obj.get("name")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        // Never invent bio or country if the API does not provide them
        val bio = obj.get("bio")?.asStringOrNull()?.trim().orEmpty()
        val location = obj.get("location")?.asStringOrNull()?.trim().orEmpty()
        val followers = obj.get("follower_count")?.asIntOrDefault(0) ?: 0
        val trackCount = obj.get("track_count")?.asIntOrDefault(0) ?: 0
        val picObj = obj.getAsJsonObject("profile_picture")
        val avatarUrl = picObj?.get("480x480")?.asStringOrNull()
            ?: picObj?.get("1000x1000")?.asStringOrNull()
            ?: picObj?.get("150x150")?.asStringOrNull()
        val (accent, secondary) = LicenseValidator.accentPairForKey(name)
        val statsLabel = buildList {
            if (followers > 0) add("$followers подписч.")
            if (trackCount > 0) add("$trackCount трек(ов)")
        }.joinToString(" • ")

        return Artist(
            id = "audius_user_$rawId",
            name = name,
            country = location,
            genre = "",
            bio = bio,
            region = RegionTag.WORLD,
            isDemo = false,
            accentColorHex = accent,
            secondaryColorHex = secondary,
            monthlyListenersLabel = statsLabel,
            artworkUrl = avatarUrl,
            sourceProvider = MusicSourceProvider.AUDIUS,
            trackCount = trackCount,
            followerCount = followers
        )
    }

    private fun parseReleaseTimestampSec(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        return runCatching {
            java.time.Instant.parse(raw.trim()).epochSecond
        }.getOrElse {
            runCatching {
                java.time.OffsetDateTime.parse(raw.trim()).toEpochSecond()
            }.getOrDefault(0L)
        }
    }

    private fun JsonElement.asStringOrNull(): String? =
        if (isJsonNull || !isJsonPrimitive) null else runCatching { asString }.getOrNull()

    private fun JsonElement.asBooleanOrDefault(default: Boolean): Boolean =
        if (isJsonNull || !isJsonPrimitive) default else runCatching { asBoolean }.getOrDefault(default)

    private fun JsonElement.asIntOrDefault(default: Int): Int =
        if (isJsonNull || !isJsonPrimitive) default else runCatching { asInt }.getOrDefault(default)
}

/**
 * Primary legal online streaming provider using Audius Public API (no API key or subscription needed).
 */
class AudiusMusicProvider(
    private val httpClient: OkHttpClient,
    private val appName: String = "PulseWave"
) : OnlineMusicProvider {

    override val providerType: MusicSourceProvider = MusicSourceProvider.AUDIUS
    override val displayName: String = "Audius"
    override val isConfigured: Boolean = true

    @Volatile
    private var cachedHost: String? = null

    override suspend fun getTrending(limit: Int): OnlineResult<OnlineCatalogPage> =
        withContext(Dispatchers.IO) {
            executeWithHost { host ->
                val perChart = limit.coerceIn(10, 30)
                // Fetch All-Time Top Hits + Monthly + Weekly Trending so the most popular tracks appear first
                val allTimeUrl = "$host/v1/tracks/trending".toHttpUrl().newBuilder()
                    .addQueryParameter("time", "allTime")
                    .addQueryParameter("app_name", appName)
                    .addQueryParameter("limit", perChart.toString())
                    .build()
                val monthUrl = "$host/v1/tracks/trending".toHttpUrl().newBuilder()
                    .addQueryParameter("time", "month")
                    .addQueryParameter("app_name", appName)
                    .addQueryParameter("limit", (perChart / 2).coerceAtLeast(8).toString())
                    .build()
                val weekUrl = "$host/v1/tracks/trending".toHttpUrl().newBuilder()
                    .addQueryParameter("time", "week")
                    .addQueryParameter("app_name", appName)
                    .addQueryParameter("limit", (perChart / 2).coerceAtLeast(8).toString())
                    .build()

                val allTimeTracks = runCatching {
                    AudiusResponseParser.parseTracks(getString(allTimeUrl.toString()), host, appName)
                }.getOrDefault(emptyList())
                val monthTracks = runCatching {
                    AudiusResponseParser.parseTracks(getString(monthUrl.toString()), host, appName)
                }.getOrDefault(emptyList())
                val weekTracks = runCatching {
                    AudiusResponseParser.parseTracks(getString(weekUrl.toString()), host, appName)
                }.getOrDefault(emptyList())

                val merged = (allTimeTracks + monthTracks + weekTracks).distinctBy { it.id }
                if (merged.isEmpty()) {
                    throw IOException("Empty Audius trending charts")
                }
                val artists = deriveArtistsFromTracks(merged)
                OnlineCatalogPage(tracks = merged, artists = artists)
            }
        }

    override suspend fun search(query: String, limit: Int): OnlineResult<OnlineCatalogPage> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            if (q.isEmpty()) return@withContext OnlineResult.Success(OnlineCatalogPage(), displayName)
            executeWithHost { host ->
                val tracksUrl = "$host/v1/tracks/search".toHttpUrl().newBuilder()
                    .addQueryParameter("query", q)
                    .addQueryParameter("app_name", appName)
                    .addQueryParameter("limit", limit.coerceIn(1, 50).toString())
                    .build()
                val tracks = AudiusResponseParser.parseTracks(getString(tracksUrl.toString()), host, appName)

                val usersUrl = "$host/v1/users/search".toHttpUrl().newBuilder()
                    .addQueryParameter("query", q)
                    .addQueryParameter("app_name", appName)
                    .addQueryParameter("limit", "10")
                    .build()
                val artists = runCatching {
                    AudiusResponseParser.parseUsers(getString(usersUrl.toString()))
                }.getOrDefault(deriveArtistsFromTracks(tracks))

                OnlineCatalogPage(tracks = tracks, artists = artists)
            }
        }

    override suspend fun getByGenre(genre: String, limit: Int): OnlineResult<OnlineCatalogPage> =
        withContext(Dispatchers.IO) {
            executeWithHost { host ->
                val url = "$host/v1/tracks/trending".toHttpUrl().newBuilder()
                    .addQueryParameter("genre", genre)
                    .addQueryParameter("app_name", appName)
                    .addQueryParameter("limit", limit.coerceIn(1, 50).toString())
                    .build()
                val tracks = AudiusResponseParser.parseTracks(getString(url.toString()), host, appName)
                val finalTracks = if (tracks.isNotEmpty()) {
                    tracks
                } else {
                    val searchUrl = "$host/v1/tracks/search".toHttpUrl().newBuilder()
                        .addQueryParameter("query", genre)
                        .addQueryParameter("app_name", appName)
                        .addQueryParameter("limit", limit.coerceIn(1, 50).toString())
                        .build()
                    AudiusResponseParser.parseTracks(getString(searchUrl.toString()), host, appName)
                }
                OnlineCatalogPage(tracks = finalTracks, artists = deriveArtistsFromTracks(finalTracks))
            }
        }

    override suspend fun getArtistProfile(artistId: String): OnlineResult<Pair<Artist, List<Track>>> =
        withContext(Dispatchers.IO) {
            val rawId = artistId.removePrefix("audius_user_")
            if (rawId.isBlank()) {
                return@withContext OnlineResult.Error(displayName, "Профиль исполнителя недоступен.")
            }
            executeWithHost { host ->
                val userUrl = "$host/v1/users/$rawId?app_name=$appName"
                val tracksUrl = "$host/v1/users/$rawId/tracks?app_name=$appName&limit=25"
                val artist = AudiusResponseParser.parseSingleUser(getString(userUrl))
                    ?: throw IOException("Artist not found")
                val tracks = AudiusResponseParser.parseTracks(getString(tracksUrl), host, appName)
                artist to tracks
            }
        }

    private fun <T> executeWithHost(block: (String) -> T): OnlineResult<T> {
        val host = resolveHost() ?: return OnlineResult.Error(
            providerName = displayName,
            userMessage = "Сервис Audius временно недоступен. Попробуйте позже."
        )
        return try {
            OnlineResult.Success(block(host), displayName)
        } catch (_: Throwable) {
            // Reset cached host once and retry with a fresh discovery node
            cachedHost = null
            val retryHost = resolveHost()
            if (retryHost != null && retryHost != host) {
                try {
                    return OnlineResult.Success(block(retryHost), displayName)
                } catch (_: Throwable) {
                    // Fall through to clean user error
                }
            }
            OnlineResult.Error(
                providerName = displayName,
                userMessage = "Не удалось загрузить каталог Audius. Проверьте интернет или повторите попытку."
            )
        }
    }

    private fun resolveHost(): String? {
        cachedHost?.let { return it }
        val discovered = runCatching {
            val body = getString("https://api.audius.co")
            AudiusResponseParser.parseDiscoveryHosts(body).firstOrNull()
        }.getOrNull()
        val chosen = discovered ?: FALLBACK_HOSTS.first()
        cachedHost = chosen
        return chosen
    }

    private fun getString(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "PulseWave-Android/1.0")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            return response.body?.string().orEmpty()
        }
    }

    private fun deriveArtistsFromTracks(tracks: List<Track>): List<Artist> {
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
                monthlyListenersLabel = "",
                artworkUrl = first.artworkUrl,
                sourceProvider = MusicSourceProvider.AUDIUS,
                trackCount = group.size
            )
        }
    }

    companion object {
        private val FALLBACK_HOSTS = listOf(
            "https://discoveryprovider.audius.co",
            "https://discoveryprovider2.audius.co"
        )
    }
}
