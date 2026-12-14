package com.example.musicplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import com.example.musicplayer.domain.model.AppThemeMode

private val MinecraftDeepslateColorScheme = darkColorScheme(
    primary = VibrantGreen,
    onPrimary = OnAccentBlack,
    primaryContainer = VibrantGreenDark,
    onPrimaryContainer = TextPrimary,
    secondary = McDiamond,
    onSecondary = OnAccentBlack,
    tertiary = McEnchantPurple,
    onTertiary = TextPrimary,
    background = DeepBlack,
    onBackground = TextPrimary,
    surface = ElevatedDark,
    onSurface = TextPrimary,
    surfaceVariant = CardDark,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = DeepBlack,
    surfaceContainerLow = ElevatedDark,
    surfaceContainer = CardDark,
    surfaceContainerHigh = CardHighlight,
    outline = DividerDark,
    outlineVariant = McBevelDark,
    error = ErrorRed,
    onError = TextPrimary
)

private val MinecraftObsidianColorScheme = MinecraftDeepslateColorScheme.copy(
    primary = McEnchantPurple,
    secondary = McDiamond,
    background = PureBlack,
    surface = AmoledSurface,
    surfaceVariant = AmoledCard,
    surfaceContainerLowest = PureBlack,
    surfaceContainerLow = AmoledSurface,
    surfaceContainer = AmoledCard
)

private val MinecraftForestColorScheme = MinecraftDeepslateColorScheme.copy(
    primary = McGrassTop,
    secondary = VibrantGreen,
    background = ForestBackground,
    surface = ForestSurface,
    surfaceVariant = ForestCard,
    surfaceContainerLowest = ForestBackground,
    surfaceContainerLow = ForestSurface,
    surfaceContainer = ForestCard
)

@Composable
fun IntelligentMusicPlayerTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK_SPOTIFY,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        AppThemeMode.DARK_SPOTIFY -> MinecraftDeepslateColorScheme
        AppThemeMode.AMOLED_BLACK -> MinecraftObsidianColorScheme
        AppThemeMode.DARK_FOREST -> MinecraftForestColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PulseTypography,
        shapes = PulseShapes,
        content = content
    )
}
