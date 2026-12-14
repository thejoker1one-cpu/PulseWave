package com.example.musicplayer.ui.screens.home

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.example.musicplayer.domain.model.SleepTimerMode
import com.example.musicplayer.domain.model.SpotifyRemotePlaylist
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.ui.CatalogLoadState
import com.example.musicplayer.ui.MainUiState
import com.example.musicplayer.ui.components.AlbumArtwork
import com.example.musicplayer.ui.components.AlbumCardItem
import com.example.musicplayer.ui.components.ArtistCircleCard
import com.example.musicplayer.ui.components.McBlockArtType
import com.example.musicplayer.ui.components.MinecraftMobNpcBackground
import com.example.musicplayer.ui.components.MinecraftPixelBlockIcon
import com.example.musicplayer.ui.components.SectionHeader
import com.example.musicplayer.ui.components.SpotifyAvatarButton
import com.example.musicplayer.ui.components.SquareTrackCard
import com.example.musicplayer.ui.components.minecraftPanel
import com.example.musicplayer.ui.components.minecraftSlot
import com.example.musicplayer.ui.theme.McDiamond
import com.example.musicplayer.ui.theme.McEnchantPurple
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen
import com.example.musicplayer.utils.TimeFormatter
import java.util.Calendar

private enum class SpotifyHomeFilter(val label: String) {
    ALL("Все"),
    MUSIC("Музыка")
}

@Composable
fun HomeScreen(
    uiState: MainUiState,
    onRetryCatalog: () -> Unit,
    onSelectHomeGenre: (String?) -> Unit = {},
    onTrackClick: (Track, List<Track>) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onCancelDownload: (String) -> Unit = {},
    onRetryDownload: (Track) -> Unit = {},
    onToggleFavorite: (String) -> Unit = {},
    onAddToPlaylistClick: (Track) -> Unit = {},
    onAddToQueueClick: (Track) -> Unit = {},
    onArtistClick: (String) -> Unit,
    onAlbumClick: (Album) -> Unit = {},
    onRemotePlaylistClick: (SpotifyRemotePlaylist) -> Unit = {},
    onGenreSearchClick: (String) -> Unit = {},
    onResumeRestoredSession: () -> Unit,
    onDismissRestorePrompt: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenLibrary: () -> Unit,
    onOpenAi: () -> Unit = {},
    onLaunchAiDj: () -> Unit = {},
    onOpenSmartPlaylists: () -> Unit = {},
    onOpenSmartPlaylistDetail: (String) -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},
    onOpenProfileDrawer: () -> Unit = {},
    onOpenDevices: () -> Unit = {},
    onConnectSpotify: () -> Unit = {},
    onToggleMinecraftAmbientMusic: () -> Unit = {}
) {
    var selectedFilter by remember { mutableStateOf(SpotifyHomeFilter.ALL) }

    val spotifyTracks = remember(uiState.worldChartTracks, uiState.allCatalogTracks) {
        uiState.worldChartTracks.ifEmpty { uiState.allCatalogTracks }.distinctBy { it.id }
    }

    val greeting = remember(uiState.spotifyAuthState.userDisplayName, uiState.spotifyAuthState.isConnected) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val base = when (hour) {
            in 5..11 -> "Доброе утро"
            in 12..17 -> "Добрый день"
            in 18..22 -> "Добрый вечер"
            else -> "Доброй ночи"
        }
        val name = uiState.spotifyAuthState.userDisplayName?.takeIf { uiState.spotifyAuthState.isConnected }
        if (!name.isNullOrBlank()) "$base, $name" else base
    }

    val avatarUrl = uiState.spotifyAuthState.userProfile?.avatarUrl
    val isAmbientEnabled = uiState.settings.minecraftAmbientMusicEnabled

    Box(modifier = Modifier.fillMaxSize()) {
        // Living pixel-art meadow background with autonomous pixel animals (Fox, Cat, Wolf, Owl, Rabbit, Sheep, Frog, Bee)
        MinecraftMobNpcBackground(
            modifier = Modifier.fillMaxSize(),
            mobAlpha = 0.86f
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
        // 01. ГЛАВНАЯ — Top Bar: User Avatar + "Все" / "Музыка" Pills + Sleep Timer pill
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpotifyAvatarButton(
                        onClick = onOpenProfileDrawer,
                        avatarUrl = avatarUrl,
                        displayName = uiState.spotifyAuthState.userDisplayName
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    SpotifyHomeFilter.entries.forEach { filter ->
                        val isSelected = selectedFilter == filter
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedFilter = filter },
                            label = {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                            },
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
                    Spacer(modifier = Modifier.weight(1f))
                    if (uiState.spotifyAuthState.isConnected) {
                        IconButton(
                            onClick = onRetryCatalog,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Обновить каталог",
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    val activeDev = uiState.playbackState.activeDevice
                    // Quick 1-tap toggle for calm pixel ambient background soundtrack
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .minecraftSlot(
                                backgroundColor = if (isAmbientEnabled) Color(0xFF192A1E) else MaterialTheme.colorScheme.surfaceVariant,
                                selected = isAmbientEnabled && !uiState.playbackState.isPlaying,
                                accentColor = VibrantGreen,
                                bevelWidth = 1.5.dp
                            )
                            .clickable(onClick = onToggleMinecraftAmbientMusic),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isAmbientEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                            contentDescription = if (isAmbientEnabled) "Выключить пиксельную фоновую музыку" else "Включить пиксельную фоновую музыку",
                            tint = if (isAmbientEnabled) VibrantGreen else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenDevices,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SpeakerGroup,
                            contentDescription = "Устройства Spotify Connect",
                            tint = if (activeDev != null) VibrantGreen else Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    val sleepState = uiState.playbackState.sleepTimerState
                    if (sleepState.isActive) {
                        Surface(
                            onClick = onOpenSleepTimer,
                            shape = RoundedCornerShape(16.dp),
                            color = VibrantGreen.copy(alpha = 0.2f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bedtime,
                                    contentDescription = "Таймер сна",
                                    tint = VibrantGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = when (sleepState.mode) {
                                        SleepTimerMode.COUNTDOWN -> TimeFormatter.formatDuration(sleepState.remainingMs)
                                        SleepTimerMode.END_OF_TRACK -> "Конец"
                                        SleepTimerMode.OFF -> ""
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VibrantGreen
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // Open pixel meadow window so roaming pixel animals (Fox, Cat, Sheep, Bee) are clearly visible
                Spacer(modifier = Modifier.height(64.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color(0xFF45A832).copy(alpha = 0.45f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(Color(0xFF6B4C35).copy(alpha = 0.35f))
                )
            }
        }

        // Quick Access 2-Column Spotify Grid (Любимые треки, Скачанные when available, recent tracks)
        if (selectedFilter == SpotifyHomeFilter.ALL) {
            item {
                val quickTracks = (uiState.recentlyPlayedTracks + spotifyTracks).distinctBy { it.id }.take(4)
                val showDownloadsQuick = uiState.downloadedTracks.isNotEmpty()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SpotifyTopGridIconTile(
                            icon = Icons.Rounded.Favorite,
                            gradient = listOf(Color(0xFF3A1624), Color(0xFF5C1E33)),
                            title = "Любимые треки",
                            pixelBlockType = McBlockArtType.REDSTONE_HEART,
                            onClick = onOpenFavorites,
                            modifier = Modifier.weight(1f)
                        )
                        if (showDownloadsQuick) {
                            SpotifyTopGridIconTile(
                                icon = Icons.Rounded.DownloadForOffline,
                                gradient = listOf(Color(0xFF1A3A24), Color(0xFF285C32)),
                                title = "Скачанные",
                                pixelBlockType = McBlockArtType.EMERALD_CHEST,
                                onClick = onOpenDownloads,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            SpotifyTopGridIconTile(
                                icon = Icons.Rounded.History,
                                gradient = listOf(Color(0xFF2B3540), Color(0xFF3E4E5E)),
                                title = "Недавно прослушано",
                                pixelBlockType = McBlockArtType.JUKEBOX,
                                onClick = onOpenHistory,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (quickTracks.size >= 2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SpotifyTopGridTrackTile(
                                track = quickTracks[0],
                                onClick = { onTrackClick(quickTracks[0], spotifyTracks) },
                                modifier = Modifier.weight(1f)
                            )
                            SpotifyTopGridTrackTile(
                                track = quickTracks[1],
                                onClick = { onTrackClick(quickTracks[1], spotifyTracks) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (quickTracks.size >= 4) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SpotifyTopGridTrackTile(
                                track = quickTracks[2],
                                onClick = { onTrackClick(quickTracks[2], spotifyTracks) },
                                modifier = Modifier.weight(1f)
                            )
                            SpotifyTopGridTrackTile(
                                track = quickTracks[3],
                                onClick = { onTrackClick(quickTracks[3], spotifyTracks) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Minecraft Enchanting Table PulseWave AI DJ & Assistant entry block
                    if (selectedFilter == SpotifyHomeFilter.ALL) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .minecraftPanel(
                                    backgroundColor = Color(0xFF201A33).copy(alpha = 0.84f),
                                    lightBevel = McEnchantPurple.copy(alpha = 0.65f),
                                    bevelWidth = 2.dp
                                )
                                .clickable(onClick = onOpenAi)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color(0xFF241A3D).copy(alpha = 0.82f),
                                                Color(0xFF153136).copy(alpha = 0.82f)
                                            )
                                        )
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .minecraftSlot(
                                            backgroundColor = Color(0xFF141022),
                                            selected = true,
                                            accentColor = McDiamond
                                        )
                                        .padding(4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    MinecraftPixelBlockIcon(
                                        type = McBlockArtType.ENCHANTING_TABLE,
                                        size = 30.dp
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "PulseWave AI • Чат и DJ",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "Перевод, история песен, разбор и плейлисты",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = McDiamond.copy(alpha = 0.9f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .minecraftPanel(
                                            backgroundColor = VibrantGreen,
                                            lightBevel = Color(0xFF9BFF9F),
                                            darkBevel = Color(0xFF1D6E25),
                                            bevelWidth = 1.5.dp
                                        )
                                        .clickable(onClick = onLaunchAiDj)
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Запустить ИИ-DJ",
                                            tint = OnAccentBlack,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "DJ",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = OnAccentBlack
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }

        // Spotify Sign-In Card when not yet logged into Spotify
        if (!uiState.spotifyAuthState.isConnected) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .minecraftPanel(backgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.88f))
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = VibrantGreen,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Войдите в Spotify",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Подключите ваш аккаунт Spotify Premium, чтобы слушать полные треки, управлять устройствами, смотреть новые релизы и живые субтитры.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onConnectSpotify,
                            colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                            shape = RoundedCornerShape(2.dp),
                            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp)
                        ) {
                            Text("Войти в Spotify", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            }
        }

        // Restore session banner
        val pendingRestore = uiState.pendingRestoreSession
        if (pendingRestore != null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .minecraftPanel(backgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.88f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Продолжить", style = MaterialTheme.typography.labelSmall, color = VibrantGreen)
                            Text(
                                text = "${pendingRestore.track.title} • ${TimeFormatter.formatDuration(pendingRestore.positionMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onResumeRestoredSession) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = VibrantGreen)
                        }
                        IconButton(onClick = onDismissRestorePrompt) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = TextSecondary)
                        }
                    }
                }
            }
        }

        // Loading / Offline / Error states
        when (val loadState = uiState.catalogLoadState) {
            is CatalogLoadState.Loading -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = VibrantGreen, strokeWidth = 2.5.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Загрузка Spotify…", color = TextSecondary)
                    }
                }
            }
            is CatalogLoadState.Offline -> {
                item {
                    MinimalStatusCard(
                        title = "Офлайн-режим",
                        message = if (uiState.downloadedTracks.isNotEmpty()) {
                            "Нет интернета. Доступно скачанных треков: ${uiState.downloadedTracks.size}."
                        } else {
                            "Подключите интернет для прослушивания Spotify."
                        },
                        actionLabel = if (uiState.downloadedTracks.isNotEmpty()) "Скачанные" else "Повторить",
                        onAction = if (uiState.downloadedTracks.isNotEmpty()) onOpenDownloads else onRetryCatalog
                    )
                }
            }
            is CatalogLoadState.Error -> {
                if (uiState.spotifyAuthState.isConnected) {
                    item {
                        MinimalStatusCard(
                            title = "Не удалось обновить Spotify",
                            message = loadState.message,
                            actionLabel = "Повторить",
                            onAction = onRetryCatalog
                        )
                    }
                }
            }
            else -> Unit
        }

        // Section 1: Недавно прослушанные
        if (uiState.recentlyPlayedTracks.isNotEmpty()) {
            item {
                SectionHeader(title = stringResource(R.string.section_recently_played))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.recentlyPlayedTracks.take(12), key = { "rec_${it.id}" }) { track ->
                        SquareTrackCard(
                            track = track,
                            cardSizeDp = 116,
                            downloadState = uiState.downloadStates[track.id],
                            onClick = { onTrackClick(track, uiState.recentlyPlayedTracks) },
                            onDownloadClick = { onDownloadTrack(track) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }

        // Section 2: Популярные треки
        if (spotifyTracks.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Популярные треки",
                    actionLabel = "Все",
                    onActionClick = onOpenLibrary
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(spotifyTracks.take(20), key = { "sp_trk_${it.id}" }) { track ->
                        SquareTrackCard(
                            track = track,
                            cardSizeDp = 152,
                            downloadState = uiState.downloadStates[track.id],
                            onClick = { onTrackClick(track, spotifyTracks) },
                            onDownloadClick = { onDownloadTrack(track) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }

        // Section 3: Персональные подборки (User's Spotify Playlists)
        if (uiState.spotifyUserPlaylists.isNotEmpty()) {
            item {
                SectionHeader(title = "Персональные подборки")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.spotifyUserPlaylists.take(12), key = { "sp_pl_${it.id}" }) { playlist ->
                        SpotifyRemotePlaylistCard(
                            playlist = playlist,
                            onClick = { onRemotePlaylistClick(playlist) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }

        // Section 4: Популярные / Рекомендуемые альбомы (strictly distinct full albums, not single tracks!)
        val homeAlbums = uiState.popularAlbums.ifEmpty { uiState.albums }
        if (homeAlbums.isNotEmpty()) {
            item {
                SectionHeader(title = "Популярные альбомы")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(homeAlbums.take(15), key = { "sp_alb_${it.id}" }) { album ->
                        AlbumCardItem(
                            album = album,
                            onClick = { onAlbumClick(album) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }

        // Section 5: Популярные исполнители
        if (uiState.artists.isNotEmpty()) {
            item {
                SectionHeader(title = "Популярные исполнители")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.artists.take(15), key = { "sp_art_${it.id}" }) { artist ->
                        ArtistCircleCard(
                            artist = artist,
                            onClick = { onArtistClick(artist.id) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }

        // Section 6: Новые релизы (GET /v1/browse/new-releases)
        if (uiState.newReleaseAlbums.isNotEmpty()) {
            item {
                SectionHeader(title = "Новые релизы")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.newReleaseAlbums.take(15), key = { "sp_new_${it.id}" }) { album ->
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
}

@Composable
private fun SpotifyRemotePlaylistCard(
    playlist: SpotifyRemotePlaylist,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(148.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(4.dp)
    ) {
        AlbumArtwork(
            title = playlist.name,
            accentColorHex = playlist.accentColorHex,
            secondaryColorHex = 0xFF181818,
            artworkUrl = playlist.artworkUrl,
            modifier = Modifier.size(140.dp),
            shape = RoundedCornerShape(8.dp),
            iconSize = 42.dp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = playlist.name,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${playlist.ownerName} • ${playlist.trackCount} тр.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SpotifyTopGridIconTile(
    icon: ImageVector,
    gradient: List<Color>,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pixelBlockType: McBlockArtType? = null
) {
    Box(
        modifier = modifier
            .height(58.dp)
            .minecraftPanel(
                backgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f),
                bevelWidth = 2.dp
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .background(Brush.linearGradient(gradient)),
                contentAlignment = Alignment.Center
            ) {
                if (pixelBlockType != null) {
                    MinecraftPixelBlockIcon(type = pixelBlockType, size = 32.dp)
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 12.5.sp),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
        }
    }
}

@Composable
private fun SpotifyTopGridTrackTile(
    track: Track,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(58.dp)
            .minecraftPanel(
                backgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f),
                bevelWidth = 2.dp
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AlbumArtwork(
                title = track.title,
                accentColorHex = track.accentColorHex,
                secondaryColorHex = track.secondaryColorHex,
                artworkUrl = track.artworkUrl,
                modifier = Modifier.size(54.dp),
                shape = RoundedCornerShape(0.dp),
                iconSize = 22.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 12.5.sp),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
        }
    }
}

@Composable
private fun MinimalStatusCard(
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .minecraftPanel(backgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.86f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
                Text(message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                shape = RoundedCornerShape(2.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}
