package com.example.musicplayer.playback

import com.example.musicplayer.domain.model.RepeatMode
import com.example.musicplayer.domain.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PlaybackQueueManagerTest {

    private fun testTracks(count: Int = 4): List<Track> = (1..count).map { i ->
        Track(
            id = "local_$i",
            title = "Track $i",
            artist = "Artist $i",
            artistId = "art_$i",
            album = "Album $i",
            albumId = "alb_$i",
            durationMs = 180_000L,
            contentUri = "content://media/external/audio/media/$i",
            isDemo = false
        )
    }

    @Test
    fun setQueue_andNextPrevious_followSequentialOrder() {
        val manager = PlaybackQueueManager()
        val tracks = testTracks(3)

        val first = manager.setQueue(tracks, startIndex = 0)
        assertEquals("local_1", first?.id)

        val second = manager.moveToNext(userInitiated = true)
        assertEquals("local_2", second?.id)

        val third = manager.moveToNext(userInitiated = true)
        assertEquals("local_3", third?.id)

        // RepeatMode.OFF ends cleanly at last track
        assertNull(manager.moveToNext(userInitiated = true))
        assertEquals(2, manager.currentIndex)

        // Previous when position > 3000ms restarts current track
        val restart = manager.moveToPrevious(currentPositionMs = 12_000L)
        assertTrue(restart is PlaybackQueueManager.PreviousResult.RestartCurrent)
        assertEquals("local_3", (restart as PlaybackQueueManager.PreviousResult.RestartCurrent).track.id)

        // Previous when position <= 3000ms moves back
        val back = manager.moveToPrevious(currentPositionMs = 500L)
        assertTrue(back is PlaybackQueueManager.PreviousResult.MovedTo)
        assertEquals("local_2", (back as PlaybackQueueManager.PreviousResult.MovedTo).track.id)
    }

    @Test
    fun repeatModes_allAndOneBehaveCorrectly() {
        val manager = PlaybackQueueManager()
        val tracks = testTracks(2)
        manager.setQueue(tracks, startIndex = 1)

        // Repeat ALL wraps from last track back to first
        manager.setRepeatMode(RepeatMode.ALL)
        val wrapped = manager.moveToNext(userInitiated = false)
        assertEquals("local_1", wrapped?.id)

        // Previous from index 0 wraps to last in RepeatMode.ALL
        val prevWrapped = manager.moveToPrevious(currentPositionMs = 0L)
        assertTrue(prevWrapped is PlaybackQueueManager.PreviousResult.MovedTo)
        assertEquals("local_2", (prevWrapped as PlaybackQueueManager.PreviousResult.MovedTo).track.id)

        // Repeat ONE repeats the same track on natural completion
        manager.setRepeatMode(RepeatMode.ONE)
        val repeated = manager.moveToNext(userInitiated = false)
        assertEquals("local_2", repeated?.id)
    }

    @Test
    fun shuffleMode_keepsCurrentTrackAndVisitsAllItems() {
        val manager = PlaybackQueueManager(random = Random(42))
        val tracks = testTracks(5)
        manager.setQueue(tracks, startIndex = 0)

        assertTrue(manager.toggleShuffle())
        assertEquals("local_1", manager.currentTrack?.id)

        val visited = mutableSetOf(manager.currentTrack!!.id)
        repeat(4) {
            val next = manager.moveToNext(userInitiated = true)
            assertNotNull(next)
            visited.add(next!!.id)
        }
        assertEquals(5, visited.size)
        assertNull(manager.moveToNext(userInitiated = false))

        assertFalse(manager.toggleShuffle())
    }

    @Test
    fun queueMutations_addRemoveAndMovePreserveCurrentTrack() {
        val manager = PlaybackQueueManager()
        val tracks = testTracks(3)
        manager.setQueue(tracks, startIndex = 1) // local_2 is current

        val extra = testTracks(4).last()
        manager.addToQueue(extra)
        assertEquals(4, manager.queue.size)
        assertEquals("local_2", manager.currentTrack?.id)

        // Move current track from index 1 to index 3
        assertTrue(manager.moveItem(1, 3))
        assertEquals(3, manager.currentIndex)
        assertEquals("local_2", manager.currentTrack?.id)

        // Remove item before current shifts currentIndex cleanly
        assertTrue(manager.removeAt(0))
        assertEquals(2, manager.currentIndex)
        assertEquals("local_2", manager.currentTrack?.id)
    }

    @Test
    fun emptyQueue_handlesAllOperationsSafely() {
        val manager = PlaybackQueueManager()
        assertNull(manager.setQueue(emptyList(), 0))
        assertNull(manager.moveToNext())
        assertEquals(PlaybackQueueManager.PreviousResult.Empty, manager.moveToPrevious())
        assertFalse(manager.removeAt(0))
        assertFalse(manager.moveItem(0, 1))
    }
}
