package com.example.musicplayer.ai

import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.ListeningHistoryItem
import com.example.musicplayer.domain.model.MusicMood
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.usecase.LrcParser
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Full-fledged conversational music AI engine & deep lyrics analyzer for PulseWave.
 *
 * Powers:
 * 1. Multi-turn conversational intent understanding (RU / KZ / EN):
 *    - Deep song lyrics breakdown for ANY named song, current playing track, or pasted lyrics
 *    - Context-aware follow-ups (chorus meaning, metaphors/quotes, emotional arc, structure, full text)
 *    - Song finder by lyrics snippet ("Кто поёт ...")
 *    - Artist profile & artist comparison
 *    - Music theory & genre encyclopedia Q&A
 *    - Smart playlists, AI radio, sleep timer, playback control, downloads, and Taste DNA
 * 2. Real literary & emotional analysis of LRCLIB/plain song lyrics with quoted lines.
 * 3. Multi-factor vibe ranking with artist diversity and skip-fatigue filtering.
 */
object PulseWaveAiEngine {

    private val FILLER_TOKENS = setOf(
        "сделай", "создай", "собери", "подбери", "включи", "поставь", "найди", "посоветуй",
        "хочу", "мне", "нужен", "нужна", "нужно", "плейлист", "подборку", "подборка", "музыку",
        "музыка", "песни", "песен", "треки", "треков", "что-нибудь", "чтонибудь", "какие-нибудь",
        "для", "под", "про", "на", "из", "со", "с", "в", "и", "или", "чтобы", "пожалуйста",
        "плиз", "please", "make", "create", "play", "playlist", "music", "songs", "tracks", "for", "with"
    )

    private val SLEEP_MINUTES_REGEX = Regex("""(\d{1,3})\s*(мин|минут|минуты|min|mins|minutes)""", RegexOption.IGNORE_CASE)
    private val SLEEP_HOURS_REGEX = Regex("""(\d{1,2})\s*(час|часа|часов|hour|hours|ч\b)""", RegexOption.IGNORE_CASE)
    private val COUNT_REGEX = Regex("""\b(\d{1,2})\b""")

    private val COMPARE_ARTISTS_REGEX = Regex(
        """(?:сравни|сравнение|разница между|кто лучше|чем отличаются)\s+(.+?)\s+(?:и|vs\.?|против|с)\s+(.+?)[?!.]*$""",
        RegexOption.IGNORE_CASE
    )

    private val FIND_BY_LYRICS_REGEX = Regex(
        """(?:кто по[её]т|что за песня|из какой песни|найди песню по словам|по строчке|угадай песню)\s*[:«"'\-]*\s*(.+?)[»"'?!]*$""",
        RegexOption.IGNORE_CASE
    )

    private val ARTIST_INFO_REGEX = Regex(
        """(?:расскажи про|расскажи об|расскажи о|кто такой|кто такая|кто такие|что ты знаешь о|что знаешь про|об исполнителе|лучшие треки|лучшие песни|топ песен)\s+(?:артист[ае]?|исполнител[яе]|групп[уые]|певц[ае]|певиц[уые])?\s*(.+?)[?!.]*$""",
        RegexOption.IGNORE_CASE
    )

    private val ANALYZE_NAMED_SONG_REGEX = Regex(
        """(?:разбери|разбор|объясни|объяснение|смысл|о ч[её]м|про что|проанализируй|расшифруй|переведи(?:\s+и\s+разбери)?)\s+(?:текст[а]?\s+)?(?:песн[июя]|трек[а]?|композиц[иию]|слова)?\s*[:«"'\-]*\s*(.+?)[»"'?!.]*$""",
        RegexOption.IGNORE_CASE
    )

    private val SHOW_NAMED_LYRICS_REGEX = Regex(
        """(?:покажи|скинь|дай|выведи|напиши)\s+(?:полный\s+)?(?:текст|слова)\s+(?:песн[ию]|трек[а])?\s*[:«"'\-]*\s*(.+?)[»"'?!.]*$""",
        RegexOption.IGNORE_CASE
    )

    private val SONG_HISTORY_REGEX = Regex(
        """(?:(?:расскажи|объясни|напиши|какая|в ч[её]м)\s+)?(?:истори[яюи]|предыстори[яюи]|как создавал\p{L}*|как появил\p{L}*|как писал\p{L}*|кто написал|кто автор|кто сочинил|в каком году выш\p{L}*|когда выш\p{L}*|откуда появил\p{L}*)\s*(?:создани[яе]\s+)?(?:песн[июя]|трек[а]?|композиц[иию]|хита)?\s*[:«"'\-]*\s*(.*?)[»"'?!.]*$""",
        RegexOption.IGNORE_CASE
    )

    private val TRANSLATE_PHRASE_REGEX = Regex(
        """^(?:перевед[иь]|перевод|translate)\s*(?:на\s+(?:русский|английский|казахский|russian|english|kazakh)\s+)?(?:фраз[уы]|строчк[уи]|строк[уи]|слов[оа])\s*[:«"'\-]*\s*(.+?)[»"'?!]*$""",
        RegexOption.IGNORE_CASE
    )

    private val TRANSLATE_COLON_REGEX = Regex(
        """^(?:перевед[иь]|перевод|translate)\s*(?:на\s+(?:русский|английский|казахский|russian|english|kazakh)\s+)?:\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )

    private val PLAY_SPECIFIC_SONG_REGEX = Regex(
        """^(?:включи|поставь|запусти|найди и включи|сыграй)\s+(?:песню|трек|композицию)\s*[:«"'\-]*\s*(.+?)[»"'?!.]*$""",
        RegexOption.IGNORE_CASE
    )

    private val SIMILAR_TO_NAMED_REGEX = Regex(
        """(?:похож(?:ее|ие|ую|их)?\s+на|в стиле|радио по(?:\s+треку|\s+песне)?)\s*[:«"'\-]*\s*(.+?)[»"'?!.]*$""",
        RegexOption.IGNORE_CASE
    )

    private val TRANSLATE_SONG_REGEX = Regex(
        """(?:перевед[иь]|перевод|translate)\s*(?:на\s+(?:русский|английский|казахский|russian|english|kazakh)\s+)?(?:текст[а]?\s+)?(?:песн[ию]|трек[а]|композиц[ии]|слов[а]?)?\s*(?:на\s+(?:русский|английский|казахский|russian|english|kazakh)\s+)?[:«"'\-]*\s*(.*?)[»"'?!.]*$""",
        RegexOption.IGNORE_CASE
    )

    private val GENERIC_CURRENT_TRACK_REFS = setOf(
        "", "эту", "этот", "этой", "этого", "текущий", "текущего", "текущую", "текущей",
        "сейчас играет", "что сейчас играет", "того что играет", "песни", "песню", "трека", "трек",
        "текст", "текста", "её", "ее", "его", "их", "это", "тут", "здесь"
    )

    private val REGIONAL_AND_GENRE_HINTS: List<Triple<List<String>, String, Pair<String, Long>>> = listOf(
        Triple(listOf("бразильский фонк", "brazilian phonk", "фонк", "phonk", "дрифт"), "brazilian phonk drift", "Фонк-драйв" to 0xFFE8115BL),
        Triple(listOf("казах", "q-pop", "qpop", "қазақ", "казахстан", "алматы", "астана", "kz"), "kazakh rap pop qpop hits", "Казахстанский вайб" to 0xFF00ACC1L),
        Triple(listOf("русский рэп", "русский хип", "ru rap", "рэп", "хип-хоп", "хип хоп", "rap", "hip-hop", "hip hop", "трэп", "trap"), "hip hop rap hits", "Рэп и хип-хоп" to 0xFFBC5900L),
        Triple(listOf("рок", "rock", "метал", "metal", "панк", "альтернатив", "гитар"), "rock alternative hits", "Рок-энергия" to 0xFFD84000L),
        Triple(listOf("поп", "pop", "чарт", "топ", "хиты"), "global pop hits 2026", "Главные поп-хиты" to 0xFF148A08L),
        Triple(listOf("k-pop", "kpop", "к-поп", "корейск"), "kpop hits 2026", "K-Pop энергия" to 0xFFE91E63L),
        Triple(listOf("электрон", "техно", "хаус", "edm", "house", "techno", "dnb", "транс", "клуб"), "electronic deep house dance", "Электронный пульс" to 0xFF006450L),
        Triple(listOf("джаз", "jazz", "блюз", "соул", "soul", "r&b", "rnb", "рнб"), "rnb soul smooth jazz", "Соул и R&B" to 0xFF8C1932L),
        Triple(listOf("инди", "indie"), "indie alternative aesthetic", "Инди-атмосфера" to 0xFFE91429L),
        Triple(listOf("классик", "пианино", "фортепиан", "оркестр", "classical", "piano"), "classical piano instrumental", "Неоклассика и пианино" to 0xFF7D4B32L),
        Triple(listOf("90", "2000", "ностальг", "ретро", "стары", "old school", "80"), "2000s 90s throwback hits", "Волна ностальгии" to 0xFFAF2896L),
        Triple(listOf("аниме", "anime", "саундтрек", "ost", "кино", "фильм"), "anime epic soundtrack ost", "Кино и саундтреки" to 0xFF503750L)
    )

    private data class MotifRule(
        val themeTitle: String,
        val explanation: String,
        val pattern: Regex
    )

    private val LYRICS_MOTIF_RULES = listOf(
        MotifRule(
            themeTitle = "Любовь и привязанность",
            explanation = "В тексте звучит тема сильного притяжения, нежности или болезненной зависимости от близкого человека.",
            pattern = Regex("""(?<![\p{L}\p{N}])(love|heart|kiss|baby|hold|touch|miss|yours|darling|люб\p{L}*|сердц\p{L}*|поцелу\p{L}*|обним\p{L}*|скуча\p{L}*|нежност\p{L}*|чувств\p{L}*|махаббат|сүй\p{L}*)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        ),
        MotifRule(
            themeTitle = "Ночь, город и огни",
            explanation = "Образы ночного города, неона и темноты создают кинематографичную, слегка отстранённую атмосферу.",
            pattern = Regex("""(?<![\p{L}\p{N}])(night|midnight|dark|moon|stars|lights?|blinding|city|streets?|neon|shadow|ноч\p{L}*|темн\p{L}*|лун\p{L}*|звезд\p{L}*|звёзд\p{L}*|огн\p{L}*|город\p{L}*|улиц\p{L}*|тень|түн\p{L}*)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        ),
        MotifRule(
            themeTitle = "Боль, одиночество и рефлексия",
            explanation = "Лирический герой проживает внутренний конфликт, усталость, потерю или ощущение одиночества.",
            pattern = Regex("""(?<![\p{L}\p{N}])(alone|lonely|pain|hurt|cry|tears?|broken|cold|empty|lost|sad|die|fall|один\p{L}*|боль\p{L}*|слез\p{L}*|слёз\p{L}*|плач\p{L}*|разбит\p{L}*|холод\p{L}*|пустот\p{L}*|груст\p{L}*|тоск\p{L}*|мұң\p{L}*)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        ),
        MotifRule(
            themeTitle = "Свобода, движение и дорога",
            explanation = "Мотив пути, скорости и бегства символизирует стремление вырваться из рамок и найти себя.",
            pattern = Regex("""(?<![\p{L}\p{N}])(drive|car|road|run|running|fly|wings|free|freedom|escape|wind|fast|speed|дорог\p{L}*|машин\p{L}*|беж\p{L}*|бег\p{L}*|лет\p{L}*|свобод\p{L}*|ветер\p{L}*|скорост\p{L}*|жол\p{L}*)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        ),
        MotifRule(
            themeTitle = "Огонь, энергия и амбиции",
            explanation = "Динамичные образы огня, борьбы и победы подчёркивают уверенность и стремление на вершину.",
            pattern = Regex("""(?<![\p{L}\p{N}])(fire|burn|flame|king|queen|top|crown|win|power|strong|fight|war|money|rich|starboy|огон\p{L}*|горит|плам\p{L}*|корол\p{L}*|побед\p{L}*|сил\p{L}*|бой|деньг\p{L}*|успех\p{L}*|вершин\p{L}*)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        ),
        MotifRule(
            themeTitle = "Время, память и перемены",
            explanation = "Размышления о прошлом, уходящем времени и моментах, которые уже нельзя вернуть.",
            pattern = Regex("""(?<![\p{L}\p{N}])(time|forever|never|yesterday|tomorrow|memory|memories|remember|forget|young|old|врем\p{L}*|навсегд\p{L}*|никогд\p{L}*|вчера|завтра|памят\p{L}*|помн\p{L}*|забы\p{L}*|уақыт)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        ),
        MotifRule(
            themeTitle = "Стихия, дождь и природа",
            explanation = "Природные метафоры (дождь, буря, море, небо) отражают внутреннее состояние героя.",
            pattern = Regex("""(?<![\p{L}\p{N}])(rain|storm|sky|ocean|sea|waves?|sun|sunshine|clouds?|snow|winter|summer|дожд\p{L}*|гроз\p{L}*|неб\p{L}*|море|океан\p{L}*|волн\p{L}*|солнц\p{L}*|снег\p{L}*|зима|лето|жаңбыр)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        ),
        MotifRule(
            themeTitle = "Мечты, иллюзии и космос",
            explanation = "Противопоставление реальности и грёз — герой ищет смысл за пределами повседневности.",
            pattern = Regex("""(?<![\p{L}\p{N}])(dream\p{L}*|heaven|hell|angel|demon|ghost|soul|mind|magic|space|universe|мечт\p{L}*|сон|сны|рай|ад|ангел\p{L}*|душ\p{L}*|космос\p{L}*|мысл\p{L}*|арман)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        ),
        MotifRule(
            themeTitle = "Праздник, зима и ностальгия",
            explanation = "Тёплые или горько-сладкие воспоминания о праздниках, зиме и ушедших моментах близости.",
            pattern = Regex("""(?<![\p{L}\p{N}])(christmas|holiday|santa|snow|december|winter|gift|present|new year|рождеств\p{L}*|новый год|праздник\p{L}*|декабр\p{L}*|подар\p{L}*|ёлка|елка)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        ),
        MotifRule(
            themeTitle = "Предательство и разочарование",
            explanation = "Мотив обманутого доверия, разбитых обещаний и попытки защитить своё сердце от новой боли.",
            pattern = Regex("""(?<![\p{L}\p{N}])(gave it away|lie|lies|lied|liar|fake|betray\p{L}*|cheat\p{L}*|fool|trust|broke my heart|преда\p{L}*|обман\p{L}*|лож\p{L}*|лгал\p{L}*|врал\p{L}*|довери\p{L}*|разбил\p{L}*)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        ),
        MotifRule(
            themeTitle = "Вечеринка, танцы и эйфория",
            explanation = "Ощущение момента, ритма, клубной энергии и желания раствориться в музыке здесь и сейчас.",
            pattern = Regex("""(?<![\p{L}\p{N}])(dance|dancing|party|club|floor|beat|groove|vibe|tonight|drink|champagne|танц\p{L}*|вечеринк\p{L}*|клуб\p{L}*|ритм\p{L}*|кайф\p{L}*|тусов\p{L}*|бит\p{L}*)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        ),
        MotifRule(
            themeTitle = "Бунт, улица и характер",
            explanation = "Вызов правилам, уличная прямота, независимость и готовность идти своим путём вопреки мнению других.",
            pattern = Regex("""(?<![\p{L}\p{N}])(rebel|rules|street|hood|gang|hustle|grind|enemy|enemies|haters|never stop|улиц\p{L}*|район\p{L}*|бунт\p{L}*|правил\p{L}*|враг\p{L}*|хейтер\p{L}*|характер\p{L}*)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        ),
        MotifRule(
            themeTitle = "Тревога, выгорание и поиск покоя",
            explanation = "Откровенный разговор о внутреннем давлении, бессоннице, сомнениях и желании обрести тишину.",
            pattern = Regex("""(?<![\p{L}\p{N}])(stress|anxious|anxiety|tired|insomnia|awake|drowning|pressure|silence|peace|breathe|тревог\p{L}*|устал\p{L}*|бессонниц\p{L}*|тишин\p{L}*|дыш\p{L}*|покой|сомнен\p{L}*)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        ),
        MotifRule(
            themeTitle = "Сила духа и самопринятие",
            explanation = "История преодоления: герой собирает себя заново, верит в свой путь и не сдаётся.",
            pattern = Regex("""(?<![\p{L}\p{N}])(rise|survive|believe|myself|stronger|shine|proud|warrior|hero|stand up|верить|сильн\p{L}*|геро\p{L}*|гордост\p{L}*|подним\p{L}*|не сда\p{L}*|побежд\p{L}*)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        )
    )

    private val POSITIVE_WORDS = Regex("""(?<![\p{L}\p{N}])(love|happy|light|sun|shine|good|smile|dance|free|dream|alive|win|bright|люб\p{L}*|счаст\p{L}*|свет\p{L}*|солнц\p{L}*|улыб\p{L}*|танц\p{L}*|свобод\p{L}*|мечт\p{L}*|радост\p{L}*|жив\p{L}*)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
    private val DARK_WORDS = Regex("""(?<![\p{L}\p{N}])(pain|cry|alone|dark|cold|broken|dead|die|hurt|tears|lost|empty|hell|bleed|sin|боль\p{L}*|слез\p{L}*|слёз\p{L}*|один\p{L}*|темн\p{L}*|холод\p{L}*|разбит\p{L}*|смерт\p{L}*|пуст\p{L}*|страх\p{L}*|груст\p{L}*)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)

    fun getTimeBasedDjPreset(hourOfDay: Int): AiMoodPreset = when (hourOfDay) {
        in 5..10 -> AiMoodPreset.MORNING_BOOST
        in 11..16 -> AiMoodPreset.FOCUS
        in 17..21 -> AiMoodPreset.ROAD_TRIP
        else -> AiMoodPreset.CHILL_NIGHT
    }

    fun buildDjCommentary(
        preset: AiMoodPreset,
        tasteDna: AiTasteDna,
        trackCount: Int
    ): String {
        val topArtistPart = tasteDna.topArtists.firstOrNull()?.let { " с акцентом на $it и похожих артистов" } ?: ""
        val topGenrePart = tasteDna.topGenres.firstOrNull()?.first?.let { " (с учётом твоего вкуса: $it)" } ?: ""
        return "ИИ-Диджей собрал «${preset.titleRu}» ($trackCount треков)$topArtistPart$topGenrePart — без заезженных повторов."
    }

    /**
     * Parses any free-form Russian / Kazakh / English message into a conversational or actionable [ParsedAiIntent].
     */
    fun parsePromptIntent(
        rawPrompt: String,
        currentTrack: Track?,
        context: AiConversationContext = AiConversationContext()
    ): ParsedAiIntent {
        val prompt = rawPrompt.trim()
        val lower = prompt.lowercase()
        val hasDiscussedSong = !context.discussedSongTitle.isNullOrBlank() || currentTrack != null

        // 0. Multi-line pasted lyrics detection (3+ lyrical lines pasted straight into chat!)
        val nonEmptyLines = prompt.lines().map { it.trim() }.filter { it.length >= 8 }
        if (nonEmptyLines.size >= 3) {
            val wantsTranslatePasted = lower.startsWith("перевед") || lower.startsWith("translate")
            val cleanedPasted = prompt
                .replace(Regex("""^(перевед[иь]|разбери|объясни|проанализируй|о ч[её]м)\s+(на\s+\S+\s+)?(этот\s+)?(текст|куплет|припев|песня|слова)?\s*[:\-]*\s*""", RegexOption.IGNORE_CASE), "")
                .trim()
            if (wantsTranslatePasted) {
                val targetCode = extractTargetLanguageCode(lower)
                return ParsedAiIntent(
                    intent = AiActionIntent.TranslateSong(
                        songQuery = null,
                        targetLangCode = targetCode,
                        pastedLyrics = cleanedPasted.ifBlank { prompt }
                    ),
                    assistantIntroReply = "Перевожу присланные строчки песни построчно…"
                )
            }
            return ParsedAiIntent(
                intent = AiActionIntent.AnalyzePastedLyrics(cleanedPasted.ifBlank { prompt }),
                assistantIntroReply = "Прочитал присланный текст — разбираю его смысл, образы и настроение:"
            )
        }

        // 1. Small talk / Greetings / Capabilities / Thanks (NEVER falsely build a playlist!)
        if (lower in setOf("привет", "привет!", "хай", "салем", "сәлем", "здравствуй", "здравствуйте", "hello", "hi", "ку", "йо", "добрый день", "добрый вечер", "доброе утро")) {
            val playingNote = currentTrack?.let { " Сейчас у тебя играет «${it.title}» (${it.artist}) — могу разобрать её текст или подобрать похожие." } ?: ""
            return ParsedAiIntent(
                intent = AiActionIntent.SmallTalk(
                    reply = "Привет! Я PulseWave AI — твой музыкальный чат-бот и ИИ-диджей.$playingNote\n\nСпроси меня о смысле любой песни, вставь строчку для поиска трека, попроси рассказать об артисте или собрать плейлист под настроение!",
                    followUps = buildList {
                        if (currentTrack != null) add("Разбери текущий трек")
                        add("Разбери текст Blinding Lights")
                        add("Покажи ДНК моего вкуса")
                        add("Фонк для тренировки в зале")
                    }
                ),
                assistantIntroReply = "Привет!"
            )
        }

        if (lower.contains("что ты умеешь") || lower.contains("кто ты") || lower == "помощь" || lower == "help" || lower.contains("как пользоват")) {
            return ParsedAiIntent(
                intent = AiActionIntent.SmallTalk(
                    reply = "Вот что я умею как полноценный музыкальный ИИ-бот:\n" +
                        "• Разбираю тексты ЛЮБЫХ песен: сюжет, смысл припева, метафоры с цитатами и эмоциональную дугу (напиши «Разбери текст Blinding Lights» или просто вставь строчки!)\n" +
                        "• Ищу песню по строчке из текста («Кто поёт I've been tryna call»)\n" +
                        "• Рассказываю про исполнителей и сравниваю их («Сравни The Weeknd и Travis Scott»)\n" +
                        "• Отвечаю на вопросы про жанры, BPM и музыкальную теорию\n" +
                        "• Собираю, включаю, сохраняю и скачиваю плейлисты, управляю плеером и таймером сна!",
                    followUps = listOf("Разбери текст Blinding Lights", "Расскажи про The Weeknd", "Чем отличается фонк от трэпа?", "Покажи ДНК моего вкуса")
                ),
                assistantIntroReply = "Рассказываю о своих возможностях!"
            )
        }

        if (lower in setOf("спасибо", "спс", "благодарю", "круто", "отлично", "класс", "молодец", "топ", "супер", "thanks", "thank you", "ок", "окей", "понял")) {
            return ParsedAiIntent(
                intent = AiActionIntent.SmallTalk(
                    reply = "Всегда рад помочь! Если захочешь разобрать ещё одну песню, узнать смысл припева или собрать свежий плейлист — просто напиши.",
                    followUps = listOf("Разбери текущий трек", "Похожее на текущий трек", "Ночная поездка на машине")
                ),
                assistantIntroReply = "Пожалуйста!"
            )
        }

        if (lower.contains("как дела") || lower.contains("как ты")) {
            return ParsedAiIntent(
                intent = AiActionIntent.SmallTalk(
                    reply = "Отлично, готов разбирать тексты песен и подбирать идеальную музыку! Какой трек обсудим или какое настроение сейчас включим?",
                    followUps = listOf("Разбери текущий трек", "Разбери текст Starboy", "Спокойный чилл")
                ),
                assistantIntroReply = "Всё отлично!"
            )
        }

        // 2. Find song by lyrics snippet ("Кто поёт ...", "Что за песня со словами ...")
        FIND_BY_LYRICS_REGEX.find(prompt)?.let { m ->
            val snippet = m.groupValues[1].trim()
            if (snippet.length >= 4) {
                return ParsedAiIntent(
                    intent = AiActionIntent.FindSongByLyrics(snippet),
                    assistantIntroReply = "Ищу песню по строчке «$snippet» в базе текстов…"
                )
            }
        }

        // 2.5. Song History & Creation Backstory ("История песни Blinding Lights", "В каком году вышла Last Christmas?", "Как создавалась Bohemian Rhapsody")
        if ((lower.contains("истори") || lower.contains("предыстори") || lower.contains("как создавал") ||
                lower.contains("как появил") || lower.contains("кто написал") || lower.contains("кто автор") ||
                lower.contains("кто сочинил") || lower.contains("в каком году выш") || lower.contains("когда выш") ||
                lower.contains("откуда появил")) &&
            !lower.contains("история прослуш") &&
            !lower.contains("очисти истор") &&
            !lower.contains("история хип") &&
            !lower.contains("история рок") &&
            !lower.contains("история музык")
        ) {
            val matchedTarget = SONG_HISTORY_REGEX.find(prompt)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val norm = matchedTarget.lowercase()
                .removePrefix("песни ").removePrefix("песню ").removePrefix("песня ")
                .removePrefix("трека ").removePrefix("трек ")
                .removePrefix("её ").removePrefix("ее ").removePrefix("этой ").removePrefix("этого ")
                .trim()
            val cleanedSongQuery = matchedTarget.takeUnless {
                norm.isBlank() || norm in GENERIC_CURRENT_TRACK_REFS || norm.startsWith("текущ") || norm.startsWith("эт")
            }
            return ParsedAiIntent(
                intent = AiActionIntent.ExplainSongHistory(songQuery = cleanedSongQuery),
                assistantIntroReply = cleanedSongQuery?.let {
                    "Изучаю реальную историю создания «$it»…"
                } ?: "Изучаю историю создания композиции…"
            )
        }

        // 2.6. Direct Phrase Translation ("Переведи фразу I miss you", "Переведи: You are my fire")
        val directPhrase = TRANSLATE_PHRASE_REGEX.find(prompt)?.groupValues?.getOrNull(1)?.trim()
            ?: TRANSLATE_COLON_REGEX.find(prompt)?.groupValues?.getOrNull(1)?.trim()
        if (!directPhrase.isNullOrBlank() && !lower.contains("плейлист") && !lower.contains("денег")) {
            val targetLangCode = extractTargetLanguageCode(lower)
            val cleanedPhrase = directPhrase
                .replace(Regex("""\s+на\s+(русский|английский|казахский|russian|english|kazakh)$""", RegexOption.IGNORE_CASE), "")
                .trim(' ', '«', '»', '"', '\'')
            if (cleanedPhrase.isNotBlank()) {
                return ParsedAiIntent(
                    intent = AiActionIntent.TranslateSong(
                        songQuery = null,
                        targetLangCode = targetLangCode,
                        pastedLyrics = cleanedPhrase
                    ),
                    assistantIntroReply = "Перевожу присланную фразу…"
                )
            }
        }

        // 2.7. Real Line-by-Line Song Translation ("Переведи песню Blinding Lights", "Переведи эту песню на русский / казахский / английский")
        if ((lower.contains("перевед") || lower.contains("перевод") || lower.startsWith("translate")) &&
            !lower.contains("плейлист") &&
            !lower.contains("денег")
        ) {
            val targetLangCode = extractTargetLanguageCode(lower)
            val rawTarget = TRANSLATE_SONG_REGEX.find(prompt)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                .replace(Regex("""\s+на\s+(русский|английский|казахский|russian|english|kazakh)$""", RegexOption.IGNORE_CASE), "")
                .trim(' ', '«', '»', '"', '\'', '?', '!')
            val normTarget = rawTarget.lowercase()
                .removePrefix("смысл ").removePrefix("текст ").removePrefix("песни ").removePrefix("песню ")
                .removePrefix("трека ").removePrefix("трек ").trim()
            val songQuery = rawTarget.takeUnless {
                normTarget.isBlank() || normTarget in GENERIC_CURRENT_TRACK_REFS || normTarget.startsWith("текущ") || normTarget.startsWith("эт")
            }
            return ParsedAiIntent(
                intent = AiActionIntent.TranslateSong(
                    songQuery = songQuery,
                    targetLangCode = targetLangCode
                ),
                assistantIntroReply = songQuery?.let {
                    "Загружаю текст «$it» и выполняю построчный перевод…"
                } ?: "Загружаю текст песни и выполняю построчный перевод…"
            )
        }

        // 3. Follow-up lyrics discussion aspects (chorus, metaphors, emotions, full text, structure)
        SHOW_NAMED_LYRICS_REGEX.find(prompt)?.let { m ->
            val rawTarget = m.groupValues[1].trim()
            val cleanedTarget = rawTarget.takeUnless { it.lowercase() in GENERIC_CURRENT_TRACK_REFS }
            return ParsedAiIntent(
                intent = AiActionIntent.DiscussLyricsAspect(LyricsFollowUpAspect.FULL_TEXT, cleanedTarget),
                assistantIntroReply = "Загружаю текст песни…"
            )
        }

        if (lower.contains("полный текст") || lower == "покажи текст" || lower == "скинь текст" || lower == "текст песни") {
            return ParsedAiIntent(
                intent = AiActionIntent.DiscussLyricsAspect(LyricsFollowUpAspect.FULL_TEXT),
                assistantIntroReply = "Показываю полный текст песни:"
            )
        }

        if ((lower.contains("припев") || lower.contains("хук") || lower.contains("chorus")) && hasDiscussedSong && !lower.contains("что такое")) {
            return ParsedAiIntent(
                intent = AiActionIntent.DiscussLyricsAspect(LyricsFollowUpAspect.CHORUS),
                assistantIntroReply = "Разбираю припев и его главный посыл:"
            )
        }

        if ((lower.contains("метафор") || lower.contains("образ") || lower.contains("символ") || lower.contains("подтекст") || lower.contains("скрытый смысл")) && hasDiscussedSong) {
            return ParsedAiIntent(
                intent = AiActionIntent.DiscussLyricsAspect(LyricsFollowUpAspect.METAPHORS),
                assistantIntroReply = "Разбираю ключевые образы и метафоры в тексте:"
            )
        }

        if ((lower.contains("эмоц") || lower.contains("настроение текст") || lower.contains("атмосфер") && lower.contains("песн")) && hasDiscussedSong && !lower.contains("плейлист")) {
            return ParsedAiIntent(
                intent = AiActionIntent.DiscussLyricsAspect(LyricsFollowUpAspect.EMOTIONS),
                assistantIntroReply = "Анализирую эмоциональную дугу композиции:"
            )
        }

        if ((lower.contains("структур") || lower.contains("сколько куплет") || lower.contains("рифм") || lower.contains("язык текст")) && hasDiscussedSong && !lower.contains("как устроен")) {
            return ParsedAiIntent(
                intent = AiActionIntent.DiscussLyricsAspect(LyricsFollowUpAspect.STRUCTURE),
                assistantIntroReply = "Разбираю структуру и лексику текста:"
            )
        }

        // 4. Deep song lyrics breakdown: named song OR current track!
        ANALYZE_NAMED_SONG_REGEX.find(prompt)?.let { m ->
            val rawTarget = m.groupValues[1].trim()
            val normalizedTarget = rawTarget.lowercase()
                .removePrefix("песни ")
                .removePrefix("песню ")
                .removePrefix("трека ")
                .removePrefix("трек ")
                .trim()
            val isTasteRequest = normalizedTarget.contains("мой вкус") || normalizedTarget.contains("моего вкуса") || normalizedTarget.contains("мои треки")
            if (!isTasteRequest) {
                return if (normalizedTarget in GENERIC_CURRENT_TRACK_REFS || normalizedTarget.startsWith("текущ") || normalizedTarget.startsWith("эт")) {
                    ParsedAiIntent(
                        intent = AiActionIntent.AnalyzeCurrentTrack,
                        assistantIntroReply = currentTrack?.let {
                            "Разбираю композицию «${it.title}» (${it.artist}) и её текст…"
                        } ?: "Сейчас ни один трек не играет — напиши название любой песни (например, «Разбери текст Blinding Lights»), и я сделаю полный разбор!"
                    )
                } else {
                    ParsedAiIntent(
                        intent = AiActionIntent.AnalyzeSongByQuery(rawTarget),
                        assistantIntroReply = "Ищу «$rawTarget» и загружаю текст для подробного разбора…"
                    )
                }
            }
        }

        // Fallback check for explicit current track analysis keywords
        if (lower.contains("разбер") || lower.contains("о чём песн") || lower.contains("о чем песн") ||
            lower.contains("смысл песн") || lower.contains("анализ трек") || lower.contains("анализ песн") ||
            lower.contains("расскажи о трек") || lower.contains("расскажи о песн")
        ) {
            return ParsedAiIntent(
                intent = AiActionIntent.AnalyzeCurrentTrack,
                assistantIntroReply = currentTrack?.let {
                    "Разбираю композицию «${it.title}» (${it.artist}) и её текст…"
                } ?: "Сейчас трек не выбран — просто напиши название песни, например: «Разбери текст Blinding Lights»!"
            )
        }

        // 5. Artist comparison ("Сравни The Weeknd и Travis Scott")
        COMPARE_ARTISTS_REGEX.find(prompt)?.let { m ->
            val a1 = m.groupValues[1].trim()
            val a2 = m.groupValues[2].trim()
            val looksLikeGenreCompare = matchMusicKnowledge(lower) != null
            if (!looksLikeGenreCompare && a1.length >= 2 && a2.length >= 2) {
                return ParsedAiIntent(
                    intent = AiActionIntent.CompareArtists(a1, a2),
                    assistantIntroReply = "Сравниваю стиль, энергию и популярные треки $a1 и $a2…"
                )
            }
        }

        // 6. Music Encyclopedia & Genre Knowledge Q&A ("Чем отличается фонк от трэпа?", "Что такое BPM?")
        matchMusicKnowledge(lower)?.let { knowledge ->
            return ParsedAiIntent(
                intent = knowledge,
                assistantIntroReply = knowledge.answer
            )
        }

        // 7. Artist info ("Расскажи про The Weeknd", "Кто такой Скриптонит?")
        ARTIST_INFO_REGEX.find(prompt)?.let { m ->
            val artistQuery = m.groupValues[1].trim()
            val notCurrentTrack = !artistQuery.lowercase().startsWith("текущ") &&
                !artistQuery.lowercase().startsWith("эт") &&
                !artistQuery.lowercase().contains("себ") &&
                artistQuery.length >= 2
            if (notCurrentTrack) {
                return ParsedAiIntent(
                    intent = AiActionIntent.ArtistInfo(artistQuery),
                    assistantIntroReply = "Собираю досье и главные хиты исполнителя «$artistQuery»…"
                )
            }
        }

        // 8. Sleep timer extraction (standalone OR combined with music playback)
        val wantsSleepTimer = lower.contains("таймер") ||
            lower.contains("выключ") ||
            lower.contains("останови через") ||
            lower.contains("sleep timer")
        val wantsEndOfTrack = wantsSleepTimer && (lower.contains("конц") || lower.contains("после трек") || lower.contains("после песн"))
        val extractedSleepMinutes: Int? = if (wantsSleepTimer && !wantsEndOfTrack) {
            val minMatch = SLEEP_MINUTES_REGEX.find(lower)?.groupValues?.get(1)?.toIntOrNull()
            val hourMatch = SLEEP_HOURS_REGEX.find(lower)?.groupValues?.get(1)?.toIntOrNull()?.times(60)
            (minMatch ?: hourMatch ?: 20).coerceIn(1, 240)
        } else {
            null
        }

        val asksForMusicToo = lower.contains("включи") ||
            lower.contains("плейлист") ||
            lower.contains("подбор") ||
            lower.contains("музык") ||
            (lower.contains("трек") && !wantsEndOfTrack) ||
            AiMoodPreset.entries.any { preset -> preset.keywords.any { kw -> lower.contains(kw) } }

        if (wantsSleepTimer && !asksForMusicToo) {
            return if (wantsEndOfTrack) {
                ParsedAiIntent(
                    intent = AiActionIntent.SetSleepTimer(endOfTrack = true),
                    assistantIntroReply = "Ставлю таймер сна до конца текущего трека — воспроизведение остановится автоматически."
                )
            } else {
                val mins = extractedSleepMinutes ?: 20
                ParsedAiIntent(
                    intent = AiActionIntent.SetSleepTimer(minutes = mins),
                    assistantIntroReply = "Готово! Запускаю таймер сна на $mins мин."
                )
            }
        }

        // 9. Direct playback commands
        if (lower in setOf("пауза", "стоп", "останови", "pause", "stop") ||
            (lower.contains("пауз") && lower.length <= 28)
        ) {
            return ParsedAiIntent(
                intent = AiActionIntent.ControlPlayback(AiPlaybackCommand.PAUSE),
                assistantIntroReply = "Ставлю воспроизведение на паузу."
            )
        }
        if (lower in setOf("продолжи", "играй", "включи обратно", "resume", "play") ||
            (lower.contains("продолж") && lower.length <= 28)
        ) {
            return ParsedAiIntent(
                intent = AiActionIntent.ControlPlayback(AiPlaybackCommand.PLAY),
                assistantIntroReply = "Продолжаю воспроизведение!"
            )
        }
        if ((lower.contains("следующ") || lower.contains("пропусти") || lower.contains("скип") || lower == "next") &&
            !lower.contains("очеред")
        ) {
            return ParsedAiIntent(
                intent = AiActionIntent.ControlPlayback(AiPlaybackCommand.NEXT),
                assistantIntroReply = "Переключаю на следующий трек."
            )
        }
        if (lower.contains("предыдущ") || lower == "previous" || lower == "prev") {
            return ParsedAiIntent(
                intent = AiActionIntent.ControlPlayback(AiPlaybackCommand.PREVIOUS),
                assistantIntroReply = "Возвращаюсь к предыдущему треку."
            )
        }

        // 10. Taste DNA / Statistics analysis
        if (lower.contains("мой вкус") ||
            lower.contains("моего вкуса") ||
            lower.contains("днк") ||
            lower.contains("статистик") ||
            lower.contains("что я слушаю") ||
            lower.contains("анализ вкуса") ||
            lower.contains("taste")
        ) {
            return ParsedAiIntent(
                intent = AiActionIntent.ShowTasteDna,
                assistantIntroReply = "Проанализировал твою историю, лайки и подписки — вот музыкальное ДНК твоего вкуса:"
            )
        }

        // 11. Download favorites
        if (lower.contains("скачай") && (lower.contains("любим") || lower.contains("избран"))) {
            val count = COUNT_REGEX.find(lower)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 25) ?: 10
            return ParsedAiIntent(
                intent = AiActionIntent.DownloadFavorites(maxTracks = count),
                assistantIntroReply = "Запускаю скачивание любимых треков (до $count шт.) для офлайн-прослушивания!"
            )
        }

        // 12. Play / shuffle favorites
        if ((lower.contains("любим") || lower.contains("избран")) &&
            (lower.contains("включи") || lower.contains("перемеш") || lower.contains("играй") || lower.contains("постав"))
        ) {
            val shuffle = lower.contains("перемеш") || lower.contains("случайн") || lower.contains("shuffle")
            return ParsedAiIntent(
                intent = AiActionIntent.PlayFavorites(shuffle = shuffle),
                assistantIntroReply = if (shuffle) {
                    "Включаю твои любимые треки в случайном порядке!"
                } else {
                    "Запускаю плейлист «Любимые треки»!"
                }
            )
        }

        // 13. Similar / Radio based on named song/artist OR current/discussed track
        if (lower.contains("похож") ||
            lower.contains("радио по трек") ||
            lower.contains("как этот трек") ||
            lower.contains("как эта песня") ||
            lower.contains("в таком же стиле") ||
            lower.contains("еще таких") ||
            lower.contains("ещё таких") ||
            lower.contains("similar")
        ) {
            val autoPlay = lower.contains("включи") || lower.contains("запусти")
            val rawNamed = SIMILAR_TO_NAMED_REGEX.find(prompt)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                .replace(Regex("""^(песню|песни|трек|трека|исполнителя|артиста)\s+""", RegexOption.IGNORE_CASE), "")
                .trim()
            val normNamed = rawNamed.lowercase()
            val queryOverride = rawNamed.takeUnless {
                normNamed.isBlank() || normNamed in GENERIC_CURRENT_TRACK_REFS || normNamed.startsWith("текущ") || normNamed.startsWith("эт")
            }
            val anchor = context.discussedTrack ?: currentTrack
            val label = queryOverride?.let { "«$it»" }
                ?: anchor?.let { "«${it.title}» — ${it.artist}" }
                ?: "твои любимые треки"
            return ParsedAiIntent(
                intent = AiActionIntent.SimilarToCurrentTrack(autoPlay = autoPlay, queryOverride = queryOverride),
                assistantIntroReply = "Собираю ИИ-радио с треками, похожими на $label:"
            )
        }

        // 13.5. Direct specific song playback ("Включи песню Last Christmas", "Поставь трек Blinding Lights")
        PLAY_SPECIFIC_SONG_REGEX.find(prompt)?.let { m ->
            val songQuery = m.groupValues[1].trim()
            val lowerSong = songQuery.lowercase()
            val isGenericVibe = lowerSong.contains("любим") || lowerSong.contains("случайн") ||
                lowerSong.contains("для ") || lowerSong.contains("под ") ||
                AiMoodPreset.entries.any { p -> p.keywords.any { kw -> lowerSong.contains(kw) } } ||
                REGIONAL_AND_GENRE_HINTS.any { (keys, _, _) -> keys.any { kw -> lowerSong.contains(kw) } }
            if (songQuery.length >= 2 && !isGenericVibe && lowerSong !in GENERIC_CURRENT_TRACK_REFS) {
                return ParsedAiIntent(
                    intent = AiActionIntent.PlaySpecificSong(songQuery),
                    assistantIntroReply = "Ищу и включаю «$songQuery»…"
                )
            }
        }

        // 14. Detect matched Mood Preset & Regional/Genre hints
        val matchedPreset = AiMoodPreset.entries.firstOrNull { preset ->
            preset.keywords.any { kw -> lower.contains(kw) }
        }
        val matchedGenres = REGIONAL_AND_GENRE_HINTS.filter { (keys, _, _) ->
            keys.any { kw -> lower.contains(kw) }
        }

        val explicitlyAsksForMusicOrPlaylist = lower.contains("плейлист") ||
            lower.contains("подбор") ||
            lower.contains("включи") ||
            lower.contains("поставь") ||
            lower.contains("собери") ||
            lower.contains("сделай") ||
            lower.contains("посоветуй") ||
            lower.contains("послушать") ||
            lower.contains("в очередь") ||
            lower.contains("музык") ||
            lower.contains("трек") ||
            lower.contains("песн") ||
            matchedPreset != null ||
            matchedGenres.isNotEmpty()

        // If it's a general question (starts with почему/зачем/как/какой/etc.) without requesting a playlist -> GeneralMusicChat!
        val looksLikeOpenQuestion = (lower.endsWith("?") ||
            lower.startsWith("почему ") ||
            lower.startsWith("зачем ") ||
            lower.startsWith("как ") ||
            lower.startsWith("что ") ||
            lower.startsWith("можно ли ")) && !explicitlyAsksForMusicOrPlaylist

        if (looksLikeOpenQuestion || !explicitlyAsksForMusicOrPlaylist) {
            return ParsedAiIntent(
                intent = AiActionIntent.GeneralMusicChat(prompt),
                assistantIntroReply = "Думаю над твоим вопросом…"
            )
        }

        val meaningfulTokens = prompt
            .replace(Regex("""[^\p{L}\p{N}\s\-&]"""), " ")
            .split(Regex("""\s+"""))
            .map { it.trim() }
            .filter { it.length >= 2 && it.lowercase() !in FILLER_TOKENS }
            .filterNot { token ->
                val tl = token.lowercase()
                tl == "мин" || tl == "минут" || tl == "таймер" || tl == "сна" || tl.all { it.isDigit() }
            }

        val queries = linkedSetOf<String>()
        matchedGenres.forEach { (_, spotifyQuery, _) -> queries.add(spotifyQuery) }
        if (matchedPreset != null) {
            matchedPreset.spotifyQueries.forEach { queries.add(it) }
        }
        val customCleanQuery = meaningfulTokens.take(5).joinToString(" ").trim()
        if (customCleanQuery.length >= 2 && (matchedPreset == null || matchedGenres.isEmpty())) {
            queries.add(customCleanQuery)
        }
        if (queries.isEmpty()) {
            queries.add("top global hits 2026")
            queries.add("popular chill hip hop pop")
        }

        val targetMood = matchedPreset?.targetMood ?: when {
            matchedGenres.any { it.second.contains("phonk") || it.second.contains("rock") } -> MusicMood.WORKOUT
            matchedGenres.any { it.second.contains("jazz") || it.second.contains("classical") } -> MusicMood.CHILL
            else -> MusicMood.ENERGETIC
        }
        val targetEnergy = matchedPreset?.targetEnergy ?: when (targetMood) {
            MusicMood.WORKOUT -> 0.88f
            MusicMood.CHILL, MusicMood.FOCUS, MusicMood.SAD -> 0.36f
            else -> 0.68f
        }
        val targetTempo = matchedPreset?.targetTempoBpm ?: when (targetMood) {
            MusicMood.WORKOUT -> 132f
            MusicMood.CHILL, MusicMood.FOCUS, MusicMood.SAD -> 90f
            else -> 116f
        }

        // 15. Add-to-queue command
        if (lower.contains("в очередь") || lower.contains("добавь в очередь") || lower.contains("поставь следующ")) {
            val vibeLabel = matchedGenres.firstOrNull()?.third?.first
                ?: matchedPreset?.titleRu
                ?: customCleanQuery.ifBlank { "под твой запрос" }
            return ParsedAiIntent(
                intent = AiActionIntent.AddVibeToQueue(
                    vibeLabel = vibeLabel,
                    spotifyQueries = queries.take(2),
                    targetMood = targetMood,
                    keywords = meaningfulTokens.map { it.lowercase() }
                ),
                assistantIntroReply = "Подбираю треки ($vibeLabel) и добавляю их в очередь воспроизведения…"
            )
        }

        // 16. Full AI Playlist Generation
        val autoPlay = lower.contains("включи") || lower.contains("запусти") || lower.contains("поставь")
        val downloadAfter = lower.contains("скачай")
        val primaryGenreTitle = matchedGenres.firstOrNull()?.third?.first
        val primaryAccent = matchedGenres.firstOrNull()?.third?.second
            ?: matchedPreset?.accentColorHex
            ?: 0xFF1ED760L

        val playlistTitle = when {
            matchedPreset != null && primaryGenreTitle != null -> "${matchedPreset.shortChip}: $primaryGenreTitle"
            matchedPreset != null -> matchedPreset.titleRu
            primaryGenreTitle != null -> "ИИ-микс: $primaryGenreTitle"
            customCleanQuery.isNotBlank() -> "ИИ-плейлист: ${customCleanQuery.replaceFirstChar { it.uppercase() }}"
            else -> "Персональный ИИ-микс"
        }

        val description = buildString {
            append("Собрано PulseWave AI по запросу «${prompt.take(64)}»")
            if (extractedSleepMinutes != null) {
                append(" • таймер сна $extractedSleepMinutes мин")
            }
        }

        val intro = buildString {
            append("Собрал для тебя подборку «$playlistTitle»")
            if (extractedSleepMinutes != null) {
                append(" и поставил таймер сна на $extractedSleepMinutes мин")
            }
            if (downloadAfter) {
                append(" + запускаю загрузку для офлайна")
            }
            append(".")
        }

        return ParsedAiIntent(
            intent = AiActionIntent.BuildPlaylist(
                title = playlistTitle,
                description = description,
                spotifyQueries = queries.take(3),
                targetMood = targetMood,
                targetEnergy = targetEnergy,
                targetTempoBpm = targetTempo,
                accentColorHex = primaryAccent,
                keywords = (meaningfulTokens.map { it.lowercase() } + (matchedPreset?.keywords.orEmpty())).distinct(),
                autoPlay = autoPlay,
                sleepTimerMinutes = extractedSleepMinutes,
                downloadAfter = downloadAfter
            ),
            assistantIntroReply = intro
        )
    }

    /**
     * Built-in music encyclopedia for common genre, music theory, and production questions.
     */
    private fun matchMusicKnowledge(lower: String): AiActionIntent.MusicKnowledge? {
        val isFactRequest = lower.contains("интересный факт") || lower.contains("факт о музык") || lower.contains("музыкальный факт")
        if (isFactRequest) {
            val facts = listOf(
                "Интересный музыкальный факт: сердце человека действительно подстраивается под темп (BPM) и ритм музыки, которую он слушает в наушниках — именно поэтому треки 130–160 BPM повышают выносливость на тренировках, а спокойное пианино ~65 BPM помогает расслабиться!",
                "Интересный факт: легендарный саундтрек Minecraft (C418 — Sweden, Wet Hands, Mice on Venus) написан с нарочито длинными паузами тишины, чтобы мозг игрока сам «дорисовывал» атмосферу мира — поэтому эта музыка почти никогда не надоедает.",
                "Интересный факт: «эффект ушного червя» (когда песня крутится в голове по кругу) чаще всего вызывают треки с простым повторяющимся интервалом в припеве и неожиданным скачком мелодии. Лучший способ «выключить» его — дослушать песню целиком до конца!",
                "Интересный факт: драм-машина Roland TR-808 в 1980 году считалась коммерческим провалом, потому что её ударные звучали слишком «синтетически» — а спустя годы именно её саб-бас стал фундаментом всего современного хип-хопа, трэпа и фонка."
            )
            val chosen = facts[(System.currentTimeMillis() / 1000L % facts.size).toInt().coerceIn(0, facts.lastIndex)]
            return AiActionIntent.MusicKnowledge(
                topicKey = "music_fact",
                answer = chosen,
                followUps = listOf("Расскажи ещё факт о музыке", "Что такое 808 бас?", "История песни Bohemian Rhapsody")
            )
        }

        val isQuestion = lower.contains("что такое") || lower.contains("чем отличается") ||
            lower.contains("как устроен") || lower.contains("как работает") || lower.contains("объясни что") ||
            lower.contains("в чем разница") || lower.contains("в чём разница") || lower.contains("что значит") ||
            lower.contains("почему заеда") || lower.contains("почему песня застре") || lower.contains("c418") ||
            (lower.contains("майнкрафт") && (lower.contains("музык") || lower.contains("саундтрек") || lower.contains("ost")))
        if (!isQuestion) return null

        return when {
            lower.contains("c418") || (lower.contains("майнкрафт") && (lower.contains("музык") || lower.contains("саундтрек") || lower.contains("ost"))) -> AiActionIntent.MusicKnowledge(
                topicKey = "minecraft_ost",
                answer = "Саундтрек Minecraft (композитор Даниэль Розенфельд — C418, позже Lena Raine и Kumi Tanioka) стал культовым благодаря минимализму:\n" +
                    "• Главная основа — мягкое войлочное фортепиано (felt piano), тёплые аналоговые пэды и длинная реверберация.\n" +
                    "• Знаковые треки: «Sweden», «Wet Hands», «Subwoofer Lullaby», «Mice on Venus» и «Pigstep».\n" +
                    "• Кстати, в PulseWave встроена собственная спокойная пиксельная фоновая музыка — её можно включить или выключить кнопкой ноты ♪ на Главной!",
                followUps = listOf("Спокойный чилл", "Для учёбы и фокуса", "Что такое реверберация?")
            )
            lower.contains("автотюн") || lower.contains("autotune") || lower.contains("auto-tune") -> AiActionIntent.MusicKnowledge(
                topicKey = "autotune",
                answer = "Автотюн (Auto-Tune) — аудиопроцессор коррекции высоты тона голоса:\n" +
                    "• При мягких настройках он незаметно выравнивает фальшивые ноты в студии.\n" +
                    "• При максимальной скорости срабатывания (Retune Speed = 0) голос мгновенно «перепрыгивает» между нотами, создавая фирменный электронный эффект, который популяризировали Cher, T-Pain, Kanye West и Travis Scott.",
                followUps = listOf("Что такое 808 бас?", "Расскажи про Travis Scott", "Что такое сэмпл и мастеринг?")
            )
            lower.contains("808") || lower.contains("саб-бас") || lower.contains("саббас") || lower.contains("sub bass") -> AiActionIntent.MusicKnowledge(
                topicKey = "bass_808",
                answer = "808-й бас — легендарный низкочастотный удар (30–80 Гц), родом из драм-машины Roland TR-808 (1980).\n" +
                    "В современном трэпе, дрилле и фонке его растягивают, перегружают сатурацией (distortion) и играют им как полноценной мелодией с плавными слайдами (glide) — именно он создаёт то самое «качающее» давление в наушниках и сабвуфере.",
                followUps = listOf("Чем отличается фонк от трэпа?", "Фонк для тренировки в зале", "Что такое дрилл?")
            )
            lower.contains("синтвейв") || lower.contains("synthwave") || lower.contains("ретровейв") -> AiActionIntent.MusicKnowledge(
                topicKey = "synthwave",
                answer = "Синтвейв (Synthwave / Retrowave) — электронный жанр, вдохновлённый саундтреками фильмов, неоновой эстетикой и синтезаторами 1980-х.\n" +
                    "Характерные черты: пульсирующая басовая линия, винтажные аналоговые синты, мощный реверберированный малый барабан (gated reverb) и атмосфера ночной трассы — как в «Blinding Lights» или «Kavinsky — Nightcall».",
                followUps = listOf("Ночная поездка на машине", "История песни Blinding Lights", "Разбери текст Blinding Lights")
            )
            lower.contains("дрилл") || lower.contains("drill") -> AiActionIntent.MusicKnowledge(
                topicKey = "drill",
                answer = "Дрилл (Drill) — мрачный и динамичный поджанр хип-хопа (родился в Чикаго, а затем эволюционировал в UK Drill и NY Drill).\n" +
                    "Отличается темпом ~140 BPM, рваным рисунком хай-хэтов, «скользящими» 808-ми слайдами, напряжёнными пианино/скрипками и жёсткой ритмичной читкой.",
                followUps = listOf("Чем отличается фонк от трэпа?", "Собери хип-хоп плейлист", "Что такое 808 бас?")
            )
            lower.contains("гиперпоп") || lower.contains("hyperpop") -> AiActionIntent.MusicKnowledge(
                topicKey = "hyperpop",
                answer = "Гиперпоп (Hyperpop) — экспериментальный стиль на стыке поп-музыки, электроники и трэпа с нарочито преувеличенными приёмами: экстремальный автотюн, ускоренный высокий вокал (pitch-shift), перегруженный бас, глитч-эффекты и ультра-цепкие припевы.",
                followUps = listOf("Что такое автотюн?", "Новые открытия", "Собери электронный плейлист")
            )
            lower.contains("реверб") || lower.contains("reverb") || lower.contains("дилей") || lower.contains("delay") || lower.contains("эхо") -> AiActionIntent.MusicKnowledge(
                topicKey = "reverb_delay",
                answer = "Реверберация и дилей создают «пространство» в треке:\n" +
                    "• Реверберация (Reverb) — слитные отражения звука от стен (эффект комнаты, зала или пещеры, как в Slowed + Reverb версиях).\n" +
                    "• Дилей (Delay) — отчётливое ритмичное повторение фразы или ноты (эхо), синхронизированное с BPM песни.",
                followUps = listOf("Что такое BPM?", "Что такое мастеринг?", "Спокойный чилл")
            )
            lower.contains("тональност") || lower.contains("мажор") || lower.contains("минор") || lower.contains("аккорд") -> AiActionIntent.MusicKnowledge(
                topicKey = "harmony",
                answer = "Основа настроения песни — лад и аккорды:\n" +
                    "• Мажор звучит светло, открыто и радостно (классика поп-хитов и утренних треков).\n" +
                    "• Минор даёт глубину, драму, грусть или мрачный драйв (большинство хип-хоп, фонк и лирических хитов).\n" +
                    "• Смена аккордов в припеве создаёт эмоциональный «взлёт» или напряжение, которое хочется переслушивать.",
                followUps = listOf("Разбери текущий трек", "Как устроена структура песни?", "Что такое BPM?")
            )
            lower.contains("заеда") || lower.contains("застре") || lower.contains("ушной черв") -> AiActionIntent.MusicKnowledge(
                topicKey = "earworm",
                answer = "Песня «заедает» в голове (эффект ушного червя) из-за незавершённой петли памяти (эффект Зейгарник): мозг цепляется за короткий повторяющийся хук с простым ритмом и пытается «допеть» его. Помогает прослушать трек целиком от начала до конца или переключиться на инструментальный Lo-Fi!",
                followUps = listOf("Для учёбы и фокуса", "Расскажи интересный факт о музыке")
            )
            lower.contains("фонк") && (lower.contains("трэп") || lower.contains("рэп") || lower.contains("бразил")) -> AiActionIntent.MusicKnowledge(
                topicKey = "phonk_vs_trap",
                answer = "Фонк и трэп выросли из южного хип-хопа, но звучат по-разному:\n" +
                    "• Трэп — это 808-й бас, быстрые хай-хэты и вокал/рэп в центре внимания (темп 130–150 BPM).\n" +
                    "• Дрифт-фонк строится вокруг металлических ковбеллов (cowbell), искажённого баса и заниженных вокальных сэмплов из мемфис-рэпа 90-х.\n" +
                    "• Бразильский фонк добавляет мощный бит бразильского фанка (funk carioca) с агрессивными перкуссионными пробивками — идеально для зала!",
                followUps = listOf("Фонк для тренировки в зале", "Собери трэп-плейлист", "Что такое BPM?")
            )
            lower.contains("фонк") -> AiActionIntent.MusicKnowledge(
                topicKey = "phonk",
                answer = "Фонк (Phonk) — поджанр хип-хопа и электронной музыки с мрачным грувом, перегруженным 808-м басом, характерным звуком ковбелла и вокальными вставками из кассетного мемфис-рэпа. Самые популярные ветки — drift phonk и бразильский фонк.",
                followUps = listOf("Фонк для тренировки в зале", "Чем отличается фонк от трэпа?")
            )
            lower.contains("lo-fi") || lower.contains("lofi") || lower.contains("лоуфай") || lower.contains("лоу-фай") -> AiActionIntent.MusicKnowledge(
                topicKey = "lofi",
                answer = "Lo-Fi (от low fidelity — «низкое качество») — это уютное тёплое звучание с мягкими джазовыми аккордами, неспешным хип-хоп битом (70–90 BPM) и лёгким потрескиванием винила. Мозг меньше отвлекается на такой фон, поэтому Lo-Fi идеально подходит для учёбы, программирования и чтения.",
                followUps = listOf("Для учёбы и фокуса", "Спокойный чилл + таймер 20 мин")
            )
            lower.contains("q-pop") || lower.contains("qpop") -> AiActionIntent.MusicKnowledge(
                topicKey = "qpop",
                answer = "Q-pop (Qazaq pop) — современная казахстанская поп-музыка, соединяющая мировые поп-, хип-хоп- и R&B-тренды с казахским языком, мелодикой и яркой визуальной культурой. Жанр получил мощный толчок в середине 2010-х и стал визитной карточкой новой сцены Казахстана.",
                followUps = listOf("Казахский вайб на вечер", "Расскажи про Ninety One")
            )
            lower.contains("bpm") || lower.contains("темп") -> AiActionIntent.MusicKnowledge(
                topicKey = "bpm",
                answer = "BPM (Beats Per Minute) — количество ударов в минуту, определяющее скорость и энергетику трека:\n" +
                    "• 65–90 BPM — лирика, баллады, Lo-Fi и спокойный чилл.\n" +
                    "• 95–118 BPM — поп, R&B, хип-хоп и музыка для прогулок.\n" +
                    "• 120–132 BPM — хаус, танцевальные хиты и вечеринка.\n" +
                    "• 135–165+ BPM — фонк, трэп, драм-н-бэйс и тренировки!",
                followUps = listOf("Покажи ДНК моего вкуса", "Фонк для тренировки в зале", "Ночной чилл")
            )
            lower.contains("структур") || lower.contains("припев") || lower.contains("бридж") || lower.contains("куплет") || lower.contains("хук") -> AiActionIntent.MusicKnowledge(
                topicKey = "song_structure",
                answer = "Классическая структура современной песни:\n" +
                    "• Интро — задаёт атмосферу и инструмент.\n" +
                    "• Куплет (Verse) — рассказывает историю и детали.\n" +
                    "• Пре-припев — поднимает напряжение перед кульминацией.\n" +
                    "• Припев (Chorus / Hook) — главная эмоциональная идея и самая запоминающаяся мелодия.\n" +
                    "• Бридж (Bridge) — неожиданный поворот гармонии перед финальным припевом.\n" +
                    "• Аутро — мягкое завершение композиции.",
                followUps = listOf("Разбери текущий трек", "Разбери текст Blinding Lights")
            )
            lower.contains("сэмпл") || lower.contains("sample") || lower.contains("мастеринг") || lower.contains("ремикс") -> AiActionIntent.MusicKnowledge(
                topicKey = "production",
                answer = "Коротко о студийных терминах:\n" +
                    "• Сэмпл — фрагмент чужой или заранее записанной дорожки (вокал, мелодия, ударные), встроенный в новый бит.\n" +
                    "• Ремикс — новая аранжировка существующего трека с другим ритмом, темпом или стилем.\n" +
                    "• Мастеринг — финальная полировка громкости, частот и баланса, чтобы песня одинаково мощно звучала и в наушниках, и в машине.",
                followUps = listOf("Разбери текущий трек", "Новые открытия")
            )
            else -> null
        }
    }

    /**
     * Deep structured literary & emotional analysis of real song lyrics (or honest audio breakdown if unavailable).
     */
    fun deepAnalyzeLyrics(
        songTitle: String,
        artistName: String,
        rawLyrics: String?,
        track: Track? = null
    ): DeepLyricsBreakdown {
        val parsed = LrcParser.parse(rawLyrics)
        val cleanLines = parsed.plainLines
            .map { it.trim() }
            .filter { it.length >= 2 && !it.startsWith("[") }

        val fullCleanLyrics = cleanLines.joinToString("\n").takeIf { it.isNotBlank() }

        if (cleanLines.isEmpty()) {
            val energyPct = ((track?.energy ?: 0.58f) * 100f).roundToInt()
            val bpm = (track?.tempoBpm ?: 112f).roundToInt()
            return DeepLyricsBreakdown(
                songTitle = songTitle,
                artistName = artistName,
                track = track,
                languageLabel = "Без текста в базе",
                coreMeaning = "Точный текст для «$songTitle» ($artistName) пока отсутствует в открытой базе LRCLIB. По музыкальному профилю это трек с энергией $energyPct% и темпом ~$bpm BPM — ты можешь вставить строчки песни прямо в этот чат, и я разберу их построчно!",
                emotionalArc = if (energyPct >= 72) {
                    "Высокая плотность звучания и драйвовый ритм держат напряжение на протяжении всей композиции."
                } else {
                    "Спокойная, атмосферная подача с акцентом на настроение и тембр."
                },
                vibeTags = buildList {
                    track?.mood?.labelRu?.let { add(it) }
                    track?.genre?.takeIf { it.isNotBlank() && it != "Spotify" && it != "Unknown" }?.let { add(it) }
                    add("$bpm BPM")
                    add("Энергия $energyPct%")
                }.take(4),
                hasRealLyrics = false
            )
        }

        val fullText = cleanLines.joinToString(" ")
        val languageLabel = detectLyricsLanguage(fullText)

        // Extract repeating Chorus lines (lines appearing 2+ times, preserving first-seen order)
        val lineFreq = cleanLines
            .filter { it.length >= 10 }
            .groupingBy { it.lowercase() }
            .eachCount()

        val repeatedLines = cleanLines
            .filter { it.length >= 10 && (lineFreq[it.lowercase()] ?: 0) >= 2 }
            .distinctBy { it.lowercase() }
            .take(4)

        val chorusLines = repeatedLines.ifEmpty {
            val midStart = (cleanLines.size / 3).coerceAtLeast(0)
            cleanLines.drop(midStart).filter { it.length >= 10 }.take(3)
        }

        // Extract rich thematic motifs WITH real quoted lines from the song, ranked by frequency!
        val scoredMotifs = mutableListOf<Pair<Int, LyricsMotifQuote>>()
        for (rule in LYRICS_MOTIF_RULES) {
            val matchingLines = cleanLines.filter { rule.pattern.containsMatchIn(it) }
            if (matchingLines.isNotEmpty()) {
                val totalHits = matchingLines.sumOf { line -> rule.pattern.findAll(line).count() }
                val bestQuote = matchingLines.maxByOrNull { it.length.coerceAtMost(84) }
                scoredMotifs.add(
                    totalHits to LyricsMotifQuote(
                        themeTitle = rule.themeTitle,
                        explanation = rule.explanation,
                        quotedLine = bestQuote
                    )
                )
            }
        }
        val topMotifs = scoredMotifs
            .sortedByDescending { it.first }
            .map { it.second }
            .take(4)

        // Emotional arc across 3 thirds of the song
        val third = (cleanLines.size / 3).coerceAtLeast(1)
        val openingText = cleanLines.take(third).joinToString(" ")
        val middleText = cleanLines.drop(third).take(third).joinToString(" ")
        val endingText = cleanLines.drop(third * 2).joinToString(" ")

        fun toneScore(text: String): Int {
            val pos = POSITIVE_WORDS.findAll(text).count()
            val neg = DARK_WORDS.findAll(text).count()
            return pos - neg
        }

        val openTone = toneScore(openingText)
        val midTone = toneScore(middleText)
        val endTone = toneScore(endingText)

        val emotionalArc = when {
            openTone < 0 && endTone > 0 ->
                "От напряжения и переживаний в первых куплетах песня выходит к светлому освобождению и надежде в финале."
            openTone > 0 && endTone < 0 ->
                "Композиция начинается светло и притягательно, но к финалу становится глубже, острее и меланхоличнее."
            openTone < 0 && midTone < 0 ->
                "Сквозная минорная и исповедальная интонация: накал чувств усиливается в припеве и оставляет сильное послевкусие."
            openTone > 0 && midTone >= 0 ->
                "Уверенный эмоциональный подъём: текст заряжает энергией и держит яркий, запоминающийся настрой от старта до финала."
            else ->
                "Контрастная динамика: куплеты раскрывают личные детали и историю, а припев концентрирует главную эмоцию трека."
        }

        val coreMeaning = buildString {
            if (topMotifs.isNotEmpty()) {
                val mainThemes = topMotifs.take(2).joinToString(" и ") { it.themeTitle.lowercase() }
                append("Центральная идея «$songTitle» строится вокруг тем: $mainThemes. ")
                append(topMotifs.first().explanation)
            } else {
                append("«$songTitle» ($artistName) — лирическая композиция с выразительным ритмом, построенная на личных переживаниях героя и ярком запоминающемся припеве.")
            }
        }

        val chorusMeaning = if (chorusLines.isNotEmpty()) {
            val chorusJoined = chorusLines.joinToString(" ")
            val chorusMotif = LYRICS_MOTIF_RULES.firstOrNull { it.pattern.containsMatchIn(chorusJoined) }
            buildString {
                if (chorusMotif != null) {
                    append("Припев — эмоциональный якорь песни: через тему «${chorusMotif.themeTitle.lowercase()}» артист фиксирует главную мысль трека. ")
                } else {
                    append("Припев выступает смысловым центром композиции и повторяет ключевой эмоциональный импульс героя. ")
                }
                if (repeatedLines.isNotEmpty()) {
                    append("Повторение этих строк усиливает гипнотический эффект и запоминаемость хука.")
                }
            }
        } else {
            null
        }

        val words = fullText
            .lowercase()
            .split(Regex("""[^\p{L}\p{N}']+"""))
            .filter { it.length >= 2 }
        val uniqueRatio = if (words.isNotEmpty()) ((words.toSet().size * 100f) / words.size).roundToInt() else 0
        val structureSummary = "Строк: ${cleanLines.size} • Уникальность словаря: $uniqueRatio% • Повторяемых строк хука: ${repeatedLines.size} • Язык: $languageLabel"

        val vibeTags = buildList {
            add(languageLabel)
            topMotifs.take(2).forEach { add(it.themeTitle.substringBefore(",")) }
            track?.mood?.labelRu?.let { add(it) }
            track?.tempoBpm?.roundToInt()?.let { add("$it BPM") }
        }.distinct().take(4)

        return DeepLyricsBreakdown(
            songTitle = songTitle,
            artistName = artistName,
            track = track,
            languageLabel = languageLabel,
            coreMeaning = coreMeaning,
            emotionalArc = emotionalArc,
            chorusLines = chorusLines,
            chorusMeaning = chorusMeaning,
            motifs = topMotifs,
            structureSummary = structureSummary,
            vibeTags = vibeTags,
            fullCleanLyrics = fullCleanLyrics,
            hasRealLyrics = true,
            poweredByGemini = false
        )
    }

    /**
     * Generates a focused conversational answer for follow-up questions about a song's lyrics!
     */
    fun answerLyricsAspect(
        aspect: LyricsFollowUpAspect,
        breakdown: DeepLyricsBreakdown
    ): Pair<String, List<String>> {
        val header = "«${breakdown.songTitle}» — ${breakdown.artistName}"
        return when (aspect) {
            LyricsFollowUpAspect.CHORUS -> {
                val text = if (breakdown.chorusLines.isNotEmpty()) {
                    buildString {
                        appendLine("Разбор припева $header:")
                        appendLine()
                        breakdown.chorusLines.forEach { appendLine("«$it»") }
                        appendLine()
                        append(breakdown.chorusMeaning ?: breakdown.coreMeaning)
                    }
                } else {
                    "Для $header не удалось выделить отдельный повторяющийся припев, но главный посыл трека такой: ${breakdown.coreMeaning}"
                }
                text to listOf("Какие образы и метафоры?", "Покажи полный текст", "Похожее на текущий трек")
            }

            LyricsFollowUpAspect.METAPHORS -> {
                val text = if (breakdown.motifs.isNotEmpty()) {
                    buildString {
                        appendLine("Ключевые образы и метафоры в $header:")
                        breakdown.motifs.forEachIndexed { idx, m ->
                            appendLine()
                            appendLine("${idx + 1}. ${m.themeTitle} — ${m.explanation}")
                            m.quotedLine?.let { appendLine("   Цитата: «$it»") }
                        }
                    }.trim()
                } else {
                    "Текст $header построен максимально прямо и эмоционально без тяжёлых скрытых аллегорий. ${breakdown.coreMeaning}"
                }
                text to listOf("Объясни припев", "Эмоциональная дуга", "Покажи полный текст")
            }

            LyricsFollowUpAspect.EMOTIONS -> {
                val text = "Эмоциональная дуга $header:\n\n${breakdown.emotionalArc}\n\n${breakdown.coreMeaning}"
                text to listOf("Объясни припев", "Какие образы и метафоры?", "Похожие треки")
            }

            LyricsFollowUpAspect.STRUCTURE -> {
                val text = "Структура и стиль текста $header:\n\n${breakdown.structureSummary}\n\n${breakdown.emotionalArc}"
                text to listOf("Объясни припев", "Покажи полный текст")
            }

            LyricsFollowUpAspect.TRANSLATION_MEANING -> {
                val text = buildString {
                    appendLine("Смысловой перевод и суть $header (${breakdown.languageLabel}):")
                    appendLine()
                    appendLine(breakdown.coreMeaning)
                    breakdown.chorusMeaning?.let {
                        appendLine()
                        appendLine("Суть припева: $it")
                    }
                    if (breakdown.motifs.isNotEmpty()) {
                        appendLine()
                        append("Главные темы: ${breakdown.motifs.joinToString(", ") { it.themeTitle.lowercase() }}.")
                    }
                }.trim()
                text to listOf("Покажи полный текст", "Объясни припев", "Какие образы и метафоры?")
            }

            LyricsFollowUpAspect.FULL_TEXT -> {
                val text = if (!breakdown.fullCleanLyrics.isNullOrBlank()) {
                    "Вот полный текст $header (нажми на блок ниже, чтобы раскрыть целиком):"
                } else {
                    "К сожалению, полный текст $header не найден в базе LRCLIB — но ты можешь вставить текст сюда, и я сразу его разберу!"
                }
                text to listOf("Объясни припев", "Какие образы и метафоры?", "Похожие треки")
            }
        }
    }

    private fun detectLyricsLanguage(text: String): String = detectLanguageCodeAndLabel(text).second

    fun detectLanguageCodeAndLabel(text: String): Pair<String, String> {
        val cyrillic = text.count { it in '\u0400'..'\u04FF' }
        val kazakhSpecific = text.count { it in "әғқңөұүһіӘҒҚҢӨҰҮҺІ" }
        val hangul = text.count { it in '\uAC00'..'\uD7AF' }
        val japanese = text.count { it in '\u3040'..'\u30FF' }
        val latin = text.count { it in 'a'..'z' || it in 'A'..'Z' }
        val total = (cyrillic + latin + hangul + japanese).coerceAtLeast(1)
        val lower = text.lowercase()
        val spanishHits = Regex("""\b(que|para|con|por|como|todo|amor|coraz[oó]n|noche|vida|eres|quiero)\b""").findAll(lower).count()
        val frenchHits = Regex("""\b(je|tu|nous|vous|avec|pour|dans|mon|amour|nuit|c'est|tout)\b""").findAll(lower).count()

        return when {
            hangul >= 6 -> "ko" to "Корейский"
            japanese >= 6 -> "ja" to "Японский"
            kazakhSpecific >= 3 -> "kk" to "Казахский"
            cyrillic > total * 0.68 -> "ru" to "Русский"
            latin > total * 0.65 && spanishHits >= 3 && spanishHits > frenchHits -> "es" to "Испанский"
            latin > total * 0.65 && frenchHits >= 3 -> "fr" to "Французский"
            latin > total * 0.65 -> "en" to "Английский"
            cyrillic > 10 && latin > 10 -> "en" to "Смешанный (RU / EN)"
            else -> "en" to "Международный"
        }
    }

    fun languageCodeToRussianLabel(code: String): String = when (code.lowercase()) {
        "ru" -> "Русский"
        "en" -> "Английский"
        "kk" -> "Казахский"
        "es" -> "Испанский"
        "fr" -> "Французский"
        "ko" -> "Корейский"
        "ja" -> "Японский"
        else -> code.uppercase()
    }

    private fun extractTargetLanguageCode(lowerPrompt: String): String = when {
        lowerPrompt.contains("на английск") || lowerPrompt.contains("to english") -> "en"
        lowerPrompt.contains("на казахск") || lowerPrompt.contains("қазақша") || lowerPrompt.contains("to kazakh") -> "kk"
        lowerPrompt.contains("на испанск") -> "es"
        lowerPrompt.contains("на французск") -> "fr"
        else -> "ru"
    }

    /**
     * Multi-factor AI ranking for a requested vibe/mood + user taste + artist diversity.
     */
    fun rankTracksForVibe(
        candidates: List<Track>,
        targetMood: MusicMood,
        targetEnergy: Float,
        targetTempoBpm: Float,
        keywords: List<String>,
        history: List<ListeningHistoryItem>,
        favoriteIds: Set<String>,
        excludeTrackId: String? = null,
        limit: Int = 14
    ): List<Track> {
        val eligible = candidates
            .asSequence()
            .filter { !it.isDemo && it.hasPlayableMedia && it.id != excludeTrackId }
            .distinctBy { it.id }
            .toList()
        if (eligible.isEmpty()) return emptyList()

        val skipCounts = mutableMapOf<String, Int>()
        val playCounts = mutableMapOf<String, Int>()
        history.forEach { item ->
            if (item.wasSkipped) {
                skipCounts[item.trackId] = (skipCounts[item.trackId] ?: 0) + 1
            } else {
                playCounts[item.trackId] = (playCounts[item.trackId] ?: 0) + 1
            }
        }

        val scored = eligible.map { track ->
            var score = 0f
            val searchable = "${track.title} ${track.artist} ${track.album} ${track.genre}".lowercase()
            keywords.forEach { kw ->
                if (kw.length >= 3 && searchable.contains(kw)) {
                    score += 3.2f
                }
            }
            if (track.mood == targetMood) score += 2.6f
            score += (1f - abs(track.energy - targetEnergy).coerceIn(0f, 1f)) * 2.2f
            score += (1f - (abs(track.tempoBpm - targetTempoBpm) / 75f).coerceIn(0f, 1f)) * 1.6f
            if (track.id in favoriteIds) score += 1.4f
            val plays = playCounts[track.id] ?: 0
            if (plays == 0) score += 0.9f
            if (plays >= 6) score -= 2.0f
            score -= (skipCounts[track.id] ?: 0) * 3.0f
            track to score
        }.sortedByDescending { it.second }

        val picked = mutableListOf<Track>()
        val artistCount = mutableMapOf<String, Int>()
        val overflow = mutableListOf<Track>()
        for ((track, _) in scored) {
            val key = track.artist.lowercase()
            val count = artistCount[key] ?: 0
            if (count < 2) {
                picked.add(track)
                artistCount[key] = count + 1
                if (picked.size >= limit) break
            } else {
                overflow.add(track)
            }
        }
        if (picked.size < limit) {
            picked.addAll(overflow.take(limit - picked.size))
        }
        return picked
    }

    /**
     * Computes real on-device Musical Taste DNA from user's library, favorites, and history.
     */
    fun computeTasteDna(
        allTracks: List<Track>,
        favoriteIds: Set<String>,
        downloadedIds: Set<String>,
        history: List<ListeningHistoryItem>,
        followedArtists: List<Artist> = emptyList()
    ): AiTasteDna {
        val tracksById = allTracks.associateBy { it.id }
        val nonSkippedHistory = history.filter { !it.wasSkipped }
        val totalHistoryEvents = history.size
        val skipRate = if (totalHistoryEvents > 0) {
            ((history.count { it.wasSkipped } * 100f) / totalHistoryEvents).roundToInt()
        } else {
            0
        }

        val weightedTracks = mutableListOf<Pair<Track, Float>>()
        favoriteIds.forEach { id ->
            tracksById[id]?.let { weightedTracks.add(it to 3.5f) }
        }
        nonSkippedHistory.forEach { h ->
            tracksById[h.trackId]?.let { weightedTracks.add(it to 1.5f) }
        }

        if (weightedTracks.isEmpty() && followedArtists.isEmpty()) {
            return AiTasteDna(
                totalPlays = nonSkippedHistory.size,
                favoritesCount = favoriteIds.size,
                downloadedCount = downloadedIds.size,
                skipRatePercent = skipRate,
                isColdStart = true
            )
        }

        val genreWeights = mutableMapOf<String, Float>()
        val genreDisplay = mutableMapOf<String, String>()
        val artistWeights = mutableMapOf<String, Float>()
        val moodWeights = mutableMapOf<MusicMood, Float>()
        var tempoSum = 0f
        var energySum = 0f
        var totalWeight = 0f

        weightedTracks.forEach { (track, weight) ->
            val gRaw = track.genre.trim()
            if (gRaw.isNotBlank() && !gRaw.equals("Unknown", ignoreCase = true) && !gRaw.equals("Spotify", ignoreCase = true)) {
                val gk = gRaw.lowercase()
                genreWeights[gk] = (genreWeights[gk] ?: 0f) + weight
                genreDisplay.putIfAbsent(gk, gRaw)
            }
            if (track.artist.isNotBlank()) {
                artistWeights[track.artist] = (artistWeights[track.artist] ?: 0f) + weight
            }
            moodWeights[track.mood] = (moodWeights[track.mood] ?: 0f) + weight
            tempoSum += track.tempoBpm * weight
            energySum += track.energy * weight
            totalWeight += weight
        }

        followedArtists.forEach { artist ->
            artistWeights[artist.name] = (artistWeights[artist.name] ?: 0f) + 4.0f
            val g = artist.genre.trim()
            if (g.isNotBlank() && !g.equals("Spotify", ignoreCase = true) && !g.equals("Unknown", ignoreCase = true)) {
                val gk = g.lowercase()
                genreWeights[gk] = (genreWeights[gk] ?: 0f) + 2.5f
                genreDisplay.putIfAbsent(gk, g)
            }
        }

        val maxGenre = genreWeights.values.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        val topGenres = genreWeights.entries
            .sortedByDescending { it.value }
            .take(4)
            .map { (key, value) ->
                (genreDisplay[key] ?: key) to (value / maxGenre).coerceIn(0.18f, 1f)
            }

        val topArtists = artistWeights.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key }

        val avgTempo = if (totalWeight > 0f) (tempoSum / totalWeight).roundToInt() else 112
        val avgEnergy = if (totalWeight > 0f) ((energySum / totalWeight) * 100f).roundToInt().coerceIn(10, 98) else 58
        val dominantMood = moodWeights.maxByOrNull { it.value }?.key

        val archetype = when {
            avgEnergy >= 74 || dominantMood == MusicMood.WORKOUT -> "Энерджайзер и драйв"
            avgEnergy <= 42 || dominantMood == MusicMood.CHILL || dominantMood == MusicMood.FOCUS -> "Ночной эстет и чилл"
            dominantMood == MusicMood.SAD -> "Ценитель глубокой лирики"
            topGenres.size >= 4 -> "Музыкальный мультижанр"
            else -> "Охотник за хитами"
        }

        val insight = buildString {
            if (topArtists.isNotEmpty()) {
                append("Твои главные артисты: ${topArtists.take(3).joinToString(", ")}. ")
            }
            if (topGenres.isNotEmpty()) {
                append("Основной стиль — ${topGenres.first().first}, ")
            }
            append("средняя энергия $avgEnergy% и темп ~$avgTempo BPM.")
            if (downloadedIds.isNotEmpty()) {
                append(" Офлайн готово ${downloadedIds.size} трек(ов).")
            }
        }

        return AiTasteDna(
            totalPlays = nonSkippedHistory.size,
            favoritesCount = favoriteIds.size,
            downloadedCount = downloadedIds.size,
            skipRatePercent = skipRate,
            topGenres = topGenres,
            topArtists = topArtists,
            dominantMoodLabel = dominantMood?.labelRu ?: "Сбалансированное",
            avgTempoBpm = avgTempo,
            avgEnergyPercent = avgEnergy,
            listenerArchetype = archetype,
            summaryInsight = insight,
            isColdStart = false
        )
    }

    /**
     * Produces a real on-device AI analysis of a track's vibe, energy, deep lyrics breakdown, and similar tracks.
     */
    fun analyzeTrackLocally(
        track: Track,
        rawLyrics: String?,
        catalogTracks: List<Track>,
        history: List<ListeningHistoryItem> = emptyList(),
        favoriteIds: Set<String> = emptySet()
    ): AiTrackAnalysis {
        val energyPct = (track.energy * 100f).roundToInt().coerceIn(15, 98)
        val tempo = track.tempoBpm.roundToInt().coerceIn(60, 185)
        val deep = deepAnalyzeLyrics(
            songTitle = track.title,
            artistName = track.artist,
            rawLyrics = rawLyrics,
            track = track
        )

        val bestTime = when {
            energyPct >= 75 || tempo >= 126 -> "Тренировка, дорога или вечеринка"
            energyPct <= 42 -> "Поздний вечер, отдых или учёба"
            track.mood == MusicMood.SAD -> "Спокойный вечер в наушниках"
            else -> "Дневной фон, прогулка и работа"
        }

        val moodSummary = when {
            energyPct >= 75 -> "Динамичный и заряжающий трек с плотным ритмом (~$tempo BPM) — отлично держит темп."
            energyPct <= 42 -> "Мягкое, обволакивающее звучание с низкой интенсивностью ($energyPct%) для спокойной атмосферы."
            track.mood == MusicMood.SAD -> "Эмоциональная и лиричная подача, хорошо раскрывающаяся при вдумчивом прослушивании."
            else -> "Универсальный вайб со средней энергией ($energyPct%) — органично звучит в любое время дня."
        }

        val similar = rankTracksForVibe(
            candidates = catalogTracks,
            targetMood = track.mood,
            targetEnergy = track.energy,
            targetTempoBpm = track.tempoBpm,
            keywords = listOf(track.genre.lowercase(), track.artist.lowercase()).filter { it.length >= 3 },
            history = history,
            favoriteIds = favoriteIds,
            excludeTrackId = track.id,
            limit = 6
        )

        return AiTrackAnalysis(
            track = track,
            moodSummary = moodSummary,
            vibeTags = deep.vibeTags,
            energyPercent = energyPct,
            tempoBpm = tempo,
            bestTimeToListen = bestTime,
            lyricsInsight = deep.coreMeaning,
            highlightLine = deep.chorusLines.firstOrNull() ?: deep.motifs.firstOrNull()?.quotedLine,
            similarTracks = similar,
            deepBreakdown = deep,
            poweredByGemini = false
        )
    }
}
