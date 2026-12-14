package com.example.musicplayer.playback

import com.example.musicplayer.data.repository.HistoryRepository
import com.example.musicplayer.domain.model.Track

data class CompletedListeningSession(
    val track: Track,
    val startedAtMs: Long,
    val listenDurationMs: Long,
    val lastPositionMs: Long,
    val wasSkipped: Boolean
)

/**
 * Pure playback session tracker that prevents duplicate or accidental listening history records.
 *
 * Rules:
 * - Simply opening a track card or remaining paused NEVER produces a listening event.
 * - Seeking within the same track updates `lastPositionMs` without creating duplicate rows.
 * - DEMO tracks are never tracked.
 * - Accumulates real wall-clock playback duration while `isPlaying == true` and emits AT MOST ONE
 *   [CompletedListeningSession] when the session ends (track switch, completion, or release)
 *   provided real listened time met the effective threshold (>= 5s or >= 50% of short track).
 */
class ListeningSessionTracker(
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private var activeTrack: Track? = null
    private var sessionStartedAtMs: Long = 0L
    private var playingSinceMs: Long? = null
    private var accumulatedListenMs: Long = 0L
    private var lastPositionMs: Long = 0L
    private var alreadyCommitted: Boolean = false

    /**
     * Starts tracking a newly selected track, flushing the previous session if it met the threshold.
     */
    fun onTrackSelected(track: Track, initialPositionMs: Long = 0L): CompletedListeningSession? {
        val previous = if (activeTrack?.id != track.id) {
            finishCurrentSession(wasCompletedNaturally = false)
        } else {
            null
        }

        if (track.isDemo || !track.hasPlayableMedia) {
            clearInternal()
            return previous
        }

        if (activeTrack?.id != track.id) {
            activeTrack = track
            sessionStartedAtMs = clockMs()
            playingSinceMs = null
            accumulatedListenMs = 0L
            lastPositionMs = initialPositionMs.coerceAtLeast(0L)
            alreadyCommitted = false
        }
        return previous
    }

    fun onPlayingChanged(isPlaying: Boolean, currentPositionMs: Long) {
        if (activeTrack == null) return
        val now = clockMs()
        lastPositionMs = currentPositionMs.coerceAtLeast(0L)
        if (isPlaying) {
            if (playingSinceMs == null) {
                playingSinceMs = now
            }
        } else {
            val started = playingSinceMs
            if (started != null) {
                accumulatedListenMs += (now - started).coerceAtLeast(0L)
                playingSinceMs = null
            }
        }
    }

    fun onPositionUpdated(currentPositionMs: Long) {
        if (activeTrack == null) return
        lastPositionMs = currentPositionMs.coerceAtLeast(0L)
    }

    fun onSeek(newPositionMs: Long) {
        if (activeTrack == null) return
        // Seeking never emits a new history entry; only updates tracked position
        lastPositionMs = newPositionMs.coerceAtLeast(0L)
    }

    fun onTrackCompleted(): CompletedListeningSession? {
        val track = activeTrack ?: return null
        lastPositionMs = track.durationMs.coerceAtLeast(lastPositionMs)
        return finishCurrentSession(wasCompletedNaturally = true)
    }

    /**
     * Commits the current session if threshold is met (e.g. when pausing/stopping or releasing player).
     */
    fun flushIfEligible(wasCompletedNaturally: Boolean = false): CompletedListeningSession? {
        val track = activeTrack ?: return null
        if (alreadyCommitted) return null
        val now = clockMs()
        val ongoing = playingSinceMs?.let { (now - it).coerceAtLeast(0L) } ?: 0L
        val totalListened = accumulatedListenMs + ongoing
        val threshold = HistoryRepository.effectiveMinThresholdMs(track.durationMs)
        if (totalListened < threshold) return null

        alreadyCommitted = true
        val skipped = !wasCompletedNaturally && track.durationMs > 0L && totalListened < (track.durationMs * 0.75).toLong()
        return CompletedListeningSession(
            track = track,
            startedAtMs = sessionStartedAtMs,
            listenDurationMs = totalListened,
            lastPositionMs = lastPositionMs,
            wasSkipped = skipped
        )
    }

    fun finishCurrentSession(wasCompletedNaturally: Boolean = false): CompletedListeningSession? {
        val committed = flushIfEligible(wasCompletedNaturally)
        clearInternal()
        return committed
    }

    private fun clearInternal() {
        activeTrack = null
        sessionStartedAtMs = 0L
        playingSinceMs = null
        accumulatedListenMs = 0L
        lastPositionMs = 0L
        alreadyCommitted = false
    }
}
