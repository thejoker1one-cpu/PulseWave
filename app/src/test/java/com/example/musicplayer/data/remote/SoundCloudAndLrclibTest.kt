package com.example.musicplayer.data.remote

import com.example.musicplayer.domain.model.MusicSourceProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundCloudAndLrclibTest {

    @Test
    fun soundCloudParser_keepsPlayableTracksAndFiltersBlockedOrPreviewTracks() {
        val json = """
            {
              "collection": [
                {
                  "id": 9001,
                  "title": "Summer Anthem",
                  "duration": 215000,
                  "access": "playable",
                  "streamable": true,
                  "downloadable": true,
                  "stream_url": "https://api.soundcloud.com/tracks/9001/stream",
                  "download_url": "https://api.soundcloud.com/tracks/9001/download",
                  "genre": "Pop",
                  "artwork_url": "https://i1.sndcdn.com/artworks-1-large.jpg",
                  "user": { "id": 55, "username": "Top Star" }
                },
                {
                  "id": 9002,
                  "title": "Blocked Track",
                  "duration": 200000,
                  "access": "blocked",
                  "streamable": false,
                  "stream_url": "https://api.soundcloud.com/tracks/9002/stream",
                  "user": { "id": 56, "username": "Label" }
                },
                {
                  "id": 9003,
                  "title": "Go+ Preview Only",
                  "duration": 30000,
                  "access": "preview",
                  "streamable": true,
                  "stream_url": "https://api.soundcloud.com/tracks/9003/stream",
                  "user": { "id": 57, "username": "Pro" }
                }
              ]
            }
        """.trimIndent()

        val tracks = SoundCloudResponseParser.parseTracks(json, oauthToken = "tok123")
        assertEquals(1, tracks.size)
        val t = tracks.first()
        assertEquals("sc_9001", t.id)
        assertEquals(MusicSourceProvider.SOUNDCLOUD, t.sourceProvider)
        assertTrue(t.isStreamable)
        assertTrue(t.isDownloadable)
        assertTrue(t.streamUrl.contains("oauth_token=tok123"))
        assertTrue(t.artworkUrl?.contains("-t500x500") == true)
    }

    @Test
    fun lrclibParser_cleansNoiseTagsSplitsEmbeddedArtistAndPicksSyncedCandidate() {
        val (cleanTitle, cleanArtist) = LrclibResponseParser.cleanQueryMetadata(
            rawTitle = "The Weeknd - Blinding Lights (Official Audio) [Prod. Max]",
            rawArtist = "Audius Artist"
        )
        assertEquals("Blinding Lights", cleanTitle)
        assertEquals("The Weeknd", cleanArtist)

        val candidatesJson = """
            [
              {
                "id": 1,
                "trackName": "Blinding Lights",
                "artistName": "The Weeknd",
                "albumName": "After Hours",
                "duration": 200.0,
                "plainLyrics": "Plain only",
                "syncedLyrics": null
              },
              {
                "id": 2,
                "trackName": "Blinding Lights",
                "artistName": "The Weeknd",
                "albumName": "After Hours",
                "duration": 201.0,
                "plainLyrics": "Plain",
                "syncedLyrics": "[00:27.00] I've been tryna call\n[00:30.00] I've been on my own"
              }
            ]
        """.trimIndent()

        val parsed = LrclibResponseParser.parseSearchList(candidatesJson)
        assertEquals(2, parsed.size)
        val best = LrclibResponseParser.pickBestCandidate(parsed, cleanTitle, cleanArtist, 200)
        assertNotNull(best)
        assertEquals(2L, best!!.id)
        assertTrue(best.hasSynced)

        val res = LrclibResponseParser.candidateToResult(best)
        assertTrue(res is LyricsLookupResult.Found && res.isSynced)
        assertFalse(parsed.first().hasSynced)
    }

    @Test
    fun deezerParser_parsesGlobalWorldHitsWithOfficialCoversAndPreviewStreams() {
        val json = """
            {
              "data": [
                {
                  "id": 3135556,
                  "title": "Harder, Better, Faster, Stronger",
                  "title_short": "Harder, Better, Faster, Stronger",
                  "duration": 224,
                  "preview": "https://cdns-preview-d.dzcdn.net/stream/sample.mp3",
                  "artist": { "id": 27, "name": "Daft Punk", "picture_big": "https://e-cdns-images.dzcdn.net/images/artist/daft.jpg" },
                  "album": { "id": 302127, "title": "Discovery", "cover_xl": "https://e-cdns-images.dzcdn.net/images/cover/discovery.jpg" }
                }
              ]
            }
        """.trimIndent()

        val tracks = DeezerResponseParser.parseTracks(json)
        assertEquals(1, tracks.size)
        val t = tracks.first()
        assertEquals("deezer_3135556", t.id)
        assertEquals("Daft Punk", t.artist)
        assertEquals("Discovery", t.album)
        assertEquals(MusicSourceProvider.DEEZER, t.sourceProvider)
        assertTrue(t.isStreamable)
        assertFalse(t.isDownloadable)
        assertTrue(t.artworkUrl?.contains("discovery.jpg") == true)
    }
}
