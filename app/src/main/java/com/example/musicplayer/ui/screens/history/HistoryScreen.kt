package com.example.musicplayer.ui.screens.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.musicplayer.R
import com.example.musicplayer.data.repository.HistoryRepository
import com.example.musicplayer.domain.model.ListeningHistoryItem
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.ui.components.AlbumArtwork
import com.example.musicplayer.ui.components.InfoFeatureCard
import com.example.musicplayer.ui.components.ScreenTopBar
import com.example.musicplayer.ui.components.SectionHeader
import com.example.musicplayer.ui.components.TrackModeBadge
import com.example.musicplayer.ui.components.minecraftSlot
import com.example.musicplayer.ui.theme.ErrorRed
import com.example.musicplayer.ui.theme.TextMuted
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen
import com.example.musicplayer.utils.TimeFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    historyItems: List<ListeningHistoryItem>,
    tracksById: Map<String, Track>,
    spotifyRecentTracks: List<Track> = emptyList(),
    currentTrackId: String?,
    favoriteTrackIds: Set<String>,
    onTrackClick: (Track, List<Track>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit
) {
    var showClearDialog by remember { mutableStateOf(false) }

    val validItems = remember(historyItems, tracksById) {
        historyItems.filter { it.trackId in tracksById }
    }
    val groups = remember(validItems) {
        HistoryRepository.groupByDate(validItems)
    }
    val replayQueue = remember(validItems, tracksById) {
        validItems.mapNotNull { tracksById[it.trackId] }.distinctBy { it.id }
    }
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            ScreenTopBar(
                title = stringResource(R.string.library_history),
                onBackClick = onBack,
                trailingContent = {
                    if (validItems.isNotEmpty()) {
                        IconButton(onClick = { showClearDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Очистить историю",
                                tint = TextSecondary
                            )
                        }
                    }
                }
            )
        }

        if (groups.isEmpty() && spotifyRecentTracks.isEmpty()) {
            item {
                InfoFeatureCard(
                    icon = Icons.Rounded.History,
                    title = "История прослушивания пуста",
                    subtitle = "Записи добавляются автоматически после воспроизведения композиции или загружаются из вашего аккаунта Spotify.",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            if (spotifyRecentTracks.isNotEmpty() && groups.isEmpty()) {
                item(key = "hdr_sp_recent") {
                    SectionHeader(title = "Недавно в Spotify")
                }
                items(spotifyRecentTracks, key = { "sp_hist_${it.id}" }) { track ->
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
                            .clickable { onTrackClick(track, spotifyRecentTracks) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AlbumArtwork(
                            title = track.title,
                            accentColorHex = track.accentColorHex,
                            secondaryColorHex = track.secondaryColorHex,
                            artworkUrl = track.artworkUrl,
                            modifier = Modifier.size(48.dp),
                            shape = RoundedCornerShape(2.dp),
                            iconSize = 20.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isCurrent) VibrantGreen else MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${track.artist} • Spotify",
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
                    }
                }
            }
            groups.forEach { group ->
                item(key = "hdr_${group.dateLabel}") {
                    SectionHeader(title = group.dateLabel)
                }
                items(group.items, key = { "hist_${it.id}_${it.playedAt}" }) { entry ->
                    val track = tracksById[entry.trackId] ?: return@items
                    val isCurrent = currentTrackId == track.id
                    val isFav = track.id in favoriteTrackIds
                    val timeLabel = timeFormat.format(Date(entry.playedAt))
                    val listenedLabel = TimeFormatter.formatDuration(entry.listenDurationMs)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 3.dp)
                            .minecraftSlot(
                                backgroundColor = if (isCurrent) VibrantGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                                selected = isCurrent,
                                bevelWidth = 1.5.dp
                            )
                            .clickable { onTrackClick(track, replayQueue) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AlbumArtwork(
                            title = track.title,
                            accentColorHex = track.accentColorHex,
                            secondaryColorHex = track.secondaryColorHex,
                            artworkUrl = track.artworkUrl,
                            modifier = Modifier.size(48.dp),
                            shape = RoundedCornerShape(2.dp),
                            iconSize = 20.dp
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
                                TrackModeBadge(isOffline = track.isDownloadedLocally)
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${track.artist} • $timeLabel • Прослушано $listenedLabel",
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
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Очистить историю прослушивания?") },
            text = { Text("Все записи истории прослушивания будут удалены из локальной базы данных.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearHistory()
                        showClearDialog = false
                    }
                ) {
                    Text("Очистить", color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Отмена") }
            }
        )
    }
}
