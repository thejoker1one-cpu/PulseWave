package com.example.musicplayer.ai

import com.example.musicplayer.domain.model.MusicMood
import com.example.musicplayer.domain.model.Track

/**
 * Curated adaptive moods for the PulseWave AI DJ & quick playlist generator.
 */
enum class AiMoodPreset(
    val id: String,
    val titleRu: String,
    val shortChip: String,
    val subtitleRu: String,
    val accentColorHex: Long,
    val targetMood: MusicMood,
    val targetEnergy: Float,
    val targetTempoBpm: Float,
    val spotifyQueries: List<String>,
    val keywords: List<String>
) {
    WORKOUT_PHONK(
        id = "workout_phonk",
        titleRu = "Зал и бразильский фонк",
        shortChip = "Зал / Фонк",
        subtitleRu = "Максимальный драйв, тяжёлый бас и высокий темп",
        accentColorHex = 0xFFE8115BL,
        targetMood = MusicMood.WORKOUT,
        targetEnergy = 0.92f,
        targetTempoBpm = 136f,
        spotifyQueries = listOf("brazilian phonk workout", "gym motivation rap hits"),
        keywords = listOf("phonk", "фонк", "gym", "workout", "трениров", "зал", "спорт", "бег", "мотивац", "кач", "бас")
    ),
    CHILL_NIGHT(
        id = "chill_night",
        titleRu = "Ночной чилл и релакс",
        shortChip = "Ночной чилл",
        subtitleRu = "Мягкий атмосферный звук для отдыха и вечера",
        accentColorHex = 0xFF4C3AE3L,
        targetMood = MusicMood.CHILL,
        targetEnergy = 0.32f,
        targetTempoBpm = 90f,
        spotifyQueries = listOf("late night chill vibes", "chill rnb ambient lounge"),
        keywords = listOf("чилл", "chill", "ночь", "ночн", "сон", "спать", "отдых", "расслаб", "спокойн", "релакс", "вечер", "мягк")
    ),
    FOCUS(
        id = "focus",
        titleRu = "Глубокий фокус и учёба",
        shortChip = "Фокус",
        subtitleRu = "Инструменталы и lo-fi без отвлекающего вокала",
        accentColorHex = 0xFF00838FL,
        targetMood = MusicMood.FOCUS,
        targetEnergy = 0.38f,
        targetTempoBpm = 88f,
        spotifyQueries = listOf("lofi study beats focus", "deep focus instrumental ambient"),
        keywords = listOf("фокус", "focus", "учеб", "учёб", "работ", "код", "програм", "концентр", "lofi", "lo-fi", "лоуфай", "инструментал")
    ),
    ROAD_TRIP(
        id = "road_trip",
        titleRu = "Ночная поездка и дорога",
        shortChip = "В дорогу",
        subtitleRu = "Стильный ритм для трассы и ночного города",
        accentColorHex = 0xFF1E3264L,
        targetMood = MusicMood.ENERGETIC,
        targetEnergy = 0.68f,
        targetTempoBpm = 116f,
        spotifyQueries = listOf("night drive synthwave hits", "car music bass road trip"),
        keywords = listOf("дорог", "машин", "поездк", "трасс", "рул", "город", "drive", "авто", "путешеств")
    ),
    SAD_LYRICS(
        id = "sad_lyrics",
        titleRu = "Лирика и дождь",
        shortChip = "Лирика",
        subtitleRu = "Душевные, меланхоличные и глубокие песни",
        accentColorHex = 0xFF537AA1L,
        targetMood = MusicMood.SAD,
        targetEnergy = 0.34f,
        targetTempoBpm = 84f,
        spotifyQueries = listOf("sad acoustic indie songs", "melancholy emotional ballad"),
        keywords = listOf("груст", "печал", "дожд", "лирик", "меланхол", "тоск", "расставан", "душевн", "sad", "депресс", "плакат")
    ),
    PARTY_HITS(
        id = "party_hits",
        titleRu = "Вечеринка и главные хиты",
        shortChip = "Вечеринка",
        subtitleRu = "Танцевальные хиты и громкие припевы для компании",
        accentColorHex = 0xFFFF6D00L,
        targetMood = MusicMood.HAPPY,
        targetEnergy = 0.86f,
        targetTempoBpm = 124f,
        spotifyQueries = listOf("party dance pop hits 2026", "club house bangers"),
        keywords = listOf("вечеринк", "туса", "тусов", "танц", "клуб", "весел", "друз", "праздн", "party", "хит", "бодр")
    ),
    MORNING_BOOST(
        id = "morning_boost",
        titleRu = "Утренний заряд",
        shortChip = "Утро",
        subtitleRu = "Лёгкий позитив и свежие треки для хорошего старта дня",
        accentColorHex = 0xFF1DB954L,
        targetMood = MusicMood.HAPPY,
        targetEnergy = 0.72f,
        targetTempoBpm = 114f,
        spotifyQueries = listOf("feel good morning pop hits", "upbeat indie sunny vibes"),
        keywords = listOf("утр", "кофе", "завтрак", "проснут", "солн", "позитив", "счаст", "morning")
    ),
    DISCOVERY(
        id = "discovery",
        titleRu = "Новые открытия",
        shortChip = "Открытия",
        subtitleRu = "Свежие релизы и малоизвестные жемчужины под твой вкус",
        accentColorHex = 0xFF8D67ABL,
        targetMood = MusicMood.ENERGETIC,
        targetEnergy = 0.65f,
        targetTempoBpm = 115f,
        spotifyQueries = listOf("new music friday 2026 hits", "fresh indie alternative 2026"),
        keywords = listOf("нов", "открыт", "свеж", "незнаком", "удиви", "что послушать", "посоветуй", "рекоменд")
    )
}

/**
 * Real computed musical taste profile strictly from the user's listening history,
 * favorites, followed artists, and downloads.
 */
data class AiTasteDna(
    val totalPlays: Int = 0,
    val favoritesCount: Int = 0,
    val downloadedCount: Int = 0,
    val skipRatePercent: Int = 0,
    val topGenres: List<Pair<String, Float>> = emptyList(),
    val topArtists: List<String> = emptyList(),
    val dominantMoodLabel: String = "Разнообразное",
    val avgTempoBpm: Int = 112,
    val avgEnergyPercent: Int = 58,
    val listenerArchetype: String = "Исследователь звука",
    val summaryInsight: String = "Слушайте треки и ставьте лайки — ИИ мгновенно соберёт ваш музыкальный профиль.",
    val isColdStart: Boolean = true
)

/**
 * Structured image/motif found inside actual song lyrics with a direct quote.
 */
data class LyricsMotifQuote(
    val themeTitle: String,
    val explanation: String,
    val quotedLine: String? = null
)

/**
 * Deep literary & musical breakdown of a song's actual lyrics (current, searched by name, or pasted).
 */
data class DeepLyricsBreakdown(
    val songTitle: String,
    val artistName: String,
    val track: Track? = null,
    val languageLabel: String = "Определяется",
    val coreMeaning: String,
    val emotionalArc: String,
    val chorusLines: List<String> = emptyList(),
    val translatedChorusLines: List<String> = emptyList(),
    val chorusMeaning: String? = null,
    val motifs: List<LyricsMotifQuote> = emptyList(),
    val structureSummary: String = "",
    val vibeTags: List<String> = emptyList(),
    val fullCleanLyrics: String? = null,
    val hasRealLyrics: Boolean = false,
    val poweredByGemini: Boolean = false
)

/**
 * Paired original + translated lyric line for side-by-side / stacked translation cards.
 */
data class TranslatedLyricPair(
    val original: String,
    val translated: String
)

/**
 * Line-by-line song translation produced by MyMemory (free) or Gemini 2.5 Flash Thinking.
 */
data class SongTranslationResult(
    val songTitle: String,
    val artistName: String,
    val track: Track? = null,
    val sourceLangLabel: String,
    val targetLangLabel: String,
    val pairs: List<TranslatedLyricPair>,
    val meaningSummary: String? = null,
    val poweredByGemini: Boolean = false
)

/**
 * Real-world song creation history, backstory, and impact grounded in Wikipedia + AI reasoning.
 */
data class SongHistoryCardData(
    val songTitle: String,
    val artistName: String,
    val track: Track? = null,
    val overview: String,
    val creationStory: String? = null,
    val impactAndFacts: String? = null,
    val sourceLabel: String = "Wikipedia + PulseWave AI",
    val poweredByGemini: Boolean = false
)

/**
 * AI breakdown of a single track (audio mood/energy profile + lyrics theme analysis + similar picks).
 */
data class AiTrackAnalysis(
    val track: Track,
    val moodSummary: String,
    val vibeTags: List<String>,
    val energyPercent: Int,
    val tempoBpm: Int,
    val bestTimeToListen: String,
    val lyricsInsight: String,
    val highlightLine: String? = null,
    val similarTracks: List<Track> = emptyList(),
    val deepBreakdown: DeepLyricsBreakdown? = null,
    val poweredByGemini: Boolean = false
)

enum class AiPlaybackCommand {
    PLAY,
    PAUSE,
    NEXT,
    PREVIOUS,
    SHUFFLE_ON
}

enum class LyricsFollowUpAspect {
    CHORUS,
    METAPHORS,
    EMOTIONS,
    FULL_TEXT,
    TRANSLATION_MEANING,
    STRUCTURE
}

/**
 * Conversation memory kept across chat turns so the bot understands follow-up questions
 * like "а про что припев?", "покажи полный текст", "включи её", "найди похожие".
 */
data class AiConversationContext(
    val discussedTrack: Track? = null,
    val discussedSongTitle: String? = null,
    val discussedArtistName: String? = null,
    val discussedRawLyrics: String? = null,
    val discussedArtistQuery: String? = null
)

sealed interface AiActionIntent {
    data class BuildPlaylist(
        val title: String,
        val description: String,
        val spotifyQueries: List<String>,
        val targetMood: MusicMood,
        val targetEnergy: Float,
        val targetTempoBpm: Float,
        val accentColorHex: Long,
        val keywords: List<String>,
        val autoPlay: Boolean = false,
        val sleepTimerMinutes: Int? = null,
        val downloadAfter: Boolean = false
    ) : AiActionIntent

    data class SimilarToCurrentTrack(
        val autoPlay: Boolean = false,
        val queryOverride: String? = null
    ) : AiActionIntent
    data class PlaySpecificSong(val songQuery: String) : AiActionIntent
    data class AddVibeToQueue(
        val vibeLabel: String,
        val spotifyQueries: List<String>,
        val targetMood: MusicMood,
        val keywords: List<String>
    ) : AiActionIntent
    data class PlayFavorites(val shuffle: Boolean = true) : AiActionIntent
    data class DownloadFavorites(val maxTracks: Int = 10) : AiActionIntent
    data class SetSleepTimer(val minutes: Int? = null, val endOfTrack: Boolean = false) : AiActionIntent
    data object AnalyzeCurrentTrack : AiActionIntent
    data class AnalyzeSongByQuery(val songQuery: String) : AiActionIntent
    data class TranslateSong(
        val songQuery: String? = null,
        val targetLangCode: String = "ru",
        val pastedLyrics: String? = null
    ) : AiActionIntent
    data class ExplainSongHistory(val songQuery: String? = null) : AiActionIntent
    data class AnalyzePastedLyrics(val lyricsText: String) : AiActionIntent
    data class FindSongByLyrics(val snippet: String) : AiActionIntent
    data class DiscussLyricsAspect(val aspect: LyricsFollowUpAspect, val songQueryOverride: String? = null) : AiActionIntent
    data class ArtistInfo(val artistQuery: String) : AiActionIntent
    data class CompareArtists(val firstArtist: String, val secondArtist: String) : AiActionIntent
    data class MusicKnowledge(val topicKey: String, val answer: String, val followUps: List<String>) : AiActionIntent
    data class SmallTalk(val reply: String, val followUps: List<String>) : AiActionIntent
    data class GeneralMusicChat(val originalPrompt: String) : AiActionIntent
    data object ShowTasteDna : AiActionIntent
    data class ControlPlayback(val command: AiPlaybackCommand) : AiActionIntent
}

data class ParsedAiIntent(
    val intent: AiActionIntent,
    val assistantIntroReply: String
)

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val suggestedPlaylistTitle: String? = null,
    val suggestedPlaylistDescription: String? = null,
    val suggestedAccentHex: Long = 0xFF1ED760L,
    val tracks: List<Track> = emptyList(),
    val actionBadge: String? = null,
    val poweredByGemini: Boolean = false,
    val tasteDna: AiTasteDna? = null,
    val trackAnalysis: AiTrackAnalysis? = null,
    val lyricsBreakdown: DeepLyricsBreakdown? = null,
    val songTranslation: SongTranslationResult? = null,
    val songHistory: SongHistoryCardData? = null,
    val thinkingSteps: List<String> = emptyList(),
    val thinkingSummary: String? = null,
    val expandableLyricsText: String? = null,
    val followUpPrompts: List<String> = emptyList()
)

data class AiAssistantUiState(
    val messages: List<AiChatMessage> = emptyList(),
    val isThinking: Boolean = false,
    val thinkingStatus: String? = null,
    val activeDjMood: AiMoodPreset? = null,
    val djCommentary: String? = null,
    val djTracks: List<Track> = emptyList(),
    val isLoadingDj: Boolean = false,
    val tasteDna: AiTasteDna = AiTasteDna(),
    val activeTrackAnalysis: AiTrackAnalysis? = null,
    val isAnalyzingTrack: Boolean = false,
    val conversationContext: AiConversationContext = AiConversationContext(),
    val geminiKeyConfigured: Boolean = false
)
