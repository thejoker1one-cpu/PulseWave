package com.example.musicplayer.data.repository

import com.example.musicplayer.data.local.dao.FavoriteDao
import com.example.musicplayer.data.local.dao.HistoryDao
import com.example.musicplayer.data.local.entities.FavoriteEntity
import com.example.musicplayer.data.local.entities.ListeningHistoryEntity
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationRepositoryTest {

    private class FakeHistoryDao : HistoryDao {
        private val events = MutableStateFlow<List<ListeningHistoryEntity>>(emptyList())
        override fun observeRecentHistory(limit: Int): Flow<List<ListeningHistoryEntity>> =
            events.map { it.take(limit) }
        override suspend fun insertEvent(event: ListeningHistoryEntity) {
            events.value = listOf(event.copy(id = events.value.size + 1L)) + events.value
        }
        override suspend fun getPlayCount(trackId: String): Int =
            events.value.count { it.trackId == trackId && !it.wasSkipped }
        override suspend fun clearHistory() {
            events.value = emptyList()
        }
    }

    private class FakeFavoriteDao : FavoriteDao {
        private val map = linkedMapOf<String, FavoriteEntity>()
        private val flow = MutableStateFlow<List<FavoriteEntity>>(emptyList())
        override fun observeFavorites(): Flow<List<FavoriteEntity>> = flow
        override fun observeFavoriteIds(): Flow<List<String>> = flow.map { it.map { f -> f.trackId } }
        override suspend fun addFavorite(favorite: FavoriteEntity) {
            map[favorite.trackId] = favorite
            flow.value = map.values.toList()
        }
        override suspend fun removeFavorite(trackId: String) {
            map.remove(trackId)
            flow.value = map.values.toList()
        }
        override suspend fun isFavorite(trackId: String): Boolean = trackId in map
    }

    private fun track(id: String, genre: String, localPath: String? = null) = Track(
        id = id,
        title = "Track $id",
        artist = "Artist $genre",
        artistId = "art_$genre",
        album = genre,
        albumId = "alb_$genre",
        durationMs = 180_000L,
        genre = genre,
        streamUrl = "https://stream.example.com/$id.mp3",
        isStreamable = true,
        localFilePath = localPath,
        sourceProvider = MusicSourceProvider.AUDIUS
    )

    @Test
    fun observeRecommendations_updatesLocallyWhenHistoryAndFavoritesChange() = runBlocking {
        val historyRepo = HistoryRepository(FakeHistoryDao())
        val favRepo = FavoritesRepository(FakeFavoriteDao())
        val recRepo = RecommendationRepository(historyRepo, favRepo)

        val t1 = track("t1", "Ambient", localPath = "/downloads/t1.mp3")
        val t2 = track("t2", "Ambient")
        val t3 = track("t3", "Rock")

        val catalogFlow = MutableStateFlow(listOf(t1, t2, t3))
        val onlineFlow = MutableStateFlow(true)
        val currentFlow = MutableStateFlow<Track?>(null)
        val favArtistsFlow = MutableStateFlow<Set<String>>(emptySet())

        val initial = recRepo.observeRecommendations(catalogFlow, onlineFlow, currentFlow, favArtistsFlow).first()
        assertTrue(initial.isColdStart)

        // Add favorite + effective listening locally
        favRepo.toggleFavorite(t1)
        historyRepo.recordEffectiveListening(t1, playedAtMs = 10_000L, listenDurationMs = 90_000L, lastPositionMs = 90_000L, wasSkipped = false)

        val updated = recRepo.observeRecommendations(catalogFlow, onlineFlow, currentFlow, favArtistsFlow).first()
        assertFalse(updated.isColdStart)
        assertTrue(updated.topGenres.contains("Ambient"))
        assertTrue(updated.byGenres.any { it.track.id == "t2" })

        // Go offline -> only downloaded track remains playable in recommendations
        onlineFlow.value = false
        val offline = recRepo.observeRecommendations(catalogFlow, onlineFlow, currentFlow, favArtistsFlow).first()
        assertEquals(listOf("t1"), offline.forYou.map { it.track.id })
    }
}
