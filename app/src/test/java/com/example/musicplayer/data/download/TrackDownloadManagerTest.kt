package com.example.musicplayer.data.download

import com.example.musicplayer.data.local.dao.CachedTrackDao
import com.example.musicplayer.data.local.dao.DownloadedTrackDao
import com.example.musicplayer.data.local.entities.CachedTrackEntity
import com.example.musicplayer.data.local.entities.DownloadedTrackEntity
import com.example.musicplayer.data.remote.NetworkConnectivity
import com.example.musicplayer.domain.model.DownloadStatus
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class TrackDownloadManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeDownloadedTrackDao : DownloadedTrackDao {
        val map = linkedMapOf<String, DownloadedTrackEntity>()
        private val flow = MutableStateFlow<List<DownloadedTrackEntity>>(emptyList())
        override fun observeDownloads(): Flow<List<DownloadedTrackEntity>> = flow
        override fun observeCompletedDownloads(): Flow<List<DownloadedTrackEntity>> =
            flow.map { list -> list.filter { it.status == DownloadStatus.COMPLETED.name } }
        override suspend fun getByTrackId(trackId: String): DownloadedTrackEntity? = map[trackId]
        override suspend fun upsert(item: DownloadedTrackEntity) {
            map[item.trackId] = item
            flow.value = map.values.toList()
        }
        override suspend fun deleteByTrackId(trackId: String) {
            map.remove(trackId)
            flow.value = map.values.toList()
        }
        override fun observeTotalDownloadedBytes(): Flow<Long> =
            flow.map { list -> list.filter { it.status == DownloadStatus.COMPLETED.name }.sumOf { it.fileSizeBytes } }
    }

    private class FakeCachedTrackDao : CachedTrackDao {
        val map = linkedMapOf<String, CachedTrackEntity>()
        private val flow = MutableStateFlow<List<CachedTrackEntity>>(emptyList())
        override fun observeCachedTracks(): Flow<List<CachedTrackEntity>> = flow
        override suspend fun getById(trackId: String): CachedTrackEntity? = map[trackId]
        override suspend fun upsertAll(tracks: List<CachedTrackEntity>) {
            tracks.forEach { map[it.id] = it }
            flow.value = map.values.toList()
        }
        override suspend fun upsert(track: CachedTrackEntity) {
            map[track.id] = track
            flow.value = map.values.toList()
        }
        override suspend fun pruneOldCache(olderThanMs: Long) {}
    }

    private class FakeNetwork(online: Boolean = true) : NetworkConnectivity {
        private val state = MutableStateFlow(online)
        override val isOnline: StateFlow<Boolean> = state
        override fun isOnlineNow(): Boolean = state.value
    }

    private fun downloadableTrack(
        id: String = "audius_dl_1",
        isDownloadable: Boolean = true,
        downloadUrl: String? = "https://cdn.example.com/audio.mp3"
    ) = Track(
        id = id,
        title = "Legal Track",
        artist = "Open Artist",
        artistId = "art_1",
        album = "CC Album",
        albumId = "alb_1",
        durationMs = 180_000L,
        streamUrl = "https://cdn.example.com/stream.mp3",
        downloadUrl = downloadUrl,
        isStreamable = true,
        isDownloadable = isDownloadable,
        sourceProvider = MusicSourceProvider.AUDIUS,
        licenseName = "Audius Open Stream & Download"
    )

    private fun handleFromBytes(
        bytes: ByteArray,
        reportedLength: Long = bytes.size.toLong(),
        contentType: String = "audio/mpeg"
    ): DownloadStreamHandle = object : DownloadStreamHandle {
        override val statusCode: Int = 200
        override val contentLength: Long = reportedLength
        override val contentType: String = contentType
        override val inputStream: InputStream = ByteArrayInputStream(bytes)
        override fun cancel() {}
        override fun close() {}
    }

    @Test
    fun startDownload_succeedsComputesSha256AtomicallyRenamesAndVerifiesIntegrity() = runBlocking {
        val dir = tempFolder.newFolder("dl_success")
        val payload = ByteArray(8192) { (it % 251).toByte() }
        val dao = FakeDownloadedTrackDao()
        val cacheDao = FakeCachedTrackDao()
        val manager = TrackDownloadManager(
            downloadsDir = dir,
            storageChecker = StorageSpaceChecker(dir, freeSpaceProvider = { 500L * 1024L * 1024L }),
            downloadedTrackDao = dao,
            cachedTrackDao = cacheDao,
            networkConnectivity = FakeNetwork(true),
            downloadHttpClient = object : DownloadHttpClient {
                override fun openDownloadStream(url: String) = handleFromBytes(payload)
            },
            ioDispatcher = Dispatchers.IO
        )

        val track = downloadableTrack()
        manager.startDownload(track)?.join()

        val state = manager.downloadStates.value[track.id]
        assertNotNull(state)
        assertEquals(DownloadStatus.COMPLETED, state!!.status)
        assertEquals(1f, state.progress, 0.001f)
        assertNotNull(state.checksumSha256)

        val finalFile = manager.targetFileFor(track.id)
        assertTrue(finalFile.exists())
        assertFalse(manager.partFileFor(track.id).exists())
        assertEquals(payload.size.toLong(), finalFile.length())
        assertTrue(manager.verifyIntegrity(track.id))

        // Corrupt file on disk -> integrity check must detect SHA-256 mismatch and purge Room record
        finalFile.writeBytes(ByteArray(8192) { 0x55 })
        assertFalse(manager.verifyIntegrity(track.id))
        assertNull(dao.getByTrackId(track.id))
    }

    @Test
    fun startDownload_rejectsNonDownloadableAndInsufficientStorage() = runBlocking {
        val dir = tempFolder.newFolder("dl_reject")
        var httpCalled = false
        val client = object : DownloadHttpClient {
            override fun openDownloadStream(url: String): DownloadStreamHandle {
                httpCalled = true
                return handleFromBytes(ByteArray(4096))
            }
        }
        val manager = TrackDownloadManager(
            downloadsDir = dir,
            storageChecker = StorageSpaceChecker(dir, freeSpaceProvider = { 10L * 1024L * 1024L }), // Only 10 MB
            downloadedTrackDao = FakeDownloadedTrackDao(),
            cachedTrackDao = FakeCachedTrackDao(),
            networkConnectivity = FakeNetwork(true),
            downloadHttpClient = client
        )

        // 1. Source forbids download
        val forbidden = downloadableTrack(id = "forbid", isDownloadable = false)
        assertNull(manager.startDownload(forbidden))
        assertEquals(DownloadStatus.FAILED, manager.downloadStates.value["forbid"]?.status)
        assertFalse(httpCalled)

        // 2. Insufficient free space
        val allowed = downloadableTrack(id = "no_space", isDownloadable = true)
        assertNull(manager.startDownload(allowed))
        assertEquals(DownloadStatus.FAILED, manager.downloadStates.value["no_space"]?.status)
        assertFalse(httpCalled)
    }

    @Test
    fun startDownload_handlesNetworkErrorsAndTruncatedCorruptPayload() = runBlocking {
        val dir = tempFolder.newFolder("dl_errors")
        val dao = FakeDownloadedTrackDao()

        val failingManager = TrackDownloadManager(
            downloadsDir = dir,
            storageChecker = StorageSpaceChecker(dir, freeSpaceProvider = { 500L * 1024L * 1024L }),
            downloadedTrackDao = dao,
            cachedTrackDao = FakeCachedTrackDao(),
            networkConnectivity = FakeNetwork(true),
            downloadHttpClient = object : DownloadHttpClient {
                override fun openDownloadStream(url: String): DownloadStreamHandle {
                    throw HttpDownloadException(503, "Service Unavailable")
                }
            }
        )
        val t1 = downloadableTrack(id = "err_503")
        failingManager.startDownload(t1)?.join()
        assertEquals(DownloadStatus.FAILED, failingManager.downloadStates.value[t1.id]?.status)
        assertFalse(failingManager.targetFileFor(t1.id).exists())

        // Truncated file (reports 10000 bytes, delivers only 2000) -> rejected cleanly
        val truncatedManager = TrackDownloadManager(
            downloadsDir = dir,
            storageChecker = StorageSpaceChecker(dir, freeSpaceProvider = { 500L * 1024L * 1024L }),
            downloadedTrackDao = dao,
            cachedTrackDao = FakeCachedTrackDao(),
            networkConnectivity = FakeNetwork(true),
            downloadHttpClient = object : DownloadHttpClient {
                override fun openDownloadStream(url: String) =
                    handleFromBytes(ByteArray(2000), reportedLength = 10_000L)
            }
        )
        val t2 = downloadableTrack(id = "err_trunc")
        truncatedManager.startDownload(t2)?.join()
        assertEquals(DownloadStatus.FAILED, truncatedManager.downloadStates.value[t2.id]?.status)
        assertFalse(truncatedManager.targetFileFor(t2.id).exists())
        assertFalse(truncatedManager.partFileFor(t2.id).exists())
    }

    @Test
    fun cancelDownload_abortsStreamAndDeletesTempPartFile() = runBlocking {
        val dir = tempFolder.newFolder("dl_cancel")
        val startedLatch = CountDownLatch(1)
        val releaseLatch = CountDownLatch(1)

        val blockingStream = object : InputStream() {
            private var emitted = false
            override fun read(): Int = 0
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (!emitted) {
                    emitted = true
                    startedLatch.countDown()
                    return 1024
                }
                releaseLatch.await(5, TimeUnit.SECONDS)
                throw IOException("Cancelled")
            }
        }

        val manager = TrackDownloadManager(
            downloadsDir = dir,
            storageChecker = StorageSpaceChecker(dir, freeSpaceProvider = { 500L * 1024L * 1024L }),
            downloadedTrackDao = FakeDownloadedTrackDao(),
            cachedTrackDao = FakeCachedTrackDao(),
            networkConnectivity = FakeNetwork(true),
            downloadHttpClient = object : DownloadHttpClient {
                override fun openDownloadStream(url: String) = object : DownloadStreamHandle {
                    override val statusCode: Int = 200
                    override val contentLength: Long = 1_000_000L
                    override val contentType: String = "audio/mpeg"
                    override val inputStream: InputStream = blockingStream
                    override fun cancel() {
                        releaseLatch.countDown()
                    }
                    override fun close() {}
                }
            }
        )

        val track = downloadableTrack(id = "cancel_me")
        val job = manager.startDownload(track)
        assertTrue(startedLatch.await(3, TimeUnit.SECONDS))

        manager.cancelDownload(track.id)
        job?.join()

        assertEquals(DownloadStatus.CANCELLED, manager.downloadStates.value[track.id]?.status)
        assertFalse(manager.partFileFor(track.id).exists())
        assertFalse(manager.targetFileFor(track.id).exists())
    }

    @Test
    fun deleteDownload_removesFileFromDiskAndDatabase() = runBlocking {
        val dir = tempFolder.newFolder("dl_delete")
        val dao = FakeDownloadedTrackDao()
        val manager = TrackDownloadManager(
            downloadsDir = dir,
            storageChecker = StorageSpaceChecker(dir, freeSpaceProvider = { 500L * 1024L * 1024L }),
            downloadedTrackDao = dao,
            cachedTrackDao = FakeCachedTrackDao(),
            networkConnectivity = FakeNetwork(true),
            downloadHttpClient = object : DownloadHttpClient {
                override fun openDownloadStream(url: String) = handleFromBytes(ByteArray(4096) { 1 })
            }
        )
        val track = downloadableTrack(id = "delete_me")
        manager.startDownload(track)?.join()
        assertTrue(manager.targetFileFor(track.id).exists())

        manager.deleteDownload(track.id)

        assertFalse(manager.targetFileFor(track.id).exists())
        assertNull(dao.getByTrackId(track.id))
        assertNull(manager.downloadStates.value[track.id])
    }
}
