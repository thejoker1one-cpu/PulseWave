package com.example.musicplayer.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.musicplayer.domain.model.CoverQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Two-level cover artwork loader:
 * 1. In-memory RAM LruCache for instant rendering.
 * 2. Persistent disk LRU cache in `cacheDir/covers/` so HTTPS covers render offline
 *    without redundant network traffic and obey a strict size cap.
 * 3. Safe fallback to local file / embedded artwork when applicable.
 */
object AlbumArtLoader {

    private val ramCache = object : LruCache<String, ImageBitmap>(120) {}

    fun getFromRamCache(
        artworkUrl: String? = null,
        albumArtUri: String? = null,
        contentUri: String? = null,
        quality: CoverQuality = CoverQuality.HIGH
    ): ImageBitmap? {
        val key = "${artworkUrl.orEmpty()}|${albumArtUri.orEmpty()}|${contentUri.orEmpty()}|${quality.name}"
        return ramCache.get(key)
    }

    @Volatile
    private var diskCache: CoverDiskCache? = null

    @Volatile
    private var httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun configure(context: Context, client: OkHttpClient) {
        httpClient = client
        if (diskCache == null) {
            diskCache = CoverDiskCache(File(context.applicationContext.cacheDir, "covers"))
        }
    }

    private fun getDiskCache(context: Context): CoverDiskCache {
        return diskCache ?: synchronized(this) {
            diskCache ?: CoverDiskCache(File(context.applicationContext.cacheDir, "covers"))
                .also { diskCache = it }
        }
    }

    suspend fun loadArtwork(
        context: Context,
        artworkUrl: String? = null,
        albumArtUri: String? = null,
        contentUri: String? = null,
        quality: CoverQuality = CoverQuality.HIGH
    ): ImageBitmap? {
        val key = "${artworkUrl.orEmpty()}|${albumArtUri.orEmpty()}|${contentUri.orEmpty()}|${quality.name}"
        ramCache.get(key)?.let { return it }

        val targetPx = if (quality == CoverQuality.HIGH) 512 else 256
        return withContext(Dispatchers.IO) {
            val bitmap = decodeFromRemoteOrDiskCache(context, artworkUrl, targetPx)
                ?: decodeFromAlbumArtUri(context, albumArtUri, targetPx)
                ?: decodeEmbeddedArt(context, contentUri, targetPx)

            val imageBitmap = bitmap?.asImageBitmap()
            if (imageBitmap != null) {
                ramCache.put(key, imageBitmap)
            }
            imageBitmap
        }
    }

    private fun decodeFromRemoteOrDiskCache(
        context: Context,
        artworkUrl: String?,
        targetPx: Int
    ): Bitmap? {
        val url = artworkUrl?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?: return null
        val cache = getDiskCache(context)

        // 1. Check disk cache first (works 100% offline with zero network requests!)
        cache.get(url)?.let { cachedBytes ->
            decodeScaledBitmap(cachedBytes, targetPx)?.let { return it }
        }

        // 2. Fetch over HTTPS and store in disk cache
        val fetchedBytes = fetchImageBytes(url) ?: return null
        val bitmap = decodeScaledBitmap(fetchedBytes, targetPx) ?: return null
        cache.put(url, fetchedBytes)
        return bitmap
    }

    private fun fetchImageBytes(url: String): ByteArray? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "PulseWave-Android/1.0")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val bytes = response.body?.bytes() ?: return null
                // Cap individual image at 6 MB for safety
                if (bytes.isEmpty() || bytes.size > 6 * 1024 * 1024) null else bytes
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeScaledBitmap(bytes: ByteArray, targetPx: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, targetPx)
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeFromAlbumArtUri(context: Context, albumArtUri: String?, targetPx: Int): Bitmap? {
        if (albumArtUri.isNullOrBlank()) return null
        return try {
            val uri = Uri.parse(albumArtUri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, targetPx)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeEmbeddedArt(context: Context, contentUri: String?, targetPx: Int): Bitmap? {
        if (contentUri.isNullOrBlank()) return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.parse(contentUri))
            val bytes = retriever.embeddedPicture ?: return null
            decodeScaledBitmap(bytes, targetPx)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun computeInSampleSize(width: Int, height: Int, targetPx: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        while ((width / sample) > targetPx * 2 || (height / sample) > targetPx * 2) {
            sample *= 2
        }
        return sample
    }
}
