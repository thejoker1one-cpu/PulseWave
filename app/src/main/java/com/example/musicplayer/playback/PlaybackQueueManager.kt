package com.example.musicplayer.playback

import com.example.musicplayer.domain.model.RepeatMode
import com.example.musicplayer.domain.model.Track
import kotlin.random.Random

/**
 * Pure, deterministic playback queue manager supporting:
 * - Add / remove / reorder tracks in queue
 * - Sequential and Shuffle navigation
 * - Repeat modes: OFF, ALL, ONE
 * - Restarting track on Previous when position > 3 seconds
 */
class PlaybackQueueManager(
    private val random: Random = Random.Default
) {
    private val _queue = mutableListOf<Track>()
    val queue: List<Track> get() = _queue.toList()

    var currentIndex: Int = -1
        private set

    var shuffleEnabled: Boolean = false
        private set

    var repeatMode: RepeatMode = RepeatMode.OFF
        private set

    private var shuffleOrder: MutableList<Int> = mutableListOf()

    val currentTrack: Track?
        get() = _queue.getOrNull(currentIndex)

    fun setQueue(tracks: List<Track>, startIndex: Int = 0): Track? {
        _queue.clear()
        _queue.addAll(tracks)
        if (_queue.isEmpty()) {
            currentIndex = -1
            shuffleOrder.clear()
            return null
        }
        currentIndex = startIndex.coerceIn(0, _queue.lastIndex)
        rebuildShuffleOrder(keepCurrentFirst = true)
        return currentTrack
    }

    fun jumpTo(index: Int): Track? {
        if (index !in _queue.indices) return null
        currentIndex = index
        return currentTrack
    }

    fun addToQueue(track: Track): Int {
        _queue.add(track)
        val newIndex = _queue.lastIndex
        if (currentIndex == -1) {
            currentIndex = 0
        }
        if (shuffleEnabled) {
            shuffleOrder.add(newIndex)
        }
        return newIndex
    }

    fun removeAt(index: Int): Boolean {
        if (index !in _queue.indices) return false
        _queue.removeAt(index)
        if (_queue.isEmpty()) {
            currentIndex = -1
            shuffleOrder.clear()
            return true
        }
        currentIndex = when {
            index < currentIndex -> currentIndex - 1
            index == currentIndex -> currentIndex.coerceAtMost(_queue.lastIndex)
            else -> currentIndex
        }
        rebuildShuffleOrder(keepCurrentFirst = true)
        return true
    }

    fun moveItem(fromIndex: Int, toIndex: Int): Boolean {
        if (fromIndex !in _queue.indices || toIndex !in _queue.indices || fromIndex == toIndex) {
            return false
        }
        val currentId = currentTrack?.id
        val moved = _queue.removeAt(fromIndex)
        _queue.add(toIndex, moved)
        if (currentId != null) {
            currentIndex = _queue.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        }
        rebuildShuffleOrder(keepCurrentFirst = true)
        return true
    }

    fun setShuffle(enabled: Boolean) {
        if (shuffleEnabled == enabled) return
        shuffleEnabled = enabled
        if (enabled) {
            rebuildShuffleOrder(keepCurrentFirst = true)
        } else {
            shuffleOrder.clear()
        }
    }

    fun toggleShuffle(): Boolean {
        setShuffle(!shuffleEnabled)
        return shuffleEnabled
    }

    fun setRepeatMode(mode: RepeatMode) {
        repeatMode = mode
    }

    fun cycleRepeatMode(): RepeatMode {
        repeatMode = when (repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        return repeatMode
    }

    /**
     * Computes and moves to the next track index.
     * Returns null when the queue has reached its end with RepeatMode.OFF.
     */
    fun moveToNext(userInitiated: Boolean = true): Track? {
        if (_queue.isEmpty()) return null
        if (!userInitiated && repeatMode == RepeatMode.ONE) {
            return currentTrack
        }

        val nextIdx = if (shuffleEnabled && _queue.size > 1) {
            ensureShuffleOrderValid()
            val pos = shuffleOrder.indexOf(currentIndex)
            when {
                pos in 0 until shuffleOrder.lastIndex -> shuffleOrder[pos + 1]
                repeatMode == RepeatMode.ALL -> shuffleOrder.first()
                userInitiated && repeatMode == RepeatMode.ONE -> shuffleOrder[(pos + 1) % shuffleOrder.size]
                else -> null
            }
        } else {
            when {
                currentIndex < _queue.lastIndex -> currentIndex + 1
                repeatMode == RepeatMode.ALL -> 0
                userInitiated && repeatMode == RepeatMode.ONE -> 0
                else -> null
            }
        }

        return if (nextIdx != null) {
            currentIndex = nextIdx
            currentTrack
        } else {
            null
        }
    }

    /**
     * Moves to the previous track index, or signals restart when currentPositionMs > 3000ms.
     */
    fun moveToPrevious(currentPositionMs: Long = 0L): PreviousResult {
        if (_queue.isEmpty()) return PreviousResult.Empty
        if (currentPositionMs > RESTART_THRESHOLD_MS) {
            return PreviousResult.RestartCurrent(currentTrack!!)
        }

        val prevIdx = if (shuffleEnabled && _queue.size > 1) {
            ensureShuffleOrderValid()
            val pos = shuffleOrder.indexOf(currentIndex)
            when {
                pos > 0 -> shuffleOrder[pos - 1]
                repeatMode == RepeatMode.ALL -> shuffleOrder.last()
                else -> shuffleOrder.first()
            }
        } else {
            when {
                currentIndex > 0 -> currentIndex - 1
                repeatMode == RepeatMode.ALL -> _queue.lastIndex
                else -> 0
            }
        }

        currentIndex = prevIdx
        return PreviousResult.MovedTo(currentTrack!!)
    }

    private fun rebuildShuffleOrder(keepCurrentFirst: Boolean) {
        if (!shuffleEnabled || _queue.isEmpty()) {
            shuffleOrder.clear()
            return
        }
        val indices = _queue.indices.toMutableList()
        if (keepCurrentFirst && currentIndex in indices) {
            indices.remove(currentIndex)
            indices.shuffle(random)
            shuffleOrder = (listOf(currentIndex) + indices).toMutableList()
        } else {
            indices.shuffle(random)
            shuffleOrder = indices
        }
    }

    private fun ensureShuffleOrderValid() {
        if (shuffleOrder.size != _queue.size || currentIndex !in shuffleOrder) {
            rebuildShuffleOrder(keepCurrentFirst = true)
        }
    }

    sealed interface PreviousResult {
        data object Empty : PreviousResult
        data class RestartCurrent(val track: Track) : PreviousResult
        data class MovedTo(val track: Track) : PreviousResult
    }

    companion object {
        const val RESTART_THRESHOLD_MS = 3_000L
    }
}
