package com.example.musicplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.musicplayer.data.remote.SpotifyAuthUiState
import com.example.musicplayer.domain.model.SpotifyDevice
import com.example.musicplayer.ui.theme.ErrorRed
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen

@Composable
fun SpotifyAvatarButton(
    onClick: () -> Unit,
    avatarUrl: String? = null,
    displayName: String? = null,
    modifier: Modifier = Modifier
) {
    // Pixel Art Square Beveled Avatar Frame
    Box(
        modifier = modifier
            .size(36.dp)
            .minecraftSlot(
                backgroundColor = Color(0xFF1A1D22),
                selected = true,
                accentColor = MaterialTheme.colorScheme.primary,
                bevelWidth = 1.5.dp
            )
            .clickable(onClick = onClick)
            .padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        if (!avatarUrl.isNullOrBlank()) {
            AlbumArtwork(
                title = displayName ?: "U",
                accentColorHex = 0xFF45E854,
                secondaryColorHex = 0xFF1D4D22,
                artworkUrl = avatarUrl,
                modifier = Modifier.size(30.dp),
                shape = RoundedCornerShape(0.dp),
                showMonogram = true
            )
        } else {
            MinecraftPixelBlockIcon(
                type = McBlockArtType.GRASS_BLOCK,
                size = 28.dp
            )
        }
    }
}

/**
 * Pure, authentic Spotify Profile Sheet opened from the top-left avatar.
 * Provides quick entry to Full User Profile, Spotify Connect Devices, Listening History,
 * Downloaded, Sleep Timer, and Settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyProfileSheet(
    spotifyAuthState: SpotifyAuthUiState = SpotifyAuthUiState(),
    activeDevice: SpotifyDevice? = null,
    downloadsCount: Int,
    isSleepTimerActive: Boolean,
    onDismiss: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onOpenDevices: () -> Unit = {},
    onConnectSpotify: () -> Unit = {},
    onDisconnectSpotify: () -> Unit = {},
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val profile = spotifyAuthState.userProfile

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 26.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onOpenProfile()
                    }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val avatarUrl = profile?.avatarUrl
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .minecraftSlot(selected = true, accentColor = MaterialTheme.colorScheme.primary)
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (!avatarUrl.isNullOrBlank()) {
                        AlbumArtwork(
                            title = profile.displayName,
                            accentColorHex = 0xFF45E854,
                            secondaryColorHex = 0xFF0D4A22,
                            artworkUrl = avatarUrl,
                            modifier = Modifier.size(44.dp),
                            shape = RoundedCornerShape(0.dp),
                            showMonogram = true
                        )
                    } else {
                        MinecraftPixelBlockIcon(type = McBlockArtType.GRASS_BLOCK, size = 42.dp)
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = spotifyAuthState.userDisplayName?.takeIf { spotifyAuthState.isConnected } ?: "PulseWave",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = if (spotifyAuthState.isConnected) {
                            "${profile?.subscriptionLabel ?: "Spotify Premium"} • Открыть профиль"
                        } else {
                            "Просмотреть профиль"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (spotifyAuthState.isConnected) VibrantGreen else TextSecondary
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = Color.White.copy(alpha = 0.08f)
            )

            ProfileMenuRow(
                icon = Icons.Rounded.AccountCircle,
                title = "Профиль пользователя",
                onClick = { onDismiss(); onOpenProfile() }
            )

            ProfileMenuRow(
                icon = Icons.Rounded.SpeakerGroup,
                title = if (activeDevice != null) "Устройства • ${activeDevice.name}" else "Устройства Spotify Connect",
                tint = if (activeDevice != null) VibrantGreen else Color.White,
                onClick = { onDismiss(); onOpenDevices() }
            )

            if (spotifyAuthState.isClientConfigured) {
                if (!spotifyAuthState.isConnected) {
                    ProfileMenuRow(
                        icon = Icons.Rounded.Person,
                        title = "Войти в Spotify",
                        tint = VibrantGreen,
                        onClick = { onDismiss(); onConnectSpotify() }
                    )
                } else {
                    ProfileMenuRow(
                        icon = Icons.Rounded.Person,
                        title = "Выйти из Spotify",
                        tint = ErrorRed,
                        onClick = { onDismiss(); onDisconnectSpotify() }
                    )
                }
            }

            ProfileMenuRow(
                icon = Icons.Rounded.History,
                title = "Недавно прослушано",
                onClick = { onDismiss(); onOpenHistory() }
            )
            ProfileMenuRow(
                icon = Icons.Rounded.DownloadForOffline,
                title = if (downloadsCount > 0) "Скачанные ($downloadsCount)" else "Скачанные",
                onClick = { onDismiss(); onOpenDownloads() }
            )
            ProfileMenuRow(
                icon = Icons.Rounded.Bedtime,
                title = if (isSleepTimerActive) "Таймер сна (активен)" else "Таймер сна",
                tint = if (isSleepTimerActive) VibrantGreen else Color.White,
                onClick = { onDismiss(); onOpenSleepTimer() }
            )
            ProfileMenuRow(
                icon = Icons.Rounded.Settings,
                title = "Настройки и конфиденциальность",
                onClick = { onDismiss(); onOpenSettings() }
            )
        }
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = tint
        )
    }
}
