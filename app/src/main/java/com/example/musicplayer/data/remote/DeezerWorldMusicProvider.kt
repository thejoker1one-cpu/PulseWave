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
 * Pure JSON parser for official key-free Deezer Public API (`https://api.deezer.com`).
 * Provides global mainstream catalog metadata, official cover art, artist profiles,
 * and legal 30-second preview streams (never downloadable, respecting copyright).
 */
object DeezerResponseParser {

    fun parseTracks(json: String): List<Track> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val data = root.getAsJsonArray("data") ?: return emptyList()
        val result = mutableListOf<Track>()
        for (el in data) {
            if (!el.isJsonObject) continue
            parseTrackObject(el.asJsonObject)?.let { result += it }
        }
        return result
    }

    fun parseArtists(json: String): List<Artist> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val data = root.getAsJsonArray("data") ?: return emptyList()
        return data.mapNotNull { el ->
            if (!el.isJsonObject) null else parseArtistObject(el.asJsonObject)
        }
    }

    fun parseSingleArtist(json: String): Artist? {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return null
        return parseArtistObject(root)
    }

    private fun parseTrackObject(obj: JsonObject): Track? {
        val rawId = obj.get("id")?.asStringOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val title = obj.get("title_short")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() }
            ?: obj.get("title")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null

        val previewUrl = obj.get("preview")?.asStringOrNull()?.trim()
            ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
            ?.replaceFirst("http://", "https://")
            ?: return null

        val durationSec = obj.get("duration")?.asIntOrDefault(30) ?: 30
        val artistObj = obj.getAsJsonObject("artist")
        val rawArtistId = artistObj?.get("id")?.asStringOrNull().orEmpty()
        val artistName = artistObj?.get("name")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Unknown Artist"

        val albumObj = obj.getAsJsonObject("album")
        val rawAlbumId = albumObj?.get("id")?.asStringOrNull().orEmpty()
        val albumTitle = albumObj?.get("title")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() }
            ?: title

        val artworkUrl = albumObj?.get("cover_xl")?.asStringOrNull()
            ?: albumObj?.get("cover_big")?.asStringOrNull()
            ?: albumObj?.get("cover_medium")?.asStringOrNull()
            ?: artistObj?.get("picture_big")?.asStringOrNull()

        val (mood, bpm, energy) = LicenseValidator.estimateAudioProfile("Pop", null)
        val (accent, secondary) = LicenseValidator.accentPairForKey("$artistName:$albumTitle")

        return Track(
            id = "deezer_$rawId",
            title = title,
            artist = artistName,
            artistId = if (rawArtistId.isNotBlank()) "deezer_artist_$rawArtistId" else "deezer_artist_${artistName.hashCode()}",
            album = albumTitle,
            albumId = if (rawAlbumId.isNotBlank()) "deezer_alb_$rawAlbumId" else "deezer_alb_$rawId",
            durationMs = durationSec.coerceAtLeast(30) * 1000L,
            genre = "Pop",
            mood = mood,
            tempoBpm = bpm,
            energy = energy,
            isDemo = false,
            accentColorHex = accent,
            secondaryColorHex = secondary,
            regionTag = RegionTag.WORLD,
            streamUrl = previewUrl,
            downloadUrl = null,
            isStreamable = true,
            isDownloadable = false,
            artworkUrl = artworkUrl,
            sourceProvider = MusicSourceProvider.DEEZER,
            licenseName = "Deezer • Превью 30с"
        )
    }

    private fun parseArtistObject(obj: JsonObject): Artist? {
        val rawId = obj.get("id")?.asStringOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val name = obj.get("name")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val fans = obj.get("nb_fan")?.asIntOrDefault(0) ?: 0
        val albums = obj.get("nb_album")?.asIntOrDefault(0) ?: 0
        val avatarUrl = obj.get("picture_xl")?.asStringOrNull()
            ?: obj.get("picture_big")?.asStringOrNull()
            ?: obj.get("picture_medium")?.asStringOrNull()
        val (accent, secondary) = LicenseValidator.accentPairForKey(name)
        val stats = buildList {
            if (fans > 0) add(formatFans(fans))
            if (albums > 0) add("$albums релиз(ов)")
        }.joinToString(" • ")

        return Artist(
            id = "deezer_artist_$rawId",
            name = name,
            country = "",
            genre = "Pop",
            bio = "",
            region = RegionTag.WORLD,
            isDemo = false,
            accentColorHex = accent,
            secondaryColorHex = secondary,
            monthlyListenersLabel = stats,
            artworkUrl = avatarUrl,
            sourceProvider = MusicSourceProvider.DEEZER,
            followerCount = fans
        )
    }

    private fun formatFans(fans: Int): String = when {
        fans >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM слуш.", fans / 1_000_000f)
        fans >= 1_000 -> "${fans / 1_000}K слуш."
        else -> "$fans слуш."
    }

    private fun JsonElement.asStringOrNull(): String? =
        if (isJsonNull || !isJsonPrimitive) null else runCatching { asString }.getOrNull()

    private fun JsonElement.asIntOrDefault(default: Int): Int =
        if (isJsonNull || !isJsonPrimitive) default else runCatching { asInt }.getOrDefault(default)
}

/**
 * Official, documented, key-free Deezer Public API provider giving instant access to
 * global mainstream hits, world charts, and CIS/Kazakh/international artists.
 *
 * Streams legal 30-second high-quality official previews (never downloadable).
 */
class DeezerWorldMusicProvider(
    private val httpClient: OkHttpClient
) : OnlineMusicProvider {

    override val providerType: MusicSourceProvider = MusicSourceProvider.DEEZER
    override val displayName: String = "World Charts"
    override val isConfigured: Boolean = true

    override suspend fun getTrending(limit: Int): OnlineResult<OnlineCatalogPage> =
        withContext(Dispatchers.IO) {
            try {
                val tracksUrl = "https://api.deezer.com/chart/0/tracks".toHttpUrl().newBuilder()
                    .addQueryParameter("limit", limit.coerceIn(10, 40).toString())
                    .build()
                val artistsUrl = "https://api.deezer.com/chart/0/artists".toHttpUrl().newBuilder()
                    .addQueryParameter("limit", "15")
                    .build()

                val tracks = DeezerResponseParser.parseTracks(getJson(tracksUrl.toString()))
                val artists = runCatching {
                    DeezerResponseParser.parseArtists(getJson(artistsUrl.toString()))
                }.getOrDefault(emptyList())

                OnlineResult.Success(
                    data = OnlineCatalogPage(tracks = tracks, artists = artists),
                    providerName = displayName
                )
            } catch (_: Throwable) {
                OnlineResult.Error(displayName, "Мировые чарты временно недоступны.")
            }
        }

    override suspend fun search(query: String, limit: Int): OnlineResult<OnlineCatalogPage> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            if (q.isEmpty()) return@withContext OnlineResult.Success(OnlineCatalogPage(), displayName)
            try {
                val tracksUrl = "https://api.deezer.com/search".toHttpUrl().newBuilder()
                    .addQueryParameter("q", q)
                    .addQueryParameter("limit", limit.coerceIn(10, 30).toString())
                    .build()
                val artistsUrl = "https://api.deezer.com/search/artist".toHttpUrl().newBuilder()
                    .addQueryParameter("q", q)
                    .addQueryParameter("limit", "10")
                    .build()

                val tracks = DeezerResponseParser.parseTracks(getJson(tracksUrl.toString()))
                val artists = runCatching {
                    DeezerResponseParser.parseArtists(getJson(artistsUrl.toString()))
                }.getOrDefault(emptyList())

                OnlineResult.Success(
                    data = OnlineCatalogPage(tracks = tracks, artists = artists),
                    providerName = displayName
                )
            } catch (_: Throwable) {
                OnlineResult.Error(displayName, "Ошибка поиска в мировом каталоге.")
            }
        }

    override suspend fun getByGenre(genre: String, limit: Int): OnlineResult<OnlineCatalogPage> =
        search(genre, limit)

    override suspend fun getArtistProfile(artistId: String): OnlineResult<Pair<Artist, List<Track>>> =
        withContext(Dispatchers.IO) {
            val rawId = artistId.removePrefix("deezer_artist_")
            if (rawId.isBlank()) {
                return@withContext OnlineResult.Error(displayName, "Исполнитель не найден.")
            }
            try {
                val artistJson = getJson("https://api.deezer.com/artist/$rawId")
                val topTracksJson = getJson("https://api.deezer.com/artist/$rawId/top?limit=25")
                val artist = DeezerResponseParser.parseSingleArtist(artistJson)
                    ?: throw IOException("Artist not found")
                val tracks = DeezerResponseParser.parseTracks(topTracksJson)
                OnlineResult.Success(artist to tracks, displayName)
            } catch (_: Throwable) {
                OnlineResult.Error(displayName, "Не удалось загрузить профиль исполнителя.")
            }
        }

    private fun getJson(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "PulseWave-Android/1.0")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            return response.body?.string().orEmpty()
        }
    }
}
