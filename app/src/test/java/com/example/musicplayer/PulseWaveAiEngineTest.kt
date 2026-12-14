package com.example.musicplayer

import com.example.musicplayer.ai.AiActionIntent
import com.example.musicplayer.ai.AiConversationContext
import com.example.musicplayer.ai.AiMoodPreset
import com.example.musicplayer.ai.AiPlaybackCommand
import com.example.musicplayer.ai.GeminiAiClient
import com.example.musicplayer.ai.LyricsFollowUpAspect
import com.example.musicplayer.ai.PulseWaveAiEngine
import com.example.musicplayer.ai.SongKnowledgeAndTranslateClient
import com.example.musicplayer.domain.model.ListeningHistoryItem
import com.example.musicplayer.domain.model.MusicMood
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PulseWaveAiEngineTest {

    private fun sampleTrack(
        id: String,
        title: String,
        artist: String,
        genre: String = "Pop",
        mood: MusicMood = MusicMood.ENERGETIC,
        energy: Float = 0.7f,
        bpm: Float = 120f
    ): Track = Track(
        id = id,
        title = title,
        artist = artist,
        artistId = "art_${artist.lowercase().replace(" ", "_")}",
        album = "Album $id",
        albumId = "alb_$id",
        durationMs = 200_000L,
        genre = genre,
        mood = mood,
        tempoBpm = bpm,
        energy = energy,
        streamUrl = "spotify:track:$id",
        isStreamable = true,
        sourceProvider = MusicSourceProvider.SPOTIFY
    )

    @Test
    fun parsePromptIntent_recognizesWorkoutPhonkPlaylist() {
        val parsed = PulseWaveAiEngine.parsePromptIntent("Сделай плейлист для тренировки в зале: бразильский фонк", null)
        val intent = parsed.intent as? AiActionIntent.BuildPlaylist
        assertNotNull(intent)
        assertEquals(MusicMood.WORKOUT, intent!!.targetMood)
        assertTrue(intent.spotifyQueries.any { it.contains("phonk", ignoreCase = true) })
        assertTrue(intent.targetEnergy >= 0.85f)
    }

    @Test
    fun parsePromptIntent_recognizesCombinedChillAndSleepTimer() {
        val parsed = PulseWaveAiEngine.parsePromptIntent("Включи спокойный чилл и поставь таймер сна на 25 минут", null)
        val intent = parsed.intent as? AiActionIntent.BuildPlaylist
        assertNotNull(intent)
        assertEquals(25, intent!!.sleepTimerMinutes)
        assertEquals(MusicMood.CHILL, intent.targetMood)
        assertTrue(intent.autoPlay)
    }

    @Test
    fun parsePromptIntent_recognizesStandaloneSleepTimer() {
        val parsed = PulseWaveAiEngine.parsePromptIntent("Поставь таймер сна на 15 мин", null)
        val intent = parsed.intent as? AiActionIntent.SetSleepTimer
        assertNotNull(intent)
        assertEquals(15, intent!!.minutes)
        assertFalse(intent.endOfTrack)
    }

    @Test
    fun parsePromptIntent_recognizesTasteDnaAndTrackAnalysisAndPlayback() {
        assertTrue(PulseWaveAiEngine.parsePromptIntent("Покажи ДНК моего вкуса", null).intent is AiActionIntent.ShowTasteDna)
        assertTrue(PulseWaveAiEngine.parsePromptIntent("Разбери текущий трек", null).intent is AiActionIntent.AnalyzeCurrentTrack)
        val pause = PulseWaveAiEngine.parsePromptIntent("Пауза", null).intent as? AiActionIntent.ControlPlayback
        assertEquals(AiPlaybackCommand.PAUSE, pause?.command)
        val sim = PulseWaveAiEngine.parsePromptIntent("Найди похожее на текущий трек", null).intent as? AiActionIntent.SimilarToCurrentTrack
        assertNotNull(sim)
    }

    @Test
    fun computeTasteDna_handlesColdStartAndPopulatedProfile() {
        val cold = PulseWaveAiEngine.computeTasteDna(emptyList(), emptySet(), emptySet(), emptyList())
        assertTrue(cold.isColdStart)

        val t1 = sampleTrack("1", "Phonk Beast", "Kordhell", "Phonk", MusicMood.WORKOUT, 0.92f, 138f)
        val t2 = sampleTrack("2", "Drift King", "DVRST", "Phonk", MusicMood.WORKOUT, 0.88f, 134f)
        val history = listOf(
            ListeningHistoryItem(1, "1", System.currentTimeMillis(), 190_000L, wasSkipped = false),
            ListeningHistoryItem(2, "2", System.currentTimeMillis(), 180_000L, wasSkipped = false),
            ListeningHistoryItem(3, "1", System.currentTimeMillis(), 5_000L, wasSkipped = true)
        )
        val dna = PulseWaveAiEngine.computeTasteDna(
            allTracks = listOf(t1, t2),
            favoriteIds = setOf("1"),
            downloadedIds = setOf("1"),
            history = history
        )
        assertFalse(dna.isColdStart)
        assertEquals(1, dna.favoritesCount)
        assertEquals(1, dna.downloadedCount)
        assertTrue(dna.avgEnergyPercent >= 80)
        assertEquals("Phonk", dna.topGenres.first().first)
        assertTrue(dna.topArtists.contains("Kordhell"))
    }

    @Test
    fun analyzeTrackLocally_extractsLyricsThemesHighlightAndSimilarTracks() {
        val anchor = sampleTrack("a", "Midnight Love", "The Weeknd", "R&B", MusicMood.CHILL, 0.42f, 96f)
        val similar = sampleTrack("b", "After Hours Vibe", "The Weeknd", "R&B", MusicMood.CHILL, 0.45f, 98f)
        val distant = sampleTrack("c", "Hard Phonk", "DJ X", "Phonk", MusicMood.WORKOUT, 0.96f, 145f)
        val lrc = """
            [00:10.00]Walking through the midnight city lights
            [00:15.00]I miss your love under the dark moon
            [00:20.00]I miss your love under the dark moon
        """.trimIndent()

        val analysis = PulseWaveAiEngine.analyzeTrackLocally(
            track = anchor,
            rawLyrics = lrc,
            catalogTracks = listOf(anchor, similar, distant)
        )
        assertEquals("I miss your love under the dark moon", analysis.highlightLine)
        assertTrue(analysis.lyricsInsight.contains("любовь", ignoreCase = true) || analysis.lyricsInsight.contains("ноч", ignoreCase = true))
        assertEquals("b", analysis.similarTracks.first().id)
        assertFalse(analysis.similarTracks.any { it.id == "a" })
    }

    @Test
    fun rankTracksForVibe_enforcesArtistDiversityAndPenalizesSkips() {
        val candidates = listOf(
            sampleTrack("1", "Track 1", "Same Artist", "Phonk", MusicMood.WORKOUT, 0.9f, 136f),
            sampleTrack("2", "Track 2", "Same Artist", "Phonk", MusicMood.WORKOUT, 0.9f, 136f),
            sampleTrack("3", "Track 3", "Same Artist", "Phonk", MusicMood.WORKOUT, 0.9f, 136f),
            sampleTrack("4", "Track 4", "Other Artist", "Phonk", MusicMood.WORKOUT, 0.89f, 135f)
        )
        val skippedHistory = listOf(
            ListeningHistoryItem(1, "1", System.currentTimeMillis(), 3_000L, wasSkipped = true),
            ListeningHistoryItem(2, "1", System.currentTimeMillis(), 2_000L, wasSkipped = true)
        )
        val ranked = PulseWaveAiEngine.rankTracksForVibe(
            candidates = candidates,
            targetMood = MusicMood.WORKOUT,
            targetEnergy = 0.9f,
            targetTempoBpm = 136f,
            keywords = listOf("phonk"),
            history = skippedHistory,
            favoriteIds = emptySet(),
            limit = 3
        )
        assertEquals(3, ranked.size)
        // Other Artist must be included before taking a 3rd track from Same Artist
        assertTrue(ranked.any { it.artist == "Other Artist" })
        // Heavily skipped track "1" should not rank #1
        assertFalse(ranked.first().id == "1")
    }

    @Test
    fun geminiPlanJsonParser_parsesCleanAndMarkdownWrappedJson() {
        val raw = """
            ```json
            {
              "reply": "Собрал ночной синтвейв для поездки!",
              "playlistTitle": "Ночная трасса",
              "playlistDescription": "Синтвейв и тёмный электропоп",
              "spotifyQueries": ["night drive synthwave", "kavinsky outrun"],
              "mood": "CHILL",
              "sleepTimerMinutes": 30
            }
            ```
        """.trimIndent()
        val parsed = GeminiAiClient.parseGeminiPlanJson(raw)
        assertNotNull(parsed)
        assertEquals("Ночная трасса", parsed!!.playlistTitle)
        assertEquals(2, parsed.spotifyQueries.size)
        assertEquals(MusicMood.CHILL, parsed.targetMood)
        assertEquals(30, parsed.sleepTimerMinutes)
        assertNull(GeminiAiClient.parseGeminiPlanJson("not valid json"))
    }

    @Test
    fun timeBasedDjPreset_mapsHoursProperly() {
        assertEquals(AiMoodPreset.MORNING_BOOST, PulseWaveAiEngine.getTimeBasedDjPreset(8))
        assertEquals(AiMoodPreset.FOCUS, PulseWaveAiEngine.getTimeBasedDjPreset(14))
        assertEquals(AiMoodPreset.ROAD_TRIP, PulseWaveAiEngine.getTimeBasedDjPreset(19))
        assertEquals(AiMoodPreset.CHILL_NIGHT, PulseWaveAiEngine.getTimeBasedDjPreset(2))
    }

    @Test
    fun chatbotIntents_handleNamedSongLyricsFollowUpsSmallTalkAndKnowledge() {
        val namedSong = PulseWaveAiEngine.parsePromptIntent("Разбери текст песни Blinding Lights", null).intent as? AiActionIntent.AnalyzeSongByQuery
        assertNotNull(namedSong)
        assertEquals("Blinding Lights", namedSong!!.songQuery)

        val findByLine = PulseWaveAiEngine.parsePromptIntent("Кто поёт I've been tryna call", null).intent as? AiActionIntent.FindSongByLyrics
        assertNotNull(findByLine)
        assertTrue(findByLine!!.snippet.contains("tryna call", ignoreCase = true))

        val pasted = """
            I've been tryna call
            I've been on my own for long enough
            Maybe you can show me how to love
        """.trimIndent()
        assertTrue(PulseWaveAiEngine.parsePromptIntent(pasted, null).intent is AiActionIntent.AnalyzePastedLyrics)

        val ctx = AiConversationContext(discussedSongTitle = "Blinding Lights", discussedArtistName = "The Weeknd")
        val chorusFollowUp = PulseWaveAiEngine.parsePromptIntent("Объясни припев", null, ctx).intent as? AiActionIntent.DiscussLyricsAspect
        assertEquals(LyricsFollowUpAspect.CHORUS, chorusFollowUp?.aspect)

        val metaphorsFollowUp = PulseWaveAiEngine.parsePromptIntent("Какие там метафоры и образы?", null, ctx).intent as? AiActionIntent.DiscussLyricsAspect
        assertEquals(LyricsFollowUpAspect.METAPHORS, metaphorsFollowUp?.aspect)

        val fullTextFollowUp = PulseWaveAiEngine.parsePromptIntent("Покажи полный текст", null, ctx).intent as? AiActionIntent.DiscussLyricsAspect
        assertEquals(LyricsFollowUpAspect.FULL_TEXT, fullTextFollowUp?.aspect)

        assertTrue(PulseWaveAiEngine.parsePromptIntent("Привет", null).intent is AiActionIntent.SmallTalk)
        assertTrue(PulseWaveAiEngine.parsePromptIntent("Чем отличается фонк от трэпа?", null).intent is AiActionIntent.MusicKnowledge)

        val artistInfo = PulseWaveAiEngine.parsePromptIntent("Расскажи про The Weeknd", null).intent as? AiActionIntent.ArtistInfo
        assertEquals("The Weeknd", artistInfo?.artistQuery)

        val compare = PulseWaveAiEngine.parsePromptIntent("Сравни The Weeknd и Travis Scott", null).intent as? AiActionIntent.CompareArtists
        assertEquals("The Weeknd", compare?.firstArtist)
        assertEquals("Travis Scott", compare?.secondArtist)
    }

    @Test
    fun deepAnalyzeLyrics_extractsChorusMotifsLanguageAndFollowUpAnswers() {
        val rawLrc = """
            [00:05.00]I've been on my own in the dark midnight city
            [00:10.00]I said ooh I'm blinded by the lights
            [00:15.00]No I can't sleep until I feel your touch and love
            [00:25.00]Driving down the empty road alone at night
            [00:35.00]I said ooh I'm blinded by the lights
            [00:40.00]No I can't sleep until I feel your touch and love
        """.trimIndent()

        val breakdown = PulseWaveAiEngine.deepAnalyzeLyrics("Blinding Lights", "The Weeknd", rawLrc)
        assertTrue(breakdown.hasRealLyrics)
        assertEquals("Английский", breakdown.languageLabel)
        assertTrue(breakdown.chorusLines.any { it.contains("blinded by the lights", ignoreCase = true) })
        assertTrue(breakdown.motifs.isNotEmpty())
        assertTrue(breakdown.motifs.any { it.quotedLine != null })

        val (chorusAnswer, followUps) = PulseWaveAiEngine.answerLyricsAspect(LyricsFollowUpAspect.CHORUS, breakdown)
        assertTrue(chorusAnswer.contains("Blinding Lights"))
        assertTrue(followUps.isNotEmpty())
    }

    @Test
    fun geminiDeepLyricsJsonParser_parsesLiteraryEnrichment() {
        val raw = """
            ```json
            {
              "coreMeaning": "Песня об ослепляющем ночном притяжении и стремлении к близкому человеку.",
              "emotionalArc": "Напряжение нарастает от одиночества к эйфоричному припеву.",
              "chorusMeaning": "Ослепляющий свет символизирует потерю контроля от эмоций.",
              "motifs": [
                {"themeTitle": "Ослепляющий свет", "explanation": "Метафора сильной влюблённости", "quotedLine": "I'm blinded by the lights"}
              ]
            }
            ```
        """.trimIndent()
        val parsed = GeminiAiClient.parseDeepLyricsJson(raw)
        assertNotNull(parsed)
        assertEquals(1, parsed!!.motifs.size)
        assertEquals("Ослепляющий свет", parsed.motifs.first().themeTitle)
    }

    @Test
    fun translateAndSongHistoryIntents_parseNamedCurrentAndTargetLanguage() {
        val trNamed = PulseWaveAiEngine.parsePromptIntent("Переведи песню Blinding Lights", null).intent as? AiActionIntent.TranslateSong
        assertNotNull(trNamed)
        assertEquals("Blinding Lights", trNamed!!.songQuery)
        assertEquals("ru", trNamed.targetLangCode)

        val trKaz = PulseWaveAiEngine.parsePromptIntent("Переведи на казахский Blinding Lights", null).intent as? AiActionIntent.TranslateSong
        assertNotNull(trKaz)
        assertEquals("kk", trKaz!!.targetLangCode)
        assertEquals("Blinding Lights", trKaz.songQuery)

        val trCurrent = PulseWaveAiEngine.parsePromptIntent("Переведи эту песню", null).intent as? AiActionIntent.TranslateSong
        assertNotNull(trCurrent)
        assertNull(trCurrent!!.songQuery)

        val histNamed = PulseWaveAiEngine.parsePromptIntent("Расскажи историю песни Bohemian Rhapsody", null).intent as? AiActionIntent.ExplainSongHistory
        assertNotNull(histNamed)
        assertEquals("Bohemian Rhapsody", histNamed!!.songQuery)

        val histCurrent = PulseWaveAiEngine.parsePromptIntent("Объясни историю этой песни", null).intent as? AiActionIntent.ExplainSongHistory
        assertNotNull(histCurrent)
        assertNull(histCurrent!!.songQuery)
    }

    @Test
    fun wikipediaAndMyMemoryParsers_extractSectionsAndTranslationCleanly() {
        val wikiJson = """
            {
              "query": {
                "pages": {
                  "123": {
                    "title": "Blinding Lights",
                    "extract": "Blinding Lights — песня канадского певца The Weeknd, вышедшая в 2019 году.\n\n== История создания ==\nПесня была записана вместе с продюсером Максом Мартином в стиле синтвейва 1980-х годов.\n\n== Коммерческий успех ==\nСингл стал одной из самых прослушиваемых песен в истории Spotify."
                  }
                }
              }
            }
        """.trimIndent()
        val article = SongKnowledgeAndTranslateClient.parseWikiExtractArticle("ru", wikiJson)
        assertNotNull(article)
        assertTrue(article!!.summary.contains("The Weeknd"))
        assertNotNull(article.creationHistory)
        assertTrue(article.creationHistory!!.contains("Максом Мартином"))
        assertNotNull(article.impactAndFacts)
        assertTrue(article.impactAndFacts!!.contains("Spotify"))

        val mmJson = """{"responseData":{"translatedText":"Я ослеплён огнями"},"responseStatus":200,"quotaFinished":false}"""
        assertEquals("Я ослеплён огнями", SongKnowledgeAndTranslateClient.parseMyMemoryResponse(mmJson))
    }

    @Test
    fun geminiThinkingParser_splitsThoughtPartsFromFinalAnswer() {
        val raw = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {"thought": true, "text": "Сначала проверю контекст песни и ключевую метафору света."},
                      {"text": "Песня описывает ночное притяжение и внутреннюю тревогу."}
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        val parsed = GeminiAiClient.parseThinkingResponseJson(raw)
        assertNotNull(parsed)
        assertEquals("Песня описывает ночное притяжение и внутреннюю тревогу.", parsed!!.answer)
        assertEquals("Сначала проверю контекст песни и ключевую метафору света.", parsed.thoughts)
    }

    @Test
    fun googleGtxParserHtmlUnescapeAndSentenceTrim_workCleanly() {
        val gtxJson = """[[["Я скучаю по тебе\n","I miss you\n",null,null,10],["Это &quot;магия&quot; &#39;80-х","It's \"magic\" of the '80s",null,null,10]],null,"en"]"""
        val translated = SongKnowledgeAndTranslateClient.parseGoogleGtxResponse(gtxJson)
        assertNotNull(translated)
        assertTrue(translated!!.contains("Я скучаю по тебе"))
        assertTrue(translated.contains("Это \"магия\" '80-х"))

        assertEquals(
            "Rock & Roll — it's \"great\"",
            SongKnowledgeAndTranslateClient.unescapeHtmlEntities("Rock &amp; Roll &mdash; it&#39;s &quot;great&quot;")
        )

        val longText = "Первое предложение полностью готово. Второе предложение тоже завершено. Третье предложение слишком длинное чтобы влезть в лимит."
        val trimmed = SongKnowledgeAndTranslateClient.trimToSentenceBoundary(longText, 75)
        assertEquals("Первое предложение полностью готово. Второе предложение тоже завершено.", trimmed)
    }

    @Test
    fun upgradedChatbotIntents_handlePhraseTranslationPlayNamedSimilarAndYearQuestions() {
        val phrase1 = PulseWaveAiEngine.parsePromptIntent("Переведи фразу I miss you so much", null).intent as? AiActionIntent.TranslateSong
        assertNotNull(phrase1)
        assertTrue(phrase1!!.pastedLyrics.orEmpty().contains("I miss you", ignoreCase = true))
        assertEquals("ru", phrase1.targetLangCode)

        val phrase2 = PulseWaveAiEngine.parsePromptIntent("Переведи: Hello my friend", null).intent as? AiActionIntent.TranslateSong
        assertNotNull(phrase2)
        assertEquals("Hello my friend", phrase2!!.pastedLyrics)

        val yearHistory = PulseWaveAiEngine.parsePromptIntent("В каком году вышла песня Last Christmas?", null).intent as? AiActionIntent.ExplainSongHistory
        assertNotNull(yearHistory)
        assertEquals("Last Christmas", yearHistory!!.songQuery)

        val namedSimilar = PulseWaveAiEngine.parsePromptIntent("Похожее на Starboy", null).intent as? AiActionIntent.SimilarToCurrentTrack
        assertNotNull(namedSimilar)
        assertEquals("Starboy", namedSimilar!!.queryOverride)

        val playSong = PulseWaveAiEngine.parsePromptIntent("Включи песню Last Christmas", null).intent as? AiActionIntent.PlaySpecificSong
        assertNotNull(playSong)
        assertEquals("Last Christmas", playSong!!.songQuery)
    }

    @Test
    fun expandedMusicKnowledgeAndMotifs_coverNewTopicsAndThemes() {
        val autotune = PulseWaveAiEngine.parsePromptIntent("Что такое автотюн?", null).intent as? AiActionIntent.MusicKnowledge
        assertNotNull(autotune)
        assertTrue(autotune!!.answer.contains("Auto-Tune", ignoreCase = true))

        val minecraftOst = PulseWaveAiEngine.parsePromptIntent("Расскажи про саундтрек Minecraft C418", null).intent as? AiActionIntent.MusicKnowledge
        assertNotNull(minecraftOst)
        assertTrue(minecraftOst!!.answer.contains("C418", ignoreCase = true))

        val synthwave = PulseWaveAiEngine.parsePromptIntent("Что такое синтвейв?", null).intent as? AiActionIntent.MusicKnowledge
        assertNotNull(synthwave)
        assertTrue(synthwave!!.answer.contains("80", ignoreCase = true))

        val bass808 = PulseWaveAiEngine.parsePromptIntent("Что такое 808 бас?", null).intent as? AiActionIntent.MusicKnowledge
        assertNotNull(bass808)
        assertTrue(bass808!!.answer.contains("TR-808", ignoreCase = true))

        val musicFact = PulseWaveAiEngine.parsePromptIntent("Расскажи интересный факт о музыке", null).intent as? AiActionIntent.MusicKnowledge
        assertNotNull(musicFact)
        assertTrue(musicFact!!.answer.length > 60)

        val nostalgiaLyrics = """
            Last Christmas I gave you my heart
            But the very next day you betrayed and lied to me
            Remember those winter memories from back then
            Last Christmas I gave you my heart
        """.trimIndent()
        val breakdown = PulseWaveAiEngine.deepAnalyzeLyrics("Last Christmas", "Wham!", nostalgiaLyrics)
        assertTrue(breakdown.motifs.any { it.themeTitle.contains("Ностальгия", ignoreCase = true) || it.themeTitle.contains("Предательство", ignoreCase = true) })
    }
}
