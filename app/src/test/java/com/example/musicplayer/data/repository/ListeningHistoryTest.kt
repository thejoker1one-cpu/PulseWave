package com.example.musicplayer.data.repository

import com.example.musicplayer.data.local.dao.HistoryDao
import com.example.musicplayer.data.local.entities.ListeningHistoryEntity
import com.example.musicplayer.domain.model.ListeningHistoryItem
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningHistoryTest {

    class InMemoryHistoryDao : HistoryDao {
        private var seq = 1L
        private val items = mutableListOf<ListeningHistoryEntity>()
        private val flow = MutableStateFlow<List<ListeningHistoryEntity>>(emptyList())
        override fun observeRecentHistory(limit: Int): Flow<List<ListeningHistoryEntity>> = flow
        override suspend fun insertEvent(event: ListeningHistoryEntity) {
            items.add(0, event.copy(id = seq++))
            flow.value = items.toList()
        }
        override suspend fun getPlayCount(trackId: String): Int =
            items.count { it.trackId == trackId && !it.wasSkipped }
        override suspend fun clearHistory() {
            items.clear()
            flow.value = emptyList()
        }
    }

    private fun track(id: String, isDemo: Boolean = false) = Track(
        id = id,
        title = "Song $id",
        artist = "Artist",
        artistId = "a1",
        album = "Album",
        albumId = "alb1",
        durationMs = 200_000L,
        isDemo = isDemo,
        streamUrl = if (isDemo) "" else "https://stream.example.com/$id.mp3",
        isStreamable = !isDemo,
        sourceProvider = MusicSourceProvider.AUDIUS
    )

    @Test
    fun recordEffectiveListening_excludesDemoAndAccidentalShortOpens() = runBlocking {
        val dao = InMemoryHistoryDao()
        val repo = HistoryRepository(dao)

        // Demo track rejected
        assertFalse(repo.recordEffectiveListening(track("demo_1", isDemo = true), 1000L, 30_000L, 30_000L, false))
        // Accidental 1-second open rejected
        assertFalse(repo.recordEffectiveListening(track("t1"), 1000L, 1_500L, 1_500L, true))
        // Real 45-second listen recorded with exact duration and lastPosition
        assertTrue(repo.recordEffectiveListening(track("t1"), 5_000L, 45_000L, 62_000L, false))

        val list = repo.observeHistory().first()
        assertEquals(1, list.size)
        assertEquals("t1", list.first().trackId)
        assertEquals(45_000L, list.first().listenDurationMs)
        assertEquals(62_000L, list.first().lastPositionMs)

        repo.clearHistory()
        assertTrue(repo.observeHistory().first().isEmpty())
    }

    @Test
    fun groupByDate_groupsIntoTodayYesterdayAndOlderDates() {
        val now = 1_765_200_000_000L
        val oneDay = 24L * 60L * 60L * 1000L
        val items = listOf(
            ListeningHistoryItem(id = 1, trackId = "t1", playedAt = now - 10_000L, listenDurationMs = 60_000L),
            ListeningHistoryItem(id = 2, trackId = "t2", playedAt = now - oneDay, listenDurationMs = 80_000L),
            ListeningHistoryItem(id = 3, trackId = "t3", playedAt = now - (4 * oneDay), listenDurationMs = 90_000L)
        )

        val groups = HistoryRepository.groupByDate(items, nowMs = now)
        assertEquals(3, groups.size)
        assertEquals("Сегодня", groups[0].dateLabel)
        assertEquals("Вчера", groups[1].dateLabel)
    }
}
