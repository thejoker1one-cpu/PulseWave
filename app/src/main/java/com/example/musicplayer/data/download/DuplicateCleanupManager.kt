package com.example.musicplayer.data.download

import com.example.musicplayer.domain.model.DownloadedDuplicateGroup
import com.example.musicplayer.domain.model.DuplicateDeleteResult

/**
 * Safely deletes confirmed duplicate copies from PulseWave's internal download storage and Room.
 *
 * Safety invariants:
 * - Never auto-deletes without explicit user selection and confirmation.
 * - Never deletes the last remaining copy in any duplicate group.
 * - Never deletes any file currently playing or referenced in the active playback queue.
 */
class DuplicateCleanupManager(
    private val deleteDownloadAction: suspend (String) -> Unit
) {
    suspend fun deleteSelectedCopies(
        group: DownloadedDuplicateGroup,
        trackIdsToDelete: Set<String>,
        activeQueueTrackIds: Set<String>
    ): DuplicateDeleteResult {
        if (trackIdsToDelete.isEmpty()) {
            return DuplicateDeleteResult.Blocked("Не выбрано ни одной копии для удаления.")
        }

        val groupTrackIds = group.items.map { it.trackId }.toSet()
        val validTargets = trackIdsToDelete.filter { it in groupTrackIds }
        if (validTargets.isEmpty()) {
            return DuplicateDeleteResult.Blocked("Выбранные файлы не принадлежат указанной группе дубликатов.")
        }

        // Protection 1: Always preserve at least one copy in the group
        val remainingCount = groupTrackIds.size - validTargets.size
        if (remainingCount < 1) {
            return DuplicateDeleteResult.Blocked(
                "Нельзя удалить последнюю доступную копию композиции. Выберите файл, который нужно сохранить."
            )
        }

        // Protection 2: Never delete files currently used by active playback queue
        val blockedByQueue = validTargets.firstOrNull { it in activeQueueTrackIds }
        if (blockedByQueue != null) {
            return DuplicateDeleteResult.Blocked(
                "Нельзя удалить файл, который сейчас воспроизводится или находится в активной очереди."
            )
        }

        var freedBytes = 0L
        val deletedIds = mutableListOf<String>()
        val itemsById = group.items.associateBy { it.trackId }

        for (trackId in validTargets) {
            deleteDownloadAction(trackId)
            deletedIds += trackId
            freedBytes += itemsById[trackId]?.fileSizeBytes?.coerceAtLeast(0L) ?: 0L
        }

        return DuplicateDeleteResult.Success(
            deletedTrackIds = deletedIds,
            freedBytes = freedBytes
        )
    }
}
