package com.example.musicplayer.playback

import com.example.musicplayer.data.repository.HistoryRepository
import com.example.musicplayer.data.repository.ListeningHistoryTest
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackHistoryIntegrationTest {

    private fun track(id: String, isDemo: Boolean = false) = Track(
        id = id,
        title = "Track $id",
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
    fun sessionTracker_ignoresCardOpenAndSeeksAndRecordsSingleRealPlaybackSession() = runBlocking {
        var now = 100_000L
        val tracker = ListeningSessionTracker(clockMs = { now })
        val historyDao = ListeningHistoryTest.InMemoryHistoryDao()
        val historyRepo = HistoryRepository(historyDao)

        val t1 = track("audius_1")
        val t2 = track("archive_2")
        val demo = track("demo_9", isDemo = true)

        // 1. Opening a track without actually playing must produce ZERO history
        assertNull(tracker.onTrackSelected(t1))
        now += 15_000L
        assertNull(tracker.flushIfEligible())

        // 2. Real playback starts -> user seeks multiple times -> ZERO duplicate history entries
        tracker.onPlayingChanged(isPlaying = true, currentPositionMs = 0L)
        now += 12_000L
        tracker.onSeek(newPositionMs = 45_000L)
        now += 18_000L
        tracker.onSeek(newPositionMs = 90_000L)
        now += 10_000L
        tracker.onPositionUpdated(100_000L)

        // 3. Switching to track 2 commits Track 1 ONCE with 40s listened and lastPosition = 100s
        val completed1 = tracker.onTrackSelected(t2)
        assertNotNull(completed1)
        historyRepo.recordEffectiveListening(
            track = completed1!!.track,
            playedAtMs = completed1.startedAtMs,
            listenDurationMs = completed1.listenDurationMs,
            lastPositionMs = completed1.lastPositionMs,
            wasSkipped = completed1.wasSkipped
        )

        // 4. Demo track never tracked
        assertNull(tracker.onTrackSelected(demo))
        now += 20_000L
        assertNull(tracker.finishCurrentSession())

        val stored = historyRepo.observeHistory().first()
        assertEquals(1, stored.size)
        assertEquals("audius_1", stored.first().trackId)
        assertEquals(40_000L, stored.first().listenDurationMs)
        assertEquals(100_000L, stored.first().lastPositionMs)
    }
}
