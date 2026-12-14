package com.example.musicplayer.data.remote

import com.example.musicplayer.domain.model.MusicSourceProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineProvidersParserTest {

    @Test
    fun audiusParser_filtersGatedAndPreservesExactDownloadFlags() {
        val sampleJson = """
            {
              "data": [
                {
                  "id": "tr1",
                  "title": "Open Synthwave",
                  "duration": 210,
                  "genre": "Electronic",
                  "is_streamable": true,
                  "is_downloadable": true,
                  "is_stream_gated": false,
                  "is_download_gated": false,
                  "user": { "id": "u1", "name": "Nova" },
                  "artwork": { "480x480": "https://cdn.audius.co/art1.jpg" }
                },
                {
                  "id": "tr2",
                  "title": "Stream Only Beat",
                  "duration": 180,
                  "genre": "Hip-Hop",
                  "is_streamable": true,
                  "is_downloadable": false,
                  "user": { "id": "u2", "name": "Pulse" }
                },
                {
                  "id": "tr3",
                  "title": "Paywalled Exclusive",
                  "duration": 200,
                  "genre": "Pop",
                  "is_streamable": true,
                  "is_stream_gated": true,
                  "stream_conditions": { "usdc_purchase": { "price": 500 } },
                  "user": { "id": "u3", "name": "Locked" }
                }
              ]
            }
        """.trimIndent()

        val tracks = AudiusResponseParser.parseTracks(
            json = sampleJson,
            baseHost = "https://discoveryprovider.audius.co",
            appName = "PulseWave"
        )

        assertEquals(2, tracks.size)

        val t1 = tracks.first { it.id == "audius_tr1" }
        assertTrue(t1.isStreamable)
        assertTrue(t1.isDownloadable)
        assertEquals("https://discoveryprovider.audius.co/v1/tracks/tr1/stream?app_name=PulseWave", t1.streamUrl)
        assertEquals("https://discoveryprovider.audius.co/v1/tracks/tr1/download?app_name=PulseWave", t1.downloadUrl)
        assertEquals("https://cdn.audius.co/art1.jpg", t1.artworkUrl)
        assertEquals(MusicSourceProvider.AUDIUS, t1.sourceProvider)

        val t2 = tracks.first { it.id == "audius_tr2" }
        assertTrue(t2.isStreamable)
        assertFalse(t2.isDownloadable)
        assertNull(t2.downloadUrl)
    }

    @Test
    fun internetArchiveParser_skipsUnclearRightsAndResolvesVerifiedMp3() {
        val searchJson = """
            {
              "response": {
                "docs": [
                  {
                    "identifier": "cc_track_01",
                    "title": "Midnight Piano",
                    "creator": "Open Composer",
                    "licenseurl": "https://creativecommons.org/licenses/by/4.0/",
                    "subject": "Classical"
                  },
                  {
                    "identifier": "unclear_02",
                    "title": "No License Audio",
                    "creator": "Mystery"
                  }
                ]
              }
            }
        """.trimIndent()

        val docs = InternetArchiveParser.parseSearchDocs(searchJson)
        assertEquals(1, docs.size)
        assertEquals("cc_track_01", docs.first().identifier)

        val metadataJson = """
            {
              "metadata": {
                "licenseurl": "https://creativecommons.org/licenses/by/4.0/"
              },
              "files": [
                { "name": "cover.jpg", "format": "JPEG" },
                { "name": "01 Midnight Piano.mp3", "length": "205.5", "size": "4800000" }
              ]
            }
        """.trimIndent()

        val track = InternetArchiveParser.parseItemMetadataToTrack(docs.first(), metadataJson)
        assertNotNull(track)
        track!!
        assertEquals("archive_cc_track_01", track.id)
        assertEquals("https://archive.org/download/cc_track_01/01%20Midnight%20Piano.mp3", track.streamUrl)
        assertEquals(track.streamUrl, track.downloadUrl)
        assertTrue(track.isDownloadable)
        assertEquals("CC BY", track.licenseName)
        assertEquals(MusicSourceProvider.INTERNET_ARCHIVE, track.sourceProvider)
    }

    @Test
    fun jamendoParser_enforcesAudioDownloadAllowed() {
        val json = """
            {
              "results": [
                {
                  "id": "99",
                  "name": "Creative Breeze",
                  "artist_name": "Indie Band",
                  "artist_id": "12",
                  "album_name": "Open Skies",
                  "album_id": "44",
                  "duration": 195,
                  "audio": "https://mp3d.jamendo.com/track/99",
                  "audiodownload": "https://mp3d.jamendo.com/download/99",
                  "audiodownload_allowed": false,
                  "license_ccurl": "https://creativecommons.org/licenses/by-nc/3.0/"
                }
              ]
            }
        """.trimIndent()

        val tracks = JamendoResponseParser.parseTracks(json)
        assertEquals(1, tracks.size)
        assertFalse(tracks.first().isDownloadable)
        assertNull(tracks.first().downloadUrl)
        assertEquals(MusicSourceProvider.JAMENDO, tracks.first().sourceProvider)
    }
}
