package com.example.musicplayer.ui.screens.profile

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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.musicplayer.domain.model.Playlist
import com.example.musicplayer.domain.model.SpotifyRemotePlaylist
import com.example.musicplayer.ui.MainUiState
import com.example.musicplayer.ui.components.AlbumArtwork
import com.example.musicplayer.ui.components.ArtistCircleCard
import com.example.musicplayer.ui.components.McBlockArtType
import com.example.musicplayer.ui.components.MinecraftPixelBlockIcon
import com.example.musicplayer.ui.components.ScreenTopBar
import com.example.musicplayer.ui.components.SectionHeader
import com.example.musicplayer.ui.components.minecraftPanel
import com.example.musicplayer.ui.components.minecraftSlot
import com.example.musicplayer.ui.theme.ErrorRed
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen

/**
 * 08. ПРОФИЛЬ ПОЛЬЗОВАТЕЛЯ — Dedicated Spotify User Profile screen.
 * Displays avatar, display name, account details (email, country, followers), subscription badge,
 * saved/followed artists, playlists, active device shortcut, and Sign Out / Sign In action.
 */
@Composable
fun ProfileScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onConnectSpotify: () -> Unit,
    onDisconnectSpotify: () -> Unit,
    onOpenDevices: () -> Unit,
    onArtistClick: (String) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onRemotePlaylistClick: (SpotifyRemotePlaylist) -> Unit
) {
    val auth = uiState.spotifyAuthState
    val profile = auth.userProfile
    val savedArtists = uiState.followedArtists.ifEmpty { uiState.artists }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            ScreenTopBar(title = "Профиль", onBackClick = onBack)
        }

        // Hero Header: Minecraft Player-Head Avatar + Name + Subscription Tier Badge
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(VibrantGreen.copy(alpha = 0.20f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val avatarUrl = profile?.avatarUrl
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .minecraftSlot(
                            backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                            selected = auth.isConnected,
                            accentColor = VibrantGreen,
                            bevelWidth = 3.dp
                        )
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (!avatarUrl.isNullOrBlank()) {
                        AlbumArtwork(
                            title = profile.displayName,
                            accentColorHex = 0xFF45E854,
                            secondaryColorHex = 0xFF1D2026,
                            artworkUrl = avatarUrl,
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(0.dp),
                            showMonogram = true
                        )
                    } else {
                        MinecraftPixelBlockIcon(
                            type = McBlockArtType.GRASS_BLOCK,
                            size = 84.dp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = auth.userDisplayName?.takeIf { auth.isConnected } ?: "Игрок PulseWave",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .minecraftSlot(
                            backgroundColor = if (auth.isConnected) VibrantGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                            selected = auth.isConnected,
                            accentColor = VibrantGreen,
                            bevelWidth = 1.5.dp
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (auth.isConnected) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = VibrantGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = if (auth.isConnected) {
                                profile?.subscriptionLabel ?: "Spotify Premium"
                            } else {
                                "Аккаунт Spotify не подключён"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (auth.isConnected) VibrantGreen else TextSecondary
                        )
                    }
                }
            }
        }

        // Account Info & Subscription Details Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .minecraftPanel(backgroundColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Информация аккаунта",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    AccountInfoRow("Статус", if (auth.isConnected) "Подключён к Spotify" else "Не авторизован")
                    AccountInfoRow("Подписка", profile?.subscriptionLabel ?: if (auth.isConnected) "Spotify Premium" else "—")
                    profile?.email?.let { AccountInfoRow("Email", it) }
                    profile?.country?.let { AccountInfoRow("Регион", it) }
                    if ((profile?.followersCount ?: 0) > 0) {
                        AccountInfoRow("Подписчики", "${profile?.followersCount}")
                    }
                    AccountInfoRow(
                        "Активное устройство",
                        uiState.playbackState.activeDevice?.name ?: "Не выбрано"
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenDevices,
                            shape = RoundedCornerShape(2.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.SpeakerGroup, contentDescription = null, tint = VibrantGreen, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Устройства", color = Color.White)
                        }
                        if (auth.isConnected) {
                            OutlinedButton(
                                onClick = onDisconnectSpotify,
                                shape = RoundedCornerShape(2.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Выйти", color = ErrorRed)
                            }
                        } else {
                            Button(
                                onClick = onConnectSpotify,
                                colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                                shape = RoundedCornerShape(2.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Войти", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Saved / Followed Artists
        if (savedArtists.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                SectionHeader(title = "Сохранённые исполнители")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(savedArtists.take(15), key = { "prof_art_${it.id}" }) { artist ->
                        ArtistCircleCard(
                            artist = artist,
                            onClick = { onArtistClick(artist.id) }
                        )
                    }
                }
            }
        }

        // Playlists (Spotify + Local)
        if (uiState.spotifyUserPlaylists.isNotEmpty() || uiState.userPlaylists.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(10.dp))
                SectionHeader(title = "Плейлисты")
            }

            items(uiState.spotifyUserPlaylists, key = { "prof_rpl_${it.id}" }) { pl ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onRemotePlaylistClick(pl) }
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AlbumArtwork(
                        title = pl.name,
                        accentColorHex = pl.accentColorHex,
                        secondaryColorHex = 0xFF181818,
                        artworkUrl = pl.artworkUrl,
                        modifier = Modifier.size(54.dp),
                        shape = RoundedCornerShape(6.dp),
                        iconSize = 22.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pl.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Spotify • ${pl.trackCount} тр.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }

            items(uiState.userPlaylists, key = { "prof_lpl_${it.id}" }) { pl ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlaylistClick(pl) }
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(pl.coverColorHex).copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pl.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Мой плейлист • ${pl.trackIds.size} тр.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
