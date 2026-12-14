package com.example.musicplayer.domain.usecase

import com.example.musicplayer.data.download.TrackDownloadManager
import com.example.musicplayer.data.local.entities.DownloadedTrackEntity
import com.example.musicplayer.domain.model.DownloadStatus
import com.example.musicplayer.domain.model.DownloadedDuplicateGroup
import com.example.musicplayer.domain.model.DownloadedDuplicateItem
import com.example.musicplayer.domain.model.DuplicateMatchType
import com.example.musicplayer.domain.model.Track
import java.io.File

/**
 * Detects duplicate audio files EXCLUSIVELY among files downloaded inside PulseWave's
 * internal app storage (`downloaded_tracks` with status COMPLETED).
 *
 * Strictly forbids scanning device MediaStore or external user directories.
 *
 * Detection criteria (in priority order):
 * 1. Exact SHA-256 checksum (and file size)
 * 2. Canonical source track identifier (provider + normalized source key)
 * 3. Normalized track metadata (title + artist) with matching file size or metadata
 */
object DownloadedDuplicateDetector {

    fun detectDuplicates(
        downloadedEntities: List<DownloadedTrackEntity>,
        tracksById: Map<String, Track>,
        activeQueueTrackIds: Set<String> = emptySet(),
        favoriteTrackIds: Set<String> = emptySet(),
        fileExistsChecker: (String) -> Boolean = { path ->
            path.isNotBlank() && File(path).let { it.exists() && it.isFile }
        },
        sha256Provider: (DownloadedTrackEntity) -> String? = { entity ->
            entity.checksumSha256?.takeIf { it.isNotBlank() } ?: run {
                val f = File(entity.localFilePath)
                if (f.exists() && f.isFile) runCatching { TrackDownloadManager.computeFileSha256(f) }.getOrNull() else null
            }
        }
    ): List<DownloadedDuplicateGroup> {
        val completedValid = downloadedEntities
            .filter { it.status == DownloadStatus.COMPLETED.name && fileExistsChecker(it.localFilePath) }

        if (completedValid.size < 2) return emptyList()

        val items = completedValid.map { entity ->
            val track = tracksById[entity.trackId]
            val resolvedHash = sha256Provider(entity)?.lowercase()
            val actualSize = entity.fileSizeBytes.takeIf { it > 0L }
                ?: runCatching { File(entity.localFilePath).length() }.getOrDefault(0L)
            DownloadedDuplicateItem(
                trackId = entity.trackId,
                track = track,
                title = track?.title ?: entity.trackId,
                artist = track?.artist ?: "Неизвестный исполнитель",
                localFilePath = entity.localFilePath,
                fileSizeBytes = actualSize,
                checksumSha256 = resolvedHash,
                sourceProvider = entity.sourceProvider.ifBlank { track?.sourceProvider?.id.orEmpty() },
                downloadedAt = entity.downloadedAt,
                isInActiveQueue = entity.trackId in activeQueueTrackIds
            )
        }

        val assignedIds = mutableSetOf<String>()
        val groups = mutableListOf<DownloadedDuplicateGroup>()

        fun pickRecommendedKeep(groupItems: List<DownloadedDuplicateItem>): String {
            return groupItems
                .sortedWith(
                    compareByDescending<DownloadedDuplicateItem> { it.isInActiveQueue }
                        .thenByDescending { it.trackId in favoriteTrackIds }
                        .thenByDescending { it.fileSizeBytes }
                        .thenBy { it.downloadedAt }
                )
                .first()
                .trackId
        }

        // Pass 1: Exact SHA-256 match
        items.filter { !it.checksumSha256.isNullOrBlank() }
            .groupBy { it.checksumSha256!! }
            .filter { (_, list) -> list.size > 1 }
            .forEach { (hash, list) ->
                val sameSize = list.map { it.fileSizeBytes }.distinct().size == 1
                val reason = if (sameSize) {
                    "Идентичный SHA-256 и размер файла"
                } else {
                    "Идентичная контрольная сумма SHA-256"
                }
                groups += DownloadedDuplicateGroup(
                    groupId = "sha256_$hash",
                    matchType = DuplicateMatchType.EXACT_SHA256,
                    matchReason = reason,
                    items = list.sortedBy { it.downloadedAt },
                    recommendedKeepTrackId = pickRecommendedKeep(list)
                )
                list.forEach { assignedIds += it.trackId }
            }

        // Pass 2: Same canonical source ID (provider + base track identifier stripped of copy suffixes)
        val remainingAfterSha = items.filter { it.trackId !in assignedIds }
        remainingAfterSha
            .groupBy { canonicalSourceKey(it) }
            .filter { (key, list) -> key.isNotBlank() && list.size > 1 }
            .forEach { (sourceKey, list) ->
                groups += DownloadedDuplicateGroup(
                    groupId = "src_$sourceKey",
                    matchType = DuplicateMatchType.SAME_SOURCE_ID,
                    matchReason = "Одинаковый идентификатор источника",
                    items = list.sortedBy { it.downloadedAt },
                    recommendedKeepTrackId = pickRecommendedKeep(list)
                )
                list.forEach { assignedIds += it.trackId }
            }

        // Pass 3: Normalized metadata (title + artist) & optional size match
        val remainingAfterSource = items.filter { it.trackId !in assignedIds }
        remainingAfterSource
            .groupBy { normalizedMetadataKey(it.title, it.artist) }
            .filter { (key, list) -> key.isNotBlank() && list.size > 1 }
            .forEach { (metaKey, list) ->
                val sameSize = list.map { it.fileSizeBytes }.distinct().size == 1 && list.first().fileSizeBytes > 0L
                val matchType = if (sameSize) DuplicateMatchType.SAME_METADATA_AND_SIZE else DuplicateMatchType.SAME_METADATA
                val reason = if (sameSize) {
                    "Совпадают метаданные и размер файла"
                } else {
                    "Совпадают название и исполнитель"
                }
                groups += DownloadedDuplicateGroup(
                    groupId = "meta_$metaKey",
                    matchType = matchType,
                    matchReason = reason,
                    items = list.sortedBy { it.downloadedAt },
                    recommendedKeepTrackId = pickRecommendedKeep(list)
                )
                list.forEach { assignedIds += it.trackId }
            }

        return groups.sortedByDescending { it.potentialSavingsBytes }
    }

    internal fun canonicalSourceKey(item: DownloadedDuplicateItem): String {
        val provider = item.sourceProvider.trim().lowercase()
        val rawId = item.trackId.trim().lowercase()
            .replace(Regex("(_copy\\d*|_dup\\d*|-copy\\d*|-dup\\d*)$"), "")
        if (rawId.isBlank()) return ""
        return if (provider.isNotBlank()) "$provider::$rawId" else rawId
    }

    internal fun normalizedMetadataKey(title: String, artist: String): String {
        val normTitle = title.trim().lowercase()
            .replace(Regex("\\((remastered|official|audio|hq|copy|duplicate)\\)"), "")
            .replace(Regex("[^\\p{L}\\p{Nd}]+"), " ")
            .trim()
        val normArtist = artist.trim().lowercase()
            .replace(Regex("[^\\p{L}\\p{Nd}]+"), " ")
            .trim()
        if (normTitle.isBlank() || normArtist.isBlank() || normArtist == "неизвестный исполнитель") return ""
        return "$normArtist|$normTitle"
    }
}
