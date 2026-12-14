package com.example.musicplayer.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.TabletAndroid
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.musicplayer.domain.model.SpotifyDevice
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen

/**
 * 06. УПРАВЛЕНИЕ УСТРОЙСТВАМИ — Authentic Spotify Connect Device Picker Modal Sheet.
 * Displays active playback session, lists available devices, and transfers playback on tap.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicePickerSheet(
    devices: List<SpotifyDevice>,
    activeDevice: SpotifyDevice?,
    isLoading: Boolean,
    isSpotifyConnected: Boolean,
    onRefresh: () -> Unit,
    onSelectDevice: (String) -> Unit,
    onDismiss: () -> Unit
) {
    LaunchedEffect(Unit) {
        if (isSpotifyConnected) {
            onRefresh()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Устройства Spotify Connect",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = if (activeDevice != null) {
                            "Активно: ${activeDevice.name}"
                        } else {
                            "Выберите устройство для воспроизведения"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (activeDevice != null) VibrantGreen else TextSecondary
                    )
                }
                IconButton(onClick = onRefresh, enabled = !isLoading) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = VibrantGreen,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Обновить устройства",
                            tint = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            Spacer(modifier = Modifier.height(12.dp))

            if (!isSpotifyConnected) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minecraftPanel(backgroundColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Text(
                        text = "Войдите в аккаунт Spotify в профиле или настройках, чтобы управлять устройствами воспроизведения.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else if (devices.isEmpty() && !isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minecraftPanel(backgroundColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Активные устройства не найдены",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Откройте приложение Spotify на телефоне, ПК или колонке и нажмите «Обновить» — устройство сразу появится в списке.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    devices.forEach { device ->
                        val isCurrent = device.isActive || device.id == activeDevice?.id
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minecraftPanel(
                                    backgroundColor = if (isCurrent) VibrantGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable(enabled = !device.isRestricted) {
                                    onSelectDevice(device.id)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .minecraftSlot(
                                            backgroundColor = if (isCurrent) VibrantGreen.copy(alpha = 0.22f) else MaterialTheme.colorScheme.background,
                                            selected = isCurrent,
                                            accentColor = VibrantGreen,
                                            bevelWidth = 1.5.dp
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = deviceIconForType(device.type),
                                        contentDescription = device.typeLabelRu,
                                        tint = if (isCurrent) VibrantGreen else Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = device.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isCurrent) VibrantGreen else Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = buildString {
                                        append(device.typeLabelRu)
                                        if (isCurrent) append(" • Текущая сессия")
                                        device.volumePercent?.let { append(" • $it%") }
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Активно",
                                        tint = VibrantGreen,
                                        modifier = Modifier.size(22.dp)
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

private fun deviceIconForType(type: String): ImageVector = when (type.lowercase()) {
    "smartphone" -> Icons.Rounded.Smartphone
    "computer" -> Icons.Rounded.Computer
    "tablet" -> Icons.Rounded.TabletAndroid
    "speaker" -> Icons.Rounded.Speaker
    "tv" -> Icons.Rounded.Tv
    else -> Icons.Rounded.DevicesOther
}
