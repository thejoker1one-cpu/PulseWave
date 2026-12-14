package com.example.musicplayer.ui

import com.example.musicplayer.data.remote.AudiusResponseParser
import com.example.musicplayer.domain.model.MusicSourceProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ArtistDetailViewModelTest {

    @Test
    fun artistParser_preservesRealMetadataAndNeverFabricatesMissingBioOrCountry() {
        val minimalArtistJson = """
            {
              "data": {
                "id": "u_42",
                "name": "Real Indie Producer",
                "bio": null,
                "location": "",
                "follower_count": 1240,
                "track_count": 8,
                "profile_picture": {
                  "480x480": "https://cdn.audius.co/u_42.jpg"
                }
              }
            }
        """.trimIndent()

        val artist = AudiusResponseParser.parseSingleUser(minimalArtistJson)
        assertNotNull(artist)
        artist!!
        assertEquals("audius_user_u_42", artist.id)
        assertEquals("Real Indie Producer", artist.name)
        assertEquals("", artist.bio)       // Must remain empty, NOT invented!
        assertEquals("", artist.country)   // Must remain empty, NOT invented!
        assertEquals("https://cdn.audius.co/u_42.jpg", artist.artworkUrl)
        assertEquals(1240, artist.followerCount)
        assertEquals(8, artist.trackCount)
        assertEquals(MusicSourceProvider.AUDIUS, artist.sourceProvider)
    }
}
