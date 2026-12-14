package com.example.musicplayer.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import com.example.musicplayer.ui.navigation.BottomNavTab
import com.example.musicplayer.ui.theme.McBevelDark
import com.example.musicplayer.ui.theme.McBevelLight
import com.example.musicplayer.ui.theme.McDiamond
import com.example.musicplayer.ui.theme.McDirtBrown
import com.example.musicplayer.ui.theme.McEnchantPurple
import com.example.musicplayer.ui.theme.McGold
import com.example.musicplayer.ui.theme.McGrassTop
import com.example.musicplayer.ui.theme.McOakWood
import com.example.musicplayer.ui.theme.McPixelBorder
import com.example.musicplayer.ui.theme.McRedstone
import com.example.musicplayer.ui.theme.McXpGreen
import com.example.musicplayer.ui.theme.McXpTrack
import com.example.musicplayer.ui.theme.TextMuted
import com.example.musicplayer.ui.theme.VibrantGreen

/**
 * Raised 3D Minecraft GUI Stone / Inventory Panel with crisp black outer pixel border,
 * bright top-left highlight bevel, and dark bottom-right shadow bevel.
 */
fun Modifier.minecraftPanel(
    backgroundColor: Color = Color(0xFF272A30),
    lightBevel: Color = McBevelLight,
    darkBevel: Color = McBevelDark,
    outerBorder: Color = McPixelBorder,
    bevelWidth: Dp = 2.dp
): Modifier = this.drawBehind {
    val bw = bevelWidth.toPx()
    val w = size.width
    val h = size.height

    // Outer pixel outline
    drawRect(color = outerBorder)
    // Main inner fill
    drawRect(
        color = backgroundColor,
        topLeft = Offset(bw, bw),
        size = Size((w - bw * 2).coerceAtLeast(0f), (h - bw * 2).coerceAtLeast(0f))
    )
    // Top highlight bevel
    drawRect(
        color = lightBevel,
        topLeft = Offset(bw, bw),
        size = Size((w - bw * 2).coerceAtLeast(0f), bw)
    )
    // Left highlight bevel
    drawRect(
        color = lightBevel,
        topLeft = Offset(bw, bw),
        size = Size(bw, (h - bw * 2).coerceAtLeast(0f))
    )
    // Bottom shadow bevel
    drawRect(
        color = darkBevel,
        topLeft = Offset(bw, (h - bw * 2).coerceAtLeast(0f)),
        size = Size((w - bw * 2).coerceAtLeast(0f), bw)
    )
    // Right shadow bevel
    drawRect(
        color = darkBevel,
        topLeft = Offset((w - bw * 2).coerceAtLeast(0f), bw),
        size = Size(bw, (h - bw * 2).coerceAtLeast(0f))
    )
}

/**
 * Recessed 3D Minecraft Inventory / Hotbar Slot.
 * When [selected] is true, wraps the slot in the iconic glowing raised selector rim!
 */
fun Modifier.minecraftSlot(
    backgroundColor: Color = Color(0xFF1D1F24),
    selected: Boolean = false,
    accentColor: Color = VibrantGreen,
    bevelWidth: Dp = 2.dp
): Modifier = this.drawBehind {
    val bw = bevelWidth.toPx()
    val w = size.width
    val h = size.height

    if (selected) {
        drawRect(color = McPixelBorder)
        drawRect(
            color = accentColor,
            topLeft = Offset(bw * 0.5f, bw * 0.5f),
            size = Size((w - bw).coerceAtLeast(0f), (h - bw).coerceAtLeast(0f))
        )
        // Opaque dark interior backing prevents translucent backgroundColor from turning the whole slot solid accentColor
        drawRect(
            color = Color(0xFF16191F),
            topLeft = Offset(bw * 1.5f, bw * 1.5f),
            size = Size((w - bw * 3).coerceAtLeast(0f), (h - bw * 3).coerceAtLeast(0f))
        )
        drawRect(
            color = backgroundColor,
            topLeft = Offset(bw * 1.5f, bw * 1.5f),
            size = Size((w - bw * 3).coerceAtLeast(0f), (h - bw * 3).coerceAtLeast(0f))
        )
    } else {
        drawRect(color = McPixelBorder)
        drawRect(
            color = backgroundColor,
            topLeft = Offset(bw, bw),
            size = Size((w - bw * 2).coerceAtLeast(0f), (h - bw * 2).coerceAtLeast(0f))
        )
        // Recessed top & left shadow
        drawRect(color = McBevelDark, topLeft = Offset(bw, bw), size = Size((w - bw * 2).coerceAtLeast(0f), bw))
        drawRect(color = McBevelDark, topLeft = Offset(bw, bw), size = Size(bw, (h - bw * 2).coerceAtLeast(0f)))
        // Subtle bottom & right rim
        drawRect(color = McBevelLight.copy(alpha = 0.45f), topLeft = Offset(bw, (h - bw * 2).coerceAtLeast(0f)), size = Size((w - bw * 2).coerceAtLeast(0f), bw))
        drawRect(color = McBevelLight.copy(alpha = 0.45f), topLeft = Offset((w - bw * 2).coerceAtLeast(0f), bw), size = Size(bw, (h - bw * 2).coerceAtLeast(0f)))
    }
}

/**
 * Subtle tiled Minecraft Deepslate / Stone pixel-grid backdrop that respects the active theme color.
 */
fun Modifier.minecraftStoneBackground(baseColor: Color): Modifier = this.drawBehind {
    drawRect(color = baseColor)
    val tile = 24.dp.toPx()
    val cols = (size.width / tile).toInt() + 1
    val rows = (size.height / tile).toInt() + 1
    for (r in 0..rows) {
        for (c in 0..cols) {
            val hash = ((r * 31 + c * 17) and 7)
            val tint = when (hash) {
                0, 3 -> Color.White.copy(alpha = 0.025f)
                1, 5 -> Color.Black.copy(alpha = 0.06f)
                else -> Color.Transparent
            }
            if (tint != Color.Transparent) {
                drawRect(
                    color = tint,
                    topLeft = Offset(c * tile, r * tile),
                    size = Size(tile, tile)
                )
            }
        }
    }
}

/**
 * Iconic Minecraft Experience (XP) Bar with crisp black pixel outline, glowing #80FF20 fill,
 * specular highlight strip, and segmented vertical notches!
 */
@Composable
fun MinecraftXpProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    segments: Int = 18,
    fillColor: Color = McXpGreen
) {
    val clamped = progress.coerceIn(0f, 1f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val border = 1.5.dp.toPx()
        val innerW = (size.width - border * 2).coerceAtLeast(0f)
        val innerH = (size.height - border * 2).coerceAtLeast(0f)

        // Black pixel border
        drawRect(color = McPixelBorder)
        // Dark moss empty track
        drawRect(
            color = McXpTrack,
            topLeft = Offset(border, border),
            size = Size(innerW, innerH)
        )
        // Glowing XP fill
        val fillW = innerW * clamped
        if (fillW > 0f) {
            drawRect(
                color = fillColor,
                topLeft = Offset(border, border),
                size = Size(fillW, innerH)
            )
            // Bright top pixel highlight
            drawRect(
                color = Color.White.copy(alpha = 0.35f),
                topLeft = Offset(border, border),
                size = Size(fillW, (innerH * 0.30f).coerceAtLeast(1f))
            )
        }
        // Iconic vertical XP bar notches
        val segStep = innerW / segments.coerceAtLeast(1)
        for (i in 1 until segments) {
            val x = border + segStep * i
            drawRect(
                color = McPixelBorder.copy(alpha = 0.72f),
                topLeft = Offset(x, border),
                size = Size(1.dp.toPx(), innerH)
            )
        }
    }
}

/**
 * Authentic Minecraft 4-Slot Hotbar Bottom Navigation!
 */
@Composable
fun MinecraftHotbarNav(
    currentDestination: NavDestination?,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val accent = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(surfaceColor)
            .navigationBarsPadding()
    ) {
        // Subtle 2dp Grass / Emerald pixel trim along top of hotbar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(accent.copy(alpha = 0.65f))
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavTab.entries.forEach { tab ->
                val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .minecraftSlot(
                            backgroundColor = if (selected) MaterialTheme.colorScheme.surfaceVariant else Color(0xFF191B20),
                            selected = selected,
                            accentColor = accent,
                            bevelWidth = 2.dp
                        )
                        .clickable { onSelectTab(tab.route) }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = stringResource(tab.labelRes),
                            tint = if (selected) accent else TextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                            ),
                            color = if (selected) Color.White else TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

enum class McBlockArtType {
    GRASS_BLOCK,
    REDSTONE_HEART,
    EMERALD_CHEST,
    ENCHANTING_TABLE,
    JUKEBOX
}

/**
 * Pure Canvas crisp pixel-art Minecraft block icons (zero external drawable dependencies!).
 */
@Composable
fun MinecraftPixelBlockIcon(
    type: McBlockArtType,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val u = this.size.minDimension / 8f
        fun px(x: Int, y: Int, w: Int = 1, h: Int = 1, color: Color) {
            drawRect(
                color = color,
                topLeft = Offset(x * u, y * u),
                size = Size(w * u + 0.5f, h * u + 0.5f)
            )
        }

        when (type) {
            McBlockArtType.GRASS_BLOCK -> {
                px(0, 0, 8, 8, McDirtBrown)
                px(1, 4, 1, 1, Color(0xFF543925))
                px(5, 5, 2, 1, Color(0xFF543925))
                px(2, 6, 1, 1, Color(0xFF8A6242))
                px(6, 3, 1, 1, Color(0xFF8A6242))
                // Grass layer + pixel overhang
                px(0, 0, 8, 2, McGrassTop)
                px(0, 2, 2, 1, McGrassTop)
                px(3, 2, 2, 1, McGrassTop)
                px(6, 2, 2, 1, McGrassTop)
                px(1, 0, 2, 1, Color(0xFF72D44C))
                px(5, 1, 2, 1, Color(0xFF429127))
            }

            McBlockArtType.REDSTONE_HEART -> {
                // Iconic Minecraft Survival 8x8 Pixel Heart
                val border = Color(0xFF1A0507)
                val fill = McRedstone
                val dark = Color(0xFFB31414)
                val shine = Color(0xFFFFB3B0)
                px(1, 1, 2, 1, border); px(5, 1, 2, 1, border)
                px(0, 2, 1, 2, border); px(3, 2, 2, 1, border); px(7, 2, 1, 2, border)
                px(1, 4, 1, 1, border); px(6, 4, 1, 1, border)
                px(2, 5, 1, 1, border); px(5, 5, 1, 1, border)
                px(3, 6, 2, 1, border)
                // Inner bright heart fill
                px(1, 2, 2, 2, fill); px(5, 2, 2, 2, fill)
                px(2, 3, 4, 2, fill); px(3, 5, 2, 1, dark)
                px(5, 3, 1, 2, dark); px(4, 4, 2, 1, dark)
                px(1, 2, 1, 1, shine)
            }

            McBlockArtType.EMERALD_CHEST -> {
                // Minecraft Chest with Emerald Gem Latch
                px(0, 0, 8, 8, McPixelBorder)
                px(1, 1, 6, 6, McOakWood)
                px(1, 1, 6, 2, Color(0xFFA87B4A))
                px(1, 3, 6, 1, Color(0xFF4B331E))
                px(3, 2, 2, 3, VibrantGreen)
                px(3, 2, 1, 1, Color(0xFFA6FFAA))
            }

            McBlockArtType.ENCHANTING_TABLE -> {
                // Obsidian base + Red cloth + Diamond corners + Enchanted book
                px(0, 4, 8, 4, Color(0xFF1A1426))
                px(1, 5, 2, 2, Color(0xFF2D2244))
                px(5, 5, 2, 1, Color(0xFF2D2244))
                px(0, 3, 8, 1, Color(0xFFC62828))
                px(0, 3, 1, 2, McDiamond)
                px(7, 3, 1, 2, McDiamond)
                // Floating glowing book
                px(2, 0, 4, 2, McGold)
                px(3, 0, 2, 2, Color(0xFFFFF5D6))
                px(3, 1, 2, 1, McEnchantPurple)
            }

            McBlockArtType.JUKEBOX -> {
                px(0, 0, 8, 8, Color(0xFF6B4226))
                px(1, 1, 6, 6, Color(0xFF8A5836))
                px(1, 3, 6, 1, Color(0xFF52321C))
                px(1, 5, 6, 1, Color(0xFF52321C))
                // Top dark vinyl disc slot
                px(2, 1, 4, 1, McPixelBorder)
                px(3, 1, 2, 1, McDiamond)
            }
        }
    }
}

/**
 * Animated floating pixel music notes hovering above the Jukebox cover in PlayerScreen!
 */
@Composable
fun MinecraftFloatingNotesOverlay(
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    if (!isPlaying) return
    val infiniteTransition = rememberInfiniteTransition(label = "mc_notes")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "mc_note_phase"
    )

    Canvas(modifier = modifier) {
        val noteColors = listOf(VibrantGreen, McDiamond, McEnchantPurple, McGold)
        for (i in 0..3) {
            val localP = (phase + i * 0.25f) % 1f
            val alpha = if (localP < 0.2f) localP / 0.2f else (1f - localP) / 0.8f
            val x = size.width * (0.16f + i * 0.22f)
            val y = size.height * (0.88f - localP * 0.78f)
            val px = 4.dp.toPx()
            val c = noteColors[i].copy(alpha = alpha.coerceIn(0f, 1f) * 0.9f)
            // Pixel eighth note ♪
            drawRect(color = c, topLeft = Offset(x, y), size = Size(px * 2, px * 1.6f))
            drawRect(color = c, topLeft = Offset(x + px * 1.4f, y - px * 3.2f), size = Size(px * 0.9f, px * 3.8f))
            drawRect(color = c, topLeft = Offset(x + px * 1.4f, y - px * 3.2f), size = Size(px * 2.2f, px))
        }
    }
}
