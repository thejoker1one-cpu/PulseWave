package com.example.musicplayer.data.download

import android.os.StatFs
import java.io.File
import java.util.Locale

fun interface FreeSpaceProvider {
    fun getAvailableBytes(directory: File): Long
}

class AndroidFreeSpaceProvider : FreeSpaceProvider {
    override fun getAvailableBytes(directory: File): Long {
        return runCatching {
            if (!directory.exists()) {
                directory.mkdirs()
            }
            StatFs(directory.absolutePath).availableBytes
        }.getOrDefault(0L)
    }
}

sealed interface StorageCheckResult {
    data class Sufficient(val availableBytes: Long) : StorageCheckResult
    data class Insufficient(val availableBytes: Long, val requiredBytes: Long) : StorageCheckResult
}

/**
 * Checks free internal storage before downloading audio tracks into `filesDir/downloads/`
 * and enforces a safety headroom buffer so downloads never exhaust device storage.
 */
class StorageSpaceChecker(
    val downloadsDir: File,
    private val freeSpaceProvider: FreeSpaceProvider = AndroidFreeSpaceProvider(),
    val safetyBufferBytes: Long = DEFAULT_SAFETY_BUFFER_BYTES
) {
    fun getAvailableBytes(): Long = freeSpaceProvider.getAvailableBytes(downloadsDir).coerceAtLeast(0L)

    fun getUsedDownloadsBytes(): Long {
        if (!downloadsDir.exists() || !downloadsDir.isDirectory) return 0L
        return downloadsDir.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".part") }
            ?.sumOf { it.length().coerceAtLeast(0L) }
            ?: 0L
    }

    fun checkSpaceForDownload(expectedFileBytes: Long): StorageCheckResult {
        val estimatedSize = if (expectedFileBytes > 0L) expectedFileBytes else DEFAULT_UNKNOWN_FILE_ESTIMATE_BYTES
        val required = estimatedSize + safetyBufferBytes
        val available = getAvailableBytes()
        return if (available >= required) {
            StorageCheckResult.Sufficient(available)
        } else {
            StorageCheckResult.Insufficient(availableBytes = available, requiredBytes = required)
        }
    }

    companion object {
        const val DEFAULT_SAFETY_BUFFER_BYTES = 50L * 1024L * 1024L // 50 MB safety reserve
        const val DEFAULT_UNKNOWN_FILE_ESTIMATE_BYTES = 12L * 1024L * 1024L // 12 MB fallback when Content-Length is absent

        fun formatBytes(bytes: Long): String {
            val safe = bytes.coerceAtLeast(0L)
            return when {
                safe >= 1024L * 1024L * 1024L ->
                    String.format(Locale.US, "%.2f ГБ", safe / (1024.0 * 1024.0 * 1024.0))
                safe >= 1024L * 1024L ->
                    String.format(Locale.US, "%.1f МБ", safe / (1024.0 * 1024.0))
                safe >= 1024L ->
                    String.format(Locale.US, "%.0f КБ", safe / 1024.0)
                else -> "$safe Б"
            }
        }
    }
}
