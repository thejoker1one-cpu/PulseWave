package com.example.musicplayer.ui.screens.library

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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.example.musicplayer.data.download.StorageSpaceChecker
import com.example.musicplayer.domain.model.DownloadedDuplicateGroup
import com.example.musicplayer.ui.components.ScreenTopBar
import com.example.musicplayer.ui.theme.ErrorRed
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextMuted
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen
import com.example.musicplayer.ui.theme.WarningAmber

@Composable
fun DuplicatesScreen(
    duplicateGroups: List<DownloadedDuplicateGroup>,
    downloadedTracksCount: Int,
    isScanning: Boolean,
    onRescan: () -> Unit,
    onConfirmDeleteCopies: (DownloadedDuplicateGroup, Set<String>) -> Unit,
    onBack: () -> Unit
) {
    // Map groupId -> chosen trackId to KEEP (defaults to recommendedKeepTrackId)
    val selectedKeepByGroup = remember(duplicateGroups) {
        mutableStateMapOf<String, String>().apply {
            duplicateGroups.forEach { put(it.groupId, it.recommendedKeepTrackId) }
        }
    }
    var pendingConfirmGroup by remember { mutableStateOf<Pair<DownloadedDuplicateGroup, Set<String>>?>(null) }

    val totalReclaimableBytes = duplicateGroups.sumOf { group ->
        val keepId = selectedKeepByGroup[group.groupId] ?: group.recommendedKeepTrackId
        group.items.filter { it.trackId != keepId && !it.isInActiveQueue }.sumOf { it.fileSizeBytes }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(
                title = stringResource(R.string.library_duplicates),
                onBackClick = onBack,
                trailingContent = {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .size(20.dp),
                            color = VibrantGreen,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        IconButton(onClick = onRescan) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Пересканировать",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            )
        }

        // Scope transparency header (strictly app-internal downloads only!)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Проверка только среди загрузок PulseWave ($downloadedTracksCount)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Анализ по SHA-256, размеру файла, источнику и метаданным. Файлы памяти телефона не сканируются. Удаление происходит только после вашего подтверждения.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    if (duplicateGroups.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Найдено групп: ${duplicateGroups.size} • Можно освободить: ${StorageSpaceChecker.formatBytes(totalReclaimableBytes)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = VibrantGreen
                        )
                    }
                }
            }
        }

        if (duplicateGroups.isEmpty() && !isScanning) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = VibrantGreen,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Дубликаты не найдены",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Среди скачанных композиций приложения нет повторяющихся файлов.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(duplicateGroups, key = { it.groupId }) { group ->
                val keepId = selectedKeepByGroup[group.groupId] ?: group.recommendedKeepTrackId
                val removableIds = group.items
                    .filter { it.trackId != keepId && !it.isInActiveQueue }
                    .map { it.trackId }
                    .toSet()

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FindInPage,
                                contentDescription = null,
                                tint = WarningAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = group.matchReason,
                                style = MaterialTheme.typography.labelLarge,
                                color = WarningAmber
                            )
                        }
                        Text(
                            text = "Выберите копию, которую нужно СОХРАНИТЬ (последняя копия защищена от удаления):",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        group.items.forEach { item ->
                            val isSelectedKeep = item.trackId == keepId
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelectedKeep) {
                                    VibrantGreen.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedKeepByGroup[group.groupId] = item.trackId }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = isSelectedKeep,
                                        onClick = { selectedKeepByGroup[group.groupId] = item.trackId },
                                        colors = RadioButtonDefaults.colors(selectedColor = VibrantGreen)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.artist} • ${StorageSpaceChecker.formatBytes(item.fileSizeBytes)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!item.checksumSha256.isNullOrBlank()) {
                                            Text(
                                                text = "SHA-256: ${item.checksumSha256.take(12)}…",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted
                                            )
                                        }
                                    }
                                    if (item.isInActiveQueue) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = "В очереди",
                                                tint = WarningAmber,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "В очереди",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = WarningAmber
                                            )
                                        }
                                    } else if (isSelectedKeep) {
                                        Text(
                                            text = "Сохранить",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VibrantGreen
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = { pendingConfirmGroup = group to removableIds },
                                enabled = removableIds.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ErrorRed,
                                    contentColor = OnAccentBlack
                                ),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Удалить копии (${removableIds.size})")
                            }
                        }
                    }
                }
            }
        }
    }

    val confirmPair = pendingConfirmGroup
    if (confirmPair != null) {
        val (group, idsToDelete) = confirmPair
        val freedBytes = group.items.filter { it.trackId in idsToDelete }.sumOf { it.fileSizeBytes }
        AlertDialog(
            onDismissRequest = { pendingConfirmGroup = null },
            title = { Text("Удалить выбранные дубликаты?") },
            text = {
                Text(
                    "Будет удалено копий: ${idsToDelete.size} (освободится ${StorageSpaceChecker.formatBytes(freedBytes)}). " +
                        "Выбранная основная копия останется в разделе «Загрузки» и в Room."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onConfirmDeleteCopies(group, idsToDelete)
                        pendingConfirmGroup = null
                    }
                ) {
                    Text("Удалить", color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmGroup = null }) {
                    Text("Отмена")
                }
            }
        )
    }
}
