package com.example.musicplayer.ai

import com.example.musicplayer.data.remote.LrclibResponseParser
import com.example.musicplayer.utils.AppLogger
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder

data class WikipediaArticleResult(
    val title: String,
    val lang: String,
    val summary: String,
    val creationHistory: String?,
    val impactAndFacts: String?,
    val pageUrl: String
)

/**
 * High-speed, keyless knowledge & translation client combining:
 * 1. Wikimedia / Wikipedia Action API (Russian + English) with noisy-title cleaning (strips Remastered/Slowed/Feat),
 *    expanded 8000-char extracts, and sentence-boundary trimming.
 * 2. Dual-engine translation cascade:
 *    - Primary: Google Translate GTX endpoint (auto-detects source language, preserves line breaks,
 *      translates an entire 36-line song in 1-2 fast requests with natural idiomatic phrasing).
 *    - Fallback: MyMemory REST API with parallel batching and proper HTML entity decoding.
 */
class SongKnowledgeAndTranslateClient(
    private val httpClient: OkHttpClient
) {
    /**
     * Looks up real-world creation history, background, and facts about a song on Wikipedia.
     * Automatically cleans Spotify suffix noise (e.g. "- Slowed + Reverb", "(feat. ...)", "- Remastered")
     * so Wikipedia finds the exact song article reliably.
     */
    suspend fun fetchSongHistory(
        songTitle: String,
        artistName: String
    ): WikipediaArticleResult? = withContext(Dispatchers.IO) {
        val rawSong = songTitle.trim()
        val rawArtist = artistName.trim().takeUnless {
            it.equals("Исполнитель", ignoreCase = true) || it.equals("Unknown", ignoreCase = true)
        }.orEmpty()
        if (rawSong.isBlank()) return@withContext null

        val (cleanSong, cleanArtistRaw) = LrclibResponseParser.cleanQueryMetadata(rawSong, rawArtist)
        val effectiveSong = cleanSong.ifBlank { rawSong }
        val effectiveArtist = cleanArtistRaw.ifBlank { rawArtist }

        // 1) Try Russian Wikipedia first
        val ruQueries = buildList {
            if (effectiveArtist.isNotBlank()) add("$effectiveSong $effectiveArtist песня")
            if (effectiveArtist.isNotBlank()) add("$effectiveSong $effectiveArtist")
            add("$effectiveSong песня")
        }.distinct()
        val ruTitle = findBestWikiTitle(
            lang = "ru",
            queries = ruQueries,
            targetTitle = effectiveSong,
            artistHint = effectiveArtist,
            isSong = true
        )
        if (ruTitle != null) {
            val article = fetchWikiArticle(lang = "ru", pageTitle = ruTitle)
            if (article != null && article.summary.length >= 60) {
                return@withContext article
            }
        }

        // 2) Fallback: English Wikipedia -> automatically translated to Russian in parallel!
        val enQueries = buildList {
            if (effectiveArtist.isNotBlank()) add("$effectiveSong $effectiveArtist song")
            if (effectiveArtist.isNotBlank()) add("$effectiveSong $effectiveArtist")
            add("$effectiveSong song")
        }.distinct()
        val enTitle = findBestWikiTitle(
            lang = "en",
            queries = enQueries,
            targetTitle = effectiveSong,
            artistHint = effectiveArtist,
            isSong = true
        )
        if (enTitle != null) {
            val enArticle = fetchWikiArticle(lang = "en", pageTitle = enTitle)
            if (enArticle != null && enArticle.summary.length >= 60) {
                return@withContext translateArticleToRussian(enArticle)
            }
        }

        null
    }

    /**
     * Fetches real artist biography & career milestones from Wikipedia (RU -> fallback EN translated).
     */
    suspend fun fetchArtistBiography(artistName: String): WikipediaArticleResult? = withContext(Dispatchers.IO) {
        val clean = artistName.trim().substringBefore(",").trim()
        if (clean.isBlank()) return@withContext null

        val ruTitle = findBestWikiTitle(
            lang = "ru",
            queries = listOf("$clean музыкант", "$clean певец", "$clean группа", clean),
            targetTitle = clean,
            artistHint = "",
            isSong = false
        )
        if (ruTitle != null) {
            val article = fetchWikiArticle(lang = "ru", pageTitle = ruTitle)
            if (article != null && article.summary.length >= 60) return@withContext article
        }

        val enTitle = findBestWikiTitle(
            lang = "en",
            queries = listOf("$clean musician", "$clean singer", "$clean band", clean),
            targetTitle = clean,
            artistHint = "",
            isSong = false
        )
        if (enTitle != null) {
            val enArticle = fetchWikiArticle(lang = "en", pageTitle = enTitle)
            if (enArticle != null && enArticle.summary.length >= 60) {
                return@withContext translateArticleToRussian(enArticle)
            }
        }
        null
    }

    /**
     * Searches Russian & English Wikipedia for any general music / genre / instrument / composer / album topic
     * so open-ended questions get real encyclopedic answers even without a Gemini API key.
     */
    suspend fun fetchGeneralTopicSummary(userQuestion: String): WikipediaArticleResult? = withContext(Dispatchers.IO) {
        val cleanedTopic = extractTopicQuery(userQuestion)
        if (cleanedTopic.length < 2) return@withContext null

        val ruPages = searchWikiPages("ru", cleanedTopic)
        val bestRu = ruPages.firstOrNull { (title, snippet) ->
            isRelevantTopicMatch(cleanedTopic, title, snippet)
        }
        if (bestRu != null) {
            val article = fetchWikiArticle("ru", bestRu.first)
            if (article != null && article.summary.length >= 55) return@withContext article
        }

        val enPages = searchWikiPages("en", "$cleanedTopic music")
            .ifEmpty { searchWikiPages("en", cleanedTopic) }
        val bestEn = enPages.firstOrNull { (title, snippet) ->
            isRelevantTopicMatch(cleanedTopic, title, snippet)
        }
        if (bestEn != null) {
            val enArticle = fetchWikiArticle("en", bestEn.first)
            if (enArticle != null && enArticle.summary.length >= 55) {
                return@withContext translateArticleToRussian(enArticle)
            }
        }
        null
    }

    /**
     * Translates song lyrics line-by-line with fast chunking:
     * 1) Primary: Google Translate GTX (handles 18 unique lines per call with auto-detect & idiomatic Russian/Kazakh/English).
     * 2) Fallback: MyMemory REST API (parallel batches, HTML-entity unescaped).
     */
    suspend fun translateLyricsLineByLine(
        lines: List<String>,
        sourceLangCode: String,
        targetLangCode: String,
        maxUniqueLines: Int = 40
    ): List<TranslatedLyricPair> = withContext(Dispatchers.IO) {
        val cleanLines = lines.map { it.trim() }.filter { it.isNotBlank() }.take(70)
        if (cleanLines.isEmpty()) return@withContext emptyList()
        if (sourceLangCode.equals(targetLangCode, ignoreCase = true) && sourceLangCode != "auto") {
            return@withContext cleanLines.map { TranslatedLyricPair(it, it) }
        }

        val uniqueLines = cleanLines.distinctBy { it.lowercase() }.take(maxUniqueLines)
        val translationMap = mutableMapOf<String, String>()

        // Fast Path: Google Translate GTX (1-2 requests total for entire song!)
        val gtxBatches = uniqueLines.chunked(18)
        val gtxResults = coroutineScope {
            gtxBatches.map { batch ->
                async { batch to translateBatchWithGtx(batch, targetLangCode) }
            }.awaitAll()
        }
        for ((batch, translated) in gtxResults) {
            if (translated.size == batch.size) {
                batch.forEachIndexed { idx, orig ->
                    val tr = translated[idx].trim()
                    if (tr.isNotBlank()) translationMap[orig.lowercase()] = tr
                }
            }
        }

        // Fallback Path: MyMemory only for any lines still untranslated
        val missing = uniqueLines.filter { it.lowercase() !in translationMap }
        if (missing.isNotEmpty()) {
            val mmBatches = buildMyMemoryBatches(missing)
            val effectiveSrc = if (sourceLangCode.equals("auto", ignoreCase = true)) "en" else sourceLangCode
            val mmResults = coroutineScope {
                mmBatches.map { batch ->
                    async {
                        val joined = batch.joinToString("\n")
                        val tr = callMyMemory(joined, effectiveSrc, targetLangCode)
                        batch to tr
                    }
                }.awaitAll()
            }
            for ((batch, translatedJoined) in mmResults) {
                val splitTranslated = translatedJoined
                    ?.lines()
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
                if (splitTranslated.size == batch.size) {
                    batch.forEachIndexed { idx, orig ->
                        translationMap[orig.lowercase()] = splitTranslated[idx]
                    }
                } else {
                    for (orig in batch) {
                        val single = callMyMemory(orig, effectiveSrc, targetLangCode)
                        if (!single.isNullOrBlank()) {
                            translationMap[orig.lowercase()] = single.trim()
                        }
                    }
                }
            }
        }

        cleanLines.mapNotNull { orig ->
            val tr = translationMap[orig.lowercase()]
            if (!tr.isNullOrBlank()) TranslatedLyricPair(original = orig, translated = tr) else null
        }
    }

    suspend fun translateParagraph(
        text: String,
        sourceLang: String,
        targetLang: String
    ): String? = withContext(Dispatchers.IO) {
        val cleaned = text.trim()
        if (cleaned.isBlank()) return@withContext null
        if (sourceLang.equals(targetLang, ignoreCase = true) && sourceLang != "auto") return@withContext cleaned

        // Primary: Google Translate GTX (handles up to 1600 chars cleanly in a single call!)
        val gtx = callGoogleGtx(cleaned.take(1600), sourceLang = "auto", targetLang = targetLang)
        if (!gtx.isNullOrBlank()) return@withContext gtx

        // Fallback: MyMemory sentence chunking
        val effectiveSrc = if (sourceLang.equals("auto", ignoreCase = true)) "en" else sourceLang
        val sentences = cleaned.split(Regex("""(?<=[.!?])\s+""")).filter { it.isNotBlank() }
        val chunks = mutableListOf<String>()
        val sb = StringBuilder()
        for (s in sentences) {
            if (sb.isNotEmpty() && (sb.length + s.length + 1) > 400) {
                chunks.add(sb.toString().trim())
                sb.clear()
            }
            if (s.length > 420) {
                chunks.add(s.take(420))
            } else {
                if (sb.isNotEmpty()) sb.append(' ')
                sb.append(s)
            }
        }
        if (sb.isNotEmpty()) chunks.add(sb.toString().trim())

        val translatedChunks = chunks.take(4).mapNotNull { chunk ->
            callMyMemory(chunk, effectiveSrc, targetLang)
        }
        translatedChunks.joinToString(" ").trim().takeIf { it.isNotBlank() }
    }

    private suspend fun translateArticleToRussian(enArticle: WikipediaArticleResult): WikipediaArticleResult = coroutineScope {
        val summaryDef = async { translateParagraph(enArticle.summary, "en", "ru") ?: enArticle.summary }
        val historyDef = async { enArticle.creationHistory?.let { translateParagraph(it, "en", "ru") ?: it } }
        val impactDef = async { enArticle.impactAndFacts?.let { translateParagraph(it, "en", "ru") ?: it } }
        enArticle.copy(
            summary = summaryDef.await(),
            creationHistory = historyDef.await(),
            impactAndFacts = impactDef.await()
        )
    }

    private fun translateBatchWithGtx(batch: List<String>, targetLangCode: String): List<String> {
        val joined = batch.joinToString("\n")
        val translated = callGoogleGtx(joined, sourceLang = "auto", targetLang = targetLangCode) ?: return emptyList()
        val lines = translated.lines().map { it.trim() }.filter { it.isNotBlank() }
        return if (lines.size == batch.size) lines else emptyList()
    }

    private fun buildMyMemoryBatches(lines: List<String>): List<List<String>> {
        val batches = mutableListOf<List<String>>()
        var currentBatch = mutableListOf<String>()
        var currentBytes = 0
        for (line in lines) {
            val lineBytes = line.toByteArray(Charsets.UTF_8).size + 5
            if (currentBatch.isNotEmpty() && (currentBytes + lineBytes > 370 || currentBatch.size >= 5)) {
                batches.add(currentBatch.toList())
                currentBatch = mutableListOf()
                currentBytes = 0
            }
            currentBatch.add(line)
            currentBytes += lineBytes
        }
        if (currentBatch.isNotEmpty()) batches.add(currentBatch.toList())
        return batches
    }

    private fun callGoogleGtx(text: String, sourceLang: String, targetLang: String): String? {
        return runCatching {
            val safeText = text.trim().take(1800)
            if (safeText.isBlank()) return@runCatching null
            val url = "https://translate.googleapis.com/translate_a/single".toHttpUrl().newBuilder()
                .addQueryParameter("client", "gtx")
                .addQueryParameter("sl", sourceLang.lowercase())
                .addQueryParameter("tl", targetLang.lowercase())
                .addQueryParameter("dt", "t")
                .addQueryParameter("q", safeText)
                .build()
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", WIKI_USER_AGENT)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                parseGoogleGtxResponse(body)
            }
        }.onFailure { err ->
            AppLogger.w(TAG, "GTX translate fallback triggered: ${err.message}")
        }.getOrNull()
    }

    private fun callMyMemory(text: String, sourceLang: String, targetLang: String): String? {
        return runCatching {
            val safeText = text.trim().take(460)
            if (safeText.isBlank()) return@runCatching null
            val url = "https://api.mymemory.translated.net/get".toHttpUrl().newBuilder()
                .addQueryParameter("q", safeText)
                .addQueryParameter("langpair", "${sourceLang.lowercase()}|${targetLang.lowercase()}")
                .build()
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", WIKI_USER_AGENT)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                parseMyMemoryResponse(body)
            }
        }.onFailure { err ->
            AppLogger.w(TAG, "MyMemory translate failed: ${err.message}")
        }.getOrNull()
    }

    private fun findBestWikiTitle(
        lang: String,
        queries: List<String>,
        targetTitle: String,
        artistHint: String,
        isSong: Boolean
    ): String? {
        val normTarget = targetTitle.lowercase().trim()
        val normArtist = artistHint.lowercase().trim()

        for (query in queries) {
            val results = searchWikiPages(lang, query)
            if (results.isEmpty()) continue

            val scored = results.map { (title, snippet) ->
                val tLow = title.lowercase()
                val sLow = snippet.lowercase()
                var score = 0
                if (tLow == normTarget || tLow.startsWith("$normTarget (")) score += 48
                else if (tLow.contains(normTarget)) score += 26
                if (normArtist.isNotBlank() && (tLow.contains(normArtist) || sLow.contains(normArtist))) score += 34
                if (isSong) {
                    if (tLow.contains("песня") || tLow.contains("song") || sLow.contains("песня") || sLow.contains("сингл") || sLow.contains("song") || sLow.contains("single") || sLow.contains("композиц")) {
                        score += 24
                    }
                    if (tLow.contains("фильм") || tLow.contains("film") || tLow.contains("movie") || tLow.contains("сериал")) score -= 28
                    if (tLow.contains("значения") || tLow.contains("disambiguation")) score -= 35
                } else {
                    if (sLow.contains("пев") || sLow.contains("музык") || sLow.contains("рэп") || sLow.contains("исполнит") || sLow.contains("групп") || sLow.contains("композит") || sLow.contains("singer") || sLow.contains("rapper") || sLow.contains("musician") || sLow.contains("band") || sLow.contains("composer")) {
                        score += 26
                    }
                    if (tLow.contains("значения") || tLow.contains("disambiguation")) score -= 35
                }
                title to score
            }.sortedByDescending { it.second }

            val best = scored.firstOrNull()
            val minThreshold = if (isSong && normTarget.length <= 5 && normArtist.isNotBlank()) 45 else 28
            if (best != null && best.second >= minThreshold) {
                return best.first
            }
        }
        return null
    }

    private fun searchWikiPages(lang: String, query: String): List<Pair<String, String>> {
        return runCatching {
            val url = "https://$lang.wikipedia.org/w/api.php".toHttpUrl().newBuilder()
                .addQueryParameter("action", "query")
                .addQueryParameter("list", "search")
                .addQueryParameter("srsearch", query)
                .addQueryParameter("srlimit", "5")
                .addQueryParameter("format", "json")
                .build()
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", WIKI_USER_AGENT)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                parseWikiSearchResults(body)
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchWikiArticle(lang: String, pageTitle: String): WikipediaArticleResult? {
        return runCatching {
            val url = "https://$lang.wikipedia.org/w/api.php".toHttpUrl().newBuilder()
                .addQueryParameter("action", "query")
                .addQueryParameter("prop", "extracts")
                .addQueryParameter("explaintext", "1")
                .addQueryParameter("exchars", "8000")
                .addQueryParameter("redirects", "1")
                .addQueryParameter("titles", pageTitle)
                .addQueryParameter("format", "json")
                .build()
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", WIKI_USER_AGENT)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                parseWikiExtractArticle(lang, body)
            }
        }.onFailure { err ->
            AppLogger.w(TAG, "Wiki article fetch failed ($lang/$pageTitle): ${err.message}")
        }.getOrNull()
    }

    private fun extractTopicQuery(question: String): String {
        val cleaned = question.trim()
            .replace(
                Regex(
                    """^(кто такой|кто такая|кто такие|что такое|расскажи про|расскажи об|расскажи о|что ты знаешь о|что знаешь про|объясни|в ч[её]м суть|почему|как работает|как появился|как появилась)\s+""",
                    RegexOption.IGNORE_CASE
                ),
                ""
            )
            .trim(' ', '?', '!', '.', '"', '«', '»', '\'')
        return cleaned.take(70)
    }

    private fun isRelevantTopicMatch(topic: String, title: String, snippet: String): Boolean {
        val tLow = title.lowercase()
        if (tLow.contains("значения") || tLow.contains("disambiguation")) return false
        val tokens = topic.lowercase().split(Regex("""\s+""")).filter { it.length >= 3 }
        if (tokens.isEmpty()) return tLow.contains(topic.lowercase())
        val combined = "$tLow ${snippet.lowercase()}"
        val matched = tokens.count { combined.contains(it) }
        return matched >= (tokens.size + 1) / 2
    }

    companion object {
        private const val TAG = "SongKnowledgeClient"
        private const val WIKI_USER_AGENT = "PulseWaveMusicApp/1.0 (https://pulsewave.app; coursework-music-ai)"

        fun unescapeHtmlEntities(raw: String): String = raw
            .replace("&quot;", "\"")
            .replace("&#34;", "\"")
            .replace("&#x22;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&apos;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
            .replace("&laquo;", "«")
            .replace("&raquo;", "»")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .trim()

        fun trimToSentenceBoundary(text: String, maxChars: Int): String {
            val trimmed = text.trim()
            if (trimmed.length <= maxChars) return trimmed
            val window = trimmed.take(maxChars)
            val lastStop = maxOf(
                window.lastIndexOf(". "),
                window.lastIndexOf("! "),
                window.lastIndexOf("? "),
                window.lastIndexOf(".\n")
            )
            return if (lastStop >= maxChars / 2) {
                window.substring(0, lastStop + 1).trim()
            } else {
                val lastSpace = window.lastIndexOf(' ')
                if (lastSpace > maxChars / 2) "${window.substring(0, lastSpace).trim()}…" else "$window…"
            }
        }

        fun parseGoogleGtxResponse(json: String): String? {
            return runCatching {
                val root = JsonParser.parseString(json).asJsonArray
                val segments = root.get(0)?.asJsonArray ?: return@runCatching null
                val sb = StringBuilder()
                for (seg in segments) {
                    if (seg.isJsonArray && seg.asJsonArray.size() > 0) {
                        val part = seg.asJsonArray.get(0)
                        if (!part.isJsonNull) {
                            sb.append(part.asString)
                        }
                    }
                }
                unescapeHtmlEntities(sb.toString()).takeIf { it.isNotBlank() }
            }.getOrNull()
        }

        fun parseMyMemoryResponse(json: String): String? {
            return runCatching {
                val root = JsonParser.parseString(json).asJsonObject
                val status = root.get("responseStatus")?.takeIf { !it.isJsonNull }?.asInt ?: 200
                if (status != 200) return@runCatching null
                val quotaFinished = root.get("quotaFinished")?.takeIf { !it.isJsonNull }?.asBoolean ?: false
                if (quotaFinished) return@runCatching null
                val translated = root.getAsJsonObject("responseData")
                    ?.get("translatedText")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.let(::unescapeHtmlEntities)
                translated?.takeIf {
                    it.isNotBlank() &&
                        !it.startsWith("MYMEMORY WARNING", ignoreCase = true) &&
                        !it.startsWith("INVALID LANGUAGE", ignoreCase = true)
                }
            }.getOrNull()
        }

        fun parseWikiSearchResults(json: String): List<Pair<String, String>> {
            return runCatching {
                val root = JsonParser.parseString(json).asJsonObject
                val arr = root.getAsJsonObject("query")?.getAsJsonArray("search") ?: return@runCatching emptyList()
                arr.mapNotNull { el ->
                    if (!el.isJsonObject) return@mapNotNull null
                    val obj = el.asJsonObject
                    val title = obj.get("title")?.asString?.trim().orEmpty()
                    val snippet = obj.get("snippet")?.asString
                        ?.replace(Regex("<[^>]+>"), " ")
                        ?.let(::unescapeHtmlEntities)
                        .orEmpty()
                    if (title.isNotBlank()) title to snippet else null
                }
            }.getOrDefault(emptyList())
        }

        fun parseWikiExtractArticle(lang: String, json: String): WikipediaArticleResult? {
            return runCatching {
                val root = JsonParser.parseString(json).asJsonObject
                val pages = root.getAsJsonObject("query")?.getAsJsonObject("pages") ?: return@runCatching null
                val firstEntry = pages.entrySet().firstOrNull() ?: return@runCatching null
                val pageObj = firstEntry.value.asJsonObject
                val title = pageObj.get("title")?.asString?.trim().orEmpty()
                val extract = pageObj.get("extract")?.asString?.trim().orEmpty()
                if (title.isBlank() || extract.isBlank()) return@runCatching null

                val sections = splitWikiSections(extract)
                val lead = trimToSentenceBoundary(sections[""].orEmpty(), 720)
                val historySection = sections.entries.firstOrNull { (heading, content) ->
                    content.length >= 40 && (
                        heading.contains("истор", ignoreCase = true) ||
                            heading.contains("создан", ignoreCase = true) ||
                            heading.contains("запис", ignoreCase = true) ||
                            heading.contains("предыстор", ignoreCase = true) ||
                            heading.contains("сюжет", ignoreCase = true) ||
                            heading.contains("композиц", ignoreCase = true) ||
                            heading.contains("background", ignoreCase = true) ||
                            heading.contains("history", ignoreCase = true) ||
                            heading.contains("composition", ignoreCase = true) ||
                            heading.contains("recording", ignoreCase = true) ||
                            heading.contains("production", ignoreCase = true) ||
                            heading.contains("development", ignoreCase = true) ||
                            heading.contains("биография", ignoreCase = true) ||
                            heading.contains("карьера", ignoreCase = true) ||
                            heading.contains("early life", ignoreCase = true)
                        )
                }?.value?.let { trimToSentenceBoundary(it, 920) }

                val impactSection = sections.entries.firstOrNull { (heading, content) ->
                    content.length >= 40 && (
                        heading.contains("успех", ignoreCase = true) ||
                            heading.contains("чарт", ignoreCase = true) ||
                            heading.contains("критик", ignoreCase = true) ||
                            heading.contains("наград", ignoreCase = true) ||
                            heading.contains("коммерч", ignoreCase = true) ||
                            heading.contains("отзыв", ignoreCase = true) ||
                            heading.contains("наследи", ignoreCase = true) ||
                            heading.contains("commercial", ignoreCase = true) ||
                            heading.contains("reception", ignoreCase = true) ||
                            heading.contains("chart", ignoreCase = true) ||
                            heading.contains("legacy", ignoreCase = true) ||
                            heading.contains("impact", ignoreCase = true)
                        )
                }?.value?.let { trimToSentenceBoundary(it, 720) }

                val encodedTitle = URLEncoder.encode(title.replace(' ', '_'), "UTF-8")
                WikipediaArticleResult(
                    title = title,
                    lang = lang,
                    summary = lead.ifBlank { trimToSentenceBoundary(extract, 650) },
                    creationHistory = historySection,
                    impactAndFacts = impactSection,
                    pageUrl = "https://$lang.wikipedia.org/wiki/$encodedTitle"
                )
            }.getOrNull()
        }

        private fun splitWikiSections(extract: String): Map<String, String> {
            val sections = linkedMapOf<String, StringBuilder>()
            var currentHeading = ""
            sections[currentHeading] = StringBuilder()

            val headingRegex = Regex("""^={2,3}\s*(.+?)\s*={2,3}$""")
            for (line in extract.lines()) {
                val trimmed = line.trim()
                val match = headingRegex.matchEntire(trimmed)
                if (match != null) {
                    currentHeading = match.groupValues[1].trim()
                    sections.putIfAbsent(currentHeading, StringBuilder())
                } else if (trimmed.isNotEmpty()) {
                    val sb = sections.getOrPut(currentHeading) { StringBuilder() }
                    if (sb.isNotEmpty()) sb.append('\n')
                    sb.append(trimmed)
                }
            }
            return sections.mapValues { it.value.toString().trim() }
        }
    }
}
