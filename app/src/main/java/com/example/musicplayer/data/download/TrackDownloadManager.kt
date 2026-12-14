package com.example.musicplayer.data.download

import com.example.musicplayer.data.local.dao.CachedTrackDao
import com.example.musicplayer.data.local.dao.DownloadedTrackDao
import com.example.musicplayer.data.local.entities.CachedTrackEntity
import com.example.musicplayer.data.local.entities.DownloadedTrackEntity
import com.example.musicplayer.data.remote.NetworkConnectivity
import com.example.musicplayer.domain.model.DownloadStatus
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.model.TrackDownloadState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Testable HTTP download transport abstraction.
 */
interface DownloadHttpClient {
    fun openDownloadStream(url: String): DownloadStreamHandle
}

interface DownloadStreamHandle : Closeable {
    val statusCode: Int
    val contentLength: Long
    val contentType: String?
    val inputStream: InputStream
    fun cancel()
}

class OkHttpDownloadClient(
    private val okHttpClient: OkHttpClient
) : DownloadHttpClient {
    override fun openDownloadStream(url: String): DownloadStreamHandle {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "PulseWave-Android/1.0")
            .build()
        val call: Call = okHttpClient.newCall(request)
        val response = call.execute()
        val body = response.body
        if (!response.isSuccessful || body == null) {
            val code = response.code
            response.close()
            throw HttpDownloadException(code, "Сервер вернул ошибку загрузки (HTTP $code).")
        }
        return object : DownloadStreamHandle {
            override val statusCode: Int = response.code
            override val contentLength: Long = body.contentLength()
            override val contentType: String? = response.header("Content-Type")
            override val inputStream: InputStream = body.byteStream()
            override fun cancel() {
                call.cancel()
            }
            override fun close() {
                response.close()
            }
        }
    }
}

class HttpDownloadException(val code: Int, message: String) : IOException(message)

/**
 * Manages legal in-app downloads into internal storage (`filesDir/downloads/`).
 *
 * Guarantees:
 * - Re-validates `isDownloadable == true` and non-blank `downloadUrl` right before starting.
 * - Prevents concurrent writes to the same track file.
 * - Streams to a `.part` temporary file, computes SHA-256 on the fly, verifies size & integrity,
 *   and atomically renames to the final target file only upon full completion.
 * - Persists status, file path, size, and SHA-256 in Room `downloaded_tracks`.
 */
class TrackDownloadManager(
    private val downloadsDir: File,
    private val storageChecker: StorageSpaceChecker,
    private val downloadedTrackDao: DownloadedTrackDao,
    private val cachedTrackDao: CachedTrackDao,
    private val networkConnectivity: NetworkConnectivity,
    private val downloadHttpClient: DownloadHttpClient,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    externalScope: CoroutineScope? = null
) {
    private val scope = externalScope ?: CoroutineScope(SupervisorJob() + ioDispatcher)

    private data class ActiveTask(
        val job: Job,
        @Volatile var streamHandle: DownloadStreamHandle? = null
    )

    private val activeDownloads = ConcurrentHashMap<String, ActiveTask>()
    private val cancelledIds = ConcurrentHashMap.newKeySet<String>()

    private val _downloadStates = MutableStateFlow<Map<String, TrackDownloadState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, TrackDownloadState>> = _downloadStates.asStateFlow()

    init {
        scope.launch(ioDispatcher) {
            cleanupOrphanedPartFiles()
            syncAndValidateStoredDownloads()
        }
    }

    /**
     * Starts downloading a permitted track. Rejects non-downloadable or demo tracks immediately.
     */
    fun startDownload(track: Track): Job? {
        // Strict re-check of source download permission immediately prior to download
        val downloadUrl = track.downloadUrl?.trim()
        if (track.isDemo || !track.isDownloadable || downloadUrl.isNullOrBlank()) {
            updateState(
                TrackDownloadState(
                    trackId = track.id,
                    status = DownloadStatus.FAILED,
                    errorMessage = "Источник не разрешает скачивание этой композиции."
                )
            )
            return null
        }

        // Prevent simultaneous concurrent writes to the same track file
        val existing = activeDownloads[track.id]
        if (existing != null && existing.job.isActive) {
            return existing.job
        }
        cancelledIds.remove(track.id)

        if (!networkConnectivity.isOnlineNow()) {
            updateState(
                TrackDownloadState(
                    trackId = track.id,
                    status = DownloadStatus.FAILED,
                    errorMessage = "Нет подключения к интернету для загрузки."
                )
            )
            return null
        }

        // Preliminary free space check
        when (val spaceCheck = storageChecker.checkSpaceForDownload(track.fileSizeBytes)) {
            is StorageCheckResult.Insufficient -> {
                val msg = "Недостаточно памяти. Свободно: ${StorageSpaceChecker.formatBytes(spaceCheck.availableBytes)}, нужно минимум: ${StorageSpaceChecker.formatBytes(spaceCheck.requiredBytes)}."
                updateState(
                    TrackDownloadState(
                        trackId = track.id,
                        status = DownloadStatus.FAILED,
                        errorMessage = msg
                    )
                )
                return null
            }
            is StorageCheckResult.Sufficient -> Unit
        }

        val job = scope.launch(ioDispatcher) {
            executeDownload(track, downloadUrl)
        }
        activeDownloads[track.id] = ActiveTask(job = job)
        return job
    }

    fun retryDownload(track: Track): Job? = startDownload(track)

    fun cancelDownload(trackId: String) {
        cancelledIds.add(trackId)
        val active = activeDownloads.remove(trackId)
        active?.streamHandle?.cancel()
        active?.job?.cancel()

        if (active == null) {
            scope.launch(ioDispatcher) {
                partFileFor(trackId).delete()
                val cancelledState = TrackDownloadState(
                    trackId = trackId,
                    status = DownloadStatus.CANCELLED,
                    progress = 0f,
                    errorMessage = "Загрузка отменена."
                )
                updateState(cancelledState)
                downloadedTrackDao.upsert(
                    DownloadedTrackEntity(
                        trackId = trackId,
                        localFilePath = "",
                        fileSizeBytes = 0L,
                        status = DownloadStatus.CANCELLED.name,
                        errorMessage = cancelledState.errorMessage
                    )
                )
            }
        }
    }

    suspend fun deleteDownload(trackId: String) = withContext(ioDispatcher) {
        activeDownloads.remove(trackId)?.let {
            it.streamHandle?.cancel()
            it.job.cancel()
        }
        val stored = downloadedTrackDao.getByTrackId(trackId)
        stored?.localFilePath?.takeIf { it.isNotBlank() }?.let { path ->
            runCatching { File(path).delete() }
        }
        partFileFor(trackId).delete()
        targetFileFor(trackId).delete()
        downloadedTrackDao.deleteByTrackId(trackId)
        _downloadStates.update { it - trackId }
    }

    /**
     * Re-computes SHA-256 of a completed downloaded file and verifies it matches the stored Room record.
     * Automatically cleans stale Room entries if a file was deleted or corrupted on disk.
     */
    suspend fun verifyIntegrity(trackId: String): Boolean = withContext(ioDispatcher) {
        val entity = downloadedTrackDao.getByTrackId(trackId) ?: return@withContext false
        if (entity.status != DownloadStatus.COMPLETED.name) return@withContext false

        val file = File(entity.localFilePath)
        if (!file.exists() || !file.isFile || file.length() < MIN_VALID_AUDIO_BYTES) {
            markMissingOrCorrupt(trackId, "Скачанный файл отсутствует или повреждён.")
            return@withContext false
        }

        val expectedHash = entity.checksumSha256
        if (!expectedHash.isNullOrBlank()) {
            val actualHash = runCatching { computeFileSha256(file) }.getOrNull()
            if (actualHash == null || !actualHash.equals(expectedHash, ignoreCase = true)) {
                runCatching { file.delete() }
                markMissingOrCorrupt(trackId, "Ошибка проверки целостности файла (SHA-256).")
                return@withContext false
            }
        }
        true
    }

    suspend fun syncAndValidateStoredDownloads() = withContext(ioDispatcher) {
        val currentMap = mutableMapOf<String, TrackDownloadState>()
        downloadedTrackDao.observeDownloads().collect { entities ->
            currentMap.clear()
            for (entity in entities) {
                if (entity.status == DownloadStatus.COMPLETED.name) {
                    val file = File(entity.localFilePath)
                    if (!file.exists() || !file.isFile || file.length() < MIN_VALID_AUDIO_BYTES) {
                        // Automatically purge broken record so deleted/corrupt files never show as offline-ready
                        downloadedTrackDao.deleteByTrackId(entity.trackId)
                        continue
                    }
                    currentMap[entity.trackId] = TrackDownloadState(
                        trackId = entity.trackId,
                        status = DownloadStatus.COMPLETED,
                        progress = 1f,
                        downloadedBytes = file.length(),
                        totalBytes = file.length(),
                        localFilePath = entity.localFilePath,
                        checksumSha256 = entity.checksumSha256
                    )
                } else {
                    val parsedStatus = runCatching { DownloadStatus.valueOf(entity.status) }
                        .getOrDefault(DownloadStatus.FAILED)
                    // Do not overwrite live in-memory downloading progress with stale DB row
                    val inMemory = _downloadStates.value[entity.trackId]
                    if (inMemory != null && (inMemory.status == DownloadStatus.DOWNLOADING || inMemory.status == DownloadStatus.QUEUED)) {
                        currentMap[entity.trackId] = inMemory
                    } else if (parsedStatus == DownloadStatus.FAILED || parsedStatus == DownloadStatus.CANCELLED) {
                        currentMap[entity.trackId] = TrackDownloadState(
                            trackId = entity.trackId,
                            status = parsedStatus,
                            errorMessage = entity.errorMessage
                        )
                    }
                }
            }
            _downloadStates.update { existing ->
                val activeOnly = existing.filterValues {
                    it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
                }
                currentMap + activeOnly
            }
            // One-shot initial sync finishes after first emission when invoked outside collect loop
            return@collect
        }
    }

    fun cleanupOrphanedPartFiles() {
        if (!downloadsDir.exists()) return
        downloadsDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".part") }
            ?.forEach { file ->
                val trackId = file.name.removeSuffix(".part")
                if (!activeDownloads.containsKey(trackId)) {
                    runCatching { file.delete() }
                }
            }
    }

    private suspend fun executeDownload(track: Track, downloadUrl: String) {
        if (!downloadsDir.exists()) {
            downloadsDir.mkdirs()
        }
        val partFile = partFileFor(track.id)
        val finalFile = targetFileFor(track.id)

        try {
            // Ensure track metadata is cached in Room so offline Downloads screen always has full metadata
            cacheTrackMetadata(track)

            updateState(
                TrackDownloadState(
                    trackId = track.id,
                    status = DownloadStatus.QUEUED,
                    progress = 0f
                )
            )
            downloadedTrackDao.upsert(
                DownloadedTrackEntity(
                    trackId = track.id,
                    localFilePath = "",
                    fileSizeBytes = 0L,
                    status = DownloadStatus.DOWNLOADING.name,
                    sourceProvider = track.sourceProvider.id,
                    licenseName = track.licenseName
                )
            )

            val streamHandle = downloadHttpClient.openDownloadStream(downloadUrl)
            activeDownloads[track.id]?.streamHandle = streamHandle

            streamHandle.use { handle ->
                val contentLength = handle.contentLength

                // Re-check free space once exact Content-Length is known
                if (contentLength > 0L) {
                    val spaceCheck = storageChecker.checkSpaceForDownload(contentLength)
                    if (spaceCheck is StorageCheckResult.Insufficient) {
                        throw InsufficientStorageException(
                            "Недостаточно памяти для файла (${StorageSpaceChecker.formatBytes(contentLength)}). Свободно: ${StorageSpaceChecker.formatBytes(spaceCheck.availableBytes)}."
                        )
                    }
                }

                // Guard against servers returning an HTML error page instead of audio
                val mime = handle.contentType?.lowercase().orEmpty()
                if (mime.startsWith("text/html") || mime.startsWith("application/json")) {
                    throw IOException("Источник вернул некорректный формат вместо аудиофайла.")
                }

                if (partFile.exists()) partFile.delete()

                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(16 * 1024)
                var downloadedBytes = 0L
                var lastEmitTime = 0L

                FileOutputStream(partFile).use { output ->
                    val input = handle.inputStream
                    while (true) {
                        if (!coroutineContextIsActive()) {
                            throw CancellationException("Download cancelled")
                        }
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloadedBytes += read

                        val now = System.currentTimeMillis()
                        if (now - lastEmitTime >= PROGRESS_EMIT_INTERVAL_MS || (contentLength > 0L && downloadedBytes >= contentLength)) {
                            lastEmitTime = now
                            val progress = if (contentLength > 0L) {
                                (downloadedBytes.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                            } else {
                                -1f // Indeterminate progress when Content-Length is absent
                            }
                            updateState(
                                TrackDownloadState(
                                    trackId = track.id,
                                    status = DownloadStatus.DOWNLOADING,
                                    progress = progress,
                                    downloadedBytes = downloadedBytes,
                                    totalBytes = contentLength.coerceAtLeast(0L)
                                )
                            )
                        }
                    }
                    output.fd.sync()
                }

                // Verify integrity: non-empty & matches Content-Length if known
                if (downloadedBytes < MIN_VALID_AUDIO_BYTES) {
                    throw IOException("Загруженный файл пуст или повреждён.")
                }
                if (contentLength > 0L && downloadedBytes != contentLength) {
                    throw IOException("Загрузка прервалась неполностью ($downloadedBytes из $contentLength байт).")
                }

                val sha256 = digest.digest().joinToString("") { "%02x".format(it) }

                // Atomic replace: rename `.part` -> final target file
                if (finalFile.exists() && !finalFile.delete()) {
                    throw IOException("Не удалось заменить существующий локальный файл.")
                }
                if (!partFile.renameTo(finalFile)) {
                    throw IOException("Не удалось завершить сохранение файла во внутреннее хранилище.")
                }

                downloadedTrackDao.upsert(
                    DownloadedTrackEntity(
                        trackId = track.id,
                        localFilePath = finalFile.absolutePath,
                        fileSizeBytes = downloadedBytes,
                        downloadedAt = System.currentTimeMillis(),
                        status = DownloadStatus.COMPLETED.name,
                        checksumSha256 = sha256,
                        errorMessage = null,
                        sourceProvider = track.sourceProvider.id,
                        licenseName = track.licenseName
                    )
                )

                updateState(
                    TrackDownloadState(
                        trackId = track.id,
                        status = DownloadStatus.COMPLETED,
                        progress = 1f,
                        downloadedBytes = downloadedBytes,
                        totalBytes = downloadedBytes,
                        localFilePath = finalFile.absolutePath,
                        checksumSha256 = sha256
                    )
                )
            }
        } catch (t: Throwable) {
            partFile.delete()
            val wasCancelled = t is CancellationException ||
                !coroutineContextIsActive() ||
                cancelledIds.remove(track.id)

            if (wasCancelled) {
                updateState(
                    TrackDownloadState(
                        trackId = track.id,
                        status = DownloadStatus.CANCELLED,
                        progress = 0f,
                        errorMessage = "Загрузка отменена."
                    )
                )
                downloadedTrackDao.upsert(
                    DownloadedTrackEntity(
                        trackId = track.id,
                        localFilePath = "",
                        fileSizeBytes = 0L,
                        status = DownloadStatus.CANCELLED.name,
                        errorMessage = "Загрузка отменена.",
                        sourceProvider = track.sourceProvider.id,
                        licenseName = track.licenseName
                    )
                )
            } else {
                val friendlyMessage = when (t) {
                    is InsufficientStorageException -> t.message ?: "Недостаточно свободной памяти."
                    is HttpDownloadException -> t.message ?: "Ошибка сервера при загрузке."
                    is IOException -> t.message ?: "Ошибка сети или обрыв соединения во время загрузки."
                    else -> "Не удалось скачать композицию. Попробуйте ещё раз."
                }
                updateState(
                    TrackDownloadState(
                        trackId = track.id,
                        status = DownloadStatus.FAILED,
                        progress = 0f,
                        errorMessage = friendlyMessage
                    )
                )
                downloadedTrackDao.upsert(
                    DownloadedTrackEntity(
                        trackId = track.id,
                        localFilePath = "",
                        fileSizeBytes = 0L,
                        status = DownloadStatus.FAILED.name,
                        errorMessage = friendlyMessage,
                        sourceProvider = track.sourceProvider.id,
                        licenseName = track.licenseName
                    )
                )
            }
        } finally {
            activeDownloads.remove(track.id)
            cancelledIds.remove(track.id)
        }
    }

    private suspend fun coroutineContextIsActive(): Boolean = kotlin.coroutines.coroutineContext.isActive

    private suspend fun markMissingOrCorrupt(trackId: String, message: String) {
        downloadedTrackDao.deleteByTrackId(trackId)
        updateState(
            TrackDownloadState(
                trackId = trackId,
                status = DownloadStatus.FAILED,
                errorMessage = message
            )
        )
    }

    private suspend fun cacheTrackMetadata(track: Track) {
        cachedTrackDao.upsert(
            CachedTrackEntity(
                id = track.id,
                title = track.title,
                artist = track.artist,
                artistId = track.artistId,
                album = track.album,
                albumId = track.albumId,
                durationMs = track.durationMs,
                streamUrl = track.streamUrl,
                downloadUrl = track.downloadUrl,
                isStreamable = track.isStreamable,
                isDownloadable = track.isDownloadable,
                artworkUrl = track.artworkUrl,
                genre = track.genre,
                moodId = track.mood.id,
                tempoBpm = track.tempoBpm,
                energy = track.energy,
                sourceProvider = track.sourceProvider.id,
                licenseName = track.licenseName,
                licenseUrl = track.licenseUrl,
                accentColorHex = track.accentColorHex,
                secondaryColorHex = track.secondaryColorHex,
                cachedAt = System.currentTimeMillis()
            )
        )
    }

    private fun updateState(state: TrackDownloadState) {
        _downloadStates.update { it + (state.trackId to state) }
    }

    private fun sanitizeId(trackId: String): String =
        trackId.replace(Regex("[^a-zA-Z0-9._-]"), "_")

    fun partFileFor(trackId: String): File = File(downloadsDir, "${sanitizeId(trackId)}.part")

    fun targetFileFor(trackId: String): File = File(downloadsDir, "${sanitizeId(trackId)}.mp3")

    private class InsufficientStorageException(message: String) : IOException(message)

    companion object {
        const val MIN_VALID_AUDIO_BYTES = 1024L
        private const val PROGRESS_EMIT_INTERVAL_MS = 120L

        fun computeFileSha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(16 * 1024)
            FileInputStream(file).use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
