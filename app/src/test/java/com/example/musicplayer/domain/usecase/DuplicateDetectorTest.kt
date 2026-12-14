package com.example.musicplayer.domain.usecase

import com.example.musicplayer.data.local.entities.DownloadedTrackEntity
import com.example.musicplayer.domain.model.DownloadStatus
import com.example.musicplayer.domain.model.DuplicateMatchType
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateDetectorTest {

    private fun track(id: String, title: String, artist: String) = Track(
        id = id,
        title = title,
        artist = artist,
        artistId = "art_$artist",
        album = "Album",
        albumId = "alb",
        durationMs = 180_000L,
        streamUrl = "https://stream.example.com/$id.mp3",
        isStreamable = true,
        isDownloadable = true,
        localFilePath = "/files/downloads/$id.mp3",
        sourceProvider = MusicSourceProvider.INTERNET_ARCHIVE
    )

    @Test
    fun detectsDuplicatesBySha256SourceIdAndMetadataExclusivelyAmongCompletedDownloads() {
        val entities = listOf(
            // Group 1: exact SHA-256 match
            DownloadedTrackEntity(
                trackId = "arc_1",
                localFilePath = "/files/downloads/arc_1.mp3",
                fileSizeBytes = 4_000_000L,
                downloadedAt = 100L,
                status = DownloadStatus.COMPLETED.name,
                checksumSha256 = "aaaa1111",
                sourceProvider = "internet_archive"
            ),
            DownloadedTrackEntity(
                trackId = "arc_1_alt",
                localFilePath = "/files/downloads/arc_1_alt.mp3",
                fileSizeBytes = 4_000_000L,
                downloadedAt = 200L,
                status = DownloadStatus.COMPLETED.name,
                checksumSha256 = "AAAA1111",
                sourceProvider = "internet_archive"
            ),
            // Group 2: same metadata + size (different hash)
            DownloadedTrackEntity(
                trackId = "aud_2a",
                localFilePath = "/files/downloads/aud_2a.mp3",
                fileSizeBytes = 3_200_000L,
                downloadedAt = 300L,
                status = DownloadStatus.COMPLETED.name,
                checksumSha256 = "bbbb2222",
                sourceProvider = "audius"
            ),
            DownloadedTrackEntity(
                trackId = "aud_2b",
                localFilePath = "/files/downloads/aud_2b.mp3",
                fileSizeBytes = 3_200_000L,
                downloadedAt = 400L,
                status = DownloadStatus.COMPLETED.name,
                checksumSha256 = "cccc3333",
                sourceProvider = "audius"
            ),
            // Ignored: FAILED download must never appear
            DownloadedTrackEntity(
                trackId = "arc_failed",
                localFilePath = "/files/downloads/arc_failed.mp3",
                fileSizeBytes = 4_000_000L,
                downloadedAt = 500L,
                status = DownloadStatus.FAILED.name,
                checksumSha256 = "aaaa1111",
                sourceProvider = "internet_archive"
            )
        )

        val tracksById = mapOf(
            "arc_1" to track("arc_1", "Symphony No. 5", "Beethoven"),
            "arc_1_alt" to track("arc_1_alt", "Symphony No. 5 Copy", "Beethoven"),
            "aud_2a" to track("aud_2a", "Midnight Echo", "Pulse Artist"),
            "aud_2b" to track("aud_2b", "Midnight Echo (HQ)", "Pulse Artist")
        )

        val groups = DownloadedDuplicateDetector.detectDuplicates(
            downloadedEntities = entities,
            tracksById = tracksById,
            activeQueueTrackIds = setOf("arc_1_alt"),
            favoriteTrackIds = setOf("aud_2a"),
            fileExistsChecker = { true }
        )

        assertEquals(2, groups.size)
        val shaGroup = groups.first { it.matchType == DuplicateMatchType.EXACT_SHA256 }
        assertEquals(2, shaGroup.items.size)
        // Active queue copy must be recommended to keep!
        assertEquals("arc_1_alt", shaGroup.recommendedKeepTrackId)
        assertTrue(shaGroup.items.first { it.trackId == "arc_1_alt" }.isInActiveQueue)

        val metaGroup = groups.first { it.matchType == DuplicateMatchType.SAME_METADATA_AND_SIZE }
        assertEquals(2, metaGroup.items.size)
        assertEquals("aud_2a", metaGroup.recommendedKeepTrackId)
    }
}
