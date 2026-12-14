package com.example.musicplayer.data.repository

import com.example.musicplayer.data.local.dao.HistoryDao
import com.example.musicplayer.data.local.entities.ListeningHistoryEntity
import com.example.musicplayer.domain.model.ListeningHistoryItem
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class HistoryDateGroup(
    val dateLabel: String,
    val items: List<ListeningHistoryItem>
)

/**
 * Dedicated repository for factual listening history persisted in Room.
 * Excludes DEMO tracks and accidental card taps below the effective listen threshold.
 */
class HistoryRepository(
    private val historyDao: HistoryDao
) {
    fun observeHistory(limit: Int = 100): Flow<List<ListeningHistoryItem>> =
        historyDao.observeRecentHistory(limit).map { entities ->
            entities.map { entity ->
                ListeningHistoryItem(
                    id = entity.id,
                    trackId = entity.trackId,
                    playedAt = entity.playedAt,
                    listenDurationMs = entity.listenDurationMs,
                    lastPositionMs = entity.lastPositionMs,
                    wasSkipped = entity.wasSkipped
                )
            }
        }

    suspend fun recordEffectiveListening(
        track: Track,
        playedAtMs: Long,
        listenDurationMs: Long,
        lastPositionMs: Long,
        wasSkipped: Boolean
    ): Boolean {
        if (track.isDemo || !track.hasPlayableMedia) return false
        val minRequired = effectiveMinThresholdMs(track.durationMs)
        if (listenDurationMs < minRequired) return false

        historyDao.insertEvent(
            ListeningHistoryEntity(
                trackId = track.id,
                playedAt = playedAtMs,
                listenDurationMs = listenDurationMs,
                lastPositionMs = lastPositionMs.coerceAtLeast(0L),
                wasSkipped = wasSkipped
            )
        )
        return true
    }

    suspend fun clearHistory() {
        historyDao.clearHistory()
    }

    companion object {
        const val MIN_EFFECTIVE_LISTEN_MS = 5_000L

        fun effectiveMinThresholdMs(trackDurationMs: Long): Long {
            return if (trackDurationMs in 1L until MIN_EFFECTIVE_LISTEN_MS * 2) {
                (trackDurationMs / 2L).coerceAtLeast(1_000L)
            } else {
                MIN_EFFECTIVE_LISTEN_MS
            }
        }

        fun groupByDate(
            items: List<ListeningHistoryItem>,
            nowMs: Long = System.currentTimeMillis(),
            locale: Locale = Locale.forLanguageTag("ru")
        ): List<HistoryDateGroup> {
            if (items.isEmpty()) return emptyList()
            val todayKey = dayKey(nowMs)
            val yesterdayKey = dayKey(nowMs - 24L * 60L * 60L * 1000L)
            val dateFormat = SimpleDateFormat("d MMM yyyy", locale)

            return items
                .sortedByDescending { it.playedAt }
                .groupBy { dayKey(it.playedAt) }
                .map { (key, groupedItems) ->
                    val label = when (key) {
                        todayKey -> "Сегодня"
                        yesterdayKey -> "Вчера"
                        else -> dateFormat.format(Date(groupedItems.first().playedAt))
                    }
                    HistoryDateGroup(dateLabel = label, items = groupedItems)
                }
        }

        private fun dayKey(timestampMs: Long): String {
            val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
            return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
        }
    }
}
