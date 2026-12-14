package com.example.musicplayer.ui.screens.playlists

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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.musicplayer.R
import com.example.musicplayer.domain.model.SmartPlaylist
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.model.TrackDownloadState
import com.example.musicplayer.ui.components.ScreenTopBar
import com.example.musicplayer.ui.components.TrackRowItem
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen

@Composable
fun SmartPlaylistsScreen(
    smartPlaylists: List<SmartPlaylist>,
    onBack: () -> Unit,
    onOpenSmartPlaylist: (String) -> Unit,
    onPlaySmartPlaylist: (SmartPlaylist, Boolean) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ScreenTopBar(
                title = "Умные автоплейлисты",
                onBackClick = onBack
            )
        }

        item {
            Text(
                text = "Формируются и обновляются автоматически на основе вашей истории, избранного и офлайн-загрузок. Пользовательские плейлисты не изменяются.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        items(smartPlaylists, key = { it.id }) { smart ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clickable { onOpenSmartPlaylist(smart.id) },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(smart.accentColorHex), Color(0xFF181818))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = smart.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${stringResource(R.string.tracks_count, smart.tracks.size)} • ${smart.subtitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (smart.tracks.isNotEmpty()) {
                        IconButton(onClick = { onPlaySmartPlaylist(smart, false) }) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.play),
                                tint = VibrantGreen
                            )
                        }
                        IconButton(onClick = { onPlaySmartPlaylist(smart, true) }) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = stringResource(R.string.shuffle),
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SmartPlaylistDetailScreen(
    smartPlaylist: SmartPlaylist?,
    currentTrackId: String?,
    favoriteTrackIds: Set<String>,
    downloadStates: Map<String, TrackDownloadState>,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShufflePlay: () -> Unit,
    onTrackClick: (Track, List<Track>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onCancelDownload: (String) -> Unit,
    onRetryDownload: (Track) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit,
    onAddToQueueClick: (Track) -> Unit
) {
    if (smartPlaylist == null) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopBar(title = "Автоплейлист", onBackClick = onBack)
            Text(
                text = "Автоплейлист не найден.",
                color = TextSecondary,
                modifier = Modifier.padding(16.dp)
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(smartPlaylist.accentColorHex).copy(alpha = 0.25f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            ),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            ScreenTopBar(title = smartPlaylist.title, onBackClick = onBack)
        }

        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    text = "Автоматическая подборка • ${stringResource(R.string.tracks_count, smartPlaylist.tracks.size)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = VibrantGreen
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = smartPlaylist.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                if (smartPlaylist.tracks.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onPlayAll,
                            colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.play))
                        }
                        OutlinedButton(
                            onClick = onShufflePlay,
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.shuffle))
                        }
                    }
                }
            }
        }

        if (smartPlaylist.tracks.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "В этой подборке пока нет доступных композиций. Послушайте музыку, добавьте треки в избранное или скачайте их для офлайн-доступа.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(smartPlaylist.tracks, key = { "sp_${smartPlaylist.id}_${it.id}" }) { track ->
                TrackRowItem(
                    track = track,
                    isCurrent = currentTrackId == track.id,
                    isFavorite = track.id in favoriteTrackIds,
                    downloadState = downloadStates[track.id],
                    onClick = { onTrackClick(track, smartPlaylist.tracks) },
                    onToggleFavorite = { onToggleFavorite(track.id) },
                    onDownloadClick = { onDownloadTrack(track) },
                    onCancelDownloadClick = { onCancelDownload(track.id) },
                    onRetryDownloadClick = { onRetryDownload(track) },
                    onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                    onAddToQueueClick = { onAddToQueueClick(track) },
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}
