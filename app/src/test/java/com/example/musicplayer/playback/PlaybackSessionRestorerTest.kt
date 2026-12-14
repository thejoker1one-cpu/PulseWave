package com.example.musicplayer.playback

import com.example.musicplayer.domain.model.AppSettings
import com.example.musicplayer.domain.model.RepeatMode
import com.example.musicplayer.domain.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackSessionRestorerTest {

    private val localTracks = listOf(
        Track(
            id = "local_10",
            title = "Morning Drive",
            artist = "Artist A",
            artistId = "a",
            album = "Album A",
            albumId = "aa",
            durationMs = 200_000L,
            contentUri = "content://media/external/audio/media/10",
            isDemo = false
        ),
        Track(
            id = "local_20",
            title = "Night Pulse",
            artist = "Artist B",
            artistId = "b",
            album = "Album B",
            albumId = "bb",
            durationMs = 150_000L,
            contentUri = "content://media/external/audio/media/20",
            isDemo = false
        )
    )

    @Test
    fun resolve_restoresSavedTrackPositionModesWithoutAutoplay() {
        val saved = AppSettings(
            lastTrackId = "local_20",
            lastPositionMs = 74_500L,
            shuffleEnabled = true,
            repeatMode = RepeatMode.ALL,
            playerVolume = 0.75f
        )

        val restored = PlaybackSessionRestorer.resolve(saved, localTracks)

        assertNotNull(restored)
        restored!!
        assertEquals("local_20", restored.track.id)
        assertEquals(1, restored.startIndex)
        assertEquals(74_500L, restored.positionMs)
        assertEquals(true, restored.shuffleEnabled)
        assertEquals(RepeatMode.ALL, restored.repeatMode)
        assertEquals(0.75f, restored.volume, 0.001f)
        assertFalse(restored.shouldAutoStart)
    }

    @Test
    fun resolve_clampsOutOfRangePositionToTrackDuration() {
        val saved = AppSettings(
            lastTrackId = "local_20",
            lastPositionMs = 999_999L
        )

        val restored = PlaybackSessionRestorer.resolve(saved, localTracks)
        assertNotNull(restored)
        assertEquals(150_000L, restored!!.positionMs)
    }

    @Test
    fun resolve_returnsNullForEmptyLibraryDeletedTrackOrDemoTrack() {
        val settings = AppSettings(lastTrackId = "local_20", lastPositionMs = 10_000L)
        assertNull(PlaybackSessionRestorer.resolve(settings, emptyList()))

        val deletedSettings = AppSettings(lastTrackId = "local_999", lastPositionMs = 10_000L)
        assertNull(PlaybackSessionRestorer.resolve(deletedSettings, localTracks))

        val demoTrack = localTracks.first().copy(id = "demo_1", isDemo = true, contentUri = "")
        val demoSettings = AppSettings(lastTrackId = "demo_1", lastPositionMs = 5_000L)
        assertNull(PlaybackSessionRestorer.resolve(demoSettings, listOf(demoTrack)))
    }
}
