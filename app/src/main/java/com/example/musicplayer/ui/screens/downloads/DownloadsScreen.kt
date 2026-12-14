package com.example.musicplayer.ui.screens.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.musicplayer.R
import com.example.musicplayer.data.download.StorageSpaceChecker
import com.example.musicplayer.domain.model.DownloadStatus
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.model.TrackDownloadState
import com.example.musicplayer.ui.components.AlbumArtwork
import com.example.musicplayer.ui.components.McBlockArtType
import com.example.musicplayer.ui.components.MinecraftPixelBlockIcon
import com.example.musicplayer.ui.components.MinecraftXpProgressBar
import com.example.musicplayer.ui.components.ScreenTopBar
import com.example.musicplayer.ui.components.SectionHeader
import com.example.musicplayer.ui.components.minecraftPanel
import com.example.musicplayer.ui.components.minecraftSlot
import com.example.musicplayer.ui.theme.ErrorRed
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextMuted
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen
import com.example.musicplayer.utils.TimeFormatter

@Composable
fun DownloadsScreen(
    downloadedTracks: List<Track>,
    downloadStates: Map<String, TrackDownloadState>,
    activeOrFailedItems: List<Pair<Track, TrackDownloadState>>,
    usedBytes: Long,
    availableBytes: Long,
    currentTrackId: String?,
    favoriteTrackIds: Set<String>,
    onBack: () -> Unit,
    onPlayAllOffline: () -> Unit,
    onTrackClick: (Track, List<Track>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onCancelDownload: (String) -> Unit,
    onRetryDownload: (Track) -> Unit,
    onDeleteDownload: (String) -> Unit
) {
    var pendingDeleteTrack by remember { mutableStateOf<Track?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            ScreenTopBar(
                title = "Скачанные",
                onBackClick = onBack
            )
        }

        // Internal storage summary card (Minecraft Chest Storage Panel)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .minecraftPanel(backgroundColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MinecraftPixelBlockIcon(
                            type = McBlockArtType.EMERALD_CHEST,
                            size = 24.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Сундук хранилища PulseWave",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Занято загрузками",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Text(
                                text = StorageSpaceChecker.formatBytes(usedBytes),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Свободно на устройстве",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Text(
                                text = StorageSpaceChecker.formatBytes(availableBytes),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = VibrantGreen
                            )
                        }
                    }

                    val totalWindow = (usedBytes + availableBytes).coerceAtLeast(1L)
                    val usedRatio = (usedBytes.toFloat() / totalWindow.toFloat()).coerceIn(0f, 1f)
                    Spacer(modifier = Modifier.height(10.dp))
                    MinecraftXpProgressBar(
                        progress = usedRatio,
                        height = 8.dp,
                        segments = 16
                    )

                    if (downloadedTracks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onPlayAllOffline,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VibrantGreen,
                                contentColor = OnAccentBlack
                            ),
                            shape = RoundedCornerShape(2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Воспроизвести все скачанные (${downloadedTracks.size})")
                        }
                    }
                }
            }
        }

        // Active / Failed / Cancelled Downloads
        if (activeOrFailedItems.isNotEmpty()) {
            item {
                SectionHeader(title = "Активные и прерванные загрузки")
            }
            items(activeOrFailedItems, key = { "act_${it.first.id}" }) { (track, state) ->
                ActiveDownloadRow(
                    track = track,
                    state = state,
                    onCancel = { onCancelDownload(track.id) },
                    onRetry = { onRetryDownload(track) },
                    onRemoveFailed = { onDeleteDownload(track.id) }
                )
            }
        }

        // Completed Downloaded Tracks
        item {
            SectionHeader(title = "Скачанные композиции (${downloadedTracks.size})")
        }

        if (downloadedTracks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .minecraftPanel(backgroundColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        MinecraftPixelBlockIcon(
                            type = McBlockArtType.EMERALD_CHEST,
                            size = 44.dp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Пока нет скачанных треков",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Композиции с разрешённой загрузкой сохраняются во внутреннюю память PulseWave и воспроизводятся без интернета.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(downloadedTracks, key = { "dl_${it.id}" }) { track ->
                val dlInfo = downloadStates[track.id]
                val sizeLabel = StorageSpaceChecker.formatBytes(dlInfo?.totalBytes ?: track.fileSizeBytes)
                val isCurrent = currentTrackId == track.id
                val isFav = track.id in favoriteTrackIds

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 3.dp)
                        .minecraftSlot(
                            backgroundColor = if (isCurrent) VibrantGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                            selected = isCurrent,
                            bevelWidth = 1.5.dp
                        )
                        .clickable { onTrackClick(track, downloadedTracks) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AlbumArtwork(
                        title = track.title,
                        accentColorHex = track.accentColorHex,
                        secondaryColorHex = track.secondaryColorHex,
                        artworkUrl = track.artworkUrl,
                        albumArtUri = track.albumArtUri,
                        modifier = Modifier.size(50.dp),
                        shape = RoundedCornerShape(2.dp),
                        iconSize = 22.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isCurrent) VibrantGreen else MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(VibrantGreen.copy(alpha = 0.2f))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "OFFLINE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VibrantGreen
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${track.artist} • $sizeLabel • ${TimeFormatter.formatDuration(track.durationMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { onToggleFavorite(track.id) }) {
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = stringResource(R.string.favorites),
                            tint = if (isFav) VibrantGreen else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = { pendingDeleteTrack = track }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Удалить загрузку",
                            tint = TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }

    val toDelete = pendingDeleteTrack
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteTrack = null },
            title = { Text("Удалить скачанный файл?") },
            text = {
                Text("Композиция «${toDelete.title}» будет удалена из внутреннего хранилища PulseWave. Вы сможете скачать её повторно при наличии интернета.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteDownload(toDelete.id)
                        pendingDeleteTrack = null
                    }
                ) {
                    Text("Удалить", color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTrack = null }) {
                    Text("Отмена")
                }
            }
        )
    }
}

@Composable
private fun ActiveDownloadRow(
    track: Track,
    state: TrackDownloadState,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemoveFailed: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .minecraftPanel(backgroundColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AlbumArtwork(
                    title = track.title,
                    accentColorHex = track.accentColorHex,
                    secondaryColorHex = track.secondaryColorHex,
                    artworkUrl = track.artworkUrl,
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(2.dp),
                    iconSize = 20.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = when (state.status) {
                        DownloadStatus.QUEUED -> "В очереди на загрузку…"
                        DownloadStatus.DOWNLOADING -> if (state.totalBytes > 0L) {
                            "${(state.progress * 100).toInt()}% • ${StorageSpaceChecker.formatBytes(state.downloadedBytes)} / ${StorageSpaceChecker.formatBytes(state.totalBytes)}"
                        } else {
                            "Загрузка: ${StorageSpaceChecker.formatBytes(state.downloadedBytes)}"
                        }
                        DownloadStatus.FAILED -> state.errorMessage ?: "Ошибка загрузки"
                        DownloadStatus.CANCELLED -> "Загрузка отменена"
                        DownloadStatus.COMPLETED -> "Скачано"
                        DownloadStatus.NOT_DOWNLOADED -> ""
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.status == DownloadStatus.FAILED) ErrorRed else TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                when (state.status) {
                    DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING -> {
                        IconButton(onClick = onCancel) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Отменить загрузку",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                        IconButton(onClick = onRetry) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Повторить загрузку",
                                tint = VibrantGreen
                            )
                        }
                        IconButton(onClick = onRemoveFailed) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Убрать",
                                tint = TextMuted
                            )
                        }
                    }
                    DownloadStatus.COMPLETED -> {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = null,
                            tint = VibrantGreen
                        )
                    }
                    DownloadStatus.NOT_DOWNLOADED -> Unit
                }
            }

            if (state.status == DownloadStatus.DOWNLOADING || state.status == DownloadStatus.QUEUED) {
                Spacer(modifier = Modifier.height(8.dp))
                if (state.progress in 0f..1f && state.totalBytes > 0L) {
                    MinecraftXpProgressBar(
                        progress = state.progress,
                        height = 6.dp,
                        segments = 14
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                        color = VibrantGreen,
                        trackColor = Color.White.copy(alpha = 0.14f)
                    )
                }
            }
        }
    }
}
