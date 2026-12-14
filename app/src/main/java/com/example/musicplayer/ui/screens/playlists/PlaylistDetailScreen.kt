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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.musicplayer.R
import com.example.musicplayer.domain.model.DownloadStatus
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Playlist
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.model.TrackDownloadState
import com.example.musicplayer.ui.components.AlbumArtwork
import com.example.musicplayer.ui.components.TrackModeBadge
import com.example.musicplayer.ui.components.minecraftPanel
import com.example.musicplayer.ui.components.minecraftSlot
import com.example.musicplayer.ui.theme.ErrorRed
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextMuted
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlist: Playlist?,
    tracks: List<Track>,
    availableTracksToAdd: List<Track>,
    currentTrackId: String?,
    downloadStates: Map<String, TrackDownloadState> = emptyMap(),
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShufflePlay: () -> Unit,
    onDownloadAll: () -> Unit = {},
    onDownloadTrack: (Track) -> Unit = {},
    onCancelDownload: (String) -> Unit = {},
    onTrackClick: (Track) -> Unit,
    onAddTrack: (Track) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onMoveTrack: (Int, Int) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: () -> Unit
) {
    if (playlist == null) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text("Плейлист не найден", color = TextSecondary)
        }
        return
    }

    var showAddTracksSheet by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    val accent = Color(playlist.coverColorHex)
    val downloadedCount = tracks.count { tr ->
        tr.isDownloadedLocally || downloadStates[tr.id]?.status == DownloadStatus.COMPLETED
    }
    val isAnyDownloading = tracks.any { tr ->
        val st = downloadStates[tr.id]?.status
        st == DownloadStatus.QUEUED || st == DownloadStatus.DOWNLOADING
    }
    val isAllDownloaded = tracks.isNotEmpty() && downloadedCount == tracks.size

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
                            listOf(accent.copy(alpha = 0.55f), MaterialTheme.colorScheme.background)
                        )
                    )
                    .padding(bottom = 16.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back), tint = Color.White)
                        }
                        Row {
                            IconButton(onClick = { showRenameDialog = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Переименовать", tint = Color.White)
                            }
                            IconButton(onClick = { showDeleteDialog = true }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = Color.White)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .minecraftSlot(
                                    backgroundColor = Color(0xFF1A1C21),
                                    bevelWidth = 2.5.dp
                                )
                                .padding(3.dp)
                                .background(Brush.linearGradient(listOf(accent, Color(0xFF141414)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.name,
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            if (playlist.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = playlist.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.tracks_count, tracks.size),
                                style = MaterialTheme.typography.labelLarge,
                                color = VibrantGreen
                            )
                        }
                    }
                }
            }
        }

        // Actions: Play All, Shuffle, Download Playlist, Add Track
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPlayAll,
                    enabled = tracks.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                    shape = RoundedCornerShape(2.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.play))
                }
                OutlinedButton(
                    onClick = onShufflePlay,
                    enabled = tracks.isNotEmpty(),
                    shape = RoundedCornerShape(2.dp)
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.shuffle))
                }
                if (tracks.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .minecraftPanel(
                                backgroundColor = if (isAllDownloaded) VibrantGreen.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                                bevelWidth = 1.5.dp
                            )
                            .clickable(onClick = onDownloadAll),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isAnyDownloading -> CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = VibrantGreen,
                                strokeWidth = 2.dp
                            )
                            isAllDownloaded -> Icon(
                                imageVector = Icons.Rounded.DownloadDone,
                                contentDescription = "Плейлист скачан",
                                tint = VibrantGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            else -> Icon(
                                imageVector = Icons.Rounded.DownloadForOffline,
                                contentDescription = "Скачать плейлист",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                IconButton(onClick = { showAddTracksSheet = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Добавить треки", tint = VibrantGreen)
                }
            }
            if (downloadedCount > 0 || isAnyDownloading) {
                Text(
                    text = when {
                        isAnyDownloading -> "Загрузка плейлиста… ($downloadedCount из ${tracks.size})"
                        isAllDownloaded -> "Весь плейлист доступен офлайн ($downloadedCount)"
                        else -> "Скачано $downloadedCount из ${tracks.size}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isAllDownloaded) VibrantGreen else TextSecondary,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp)
                )
            }
        }

        if (tracks.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Плейлист пуст", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Добавьте онлайн- или скачанные композиции из каталога.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { showAddTracksSheet = true },
                            colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text("Добавить треки")
                        }
                    }
                }
            }
        } else {
            itemsIndexed(tracks, key = { idx, t -> "pld_${idx}_${t.id}" }) { index, track ->
                val isCurrent = currentTrackId == track.id
                val dlState = downloadStates[track.id]
                val effectiveStatus = dlState?.status
                    ?: if (track.isDownloadedLocally) DownloadStatus.COMPLETED else DownloadStatus.NOT_DOWNLOADED
                val isOfflineReady = track.isDownloadedLocally || effectiveStatus == DownloadStatus.COMPLETED
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isCurrent) VibrantGreen.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable { onTrackClick(track) }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AlbumArtwork(
                        title = track.title,
                        accentColorHex = track.accentColorHex,
                        secondaryColorHex = track.secondaryColorHex,
                        artworkUrl = track.artworkUrl,
                        modifier = Modifier.size(46.dp),
                        shape = RoundedCornerShape(8.dp),
                        iconSize = 20.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isCurrent) VibrantGreen else MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            TrackModeBadge(isOffline = isOfflineReady)
                        }
                        Text(
                            text = "${track.artist} • ${track.sourceProvider.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!isOfflineReady && (track.isDownloadable || track.sourceProvider == MusicSourceProvider.SPOTIFY)) {
                        when (effectiveStatus) {
                            DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING -> {
                                IconButton(
                                    onClick = { onCancelDownload(track.id) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = VibrantGreen,
                                        strokeWidth = 2.dp
                                    )
                                }
                            }
                            else -> {
                                IconButton(
                                    onClick = { onDownloadTrack(track) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = "Скачать",
                                        tint = TextMuted,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                    IconButton(
                        onClick = { onMoveTrack(index, index - 1) },
                        enabled = index > 0,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Вверх",
                            tint = if (index > 0) TextSecondary else TextMuted.copy(alpha = 0.25f)
                        )
                    }
                    IconButton(
                        onClick = { onMoveTrack(index, index + 1) },
                        enabled = index < tracks.lastIndex,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Вниз",
                            tint = if (index < tracks.lastIndex) TextSecondary else TextMuted.copy(alpha = 0.25f)
                        )
                    }
                    IconButton(
                        onClick = { onRemoveTrack(track.id) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Удалить из плейлиста",
                            tint = TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showAddTracksSheet) {
        val existingIds = tracks.map { it.id }.toSet()
        val candidates = availableTracksToAdd.filter { !it.isDemo && it.id !in existingIds }
        ModalBottomSheet(
            onDismissRequest = { showAddTracksSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text("Добавить композиции", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(10.dp))
                if (candidates.isEmpty()) {
                    Text(
                        text = "Все доступные треки каталога уже добавлены.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(candidates, key = { "cand_${it.id}" }) { candidate ->
                            Surface(
                                onClick = { onAddTrack(candidate) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AlbumArtwork(
                                        title = candidate.title,
                                        accentColorHex = candidate.accentColorHex,
                                        artworkUrl = candidate.artworkUrl,
                                        modifier = Modifier.size(40.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        iconSize = 18.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(candidate.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(candidate.artist, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1)
                                    }
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = VibrantGreen)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        var name by remember(playlist.id) { mutableStateOf(playlist.name) }
        var desc by remember(playlist.id) { mutableStateOf(playlist.description) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Переименовать плейлист") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Название") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Описание") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            onRenamePlaylist(name, desc)
                            showRenameDialog = false
                        }
                    }
                ) { Text("Сохранить", color = VibrantGreen) }
            },
            dismissButton = { TextButton(onClick = { showRenameDialog = false }) { Text("Отмена") } }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Удалить плейлист?") },
            text = { Text("Плейлист «${playlist.name}» будет удалён.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeletePlaylist()
                        onBack()
                    }
                ) { Text("Удалить", color = ErrorRed) }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Отмена") } }
        )
    }
}
