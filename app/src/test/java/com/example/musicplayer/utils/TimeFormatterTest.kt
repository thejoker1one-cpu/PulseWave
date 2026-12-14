package com.example.musicplayer.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatterTest {
    @Test
    fun formatDuration_formatsMinutesAndSeconds() {
        assertEquals("0:00", TimeFormatter.formatDuration(0L))
        assertEquals("3:05", TimeFormatter.formatDuration(185_000L))
        assertEquals("1:01:09", TimeFormatter.formatDuration(3_669_000L))
    }
}
