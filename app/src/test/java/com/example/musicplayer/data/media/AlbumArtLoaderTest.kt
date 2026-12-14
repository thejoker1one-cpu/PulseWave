package com.example.musicplayer.data.media

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AlbumArtLoaderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun coverDiskCache_storesAndReadsImageBytesOffline() {
        val cacheDir = tempFolder.newFolder("covers")
        val cache = CoverDiskCache(cacheDir = cacheDir, maxSizeBytes = 1024L * 1024L)
        val url = "https://cdn.audius.co/cover_480.jpg"
        val imageBytes = ByteArray(2048) { (it % 127).toByte() }

        assertFalse(cache.contains(url))
        assertTrue(cache.put(url, imageBytes))
        assertTrue(cache.contains(url))

        val loaded = cache.get(url)
        assertNotNull(loaded)
        assertArrayEquals(imageBytes, loaded)
    }

    @Test
    fun coverDiskCache_evictsOldestFilesWhenExceedingSizeCap() {
        val cacheDir = tempFolder.newFolder("covers_lru")
        val cache = CoverDiskCache(cacheDir = cacheDir, maxSizeBytes = 5_000L)

        val img1 = ByteArray(2_000) { 1 }
        val img2 = ByteArray(2_000) { 2 }
        val img3 = ByteArray(2_000) { 3 }

        assertTrue(cache.put("https://cdn.example.com/1.jpg", img1))
        Thread.sleep(20)
        assertTrue(cache.put("https://cdn.example.com/2.jpg", img2))
        Thread.sleep(20)
        // Inserting img3 pushes total to 6000 > 5000 -> oldest (1.jpg) must be evicted
        assertTrue(cache.put("https://cdn.example.com/3.jpg", img3))

        assertTrue(cache.currentSizeBytes() <= 5_000L)
        assertNull(cache.get("https://cdn.example.com/1.jpg"))
        assertNotNull(cache.get("https://cdn.example.com/2.jpg"))
        assertNotNull(cache.get("https://cdn.example.com/3.jpg"))
    }

    @Test
    fun coverDiskCache_rejectsEmptyAndOversizedEntries() {
        val cacheDir = tempFolder.newFolder("covers_guard")
        val cache = CoverDiskCache(cacheDir = cacheDir, maxSizeBytes = 1_000L)

        assertFalse(cache.put("https://cdn.example.com/empty.jpg", ByteArray(0)))
        assertFalse(cache.put("https://cdn.example.com/huge.jpg", ByteArray(5_000)))
    }
}
