package com.example.musicplayer.playback

import com.example.musicplayer.data.download.TrackDownloadManager
import com.example.musicplayer.data.local.entities.DownloadedTrackEntity
import com.example.musicplayer.data.remote.NetworkConnectivity
import com.example.musicplayer.domain.model.DownloadStatus
import com.example.musicplayer.domain.model.Track
import java.io.File

sealed interface ResolvedPlaybackSource {
    data class LocalOffline(
        val uriString: String,
        val localFilePath: String,
        val track: Track
    ) : ResolvedPlaybackSource

    data class OnlineStream(
        val streamUrl: String,
        val track: Track,
        val staleDownloadDetected: Boolean = false
    ) : ResolvedPlaybackSource

    data class UnavailableOffline(
        val userMessage: String,
        val staleDownloadDetected: Boolean = false
    ) : ResolvedPlaybackSource

    data class DemoNotPlayable(
        val userMessage: String
    ) : ResolvedPlaybackSource

    data class UnavailableError(
        val userMessage: String,
        val staleDownloadDetected: Boolean = false
    ) : ResolvedPlaybackSource
}

/**
 * Single authoritative source resolver for Media3 playback.
 *
 * Resolution rules:
 * 1. DEMO items are never playable.
 * 2. Completed in-app downloaded files (verified on disk, non-empty, not `.part`, valid SHA-256)
 *    always take priority and play 100% offline.
 * 3. Incomplete/corrupt local downloads are never played and trigger stale Room cleanup.
 * 4. If no valid local file exists, valid HTTPS `streamUrl` plays when online.
 * 5. When offline and not downloaded, returns a clear user-facing offline error.
 */
class TrackSourceResolver(
    private val networkConnectivity: NetworkConnectivity,
    private val fileIntegrityValidator: (File, String?) -> Boolean = ::defaultVerifyFile
) {

    fun resolve(
        track: Track,
        downloadedRecord: DownloadedTrackEntity?
    ): ResolvedPlaybackSource {
        if (track.isDemo) {
            return ResolvedPlaybackSource.DemoNotPlayable(
                "DEMO: «${track.title}» — демонстрационная карточка без аудиофайла."
            )
        }

        var staleDownloadDetected = false

        // 1. Check completed downloaded file in internal storage
        val candidatePath = when {
            downloadedRecord?.status == DownloadStatus.COMPLETED.name &&
                downloadedRecord.localFilePath.isNotBlank() -> downloadedRecord.localFilePath
            !track.localFilePath.isNullOrBlank() -> track.localFilePath
            else -> null
        }

        if (candidatePath != null) {
            val file = File(candidatePath)
            val expectedSha = downloadedRecord?.checksumSha256
            if (!candidatePath.endsWith(".part") && fileIntegrityValidator(file, expectedSha)) {
                return ResolvedPlaybackSource.LocalOffline(
                    uriString = file.toURI().toString(),
                    localFilePath = file.absolutePath,
                    track = track.copy(localFilePath = file.absolutePath)
                )
            } else {
                // Local downloaded file was removed, corrupted, or incomplete
                staleDownloadDetected = true
            }
        }

        // 2. Support legacy contentUri during safe migration
        if (track.contentUri.isNotBlank() && track.streamUrl.isBlank()) {
            return ResolvedPlaybackSource.LocalOffline(
                uriString = track.contentUri,
                localFilePath = track.filePath.orEmpty(),
                track = track
            )
        }

        // 3. Fallback to HTTPS streaming when online
        val validStreamUrl = track.streamUrl.trim()
            .takeIf { track.isStreamable && (it.startsWith("https://") || it.startsWith("http://")) }

        if (validStreamUrl != null) {
            return if (networkConnectivity.isOnlineNow()) {
                ResolvedPlaybackSource.OnlineStream(
                    streamUrl = validStreamUrl,
                    track = track.copy(localFilePath = null),
                    staleDownloadDetected = staleDownloadDetected
                )
            } else {
                val msg = if (staleDownloadDetected) {
                    "Скачанный файл «${track.title}» повреждён или удалён, а интернет отключён."
                } else {
                    "Нет подключения к интернету. Композиция «${track.title}» не скачана — откройте раздел «Загрузки»."
                }
                ResolvedPlaybackSource.UnavailableOffline(
                    userMessage = msg,
                    staleDownloadDetected = staleDownloadDetected
                )
            }
        }

        return ResolvedPlaybackSource.UnavailableError(
            userMessage = if (staleDownloadDetected) {
                "Скачанный файл «${track.title}» повреждён и не имеет доступного онлайн-потока."
            } else {
                "Для композиции «${track.title}» нет доступного источника воспроизведения."
            },
            staleDownloadDetected = staleDownloadDetected
        )
    }

    companion object {
        fun defaultVerifyFile(file: File, expectedSha256: String?): Boolean {
            if (!file.exists() || !file.isFile) return false
            if (file.name.endsWith(".part")) return false
            if (file.length() < TrackDownloadManager.MIN_VALID_AUDIO_BYTES) return false
            if (!expectedSha256.isNullOrBlank()) {
                val actual = runCatching { TrackDownloadManager.computeFileSha256(file) }.getOrNull()
                if (actual == null || !actual.equals(expectedSha256, ignoreCase = true)) {
                    return false
                }
            }
            return true
        }
    }
}
