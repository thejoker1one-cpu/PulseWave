package com.example.musicplayer.data.media

import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Pure JVM disk LRU cache for album cover images stored inside `cacheDir/covers/`.
 * Enforces maximum disk size and automatically evicts oldest-accessed files.
 */
class CoverDiskCache(
    private val cacheDir: File,
    private val maxSizeBytes: Long = DEFAULT_MAX_CACHE_BYTES
) {
    private val lock = Any()

    fun get(urlKey: String): ByteArray? = synchronized(lock) {
        val file = fileForKey(urlKey)
        if (!file.exists() || !file.isFile || file.length() <= 0L) return null
        return runCatching {
            file.setLastModified(System.currentTimeMillis())
            file.readBytes()
        }.getOrNull()
    }

    fun put(urlKey: String, bytes: ByteArray): Boolean = synchronized(lock) {
        if (bytes.isEmpty() || bytes.size > maxSizeBytes) return false
        if (!cacheDir.exists() && !cacheDir.mkdirs()) return false

        val target = fileForKey(urlKey)
        val tmp = File(cacheDir, "${target.name}.tmp")
        return try {
            FileOutputStream(tmp).use { it.write(bytes) }
            if (target.exists()) target.delete()
            val renamed = tmp.renameTo(target)
            if (renamed) {
                target.setLastModified(System.currentTimeMillis())
                evictIfNeeded()
            } else {
                tmp.delete()
            }
            renamed
        } catch (_: Throwable) {
            tmp.delete()
            false
        }
    }

    fun contains(urlKey: String): Boolean = synchronized(lock) {
        val file = fileForKey(urlKey)
        file.exists() && file.isFile && file.length() > 0L
    }

    fun currentSizeBytes(): Long = synchronized(lock) {
        if (!cacheDir.exists()) return 0L
        cacheDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".img") }
            ?.sumOf { it.length().coerceAtLeast(0L) }
            ?: 0L
    }

    fun evictIfNeeded(): Int = synchronized(lock) {
        if (!cacheDir.exists()) return 0
        val files = cacheDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".img") }
            ?.sortedBy { it.lastModified() }
            ?: return 0

        var total = files.sumOf { it.length().coerceAtLeast(0L) }
        var removed = 0
        for (file in files) {
            if (total <= maxSizeBytes) break
            val len = file.length().coerceAtLeast(0L)
            if (file.delete()) {
                total -= len
                removed++
            }
        }
        removed
    }

    fun clear() = synchronized(lock) {
        cacheDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    private fun fileForKey(key: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(key.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(cacheDir, "$digest.img")
    }

    companion object {
        const val DEFAULT_MAX_CACHE_BYTES = 40L * 1024L * 1024L // 40 MB disk cache cap
    }
}
