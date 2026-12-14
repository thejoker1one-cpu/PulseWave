package com.example.musicplayer.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun parse_handlesStandardAndMultiTimestampLrcAndOffset() {
        val raw = """
            [ti:Test Song]
            [ar:Open Artist]
            [offset:500]
            [00:12.00] First line
            [00:16.50][00:45.250] Repeated chorus
            [00:20.00] Third line
        """.trimIndent()

        val parsed = LrcParser.parse(raw)

        assertTrue(parsed.isSynced)
        assertEquals(500L, parsed.offsetMs)
        assertEquals(4, parsed.lines.size)
        assertEquals(12_000L, parsed.lines[0].timestampMs)
        assertEquals("First line", parsed.lines[0].text)
        assertEquals(16_500L, parsed.lines[1].timestampMs)
        assertEquals("Repeated chorus", parsed.lines[1].text)
        assertEquals(20_000L, parsed.lines[2].timestampMs)
        assertEquals(45_250L, parsed.lines[3].timestampMs)

        // Active line calculation respects offset (+500ms shifts 11.6s -> 12.1s -> index 0)
        assertEquals(-1, LrcParser.findActiveLineIndex(parsed.lines, positionMs = 10_000L, offsetMs = 500L))
        assertEquals(0, LrcParser.findActiveLineIndex(parsed.lines, positionMs = 11_600L, offsetMs = 500L))
        assertEquals(2, LrcParser.findActiveLineIndex(parsed.lines, positionMs = 25_000L, offsetMs = 0L))
    }

    @Test
    fun parse_handlesPlainUnsyncedEmptyAndMalformedLrc() {
        val empty = LrcParser.parse("   \n  ")
        assertTrue(empty.isEmpty)
        assertFalse(empty.isSynced)

        val plain = LrcParser.parse("Line one without time\nLine two without time")
        assertFalse(plain.isSynced)
        assertEquals(2, plain.plainLines.size)
        assertTrue(plain.lines.isEmpty())

        // Invalid seconds (>= 60) must be ignored cleanly
        val malformed = LrcParser.parse("[00:99.00] Invalid timestamp")
        assertFalse(malformed.isSynced)
        assertTrue(malformed.lines.isEmpty())
    }

    @Test
    fun stampLineWithTimestamp_convertsPlainLineIntoSyncedLrc() {
        val raw = "Hello world\nSecond verse"
        val stamped = LrcParser.stampLineWithTimestamp(raw, lineIndex = 1, positionMs = 65_430L)
        assertEquals("Hello world\n[01:05.43] Second verse", stamped)
    }
}
