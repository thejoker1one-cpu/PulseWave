package com.example.musicplayer.data.remote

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
import kotlin.math.abs

data class LyricsSearchCandidate(
    val id: Long,
    val trackName: String,
    val artistName: String,
    val albumName: String,
    val durationSec: Int,
    val syncedLyrics: String?,
    val plainLyrics: String?
) {
    val hasSynced: Boolean get() = !syncedLyrics.isNullOrBlank()
    val bestRawText: String get() = syncedLyrics?.takeIf { it.isNotBlank() } ?: plainLyrics.orEmpty()
}

sealed interface LyricsLookupResult {
    data class Found(
        val rawText: String,
        val isSynced: Boolean,
        val sourceLabel: String
    ) : LyricsLookupResult

    data object NotFound : LyricsLookupResult
    data object NetworkUnavailable : LyricsLookupResult
    data class Error(val userMessage: String) : LyricsLookupResult
}

interface LyricsRemoteProvider {
    suspend fun fetchLyrics(track: Track): LyricsLookupResult
    suspend fun searchCandidates(query: String): List<LyricsSearchCandidate> = emptyList()
}

/**
 * Pure parser and smart title normalizer for open community LRCLIB JSON responses.
 */
object LrclibResponseParser {

    fun cleanQueryMetadata(rawTitle: String, rawArtist: String): Pair<String, String> {
        var title = rawTitle.trim()
        var artist = rawArtist.trim()

        val hasGenericArtist = artist.isBlank() ||
            artist.equals("Audius Artist", ignoreCase = true) ||
            artist.equals("SoundCloud Artist", ignoreCase = true) ||
            artist.equals("Spotify Artist", ignoreCase = true) ||
            artist.equals("Unknown", ignoreCase = true)

        // Many SoundCloud / Audius uploads format title as "Artist - Song Name".
        // Conversely, Spotify tracks format editions as "Song Name - Remastered 2011" / "Song - Remix"!
        if (title.contains(" - ")) {
            val parts = title.split(" - ", limit = 2)
            val left = parts[0].trim()
            val right = parts[1].trim()
            val editionSuffixRegex = Regex(
                """^(remaster(ed)?|radio\s*edit|single\s*version|album\s*version|live|acoustic|remix|edit|explicit|clean|deluxe|bonus|from\s+|feat\.?|ft\.?|sped\s*up|slowed|instrumental|mono|stereo|\d{4}\s*remaster).*""",
                RegexOption.IGNORE_CASE
            )
            if (left.isNotBlank() && right.isNotBlank()) {
                when {
                    !hasGenericArtist && editionSuffixRegex.matches(right) -> {
                        title = left
                    }
                    hasGenericArtist || left.equals(artist, ignoreCase = true) -> {
                        artist = left
                        title = right
                    }
                }
            }
        }

        // Remove common upload noise tags that break exact lyrics matching
        val noiseRegex = Regex(
            """[\(\[\{]\s*(official\s*(music\s*)?(video|audio|lyric(s)?)|prod\.?[^)\]}]*|ft\.?[^)\]}]*|feat\.?[^)\]}]*|featuring[^)\]}]*|with\s+[^)\]}]*|remaster(ed)?[^)\]}]*|radio\s*edit|slowed[^)\]}]*|reverb[^)\]}]*|sped\s*up[^)\]}]*|hq|hd|free\s*download|clip|visualizer|audio|lyrics?)\s*[\)\]\}]""",
            RegexOption.IGNORE_CASE
        )
        title = title.replace(noiseRegex, " ")
            .replace(Regex("""\s+(ft\.|feat\.|featuring)\s+.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '-', '|', '_')

        return title.ifBlank { rawTitle.trim() } to artist
    }

    fun parse(json: String): LyricsLookupResult {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull()
            ?: return LyricsLookupResult.NotFound
        return candidateToResult(parseCandidateObject(root))
    }

    fun parseSearchList(json: String): List<LyricsSearchCandidate> {
        val array = runCatching { JsonParser.parseString(json).asJsonArray }.getOrNull()
            ?: return emptyList()
        return array.mapNotNull { el ->
            if (!el.isJsonObject) null else parseCandidateObject(el.asJsonObject)
        }.filter { !it.syncedLyrics.isNullOrBlank() || !it.plainLyrics.isNullOrBlank() }
    }

    fun pickBestCandidate(
        candidates: List<LyricsSearchCandidate>,
        cleanedTitle: String,
        cleanedArtist: String,
        targetDurationSec: Int
    ): LyricsSearchCandidate? {
        if (candidates.isEmpty()) return null
        val normTitle = cleanedTitle.lowercase()
        val normArtist = cleanedArtist.lowercase()

        return candidates.maxByOrNull { c ->
            var score = 0
            if (c.hasSynced) score += 50
            val cTitle = c.trackName.lowercase()
            val cArtist = c.artistName.lowercase()
            if (cTitle == normTitle) score += 35
            else if (cTitle.contains(normTitle) || normTitle.contains(cTitle)) score += 20
            if (normArtist.isNotBlank()) {
                if (cArtist == normArtist) score += 30
                else if (cArtist.contains(normArtist) || normArtist.contains(cArtist)) score += 16
            }
            if (targetDurationSec > 0 && c.durationSec > 0) {
                val diff = abs(c.durationSec - targetDurationSec)
                when {
                    diff <= 3 -> score += 25
                    diff <= 10 -> score += 14
                    diff <= 25 -> score += 5
                    else -> score -= 10
                }
            }
            score
        }
    }

    fun candidateToResult(candidate: LyricsSearchCandidate?): LyricsLookupResult {
        if (candidate == null) return LyricsLookupResult.NotFound
        val synced = candidate.syncedLyrics?.trim()?.takeIf { it.isNotEmpty() }
        if (synced != null) {
            return LyricsLookupResult.Found(
                rawText = synced,
                isSynced = true,
                sourceLabel = "LRCLIB (LRC)"
            )
        }
        val plain = candidate.plainLyrics?.trim()?.takeIf { it.isNotEmpty() }
        if (plain != null) {
            return LyricsLookupResult.Found(
                rawText = plain,
                isSynced = false,
                sourceLabel = "LRCLIB"
            )
        }
        return LyricsLookupResult.NotFound
    }

    private fun parseCandidateObject(obj: JsonObject): LyricsSearchCandidate? {
        val synced = obj.get("syncedLyrics")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() }
        val plain = obj.get("plainLyrics")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() }
        if (synced == null && plain == null) return null
        return LyricsSearchCandidate(
            id = obj.get("id")?.asLongOrDefault(0L) ?: 0L,
            trackName = obj.get("trackName")?.asStringOrNull()?.trim().orEmpty(),
            artistName = obj.get("artistName")?.asStringOrNull()?.trim().orEmpty(),
            albumName = obj.get("albumName")?.asStringOrNull()?.trim().orEmpty(),
            durationSec = obj.get("duration")?.asDoubleOrDefault(0.0)?.toInt() ?: 0,
            syncedLyrics = synced,
            plainLyrics = plain
        )
    }

    private fun JsonElement.asStringOrNull(): String? =
        if (isJsonNull || !isJsonPrimitive) null else runCatching { asString }.getOrNull()

    private fun JsonElement.asLongOrDefault(default: Long): Long =
        if (isJsonNull || !isJsonPrimitive) default else runCatching { asLong }.getOrDefault(default)

    private fun JsonElement.asDoubleOrDefault(default: Double): Double =
        if (isJsonNull || !isJsonPrimitive) default else runCatching { asDouble }.getOrDefault(default)
}

/**
 * Legal, open, key-free synced lyrics lookup via LRCLIB (`https://lrclib.net/api/get` + `/api/search`).
 * Performs intelligent 3-tier matching (exact -> cleaned fuzzy -> broad title search) to maximize
 * synced LRC subtitle hits even for SoundCloud/Audius uploads with remix/upload tags.
 */
class LrclibLyricsProvider(
    private val httpClient: OkHttpClient
) : LyricsRemoteProvider {

    override suspend fun fetchLyrics(track: Track): LyricsLookupResult = withContext(Dispatchers.IO) {
        if (track.isDemo || track.title.isBlank()) {
            return@withContext LyricsLookupResult.NotFound
        }
        val (cleanedTitle, cleanedArtist) = LrclibResponseParser.cleanQueryMetadata(track.title, track.artist)
        val primaryArtist = cleanedArtist.split(",", "&", " feat.", " ft.").firstOrNull()?.trim().orEmpty()
            .ifBlank { cleanedArtist }
        val durationSec = (track.durationMs / 1000L).toInt()

        try {
            // Tier 1: Exact /api/get
            val exactUrl = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", cleanedTitle)
                .addQueryParameter("artist_name", primaryArtist)
                .apply {
                    if (durationSec > 0) addQueryParameter("duration", durationSec.toString())
                }
                .build()

            executeJson(exactUrl.toString())?.let { body ->
                val exactRes = LrclibResponseParser.parse(body)
                if (exactRes is LyricsLookupResult.Found && exactRes.isSynced) {
                    return@withContext exactRes
                }
            }

            // Tier 2: Fuzzy /api/search with cleaned title & primary artist
            val searchUrl1 = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", cleanedTitle)
                .apply {
                    if (primaryArtist.isNotBlank()) addQueryParameter("artist_name", primaryArtist)
                }
                .build()
            val tier2Candidates = executeJson(searchUrl1.toString())
                ?.let { LrclibResponseParser.parseSearchList(it) }
                .orEmpty()
            val best2 = LrclibResponseParser.pickBestCandidate(tier2Candidates, cleanedTitle, primaryArtist, durationSec)
            if (best2 != null && best2.hasSynced) {
                return@withContext LrclibResponseParser.candidateToResult(best2)
            }

            // Tier 3: Broad /api/search?q=cleanedTitle + primaryArtist
            val searchUrl2 = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
                .addQueryParameter("q", cleanedTitle)
                .build()
            val tier3Candidates = executeJson(searchUrl2.toString())
                ?.let { LrclibResponseParser.parseSearchList(it) }
                .orEmpty()
            val best3 = LrclibResponseParser.pickBestCandidate(
                candidates = (tier2Candidates + tier3Candidates).distinctBy { it.id },
                cleanedTitle = cleanedTitle,
                cleanedArtist = primaryArtist,
                targetDurationSec = durationSec
            )
            LrclibResponseParser.candidateToResult(best3)
        } catch (_: IOException) {
            LyricsLookupResult.Error("Не удалось загрузить субтитры. Проверьте интернет.")
        } catch (_: Throwable) {
            LyricsLookupResult.NotFound
        }
    }

    override suspend fun searchCandidates(query: String): List<LyricsSearchCandidate> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        runCatching {
            val url = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
                .addQueryParameter("q", q)
                .build()
            val json = executeJson(url.toString()) ?: return@withContext emptyList()
            LrclibResponseParser.parseSearchList(json)
                .sortedByDescending { it.hasSynced }
                .take(15)
        }.getOrDefault(emptyList())
    }

    private fun executeJson(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "PulseWave-Android/1.0 (https://github.com/pulsewave)")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (response.code == 404) return null
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            return response.body?.string()
        }
    }
}
