package com.example.musicplayer.playback

import com.example.musicplayer.domain.model.SleepTimerMode
import com.example.musicplayer.domain.model.SleepTimerState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Persisted snapshot of an active sleep timer so state survives screen recreation,
 * app minimization, and process/ViewModel recreation.
 */
data class PersistedSleepTimer(
    val mode: SleepTimerMode = SleepTimerMode.OFF,
    val totalDurationMs: Long = 0L,
    val targetEndEpochMs: Long? = null
)

interface SleepTimerPersistence {
    suspend fun load(): PersistedSleepTimer
    suspend fun save(snapshot: PersistedSleepTimer)
    suspend fun clear()
}

object NoOpSleepTimerPersistence : SleepTimerPersistence {
    override suspend fun load(): PersistedSleepTimer = PersistedSleepTimer()
    override suspend fun save(snapshot: PersistedSleepTimer) = Unit
    override suspend fun clear() = Unit
}

/**
 * Wall-clock sleep timer controller integrated with the single Media3 PlaybackManager/MusicService.
 *
 * Features:
 * - Preset durations: 5, 10, 15, 30, 45, 60, 90 minutes.
 * - Custom duration (1..480 minutes).
 * - Stop after current track (`END_OF_TRACK`).
 * - Accurate wall-clock countdown (immune to Doze/timer drift when screen is off or minimized).
 * - Full state restoration after screen/component recreation.
 */
class SleepTimerController(
    private val persistence: SleepTimerPersistence = NoOpSleepTimerPersistence,
    private val nowMsProvider: () -> Long = { System.currentTimeMillis() },
    private val tickIntervalMs: Long = 1_000L,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    externalScope: CoroutineScope? = null
) {
    private val scope: CoroutineScope = externalScope ?: CoroutineScope(SupervisorJob() + dispatcher)
    private var countdownJob: Job? = null
    @Volatile
    private var onTimerExpiredCallback: (() -> Unit)? = null

    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    fun setOnTimerExpiredListener(listener: () -> Unit) {
        onTimerExpiredCallback = listener
    }

    /**
     * Restores persisted timer state after screen/component recreation.
     * If a countdown deadline already passed while inactive, clears it safely without ghost triggers.
     */
    suspend fun restorePersistedState() {
        val saved = runCatching { persistence.load() }.getOrDefault(PersistedSleepTimer())
        when (saved.mode) {
            SleepTimerMode.OFF -> {
                _state.value = SleepTimerState()
            }

            SleepTimerMode.END_OF_TRACK -> {
                countdownJob?.cancel()
                _state.value = SleepTimerState(mode = SleepTimerMode.END_OF_TRACK)
            }

            SleepTimerMode.COUNTDOWN -> {
                val target = saved.targetEndEpochMs
                val now = nowMsProvider()
                if (target == null || target <= now) {
                    persistence.clear()
                    _state.value = SleepTimerState()
                } else {
                    val remaining = (target - now).coerceAtLeast(0L)
                    _state.value = SleepTimerState(
                        mode = SleepTimerMode.COUNTDOWN,
                        totalDurationMs = saved.totalDurationMs.coerceAtLeast(remaining),
                        remainingMs = remaining,
                        targetEndEpochMs = target
                    )
                    launchWallClockTicker(target, saved.totalDurationMs.coerceAtLeast(remaining))
                }
            }
        }
    }

    fun startCountdownMinutes(minutes: Int): Boolean {
        if (minutes !in MIN_CUSTOM_MINUTES..MAX_CUSTOM_MINUTES) return false
        startCountdownMs(minutes * 60_000L)
        return true
    }

    fun startCountdownMs(durationMs: Long) {
        if (durationMs <= 0L) {
            cancel()
            return
        }
        countdownJob?.cancel()
        val now = nowMsProvider()
        val targetEnd = now + durationMs
        _state.value = SleepTimerState(
            mode = SleepTimerMode.COUNTDOWN,
            totalDurationMs = durationMs,
            remainingMs = durationMs,
            targetEndEpochMs = targetEnd
        )
        scope.launch(dispatcher) {
            persistence.save(
                PersistedSleepTimer(
                    mode = SleepTimerMode.COUNTDOWN,
                    totalDurationMs = durationMs,
                    targetEndEpochMs = targetEnd
                )
            )
        }
        launchWallClockTicker(targetEnd, durationMs)
    }

    fun setStopAfterCurrentTrack() {
        countdownJob?.cancel()
        countdownJob = null
        _state.value = SleepTimerState(mode = SleepTimerMode.END_OF_TRACK)
        scope.launch(dispatcher) {
            persistence.save(PersistedSleepTimer(mode = SleepTimerMode.END_OF_TRACK))
        }
    }

    /**
     * Called by PlaybackManager when the currently playing track finishes naturally.
     * Returns true if sleep timer intercepted playback and stopped it.
     */
    fun consumeEndOfTrackTrigger(): Boolean {
        if (_state.value.mode != SleepTimerMode.END_OF_TRACK) return false
        cancel()
        return true
    }

    fun cancel() {
        countdownJob?.cancel()
        countdownJob = null
        _state.value = SleepTimerState()
        scope.launch(dispatcher) {
            persistence.clear()
        }
    }

    /**
     * Evaluates wall-clock remaining time immediately (also helpful when returning from background
     * or in deterministic unit tests).
     */
    fun evaluateNow(): Boolean {
        val current = _state.value
        if (current.mode != SleepTimerMode.COUNTDOWN) return false
        val target = current.targetEndEpochMs ?: return false
        val remaining = (target - nowMsProvider()).coerceAtLeast(0L)
        if (remaining <= 0L) {
            triggerExpiration()
            return true
        }
        _state.value = current.copy(remainingMs = remaining)
        return false
    }

    private fun launchWallClockTicker(targetEndEpochMs: Long, totalDurationMs: Long) {
        countdownJob?.cancel()
        countdownJob = scope.launch(dispatcher) {
            while (isActive) {
                val remaining = (targetEndEpochMs - nowMsProvider()).coerceAtLeast(0L)
                if (remaining <= 0L) {
                    triggerExpiration()
                    break
                }
                _state.value = SleepTimerState(
                    mode = SleepTimerMode.COUNTDOWN,
                    totalDurationMs = totalDurationMs,
                    remainingMs = remaining,
                    targetEndEpochMs = targetEndEpochMs
                )
                delay(minOf(tickIntervalMs, remaining).coerceAtLeast(50L))
            }
        }
    }

    private fun triggerExpiration() {
        countdownJob?.cancel()
        countdownJob = null
        _state.value = SleepTimerState()
        scope.launch(dispatcher) {
            persistence.clear()
        }
        onTimerExpiredCallback?.invoke()
    }

    companion object {
        val PRESET_MINUTES = listOf(5, 10, 15, 30, 45, 60, 90)
        const val MIN_CUSTOM_MINUTES = 1
        const val MAX_CUSTOM_MINUTES = 480
    }
}
