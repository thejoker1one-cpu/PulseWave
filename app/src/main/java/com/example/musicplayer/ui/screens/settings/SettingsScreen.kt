package com.example.musicplayer.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.musicplayer.BuildConfig
import com.example.musicplayer.R
import com.example.musicplayer.data.remote.SpotifyAuthUiState
import com.example.musicplayer.domain.model.AppLanguage
import com.example.musicplayer.domain.model.AppSettings
import com.example.musicplayer.domain.model.AppThemeMode
import com.example.musicplayer.domain.model.CoverQuality
import com.example.musicplayer.domain.model.SpotifyDevice
import com.example.musicplayer.ui.components.ScreenTopBar
import com.example.musicplayer.ui.components.minecraftPanel
import com.example.musicplayer.ui.theme.ErrorRed
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen

/**
 * 09. НАСТРОЙКИ — Theme, Language, Appearance, Player behavior, Spotify Connection settings,
 * Auto-connect toggle, App info, and Privacy Policy.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    spotifyAuthState: SpotifyAuthUiState = SpotifyAuthUiState(),
    activeDevice: SpotifyDevice? = null,
    onLanguageSelected: (AppLanguage) -> Unit,
    onThemeSelected: (AppThemeMode) -> Unit,
    onCoverQualitySelected: (CoverQuality) -> Unit = {},
    onAutoPlayChanged: (Boolean) -> Unit = {},
    onSmartNextChanged: (Boolean) -> Unit = {},
    onNotificationsChanged: (Boolean) -> Unit = {},
    onAutoConnectSpotifyChanged: (Boolean) -> Unit = {},
    onMinecraftAmbientMusicChanged: (Boolean) -> Unit = {},
    onOpenDevices: () -> Unit = {},
    onConnectSpotify: () -> Unit = {},
    onDisconnectSpotify: () -> Unit = {},
    onBack: () -> Unit
) {
    var showPrivacyDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(
                title = stringResource(R.string.settings_title),
                onBackClick = onBack
            )
        }

        // Настройки подключения и Автоматическое подключение
        item {
            SettingsSectionCard(title = "Настройки подключения Spotify") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (spotifyAuthState.isConnected) {
                                spotifyAuthState.userDisplayName ?: "Spotify Premium"
                            } else {
                                "Не подключён"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (spotifyAuthState.isConnected) VibrantGreen else Color.White
                        )
                        Text(
                            text = if (spotifyAuthState.isConnected) {
                                spotifyAuthState.userProfile?.subscriptionLabel ?: "Подключён к Spotify API"
                            } else {
                                "Войдите для доступа к каталогу и управлению Spotify"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    if (spotifyAuthState.isConnected) {
                        OutlinedButton(
                            onClick = onDisconnectSpotify,
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text("Выйти", color = ErrorRed)
                        }
                    } else {
                        Button(
                            onClick = onConnectSpotify,
                            colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text("Войти", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Spacer(modifier = Modifier.height(8.dp))

                SettingsSwitchRow(
                    title = "Автоматическое подключение",
                    subtitle = "Восстанавливать сессию и устройства Spotify при запуске",
                    checked = settings.autoConnectSpotify,
                    onCheckedChange = onAutoConnectSpotifyChanged
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenDevices)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SpeakerGroup,
                        contentDescription = null,
                        tint = if (activeDevice != null) VibrantGreen else TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Устройства воспроизведения",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White
                        )
                        Text(
                            text = activeDevice?.let { "Активно: ${it.name}" } ?: "Выбрать устройство Spotify Connect",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (activeDevice != null) VibrantGreen else TextSecondary
                        )
                    }
                }
            }
        }

        // Тема оформления и Внешний вид
        item {
            SettingsSectionCard(title = "Тема оформления и внешний вид") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        val label = when (mode) {
                            AppThemeMode.DARK_SPOTIFY -> "Пиксельный: Сланец"
                            AppThemeMode.AMOLED_BLACK -> "Пиксельный: Обсидиан"
                            AppThemeMode.DARK_FOREST -> "Пиксельный: Лес"
                        }
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeSelected(mode) },
                            label = { Text(label) },
                            shape = RoundedCornerShape(2.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = OnAccentBlack
                            )
                        )
                    }
                }
            }
        }

        // Язык
        item {
            SettingsSectionCard(title = stringResource(R.string.settings_language)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.language == lang,
                            onClick = { onLanguageSelected(lang) },
                            label = { Text(lang.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VibrantGreen,
                                selectedLabelColor = OnAccentBlack
                            )
                        )
                    }
                }
            }
        }

        // Поведение плеера
        item {
            SettingsSectionCard(title = "Поведение плеера") {
                SettingsSwitchRow(
                    title = "Автопереход к следующему треку",
                    subtitle = "Продолжать воспроизведение очереди без пауз",
                    checked = settings.autoPlayEnabled,
                    onCheckedChange = onAutoPlayChanged
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = Color.White.copy(alpha = 0.08f)
                )
                SettingsSwitchRow(
                    title = "Уведомления плеера",
                    subtitle = "Отображать статус воспроизведения и таймера сна",
                    checked = settings.notificationsEnabled,
                    onCheckedChange = onNotificationsChanged
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = Color.White.copy(alpha = 0.08f)
                )
                SettingsSwitchRow(
                    title = "Пиксельная фоновая музыка",
                    subtitle = "Спокойное пианино в пиксельном стиле, когда плеер на паузе",
                    checked = settings.minecraftAmbientMusicEnabled,
                    onCheckedChange = onMinecraftAmbientMusicChanged
                )
            }
        }

        // Информация о приложении и Политика конфиденциальности
        item {
            SettingsSectionCard(title = stringResource(R.string.settings_about)) {
                Text(
                    text = "${stringResource(R.string.app_name)} • Spotify Remote v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.app_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showPrivacyDialog = true }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Policy,
                        contentDescription = null,
                        tint = VibrantGreen,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Политика конфиденциальности",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White
                        )
                        Text(
                            text = "Авторизация OAuth 2.0 PKCE и локальное хранение данных",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = Color(0xFF1E1E1E),
            title = {
                Text(
                    text = "Политика конфиденциальности",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "PulseWave использует официальный протокол Spotify OAuth 2.0 PKCE без передачи пароля приложению.\n\n" +
                        "• Токены доступа и настройки сохраняются локально в защищённом хранилище Android DataStore.\n" +
                        "• Избранное, история прослушиваний и плейлисты хранятся на устройстве в базе Room.\n" +
                        "• Приложение не передаёт персональные данные третьим сторонам и не ведёт скрытую аналитику.\n" +
                        "• Вы можете в любой момент выйти из аккаунта Spotify в профиле или настройках, полностью очистив токены сессии.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text("Понятно", color = VibrantGreen, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = Color.White)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = VibrantGreen
            )
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .fillMaxWidth()
            .minecraftPanel(
                backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                bevelWidth = 2.dp
            )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}
