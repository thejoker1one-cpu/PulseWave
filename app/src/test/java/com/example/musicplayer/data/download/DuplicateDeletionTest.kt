package com.example.musicplayer.data.download

import com.example.musicplayer.domain.model.DownloadedDuplicateGroup
import com.example.musicplayer.domain.model.DownloadedDuplicateItem
import com.example.musicplayer.domain.model.DuplicateDeleteResult
import com.example.musicplayer.domain.model.DuplicateMatchType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateDeletionTest {

    private fun sampleGroup(): DownloadedDuplicateGroup {
        val item1 = DownloadedDuplicateItem(
            trackId = "dl_1",
            track = null,
            title = "Echoes",
            artist = "Nova",
            localFilePath = "/files/downloads/dl_1.mp3",
            fileSizeBytes = 2_500_000L,
            checksumSha256 = "hash123",
            sourceProvider = "internet_archive",
            downloadedAt = 100L
        )
        val item2 = item1.copy(
            trackId = "dl_2",
            localFilePath = "/files/downloads/dl_2.mp3",
            downloadedAt = 200L
        )
        return DownloadedDuplicateGroup(
            groupId = "sha256_hash123",
            matchType = DuplicateMatchType.EXACT_SHA256,
            matchReason = "Идентичный SHA-256",
            items = listOf(item1, item2),
            recommendedKeepTrackId = "dl_1"
        )
    }

    @Test
    fun blocksDeletingLastRemainingCopyAndBlocksActiveQueueFiles() = runBlocking {
        val deletedIds = mutableListOf<String>()
        val manager = DuplicateCleanupManager(deleteDownloadAction = { deletedIds += it })
        val group = sampleGroup()

        // 1. Attempt to delete ALL copies -> blocked!
        val lastCopyBlocked = manager.deleteSelectedCopies(
            group = group,
            trackIdsToDelete = setOf("dl_1", "dl_2"),
            activeQueueTrackIds = emptySet()
        )
        assertTrue(lastCopyBlocked is DuplicateDeleteResult.Blocked)
        assertTrue(deletedIds.isEmpty())

        // 2. Attempt to delete copy that is in active playback queue -> blocked!
        val activeQueueBlocked = manager.deleteSelectedCopies(
            group = group,
            trackIdsToDelete = setOf("dl_2"),
            activeQueueTrackIds = setOf("dl_2")
        )
        assertTrue(activeQueueBlocked is DuplicateDeleteResult.Blocked)
        assertTrue(deletedIds.isEmpty())

        // 3. Valid deletion keeping dl_1 and deleting non-queued dl_2 -> succeeds and updates storage/Room
        val success = manager.deleteSelectedCopies(
            group = group,
            trackIdsToDelete = setOf("dl_2"),
            activeQueueTrackIds = setOf("dl_1")
        )
        assertTrue(success is DuplicateDeleteResult.Success)
        val ok = success as DuplicateDeleteResult.Success
        assertEquals(listOf("dl_2"), ok.deletedTrackIds)
        assertEquals(2_500_000L, ok.freedBytes)
        assertEquals(listOf("dl_2"), deletedIds)
    }
}
