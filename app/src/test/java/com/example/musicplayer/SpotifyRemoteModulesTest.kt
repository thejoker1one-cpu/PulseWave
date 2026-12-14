package com.example.musicplayer

import com.example.musicplayer.data.remote.LrclibResponseParser
import com.example.musicplayer.data.remote.SpotifyAuthManager
import com.example.musicplayer.data.remote.SpotifyResponseParser
import com.example.musicplayer.playback.SpotifyConnectParser
import com.example.musicplayer.utils.AppLogger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyRemoteModulesTest {

    @Test
    fun parseUserProfile_extractsFullProfileAndSubscriptionTier() {
        val json = """
            {
              "id": "u_12345",
              "display_name": "Alex Student",
              "email": "alex@example.com",
              "country": "KZ",
              "product": "student",
              "followers": { "total": 42 },
              "images": [
                { "url": "https://i.scdn.co/image/avatar_large" }
              ]
            }
        """.trimIndent()

        val profile = SpotifyAuthManager.parseUserProfile(json)
        assertNotNull(profile)
        assertEquals("u_12345", profile!!.id)
        assertEquals("Alex Student", profile.displayName)
        assertEquals("alex@example.com", profile.email)
        assertEquals("KZ", profile.country)
        assertEquals("Spotify Premium Student", profile.subscriptionLabel)
        assertEquals("https://i.scdn.co/image/avatar_large", profile.avatarUrl)
        assertEquals(42, profile.followersCount)
    }

    @Test
    fun parseDevices_parsesSpotifyConnectDevicesAndLabels() {
        val json = """
            {
              "devices": [
                {
                  "id": "dev_phone_1",
                  "is_active": true,
                  "is_restricted": false,
                  "name": "Galaxy S24",
                  "type": "Smartphone",
                  "volume_percent": 75
                },
                {
                  "id": "dev_pc_2",
                  "is_active": false,
                  "is_restricted": false,
                  "name": "MacBook Pro",
                  "type": "Computer",
                  "volume_percent": 50
                }
              ]
            }
        """.trimIndent()

        val devices = SpotifyConnectParser.parseDevices(json)
        assertEquals(2, devices.size)
        assertTrue(devices[0].isActive)
        assertEquals("Galaxy S24", devices[0].name)
        assertEquals("Смартфон", devices[0].typeLabelRu)
        assertEquals(75, devices[0].volumePercent)

        assertFalse(devices[1].isActive)
        assertEquals("Компьютер", devices[1].typeLabelRu)
    }

    @Test
    fun parseLiveStatus_extractsDeviceAndPlaybackContext() {
        val json = """
            {
              "is_playing": true,
              "progress_ms": 62500,
              "device": {
                "id": "dev_1",
                "is_active": true,
                "name": "Pixel 9",
                "type": "Smartphone",
                "volume_percent": 80
              },
              "context": {
                "type": "album",
                "uri": "spotify:album:4yP0hdKOZPNshxUOjY0cZj"
              },
              "item": {
                "id": "0VjIjW4GlUZAMYd2vXMi3b",
                "name": "Blinding Lights",
                "duration_ms": 200040,
                "album": { "name": "After Hours" }
              }
            }
        """.trimIndent()

        val status = SpotifyConnectParser.parseLiveStatus(json)
        assertNotNull(status)
        assertTrue(status!!.isPlaying)
        assertEquals(62500L, status.positionMs)
        assertEquals(200040L, status.durationMs)
        assertEquals("spotify_0VjIjW4GlUZAMYd2vXMi3b", status.trackSpotifyId)
        assertEquals("Pixel 9", status.activeDevice?.name)
        assertEquals("ИЗ АЛЬБОМА", status.context?.headerLabelRu)
        assertEquals("After Hours", status.context?.title)
    }

    @Test
    fun parseExtendedSpotifyCatalog_parsesNewReleasesSavedAlbumsFollowedArtistsPlaylistsAndPodcasts() {
        val newReleasesJson = """
            {
              "albums": {
                "items": [
                  {
                    "id": "alb_new_1",
                    "name": "Hurry Up Tomorrow",
                    "release_date": "2025-01-31",
                    "total_tracks": 22,
                    "artists": [{ "id": "art_1", "name": "The Weeknd" }],
                    "images": [{ "url": "https://i.scdn.co/image/new1" }]
                  }
                ]
              }
            }
        """.trimIndent()

        val savedAlbumsJson = """
            {
              "items": [
                {
                  "album": {
                    "id": "alb_saved_1",
                    "name": "Random Access Memories",
                    "release_date": "2013-05-17",
                    "total_tracks": 13,
                    "artists": [{ "id": "art_dp", "name": "Daft Punk" }],
                    "images": [{ "url": "https://i.scdn.co/image/ram" }]
                  }
                }
              ]
            }
        """.trimIndent()

        val followedArtistsJson = """
            {
              "artists": {
                "items": [
                  {
                    "id": "art_1",
                    "name": "The Weeknd",
                    "followers": { "total": 98000000 },
                    "genres": ["pop"],
                    "images": [{ "url": "https://i.scdn.co/image/wknd" }]
                  }
                ]
              }
            }
        """.trimIndent()

        val playlistsJson = """
            {
              "items": [
                {
                  "id": "pl_1",
                  "name": "Night Drive Mix",
                  "description": "Synthwave & Pop",
                  "owner": { "display_name": "Alex" },
                  "tracks": { "total": 34 },
                  "uri": "spotify:playlist:pl_1",
                  "images": [{ "url": "https://i.scdn.co/image/pl1" }]
                }
              ]
            }
        """.trimIndent()

        val showsSearchJson = """
            {
              "shows": {
                "items": [
                  {
                    "id": "show_1",
                    "name": "Tech & Music Daily",
                    "publisher": "Audio Studio",
                    "description": "Weekly stories",
                    "total_episodes": 120,
                    "uri": "spotify:show:show_1",
                    "images": [{ "url": "https://i.scdn.co/image/show1" }]
                  }
                ]
              }
            }
        """.trimIndent()

        val newReleases = SpotifyResponseParser.parseNewReleasesAlbums(newReleasesJson)
        assertEquals(1, newReleases.size)
        assertEquals("spotify_alb_alb_new_1", newReleases[0].id)
        assertEquals(2025, newReleases[0].year)

        val savedAlbums = SpotifyResponseParser.parseSavedAlbums(savedAlbumsJson)
        assertEquals(1, savedAlbums.size)
        assertEquals("Random Access Memories", savedAlbums[0].title)

        val followed = SpotifyResponseParser.parseFollowedArtists(followedArtistsJson)
        assertEquals(1, followed.size)
        assertEquals("The Weeknd", followed[0].name)

        val playlists = SpotifyResponseParser.parseUserPlaylists(playlistsJson)
        assertEquals(1, playlists.size)
        assertEquals("Night Drive Mix", playlists[0].name)
        assertEquals(34, playlists[0].trackCount)

        val shows = SpotifyResponseParser.parseSearchShows(showsSearchJson)
        assertEquals(1, shows.size)
        assertEquals("Tech & Music Daily", shows[0].name)
        assertEquals(120, shows[0].totalEpisodes)
    }

    @Test
    fun appLogger_masksBearerTokensSafely() {
        val masked = AppLogger.maskSensitive("Request failed with Authorization: Bearer secret_token_123.abc")
        assertFalse(masked.contains("secret_token_123"))
        assertTrue(masked.contains("Bearer ***"))
    }

    @Test
    fun normalizeSearchQuery_handlesSlashedAndRussianGenresCleanly() {
        assertEquals("hip hop rap hits", SpotifyResponseParser.normalizeSearchQuery("Hip-Hop/Rap"))
        assertEquals("rnb soul hits", SpotifyResponseParser.normalizeSearchQuery("R&B/Soul"))
        assertEquals("hip hop rap hits", SpotifyResponseParser.normalizeSearchQuery("Рэп"))
        assertEquals("electronic dance hits", SpotifyResponseParser.normalizeSearchQuery("Электроника"))
        assertEquals("lofi chill beats", SpotifyResponseParser.normalizeSearchQuery("Lo-Fi"))
        assertEquals("deep focus study instrumental", SpotifyResponseParser.normalizeSearchQuery("genre:Focus"))
        assertEquals("The Weeknd", SpotifyResponseParser.normalizeSearchQuery("The Weeknd"))
    }

    @Test
    fun parseArtistAlbums_parsesDiscographyItems() {
        val json = """
            {
              "items": [
                {
                  "id": "alb_ah",
                  "name": "After Hours",
                  "release_date": "2020-03-20",
                  "total_tracks": 14,
                  "artists": [{ "id": "art_w", "name": "The Weeknd" }],
                  "images": [{ "url": "https://i.scdn.co/image/ah" }]
                }
              ]
            }
        """.trimIndent()

        val albums = SpotifyResponseParser.parseArtistAlbums(json)
        assertEquals(1, albums.size)
        assertEquals("After Hours", albums[0].title)
        assertEquals(14, albums[0].trackCount)
        assertEquals(2020, albums[0].year)
    }

    @Test
    fun lrclibCleanMetadata_preservesSpotifyArtistOnRemasterAndEditionTitles() {
        val (title1, artist1) = LrclibResponseParser.cleanQueryMetadata(
            "Bohemian Rhapsody - Remastered 2011",
            "Queen"
        )
        assertEquals("Bohemian Rhapsody", title1)
        assertEquals("Queen", artist1)

        val (title2, artist2) = LrclibResponseParser.cleanQueryMetadata(
            "Starboy - Radio Edit",
            "The Weeknd"
        )
        assertEquals("Starboy", title2)
        assertEquals("The Weeknd", artist2)

        val (title3, artist3) = LrclibResponseParser.cleanQueryMetadata(
            "Daft Punk - Instant Crush",
            "SoundCloud Artist"
        )
        assertEquals("Instant Crush", title3)
        assertEquals("Daft Punk", artist3)
    }

    @Test
    fun parseLiveStatus_hydratesFullCurrentTrackFromSpotifyPlayerState() {
        val json = """
            {
              "is_playing": true,
              "progress_ms": 45000,
              "item": {
                "id": "track_xyz",
                "uri": "spotify:track:track_xyz",
                "name": "Save Your Tears",
                "duration_ms": 215626,
                "is_local": false,
                "artists": [{ "id": "art_w", "name": "The Weeknd" }],
                "album": {
                  "id": "alb_ah",
                  "name": "After Hours",
                  "images": [{ "url": "https://i.scdn.co/image/ah_cover" }]
                }
              }
            }
        """.trimIndent()

        val status = SpotifyConnectParser.parseLiveStatus(json)
        val track = status?.currentTrack
        assertNotNull(track)
        assertEquals("spotify_track_xyz", track!!.id)
        assertEquals("Save Your Tears", track.title)
        assertEquals("The Weeknd", track.artist)
        assertEquals("After Hours", track.album)
        assertEquals("https://i.scdn.co/image/ah_cover", track.artworkUrl)
    }
}
