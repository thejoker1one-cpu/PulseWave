package com.example.musicplayer.ui.screens.search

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.musicplayer.R
import com.example.musicplayer.domain.model.Album
import com.example.musicplayer.domain.model.Playlist
import com.example.musicplayer.domain.model.SpotifyPodcastShow
import com.example.musicplayer.domain.model.SpotifyRemotePlaylist
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.usecase.SearchFilter
import com.example.musicplayer.ui.MainUiState
import com.example.musicplayer.ui.components.AlbumArtwork
import com.example.musicplayer.ui.components.AlbumCardItem
import com.example.musicplayer.ui.components.ArtistCircleCard
import com.example.musicplayer.ui.components.DailyMixCard
import com.example.musicplayer.ui.components.GenreMoodCard
import com.example.musicplayer.ui.components.SectionHeader
import com.example.musicplayer.ui.components.SpotifyAvatarButton
import com.example.musicplayer.ui.components.TrackRowItem
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextMuted
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen
import com.example.musicplayer.ui.theme.WarningAmber

@Composable
fun SearchScreen(
    uiState: MainUiState,
    onQueryChange: (String) -> Unit,
    onSubmitQuery: (String) -> Unit,
    onSaveSearchQuery: (String) -> Unit = {},
    onFilterSelected: (SearchFilter) -> Unit,
    onRemoveHistoryItem: (String) -> Unit,
    onClearHistory: () -> Unit,
    onGenreClick: (String) -> Unit,
    onTrackClick: (Track, List<Track>) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onCancelDownload: (String) -> Unit,
    onRetryDownload: (Track) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit = {},
    onAddToQueueClick: (Track) -> Unit = {},
    onArtistClick: (String) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onRemotePlaylistClick: (SpotifyRemotePlaylist) -> Unit = {},
    onPodcastClick: (SpotifyPodcastShow) -> Unit = {},
    onOpenDetailedResults: (SearchFilter) -> Unit = {},
    onOpenSmartPlaylistDetail: (String) -> Unit = {},
    onOpenProfileDrawer: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    val hasQuery = uiState.searchQuery.isNotBlank()
    val searchUi = uiState.searchUiState

    // Pair every Spotify genre tile with a distinct real album cover from the live catalog
    val genreArtworkPool = remember(uiState.worldChartTracks, uiState.allCatalogTracks) {
        (uiState.worldChartTracks + uiState.allCatalogTracks)
            .filter { !it.artworkUrl.isNullOrBlank() }
            .distinctBy { it.artworkUrl }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        // Exact Spotify Search Header: Avatar + Bold "Поиск"
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SpotifyAvatarButton(
                    onClick = onOpenProfileDrawer,
                    avatarUrl = uiState.spotifyAuthState.userProfile?.avatarUrl,
                    displayName = uiState.spotifyAuthState.userDisplayName
                )
                Text(
                    text = stringResource(R.string.nav_search),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }

        if (!uiState.isOnline) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = WarningAmber.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Офлайн-режим: поиск среди скачанных треков (${uiState.downloadedTracks.size}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarningAmber
                        )
                    }
                }
            }
        }

        // Minecraft Anvil / Recessed Stone Search Box
        item {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                placeholder = {
                    Text(
                        text = if (uiState.isOnline) "Что скрафтим послушать?" else "Поиск среди скачанных…",
                        color = TextMuted,
                        fontWeight = FontWeight.Medium
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.nav_search),
                        tint = VibrantGreen
                    )
                },
                trailingIcon = {
                    if (searchUi.isSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .size(18.dp),
                            color = VibrantGreen,
                            strokeWidth = 2.dp
                        )
                    } else if (hasQuery) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.search_clear),
                                tint = Color.White
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(2.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = VibrantGreen,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        onSubmitQuery(uiState.searchQuery)
                        focusManager.clearFocus()
                    }
                )
            )
        }

        // Filter chips including Подкасты!
        if (hasQuery) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val filters = listOf(
                        SearchFilter.ALL to "Все",
                        SearchFilter.SONGS to "Песни",
                        SearchFilter.ARTISTS to "Исполнители",
                        SearchFilter.ALBUMS to "Альбомы",
                        SearchFilter.PLAYLISTS to "Плейлисты",
                        SearchFilter.PODCASTS to "Подкасты"
                    )
                    items(filters) { (filter, label) ->
                        val selected = uiState.searchFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { onFilterSelected(filter) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VibrantGreen,
                                selectedLabelColor = OnAccentBlack,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                labelColor = Color.White
                            ),
                            border = null,
                            shape = RoundedCornerShape(2.dp)
                        )
                    }
                }
            }
        }

        if (!hasQuery) {
            // Recent searches + clear history
            if (uiState.searchHistory.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = stringResource(R.string.search_recent),
                        actionLabel = stringResource(R.string.search_clear),
                        onActionClick = onClearHistory
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        uiState.searchHistory.take(5).forEach { queryItem ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSubmitQuery(queryItem) }
                                    .padding(vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = queryItem,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onRemoveHistoryItem(queryItem) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.search_clear),
                                        tint = TextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            // Popular Albums Showcase inside Search (distinct full multi-track albums)
            val browseAlbums = uiState.popularAlbums.ifEmpty { uiState.albums }
            if (browseAlbums.isNotEmpty()) {
                item {
                    SectionHeader(title = "Популярные альбомы")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(browseAlbums.take(12), key = { "browse_alb_${it.id}" }) { album ->
                            AlbumCardItem(
                                album = album,
                                onClick = { onAlbumClick(album) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            // Authentic Spotify "Все разделы" 2-Column Genre Grid with Tilted Real Album Covers
            item {
                SectionHeader(title = "Все разделы")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    uiState.genresAndMoods.chunked(2).forEachIndexed { rowIndex, pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEachIndexed { colIndex, category ->
                                val flatIdx = rowIndex * 2 + colIndex
                                val matchedTrack = genreArtworkPool.firstOrNull {
                                    it.genre.contains(category.name, ignoreCase = true)
                                } ?: genreArtworkPool.getOrNull(flatIdx % genreArtworkPool.size.coerceAtLeast(1))

                                GenreMoodCard(
                                    category = category,
                                    coverArtworkUrl = matchedTrack?.artworkUrl,
                                    coverAlbumTitle = matchedTrack?.album ?: category.name,
                                    onClick = { onGenreClick(category.name) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            val results = uiState.searchResults

            if (!searchUi.errorMessage.isNullOrBlank() && results.isEmpty) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(2.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = searchUi.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WarningAmber
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { onSubmitQuery(uiState.searchQuery) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VibrantGreen,
                                    contentColor = OnAccentBlack
                                ),
                                shape = RoundedCornerShape(2.dp)
                            ) {
                                Text("Повторить поиск")
                            }
                        }
                    }
                }
            }

            if (searchUi.isSearching && results.isEmpty) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = VibrantGreen,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Поиск в Spotify…", color = TextSecondary)
                    }
                }
            } else if (results.isEmpty && !searchUi.isSearching) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.search_nothing_found),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "По запросу «${uiState.searchQuery}» ничего не найдено.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            TextButton(onClick = { onQueryChange("") }) {
                                Text(stringResource(R.string.search_clear), color = VibrantGreen)
                            }
                        }
                    }
                }
            } else {
                // Исполнители
                if (results.artists.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.filter_artists),
                            actionLabel = if (results.artists.size > 4) "Показать все" else null,
                            onActionClick = { onOpenDetailedResults(SearchFilter.ARTISTS) }
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(results.artists.take(10), key = { "s_art_${it.id}" }) { artist ->
                                ArtistCircleCard(
                                    artist = artist,
                                    onClick = {
                                        onSaveSearchQuery(uiState.searchQuery)
                                        onArtistClick(artist.id)
                                    }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                // Песни
                if (results.tracks.isNotEmpty()) {
                    val previewLimit = if (uiState.searchFilter == SearchFilter.ALL) 6 else results.tracks.size
                    item {
                        SectionHeader(
                            title = stringResource(R.string.filter_songs),
                            actionLabel = if (uiState.searchFilter == SearchFilter.ALL && results.tracks.size > 6) "Показать все" else null,
                            onActionClick = { onOpenDetailedResults(SearchFilter.SONGS) }
                        )
                    }
                    items(results.tracks.take(previewLimit), key = { "s_trk_${it.id}" }) { track ->
                        TrackRowItem(
                            track = track,
                            isCurrent = uiState.playbackState.currentTrack?.id == track.id,
                            isFavorite = track.id in uiState.favoriteTrackIds,
                            downloadState = uiState.downloadStates[track.id],
                            onClick = { onTrackClick(track, results.tracks) },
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

                // Альбомы
                if (results.albums.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.filter_albums),
                            actionLabel = if (results.albums.size > 4) "Показать все" else null,
                            onActionClick = { onOpenDetailedResults(SearchFilter.ALBUMS) }
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(results.albums.take(10), key = { "s_alb_${it.id}" }) { album ->
                                AlbumCardItem(
                                    album = album,
                                    onClick = { onAlbumClick(album) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                // Плейлисты (локальные + Spotify)
                if (results.playlists.isNotEmpty() || results.remotePlaylists.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.filter_playlists),
                            actionLabel = if (results.remotePlaylists.size > 4) "Показать все" else null,
                            onActionClick = { onOpenDetailedResults(SearchFilter.PLAYLISTS) }
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(results.playlists, key = { "s_pl_${it.id}" }) { playlist ->
                                DailyMixCard(
                                    playlist = playlist,
                                    onClick = { onPlaylistClick(playlist) }
                                )
                            }
                            items(results.remotePlaylists.take(10), key = { "s_rpl_${it.id}" }) { remote ->
                                SearchRemotePlaylistCard(
                                    playlist = remote,
                                    onClick = { onRemotePlaylistClick(remote) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                // Подкасты
                if (results.podcasts.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "Подкасты",
                            actionLabel = if (results.podcasts.size > 4) "Показать все" else null,
                            onActionClick = { onOpenDetailedResults(SearchFilter.PODCASTS) }
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(results.podcasts.take(10), key = { "s_pod_${it.id}" }) { show ->
                                SearchPodcastCard(
                                    show = show,
                                    onClick = { onPodcastClick(show) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SearchRemotePlaylistCard(
    playlist: SpotifyRemotePlaylist,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(142.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        AlbumArtwork(
            title = playlist.name,
            accentColorHex = playlist.accentColorHex,
            secondaryColorHex = 0xFF181818,
            artworkUrl = playlist.artworkUrl,
            modifier = Modifier.size(142.dp),
            shape = RoundedCornerShape(8.dp),
            iconSize = 38.dp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = playlist.name,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = playlist.ownerName,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun SearchPodcastCard(
    show: SpotifyPodcastShow,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(142.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        AlbumArtwork(
            title = show.name,
            accentColorHex = 0xFF006450,
            secondaryColorHex = 0xFF121212,
            artworkUrl = show.artworkUrl,
            modifier = Modifier.size(142.dp),
            shape = RoundedCornerShape(10.dp),
            iconSize = 38.dp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = show.name,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Podcasts,
                contentDescription = null,
                tint = VibrantGreen,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = show.publisher,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
