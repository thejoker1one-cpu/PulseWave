package com.example.musicplayer.ai

import com.example.musicplayer.domain.model.MusicMood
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

data class GeminiPlaylistPlan(
    val reply: String,
    val playlistTitle: String,
    val playlistDescription: String,
    val spotifyQueries: List<String>,
    val targetMood: MusicMood,
    val sleepTimerMinutes: Int? = null
)

data class GeminiDeepLyricsEnrichment(
    val coreMeaning: String,
    val emotionalArc: String,
    val chorusMeaning: String?,
    val motifs: List<LyricsMotifQuote> = emptyList(),
    val thoughts: String? = null
)

data class GeminiThinkingReply(
    val answer: String,
    val thoughts: String? = null
)

data class GeminiSongTranslation(
    val pairs: List<TranslatedLyricPair>,
    val meaningSummary: String?,
    val thoughts: String? = null
)

data class GeminiSongHistory(
    val overview: String,
    val creationStory: String?,
    val impactAndFacts: String?,
    val thoughts: String? = null
)

/**
 * Optional Google Gemini 2.5 Flash Thinking REST API client (with automatic fallback to 2.0-flash)
 * activated when the user provides their free Gemini API key in PulseWave AI Settings.
 *
 * Uses official `thinkingConfig: { includeThoughts: true, thinkingBudget: 1024 }` so the chatbot
 * genuinely reasons step-by-step and surfaces its real thought process in the UI!
 */
class GeminiAiClient(
    private val httpClient: OkHttpClient
) {
    /**
     * Multi-turn conversational music chatbot turn using Gemini 2.5 Flash Thinking.
     */
    suspend fun chatTurnWithThinking(
        apiKey: String,
        history: List<AiChatMessage>,
        userMessage: String,
        currentTrack: Track?,
        context: AiConversationContext,
        tasteDna: AiTasteDna,
        extraReferenceFacts: String? = null
    ): GeminiThinkingReply? = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) return@withContext null

        val systemText = buildString {
            appendLine("Ты — PulseWave AI, умный, думающий и глубоко эрудированный музыкальный чат-бот внутри Android-приложения Spotify.")
            appendLine("Отвечай по-русски живо, содержательно, с ясной структурой и без лишних markdown-звёздочек (**).")
            appendLine("Ты умеешь переводить песни литературно, объяснять историю создания песен и альбомов, глубоко разбирать тексты (смысл, метафоры, подтекст, структуру) и общаться на любые музыкальные темы.")
            if (currentTrack != null) {
                appendLine("Сейчас в плеере играет: ${currentTrack.title} — ${currentTrack.artist} (альбом: ${currentTrack.album}, жанр: ${currentTrack.genre}).")
            }
            if (!context.discussedSongTitle.isNullOrBlank()) {
                appendLine("Последняя обсуждаемая в чате песня: ${context.discussedSongTitle} — ${context.discussedArtistName.orEmpty()}.")
            }
            if (!context.discussedRawLyrics.isNullOrBlank()) {
                appendLine("Текст обсуждаемой песни (используй его для точных цитат, перевода и разбора):")
                appendLine(context.discussedRawLyrics.take(2400))
            }
            if (!extraReferenceFacts.isNullOrBlank()) {
                appendLine("Проверенные энциклопедические факты (Wikipedia):")
                appendLine(extraReferenceFacts.take(1800))
            }
            if (tasteDna.topArtists.isNotEmpty()) {
                appendLine("Любимые артисты пользователя: ${tasteDna.topArtists.take(4).joinToString(", ")}.")
            }
        }

        val contentsArray = JsonArray()
        history.takeLast(8).forEach { msg ->
            val role = if (msg.isUser) "user" else "model"
            val snippet = msg.text.take(650)
            if (snippet.isNotBlank()) {
                contentsArray.add(JsonObject().apply {
                    addProperty("role", role)
                    add("parts", JsonArray().apply {
                        add(JsonObject().apply { addProperty("text", snippet) })
                    })
                })
            }
        }
        contentsArray.add(JsonObject().apply {
            addProperty("role", "user")
            add("parts", JsonArray().apply {
                add(JsonObject().apply { addProperty("text", userMessage) })
            })
        })

        callGeminiContentsWithThinking(
            apiKey = cleanKey,
            systemInstruction = systemText,
            contents = contentsArray,
            maxTokens = 900,
            enableThinking = true
        )?.takeIf { it.answer.isNotBlank() }
    }

    suspend fun chatTurn(
        apiKey: String,
        history: List<AiChatMessage>,
        userMessage: String,
        currentTrack: Track?,
        context: AiConversationContext,
        tasteDna: AiTasteDna
    ): String? = chatTurnWithThinking(apiKey, history, userMessage, currentTrack, context, tasteDna)?.answer

    /**
     * Literary, idiomatic line-by-line song translation using Gemini 2.5 Flash Thinking!
     */
    suspend fun translateLyricsWithGemini(
        apiKey: String,
        songTitle: String,
        artistName: String,
        lines: List<String>,
        targetLangLabel: String
    ): GeminiSongTranslation? = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val uniqueSlice = lines.map { it.trim() }.filter { it.isNotBlank() }.take(34)
        if (cleanKey.isBlank() || uniqueSlice.isEmpty()) return@withContext null

        val numbered = uniqueSlice.mapIndexed { idx, line -> "${idx + 1}. $line" }.joinToString("\n")
        val prompt = buildString {
            appendLine("Ты — профессиональный музыкальный переводчик и редактор.")
            appendLine("Сделай точный, естественный и художественный построчный перевод песни «$songTitle» ($artistName) на $targetLangLabel язык.")
            appendLine("Сохраняй смысл идиом, сленга и метафор. Верни ТОЛЬКО валидный JSON без markdown:")
            appendLine("""{"meaningSummary":"1-2 предложения о главном смысле переведённого текста","pairs":[{"original":"оригинальная строка","translated":"точный литературный перевод"}]}""")
            appendLine("Строки песни:")
            appendLine(numbered)
        }

        val reply = callGeminiSingleWithThinking(cleanKey, prompt, maxTokens = 1400, enableThinking = true)
            ?: return@withContext null
        val parsed = parseTranslationJson(reply.answer) ?: return@withContext null
        parsed.copy(thoughts = reply.thoughts)
    }

    /**
     * Explains the real history & backstory of a song using Gemini 2.5 Flash Thinking grounded in Wikipedia facts.
     */
    suspend fun explainSongHistoryWithGemini(
        apiKey: String,
        songTitle: String,
        artistName: String,
        wikiArticle: WikipediaArticleResult?,
        lyricsSnippet: String?
    ): GeminiSongHistory? = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) return@withContext null

        val prompt = buildString {
            appendLine("Ты — музыкальный историк и ИИ-критик PulseWave. Подумай и расскажи увлекательно, точно и по делу историю создания песни «$songTitle» ($artistName) на русском языке.")
            appendLine("Если фактов не хватает — честно опирайся на проверенные сведения, не выдумывай ложные даты.")
            appendLine("Верни ТОЛЬКО валидный JSON без markdown:")
            appendLine("""{"overview":"2-3 предложения: что это за песня, когда вышла, из какого альбома и в чём её особенность","creationStory":"2-4 предложения: как и почему создавалась песня, вдохновение, запись, продюсеры или сюжет","impactAndFacts":"2-3 предложения: успех, рекорды, влияние на культуру или интересные факты"}""")
            if (wikiArticle != null) {
                appendLine("Проверенные данные Wikipedia (${wikiArticle.title}):")
                appendLine(wikiArticle.summary)
                wikiArticle.creationHistory?.let { appendLine("История: $it") }
                wikiArticle.impactAndFacts?.let { appendLine("Успех: $it") }
            }
            if (!lyricsSnippet.isNullOrBlank()) {
                appendLine("Фрагмент текста:\n${lyricsSnippet.take(800)}")
            }
        }

        val reply = callGeminiSingleWithThinking(cleanKey, prompt, maxTokens = 950, enableThinking = true)
            ?: return@withContext null
        val parsed = parseSongHistoryJson(reply.answer) ?: return@withContext null
        parsed.copy(thoughts = reply.thoughts)
    }

    /**
     * Produces a Genius-level literary breakdown of real song lyrics with Gemini 2.5 Flash Thinking.
     */
    suspend fun deepAnalyzeLyricsWithGemini(
        apiKey: String,
        songTitle: String,
        artistName: String,
        cleanLyrics: String
    ): GeminiDeepLyricsEnrichment? = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank() || cleanLyrics.isBlank()) return@withContext null

        val prompt = buildString {
            appendLine("Ты музыкальный критик и редактор в стиле Genius. Подумай и сделай глубокий, интересный разбор текста песни на русском языке.")
            appendLine("Верни ТОЛЬКО валидный JSON без markdown:")
            appendLine("""{"coreMeaning":"2-3 предложения о главном смысле и сюжете песни","emotionalArc":"1-2 предложения о развитии эмоций от начала к финалу","chorusMeaning":"1-2 предложения о смысле припева","motifs":[{"themeTitle":"Название образа/метафоры","explanation":"Краткое объяснение значения","quotedLine":"точная строка из текста"}]}""")
            appendLine("Песня: $songTitle — $artistName")
            appendLine("Текст:")
            appendLine(cleanLyrics.take(2400))
        }

        val reply = callGeminiSingleWithThinking(cleanKey, prompt, maxTokens = 850, enableThinking = true)
            ?: return@withContext null
        parseDeepLyricsJson(reply.answer)?.copy(thoughts = reply.thoughts)
    }

    suspend fun planMusicPrompt(
        apiKey: String,
        userPrompt: String,
        currentTrack: Track?,
        tasteDna: AiTasteDna
    ): GeminiPlaylistPlan? = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) return@withContext null

        val systemInstruction = buildString {
            appendLine("Ты — PulseWave AI, умный музыкальный ИИ-диджей внутри Android-приложения Spotify-плеера.")
            appendLine("Отвечай по-русски живо, кратко и по делу. Верни ТОЛЬКО валидный JSON без markdown-обёрток:")
            appendLine("""{"reply":"краткий полезный ответ пользователю (1-2 предложения)","playlistTitle":"красивое название подборки","playlistDescription":"короткое описание вайба","spotifyQueries":["поисковый запрос 1 на английском или языке артиста","поисковый запрос 2"],"mood":"WORKOUT|CHILL|FOCUS|SAD|HAPPY|ENERGETIC","sleepTimerMinutes":null}""")
            appendLine("Правила:")
            appendLine("- spotifyQueries: 2-3 точных коротких запроса для Spotify Search API (артисты, жанры, настроение).")
            appendLine("- sleepTimerMinutes: целое число минут, только если пользователь попросил таймер сна, иначе null.")
            if (currentTrack != null) {
                appendLine("- Сейчас играет: ${currentTrack.title} — ${currentTrack.artist} (${currentTrack.genre}).")
            }
            if (tasteDna.topArtists.isNotEmpty()) {
                appendLine("- Любимые исполнители пользователя: ${tasteDna.topArtists.take(4).joinToString(", ")}.")
            }
            if (tasteDna.topGenres.isNotEmpty()) {
                appendLine("- Любимые жанры пользователя: ${tasteDna.topGenres.take(3).joinToString(", ") { it.first }}.")
            }
        }

        val reply = callGeminiSingleWithThinking(cleanKey, "$systemInstruction\nЗапрос пользователя: $userPrompt", maxTokens = 500, enableThinking = false)
            ?: return@withContext null
        parseGeminiPlanJson(reply.answer)
    }

    suspend fun enrichTrackAnalysis(
        apiKey: String,
        track: Track,
        lyricsSnippet: String?
    ): String? = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) return@withContext null

        val prompt = buildString {
            appendLine("Ты музыкальный критик и ИИ-ассистент PulseWave. Кратко (3-4 предложения на русском, без звёздочек и markdown) объясни настроение, смысл и музыкальные особенности трека:")
            appendLine("Трек: ${track.title} — ${track.artist}, альбом: ${track.album}, жанр: ${track.genre}.")
            if (!lyricsSnippet.isNullOrBlank()) {
                appendLine("Фрагмент текста:\n${lyricsSnippet.take(1000)}")
            }
        }
        callGeminiSingleWithThinking(cleanKey, prompt, maxTokens = 450, enableThinking = false)?.answer?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun callGeminiSingleWithThinking(
        apiKey: String,
        promptText: String,
        maxTokens: Int,
        enableThinking: Boolean
    ): GeminiThinkingReply? {
        val contents = JsonArray().apply {
            add(JsonObject().apply {
                add("parts", JsonArray().apply {
                    add(JsonObject().apply { addProperty("text", promptText) })
                })
            })
        }
        return callGeminiContentsWithThinking(apiKey, null, contents, maxTokens, enableThinking)
    }

    private fun callGeminiContentsWithThinking(
        apiKey: String,
        systemInstruction: String?,
        contents: JsonArray,
        maxTokens: Int,
        enableThinking: Boolean
    ): GeminiThinkingReply? {
        // Primary: Gemini 2.5 Flash (supports real thinkingConfig & includeThoughts)
        val primary = executeGeminiModelCall(
            modelName = "gemini-2.5-flash",
            apiKey = apiKey,
            systemInstruction = systemInstruction,
            contents = contents,
            maxTokens = maxTokens,
            includeThinkingConfig = enableThinking
        )
        if (primary != null) return primary

        // Fallback: Gemini 2.0 Flash (without thinkingConfig)
        return executeGeminiModelCall(
            modelName = "gemini-2.0-flash",
            apiKey = apiKey,
            systemInstruction = systemInstruction,
            contents = contents,
            maxTokens = maxTokens,
            includeThinkingConfig = false
        )
    }

    private fun executeGeminiModelCall(
        modelName: String,
        apiKey: String,
        systemInstruction: String?,
        contents: JsonArray,
        maxTokens: Int,
        includeThinkingConfig: Boolean
    ): GeminiThinkingReply? {
        return runCatching {
            val payload = JsonObject().apply {
                if (!systemInstruction.isNullOrBlank()) {
                    add("system_instruction", JsonObject().apply {
                        add("parts", JsonArray().apply {
                            add(JsonObject().apply { addProperty("text", systemInstruction) })
                        })
                    })
                }
                add("contents", contents)
                add("generationConfig", JsonObject().apply {
                    addProperty("temperature", 0.7)
                    addProperty("maxOutputTokens", maxTokens)
                    if (includeThinkingConfig) {
                        add("thinkingConfig", JsonObject().apply {
                            addProperty("includeThoughts", true)
                            addProperty("thinkingBudget", 1024)
                        })
                    }
                })
            }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=$apiKey"
            val req = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("Content-Type", "application/json")
                .build()

            httpClient.newCall(req).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    AppLogger.w(TAG, "$modelName HTTP ${response.code}")
                    return@use null
                }
                parseThinkingResponseJson(body)
            }
        }.onFailure { err ->
            AppLogger.w(TAG, "$modelName call failed: ${err.message}")
        }.getOrNull()
    }

    companion object {
        private const val TAG = "GeminiAiClient"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        /**
         * Parses Gemini 2.5 Flash response splitting `"thought": true` reasoning parts from final answer text.
         */
        fun parseThinkingResponseJson(body: String): GeminiThinkingReply? {
            return runCatching {
                val root = JsonParser.parseString(body).asJsonObject
                val candidates = root.getAsJsonArray("candidates") ?: return@runCatching null
                if (candidates.size() == 0) return@runCatching null
                val parts = candidates[0].asJsonObject
                    .getAsJsonObject("content")
                    ?.getAsJsonArray("parts")
                    ?: return@runCatching null

                val thoughtBuilder = StringBuilder()
                val answerBuilder = StringBuilder()

                for (el in parts) {
                    if (!el.isJsonObject) continue
                    val part = el.asJsonObject
                    val txt = part.get("text")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
                    if (txt.isBlank()) continue
                    val isThought = part.get("thought")?.takeIf { !it.isJsonNull }?.asBoolean ?: false
                    if (isThought) {
                        if (thoughtBuilder.isNotEmpty()) thoughtBuilder.append('\n')
                        thoughtBuilder.append(txt.trim())
                    } else {
                        if (answerBuilder.isNotEmpty()) answerBuilder.append('\n')
                        answerBuilder.append(txt.trim())
                    }
                }

                val answer = answerBuilder.toString().trim()
                if (answer.isBlank()) return@runCatching null
                GeminiThinkingReply(
                    answer = answer,
                    thoughts = thoughtBuilder.toString().trim().takeIf { it.isNotBlank() }
                )
            }.getOrNull()
        }

        fun parseGeminiPlanJson(rawResponse: String): GeminiPlaylistPlan? {
            val jsonSlice = extractJsonObjectSlice(rawResponse) ?: return null
            return runCatching {
                val obj = JsonParser.parseString(jsonSlice).asJsonObject
                val reply = obj.get("reply")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                val title = obj.get("playlistTitle")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                val desc = obj.get("playlistDescription")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                val queries = obj.getAsJsonArray("spotifyQueries")
                    ?.mapNotNull { el -> el.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.isNotBlank() } }
                    .orEmpty()
                val moodStr = obj.get("mood")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty().uppercase()
                val mood = runCatching { MusicMood.valueOf(moodStr) }.getOrDefault(MusicMood.ENERGETIC)
                val sleepMins = obj.get("sleepTimerMinutes")
                    ?.takeIf { !it.isJsonNull }
                    ?.asInt
                    ?.takeIf { it in 1..240 }

                if (reply.isBlank() && queries.isEmpty()) return@runCatching null
                GeminiPlaylistPlan(
                    reply = reply.ifBlank { "Подобрал треки по твоему описанию!" },
                    playlistTitle = title.ifBlank { "ИИ-подборка Gemini" },
                    playlistDescription = desc.ifBlank { "Создано с помощью Gemini AI" },
                    spotifyQueries = queries.take(3),
                    targetMood = mood,
                    sleepTimerMinutes = sleepMins
                )
            }.getOrNull()
        }

        fun parseDeepLyricsJson(rawResponse: String): GeminiDeepLyricsEnrichment? {
            val jsonSlice = extractJsonObjectSlice(rawResponse) ?: return null
            return runCatching {
                val obj = JsonParser.parseString(jsonSlice).asJsonObject
                val core = obj.get("coreMeaning")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                val arc = obj.get("emotionalArc")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                val chorus = obj.get("chorusMeaning")?.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.isNotBlank() }
                val motifs = obj.getAsJsonArray("motifs")?.mapNotNull { el ->
                    if (!el.isJsonObject) return@mapNotNull null
                    val mObj = el.asJsonObject
                    val t = mObj.get("themeTitle")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                    val e = mObj.get("explanation")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                    val q = mObj.get("quotedLine")?.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.isNotBlank() }
                    if (t.isNotBlank() && e.isNotBlank()) LyricsMotifQuote(t, e, q) else null
                }.orEmpty()

                if (core.isBlank()) return@runCatching null
                GeminiDeepLyricsEnrichment(
                    coreMeaning = core,
                    emotionalArc = arc,
                    chorusMeaning = chorus,
                    motifs = motifs.take(4)
                )
            }.getOrNull()
        }

        fun parseTranslationJson(rawResponse: String): GeminiSongTranslation? {
            val jsonSlice = extractJsonObjectSlice(rawResponse) ?: return null
            return runCatching {
                val obj = JsonParser.parseString(jsonSlice).asJsonObject
                val summary = obj.get("meaningSummary")?.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.isNotBlank() }
                val pairs = obj.getAsJsonArray("pairs")?.mapNotNull { el ->
                    if (!el.isJsonObject) return@mapNotNull null
                    val pObj = el.asJsonObject
                    val orig = pObj.get("original")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                    val tr = pObj.get("translated")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                    if (orig.isNotBlank() && tr.isNotBlank()) TranslatedLyricPair(orig, tr) else null
                }.orEmpty()
                if (pairs.isEmpty()) return@runCatching null
                GeminiSongTranslation(pairs = pairs, meaningSummary = summary)
            }.getOrNull()
        }

        fun parseSongHistoryJson(rawResponse: String): GeminiSongHistory? {
            val jsonSlice = extractJsonObjectSlice(rawResponse) ?: return null
            return runCatching {
                val obj = JsonParser.parseString(jsonSlice).asJsonObject
                val overview = obj.get("overview")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                val story = obj.get("creationStory")?.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.isNotBlank() }
                val impact = obj.get("impactAndFacts")?.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.isNotBlank() }
                if (overview.isBlank()) return@runCatching null
                GeminiSongHistory(overview = overview, creationStory = story, impactAndFacts = impact)
            }.getOrNull()
        }

        private fun extractJsonObjectSlice(rawResponse: String): String? {
            val cleaned = rawResponse
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val startIdx = cleaned.indexOf('{')
            val endIdx = cleaned.lastIndexOf('}')
            if (startIdx < 0 || endIdx <= startIdx) return null
            return cleaned.substring(startIdx, endIdx + 1)
        }
    }
}
