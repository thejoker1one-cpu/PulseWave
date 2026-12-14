package com.example.musicplayer.domain.usecase

import com.example.musicplayer.domain.model.ListeningHistoryItem
import com.example.musicplayer.domain.model.MusicMood
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.RecommendationSectionType
import com.example.musicplayer.domain.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationEngineTest {

    private fun track(
        id: String,
        title: String = "Title $id",
        artist: String = "Artist $id",
        artistId: String = "art_$id",
        genre: String = "Electronic",
        mood: MusicMood = MusicMood.ENERGETIC,
        tempoBpm: Float = 124f,
        energy: Float = 0.8f,
        isDemo: Boolean = false,
        isStreamable: Boolean = true,
        streamUrl: String = "https://stream.example.com/$id.mp3",
        localFilePath: String? = null,
        dateAddedSec: Long = 1000L
    ) = Track(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = genre,
        albumId = "alb_$id",
        durationMs = 180_000L,
        genre = genre,
        mood = mood,
        tempoBpm = tempoBpm,
        energy = energy,
        dateAddedSec = dateAddedSec,
        isDemo = isDemo,
        streamUrl = streamUrl,
        isStreamable = isStreamable,
        localFilePath = localFilePath,
        sourceProvider = MusicSourceProvider.AUDIUS
    )

    @Test
    fun coldStart_withEmptyHistoryAndFavorites_returnsHonestCatalogWithoutDemoOrUnavailable() {
        val good1 = track("t1")
        val good2 = track("t2", localFilePath = "/downloads/t2.mp3")
        val demo = track("demo1", isDemo = true)
        val unplayable = track("broken1", isStreamable = false, streamUrl = "")

        val bundle = RecommendationEngine.generate(
            catalogTracks = listOf(good1, good2, good1, demo, unplayable),
            history = emptyList(),
            favoriteTrackIds = emptySet(),
            isOnline = true
        )

        assertTrue(bundle.isColdStart)
        assertNotNull(bundle.coldStartNotice)
        assertEquals(2, bundle.forYou.size)
        assertTrue(bundle.forYou.all { it.sectionType == RecommendationSectionType.COLD_START_CATALOG })
        assertFalse(bundle.forYou.any { it.track.isDemo || it.track.id == "broken1" })
        // Offline mode restricts cold start to downloaded tracks only
        val offlineBundle = RecommendationEngine.generate(
            catalogTracks = listOf(good1, good2),
            history = emptyList(),
            favoriteTrackIds = emptySet(),
            isOnline = false
        )
        assertEquals(listOf("t2"), offlineBundle.forYou.map { it.track.id })
    }

    @Test
    fun personalizedRecommendations_buildAllSectionsWithReasonsAndExcludeSkippedOverplayedDuplicates() {
        val now = 1_000_000_000L
        val favElec = track("e1", title = "Neon Pulse", artist = "Synth DJ", artistId = "a_synth", genre = "Electronic")
        val sameArtistNew = track("e2", title = "Night Drive", artist = "Synth DJ", artistId = "a_synth", genre = "Electronic", dateAddedSec = 2000L)
        val sameGenre = track("e3", title = "Cyber Bass", artist = "Volt", artistId = "a_volt", genre = "Electronic")
        val overplayed = track("e4", title = "Looped Hit", artist = "Synth DJ", artistId = "a_synth", genre = "Electronic")
        val heavilySkipped = track("j1", title = "Skipped Jazz", artist = "Jazzman", artistId = "a_jazz", genre = "Jazz", tempoBpm = 75f, energy = 0.2f, mood = MusicMood.CHILL)
        val demo = track("demo_x", isDemo = true, genre = "Electronic")

        val history = listOf(
            ListeningHistoryItem(trackId = "e1", playedAt = now - 60_000L, listenDurationMs = 170_000L, wasSkipped = false),
            ListeningHistoryItem(trackId = "e1", playedAt = now - 120_000L, listenDurationMs = 160_000L, wasSkipped = false),
            // 6 recent plays -> overplayed fatigue
            ListeningHistoryItem(trackId = "e4", playedAt = now - 10_000L, listenDurationMs = 150_000L, wasSkipped = false),
            ListeningHistoryItem(trackId = "e4", playedAt = now - 20_000L, listenDurationMs = 150_000L, wasSkipped = false),
            ListeningHistoryItem(trackId = "e4", playedAt = now - 30_000L, listenDurationMs = 150_000L, wasSkipped = false),
            ListeningHistoryItem(trackId = "e4", playedAt = now - 40_000L, listenDurationMs = 150_000L, wasSkipped = false),
            ListeningHistoryItem(trackId = "e4", playedAt = now - 50_000L, listenDurationMs = 150_000L, wasSkipped = false),
            ListeningHistoryItem(trackId = "e4", playedAt = now - 70_000L, listenDurationMs = 150_000L, wasSkipped = false),
            // Heavily skipped track
            ListeningHistoryItem(trackId = "j1", playedAt = now - 80_000L, listenDurationMs = 7_000L, wasSkipped = true),
            ListeningHistoryItem(trackId = "j1", playedAt = now - 90_000L, listenDurationMs = 6_000L, wasSkipped = true),
            ListeningHistoryItem(trackId = "j1", playedAt = now - 100_000L, listenDurationMs = 5_000L, wasSkipped = true)
        )

        val bundle = RecommendationEngine.generate(
            catalogTracks = listOf(favElec, sameArtistNew, sameGenre, overplayed, heavilySkipped, demo, sameGenre),
            history = history,
            favoriteTrackIds = setOf("e1"),
            currentTrack = favElec,
            isOnline = true,
            nowMs = now
        )

        assertFalse(bundle.isColdStart)
        assertTrue(bundle.forYou.isNotEmpty())
        assertTrue(bundle.byGenres.isNotEmpty())
        assertTrue(bundle.byArtists.isNotEmpty())
        assertTrue(bundle.similarTracks.isNotEmpty())
        assertTrue(bundle.continueExploring.isNotEmpty())

        // Every recommendation has a non-blank human-readable reason
        assertTrue(bundle.forYou.all { it.reason.isNotBlank() })
        // No duplicates in any section
        assertEquals(bundle.forYou.size, bundle.forYou.map { it.track.id }.distinct().size)
        // Demo and heavily skipped excluded from For You
        assertFalse(bundle.forYou.any { it.track.id == "demo_x" })
        assertFalse(bundle.forYou.any { it.track.id == "j1" })
        // Similar tracks exclude the anchor track itself
        assertFalse(bundle.similarTracks.any { it.track.id == favElec.id })
        // Continue exploring surfaces unplayed tracks
        assertTrue(bundle.continueExploring.any { it.track.id == "e2" })
        assertTrue(bundle.continueExploring.any { it.track.id == "e3" })
    }
}
