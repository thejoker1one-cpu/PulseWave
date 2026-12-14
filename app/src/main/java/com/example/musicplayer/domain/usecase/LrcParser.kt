package com.example.musicplayer.domain.usecase

import com.example.musicplayer.domain.model.LyricLine
import java.util.Locale

data class ParsedLyrics(
    val lines: List<LyricLine>,
    val plainLines: List<String>,
    val isSynced: Boolean,
    val offsetMs: Long = 0L
) {
    val isEmpty: Boolean
        get() = lines.isEmpty() && plainLines.isEmpty()
}

/**
 * Pure LRC parser & synchronizer supporting:
 * - `[mm:ss.xx]`, `[mm:ss.xxx]`, `[mm:ss:xx]`, `[mm:ss]`
 * - Multi-timestamp lines like `[00:12.00][01:05.50] Chorus`
 * - `[offset:±ms]` header tag
 * - Plain unsynced lyrics fallback
 * - Manual line stamping to convert plain lyrics into synced LRC
 */
object LrcParser {

    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_REGEX = Regex("""^\[offset:([+-]?\d+)]$""", RegexOption.IGNORE_CASE)
    private val META_TAG_REGEX = Regex("""^\[(ti|ar|al|au|by|re|ve|length):.*]$""", RegexOption.IGNORE_CASE)

    fun parse(rawText: String?): ParsedLyrics {
        if (rawText.isNullOrBlank()) {
            return ParsedLyrics(emptyList(), emptyList(), isSynced = false, offsetMs = 0L)
        }

        val syncedLines = mutableListOf<LyricLine>()
        val plainLines = mutableListOf<String>()
        var headerOffsetMs = 0L

        rawText.lineSequence().forEach { originalLine ->
            val trimmed = originalLine.trim()
            if (trimmed.isEmpty()) return@forEach

            val offsetMatch = OFFSET_REGEX.matchEntire(trimmed)
            if (offsetMatch != null) {
                headerOffsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                return@forEach
            }

            if (META_TAG_REGEX.matches(trimmed)) {
                return@forEach
            }

            val matches = TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val lyricText = TIMESTAMP_REGEX.replace(trimmed, "").trim()
                for (match in matches) {
                    val timestampMs = matchToMillis(match) ?: continue
                    if (lyricText.isNotEmpty()) {
                        syncedLines.add(LyricLine(timestampMs = timestampMs, text = lyricText))
                    }
                }
            } else {
                plainLines.add(trimmed)
            }
        }

        return if (syncedLines.isNotEmpty()) {
            val sorted = syncedLines.sortedBy { it.timestampMs }
            ParsedLyrics(
                lines = sorted,
                plainLines = sorted.map { it.text },
                isSynced = true,
                offsetMs = headerOffsetMs
            )
        } else {
            ParsedLyrics(
                lines = emptyList(),
                plainLines = plainLines,
                isSynced = false,
                offsetMs = headerOffsetMs
            )
        }
    }

    /**
     * Returns the index of the active lyric line for the given playback position,
     * or -1 if playback is before the first timestamp or lyrics are empty.
     */
    fun findActiveLineIndex(
        lines: List<LyricLine>,
        positionMs: Long,
        offsetMs: Long = 0L
    ): Int {
        if (lines.isEmpty()) return -1
        val adjustedPosition = positionMs + offsetMs
        var active = -1
        for (i in lines.indices) {
            if (lines[i].timestampMs <= adjustedPosition) {
                active = i
            } else {
                break
            }
        }
        return active
    }

    fun formatTimestamp(timeMs: Long): String {
        val safe = timeMs.coerceAtLeast(0L)
        val minutes = safe / 60_000L
        val seconds = (safe % 60_000L) / 1_000L
        val centiseconds = (safe % 1_000L) / 10L
        return String.format(Locale.US, "[%02d:%02d.%02d]", minutes, seconds, centiseconds)
    }

    /**
     * Stamps or updates a timestamp on the specified line index of raw text for manual syncing.
     */
    fun stampLineWithTimestamp(rawText: String, lineIndex: Int, positionMs: Long): String {
        val lines = rawText.lines().toMutableList()
        if (lineIndex !in lines.indices) return rawText
        val cleanContent = TIMESTAMP_REGEX.replace(lines[lineIndex], "").trim()
        if (cleanContent.isEmpty()) return rawText
        lines[lineIndex] = "${formatTimestamp(positionMs)} $cleanContent"
        return lines.joinToString("\n")
    }

    private fun matchToMillis(match: MatchResult): Long? {
        val minutes = match.groupValues[1].toLongOrNull() ?: return null
        val seconds = match.groupValues[2].toLongOrNull() ?: return null
        if (seconds >= 60L) return null
        val fracRaw = match.groupValues[3]
        val millis = when (fracRaw.length) {
            0 -> 0L
            1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
            2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
            else -> fracRaw.take(3).toLongOrNull() ?: 0L
        }
        return minutes * 60_000L + seconds * 1_000L + millis
    }
}
