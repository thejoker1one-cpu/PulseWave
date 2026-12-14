package com.example.musicplayer.data.repository

import com.example.musicplayer.data.local.dao.FavoriteDao
import com.example.musicplayer.data.local.entities.FavoriteEntity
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

class FavoritesRepositoryTest {

    private class InMemoryFavoriteDao : FavoriteDao {
        private val map = linkedMapOf<String, FavoriteEntity>()
        private val flow = MutableStateFlow<List<FavoriteEntity>>(emptyList())
        override fun observeFavorites(): Flow<List<FavoriteEntity>> = flow
        override fun observeFavoriteIds(): Flow<List<String>> = flow.map { list -> list.map { it.trackId } }
        override suspend fun addFavorite(favorite: FavoriteEntity) {
            map[favorite.trackId] = favorite
            flow.value = map.values.sortedByDescending { it.addedAt }
        }
        override suspend fun removeFavorite(trackId: String) {
            map.remove(trackId)
            flow.value = map.values.sortedByDescending { it.addedAt }
        }
        override suspend fun isFavorite(trackId: String): Boolean = map.containsKey(trackId)
    }

    private fun track(id: String, title: String, isDemo: Boolean = false) = Track(
        id = id,
        title = title,
        artist = "Artist",
        artistId = "art_1",
        album = "Album",
        albumId = "alb_1",
        durationMs = 180_000L,
        isDemo = isDemo,
        streamUrl = if (isDemo) "" else "https://stream.example.com/$id.mp3",
        isStreamable = !isDemo,
        sourceProvider = MusicSourceProvider.AUDIUS
    )

    @Test
    fun favorites_togglePersistsUniquelyRejectsDemoAndSortsByDateOrTitle() = runBlocking {
        val dao = InMemoryFavoriteDao()
        val repo = FavoritesRepository(dao)

        val zTrack = track("t_z", "Zeta Song")
        val aTrack = track("t_a", "Alpha Song")
        val demoTrack = track("demo_x", "Demo Song", isDemo = true)

        assertTrue(repo.toggleFavorite(zTrack))
        Thread.sleep(15)
        assertTrue(repo.toggleFavorite(aTrack))
        assertFalse(repo.toggleFavorite(demoTrack))

        // Simulate restart with fresh repo backed by same Room DAO
        val restarted = FavoritesRepository(dao)
        val ids = restarted.favoriteTrackIds.first()
        assertEquals(setOf("t_z", "t_a"), ids)
        assertFalse(ids.contains("demo_x"))

        val addedAt = restarted.favoriteAddedAtMap.first()
        val byDate = FavoritesRepository.sortFavorites(listOf(zTrack, aTrack), addedAt, FavoritesSortOption.DATE_ADDED_DESC)
        assertEquals("t_a", byDate.first().id)

        val byTitle = FavoritesRepository.sortFavorites(listOf(zTrack, aTrack), addedAt, FavoritesSortOption.TITLE_ASC)
        assertEquals("t_a", byTitle.first().id)

        // Toggle removes favorite
        assertFalse(restarted.toggleFavorite(aTrack))
        assertEquals(setOf("t_z"), restarted.favoriteTrackIds.first())
    }
}
