package com.example.musicplayer.ui.screens.artist

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.musicplayer.R
import com.example.musicplayer.domain.model.Album
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.model.TrackDownloadState
import com.example.musicplayer.ui.ArtistProfileUiState
import com.example.musicplayer.ui.components.AlbumArtwork
import com.example.musicplayer.ui.components.AlbumCardItem
import com.example.musicplayer.ui.components.SectionHeader
import com.example.musicplayer.ui.components.TrackRowItem
import com.example.musicplayer.ui.components.minecraftPanel
import com.example.musicplayer.ui.components.minecraftSlot
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen

/**
 * Displays strictly verified artist metadata returned by the active online music provider.
 * Never fabricates bio, country, or albums when the API does not return them.
 */
@Composable
fun ArtistDetailScreen(
    profileState: ArtistProfileUiState,
    albums: List<Album>,
    currentTrackId: String?,
    favoriteTrackIds: Set<String>,
    downloadStates: Map<String, TrackDownloadState>,
    isArtistFavorited: Boolean,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShufflePlay: () -> Unit,
    onToggleFavoriteArtist: () -> Unit,
    onTrackClick: (Track) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onCancelDownload: (String) -> Unit,
    onRetryDownload: (Track) -> Unit,
    onToggleFavoriteTrack: (String) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit = {},
    onAddToQueueClick: (Track) -> Unit = {},
    onAlbumClick: (Album) -> Unit,
    onRetry: () -> Unit = {}
) {
    val artist = profileState.artist
    val tracks = profileState.tracks

    if (artist == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            if (profileState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = VibrantGreen)
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = profileState.errorMessage ?: stringResource(R.string.search_nothing_found),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                        shape = RoundedCornerShape(2.dp)
                    ) {
                        Text("Повторить")
                    }
                }
            }
        }
        return
    }

    val accent = Color(artist.accentColorHex)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.68f),
                                Color(artist.secondaryColorHex).copy(alpha = 0.78f),
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
                    .padding(bottom = 16.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                tint = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = artist.sourceProvider.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AlbumArtwork(
                            title = artist.name,
                            accentColorHex = artist.accentColorHex,
                            secondaryColorHex = artist.secondaryColorHex,
                            artworkUrl = artist.artworkUrl,
                            modifier = Modifier
                                .size(106.dp)
                                .minecraftSlot(bevelWidth = 2.5.dp)
                                .padding(3.dp),
                            shape = RoundedCornerShape(0.dp),
                            showMonogram = true
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = artist.name,
                                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            val subtitleParts = buildList {
                                if (artist.country.isNotBlank()) add(artist.country)
                                if (artist.genre.isNotBlank()) add(artist.genre)
                            }
                            if (subtitleParts.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = subtitleParts.joinToString(" • "),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                            if (artist.monthlyListenersLabel.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = artist.monthlyListenersLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }

                    // Only show bio if genuinely returned by the API
                    if (artist.bio.isNotBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = artist.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }

        // Action Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPlayAll,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VibrantGreen,
                        contentColor = OnAccentBlack
                    ),
                    shape = RoundedCornerShape(2.dp),
                    enabled = tracks.isNotEmpty()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.play), style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onToggleFavoriteArtist,
                    shape = RoundedCornerShape(2.dp)
                ) {
                    Icon(
                        imageVector = if (isArtistFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (isArtistFavorited) VibrantGreen else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (isArtistFavorited) R.string.artist_following else R.string.artist_follow
                        ),
                        color = if (isArtistFavorited) VibrantGreen else MaterialTheme.colorScheme.onBackground
                    )
                }

                IconButton(
                    onClick = onShufflePlay,
                    enabled = tracks.isNotEmpty()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.shuffle),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        if (profileState.isLoading) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = VibrantGreen,
                        strokeWidth = 2.5.dp
                    )
                }
            }
        }

        if (!profileState.errorMessage.isNullOrBlank()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .minecraftPanel(backgroundColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Text(
                        text = profileState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        if (tracks.isNotEmpty()) {
            item {
                SectionHeader(title = "Композиции (${tracks.size})")
            }
            itemsIndexed(tracks, key = { _, track -> "art_trk_${track.id}" }) { index, track ->
                TrackRowItem(
                    track = track,
                    isCurrent = currentTrackId == track.id,
                    isFavorite = track.id in favoriteTrackIds,
                    downloadState = downloadStates[track.id],
                    onClick = { onTrackClick(track) },
                    onToggleFavorite = { onToggleFavoriteTrack(track.id) },
                    onDownloadClick = { onDownloadTrack(track) },
                    onCancelDownloadClick = { onCancelDownload(track.id) },
                    onRetryDownloadClick = { onRetryDownload(track) },
                    onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                    onAddToQueueClick = { onAddToQueueClick(track) },
                    indexNumber = index + 1,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        // Only display Albums section when real album metadata exists
        if (albums.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(12.dp))
                SectionHeader(title = stringResource(R.string.artist_albums))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(albums, key = { "art_alb_${it.id}" }) { album ->
                        AlbumCardItem(
                            album = album,
                            onClick = { onAlbumClick(album) }
                        )
                    }
                }
            }
        }
    }
}
