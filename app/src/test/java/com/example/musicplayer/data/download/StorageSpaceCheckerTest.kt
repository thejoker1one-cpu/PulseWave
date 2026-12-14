package com.example.musicplayer.data.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StorageSpaceCheckerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun checkSpaceForDownload_respectsSafetyBufferAndFileSize() {
        val dir = tempFolder.newFolder("downloads")
        val checker = StorageSpaceChecker(
            downloadsDir = dir,
            freeSpaceProvider = { 100L * 1024L * 1024L }, // 100 MB free
            safetyBufferBytes = 50L * 1024L * 1024L       // 50 MB buffer
        )

        val ok = checker.checkSpaceForDownload(expectedFileBytes = 20L * 1024L * 1024L)
        assertTrue(ok is StorageCheckResult.Sufficient)

        val notEnough = checker.checkSpaceForDownload(expectedFileBytes = 60L * 1024L * 1024L)
        assertTrue(notEnough is StorageCheckResult.Insufficient)
        val insufficient = notEnough as StorageCheckResult.Insufficient
        assertEquals(110L * 1024L * 1024L, insufficient.requiredBytes)
    }

    @Test
    fun checkSpaceForDownload_handlesUnknownContentLength() {
        val dir = tempFolder.newFolder("downloads_unknown")
        val lowSpaceChecker = StorageSpaceChecker(
            downloadsDir = dir,
            freeSpaceProvider = { 55L * 1024L * 1024L }, // 55 MB < 50 MB + 12 MB default
            safetyBufferBytes = 50L * 1024L * 1024L
        )
        assertTrue(lowSpaceChecker.checkSpaceForDownload(-1L) is StorageCheckResult.Insufficient)
    }

    @Test
    fun getUsedDownloadsBytes_excludesPartFilesAndSumsCompletedFiles() {
        val dir = tempFolder.newFolder("downloads_used")
        File(dir, "track1.mp3").writeBytes(ByteArray(4096))
        File(dir, "track2.mp3").writeBytes(ByteArray(2048))
        File(dir, "track3.part").writeBytes(ByteArray(8192)) // Incomplete temp file must not count

        val checker = StorageSpaceChecker(dir, freeSpaceProvider = { 1_000_000_000L })
        assertEquals(6144L, checker.getUsedDownloadsBytes())
    }
}
