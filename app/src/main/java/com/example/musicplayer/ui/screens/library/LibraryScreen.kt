package com.example.musicplayer.ui.screens.library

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PushPin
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicplayer.R
import com.example.musicplayer.domain.model.Album
import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.DownloadStatus
import com.example.musicplayer.domain.model.Playlist
import com.example.musicplayer.domain.model.SpotifyRemotePlaylist
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.usecase.LibraryCategory
import com.example.musicplayer.domain.usecase.LibrarySearchEngine
import com.example.musicplayer.domain.usecase.SourceFilter
import com.example.musicplayer.domain.usecase.TrackSortOption
import com.example.musicplayer.ui.MainUiState
import com.example.musicplayer.ui.components.AlbumArtwork
import com.example.musicplayer.ui.components.AlbumCardItem
import com.example.musicplayer.ui.components.ArtistCircleCard
import com.example.musicplayer.ui.components.McBlockArtType
import com.example.musicplayer.ui.components.MinecraftPixelBlockIcon
import com.example.musicplayer.ui.components.SpotifyAvatarButton
import com.example.musicplayer.ui.components.TrackRowItem
import com.example.musicplayer.ui.components.minecraftSlot
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen

@Composable
fun LibraryScreen(
    uiState: MainUiState,
    onSelectCategory: (LibraryCategory) -> Unit,
    onSelectSortOption: (TrackSortOption) -> Unit,
    onSelectSourceFilter: (SourceFilter) -> Unit = {},
    onInlineQueryChange: (String) -> Unit,
    onRefreshCatalog: () -> Unit,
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
    onDownloadFavorites: () -> Unit = {},
    onDownloadPlaylist: (Playlist) -> Unit = {},
    onDownloadRemotePlaylist: (SpotifyRemotePlaylist) -> Unit = {},
    onOpenPlaylists: () -> Unit,
    onOpenSmartPlaylists: () -> Unit = {},
    onOpenSmartPlaylistDetail: (String) -> Unit = {},
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit = {},
    onOpenDuplicates: () -> Unit = {},
    onOpenDownloads: () -> Unit,
    onOpenSleepTimer: () -> Unit = {},
    onOpenProfileDrawer: () -> Unit = {}
) {
    var showSearchBar by remember { mutableStateOf(uiState.libraryInlineQuery.isNotEmpty()) }
    var isGridView by remember { mutableStateOf(false) }

    val tracksById = remember(
        uiState.allCatalogTracks,
        uiState.favoriteTracks,
        uiState.spotifyLikedTracks,
        uiState.downloadedTracks
    ) {
        (
            uiState.allCatalogTracks +
                uiState.favoriteTracks +
                uiState.spotifyLikedTracks +
                uiState.downloadedTracks
            ).associateBy { it.id }
    }

    val baseTracks = when (uiState.libraryCategory) {
        LibraryCategory.ALL_SONGS -> uiState.allCatalogTracks
        LibraryCategory.DOWNLOADS -> uiState.downloadedTracks
        LibraryCategory.FAVORITES -> uiState.favoriteTracks
        else -> uiState.allCatalogTracks
    }

    val displayedTracks = remember(
        baseTracks,
        uiState.librarySortOption,
        uiState.libraryInlineQuery,
        uiState.libraryCategory
    ) {
        LibrarySearchEngine.filterAndSortTracks(
            tracks = baseTracks,
            sourceFilter = if (uiState.libraryCategory == LibraryCategory.DOWNLOADS) {
                SourceFilter.OFFLINE_ONLY
            } else {
                SourceFilter.ALL
            },
            sortOption = uiState.librarySortOption,
            inlineQuery = uiState.libraryInlineQuery
        )
    }

    val baseArtists = remember(uiState.followedArtists, uiState.artists) {
        (uiState.followedArtists + uiState.artists).distinctBy { it.id }
    }

    val filteredArtists = remember(baseArtists, uiState.libraryInlineQuery, uiState.librarySortOption) {
        val q = uiState.libraryInlineQuery.trim()
        val filtered = if (q.isEmpty()) baseArtists
        else baseArtists.filter { it.name.contains(q, ignoreCase = true) || it.genre.contains(q, ignoreCase = true) }
        when (uiState.librarySortOption) {
            TrackSortOption.TITLE_ASC, TrackSortOption.ARTIST_ASC -> filtered.sortedBy { it.name.lowercase() }
            else -> filtered
        }
    }

    val displayedAlbums = remember(uiState.savedAlbums, uiState.albums, uiState.libraryInlineQuery, uiState.librarySortOption) {
        val pool = (uiState.savedAlbums + uiState.albums).distinctBy { it.id }
        val q = uiState.libraryInlineQuery.trim()
        val filtered = if (q.isEmpty()) pool
        else pool.filter { it.title.contains(q, ignoreCase = true) || it.artistName.contains(q, ignoreCase = true) }
        when (uiState.librarySortOption) {
            TrackSortOption.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
            TrackSortOption.ARTIST_ASC -> filtered.sortedBy { it.artistName.lowercase() }
            else -> filtered
        }
    }

    val filteredUserPlaylists = remember(uiState.userPlaylists, uiState.libraryInlineQuery, uiState.librarySortOption) {
        val q = uiState.libraryInlineQuery.trim()
        val filtered = if (q.isEmpty()) uiState.userPlaylists
        else uiState.userPlaylists.filter {
            it.name.contains(q, ignoreCase = true) || it.description.contains(q, ignoreCase = true)
        }
        when (uiState.librarySortOption) {
            TrackSortOption.TITLE_ASC, TrackSortOption.ARTIST_ASC -> filtered.sortedBy { it.name.lowercase() }
            else -> filtered.sortedByDescending { it.createdAt }
        }
    }

    val filteredRemotePlaylists = remember(uiState.spotifyUserPlaylists, uiState.libraryInlineQuery, uiState.librarySortOption) {
        val q = uiState.libraryInlineQuery.trim()
        val filtered = if (q.isEmpty()) uiState.spotifyUserPlaylists
        else uiState.spotifyUserPlaylists.filter {
            it.name.contains(q, ignoreCase = true) || it.ownerName.contains(q, ignoreCase = true)
        }
        when (uiState.librarySortOption) {
            TrackSortOption.TITLE_ASC -> filtered.sortedBy { it.name.lowercase() }
            TrackSortOption.ARTIST_ASC -> filtered.sortedBy { it.ownerName.lowercase() }
            else -> filtered
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        // Exact Spotify "Моя медиатека" Header: Avatar + Title + Search + Create (+)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpotifyAvatarButton(
                    onClick = onOpenProfileDrawer,
                    avatarUrl = uiState.spotifyAuthState.userProfile?.avatarUrl,
                    displayName = uiState.spotifyAuthState.userDisplayName
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Моя медиатека",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        if (showSearchBar && uiState.libraryInlineQuery.isNotEmpty()) {
                            onInlineQueryChange("")
                        }
                        showSearchBar = !showSearchBar
                    }
                ) {
                    Icon(
                        imageVector = if (showSearchBar) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.nav_search),
                        tint = Color.White
                    )
                }
                IconButton(onClick = onOpenPlaylists) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Создать плейлист",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        if (showSearchBar) {
            item {
                OutlinedTextField(
                    value = uiState.libraryInlineQuery,
                    onValueChange = onInlineQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    placeholder = { Text("Найти в медиатеке…", color = TextSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF282828),
                        unfocusedContainerColor = Color(0xFF282828),
                        focusedBorderColor = VibrantGreen,
                        unfocusedBorderColor = Color.Transparent
                    )
                )
            }
        }

        // Filter Pills Row: Плейлисты | Треки | Исполнители | Любимые | Альбомы | Скачанные
        item {
            val categories = listOf(
                LibraryCategory.PLAYLISTS to "Плейлисты",
                LibraryCategory.ALL_SONGS to "Треки",
                LibraryCategory.ARTISTS to "Исполнители",
                LibraryCategory.FAVORITES to "Любимые",
                LibraryCategory.ALBUMS to "Альбомы",
                LibraryCategory.DOWNLOADS to "Скачанные"
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { (category, label) ->
                    val selected = uiState.libraryCategory == category
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(category) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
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

        // Spotify Sub-Bar: Sort ("⇅ Недавние") + List/Grid Switcher
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            val next = when (uiState.librarySortOption) {
                                TrackSortOption.TITLE_ASC -> TrackSortOption.ARTIST_ASC
                                TrackSortOption.ARTIST_ASC -> TrackSortOption.DATE_ADDED_DESC
                                else -> TrackSortOption.TITLE_ASC
                            }
                            onSelectSortOption(next)
                        }
                        .padding(vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = when (uiState.librarySortOption) {
                            TrackSortOption.TITLE_ASC -> "По названию"
                            TrackSortOption.ARTIST_ASC -> "По исполнителю"
                            else -> "Недавние"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }

                IconButton(
                    onClick = { isGridView = !isGridView },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                        contentDescription = "Вид",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        when (uiState.libraryCategory) {
            LibraryCategory.PLAYLISTS -> {
                val favTracks = uiState.favoriteTracks
                val favDownloadedCount = favTracks.count { tr ->
                    tr.isDownloadedLocally || uiState.downloadStates[tr.id]?.status == DownloadStatus.COMPLETED
                }
                val favDownloading = favTracks.any { tr ->
                    val st = uiState.downloadStates[tr.id]?.status
                    st == DownloadStatus.QUEUED || st == DownloadStatus.DOWNLOADING
                }
                val favAllDownloaded = favTracks.isNotEmpty() && favDownloadedCount == favTracks.size

                if (!isGridView) {
                    // Pure Spotify Your Library: Pinned Liked Songs, Pinned Скачанные, User Playlists, Artists
                    item {
                        SpotifyLibraryRow(
                            icon = Icons.Rounded.Favorite,
                            gradient = listOf(Color(0xFF3A1624), Color(0xFF5C1E33)),
                            title = "Любимые треки",
                            subtitle = buildString {
                                append("Плейлист • ${stringResource(R.string.tracks_count, favTracks.size)}")
                                if (favDownloadedCount > 0) append(" • Скачано $favDownloadedCount")
                            },
                            pinned = true,
                            pixelBlockType = McBlockArtType.REDSTONE_HEART,
                            onClick = onOpenFavorites,
                            trailingContent = if (favTracks.isNotEmpty()) {
                                {
                                    LibraryBatchDownloadButton(
                                        isAllDownloaded = favAllDownloaded,
                                        isDownloading = favDownloading,
                                        contentDescription = "Скачать любимые треки",
                                        onClick = onDownloadFavorites
                                    )
                                }
                            } else {
                                null
                            }
                        )
                    }
                    item {
                        SpotifyLibraryRow(
                            icon = Icons.Rounded.DownloadForOffline,
                            gradient = listOf(Color(0xFF1A3A24), Color(0xFF285C32)),
                            title = "Скачанные",
                            subtitle = "Офлайн • ${stringResource(R.string.tracks_count, uiState.downloadedTracks.size)}",
                            pinned = true,
                            pixelBlockType = McBlockArtType.EMERALD_CHEST,
                            onClick = onOpenDownloads
                        )
                    }

                    items(filteredUserPlaylists, key = { "lib_pl_${it.id}" }) { playlist ->
                        val coverUrl = playlist.trackIds.firstNotNullOfOrNull { tracksById[it]?.artworkUrl }
                        val plTracks = playlist.trackIds.mapNotNull { tracksById[it] }
                        val plDownloadedCount = plTracks.count { tr ->
                            tr.isDownloadedLocally || uiState.downloadStates[tr.id]?.status == DownloadStatus.COMPLETED
                        }
                        val plDownloading = playlist.trackIds.any { id ->
                            val st = uiState.downloadStates[id]?.status
                            st == DownloadStatus.QUEUED || st == DownloadStatus.DOWNLOADING
                        }
                        val plAllDownloaded = playlist.trackIds.isNotEmpty() &&
                            plTracks.size == playlist.trackIds.size &&
                            plDownloadedCount == playlist.trackIds.size

                        SpotifyPlaylistLibraryRow(
                            playlist = playlist,
                            coverArtworkUrl = coverUrl,
                            downloadedCount = plDownloadedCount,
                            isAllDownloaded = plAllDownloaded,
                            isDownloading = plDownloading,
                            onClick = { onPlaylistClick(playlist) },
                            onDownloadClick = { onDownloadPlaylist(playlist) }
                        )
                    }

                    items(filteredRemotePlaylists, key = { "lib_rpl_${it.id}" }) { remotePl ->
                        SpotifyRemotePlaylistLibraryRow(
                            playlist = remotePl,
                            onClick = { onRemotePlaylistClick(remotePl) },
                            onDownloadClick = { onDownloadRemotePlaylist(remotePl) }
                        )
                    }

                    items(filteredArtists.take(12), key = { "lib_mix_art_${it.id}" }) { artist ->
                        SpotifyArtistLibraryRow(
                            artist = artist,
                            onClick = { onArtistClick(artist.id) }
                        )
                    }
                } else {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                SpotifyLibraryGridTile(
                                    icon = Icons.Rounded.Favorite,
                                    gradient = listOf(Color(0xFF450AF5), Color(0xFF8E8EE5)),
                                    title = "Любимые треки",
                                    subtitle = stringResource(R.string.tracks_count, favTracks.size),
                                    onClick = onOpenFavorites,
                                    isAllDownloaded = favAllDownloaded,
                                    isDownloading = favDownloading,
                                    onDownloadClick = if (favTracks.isNotEmpty()) onDownloadFavorites else null,
                                    modifier = Modifier.weight(1f)
                                )
                                SpotifyLibraryGridTile(
                                    icon = Icons.Rounded.DownloadForOffline,
                                    gradient = listOf(Color(0xFF006450), Color(0xFF1ED760)),
                                    title = "Скачанные",
                                    subtitle = stringResource(R.string.tracks_count, uiState.downloadedTracks.size),
                                    onClick = onOpenDownloads,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                SpotifyLibraryGridTile(
                                    icon = Icons.Rounded.Add,
                                    gradient = listOf(Color(0xFF2A2A2A), Color(0xFF1E1E1E)),
                                    title = "Создать плейлист",
                                    subtitle = "Мои плейлисты (${uiState.userPlaylists.size})",
                                    onClick = onOpenPlaylists,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.weight(1f))
                            }

                            // Render all local playlists in Grid View
                            filteredUserPlaylists.chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    pair.forEach { playlist ->
                                        val coverUrl = playlist.trackIds.firstNotNullOfOrNull { tracksById[it]?.artworkUrl }
                                        val plTracks = playlist.trackIds.mapNotNull { tracksById[it] }
                                        val plDownloading = playlist.trackIds.any { id ->
                                            val st = uiState.downloadStates[id]?.status
                                            st == DownloadStatus.QUEUED || st == DownloadStatus.DOWNLOADING
                                        }
                                        val plAllDownloaded = playlist.trackIds.isNotEmpty() &&
                                            plTracks.size == playlist.trackIds.size &&
                                            plTracks.all { tr ->
                                                tr.isDownloadedLocally || uiState.downloadStates[tr.id]?.status == DownloadStatus.COMPLETED
                                            }
                                        SpotifyArtworkGridTile(
                                            title = playlist.name,
                                            subtitle = stringResource(R.string.tracks_count, playlist.trackIds.size),
                                            artworkUrl = coverUrl,
                                            accentHex = playlist.coverColorHex,
                                            isAllDownloaded = plAllDownloaded,
                                            isDownloading = plDownloading,
                                            onClick = { onPlaylistClick(playlist) },
                                            onDownloadClick = if (playlist.trackIds.isNotEmpty()) {
                                                { onDownloadPlaylist(playlist) }
                                            } else {
                                                null
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                }
                            }

                            // Render all Spotify playlists in Grid View
                            filteredRemotePlaylists.chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    pair.forEach { remotePl ->
                                        SpotifyArtworkGridTile(
                                            title = remotePl.name,
                                            subtitle = "${remotePl.ownerName} • ${remotePl.trackCount} тр.",
                                            artworkUrl = remotePl.artworkUrl,
                                            accentHex = remotePl.accentColorHex,
                                            onClick = { onRemotePlaylistClick(remotePl) },
                                            onDownloadClick = { onDownloadRemotePlaylist(remotePl) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            LibraryCategory.ARTISTS -> {
                if (filteredArtists.isEmpty()) {
                    item {
                        EmptyLibraryNotice(
                            icon = Icons.Rounded.LibraryMusic,
                            title = "Исполнители пока не загружены",
                            subtitle = "Войдите в Spotify и обновите каталог.",
                            actionLabel = "Обновить",
                            onActionClick = onRefreshCatalog
                        )
                    }
                } else if (!isGridView) {
                    items(filteredArtists, key = { "art_row_${it.id}" }) { artist ->
                        SpotifyArtistLibraryRow(
                            artist = artist,
                            onClick = { onArtistClick(artist.id) }
                        )
                    }
                } else {
                    val rows = filteredArtists.chunked(3)
                    items(rows) { rowArtists ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            rowArtists.forEach { artist ->
                                ArtistCircleCard(
                                    artist = artist,
                                    onClick = { onArtistClick(artist.id) }
                                )
                            }
                        }
                    }
                }
            }

            LibraryCategory.ALBUMS -> {
                if (displayedAlbums.isEmpty()) {
                    item {
                        EmptyLibraryNotice(
                            icon = Icons.Rounded.LibraryMusic,
                            title = "Альбомы пока не загружены",
                            subtitle = "Войдите в Spotify, чтобы увидеть сохранённые альбомы.",
                            actionLabel = "Обновить",
                            onActionClick = onRefreshCatalog
                        )
                    }
                } else if (!isGridView) {
                    items(displayedAlbums, key = { "alb_row_${it.id}" }) { album ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAlbumClick(album) }
                                .padding(horizontal = 16.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AlbumArtwork(
                                title = album.title,
                                accentColorHex = album.accentColorHex,
                                secondaryColorHex = 0xFF181818,
                                artworkUrl = album.artworkUri,
                                modifier = Modifier.size(64.dp),
                                shape = RoundedCornerShape(4.dp),
                                iconSize = 24.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = album.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Альбом • ${album.artistName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    val rows = displayedAlbums.chunked(2)
                    items(rows) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            pair.forEach { album ->
                                AlbumCardItem(album = album, onClick = { onAlbumClick(album) })
                            }
                        }
                    }
                }
            }

            LibraryCategory.DOWNLOADS -> {
                if (displayedTracks.isEmpty()) {
                    item {
                        EmptyLibraryNotice(
                            icon = Icons.Rounded.DownloadForOffline,
                            title = "Нет скачанных треков",
                            subtitle = "Скачанные композиции появятся здесь для офлайн-прослушивания.",
                            actionLabel = "Открыть скачанные",
                            onActionClick = onOpenDownloads
                        )
                    }
                } else {
                    items(displayedTracks, key = { "dl_tab_${it.id}" }) { track ->
                        TrackRowItem(
                            track = track,
                            isCurrent = uiState.playbackState.currentTrack?.id == track.id,
                            isFavorite = track.id in uiState.favoriteTrackIds,
                            downloadState = uiState.downloadStates[track.id],
                            onClick = { onTrackClick(track, displayedTracks) },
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

            LibraryCategory.ALL_SONGS -> {
                if (displayedTracks.isEmpty()) {
                    item {
                        EmptyLibraryNotice(
                            icon = Icons.Rounded.LibraryMusic,
                            title = "Треки пока не загружены",
                            subtitle = "Войдите в Spotify и нажмите «Обновить», чтобы загрузить мировые хиты.",
                            actionLabel = "Обновить",
                            onActionClick = onRefreshCatalog
                        )
                    }
                } else {
                    items(displayedTracks, key = { "all_lib_${it.id}" }) { track ->
                        TrackRowItem(
                            track = track,
                            isCurrent = uiState.playbackState.currentTrack?.id == track.id,
                            isFavorite = track.id in uiState.favoriteTrackIds,
                            downloadState = uiState.downloadStates[track.id],
                            onClick = { onTrackClick(track, displayedTracks) },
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

            LibraryCategory.FAVORITES -> {
                if (displayedTracks.isEmpty()) {
                    item {
                        EmptyLibraryNotice(
                            icon = Icons.Rounded.Favorite,
                            title = "Любимых треков пока нет",
                            subtitle = "Нажмите на сердечко у любой песни — она сразу появится здесь."
                        )
                    }
                } else {
                    val favDownloadedCount = displayedTracks.count { tr ->
                        tr.isDownloadedLocally || uiState.downloadStates[tr.id]?.status == DownloadStatus.COMPLETED
                    }
                    val favDownloading = displayedTracks.any { tr ->
                        val st = uiState.downloadStates[tr.id]?.status
                        st == DownloadStatus.QUEUED || st == DownloadStatus.DOWNLOADING
                    }
                    val favAllDownloaded = favDownloadedCount == displayedTracks.size

                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1E1E1E)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Скачать любимые треки",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White
                                    )
                                    Text(
                                        text = when {
                                            favDownloading -> "Загрузка… ($favDownloadedCount из ${displayedTracks.size})"
                                            favAllDownloaded -> "Все любимые доступны офлайн (${displayedTracks.size})"
                                            else -> "Скачано $favDownloadedCount из ${displayedTracks.size}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (favAllDownloaded) VibrantGreen else TextSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Button(
                                    onClick = onDownloadFavorites,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (favAllDownloaded) VibrantGreen.copy(alpha = 0.2f) else VibrantGreen,
                                        contentColor = if (favAllDownloaded) VibrantGreen else OnAccentBlack
                                    ),
                                    shape = RoundedCornerShape(20.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    if (favDownloading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = OnAccentBlack,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Загрузка", style = MaterialTheme.typography.labelMedium)
                                    } else {
                                        Icon(
                                            imageVector = if (favAllDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.DownloadForOffline,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = if (favAllDownloaded) "Скачано" else "Скачать все",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(displayedTracks, key = { "fav_lib_${it.id}" }) { track ->
                        TrackRowItem(
                            track = track,
                            isCurrent = uiState.playbackState.currentTrack?.id == track.id,
                            isFavorite = track.id in uiState.favoriteTrackIds,
                            downloadState = uiState.downloadStates[track.id],
                            onClick = { onTrackClick(track, displayedTracks) },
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
        }
    }
}

@Composable
private fun LibraryBatchDownloadButton(
    isAllDownloaded: Boolean,
    isDownloading: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(38.dp)
    ) {
        when {
            isDownloading -> CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = VibrantGreen,
                strokeWidth = 2.dp
            )
            isAllDownloaded -> Icon(
                imageVector = Icons.Rounded.DownloadDone,
                contentDescription = contentDescription,
                tint = VibrantGreen,
                modifier = Modifier.size(22.dp)
            )
            else -> Icon(
                imageVector = Icons.Rounded.DownloadForOffline,
                contentDescription = contentDescription,
                tint = TextSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun SpotifyLibraryRow(
    icon: ImageVector,
    gradient: List<Color>,
    title: String,
    subtitle: String,
    pinned: Boolean,
    onClick: () -> Unit,
    pixelBlockType: McBlockArtType? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .minecraftSlot(backgroundColor = Color(0xFF181A1F), bevelWidth = 1.5.dp)
                .padding(2.dp)
                .background(Brush.linearGradient(gradient)),
            contentAlignment = Alignment.Center
        ) {
            if (pixelBlockType != null) {
                MinecraftPixelBlockIcon(type = pixelBlockType, size = 34.dp)
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (pinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = VibrantGreen,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailingContent?.invoke()
    }
}

@Composable
private fun SpotifyPlaylistLibraryRow(
    playlist: Playlist,
    coverArtworkUrl: String?,
    downloadedCount: Int = 0,
    isAllDownloaded: Boolean = false,
    isDownloading: Boolean = false,
    onClick: () -> Unit,
    onDownloadClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!coverArtworkUrl.isNullOrBlank()) {
            AlbumArtwork(
                title = playlist.name,
                accentColorHex = playlist.coverColorHex,
                secondaryColorHex = 0xFF181818,
                artworkUrl = coverArtworkUrl,
                modifier = Modifier.size(64.dp),
                shape = RoundedCornerShape(4.dp),
                iconSize = 24.dp
            )
        } else {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Brush.linearGradient(listOf(Color(playlist.coverColorHex), Color(0xFF1A1A1A)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = buildString {
                    append("Плейлист • ${stringResource(R.string.tracks_count, playlist.trackIds.size)}")
                    if (downloadedCount > 0) append(" • Скачано $downloadedCount")
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onDownloadClick != null && playlist.trackIds.isNotEmpty()) {
            LibraryBatchDownloadButton(
                isAllDownloaded = isAllDownloaded,
                isDownloading = isDownloading,
                contentDescription = "Скачать плейлист ${playlist.name}",
                onClick = onDownloadClick
            )
        }
    }
}

@Composable
private fun SpotifyRemotePlaylistLibraryRow(
    playlist: SpotifyRemotePlaylist,
    onClick: () -> Unit,
    onDownloadClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AlbumArtwork(
            title = playlist.name,
            accentColorHex = playlist.accentColorHex,
            secondaryColorHex = 0xFF181818,
            artworkUrl = playlist.artworkUrl,
            modifier = Modifier.size(64.dp),
            shape = RoundedCornerShape(4.dp),
            iconSize = 24.dp
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Плейлист • ${playlist.ownerName} • ${playlist.trackCount} тр.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onDownloadClick != null) {
            LibraryBatchDownloadButton(
                isAllDownloaded = false,
                isDownloading = false,
                contentDescription = "Скачать плейлист ${playlist.name}",
                onClick = onDownloadClick
            )
        }
    }
}

@Composable
private fun SpotifyArtistLibraryRow(
    artist: Artist,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AlbumArtwork(
            title = artist.name,
            accentColorHex = artist.accentColorHex,
            secondaryColorHex = artist.secondaryColorHex,
            artworkUrl = artist.artworkUrl,
            modifier = Modifier.size(64.dp),
            shape = CircleShape,
            showMonogram = true
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Исполнитель",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SpotifyLibraryGridTile(
    icon: ImageVector,
    gradient: List<Color>,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAllDownloaded: Boolean = false,
    isDownloading: Boolean = false,
    onDownloadClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.linearGradient(gradient)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(44.dp)
            )
            if (onDownloadClick != null) {
                Surface(
                    onClick = onDownloadClick,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.52f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when {
                            isDownloading -> CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = VibrantGreen,
                                strokeWidth = 2.dp
                            )
                            isAllDownloaded -> Icon(
                                imageVector = Icons.Rounded.DownloadDone,
                                contentDescription = "Скачано",
                                tint = VibrantGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            else -> Icon(
                                imageVector = Icons.Rounded.DownloadForOffline,
                                contentDescription = "Скачать",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun SpotifyArtworkGridTile(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    accentHex: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAllDownloaded: Boolean = false,
    isDownloading: Boolean = false,
    onDownloadClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Box {
            AlbumArtwork(
                title = title,
                accentColorHex = accentHex,
                secondaryColorHex = 0xFF181818,
                artworkUrl = artworkUrl,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
                shape = RoundedCornerShape(6.dp),
                iconSize = 38.dp
            )
            if (onDownloadClick != null) {
                Surface(
                    onClick = onDownloadClick,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when {
                            isDownloading -> CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = VibrantGreen,
                                strokeWidth = 2.dp
                            )
                            isAllDownloaded -> Icon(
                                imageVector = Icons.Rounded.DownloadDone,
                                contentDescription = "Скачано",
                                tint = VibrantGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            else -> Icon(
                                imageVector = Icons.Rounded.DownloadForOffline,
                                contentDescription = "Скачать",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyLibraryNotice(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF1E1E1E)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = VibrantGreen,
                modifier = Modifier.size(38.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Spacer(modifier = Modifier.height(6.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            if (actionLabel != null && onActionClick != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onActionClick,
                    colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
