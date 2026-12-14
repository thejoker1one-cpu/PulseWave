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
import java.net.URLEncoder

data class ArchiveSearchDoc(
    val identifier: String,
    val title: String,
    val creator: String,
    val licenseUrl: String?,
    val rights: String?,
    val genre: String
)

/**
 * Pure JSON parser for Internet Archive Advanced Search & Item Metadata APIs.
 * Strictly validates Creative Commons / Public Domain rights before admitting any track.
 */
object InternetArchiveParser {

    fun parseSearchDocs(json: String): List<ArchiveSearchDoc> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val response = root.getAsJsonObject("response") ?: return emptyList()
        val docs = response.getAsJsonArray("docs") ?: return emptyList()

        return docs.mapNotNull { el ->
            if (!el.isJsonObject) return@mapNotNull null
            val obj = el.asJsonObject
            val id = obj.get("identifier")?.firstStringOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val title = obj.get("title")?.firstStringOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val creator = obj.get("creator")?.firstStringOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                ?: "Internet Archive Artist"
            val licenseUrl = obj.get("licenseurl")?.firstStringOrNull()
            val rights = obj.get("rights")?.firstStringOrNull()
            val subject = obj.get("subject")?.firstStringOrNull()?.trim().orEmpty()

            val evaluation = LicenseValidator.evaluateInternetArchiveRights(licenseUrl, rights)
            if (!evaluation.isAllowedInCatalog) return@mapNotNull null

            ArchiveSearchDoc(
                identifier = id,
                title = title,
                creator = creator,
                licenseUrl = licenseUrl,
                rights = rights,
                genre = subject.ifEmpty { "Open Audio" }
            )
        }
    }

    /**
     * Parses `https://archive.org/metadata/{identifier}` and returns verified playable audio tracks
     * only when license rights are strictly open and a valid audio file exists.
     */
    fun parseItemMetadataToTrack(
        doc: ArchiveSearchDoc,
        metadataJson: String
    ): Track? {
        val root = runCatching { JsonParser.parseString(metadataJson).asJsonObject }.getOrNull() ?: return null
        val metadata = root.getAsJsonObject("metadata")
        val files = root.getAsJsonArray("files") ?: return null

        val verifiedLicenseUrl = metadata?.get("licenseurl")?.firstStringOrNull() ?: doc.licenseUrl
        val verifiedRights = metadata?.get("rights")?.firstStringOrNull() ?: doc.rights
        val evaluation = LicenseValidator.evaluateInternetArchiveRights(verifiedLicenseUrl, verifiedRights)
        if (!evaluation.isAllowedInCatalog) return null

        // Pick first real playable MP3/M4A/OGG file (prefer VBR MP3 / MP3 over derivative peaks)
        var bestFileName: String? = null
        var bestDurationMs = 0L
        var bestSizeBytes = 0L
        var trackTitle: String? = null
        var coverFileName: String? = null

        for (fileEl in files) {
            if (!fileEl.isJsonObject) continue
            val f = fileEl.asJsonObject
            val name = f.get("name")?.firstStringOrNull() ?: continue
            val lower = name.lowercase()

            if (coverFileName == null && (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png")) &&
                !lower.contains("_thumb") && !lower.contains("spectrogram")
            ) {
                coverFileName = name
            }

            val isSupportedAudio = lower.endsWith(".mp3") || lower.endsWith(".m4a") || lower.endsWith(".ogg")
            if (!isSupportedAudio) continue

            val lengthMs = parseDurationMs(f.get("length")?.firstStringOrNull())
            val sizeBytes = f.get("size")?.firstStringOrNull()?.toLongOrNull() ?: 0L
            if (lengthMs < 10_000L && sizeBytes < 50_000L) continue

            val preferThis = bestFileName == null ||
                (lower.endsWith(".mp3") && !bestFileName.lowercase().endsWith(".mp3"))
            if (preferThis) {
                bestFileName = name
                bestDurationMs = if (lengthMs > 0L) lengthMs else 180_000L
                bestSizeBytes = sizeBytes
                trackTitle = f.get("title")?.firstStringOrNull()?.trim()?.takeIf { it.isNotEmpty() }
            }
        }

        val audioFile = bestFileName ?: return null
        val encodedFile = encodePathSegments(audioFile)
        val directUrl = "https://archive.org/download/${doc.identifier}/$encodedFile"
        val artworkUrl = coverFileName?.let {
            "https://archive.org/download/${doc.identifier}/${encodePathSegments(it)}"
        } ?: "https://archive.org/services/img/${doc.identifier}"

        val finalTitle = trackTitle ?: doc.title
        val (mood, bpm, energy) = LicenseValidator.estimateAudioProfile(doc.genre)
        val (accent, secondary) = LicenseValidator.accentPairForKey("${doc.creator}:${doc.identifier}")

        return Track(
            id = "archive_${doc.identifier}",
            title = finalTitle,
            artist = doc.creator,
            artistId = "archive_artist_${doc.creator.lowercase().hashCode()}",
            album = doc.title,
            albumId = "archive_alb_${doc.identifier}",
            durationMs = bestDurationMs,
            fileSizeBytes = bestSizeBytes,
            genre = doc.genre,
            mood = mood,
            tempoBpm = bpm,
            energy = energy,
            isDemo = false,
            accentColorHex = accent,
            secondaryColorHex = secondary,
            regionTag = RegionTag.WORLD,
            streamUrl = directUrl,
            downloadUrl = if (evaluation.isDownloadable) directUrl else null,
            isStreamable = evaluation.isStreamable,
            isDownloadable = evaluation.isDownloadable,
            artworkUrl = artworkUrl,
            sourceProvider = MusicSourceProvider.INTERNET_ARCHIVE,
            licenseName = evaluation.licenseName,
            licenseUrl = evaluation.licenseUrl
        )
    }

    private fun parseDurationMs(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val trimmed = raw.trim()
        // Format can be seconds ("215.4") or "MM:SS" / "HH:MM:SS"
        trimmed.toDoubleOrNull()?.let { seconds ->
            return (seconds * 1000.0).toLong().coerceAtLeast(0L)
        }
        val parts = trimmed.split(":").mapNotNull { it.toDoubleOrNull() }
        return when (parts.size) {
            2 -> ((parts[0] * 60 + parts[1]) * 1000.0).toLong()
            3 -> ((parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000.0).toLong()
            else -> 0L
        }
    }

    private fun encodePathSegments(path: String): String {
        return path.split("/").joinToString("/") { segment ->
            URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
        }
    }

    private fun JsonElement.firstStringOrNull(): String? {
        return when {
            isJsonNull -> null
            isJsonPrimitive -> runCatching { asString }.getOrNull()
            isJsonArray -> asJsonArray.firstOrNull()?.firstStringOrNull()
            else -> null
        }
    }
}

/**
 * Secondary legal online music provider using Internet Archive Open Audio (strictly CC / Public Domain).
 */
class InternetArchiveMusicProvider(
    private val httpClient: OkHttpClient
) : OnlineMusicProvider {

    override val providerType: MusicSourceProvider = MusicSourceProvider.INTERNET_ARCHIVE
    override val displayName: String = "Internet Archive"
    override val isConfigured: Boolean = true

    override suspend fun getTrending(limit: Int): OnlineResult<OnlineCatalogPage> =
        queryArchive(
            extraQuery = "collection:(netlabels OR opensource_audio) AND mediatype:audio AND licenseurl:*creativecommons.org*",
            sort = "downloads desc",
            limit = limit.coerceAtMost(10)
        )

    override suspend fun search(query: String, limit: Int): OnlineResult<OnlineCatalogPage> {
        // Strip Lucene syntax characters so arbitrary titles (e.g. Cyrillic, punctuation, parentheses) never cause HTTP 400
        val sanitized = query.trim()
            .replace(Regex("""[+\-&|!(){}\[\]^"~*?:\\/]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (sanitized.isEmpty()) return OnlineResult.Success(OnlineCatalogPage(), displayName)
        return queryArchive(
            extraQuery = "\"$sanitized\" AND mediatype:audio AND collection:(netlabels OR opensource_audio OR audio_music) AND licenseurl:*creativecommons.org*",
            sort = "downloads desc",
            limit = limit.coerceAtMost(6)
        )
    }

    override suspend fun getByGenre(genre: String, limit: Int): OnlineResult<OnlineCatalogPage> =
        search(genre, limit)

    override suspend fun getArtistProfile(artistId: String): OnlineResult<Pair<Artist, List<Track>>> {
        return OnlineResult.Error(
            displayName,
            "Подробный профиль исполнителя Internet Archive недоступен."
        )
    }

    private suspend fun queryArchive(
        extraQuery: String,
        sort: String,
        limit: Int
    ): OnlineResult<OnlineCatalogPage> = withContext(Dispatchers.IO) {
        try {
            val searchUrl = "https://archive.org/advancedsearch.php".toHttpUrl().newBuilder()
                .addQueryParameter("q", extraQuery)
                .addQueryParameter("fl[]", "identifier")
                .addQueryParameter("fl[]", "title")
                .addQueryParameter("fl[]", "creator")
                .addQueryParameter("fl[]", "licenseurl")
                .addQueryParameter("fl[]", "rights")
                .addQueryParameter("fl[]", "subject")
                .addQueryParameter("sort[]", sort)
                .addQueryParameter("rows", limit.coerceIn(1, 12).toString())
                .addQueryParameter("page", "1")
                .addQueryParameter("output", "json")
                .build()

            val searchJson = getString(searchUrl.toString())
            val verifiedDocs = InternetArchiveParser.parseSearchDocs(searchJson)

            val tracks = mutableListOf<Track>()
            for (doc in verifiedDocs.take(limit)) {
                val metaJson = runCatching {
                    getString("https://archive.org/metadata/${doc.identifier}")
                }.getOrNull() ?: continue
                InternetArchiveParser.parseItemMetadataToTrack(doc, metaJson)?.let { tracks.add(it) }
            }

            val artists = tracks.groupBy { it.artistId }.map { (artistId, list) ->
                val first = list.first()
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
                    monthlyListenersLabel = first.licenseName,
                    artworkUrl = first.artworkUrl,
                    sourceProvider = MusicSourceProvider.INTERNET_ARCHIVE,
                    trackCount = list.size
                )
            }

            OnlineResult.Success(
                data = OnlineCatalogPage(tracks = tracks, artists = artists),
                providerName = displayName
            )
        } catch (_: Throwable) {
            OnlineResult.Error(
                providerName = displayName,
                userMessage = "Источник Internet Archive временно недоступен."
            )
        }
    }

    private fun getString(url: String): String {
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
