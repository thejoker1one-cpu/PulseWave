package com.example.musicplayer.data.remote

import com.example.musicplayer.domain.model.MusicSourceProvider
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyIntegrationTest {

    @Test
    fun pkceChallengeAndAuthUrl_followOfficialSpotifyOAuth2Spec() = runBlocking {
        val verifier = SpotifyAuthManager.generateCodeVerifier()
        assertTrue(verifier.length in 43..128)
        val challenge = SpotifyAuthManager.generateCodeChallenge(verifier)
        assertTrue(challenge.isNotBlank())
        assertFalse(challenge.contains("="))

        val auth = SpotifyAuthManager(
            httpClient = OkHttpClient(),
            clientIdProvider = { "test_client_id_123" }
        )
        val url = auth.buildAuthorizationUrl()
        assertNotNull(url)
        assertTrue(url!!.startsWith("https://accounts.spotify.com/authorize?"))
        assertTrue(url.contains("client_id=test_client_id_123"))
        assertTrue(url.contains("code_challenge_method=S256"))
        assertTrue(url.contains("redirect_uri=pulsewave%3A%2F%2Fcallback"))
    }

    @Test
    fun spotifyResponseParser_parsesSearchTracksAndArtists() {
        val json = """
            {
              "tracks": {
                "items": [
                  {
                    "id": "0VjIjW4GlUZAMYd2vXMi3b",
                    "name": "Blinding Lights",
                    "duration_ms": 200040,
                    "is_local": false,
                    "uri": "spotify:track:0VjIjW4GlUZAMYd2vXMi3b",
                    "artists": [
                      { "id": "1Xyo4u8uXC1ZmMpatF05PJ", "name": "The Weeknd" }
                    ],
                    "album": {
                      "id": "4yP0hdKOZPNshxUOjY0cZj",
                      "name": "After Hours",
                      "images": [
                        { "url": "https://i.scdn.co/image/ab67616d0000b2738863bc11d2aa12b54f5aeb36" }
                      ]
                    }
                  }
                ]
              },
              "artists": {
                "items": [
                  {
                    "id": "1Xyo4u8uXC1ZmMpatF05PJ",
                    "name": "The Weeknd",
                    "followers": { "total": 92000000 },
                    "genres": ["canadian pop"],
                    "images": [
                      { "url": "https://i.scdn.co/image/weeknd.jpg" }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val tracks = SpotifyResponseParser.parseSearchTracks(json)
        assertEquals(1, tracks.size)
        val t = tracks.first()
        assertEquals("spotify_0VjIjW4GlUZAMYd2vXMi3b", t.id)
        assertEquals("Blinding Lights", t.title)
        assertEquals("The Weeknd", t.artist)
        assertEquals("After Hours", t.album)
        assertEquals("spotify:track:0VjIjW4GlUZAMYd2vXMi3b", t.streamUrl)
        assertEquals(MusicSourceProvider.SPOTIFY, t.sourceProvider)
        assertTrue(t.isStreamable)
        assertFalse(t.isDownloadable)

        val artists = SpotifyResponseParser.parseSearchArtists(json)
        assertEquals(1, artists.size)
        assertEquals("spotify_artist_1Xyo4u8uXC1ZmMpatF05PJ", artists.first().id)
        assertEquals("The Weeknd", artists.first().name)
    }
}
