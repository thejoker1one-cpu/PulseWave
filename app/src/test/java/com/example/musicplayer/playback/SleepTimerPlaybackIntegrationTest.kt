package com.example.musicplayer.playback

import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.RepeatMode
import com.example.musicplayer.domain.model.SleepTimerMode
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerPlaybackIntegrationTest {

    private fun track(id: String) = Track(
        id = id,
        title = "Track $id",
        artist = "Artist",
        artistId = "art",
        album = "Album",
        albumId = "alb",
        durationMs = 180_000L,
        streamUrl = "https://stream.example.com/$id.mp3",
        isStreamable = true,
        sourceProvider = MusicSourceProvider.AUDIUS
    )

    @Test
    fun countdownExpirationStopsPlaybackAndEndOfTrackPreventsAdvancingQueue() {
        var fakeNowMs = 5_000_000L
        var isPlaying = true
        var stopInvocations = 0

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val timer = SleepTimerController(
                nowMsProvider = { fakeNowMs },
                tickIntervalMs = 60_000L,
                dispatcher = Dispatchers.Unconfined,
                externalScope = scope
            )
            timer.setOnTimerExpiredListener {
                isPlaying = false
                stopInvocations++
            }

            // Case 1: Countdown expires while minimized / screen off (wall clock jumps forward)
            timer.startCountdownMinutes(10)
            assertTrue(timer.state.value.isActive)
            fakeNowMs += 10 * 60_000L
            assertTrue(timer.evaluateNow())
            assertFalse(isPlaying)
            assertEquals(1, stopInvocations)
            assertFalse(timer.state.value.isActive)

            // Case 2: END_OF_TRACK intercepts natural track completion before queue advances
            val queueManager = PlaybackQueueManager().apply {
                setRepeatMode(RepeatMode.ALL)
                setQueue(listOf(track("t1"), track("t2")), startIndex = 0)
            }
            isPlaying = true
            timer.setStopAfterCurrentTrack()
            assertEquals(SleepTimerMode.END_OF_TRACK, timer.state.value.mode)

            // Simulate handleTrackCompleted() check from PlaybackManager
            if (timer.consumeEndOfTrackTrigger()) {
                isPlaying = false
            } else {
                queueManager.moveToNext(userInitiated = false)
            }

            assertFalse(isPlaying)
            assertEquals("t1", queueManager.currentTrack?.id)
            assertFalse(timer.state.value.isActive)
        } finally {
            scope.cancel()
        }
    }
}
