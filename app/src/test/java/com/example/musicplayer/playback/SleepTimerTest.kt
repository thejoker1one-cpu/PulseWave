package com.example.musicplayer.playback

import com.example.musicplayer.domain.model.SleepTimerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerTest {

    private class InMemorySleepTimerPersistence : SleepTimerPersistence {
        var snapshot: PersistedSleepTimer = PersistedSleepTimer()
        override suspend fun load(): PersistedSleepTimer = snapshot
        override suspend fun save(snapshot: PersistedSleepTimer) {
            this.snapshot = snapshot
        }
        override suspend fun clear() {
            snapshot = PersistedSleepTimer()
        }
    }

    @Test
    fun presetsCustomDurationCancelAndRecreationRestorationWorkAccurately() = runBlocking {
        assertEquals(listOf(5, 10, 15, 30, 45, 60, 90), SleepTimerController.PRESET_MINUTES)

        var fakeNowMs = 1_000_000L
        val persistence = InMemorySleepTimerPersistence()
        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var expiredCount = 0

        try {
            val controller1 = SleepTimerController(
                persistence = persistence,
                nowMsProvider = { fakeNowMs },
                tickIntervalMs = 60_000L,
                dispatcher = Dispatchers.Unconfined,
                externalScope = scope1
            )
            controller1.setOnTimerExpiredListener { expiredCount++ }

            // Reject invalid custom duration
            assertFalse(controller1.startCountdownMinutes(0))
            assertFalse(controller1.startCountdownMinutes(999))

            // Start 15-minute preset
            assertTrue(controller1.startCountdownMinutes(15))
            assertEquals(SleepTimerMode.COUNTDOWN, controller1.state.value.mode)
            assertEquals(15 * 60_000L, controller1.state.value.remainingMs)

            // Simulate component/screen recreation 5 minutes later
            fakeNowMs += 5 * 60_000L
            val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val controller2 = SleepTimerController(
                    persistence = persistence,
                    nowMsProvider = { fakeNowMs },
                    tickIntervalMs = 60_000L,
                    dispatcher = Dispatchers.Unconfined,
                    externalScope = scope2
                )
                controller2.setOnTimerExpiredListener { expiredCount++ }
                controller2.restorePersistedState()

                assertEquals(SleepTimerMode.COUNTDOWN, controller2.state.value.mode)
                assertEquals(10 * 60_000L, controller2.state.value.remainingMs)

                // Modify timer to custom 25 minutes, then cancel
                assertTrue(controller2.startCountdownMinutes(25))
                assertEquals(25 * 60_000L, controller2.state.value.remainingMs)

                controller2.cancel()
                assertFalse(controller2.state.value.isActive)
                assertEquals(SleepTimerMode.OFF, persistence.snapshot.mode)
                assertEquals(0, expiredCount)
            } finally {
                scope2.cancel()
            }
        } finally {
            scope1.cancel()
        }
    }
}
