package com.example.musicplayer.domain.usecase

import com.example.musicplayer.domain.model.ListeningHistoryItem
import com.example.musicplayer.domain.model.RecommendationBundle
import com.example.musicplayer.domain.model.SmartPlaylist
import com.example.musicplayer.domain.model.SmartPlaylistType
import com.example.musicplayer.domain.model.Track

/**
 * Generates all 8 automatic Smart Playlists strictly from real available tracks,
 * listening history, favorites, and in-app downloads.
 *
 * Guarantees:
 * - Zero DEMO or unplayable tracks (strictly respects offline availability).
 * - Zero duplicate track IDs within any playlist.
 * - Never touches or mutates user playlists in Room.
 */
object SmartPlaylistGenerator {

    private const val LONG_TIME_THRESHOLD_MS = 7L * 24L * 60L * 60L * 1000L
    private const val MAX_SMART_PLAYLIST_SIZE = 30

    fun generateAll(
        catalogTracks: List<Track>,
        downloadedTracks: List<Track>,
        history: List<ListeningHistoryItem>,
        favoriteTrackIds: Set<String>,
        favoriteArtistIds: Set<String> = emptySet(),
        recommendations: RecommendationBundle,
        isOnline: Boolean = true,
        nowMs: Long = System.currentTimeMillis()
    ): List<SmartPlaylist> {
        val playablePool = (downloadedTracks + catalogTracks)
            .asSequence()
            .filter { !it.isDemo && it.hasPlayableMedia }
            .filter { isOnline || it.isDownloadedLocally }
            .distinctBy { it.id }
            .toList()

        val trackById = playablePool.associateBy { it.id }

        val nonSkippedHistory = history.filter { !it.wasSkipped && it.trackId in trackById }
        val playCountById = mutableMapOf<String, Int>()
        val listenDurationById = mutableMapOf<String, Long>()
        val lastPlayedById = mutableMapOf<String, Long>()
        val skipCountById = mutableMapOf<String, Int>()

        for (event in history) {
            if (event.trackId !in trackById) continue
            if (event.wasSkipped) {
                skipCountById[event.trackId] = (skipCountById[event.trackId] ?: 0) + 1
            } else {
                playCountById[event.trackId] = (playCountById[event.trackId] ?: 0) + 1
                listenDurationById[event.trackId] = (listenDurationById[event.trackId] ?: 0L) + event.listenDurationMs.coerceAtLeast(0L)
                lastPlayedById[event.trackId] = maxOf(lastPlayedById[event.trackId] ?: 0L, event.playedAt)
            }
        }

        // 1. Часто слушаю
        val frequentlyPlayed = playCountById.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }
                    .thenByDescending { listenDurationById[it.key] ?: 0L }
            )
            .mapNotNull { trackById[it.key] }
            .distinctBy { it.id }
            .take(MAX_SMART_PLAYLIST_SIZE)

        // 2. Недавно прослушанные
        val recentlyPlayed = nonSkippedHistory
            .sortedByDescending { it.playedAt }
            .mapNotNull { trackById[it.trackId] }
            .distinctBy { it.id }
            .take(MAX_SMART_PLAYLIST_SIZE)

        // 3. Давно не слушал
        val longAgoStrict = lastPlayedById.entries
            .filter { (id, lastAt) ->
                (nowMs - lastAt) >= LONG_TIME_THRESHOLD_MS &&
                    (skipCountById[id] ?: 0) <= (playCountById[id] ?: 0)
            }
            .sortedBy { it.value }
            .mapNotNull { trackById[it.key] }
            .distinctBy { it.id }
            .take(MAX_SMART_PLAYLIST_SIZE)

        val recentTopIds = recentlyPlayed.take(5).map { it.id }.toSet()
        val longTimeNoListen = if (longAgoStrict.isNotEmpty()) {
            longAgoStrict
        } else {
            lastPlayedById.entries
                .filter { (id, _) -> id !in recentTopIds && (skipCountById[id] ?: 0) <= (playCountById[id] ?: 0) }
                .sortedBy { it.value }
                .mapNotNull { trackById[it.key] }
                .distinctBy { it.id }
                .take(MAX_SMART_PLAYLIST_SIZE)
        }

        // 4. Мои любимые исполнители
        val artistScores = mutableMapOf<String, Int>()
        for (favArtist in favoriteArtistIds) {
            artistScores[favArtist] = (artistScores[favArtist] ?: 0) + 5
        }
        for (favTrackId in favoriteTrackIds) {
            val t = trackById[favTrackId] ?: continue
            if (t.artistId.isNotBlank()) {
                artistScores[t.artistId] = (artistScores[t.artistId] ?: 0) + 3
            }
        }
        for ((trackId, count) in playCountById) {
            val t = trackById[trackId] ?: continue
            if (t.artistId.isNotBlank()) {
                artistScores[t.artistId] = (artistScores[t.artistId] ?: 0) + count
            }
        }
        val topArtistIds = artistScores.entries
            .sortedByDescending { it.value }
            .take(6)
            .map { it.key }
            .toSet()

        val favoriteArtistsTracks = playablePool
            .filter { it.artistId in topArtistIds }
            .sortedByDescending { artistScores[it.artistId] ?: 0 }
            .distinctBy { it.id }
            .take(MAX_SMART_PLAYLIST_SIZE)

        // 5. По любимым жанрам
        val genreScores = mutableMapOf<String, Int>()
        for (favTrackId in favoriteTrackIds) {
            val t = trackById[favTrackId] ?: continue
            val key = t.genre.trim().lowercase()
            if (key.isNotBlank() && key != "unknown") {
                genreScores[key] = (genreScores[key] ?: 0) + 3
            }
        }
        for ((trackId, count) in playCountById) {
            val t = trackById[trackId] ?: continue
            val key = t.genre.trim().lowercase()
            if (key.isNotBlank() && key != "unknown") {
                genreScores[key] = (genreScores[key] ?: 0) + count
            }
        }
        val topGenres = genreScores.entries
            .sortedByDescending { it.value }
            .take(3)
            .map { it.key }
            .toSet()

        val favoriteGenreTracks = playablePool
            .filter { it.genre.trim().lowercase() in topGenres }
            .sortedByDescending { genreScores[it.genre.trim().lowercase()] ?: 0 }
            .distinctBy { it.id }
            .take(MAX_SMART_PLAYLIST_SIZE)

        // 6. Новые для меня (ни разу не прослушанные)
        val allHeardIds = history.map { it.trackId }.toSet()
        val newForMe = playablePool
            .filter { it.id !in allHeardIds }
            .sortedWith(
                compareByDescending<Track> { genreScores[it.genre.trim().lowercase()] ?: 0 }
                    .thenByDescending { it.dateAddedSec }
            )
            .distinctBy { it.id }
            .take(MAX_SMART_PLAYLIST_SIZE)

        // 7. Доступны офлайн
        val offlineTracks = downloadedTracks
            .filter { !it.isDemo && it.isDownloadedLocally }
            .distinctBy { it.id }

        // 8. Рекомендовано для вас
        val recommendedTracks = recommendations.forYou
            .map { it.track }
            .filter { !it.isDemo && it.hasPlayableMedia && (isOnline || it.isDownloadedLocally) }
            .distinctBy { it.id }
            .take(MAX_SMART_PLAYLIST_SIZE)

        return listOf(
            SmartPlaylist(
                id = SmartPlaylistType.FREQUENTLY_PLAYED.id,
                type = SmartPlaylistType.FREQUENTLY_PLAYED,
                title = "Часто слушаю",
                subtitle = "Самые прослушиваемые вами композиции",
                tracks = frequentlyPlayed,
                accentColorHex = SmartPlaylistType.FREQUENTLY_PLAYED.accentColorHex
            ),
            SmartPlaylist(
                id = SmartPlaylistType.RECENTLY_PLAYED.id,
                type = SmartPlaylistType.RECENTLY_PLAYED,
                title = "Недавно прослушанные",
                subtitle = "Последняя история воспроизведения",
                tracks = recentlyPlayed,
                accentColorHex = SmartPlaylistType.RECENTLY_PLAYED.accentColorHex
            ),
            SmartPlaylist(
                id = SmartPlaylistType.LONG_TIME_NO_LISTEN.id,
                type = SmartPlaylistType.LONG_TIME_NO_LISTEN,
                title = "Давно не слушал",
                subtitle = "Композиции, к которым стоит вернуться",
                tracks = longTimeNoListen,
                accentColorHex = SmartPlaylistType.LONG_TIME_NO_LISTEN.accentColorHex
            ),
            SmartPlaylist(
                id = SmartPlaylistType.FAVORITE_ARTISTS.id,
                type = SmartPlaylistType.FAVORITE_ARTISTS,
                title = "Мои любимые исполнители",
                subtitle = "Треки артистов из ваших лайков и истории",
                tracks = favoriteArtistsTracks,
                accentColorHex = SmartPlaylistType.FAVORITE_ARTISTS.accentColorHex
            ),
            SmartPlaylist(
                id = SmartPlaylistType.FAVORITE_GENRES.id,
                type = SmartPlaylistType.FAVORITE_GENRES,
                title = "По любимым жанрам",
                subtitle = "Подборка в ваших предпочитаемых жанрах",
                tracks = favoriteGenreTracks,
                accentColorHex = SmartPlaylistType.FAVORITE_GENRES.accentColorHex
            ),
            SmartPlaylist(
                id = SmartPlaylistType.NEW_FOR_ME.id,
                type = SmartPlaylistType.NEW_FOR_ME,
                title = "Новые для меня",
                subtitle = "Композиции каталога, которые вы ещё не слушали",
                tracks = newForMe,
                accentColorHex = SmartPlaylistType.NEW_FOR_ME.accentColorHex
            ),
            SmartPlaylist(
                id = SmartPlaylistType.AVAILABLE_OFFLINE.id,
                type = SmartPlaylistType.AVAILABLE_OFFLINE,
                title = "Доступны офлайн",
                subtitle = "Скачаны во внутреннее хранилище PulseWave",
                tracks = offlineTracks,
                accentColorHex = SmartPlaylistType.AVAILABLE_OFFLINE.accentColorHex
            ),
            SmartPlaylist(
                id = SmartPlaylistType.RECOMMENDED_FOR_YOU.id,
                type = SmartPlaylistType.RECOMMENDED_FOR_YOU,
                title = "Рекомендовано для вас",
                subtitle = if (recommendations.isColdStart) {
                    "Подборка доступного каталога (холодный старт)"
                } else {
                    "Персональный микс на устройстве"
                },
                tracks = recommendedTracks,
                accentColorHex = SmartPlaylistType.RECOMMENDED_FOR_YOU.accentColorHex
            )
        )
    }
}
