package com.example.musicplayer.ui.screens.favorites

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.musicplayer.R
import com.example.musicplayer.data.repository.FavoritesSortOption
import com.example.musicplayer.domain.model.DownloadStatus
import com.example.musicplayer.domain.model.RecommendedTrack
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.model.TrackDownloadState
import com.example.musicplayer.ui.components.InfoFeatureCard
import com.example.musicplayer.ui.components.ScreenTopBar
import com.example.musicplayer.ui.components.TrackRowItem
import com.example.musicplayer.ui.components.minecraftPanel
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen

@Composable
fun FavoritesScreen(
    favoriteTracks: List<Track>,
    similarRecommendations: List<RecommendedTrack> = emptyList(),
    sortOption: FavoritesSortOption,
    currentTrackId: String?,
    downloadStates: Map<String, TrackDownloadState>,
    onSortChange: (FavoritesSortOption) -> Unit,
    onPlayAll: () -> Unit,
    onShufflePlay: () -> Unit,
    onDownloadAll: () -> Unit = {},
    onTrackClick: (Track, List<Track>) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onCancelDownload: (String) -> Unit,
    onRetryDownload: (Track) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit,
    onAddToQueueClick: (Track) -> Unit,
    onArtistClick: (String) -> Unit = {},
    onOpenRecommendations: () -> Unit = {},
    onBack: () -> Unit
) {
    val downloadedFavCount = favoriteTracks.count { tr ->
        tr.isDownloadedLocally || downloadStates[tr.id]?.status == DownloadStatus.COMPLETED
    }
    val isAnyFavDownloading = favoriteTracks.any { tr ->
        val st = downloadStates[tr.id]?.status
        st == DownloadStatus.QUEUED || st == DownloadStatus.DOWNLOADING
    }
    val isAllFavDownloaded = favoriteTracks.isNotEmpty() && downloadedFavCount == favoriteTracks.size

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            ScreenTopBar(
                title = "${stringResource(R.string.library_favorites)} (${favoriteTracks.size})",
                onBackClick = onBack
            )
        }

        if (favoriteTracks.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onPlayAll,
                        colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                        shape = RoundedCornerShape(2.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.play))
                    }
                    OutlinedButton(
                        onClick = onShufflePlay,
                        shape = RoundedCornerShape(2.dp)
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.shuffle))
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .minecraftPanel(
                                backgroundColor = if (isAllFavDownloaded) VibrantGreen.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                                bevelWidth = 1.5.dp
                            )
                            .clickable(onClick = onDownloadAll),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isAnyFavDownloading -> CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = VibrantGreen,
                                strokeWidth = 2.dp
                            )
                            isAllFavDownloaded -> Icon(
                                imageVector = Icons.Rounded.DownloadDone,
                                contentDescription = "Все любимые скачаны",
                                tint = VibrantGreen,
                                modifier = Modifier.size(22.dp)
                            )
                            else -> Icon(
                                imageVector = Icons.Rounded.DownloadForOffline,
                                contentDescription = "Скачать любимые треки",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            if (downloadedFavCount > 0 || isAnyFavDownloading) {
                item {
                    Text(
                        text = when {
                            isAnyFavDownloading -> "Загрузка любимых треков… ($downloadedFavCount из ${favoriteTracks.size})"
                            isAllFavDownloaded -> "Все любимые треки доступны офлайн ($downloadedFavCount)"
                            else -> "Скачано $downloadedFavCount из ${favoriteTracks.size}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isAllFavDownloaded) VibrantGreen else TextSecondary,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val options = listOf(
                        FavoritesSortOption.DATE_ADDED_DESC to "По дате добавления",
                        FavoritesSortOption.TITLE_ASC to "По названию"
                    )
                    options.forEach { (opt, label) ->
                        FilterChip(
                            selected = sortOption == opt,
                            onClick = { onSortChange(opt) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VibrantGreen,
                                selectedLabelColor = OnAccentBlack,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                labelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            border = null,
                            shape = RoundedCornerShape(2.dp)
                        )
                    }
                }
            }

            items(favoriteTracks, key = { "fav_${it.id}" }) { track ->
                TrackRowItem(
                    track = track,
                    isCurrent = currentTrackId == track.id,
                    isFavorite = true,
                    downloadState = downloadStates[track.id],
                    onClick = { onTrackClick(track, favoriteTracks) },
                    onToggleFavorite = { onToggleFavorite(track.id) },
                    onDownloadClick = { onDownloadTrack(track) },
                    onCancelDownloadClick = { onCancelDownload(track.id) },
                    onRetryDownloadClick = { onRetryDownload(track) },
                    onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                    onAddToQueueClick = { onAddToQueueClick(track) },
                    onArtistClick = { onArtistClick(track.artistId) },
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        } else {
            item {
                InfoFeatureCard(
                    icon = Icons.Rounded.Favorite,
                    title = stringResource(R.string.favorites),
                    subtitle = "Нажмите на сердечко у любой песни — она сразу появится здесь.",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}
