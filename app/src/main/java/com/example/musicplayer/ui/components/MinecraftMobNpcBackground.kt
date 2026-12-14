package com.example.musicplayer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/**
 * Full-screen living pixel-art meadow background layer for HomeScreen.
 * Renders original autonomous pixel-art animals (Fox, Cat, Wolf, Owl, Rabbit, Sheep, Frog, Bee)
 * strolling, idling, grazing, hopping, and fluttering behind the Home feed.
 */
@Composable
fun MinecraftMobNpcBackground(
    modifier: Modifier = Modifier,
    mobAlpha: Float = 0.62f
) {
    val world = remember { MinecraftNpcWorld() }
    var frameTick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(world) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    world.step(dt)
                    frameTick++
                }
                lastNanos = now
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        val w = size.width
        val h = size.height
        val unit = 3.2.dp.toPx()

        // 1. Slow-drifting blocky white pixel clouds in upper sky
        world.clouds.forEach { cloud ->
            val cx = cloud.x * w
            val cy = cloud.y * h
            val cw = cloud.widthFrac * w
            val ch = cloud.heightFrac * h
            drawRect(
                color = Color.White.copy(alpha = 0.08f),
                topLeft = Offset(cx, cy),
                size = Size(cw, ch)
            )
            drawRect(
                color = Color.White.copy(alpha = 0.04f),
                topLeft = Offset(cx + unit, cy + ch * 0.65f),
                size = Size((cw - unit * 2).coerceAtLeast(0f), ch * 0.35f)
            )
        }

        // 2. Subtle pixel grass & soil band along bottom edge
        val grassStride = 16.dp.toPx()
        val grassY = h * 0.92f
        val cols = (w / grassStride).toInt() + 1
        for (c in 0..cols) {
            val bump = if ((c * 7) % 3 == 0) 4.dp.toPx() else 0f
            drawRect(
                color = Color(0xFF45A832).copy(alpha = 0.14f),
                topLeft = Offset(c * grassStride, grassY - bump),
                size = Size(grassStride + 1f, 5.dp.toPx() + bump)
            )
            drawRect(
                color = Color(0xFF6B4C35).copy(alpha = 0.14f),
                topLeft = Offset(c * grassStride, grassY + 5.dp.toPx()),
                size = Size(grassStride + 1f, h - grassY)
            )
        }

        // 3. Draw pixel creatures sorted back-to-front by Y depth
        val sortedMobs = world.mobs.sortedBy { it.y }
        for (mob in sortedMobs) {
            val mx = mob.x * w
            val my = mob.y * h
            val jumpPx = mob.jumpOffset * h * 0.38f
            val u = unit * mob.scale
            val swing = if (mob.state == NpcBehaviorState.WALKING) {
                sin(mob.walkCycle.toDouble()).toFloat()
            } else {
                0f
            }

            // Ground shadow under each creature
            val shadowScale = (1f - mob.jumpOffset * 2.2f).coerceIn(0.45f, 1f)
            val shadowW = u * 9.5f * shadowScale
            val shadowH = u * 2.2f * shadowScale
            drawRect(
                color = Color.Black.copy(alpha = 0.32f * mobAlpha * shadowScale),
                topLeft = Offset(mx - shadowW * 0.5f, my - shadowH * 0.5f),
                size = Size(shadowW, shadowH)
            )

            val drawY = my - jumpPx
            when (mob.type) {
                MinecraftMobType.FOX -> drawPixelFox(mx, drawY, u, mob, swing, mobAlpha)
                MinecraftMobType.CAT -> drawPixelCat(mx, drawY, u, mob, swing, mobAlpha)
                MinecraftMobType.WOLF -> drawPixelWolf(mx, drawY, u, mob, swing, mobAlpha)
                MinecraftMobType.OWL -> drawPixelOwl(mx, drawY, u, mob, swing, mobAlpha)
                MinecraftMobType.RABBIT -> drawPixelRabbit(mx, drawY, u, mob, swing, mobAlpha)
                MinecraftMobType.SHEEP -> drawPixelSheep(mx, drawY, u, mob, swing, mobAlpha)
                MinecraftMobType.FROG -> drawPixelFrog(mx, drawY, u, mob, mobAlpha)
                MinecraftMobType.BEE -> drawPixelBee(mx, drawY, u, mob, mobAlpha)
            }
        }

        // 4. Floating pixel particles (starlight sparkles, frog splash droplets, grass crumbs)
        for (p in world.particles) {
            val frac = (p.life / p.maxLife).coerceIn(0f, 1f)
            val ps = unit * 1.4f * p.sizeUnits * frac
            drawRect(
                color = Color(p.colorArgb).copy(alpha = frac * mobAlpha * 1.25f),
                topLeft = Offset(p.x * w - ps * 0.5f, p.y * h - ps * 0.5f),
                size = Size(ps, ps)
            )
        }
    }
}

private fun DrawScope.px(
    cx: Float,
    cy: Float,
    u: Float,
    gx: Float,
    gy: Float,
    gw: Float,
    gh: Float,
    color: Color,
    alpha: Float
) {
    drawRect(
        color = color.copy(alpha = color.alpha * alpha),
        topLeft = Offset(cx + gx * u, cy + gy * u),
        size = Size(gw * u + 0.6f, gh * u + 0.6f)
    )
}

/** Original pixel-art orange fox with fluffy white-tipped tail and friendly blinking eyes. */
private fun DrawScope.drawPixelFox(
    cx: Float,
    feetY: Float,
    u: Float,
    mob: MinecraftNpcMob,
    swing: Float,
    alpha: Float
) {
    val legShift = swing * 1.1f
    val orange = Color(0xFFE87A2A)
    val darkOrange = Color(0xFFB85418)
    val cream = Color(0xFFF6EFE6)
    val dark = Color(0xFF1D1B1A)

    // 4 dark-pawed legs
    px(cx, feetY, u, -4.2f + legShift, -4.0f, 1.8f, 4.0f, dark, alpha)
    px(cx, feetY, u, -1.2f - legShift, -4.0f, 1.8f, 4.0f, dark, alpha)
    px(cx, feetY, u, 1.4f + legShift, -4.0f, 1.8f, 4.0f, dark, alpha)
    px(cx, feetY, u, 3.4f - legShift, -4.0f, 1.8f, 4.0f, dark, alpha)

    // Fluffy white-tipped tail
    val tailX = if (mob.facingRight) -9.5f else 5.2f
    val tailBob = sin((mob.lookPhase * 2.2f).toDouble()).toFloat() * 0.5f
    px(cx, feetY, u, tailX, -8.5f + tailBob, 4.6f, 2.8f, orange, alpha)
    val tipX = if (mob.facingRight) tailX else tailX + 2.6f
    px(cx, feetY, u, tipX, -8.5f + tailBob, 2.0f, 2.8f, cream, alpha)

    // Torso
    px(cx, feetY, u, -5.2f, -9.8f, 10.4f, 6.0f, orange, alpha)
    px(cx, feetY, u, -3.5f, -5.5f, 7.0f, 1.8f, cream, alpha)

    // Head + pointy pixel ears
    val hx = if (mob.facingRight) 3.0f else -8.2f
    val hy = -13.6f
    px(cx, feetY, u, hx, hy, 5.2f, 4.8f, orange, alpha)
    px(cx, feetY, u, hx + 0.4f, hy - 1.8f, 1.5f, 1.8f, darkOrange, alpha)
    px(cx, feetY, u, hx + 3.3f, hy - 1.8f, 1.5f, 1.8f, darkOrange, alpha)
    // Cream cheeks + dark nose
    px(cx, feetY, u, hx + 0.4f, hy + 2.8f, 4.4f, 2.0f, cream, alpha)
    val noseX = if (mob.facingRight) hx + 4.4f else hx - 0.8f
    px(cx, feetY, u, noseX, hy + 2.8f, 1.6f, 1.3f, dark, alpha)

    // Friendly blinking eyes
    val isBlinking = mob.specialTimer < 0f
    val eyeX = hx + if (mob.facingRight) 2.2f else 1.2f
    if (isBlinking) {
        px(cx, feetY, u, eyeX, hy + 1.8f, 1.8f, 0.6f, dark, alpha)
    } else {
        px(cx, feetY, u, eyeX, hy + 1.4f, 1.6f, 1.3f, dark, alpha)
        px(cx, feetY, u, eyeX + 0.3f, hy + 1.4f, 0.6f, 0.6f, Color.White, alpha)
    }
}

/** Original cozy pixel-art cat with perked ears and upright curling tail. */
private fun DrawScope.drawPixelCat(
    cx: Float,
    feetY: Float,
    u: Float,
    mob: MinecraftNpcMob,
    swing: Float,
    alpha: Float
) {
    val legShift = swing * 1.1f
    val fur = Color(0xFF8D99AE)
    val stripe = Color(0xFF5C677D)
    val belly = Color(0xFFE2E8F0)
    val eye = Color(0xFF4ADE80)
    val dark = Color(0xFF1E293B)

    // 4 nimble legs
    px(cx, feetY, u, -3.8f + legShift, -3.8f, 1.6f, 3.8f, belly, alpha)
    px(cx, feetY, u, -1.0f - legShift, -3.8f, 1.6f, 3.8f, fur, alpha)
    px(cx, feetY, u, 1.4f + legShift, -3.8f, 1.6f, 3.8f, belly, alpha)
    px(cx, feetY, u, 3.2f - legShift, -3.8f, 1.6f, 3.8f, fur, alpha)

    // Upright swinging cat tail
    val tailX = if (mob.facingRight) -6.2f else 4.8f
    val tailSway = sin((mob.lookPhase * 2.8f).toDouble()).toFloat() * 0.7f
    px(cx, feetY, u, tailX + tailSway, -13.5f, 1.5f, 6.2f, stripe, alpha)

    // Sleek striped body
    px(cx, feetY, u, -4.8f, -9.2f, 9.6f, 5.6f, fur, alpha)
    px(cx, feetY, u, -2.5f, -9.2f, 1.4f, 3.2f, stripe, alpha)
    px(cx, feetY, u, 0.5f, -9.2f, 1.4f, 3.2f, stripe, alpha)

    // Head with triangle pixel ears
    val hx = if (mob.facingRight) 2.8f else -7.8f
    val hy = -13.4f
    px(cx, feetY, u, hx, hy, 5.0f, 4.8f, fur, alpha)
    px(cx, feetY, u, hx + 0.3f, hy - 1.6f, 1.4f, 1.6f, stripe, alpha)
    px(cx, feetY, u, hx + 3.3f, hy - 1.6f, 1.4f, 1.6f, stripe, alpha)

    // Bright green pixel cat eyes & pink nose
    val eyeX = hx + if (mob.facingRight) 2.4f else 0.9f
    px(cx, feetY, u, eyeX, hy + 1.5f, 1.7f, 1.3f, eye, alpha)
    px(cx, feetY, u, eyeX + 0.5f, hy + 1.5f, 0.7f, 1.3f, dark, alpha)
    px(cx, feetY, u, hx + if (mob.facingRight) 4.0f else 0.2f, hy + 3.0f, 1.0f, 0.9f, Color(0xFFF4A2B8), alpha)
}

/** Original friendly pixel-art wolf pup with emerald collar. */
private fun DrawScope.drawPixelWolf(
    cx: Float,
    feetY: Float,
    u: Float,
    mob: MinecraftNpcMob,
    swing: Float,
    alpha: Float
) {
    val legShift = swing * 1.2f
    val coat = Color(0xFFD5D9E0)
    val shade = Color(0xFF94A3B8)
    val collar = Color(0xFF22C55E)
    val dark = Color(0xFF1E222B)

    // 4 legs
    px(cx, feetY, u, -4.4f + legShift, -4.4f, 1.8f, 4.4f, shade, alpha)
    px(cx, feetY, u, -1.4f - legShift, -4.4f, 1.8f, 4.4f, coat, alpha)
    px(cx, feetY, u, 1.4f + legShift, -4.4f, 1.8f, 4.4f, shade, alpha)
    px(cx, feetY, u, 3.6f - legShift, -4.4f, 1.8f, 4.4f, coat, alpha)

    // Wagging tail
    val tailX = if (mob.facingRight) -8.4f else 5.0f
    px(cx, feetY, u, tailX, -9.2f, 3.4f, 1.8f, shade, alpha)

    // Fluffy torso + bright green collar
    px(cx, feetY, u, -5.2f, -10.2f, 10.4f, 6.0f, coat, alpha)
    px(cx, feetY, u, -4.6f, -10.2f, 4.0f, 2.2f, shade, alpha)
    val collarX = if (mob.facingRight) 2.4f else -4.6f
    px(cx, feetY, u, collarX, -10.4f, 2.2f, 6.2f, collar, alpha)

    // Head + snout
    val hx = if (mob.facingRight) 3.4f else -8.8f
    val hy = -14.2f
    px(cx, feetY, u, hx, hy, 5.4f, 5.0f, coat, alpha)
    px(cx, feetY, u, hx + 0.5f, hy - 1.8f, 1.5f, 1.8f, shade, alpha)
    px(cx, feetY, u, hx + 3.4f, hy - 1.8f, 1.5f, 1.8f, shade, alpha)
    val snoutX = if (mob.facingRight) hx + 4.8f else hx - 1.8f
    px(cx, feetY, u, snoutX, hy + 2.4f, 2.4f, 2.0f, shade, alpha)
    px(cx, feetY, u, if (mob.facingRight) snoutX + 1.4f else snoutX, hy + 2.4f, 1.0f, 1.0f, dark, alpha)
    px(cx, feetY, u, hx + if (mob.facingRight) 3.0f else 1.2f, hy + 1.5f, 1.3f, 1.3f, dark, alpha)
}

/** Original nocturnal pixel-art owl with golden glowing eyes and starlight flutter. */
private fun DrawScope.drawPixelOwl(
    cx: Float,
    feetY: Float,
    u: Float,
    mob: MinecraftNpcMob,
    swing: Float,
    alpha: Float
) {
    val feather = Color(0xFF5B4E8A)
    val featherDark = Color(0xFF392F5E)
    val chest = Color(0xFFD8D0F0)
    val eyeGold = Color(0xFFFDE047)
    val pupil = Color(0xFF14111F)
    val beak = Color(0xFFF59E0B)

    // Tiny owl talons
    px(cx, feetY, u, -2.4f, -2.2f, 1.4f, 2.2f, beak, alpha)
    px(cx, feetY, u, 1.0f, -2.2f, 1.4f, 2.2f, beak, alpha)

    // Plump oval pixel body + speckled chest
    px(cx, feetY, u, -4.4f, -12.6f, 8.8f, 10.6f, feather, alpha)
    px(cx, feetY, u, -2.8f, -9.2f, 5.6f, 6.2f, chest, alpha)
    // Folded/flapping wings
    val wingLift = swing * 1.4f
    px(cx, feetY, u, -5.8f, -11.4f - wingLift, 1.6f, 6.8f, featherDark, alpha)
    px(cx, feetY, u, 4.2f, -11.4f - wingLift, 1.6f, 6.8f, featherDark, alpha)

    // Ear tufts
    px(cx, feetY, u, -4.4f, -14.6f, 1.8f, 2.0f, featherDark, alpha)
    px(cx, feetY, u, 2.6f, -14.6f, 1.8f, 2.0f, featherDark, alpha)

    // Big glowing golden owl eyes
    val eyeAlpha = (alpha * 1.35f).coerceAtMost(1f)
    val shift = mob.lookShift * 0.5f
    px(cx, feetY, u, -3.2f + shift, -11.6f, 2.4f, 2.4f, eyeGold, eyeAlpha)
    px(cx, feetY, u, 0.8f + shift, -11.6f, 2.4f, 2.4f, eyeGold, eyeAlpha)
    px(cx, feetY, u, -2.4f + shift, -10.8f, 1.0f, 1.0f, pupil, eyeAlpha)
    px(cx, feetY, u, 1.4f + shift, -10.8f, 1.0f, 1.0f, pupil, eyeAlpha)
    px(cx, feetY, u, -0.6f + shift, -9.4f, 1.2f, 1.2f, beak, eyeAlpha)
}

/** Original white pixel-art rabbit with tall floppy ears and cotton tail. */
private fun DrawScope.drawPixelRabbit(
    cx: Float,
    feetY: Float,
    u: Float,
    mob: MinecraftNpcMob,
    swing: Float,
    alpha: Float
) {
    val fur = Color(0xFFF3F4F6)
    val shade = Color(0xFFD1D5DB)
    val pink = Color(0xFFF9A8D4)
    val dark = Color(0xFF1F2937)
    val hop = swing * 0.9f

    // Paws & fluffy cotton tail
    px(cx, feetY, u, -3.4f + hop, -2.4f, 2.2f, 2.4f, shade, alpha)
    px(cx, feetY, u, 1.2f - hop, -2.4f, 2.2f, 2.4f, shade, alpha)
    val tailX = if (mob.facingRight) -5.8f else 4.0f
    px(cx, feetY, u, tailX, -5.8f, 1.8f, 1.8f, Color.White, alpha)

    // Compact rounded pixel body
    px(cx, feetY, u, -4.2f, -8.2f, 8.4f, 6.0f, fur, alpha)

    // Head + tall upright ears
    val hx = if (mob.facingRight) 1.4f else -5.8f
    val hy = -12.0f
    px(cx, feetY, u, hx, hy, 4.4f, 4.2f, fur, alpha)
    px(cx, feetY, u, hx + 0.5f, hy - 3.6f, 1.3f, 3.6f, fur, alpha)
    px(cx, feetY, u, hx + 0.8f, hy - 3.0f, 0.7f, 2.4f, pink, alpha)
    px(cx, feetY, u, hx + 2.6f, hy - 3.6f, 1.3f, 3.6f, fur, alpha)
    px(cx, feetY, u, hx + 2.9f, hy - 3.0f, 0.7f, 2.4f, pink, alpha)

    // Cute eye & pink nose
    px(cx, feetY, u, hx + if (mob.facingRight) 2.4f else 1.0f, hy + 1.4f, 1.0f, 1.0f, dark, alpha)
    px(cx, feetY, u, hx + if (mob.facingRight) 3.8f else 0.0f, hy + 2.5f, 0.8f, 0.8f, pink, alpha)
}

/** Fluffy pixel-art meadow sheep that occasionally grazes grass. */
private fun DrawScope.drawPixelSheep(
    cx: Float,
    feetY: Float,
    u: Float,
    mob: MinecraftNpcMob,
    swing: Float,
    alpha: Float
) {
    val legShift = swing * 1.1f
    val wool = Color(0xFFEFECE6)
    val woolShade = Color(0xFFC9C4B8)
    val skin = Color(0xFFD9B89C)
    val dark = Color(0xFF1E1E22)

    px(cx, feetY, u, -4.5f + legShift, -4.0f, 1.8f, 4.0f, skin, alpha)
    px(cx, feetY, u, -1.5f - legShift, -4.0f, 1.8f, 4.0f, skin, alpha)
    px(cx, feetY, u, 1.5f + legShift, -4.0f, 1.8f, 4.0f, skin, alpha)
    px(cx, feetY, u, 3.5f - legShift, -4.0f, 1.8f, 4.0f, skin, alpha)

    px(cx, feetY, u, -5.5f, -10.5f, 11.0f, 6.8f, wool, alpha)
    px(cx, feetY, u, -4.5f, -6.0f, 9.0f, 2.0f, woolShade, alpha)

    val grazeDrop = if (mob.state == NpcBehaviorState.GRAZING) {
        3.6f + sin(mob.walkCycle.toDouble()).toFloat() * 0.6f
    } else {
        0f
    }
    val headX = if (mob.facingRight) 3.6f else -8.4f
    val headY = -12.6f + grazeDrop
    px(cx, feetY, u, headX, headY, 4.8f, 4.8f, wool, alpha)
    px(cx, feetY, u, headX + 0.6f, headY + 1.0f, 3.6f, 3.6f, skin, alpha)
    val eyeBase = headX + if (mob.facingRight) 2.2f else 0.8f
    px(cx, feetY, u, eyeBase, headY + 1.8f, 1.5f, 1.1f, Color.White, alpha)
    px(cx, feetY, u, eyeBase + if (mob.facingRight) 0.7f else 0f, headY + 1.8f, 0.8f, 1.1f, dark, alpha)
}

/** Original bouncy green pixel-art frog with squash-and-stretch hop animation. */
private fun DrawScope.drawPixelFrog(
    cx: Float,
    feetY: Float,
    u: Float,
    mob: MinecraftNpcMob,
    alpha: Float
) {
    val airborne = mob.jumpOffset > 0.005f
    val stretch = if (airborne) 1.14f else 0.92f
    val squash = if (airborne) 0.90f else 1.08f
    val w = 7.6f * squash
    val h = 5.6f * stretch

    val green = Color(0xFF4ADE80)
    val darkGreen = Color(0xFF16A34A)
    val belly = Color(0xFFDCFCE7)
    val dark = Color(0xFF0F2918)

    // Back frog feet
    px(cx, feetY, u, -w * 0.55f, -2.0f, 2.2f, 2.0f, darkGreen, alpha)
    px(cx, feetY, u, w * 0.30f, -2.0f, 2.2f, 2.0f, darkGreen, alpha)

    // Plump frog body + pale belly
    px(cx, feetY, u, -w * 0.5f, -h, w, h, green, alpha)
    px(cx, feetY, u, -w * 0.35f, -h * 0.42f, w * 0.70f, h * 0.40f, belly, alpha)

    // Cute raised frog eyes on top
    val look = if (mob.facingRight) 0.6f else -0.6f
    px(cx, feetY, u, -2.6f + look, -h - 1.6f, 2.0f, 1.8f, green, alpha)
    px(cx, feetY, u, 0.6f + look, -h - 1.6f, 2.0f, 1.8f, green, alpha)
    px(cx, feetY, u, -2.1f + look, -h - 1.2f, 1.0f, 1.0f, Color.White, alpha)
    px(cx, feetY, u, 1.1f + look, -h - 1.2f, 1.0f, 1.0f, Color.White, alpha)
    px(cx, feetY, u, -1.8f + look, -h - 1.0f, 0.6f, 0.7f, dark, alpha)
    px(cx, feetY, u, 1.4f + look, -h - 1.0f, 0.6f, 0.7f, dark, alpha)
}

/** Cute striped pixel-art meadow bee fluttering across the upper sky. */
private fun DrawScope.drawPixelBee(
    cx: Float,
    centerY: Float,
    u: Float,
    mob: MinecraftNpcMob,
    alpha: Float
) {
    val yellow = Color(0xFFF5C936)
    val brown = Color(0xFF47301C)
    val wing = Color(0xFFDDF5FF)
    val eye = Color(0xFF2DC5E8)

    val wingLift = sin(mob.specialTimer.toDouble()).toFloat() * 1.4f
    px(cx, centerY, u, -2.2f, -6.2f - wingLift, 2.8f, 2.2f, wing, alpha * 0.85f)
    px(cx, centerY, u, 0.4f, -6.0f + wingLift, 2.8f, 2.2f, wing, alpha * 0.85f)

    px(cx, centerY, u, -4.0f, -4.0f, 8.0f, 5.2f, yellow, alpha)
    px(cx, centerY, u, -1.6f, -4.0f, 1.5f, 5.2f, brown, alpha)
    px(cx, centerY, u, 1.2f, -4.0f, 1.5f, 5.2f, brown, alpha)

    val faceX = if (mob.facingRight) 2.5f else -4.0f
    px(cx, centerY, u, faceX, -2.6f, 1.4f, 1.8f, brown, alpha)
    px(cx, centerY, u, faceX + 0.3f, -2.3f, 0.8f, 0.9f, eye, alpha)
    val antX = if (mob.facingRight) 3.8f else -4.8f
    px(cx, centerY, u, antX, -4.8f, 1.0f, 1.2f, brown, alpha)
}
