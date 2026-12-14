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
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.musicplayer.R
import com.example.musicplayer.domain.model.Playlist
import com.example.musicplayer.domain.model.SmartPlaylist
import com.example.musicplayer.ui.components.ScreenTopBar
import com.example.musicplayer.ui.components.minecraftPanel
import com.example.musicplayer.ui.components.minecraftSlot
import com.example.musicplayer.ui.theme.ErrorRed
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen

private val PLAYLIST_COLORS = listOf(
    0xFF1ED760L,
    0xFF00ACC1L,
    0xFFE91E63L,
    0xFF8E24AAL,
    0xFFFF6D00L,
    0xFF3949ABL
)

@Composable
fun PlaylistsScreen(
    playlists: List<Playlist>,
    smartPlaylists: List<SmartPlaylist> = emptyList(),
    onBack: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onOpenSmartPlaylists: () -> Unit = {},
    onOpenSmartPlaylistDetail: (String) -> Unit = {},
    onPlayPlaylist: (Playlist) -> Unit,
    onDownloadPlaylist: (Playlist) -> Unit = {},
    onCreatePlaylist: (String, String, Long) -> Unit,
    onRenamePlaylist: (Long, String, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var deletingPlaylist by remember { mutableStateOf<Playlist?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            ScreenTopBar(
                title = stringResource(R.string.library_playlists),
                onBackClick = onBack,
                trailingContent = {
                    IconButton(onClick = { showCreateDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Создать плейлист",
                            tint = VibrantGreen
                        )
                    }
                }
            )
        }

        if (playlists.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .minecraftPanel(backgroundColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = VibrantGreen,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Плейлистов пока нет",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Создайте свой плейлист для любимых треков и подборок.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { showCreateDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VibrantGreen,
                                contentColor = OnAccentBlack
                            ),
                            shape = RoundedCornerShape(2.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Создать плейлист")
                        }
                    }
                }
            }
        } else {
            items(playlists, key = { "pl_${it.id}" }) { playlist ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .minecraftPanel(backgroundColor = MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onOpenPlaylist(playlist.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .minecraftSlot(bevelWidth = 1.5.dp)
                                .padding(2.dp)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(playlist.coverColorHex), Color(0xFF181818))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.tracks_count, playlist.trackIds.size) +
                                    if (playlist.description.isNotBlank()) " • ${playlist.description}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (playlist.trackIds.isNotEmpty()) {
                            IconButton(onClick = { onDownloadPlaylist(playlist) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DownloadForOffline,
                                    contentDescription = "Скачать плейлист",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = { onPlayPlaylist(playlist) }) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.play),
                                    tint = VibrantGreen
                                )
                            }
                        }
                        IconButton(onClick = { editingPlaylist = playlist }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Переименовать",
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = { deletingPlaylist = playlist }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Удалить",
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var colorHex by remember { mutableLongStateOf(PLAYLIST_COLORS.first()) }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Новый плейлист") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Название") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Описание (необязательно)") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PLAYLIST_COLORS.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(if (colorHex == hex) 30.dp else 24.dp)
                                    .minecraftSlot(
                                        backgroundColor = Color(hex),
                                        selected = colorHex == hex,
                                        accentColor = Color.White,
                                        bevelWidth = 1.5.dp
                                    )
                                    .clickable { colorHex = hex }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreatePlaylist(name, description, colorHex)
                            showCreateDialog = false
                        }
                    },
                    enabled = name.isNotBlank()
                ) {
                    Text("Создать", color = VibrantGreen)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Отмена") }
            }
        )
    }

    val toEdit = editingPlaylist
    if (toEdit != null) {
        var name by remember(toEdit.id) { mutableStateOf(toEdit.name) }
        var description by remember(toEdit.id) { mutableStateOf(toEdit.description) }
        AlertDialog(
            onDismissRequest = { editingPlaylist = null },
            title = { Text("Изменить плейлист") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Название") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Описание") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            onRenamePlaylist(toEdit.id, name, description)
                            editingPlaylist = null
                        }
                    },
                    enabled = name.isNotBlank()
                ) {
                    Text("Сохранить", color = VibrantGreen)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingPlaylist = null }) { Text("Отмена") }
            }
        )
    }

    val toDelete = deletingPlaylist
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingPlaylist = null },
            title = { Text("Удалить плейлист?") },
            text = { Text("Плейлист «${toDelete.name}» будет удалён. Скачанные файлы останутся в разделе «Скачанные».") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlaylist(toDelete.id)
                        deletingPlaylist = null
                    }
                ) {
                    Text("Удалить", color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingPlaylist = null }) { Text("Отмена") }
            }
        )
    }
}
