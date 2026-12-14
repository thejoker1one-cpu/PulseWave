package com.example.musicplayer.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.musicplayer.domain.model.Album
import com.example.musicplayer.domain.model.Playlist
import com.example.musicplayer.domain.model.SpotifyPodcastShow
import com.example.musicplayer.domain.model.SpotifyRemotePlaylist
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.usecase.SearchFilter
import com.example.musicplayer.ui.MainUiState
import com.example.musicplayer.ui.components.AlbumArtwork
import com.example.musicplayer.ui.components.ScreenTopBar
import com.example.musicplayer.ui.components.TrackRowItem
import com.example.musicplayer.ui.components.minecraftSlot
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen

/**
 * Dedicated detailed results screen for Search ("Страница подробных результатов").
 * Displays the complete list of Songs, Artists, Albums, Playlists, or Podcasts for the current query.
 */
@Composable
fun SearchDetailScreen(
    category: SearchFilter,
    uiState: MainUiState,
    onBack: () -> Unit,
    onTrackClick: (Track, List<Track>) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onCancelDownload: (String) -> Unit,
    onRetryDownload: (Track) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit,
    onAddToQueueClick: (Track) -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onRemotePlaylistClick: (SpotifyRemotePlaylist) -> Unit,
    onPodcastClick: (SpotifyPodcastShow) -> Unit
) {
    val searchUi = uiState.searchUiState
    val results = uiState.searchResults
    val detailTracks = results.tracks.ifEmpty { searchUi.remoteTracks }
    val detailArtists = results.artists.ifEmpty { searchUi.remoteArtists }
    val detailAlbums = results.albums.ifEmpty { searchUi.remoteAlbums }
    val detailLocalPlaylists = results.playlists
    val detailRemotePlaylists = results.remotePlaylists.ifEmpty { searchUi.remotePlaylists }
    val detailPodcasts = results.podcasts.ifEmpty { searchUi.remotePodcasts }

    val title = when (category) {
        SearchFilter.SONGS -> "Песни • ${uiState.searchQuery}"
        SearchFilter.ARTISTS -> "Исполнители • ${uiState.searchQuery}"
        SearchFilter.ALBUMS -> "Альбомы • ${uiState.searchQuery}"
        SearchFilter.PLAYLISTS -> "Плейлисты • ${uiState.searchQuery}"
        SearchFilter.PODCASTS -> "Подкасты • ${uiState.searchQuery}"
        SearchFilter.ALL -> "Результаты • ${uiState.searchQuery}"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            ScreenTopBar(title = title, onBackClick = onBack)
        }

        when (category) {
            SearchFilter.SONGS, SearchFilter.ALL -> {
                if (detailTracks.isEmpty()) {
                    item { EmptyDetailMessage("По запросу «${uiState.searchQuery}» песни не найдены.") }
                } else {
                    items(detailTracks, key = { "det_trk_${it.id}" }) { track ->
                        TrackRowItem(
                            track = track,
                            isCurrent = uiState.playbackState.currentTrack?.id == track.id,
                            isFavorite = track.id in uiState.favoriteTrackIds,
                            downloadState = uiState.downloadStates[track.id],
                            onClick = { onTrackClick(track, detailTracks) },
                            onToggleFavorite = { onToggleFavorite(track.id) },
                            onDownloadClick = { onDownloadTrack(track) },
                            onCancelDownloadClick = { onCancelDownload(track.id) },
                            onRetryDownloadClick = { onRetryDownload(track) },
                            onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                            onAddToQueueClick = { onAddToQueueClick(track) },
                            onArtistClick = { onArtistClick(track.artistId) }
                        )
                    }
                }
            }

            SearchFilter.ARTISTS -> {
                if (detailArtists.isEmpty()) {
                    item { EmptyDetailMessage("Исполнители по запросу «${uiState.searchQuery}» не найдены.") }
                } else {
                    items(detailArtists, key = { "det_art_${it.id}" }) { artist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onArtistClick(artist.id) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AlbumArtwork(
                                title = artist.name,
                                accentColorHex = artist.accentColorHex,
                                secondaryColorHex = artist.secondaryColorHex,
                                artworkUrl = artist.artworkUrl,
                                modifier = Modifier
                                    .size(56.dp)
                                    .minecraftSlot(bevelWidth = 1.5.dp)
                                    .padding(2.dp),
                                shape = RoundedCornerShape(0.dp),
                                showMonogram = true
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = artist.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = artist.monthlyListenersLabel.ifBlank { "Исполнитель" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            SearchFilter.ALBUMS -> {
                if (detailAlbums.isEmpty()) {
                    item { EmptyDetailMessage("Альбомы по запросу «${uiState.searchQuery}» не найдены.") }
                } else {
                    items(detailAlbums, key = { "det_alb_${it.id}" }) { album ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAlbumClick(album) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AlbumArtwork(
                                title = album.title,
                                accentColorHex = album.accentColorHex,
                                secondaryColorHex = 0xFF181818,
                                artworkUrl = album.artworkUri,
                                modifier = Modifier.size(56.dp),
                                shape = RoundedCornerShape(6.dp),
                                iconSize = 24.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = album.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(album.artistName)
                                        if (album.year > 0) append(" • ${album.year}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            SearchFilter.PLAYLISTS -> {
                if (detailLocalPlaylists.isEmpty() && detailRemotePlaylists.isEmpty()) {
                    item { EmptyDetailMessage("Плейлисты по запросу «${uiState.searchQuery}» не найдены.") }
                } else {
                    items(detailLocalPlaylists, key = { "det_lpl_${it.id}" }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPlaylistClick(pl) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AlbumArtwork(
                                title = pl.name,
                                accentColorHex = pl.coverColorHex,
                                secondaryColorHex = 0xFF181818,
                                modifier = Modifier.size(56.dp),
                                shape = RoundedCornerShape(6.dp),
                                iconSize = 24.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Мой плейлист • ${pl.trackIds.size} тр.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                    items(detailRemotePlaylists, key = { "det_rpl_${it.id}" }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onRemotePlaylistClick(pl) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AlbumArtwork(
                                title = pl.name,
                                accentColorHex = pl.accentColorHex,
                                secondaryColorHex = 0xFF181818,
                                artworkUrl = pl.artworkUrl,
                                modifier = Modifier.size(56.dp),
                                shape = RoundedCornerShape(6.dp),
                                iconSize = 24.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${pl.ownerName} • ${pl.trackCount} тр.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }

            SearchFilter.PODCASTS -> {
                if (detailPodcasts.isEmpty()) {
                    item { EmptyDetailMessage("Подкасты по запросу «${uiState.searchQuery}» не найдены.") }
                } else {
                    items(detailPodcasts, key = { "det_pod_${it.id}" }) { show ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPodcastClick(show) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AlbumArtwork(
                                title = show.name,
                                accentColorHex = 0xFF006450,
                                secondaryColorHex = 0xFF121212,
                                artworkUrl = show.artworkUrl,
                                modifier = Modifier.size(56.dp),
                                shape = RoundedCornerShape(8.dp),
                                iconSize = 24.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(show.name, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Podcasts, contentDescription = null, tint = VibrantGreen, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "${show.publisher} • ${show.totalEpisodes} вып.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyDetailMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
    )
}
