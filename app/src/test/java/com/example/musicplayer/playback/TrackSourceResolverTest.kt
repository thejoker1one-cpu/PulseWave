package com.example.musicplayer.playback

import com.example.musicplayer.data.download.TrackDownloadManager
import com.example.musicplayer.data.local.entities.DownloadedTrackEntity
import com.example.musicplayer.data.remote.NetworkConnectivity
import com.example.musicplayer.domain.model.DownloadStatus
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TrackSourceResolverTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeNetwork(online: Boolean) : NetworkConnectivity {
        private val state = MutableStateFlow(online)
        override val isOnline: StateFlow<Boolean> = state
        override fun isOnlineNow(): Boolean = state.value
    }

    private fun onlineTrack(id: String = "audius_1", isDemo: Boolean = false) = Track(
        id = id,
        title = "Streaming Song",
        artist = "Artist",
        artistId = "art_1",
        album = "Album",
        albumId = "alb_1",
        durationMs = 200_000L,
        isDemo = isDemo,
        streamUrl = if (isDemo) "" else "https://discoveryprovider.audius.co/v1/tracks/1/stream?app_name=PulseWave",
        downloadUrl = if (isDemo) null else "https://discoveryprovider.audius.co/v1/tracks/1/download?app_name=PulseWave",
        isStreamable = !isDemo,
        isDownloadable = !isDemo,
        sourceProvider = MusicSourceProvider.AUDIUS
    )

    @Test
    fun resolve_prefersVerifiedLocalFileEvenWhenOffline() {
        val file = tempFolder.newFile("audius_1.mp3").apply { writeBytes(ByteArray(4096) { 7 }) }
        val sha = TrackDownloadManager.computeFileSha256(file)
        val record = DownloadedTrackEntity(
            trackId = "audius_1",
            localFilePath = file.absolutePath,
            fileSizeBytes = file.length(),
            status = DownloadStatus.COMPLETED.name,
            checksumSha256 = sha
        )

        val resolver = TrackSourceResolver(networkConnectivity = FakeNetwork(online = false))
        val result = resolver.resolve(onlineTrack(), record)

        assertTrue(result is ResolvedPlaybackSource.LocalOffline)
        assertEquals(file.absolutePath, (result as ResolvedPlaybackSource.LocalOffline).localFilePath)
    }

    @Test
    fun resolve_usesOnlineStreamWhenNotDownloadedAndOnline() {
        val resolver = TrackSourceResolver(networkConnectivity = FakeNetwork(online = true))
        val result = resolver.resolve(onlineTrack(), downloadedRecord = null)

        assertTrue(result is ResolvedPlaybackSource.OnlineStream)
        assertEquals(onlineTrack().streamUrl, (result as ResolvedPlaybackSource.OnlineStream).streamUrl)
    }

    @Test
    fun resolve_returnsUnavailableOfflineWhenOfflineAndNotDownloaded() {
        val resolver = TrackSourceResolver(networkConnectivity = FakeNetwork(online = false))
        val result = resolver.resolve(onlineTrack(), downloadedRecord = null)

        assertTrue(result is ResolvedPlaybackSource.UnavailableOffline)
    }

    @Test
    fun resolve_rejectsCorruptedOrPartFileAndFlagsStaleCleanup() {
        val partFile = tempFolder.newFile("audius_1.part").apply { writeBytes(ByteArray(4096)) }
        val partRecord = DownloadedTrackEntity(
            trackId = "audius_1",
            localFilePath = partFile.absolutePath,
            fileSizeBytes = partFile.length(),
            status = DownloadStatus.COMPLETED.name,
            checksumSha256 = null
        )

        val onlineResolver = TrackSourceResolver(networkConnectivity = FakeNetwork(online = true))
        val fallbackOnline = onlineResolver.resolve(onlineTrack(), partRecord)
        assertTrue(fallbackOnline is ResolvedPlaybackSource.OnlineStream)
        assertTrue((fallbackOnline as ResolvedPlaybackSource.OnlineStream).staleDownloadDetected)

        // Corrupted SHA-256 while offline -> must NOT play corrupted local file
        val tamperedFile = File(tempFolder.root, "tampered.mp3").apply { writeBytes(ByteArray(4096) { 3 }) }
        val badHashRecord = DownloadedTrackEntity(
            trackId = "audius_1",
            localFilePath = tamperedFile.absolutePath,
            fileSizeBytes = tamperedFile.length(),
            status = DownloadStatus.COMPLETED.name,
            checksumSha256 = "0000000000000000000000000000000000000000000000000000000000000000"
        )
        val offlineResolver = TrackSourceResolver(networkConnectivity = FakeNetwork(online = false))
        val offlineResult = offlineResolver.resolve(onlineTrack(), badHashRecord)
        assertTrue(offlineResult is ResolvedPlaybackSource.UnavailableOffline)
        assertTrue((offlineResult as ResolvedPlaybackSource.UnavailableOffline).staleDownloadDetected)
    }

    @Test
    fun resolve_blocksDemoTracksFromPlayback() {
        val resolver = TrackSourceResolver(networkConnectivity = FakeNetwork(online = true))
        val result = resolver.resolve(onlineTrack(id = "demo_1", isDemo = true), null)
        assertTrue(result is ResolvedPlaybackSource.DemoNotPlayable)
    }
}
