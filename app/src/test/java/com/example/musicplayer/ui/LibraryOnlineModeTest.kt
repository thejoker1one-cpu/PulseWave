package com.example.musicplayer.ui

import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.usecase.LibraryCategory
import com.example.musicplayer.domain.usecase.LibrarySearchEngine
import com.example.musicplayer.domain.usecase.SourceFilter
import com.example.musicplayer.domain.usecase.TrackSortOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryOnlineModeTest {

    @Test
    fun libraryCategories_replaceLocalPhoneFilesWithOnlineAndDownloads() {
        val names = LibraryCategory.entries.map { it.name }.toSet()
        assertFalse(names.contains("LOCAL_FILES"))
        assertTrue(names.contains("ALL_SONGS"))
        assertTrue(names.contains("DOWNLOADS"))
        assertTrue(names.contains("PLAYLISTS"))
        assertTrue(names.contains("FAVORITES"))
    }

    @Test
    fun sourceFilter_separatesOfflineDownloadsAndOnlineStreams() {
        val downloaded = Track(
            id = "t1",
            title = "Saved Track",
            artist = "Artist A",
            artistId = "a",
            album = "Album",
            albumId = "alb",
            durationMs = 200_000L,
            streamUrl = "https://stream.example.com/1.mp3",
            localFilePath = "/files/downloads/t1.mp3",
            isStreamable = true,
            isDownloadable = true,
            sourceProvider = MusicSourceProvider.INTERNET_ARCHIVE
        )
        val onlineOnly = Track(
            id = "t2",
            title = "Stream Only Track",
            artist = "Artist B",
            artistId = "b",
            album = "Electronic",
            albumId = "alb2",
            durationMs = 150_000L,
            streamUrl = "https://stream.example.com/2.mp3",
            localFilePath = null,
            isStreamable = true,
            isDownloadable = false,
            sourceProvider = MusicSourceProvider.AUDIUS
        )

        val offlineList = LibrarySearchEngine.filterAndSortTracks(
            tracks = listOf(downloaded, onlineOnly),
            sourceFilter = SourceFilter.OFFLINE_ONLY,
            sortOption = TrackSortOption.TITLE_ASC
        )
        assertEquals(1, offlineList.size)
        assertEquals("t1", offlineList.first().id)

        val onlineList = LibrarySearchEngine.filterAndSortTracks(
            tracks = listOf(downloaded, onlineOnly),
            sourceFilter = SourceFilter.ONLINE_ONLY,
            sortOption = TrackSortOption.TITLE_ASC
        )
        assertEquals(2, onlineList.size)
    }
}
