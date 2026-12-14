package com.example.musicplayer.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.musicplayer.data.media.AlbumArtLoader
import com.example.musicplayer.domain.model.CoverQuality

/**
 * Reusable cover artwork container.
 * Loads real embedded or MediaStore album artwork asynchronously with LRU caching;
 * falls back cleanly to the signature PulseWave gradient cover when unavailable.
 */
@Composable
fun AlbumArtwork(
    title: String,
    accentColorHex: Long,
    secondaryColorHex: Long = 0xFF181818,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(2.dp),
    iconSize: Dp = 28.dp,
    showMonogram: Boolean = false,
    artworkUrl: String? = null,
    albumArtUri: String? = null,
    contentUri: String? = null,
    coverQuality: CoverQuality = CoverQuality.HIGH
) {
    val context = LocalContext.current
    var bitmap by remember(artworkUrl, albumArtUri, contentUri, coverQuality) {
        mutableStateOf(
            AlbumArtLoader.getFromRamCache(
                artworkUrl = artworkUrl,
                albumArtUri = albumArtUri,
                contentUri = contentUri,
                quality = coverQuality
            )
        )
    }

    LaunchedEffect(artworkUrl, albumArtUri, contentUri, coverQuality) {
        if (bitmap != null) return@LaunchedEffect
        bitmap = if (!artworkUrl.isNullOrBlank() || !albumArtUri.isNullOrBlank() || !contentUri.isNullOrBlank()) {
            AlbumArtLoader.loadArtwork(
                context = context,
                artworkUrl = artworkUrl,
                albumArtUri = albumArtUri,
                contentUri = contentUri,
                quality = coverQuality
            )
        } else {
            null
        }
    }

    val startColor = Color(accentColorHex)
    val endColor = Color(secondaryColorHex)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        startColor.copy(alpha = 0.9f),
                        endColor.copy(alpha = 0.95f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (showMonogram && title.isNotBlank()) {
            Text(
                text = title.trim().take(2).uppercase(),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White.copy(alpha = 0.92f)
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = title,
                tint = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
