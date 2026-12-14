package com.example.musicplayer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LegacyRemovalTest {

    private fun resolveAppRoot(): File {
        val userDir = File(System.getProperty("user.dir") ?: ".")
        return if (File(userDir, "src/main/AndroidManifest.xml").exists()) {
            userDir
        } else {
            File(userDir, "app")
        }
    }

    @Test
    fun legacyMediaStoreAndDemoFiles_areRemoved() {
        val javaRoot = File(resolveAppRoot(), "src/main/java/com/example/musicplayer")
        assertFalse(File(javaRoot, "data/media/MediaStoreScanner.kt").exists())
        assertFalse(File(javaRoot, "data/media/AudioMetadataReader.kt").exists())
        assertFalse(File(javaRoot, "data/repository/MusicLibraryRepository.kt").exists())
        assertFalse(File(javaRoot, "data/catalog/DemoMusicCatalog.kt").exists())
    }

    @Test
    fun manifest_removesLocalAudioStoragePermissionsAndKeepsStreamingPermissions() {
        val manifestFile = File(resolveAppRoot(), "src/main/AndroidManifest.xml")
        assertTrue(manifestFile.exists())
        val content = manifestFile.readText()

        assertFalse("READ_MEDIA_AUDIO must be removed", content.contains("READ_MEDIA_AUDIO"))
        assertFalse("READ_EXTERNAL_STORAGE must be removed", content.contains("READ_EXTERNAL_STORAGE"))

        assertTrue(content.contains("android.permission.INTERNET"))
        assertTrue(content.contains("android.permission.ACCESS_NETWORK_STATE"))
        assertTrue(content.contains("android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK"))
        assertTrue(content.contains("android.permission.POST_NOTIFICATIONS"))
        assertTrue(content.contains("com.example.musicplayer.playback.MusicService") || content.contains(".playback.MusicService"))
    }
}
