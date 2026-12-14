package com.example.musicplayer.domain.usecase

import com.example.musicplayer.domain.model.ListeningHistoryItem
import com.example.musicplayer.domain.model.RecommendationBundle
import com.example.musicplayer.domain.model.RecommendationSectionType
import com.example.musicplayer.domain.model.RecommendedTrack
import com.example.musicplayer.domain.model.Track
import kotlin.math.abs
import kotlin.math.ln

/**
 * Fully on-device intelligent recommendation engine.
 *
 * Uses strictly local user signals (listening history, favorites, genres, artists, play frequency,
 * listen duration, skips, and recently added tracks). Never sends user history to external servers.
 *
 * Guarantees:
 * - Excludes DEMO and unplayable tracks (and non-downloaded tracks when offline).
 * - Never duplicates tracks within a section.
 * - Handles cold start honestly without masquerading catalog tracks as personalized picks.
 * - Explains the reason each track was recommended.
 */
object RecommendationEngine {

    private const val MIN_NON_SKIPPED_PLAYS_FOR_PERSONALIZATION = 2
    private const val OVERPLAY_PLAY_COUNT_THRESHOLD = 6
    private const val OVERPLAY_RECENT_WINDOW_MS = 72L * 60L * 60L * 1000L
    private const val MAX_SECTION_SIZE = 12

    data class TrackSignalStats(
        val nonSkippedPlays: Int = 0,
        val skipCount: Int = 0,
        val totalListenMs: Long = 0L,
        val lastPlayedAt: Long = 0L,
        val recentPlaysInWindow: Int = 0
    )

    fun generate(
        catalogTracks: List<Track>,
        history: List<ListeningHistoryItem>,
        favoriteTrackIds: Set<String>,
        favoriteArtistIds: Set<String> = emptySet(),
        currentTrack: Track? = null,
        isOnline: Boolean = true,
        nowMs: Long = System.currentTimeMillis()
    ): RecommendationBundle {
        // 1. Strictly filter playable, non-demo, non-duplicate pool
        val eligiblePool = catalogTracks
            .asSequence()
            .filter { !it.isDemo && it.hasPlayableMedia }
            .filter { isOnline || it.isDownloadedLocally }
            .distinctBy { it.id }
            .toList()

        if (eligiblePool.isEmpty()) {
            return RecommendationBundle(
                isColdStart = true,
                coldStartNotice = if (isOnline) {
                    "Каталог пока пуст. Загрузите онлайн-каталог или скачайте композиции."
                } else {
                    "Нет доступных офлайн-композиций для рекомендаций."
                }
            )
        }

        val trackById = eligiblePool.associateBy { it.id }

        // 2. Aggregate per-track listening stats strictly from real history
        val statsByTrackId = mutableMapOf<String, TrackSignalStats>()
        for (event in history) {
            val prev = statsByTrackId[event.trackId] ?: TrackSignalStats()
            val isRecent = (nowMs - event.playedAt) in 0L..OVERPLAY_RECENT_WINDOW_MS
            statsByTrackId[event.trackId] = prev.copy(
                nonSkippedPlays = prev.nonSkippedPlays + if (event.wasSkipped) 0 else 1,
                skipCount = prev.skipCount + if (event.wasSkipped) 1 else 0,
                totalListenMs = prev.totalListenMs + event.listenDurationMs.coerceAtLeast(0L),
                lastPlayedAt = maxOf(prev.lastPlayedAt, event.playedAt),
                recentPlaysInWindow = prev.recentPlaysInWindow + if (!event.wasSkipped && isRecent) 1 else 0
            )
        }

        val validNonSkippedPlays = history.count { !it.wasSkipped && it.trackId in trackById }
        val validFavoritesCount = favoriteTrackIds.count { it in trackById }
        val hasEnoughData = validFavoritesCount >= 1 ||
            favoriteArtistIds.isNotEmpty() ||
            validNonSkippedPlays >= MIN_NON_SKIPPED_PLAYS_FOR_PERSONALIZATION

        // 3. Honest Cold Start handling
        if (!hasEnoughData) {
            val coldStartItems = eligiblePool
                .sortedWith(
                    compareByDescending<Track> { it.isDownloadedLocally }
                        .thenByDescending { it.dateAddedSec }
                        .thenBy { it.title.lowercase() }
                )
                .take(MAX_SECTION_SIZE)
                .mapIndexed { idx, track ->
                    val reason = when {
                        track.isDownloadedLocally -> "Доступно офлайн в вашей библиотеке"
                        track.isDownloadable -> "Открытая музыка каталога (${track.sourceProvider.displayName})"
                        else -> "Популярно в каталоге (${track.sourceProvider.displayName})"
                    }
                    RecommendedTrack(
                        track = track,
                        score = (MAX_SECTION_SIZE - idx).toFloat(),
                        reason = reason,
                        sectionType = RecommendationSectionType.COLD_START_CATALOG
                    )
                }

            return RecommendationBundle(
                isColdStart = true,
                coldStartNotice = "Недостаточно истории прослушиваний для персональной модели. Показываем реальные доступные треки каталога — послушайте несколько композиций или добавьте их в избранное.",
                forYou = coldStartItems
            )
        }

        // 4. Build local on-device User Taste Profile
        val genreAffinity = mutableMapOf<String, Float>()
        val artistAffinity = mutableMapOf<String, Float>()
        val genreDisplayNames = mutableMapOf<String, String>()
        val artistDisplayNames = mutableMapOf<String, String>()

        var tempoWeightedSum = 0f
        var energyWeightedSum = 0f
        var totalFeatureWeight = 0f
        val moodAffinity = mutableMapOf<String, Float>()

        fun addAffinity(track: Track, weight: Float) {
            val genreKey = track.genre.trim().lowercase()
            if (genreKey.isNotBlank() && genreKey != "unknown") {
                genreAffinity[genreKey] = (genreAffinity[genreKey] ?: 0f) + weight
                genreDisplayNames.putIfAbsent(genreKey, track.genre.trim())
            }
            if (track.artistId.isNotBlank()) {
                artistAffinity[track.artistId] = (artistAffinity[track.artistId] ?: 0f) + weight
                artistDisplayNames.putIfAbsent(track.artistId, track.artist)
            }
            if (weight > 0f) {
                tempoWeightedSum += track.tempoBpm * weight
                energyWeightedSum += track.energy * weight
                totalFeatureWeight += weight
                moodAffinity[track.mood.id] = (moodAffinity[track.mood.id] ?: 0f) + weight
            }
        }

        // Favorites carry strong positive signal
        for (favId in favoriteTrackIds) {
            val t = trackById[favId] ?: continue
            addAffinity(t, 4.5f)
        }

        // Favorite artists carry strong artist boost
        for (favArtistId in favoriteArtistIds) {
            artistAffinity[favArtistId] = (artistAffinity[favArtistId] ?: 0f) + 5.0f
            eligiblePool.firstOrNull { it.artistId == favArtistId }?.let {
                artistDisplayNames.putIfAbsent(favArtistId, it.artist)
            }
        }

        // History signals: play frequency, listen duration / completion ratio, and skips
        for ((trackId, stats) in statsByTrackId) {
            val t = trackById[trackId] ?: continue
            val durationRef = t.durationMs.coerceAtLeast(30_000L)
            val avgListenRatio = if (stats.nonSkippedPlays > 0) {
                (stats.totalListenMs.toFloat() / (stats.nonSkippedPlays * durationRef.toFloat())).coerceIn(0.15f, 1.25f)
            } else {
                0f
            }
            val freqBonus = if (stats.nonSkippedPlays > 0) {
                (1f + ln(stats.nonSkippedPlays.toDouble()).toFloat()) * (1.5f + avgListenRatio * 2.0f)
            } else {
                0f
            }
            val skipPenalty = stats.skipCount * 1.8f
            val netWeight = freqBonus - skipPenalty
            addAffinity(t, netWeight)
        }

        val targetTempo = if (totalFeatureWeight > 0f) tempoWeightedSum / totalFeatureWeight else 110f
        val targetEnergy = if (totalFeatureWeight > 0f) energyWeightedSum / totalFeatureWeight else 0.5f

        val topGenreKeys = genreAffinity.entries
            .filter { it.value > 0f }
            .sortedByDescending { it.value }
            .map { it.key }
        val topArtistIds = artistAffinity.entries
            .filter { it.value > 0f }
            .sortedByDescending { it.value }
            .map { it.key }

        val maxDateAdded = eligiblePool.maxOfOrNull { it.dateAddedSec } ?: 0L

        fun isOverplayed(trackId: String): Boolean {
            val st = statsByTrackId[trackId] ?: return false
            return st.recentPlaysInWindow >= OVERPLAY_PLAY_COUNT_THRESHOLD
        }

        fun isHeavilySkipped(trackId: String): Boolean {
            val st = statsByTrackId[trackId] ?: return false
            return st.skipCount >= 2 && st.skipCount > st.nonSkippedPlays
        }

        // 5. Section A: "Для вас" (For You)
        val nonOverplayedPool = eligiblePool.filter { !isOverplayed(it.id) && !isHeavilySkipped(it.id) }
        val forYouCandidates = if (nonOverplayedPool.size >= 4) nonOverplayedPool else eligiblePool.filter { !isHeavilySkipped(it.id) }.ifEmpty { eligiblePool }

        val forYou = forYouCandidates.map { track ->
            val genreKey = track.genre.trim().lowercase()
            val gScore = (genreAffinity[genreKey] ?: 0f).coerceAtLeast(0f) * 1.25f
            val aScore = (artistAffinity[track.artistId] ?: 0f).coerceAtLeast(0f) * 1.45f
            val mScore = (moodAffinity[track.mood.id] ?: 0f).coerceAtLeast(0f) * 0.45f

            val tempoSim = (1f - (abs(track.tempoBpm - targetTempo) / 80f).coerceIn(0f, 1f)) * 1.5f
            val energySim = (1f - abs(track.energy - targetEnergy).coerceIn(0f, 1f)) * 1.2f
            val audioSimScore = tempoSim + energySim

            val stats = statsByTrackId[track.id]
            val isFavorite = track.id in favoriteTrackIds
            val favBonus = if (isFavorite) 1.5f else 0f
            val noveltyBonus = if (stats == null || stats.nonSkippedPlays == 0) 1.6f else 0f
            val recencyBonus = if (maxDateAdded > 0L && track.dateAddedSec > 0L) {
                (track.dateAddedSec.toFloat() / maxDateAdded.toFloat()).coerceIn(0f, 1f) * 0.6f
            } else 0f
            val skipPenalty = (stats?.skipCount ?: 0) * 3.0f
            val fatiguePenalty = if (isOverplayed(track.id)) 4.5f else 0f

            val total = gScore + aScore + mScore + audioSimScore + favBonus + noveltyBonus + recencyBonus - skipPenalty - fatiguePenalty

            val reason = when {
                aScore >= gScore && aScore >= 2.0f ->
                    "Вы часто слушаете ${track.artist}"
                gScore >= 2.0f ->
                    "Похожий жанр: ${track.genre}"
                isFavorite ->
                    "Из вашего избранного"
                noveltyBonus > 0f && audioSimScore >= 1.8f ->
                    "Новое с похожим звучанием и темпом"
                else ->
                    "Подобрано на основе ваших прослушиваний"
            }

            RecommendedTrack(
                track = track,
                score = total,
                reason = reason,
                sectionType = RecommendationSectionType.FOR_YOU
            )
        }
            .sortedByDescending { it.score }
            .distinctBy { it.track.id }
            .take(MAX_SECTION_SIZE)

        // 6. Section B: "На основе любимых жанров"
        val topGenreSet = topGenreKeys.take(3).toSet()
        val byGenres = eligiblePool
            .asSequence()
            .filter { it.genre.trim().lowercase() in topGenreSet && !isHeavilySkipped(it.id) }
            .map { track ->
                val gScore = genreAffinity[track.genre.trim().lowercase()] ?: 0f
                val unplayedBoost = if ((statsByTrackId[track.id]?.nonSkippedPlays ?: 0) == 0) 1.5f else 0f
                RecommendedTrack(
                    track = track,
                    score = gScore + unplayedBoost,
                    reason = "Любимый жанр: ${track.genre}",
                    sectionType = RecommendationSectionType.FAVORITE_GENRES
                )
            }
            .sortedByDescending { it.score }
            .distinctBy { it.track.id }
            .take(MAX_SECTION_SIZE)
            .toList()

        // 7. Section C: "На основе любимых исполнителей"
        val topArtistSet = topArtistIds.take(5).toSet()
        val byArtists = eligiblePool
            .asSequence()
            .filter { it.artistId in topArtistSet && !isHeavilySkipped(it.id) }
            .map { track ->
                val aScore = artistAffinity[track.artistId] ?: 0f
                val label = if (track.artistId in favoriteArtistIds) {
                    "Любимый исполнитель: ${track.artist}"
                } else {
                    "Вы часто слушаете ${track.artist}"
                }
                RecommendedTrack(
                    track = track,
                    score = aScore,
                    reason = label,
                    sectionType = RecommendationSectionType.FAVORITE_ARTISTS
                )
            }
            .sortedByDescending { it.score }
            .distinctBy { it.track.id }
            .take(MAX_SECTION_SIZE)
            .toList()

        // 8. Section D: "Похожие композиции" (anchored on currentTrack, else last played, else top favorite)
        val anchorTrack = currentTrack?.takeIf { !it.isDemo && it.hasPlayableMedia }
            ?: history.firstOrNull { !it.wasSkipped && it.trackId in trackById }?.let { trackById[it.trackId] }
            ?: favoriteTrackIds.firstNotNullOfOrNull { trackById[it] }

        val similarTracks = if (anchorTrack != null) {
            eligiblePool
                .asSequence()
                .filter { it.id != anchorTrack.id && !isHeavilySkipped(it.id) }
                .map { candidate ->
                    var sim = 0f
                    val sameGenre = candidate.genre.equals(anchorTrack.genre, ignoreCase = true) &&
                        !anchorTrack.genre.equals("Unknown", ignoreCase = true)
                    val sameArtist = candidate.artistId == anchorTrack.artistId
                    val sameMood = candidate.mood == anchorTrack.mood
                    if (sameGenre) sim += 3.5f
                    if (sameArtist) sim += 2.5f
                    if (sameMood) sim += 1.8f
                    sim += (1f - (abs(candidate.tempoBpm - anchorTrack.tempoBpm) / 70f).coerceIn(0f, 1f)) * 1.5f
                    sim += (1f - abs(candidate.energy - anchorTrack.energy).coerceIn(0f, 1f)) * 1.2f

                    val reason = when {
                        sameGenre && sameMood -> "Похожий жанр и настроение на «${anchorTrack.title}»"
                        sameGenre -> "Похожий жанр на «${anchorTrack.title}»"
                        sameArtist -> "Другой трек исполнителя ${anchorTrack.artist}"
                        else -> "Близкий темп и энергия к «${anchorTrack.title}»"
                    }
                    RecommendedTrack(
                        track = candidate,
                        score = sim,
                        reason = reason,
                        sectionType = RecommendationSectionType.SIMILAR_TRACKS
                    )
                }
                .filter { it.score >= 1.5f }
                .sortedByDescending { it.score }
                .distinctBy { it.track.id }
                .take(MAX_SECTION_SIZE)
                .toList()
        } else {
            emptyList()
        }

        // 9. Section E: "Продолжить знакомство" (unplayed or rarely played tracks aligned with taste)
        val continueExploring = eligiblePool
            .asSequence()
            .filter { track ->
                val st = statsByTrackId[track.id]
                (st == null || st.nonSkippedPlays <= 1) && !isHeavilySkipped(track.id)
            }
            .map { track ->
                val gScore = (genreAffinity[track.genre.trim().lowercase()] ?: 0f).coerceAtLeast(0f)
                val aScore = (artistAffinity[track.artistId] ?: 0f).coerceAtLeast(0f)
                val unplayedBonus = if (statsByTrackId[track.id] == null) 2.5f else 0.8f
                val freshBonus = if (maxDateAdded > 0L && track.dateAddedSec > 0L) {
                    (track.dateAddedSec.toFloat() / maxDateAdded.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val score = gScore * 1.1f + aScore * 1.2f + unplayedBonus + freshBonus

                val reason = when {
                    aScore > 0f -> "Новое для вас от ${track.artist}"
                    gScore > 0f -> "Открыть в жанре ${track.genre}"
                    else -> "Вы ещё не слушали эту композицию"
                }
                RecommendedTrack(
                    track = track,
                    score = score,
                    reason = reason,
                    sectionType = RecommendationSectionType.CONTINUE_EXPLORING
                )
            }
            .sortedByDescending { it.score }
            .distinctBy { it.track.id }
            .take(MAX_SECTION_SIZE)
            .toList()

        return RecommendationBundle(
            isColdStart = false,
            coldStartNotice = null,
            forYou = forYou,
            byGenres = byGenres,
            byArtists = byArtists,
            similarTracks = similarTracks,
            continueExploring = continueExploring,
            topGenres = topGenreKeys.take(4).mapNotNull { genreDisplayNames[it] },
            topArtists = topArtistIds.take(4).mapNotNull { artistDisplayNames[it] }
        )
    }
}
