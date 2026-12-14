package com.example.musicplayer.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicplayer.ui.theme.VibrantGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen launch splash animation:
 * 1) Realistic anatomical human heart with aortic arch (3 branches), superior/inferior vena cava,
 *    pulmonary trunk, and branching coronary arteries & veins contracting in a realistic lub-dub cycle.
 * 2) Synchronized ECG pulse wave sweeping across the screen.
 * 3) Smooth reveal of the "PulseWave" brand title right after the heartbeat, then fade-out.
 */
@Composable
fun PulseWaveSplashOverlay(
    onFinished: () -> Unit
) {
    var visible by remember { mutableStateOf(true) }

    val heartScale = remember { Animatable(0.88f) }
    val vesselGlow = remember { Animatable(0.25f) }
    val ripple1 = remember { Animatable(0f) }
    val ripple2 = remember { Animatable(0f) }
    val ecgProgress = remember { Animatable(0f) }
    val brandAlpha = remember { Animatable(0f) }
    val brandOffsetY = remember { Animatable(28f) }

    LaunchedEffect(Unit) {
        // Beat 1 ("lub-dub") + arterial pulse glow + ECG sweep
        launch {
            ecgProgress.animateTo(1f, animationSpec = tween(1550, easing = LinearEasing))
        }
        launch {
            ripple1.animateTo(1f, animationSpec = tween(800, easing = FastOutSlowInEasing))
        }
        launch {
            vesselGlow.animateTo(1f, tween(180))
            vesselGlow.animateTo(0.45f, tween(160))
            vesselGlow.animateTo(1f, tween(170))
            vesselGlow.animateTo(0.30f, tween(320))
        }
        heartScale.animateTo(1.13f, tween(170, easing = FastOutSlowInEasing))
        heartScale.animateTo(0.95f, tween(130, easing = FastOutSlowInEasing))
        heartScale.animateTo(1.18f, tween(165, easing = FastOutSlowInEasing))
        heartScale.animateTo(0.96f, tween(270, easing = FastOutSlowInEasing))

        delay(140)

        // Beat 2 ("lub-dub") + second arterial pulse wave
        launch {
            ripple2.animateTo(1f, animationSpec = tween(860, easing = FastOutSlowInEasing))
        }
        launch {
            vesselGlow.animateTo(1f, tween(170))
            vesselGlow.animateTo(0.50f, tween(140))
            vesselGlow.animateTo(1f, tween(180))
            vesselGlow.animateTo(0.40f, tween(360))
        }
        heartScale.animateTo(1.15f, tween(165, easing = FastOutSlowInEasing))
        heartScale.animateTo(0.96f, tween(125, easing = FastOutSlowInEasing))
        heartScale.animateTo(1.22f, tween(175, easing = FastOutSlowInEasing))
        heartScale.animateTo(1.0f, tween(300, easing = FastOutSlowInEasing))

        // Reveal "PulseWave" right after the anatomical heartbeat completes
        launch {
            brandAlpha.animateTo(1f, animationSpec = tween(550, easing = FastOutSlowInEasing))
        }
        launch {
            brandOffsetY.animateTo(0f, animationSpec = tween(550, easing = FastOutSlowInEasing))
        }

        delay(1150)
        visible = false
        delay(420)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(400))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .minecraftStoneBackground(Color(0xFF121317))
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF330A12).copy(alpha = 0.78f),
                            Color(0xFF14151A).copy(alpha = 0.72f),
                            Color(0xFF0A0B0D).copy(alpha = 0.92f)
                        ),
                        radius = 1150f
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            ) {
                // Anatomical Heart with Expanding Arterial Pulse Ripples
                Box(
                    modifier = Modifier.size(250.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val maxR = size.minDimension / 2f

                        if (ripple1.value > 0f && ripple1.value < 1f) {
                            drawCircle(
                                color = Color(0xFFFF2D55).copy(alpha = (1f - ripple1.value) * 0.55f),
                                radius = maxR * (0.40f + ripple1.value * 0.60f),
                                center = center,
                                style = Stroke(width = 3.5.dp.toPx() * (1f - ripple1.value * 0.6f))
                            )
                        }
                        if (ripple2.value > 0f && ripple2.value < 1f) {
                            drawCircle(
                                color = VibrantGreen.copy(alpha = (1f - ripple2.value) * 0.45f),
                                radius = maxR * (0.40f + ripple2.value * 0.60f),
                                center = center,
                                style = Stroke(width = 4.dp.toPx() * (1f - ripple2.value * 0.6f))
                            )
                        }
                        // Crimson ambient cardiac glow
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFD50029).copy(alpha = 0.28f + vesselGlow.value * 0.18f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = maxR * 0.85f
                            ),
                            radius = maxR * 0.85f,
                            center = center
                        )
                    }

                    // Detailed Anatomical Human Heart Canvas
                    Canvas(
                        modifier = Modifier
                            .size(196.dp)
                            .graphicsLayer {
                                scaleX = heartScale.value
                                scaleY = heartScale.value
                            }
                    ) {
                        drawAnatomicalHeart(pulseIntensity = vesselGlow.value)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Synchronized ECG Waveform
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(52.dp)
                ) {
                    val w = size.width
                    val midY = size.height / 2f
                    val points = listOf(
                        0.00f to 0.00f,
                        0.20f to 0.00f,
                        0.26f to -0.18f,
                        0.31f to 0.12f,
                        0.36f to -0.94f,
                        0.41f to 0.72f,
                        0.46f to -0.24f,
                        0.51f to 0.00f,
                        0.63f to 0.00f,
                        0.68f to -0.20f,
                        0.73f to 0.14f,
                        0.78f to -0.84f,
                        0.83f to 0.58f,
                        0.88f to 0.00f,
                        1.00f to 0.00f
                    )
                    val path = Path()
                    val limitX = w * ecgProgress.value
                    var started = false
                    for (i in 0 until points.lastIndex) {
                        val (fx1, fy1) = points[i]
                        val (fx2, fy2) = points[i + 1]
                        val x1 = fx1 * w
                        val y1 = midY + fy1 * (size.height * 0.45f)
                        val x2 = fx2 * w
                        val y2 = midY + fy2 * (size.height * 0.45f)

                        if (x1 > limitX) break
                        if (!started) {
                            path.moveTo(x1, y1)
                            started = true
                        }
                        if (x2 <= limitX) {
                            path.lineTo(x2, y2)
                        } else {
                            val ratio = ((limitX - x1) / (x2 - x1).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
                            path.lineTo(limitX, y1 + (y2 - y1) * ratio)
                            break
                        }
                    }

                    if (started) {
                        val waveBrush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFFFF2D55), Color(0xFFFF5252), VibrantGreen)
                        )
                        drawPath(
                            path = path,
                            brush = waveBrush,
                            alpha = 0.34f,
                            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        drawPath(
                            path = path,
                            brush = waveBrush,
                            style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Brand reveal: Blocky Minecraft-style "PULSEWAVE" right after the anatomical heartbeat!
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        alpha = brandAlpha.value
                        translationY = brandOffsetY.value
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "PULSEWAVE",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 36.sp,
                                letterSpacing = 3.sp
                            ),
                            color = Color(0xFF090A0C),
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                        )
                        Text(
                            text = "PULSEWAVE",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 36.sp,
                                letterSpacing = 3.sp
                            ),
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .minecraftPanel(
                                backgroundColor = Color(0xFF1E2D1E),
                                lightBevel = VibrantGreen.copy(alpha = 0.7f),
                                bevelWidth = 1.5.dp
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "PIXEL EDITION",
                            style = MaterialTheme.typography.labelMedium.copy(
                                letterSpacing = 2.4.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = VibrantGreen
                        )
                    }
                }
            }
        }
    }
}

/**
 * Renders a layered anatomical human heart with:
 * - Superior & Inferior Vena Cava (venous blue-indigo)
 * - Ascending Aorta, Aortic Arch & 3 superior arterial trunks (arterial crimson)
 * - Pulmonary Trunk & Left/Right Pulmonary Arteries (cool indigo-blue)
 * - Shaded Myocardium (Right/Left Ventricles & Atria with tilted cardiac apex)
 * - Glowing, branching anterior Coronary Arteries & Cardiac Veins synchronized to [pulseIntensity]
 */
private fun DrawScope.drawAnatomicalHeart(pulseIntensity: Float) {
    val w = size.width
    val h = size.height
    fun pt(x: Float, y: Float) = Offset(w * x, h * y)

    val venaCavaBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF3D5AFE), Color(0xFF1A237E))
    )
    val aortaBrush = Brush.linearGradient(
        colors = listOf(Color(0xFFFF5252), Color(0xFFD50029), Color(0xFF8E001A)),
        start = pt(0.40f, 0.05f),
        end = pt(0.65f, 0.55f)
    )
    val pulmonaryBrush = Brush.linearGradient(
        colors = listOf(Color(0xFF536DFE), Color(0xFF283593)),
        start = pt(0.45f, 0.25f),
        end = pt(0.85f, 0.48f)
    )
    val myocardiumBrush = Brush.radialGradient(
        colors = listOf(
            Color(0xFFE53935),
            Color(0xFFB71C1C),
            Color(0xFF6A0712)
        ),
        center = pt(0.46f, 0.56f),
        radius = w * 0.48f
    )

    // 1. Superior & Inferior Vena Cava (left side of viewer = anatomical right side)
    val superiorVenaCava = Path().apply {
        moveTo(w * 0.26f, h * 0.14f)
        lineTo(w * 0.36f, h * 0.14f)
        cubicTo(w * 0.36f, h * 0.28f, w * 0.37f, h * 0.36f, w * 0.38f, h * 0.45f)
        lineTo(w * 0.24f, h * 0.47f)
        cubicTo(w * 0.24f, h * 0.34f, w * 0.26f, h * 0.24f, w * 0.26f, h * 0.14f)
        close()
    }
    drawPath(superiorVenaCava, brush = venaCavaBrush)
    drawPath(superiorVenaCava, color = Color(0xFF8C9EFF).copy(alpha = 0.45f), style = Stroke(width = 1.6f))

    val inferiorVenaCava = Path().apply {
        moveTo(w * 0.28f, h * 0.72f)
        lineTo(w * 0.38f, h * 0.72f)
        lineTo(w * 0.36f, h * 0.89f)
        lineTo(w * 0.27f, h * 0.89f)
        close()
    }
    drawPath(inferiorVenaCava, brush = venaCavaBrush)

    // 2. Aortic Arch + 3 Superior Arterial Branches (Brachiocephalic, Left Carotid, Left Subclavian)
    val aorticBranches = Path().apply {
        // Branch 1 (leftmost)
        moveTo(w * 0.44f, h * 0.17f)
        lineTo(w * 0.41f, h * 0.05f)
        // Branch 2 (middle)
        moveTo(w * 0.52f, h * 0.14f)
        lineTo(w * 0.52f, h * 0.03f)
        // Branch 3 (rightmost)
        moveTo(w * 0.60f, h * 0.16f)
        lineTo(w * 0.64f, h * 0.05f)
    }
    drawPath(
        path = aorticBranches,
        color = Color(0xFFFF3D57),
        style = Stroke(width = w * 0.055f, cap = StrokeCap.Round)
    )
    drawPath(
        path = aorticBranches,
        color = Color(0xFFFF8A80).copy(alpha = 0.55f),
        style = Stroke(width = w * 0.016f, cap = StrokeCap.Round)
    )

    // Curved Aortic Arch
    val aorticArch = Path().apply {
        moveTo(w * 0.41f, h * 0.44f)
        cubicTo(w * 0.38f, h * 0.26f, w * 0.44f, h * 0.14f, w * 0.55f, h * 0.15f)
        cubicTo(w * 0.67f, h * 0.16f, w * 0.70f, h * 0.28f, w * 0.66f, h * 0.45f)
    }
    drawPath(
        path = aorticArch,
        brush = aortaBrush,
        style = Stroke(width = w * 0.125f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = aorticArch,
        color = Color(0xFFFF8A80).copy(alpha = 0.35f + pulseIntensity * 0.25f),
        style = Stroke(width = w * 0.025f, cap = StrokeCap.Round)
    )

    // 3. Pulmonary Veins (right side)
    val pulmonaryVeins = Path().apply {
        moveTo(w * 0.74f, h * 0.45f)
        lineTo(w * 0.90f, h * 0.41f)
        moveTo(w * 0.75f, h * 0.52f)
        lineTo(w * 0.91f, h * 0.53f)
    }
    drawPath(
        path = pulmonaryVeins,
        color = Color(0xFFE53935),
        style = Stroke(width = w * 0.048f, cap = StrokeCap.Round)
    )

    // 4. Main Anatomical Heart Muscle (Right Atrium + Ventricles + Tilted Apex)
    val heartBody = Path().apply {
        // Start upper-left right atrium
        moveTo(w * 0.27f, h * 0.37f)
        // Right atrial curve
        cubicTo(w * 0.14f, h * 0.44f, w * 0.14f, h * 0.64f, w * 0.26f, h * 0.76f)
        // Inferior ventricular border sweeping to tilted cardiac apex (lower right)
        cubicTo(w * 0.37f, h * 0.87f, w * 0.58f, h * 0.95f, w * 0.69f, h * 0.91f)
        // Left ventricular lateral wall curving up
        cubicTo(w * 0.83f, h * 0.85f, w * 0.87f, h * 0.62f, w * 0.79f, h * 0.44f)
        // Left auricle / atrium shoulder
        cubicTo(w * 0.74f, h * 0.35f, w * 0.62f, h * 0.34f, w * 0.52f, h * 0.36f)
        cubicTo(w * 0.42f, h * 0.34f, w * 0.34f, h * 0.34f, w * 0.27f, h * 0.37f)
        close()
    }
    drawPath(heartBody, brush = myocardiumBrush)

    // Specular muscular sheen on left ventricle for 3D organic realism
    val sheenPath = Path().apply {
        moveTo(w * 0.66f, h * 0.48f)
        cubicTo(w * 0.77f, h * 0.54f, w * 0.79f, h * 0.72f, w * 0.69f, h * 0.83f)
        cubicTo(w * 0.73f, h * 0.70f, w * 0.72f, h * 0.57f, w * 0.66f, h * 0.48f)
        close()
    }
    drawPath(sheenPath, color = Color(0xFFFF8A80).copy(alpha = 0.22f + pulseIntensity * 0.12f))

    // Subtle dark anatomical outline
    drawPath(
        path = heartBody,
        color = Color(0xFF4A030B),
        style = Stroke(width = 2.2f, join = StrokeJoin.Round)
    )

    // 5. Pulmonary Trunk & Bifurcating Pulmonary Arteries crossing in front of Aorta
    val pulmonaryTrunk = Path().apply {
        moveTo(w * 0.47f, h * 0.52f)
        cubicTo(w * 0.48f, h * 0.37f, w * 0.55f, h * 0.29f, w * 0.67f, h * 0.28f)
        lineTo(w * 0.84f, h * 0.27f)
    }
    drawPath(
        path = pulmonaryTrunk,
        brush = pulmonaryBrush,
        style = Stroke(width = w * 0.105f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = pulmonaryTrunk,
        color = Color(0xFF8C9EFF).copy(alpha = 0.42f + pulseIntensity * 0.18f),
        style = Stroke(width = w * 0.022f, cap = StrokeCap.Round)
    )

    // 6. Anterior Interventricular Sulcus & Branching Coronary Arteries (Glowing Arterial Red)
    val mainCoronaryArtery = Path().apply {
        // Left Anterior Descending (LAD) coronary artery running down the septum to the apex
        moveTo(w * 0.51f, h * 0.46f)
        cubicTo(w * 0.50f, h * 0.56f, w * 0.54f, h * 0.67f, w * 0.60f, h * 0.77f)
        cubicTo(w * 0.63f, h * 0.82f, w * 0.65f, h * 0.86f, w * 0.67f, h * 0.89f)
    }
    val coronaryBranches = Path().apply {
        // Diagonal branch 1 (to left ventricle)
        moveTo(w * 0.51f, h * 0.54f)
        cubicTo(w * 0.60f, h * 0.55f, w * 0.68f, h * 0.59f, w * 0.75f, h * 0.66f)
        // Sub-twig 1a
        moveTo(w * 0.65f, h * 0.58f)
        cubicTo(w * 0.69f, h * 0.53f, w * 0.74f, h * 0.52f, w * 0.77f, h * 0.54f)

        // Diagonal branch 2 (lower left ventricle)
        moveTo(w * 0.56f, h * 0.68f)
        cubicTo(w * 0.64f, h * 0.70f, w * 0.71f, h * 0.74f, w * 0.76f, h * 0.79f)

        // Right coronary branch sweeping left across right ventricle
        moveTo(w * 0.44f, h * 0.48f)
        cubicTo(w * 0.35f, h * 0.54f, w * 0.28f, h * 0.62f, w * 0.25f, h * 0.71f)
        // Right marginal sub-branch
        moveTo(w * 0.35f, h * 0.57f)
        cubicTo(w * 0.38f, h * 0.65f, w * 0.42f, h * 0.73f, w * 0.47f, h * 0.80f)
        // Small apical branch
        moveTo(w * 0.54f, h * 0.65f)
        cubicTo(w * 0.47f, h * 0.69f, w * 0.42f, h * 0.75f, w * 0.40f, h * 0.81f)
    }

    // Companion Cardiac Veins (subtle cool blue vessels hugging the coronary arteries)
    val cardiacVeins = Path().apply {
        moveTo(w * 0.535f, h * 0.47f)
        cubicTo(w * 0.525f, h * 0.57f, w * 0.565f, h * 0.67f, w * 0.625f, h * 0.77f)
        moveTo(w * 0.54f, h * 0.56f)
        cubicTo(w * 0.62f, h * 0.58f, w * 0.69f, h * 0.62f, w * 0.74f, h * 0.69f)
        moveTo(w * 0.42f, h * 0.51f)
        cubicTo(w * 0.34f, h * 0.58f, w * 0.30f, h * 0.66f, w * 0.29f, h * 0.73f)
    }

    drawPath(
        path = cardiacVeins,
        color = Color(0xFF448AFF).copy(alpha = 0.65f),
        style = Stroke(width = w * 0.014f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Arterial outer glow pulsing with every beat!
    val arterialGlowColor = Color(0xFFFF5252).copy(alpha = 0.28f + pulseIntensity * 0.55f)
    drawPath(
        path = mainCoronaryArtery,
        color = arterialGlowColor,
        style = Stroke(width = w * 0.044f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = coronaryBranches,
        color = arterialGlowColor,
        style = Stroke(width = w * 0.028f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Crisp bright arterial vessel core
    val arterialCoreColor = Color(0xFFFF8A80).copy(alpha = 0.75f + pulseIntensity * 0.25f)
    drawPath(
        path = mainCoronaryArtery,
        color = arterialCoreColor,
        style = Stroke(width = w * 0.020f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = coronaryBranches,
        color = arterialCoreColor,
        style = Stroke(width = w * 0.012f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}
