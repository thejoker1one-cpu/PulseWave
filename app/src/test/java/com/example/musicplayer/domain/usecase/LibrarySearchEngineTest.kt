package com.example.musicplayer.domain.usecase

import com.example.musicplayer.domain.model.Album
import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Playlist
import com.example.musicplayer.domain.model.RegionTag
import com.example.musicplayer.domain.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySearchEngineTest {

    private val sampleTracks = listOf(
        Track(
            id = "audius_1",
            title = "Neon Horizon",
            artist = "Nova Beats",
            artistId = "audius_user_1",
            album = "Electronic",
            albumId = "alb_1",
            durationMs = 240_000L,
            genre = "Electronic",
            streamUrl = "https://discoveryprovider.audius.co/v1/tracks/1/stream?app_name=PulseWave",
            localFilePath = "/data/user/0/com.example.musicplayer/files/downloads/audius_1.mp3",
            isStreamable = true,
            isDownloadable = true,
            sourceProvider = MusicSourceProvider.AUDIUS
        ),
        Track(
            id = "archive_2",
            title = "Acoustic Steppe",
            artist = "Open Ensemble",
            artistId = "archive_artist_2",
            album = "Public Domain Sessions",
            albumId = "alb_2",
            durationMs = 180_000L,
            genre = "Classical",
            streamUrl = "https://archive.org/download/item2/track.mp3",
            localFilePath = null,
            isStreamable = true,
            isDownloadable = true,
            sourceProvider = MusicSourceProvider.INTERNET_ARCHIVE
        )
    )

    private val sampleArtists = listOf(
        Artist(
            id = "audius_user_1",
            name = "Nova Beats",
            country = "",
            genre = "Electronic",
            bio = "",
            region = RegionTag.WORLD,
            sourceProvider = MusicSourceProvider.AUDIUS
        )
    )

    private val sampleAlbums = listOf(
        Album(
            id = "alb_2",
            title = "Public Domain Sessions",
            artistName = "Open Ensemble",
            artistId = "archive_artist_2",
            year = 0,
            trackCount = 1
        )
    )

    private val samplePlaylists = listOf(
        Playlist(id = 1L, name = "Focus Mix", description = "Open tracks", trackIds = listOf("audius_1"))
    )

    @Test
    fun search_matchesOnlineArtistTracksAndAlbums() {
        val results = LibrarySearchEngine.search(
            query = "Nova",
            filter = SearchFilter.ALL,
            tracks = sampleTracks,
            artists = sampleArtists,
            albums = sampleAlbums,
            playlists = samplePlaylists
        )

        assertFalse(results.isEmpty)
        assertTrue(results.artists.any { it.name == "Nova Beats" })
        assertTrue(results.tracks.any { it.artist == "Nova Beats" })
    }

    @Test
    fun search_respectsCategoryFilter() {
        val artistsOnly = LibrarySearchEngine.search(
            query = "Nova",
            filter = SearchFilter.ARTISTS,
            tracks = sampleTracks,
            artists = sampleArtists,
            albums = sampleAlbums,
            playlists = samplePlaylists
        )

        assertTrue(artistsOnly.artists.isNotEmpty())
        assertTrue(artistsOnly.tracks.isEmpty())
        assertTrue(artistsOnly.albums.isEmpty())
        assertTrue(artistsOnly.playlists.isEmpty())
    }

    @Test
    fun filterAndSortTracks_sortsByDurationAndFiltersOfflineOnly() {
        val sortedByDuration = LibrarySearchEngine.filterAndSortTracks(
            tracks = sampleTracks,
            sourceFilter = SourceFilter.ALL,
            sortOption = TrackSortOption.DURATION_DESC
        )
        assertEquals("audius_1", sortedByDuration.first().id)

        val offlineOnly = LibrarySearchEngine.filterAndSortTracks(
            tracks = sampleTracks,
            sourceFilter = SourceFilter.OFFLINE_ONLY,
            sortOption = TrackSortOption.TITLE_ASC
        )
        assertEquals(1, offlineOnly.size)
        assertEquals("audius_1", offlineOnly.first().id)
    }
}
