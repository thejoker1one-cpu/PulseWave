package com.example.musicplayer.data.remote

import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.RegionTag
import com.example.musicplayer.domain.model.Track
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * Pure JSON parser for Jamendo API v3.0 responses.
 * Strictly honors `audiodownload_allowed` and Creative Commons `license_ccurl`.
 */
object JamendoResponseParser {

    fun parseTracks(json: String): List<Track> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val results = root.getAsJsonArray("results") ?: return emptyList()

        return results.mapNotNull { el ->
            if (!el.isJsonObject) return@mapNotNull null
            val obj = el.asJsonObject
            val rawId = obj.get("id")?.asStringOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val title = obj.get("name")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val artistName = obj.get("artist_name")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                ?: "Jamendo Artist"
            val artistId = obj.get("artist_id")?.asStringOrNull().orEmpty()
            val albumName = obj.get("album_name")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                ?: "Single"
            val albumId = obj.get("album_id")?.asStringOrNull().orEmpty()
            val durationSec = obj.get("duration")?.asIntOrDefault(0) ?: 0
            if (durationSec < 5) return@mapNotNull null

            val streamUrl = obj.get("audio")?.asStringOrNull()
            val downloadUrl = obj.get("audiodownload")?.asStringOrNull()
            val downloadAllowed = obj.get("audiodownload_allowed")?.asBooleanOrDefault(false) ?: false
            val licenseCcUrl = obj.get("license_ccurl")?.asStringOrNull()
            val artworkUrl = obj.get("album_image")?.asStringOrNull()
                ?: obj.get("image")?.asStringOrNull()

            val evaluation = LicenseValidator.evaluateJamendoRights(
                streamUrl = streamUrl,
                downloadUrl = downloadUrl,
                audioDownloadAllowed = downloadAllowed,
                licenseCcUrl = licenseCcUrl
            )
            if (!evaluation.isAllowedInCatalog || streamUrl.isNullOrBlank()) return@mapNotNull null

            val (mood, bpm, energy) = LicenseValidator.estimateAudioProfile("Indie")
            val (accent, secondary) = LicenseValidator.accentPairForKey("$artistName:$albumName")

            Track(
                id = "jamendo_$rawId",
                title = title,
                artist = artistName,
                artistId = if (artistId.isNotBlank()) "jamendo_artist_$artistId" else "jamendo_artist_${artistName.hashCode()}",
                album = albumName,
                albumId = if (albumId.isNotBlank()) "jamendo_alb_$albumId" else "jamendo_alb_$rawId",
                durationMs = durationSec * 1000L,
                genre = "Jamendo CC",
                mood = mood,
                tempoBpm = bpm,
                energy = energy,
                isDemo = false,
                accentColorHex = accent,
                secondaryColorHex = secondary,
                regionTag = RegionTag.WORLD,
                streamUrl = streamUrl,
                downloadUrl = if (evaluation.isDownloadable) downloadUrl else null,
                isStreamable = evaluation.isStreamable,
                isDownloadable = evaluation.isDownloadable,
                artworkUrl = artworkUrl,
                sourceProvider = MusicSourceProvider.JAMENDO,
                licenseName = evaluation.licenseName,
                licenseUrl = evaluation.licenseUrl
            )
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
 * Ready-to-activate Jamendo API v3.0 provider.
 * Remains inactive (`isConfigured = false`) until a free developer `client_id` is supplied.
 */
class JamendoMusicProvider(
    private val httpClient: OkHttpClient,
    private val clientIdProvider: () -> String?
) : OnlineMusicProvider {

    override val providerType: MusicSourceProvider = MusicSourceProvider.JAMENDO
    override val displayName: String = "Jamendo"
    override val isConfigured: Boolean
        get() = !clientIdProvider().isNullOrBlank()

    override suspend fun getTrending(limit: Int): OnlineResult<OnlineCatalogPage> =
        fetchTracks(mapOf("order" to "popularity_total", "limit" to limit.coerceIn(1, 30).toString()))

    override suspend fun search(query: String, limit: Int): OnlineResult<OnlineCatalogPage> =
        fetchTracks(mapOf("search" to query.trim(), "limit" to limit.coerceIn(1, 30).toString()))

    override suspend fun getByGenre(genre: String, limit: Int): OnlineResult<OnlineCatalogPage> =
        fetchTracks(mapOf("tags" to genre.lowercase(), "limit" to limit.coerceIn(1, 30).toString()))

    override suspend fun getArtistProfile(artistId: String): OnlineResult<Pair<Artist, List<Track>>> {
        val rawId = artistId.removePrefix("jamendo_artist_")
        val res = fetchTracks(mapOf("artist_id" to rawId, "limit" to "25"))
        return when (res) {
            is OnlineResult.Success -> {
                val tracks = res.data.tracks
                val first = tracks.firstOrNull()
                    ?: return OnlineResult.Error(displayName, "Треки исполнителя не найдены.")
                val artist = Artist(
                    id = artistId,
                    name = first.artist,
                    country = "Jamendo",
                    genre = first.genre,
                    bio = "Исполнитель Creative Commons каталога Jamendo.",
                    region = RegionTag.WORLD,
                    isDemo = false,
                    accentColorHex = first.accentColorHex,
                    secondaryColorHex = first.secondaryColorHex,
                    artworkUrl = first.artworkUrl,
                    sourceProvider = MusicSourceProvider.JAMENDO,
                    trackCount = tracks.size
                )
                OnlineResult.Success(artist to tracks, displayName)
            }
            is OnlineResult.NetworkUnavailable -> OnlineResult.NetworkUnavailable
            is OnlineResult.Error -> res
        }
    }

    private suspend fun fetchTracks(params: Map<String, String>): OnlineResult<OnlineCatalogPage> =
        withContext(Dispatchers.IO) {
            val clientId = clientIdProvider()?.trim()
            if (clientId.isNullOrBlank()) {
                return@withContext OnlineResult.Error(
                    displayName,
                    "Jamendo API не настроен (укажите бесплатный client_id в настройках)."
                )
            }
            try {
                val urlBuilder = "https://api.jamendo.com/v3.0/tracks/".toHttpUrl().newBuilder()
                    .addQueryParameter("client_id", clientId)
                    .addQueryParameter("format", "json")
                    .addQueryParameter("audioformat", "mp32")
                params.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }

                val request = Request.Builder()
                    .url(urlBuilder.build())
                    .header("Accept", "application/json")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                    val body = response.body?.string().orEmpty()
                    val tracks = JamendoResponseParser.parseTracks(body)
                    OnlineResult.Success(OnlineCatalogPage(tracks = tracks), displayName)
                }
            } catch (_: Throwable) {
                OnlineResult.Error(displayName, "Сервис Jamendo временно недоступен.")
            }
        }
}
