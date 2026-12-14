package com.example.musicplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicplayer.R
import com.example.musicplayer.domain.model.Album
import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.DownloadStatus
import com.example.musicplayer.domain.model.GenreCategory
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Playlist
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.model.TrackDownloadState
import com.example.musicplayer.ui.theme.ErrorRed
import com.example.musicplayer.ui.theme.TextMuted
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen

@Composable
fun TrackModeBadge(
    isOffline: Boolean,
    modifier: Modifier = Modifier
) {
    if (!isOffline) return
    Box(
        modifier = modifier
            .size(16.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(VibrantGreen),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.DownloadDone,
            contentDescription = "Офлайн",
            tint = Color.Black,
            modifier = Modifier.size(11.dp)
        )
    }
}

/**
 * Clean Spotify-style track row: crisp 48dp artwork, bold title (green when playing),
 * clean artist subtitle (no noisy technical badges), subtle download/favorite/menu icons.
 */
@Composable
fun TrackRowItem(
    track: Track,
    isCurrent: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    indexNumber: Int? = null,
    downloadState: TrackDownloadState? = null,
    onDownloadClick: (() -> Unit)? = null,
    onCancelDownloadClick: (() -> Unit)? = null,
    onRetryDownloadClick: (() -> Unit)? = null,
    onAddToPlaylistClick: (() -> Unit)? = null,
    onAddToQueueClick: (() -> Unit)? = null,
    onArtistClick: (() -> Unit)? = null
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val effectiveDownloadStatus = downloadState?.status
        ?: if (track.isDownloadedLocally) DownloadStatus.COMPLETED else DownloadStatus.NOT_DOWNLOADED
    val isOfflineReady = track.isDownloadedLocally || effectiveDownloadStatus == DownloadStatus.COMPLETED

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (indexNumber != null) {
            Text(
                text = indexNumber.toString(),
                style = MaterialTheme.typography.titleSmall,
                color = if (isCurrent) VibrantGreen else TextMuted,
                modifier = Modifier.width(24.dp),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        Box(
            modifier = Modifier
                .size(50.dp)
                .minecraftSlot(
                    backgroundColor = Color(0xFF17191E),
                    selected = isCurrent,
                    accentColor = VibrantGreen,
                    bevelWidth = 1.5.dp
                )
                .padding(2.dp)
        ) {
            AlbumArtwork(
                title = track.title,
                accentColorHex = track.accentColorHex,
                secondaryColorHex = track.secondaryColorHex,
                artworkUrl = track.artworkUrl,
                albumArtUri = track.albumArtUri,
                modifier = Modifier.size(46.dp),
                shape = RoundedCornerShape(0.dp),
                iconSize = 20.dp
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 15.sp
                ),
                color = if (isCurrent) VibrantGreen else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (isOfflineReady) {
                    TrackModeBadge(isOffline = true)
                }
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Download control for directly downloadable tracks & Spotify tracks (resolved on demand)
        if ((track.isDownloadable || track.sourceProvider == MusicSourceProvider.SPOTIFY) && !isOfflineReady) {
            when (effectiveDownloadStatus) {
                DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING -> {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable { onCancelDownloadClick?.invoke() },
                        contentAlignment = Alignment.Center
                    ) {
                        val progress = downloadState?.progress ?: -1f
                        if (progress in 0f..1f) {
                            CircularProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.size(20.dp),
                                color = VibrantGreen,
                                strokeWidth = 2.dp
                            )
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = VibrantGreen,
                                strokeWidth = 2.dp
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Отмена",
                            tint = Color.White,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }

                DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                    if (onRetryDownloadClick != null) {
                        IconButton(onClick = onRetryDownloadClick, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Повторить",
                                tint = ErrorRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                DownloadStatus.NOT_DOWNLOADED -> {
                    if (onDownloadClick != null) {
                        IconButton(onClick = onDownloadClick, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Скачать",
                                tint = TextMuted,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                DownloadStatus.COMPLETED -> Unit
            }
        }

        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(R.string.favorites),
                tint = if (isFavorite) VibrantGreen else TextMuted,
                modifier = Modifier.size(19.dp)
            )
        }

        if (onAddToPlaylistClick != null || onAddToQueueClick != null || onArtistClick != null) {
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.more_options),
                        tint = TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    if (onAddToPlaylistClick != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.add_to_playlist)) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onAddToPlaylistClick()
                            }
                        )
                    }
                    if (onAddToQueueClick != null) {
                        DropdownMenuItem(
                            text = { Text("Добавить в очередь") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onAddToQueueClick()
                            }
                        )
                    }
                    if (onArtistClick != null) {
                        DropdownMenuItem(
                            text = { Text("Перейти к исполнителю") },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onArtistClick()
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Pure Spotify-style Square Cover Card: clean edge-to-edge album artwork (6dp corners),
 * bold title and muted artist below — zero noisy badges over the cover art.
 */
@Composable
fun SquareTrackCard(
    track: Track,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardSizeDp: Int = 148,
    downloadState: TrackDownloadState? = null,
    onDownloadClick: (() -> Unit)? = null
) {
    val isOffline = track.isDownloadedLocally || downloadState?.status == DownloadStatus.COMPLETED
    val isDownloading = downloadState?.status == DownloadStatus.DOWNLOADING ||
        downloadState?.status == DownloadStatus.QUEUED

    Column(
        modifier = modifier
            .width((cardSizeDp + 10).dp)
            .minecraftPanel(backgroundColor = MaterialTheme.colorScheme.surfaceVariant, bevelWidth = 2.dp)
            .clickable(onClick = onClick)
            .padding(6.dp)
    ) {
        Box {
            AlbumArtwork(
                title = track.title,
                accentColorHex = track.accentColorHex,
                secondaryColorHex = track.secondaryColorHex,
                artworkUrl = track.artworkUrl,
                albumArtUri = track.albumArtUri,
                modifier = Modifier.size(cardSizeDp.dp),
                shape = RoundedCornerShape(0.dp),
                iconSize = 40.dp
            )
            if (isOffline) {
                TrackModeBadge(
                    isOffline = true,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                )
            } else if (isDownloading) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(18.dp),
                    color = VibrantGreen,
                    strokeWidth = 2.dp
                )
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = track.artist,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Minecraft Player-Head Style Square Framed Artist Card!
 */
@Composable
fun ArtistCircleCard(
    artist: Artist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(126.dp)
            .minecraftPanel(backgroundColor = MaterialTheme.colorScheme.surfaceVariant, bevelWidth = 2.dp)
            .clickable(onClick = onClick)
            .padding(7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(110.dp)
                .minecraftSlot(backgroundColor = Color(0xFF16181C), bevelWidth = 1.5.dp)
                .padding(2.dp)
        ) {
            AlbumArtwork(
                title = artist.name,
                accentColorHex = artist.accentColorHex,
                secondaryColorHex = artist.secondaryColorHex,
                artworkUrl = artist.artworkUrl,
                modifier = Modifier.size(106.dp),
                shape = RoundedCornerShape(0.dp),
                showMonogram = true
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = artist.name,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Исполнитель",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = TextSecondary,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun DailyMixCard(
    playlist: Playlist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(playlist.coverColorHex)
    Column(
        modifier = modifier
            .width(150.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(144.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.linearGradient(colors = listOf(accent, Color(0xFF1A1A1A))))
                .padding(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(24.dp)
                    .align(Alignment.TopEnd)
            )
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = playlist.name,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "Плейлист • ${stringResource(R.string.tracks_count, playlist.trackIds.size)}",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Authentic Spotify Search Browse Tile: vibrant saturated genre color card with a
 * tilted (+24°) album artwork cover tucked cleanly into the bottom-right corner with drop shadow!
 */
@Composable
fun GenreMoodCard(
    category: GenreCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverArtworkUrl: String? = null,
    coverAlbumTitle: String? = null
) {
    val primary = Color(category.colorHex)
    val secondary = Color(category.secondaryColorHex)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(102.dp)
            .minecraftPanel(
                backgroundColor = primary,
                lightBevel = Color.White.copy(alpha = 0.28f),
                darkBevel = Color.Black.copy(alpha = 0.35f),
                bevelWidth = 2.dp
            )
            .clip(RoundedCornerShape(0.dp))
            .clickable(onClick = onClick)
    ) {
        // Bold Spotify Genre Label (top-left, clear of the tilted album cover)
        Text(
            text = category.name,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                lineHeight = 20.sp
            ),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(0.68f)
                .padding(start = 12.dp, top = 12.dp)
        )

        // Iconic Spotify Tilted Album Cover tucked into bottom-right corner!
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 12.dp, y = 8.dp)
                .rotate(24f)
                .size(72.dp)
                .shadow(elevation = 10.dp, shape = RoundedCornerShape(6.dp))
                .clip(RoundedCornerShape(6.dp))
        ) {
            AlbumArtwork(
                title = coverAlbumTitle ?: category.name,
                accentColorHex = category.secondaryColorHex,
                secondaryColorHex = category.colorHex,
                artworkUrl = coverArtworkUrl,
                modifier = Modifier.size(72.dp),
                shape = RoundedCornerShape(6.dp),
                iconSize = 26.dp,
                showMonogram = coverArtworkUrl.isNullOrBlank()
            )
        }

        // Subtle inner rim highlight at bottom edge for depth
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 10.dp)
                .width(24.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(secondary.copy(alpha = 0.65f))
        )
    }
}

/**
 * Clean Spotify Album Card: pure 144dp album cover, bold title, "Альбом • Artist".
 */
@Composable
fun AlbumCardItem(
    album: Album,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(154.dp)
            .minecraftPanel(backgroundColor = MaterialTheme.colorScheme.surfaceVariant, bevelWidth = 2.dp)
            .clickable(onClick = onClick)
            .padding(6.dp)
    ) {
        AlbumArtwork(
            title = album.title,
            accentColorHex = album.accentColorHex,
            secondaryColorHex = 0xFF181818,
            artworkUrl = album.artworkUri,
            modifier = Modifier.size(142.dp),
            shape = RoundedCornerShape(0.dp),
            iconSize = 38.dp
        )
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = album.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "Альбом • ${album.artistName}",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
