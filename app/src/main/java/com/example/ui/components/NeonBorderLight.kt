package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SweepGradient
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalHudAccents

/**
 * Continuous 360° full-circle orbital AMOLED neon edge illumination with
 * lush multi-layer soft feathering and twin perimeter comet flares.
 */
@Composable
fun NeonBorderLightOverlay(
    enabled: Boolean,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val accents = LocalHudAccents.current
    val primary by animateColorAsState(
        targetValue = accents.primaryGlow,
        animationSpec = tween(500),
        label = "border_primary"
    )
    val secondary by animateColorAsState(
        targetValue = accents.secondaryGlow,
        animationSpec = tween(500),
        label = "border_secondary"
    )

    val baseSpin = if (isActive) 5600f else 9000f
    val spinDurationMs = (baseSpin / accents.emotionSpeedMultiplier.coerceAtLeast(0.45f)).toInt().coerceIn(2200, 14500)
    val baseBreath = if (isActive) 2400f else 3800f
    val breathDurationMs = (baseBreath / accents.emotionPulseMultiplier.coerceAtLeast(0.5f)).toInt().coerceIn(950, 6200)

    val infinite = rememberInfiniteTransition(label = "neon_border_360")
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = spinDurationMs,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "border_spin_360"
    )
    val breathPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = breathDurationMs,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "border_breath"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val corner = CornerRadius(34.dp.toPx(), 34.dp.toPx())

        val highlightWhite = Color.White.copy(alpha = if (isActive) 0.92f else 0.56f)
        val midAccent = accents.borderLightColors.getOrElse(2) { secondary }
        val sweepColors = intArrayOf(
            primary.toArgb(),
            secondary.toArgb(),
            highlightWhite.toArgb(),
            midAccent.toArgb(),
            primary.toArgb(),
            secondary.copy(alpha = 0.85f).toArgb(),
            highlightWhite.toArgb(),
            primary.toArgb()
        )
        val matrix = Matrix().apply {
            setRotate(spinDeg, cx, cy)
        }
        val sweepShader = SweepGradient(cx, cy, sweepColors, null).apply {
            setLocalMatrix(matrix)
        }
        val orbitalBrush = ShaderBrush(sweepShader)

        val breathScale = 0.78f + breathPhase * (if (isActive) 0.68f else 0.42f)
        val widthExpand = 0.92f + breathPhase * (if (isActive) 0.38f else 0.20f)

        val layers = listOf(
            62.dp to (0.022f * breathScale),
            46.dp to (0.036f * breathScale),
            34.dp to (0.054f * breathScale),
            24.dp to (0.082f * breathScale),
            17.dp to (0.120f * breathScale),
            11.dp to (0.185f * breathScale),
            7.dp to (0.29f * breathScale),
            4.2.dp to (0.48f * breathScale),
            2.4.dp to (0.78f * breathScale),
            1.5.dp to (0.98f)
        )
        layers.forEach { (widthDp, alphaVal) ->
            val strokePx = (widthDp * widthExpand).toPx()
            drawRoundRect(
                brush = orbitalBrush,
                topLeft = Offset(1f, 1f),
                size = Size(w - 2f, h - 2f),
                cornerRadius = corner,
                style = Stroke(width = strokePx),
                alpha = alphaVal.coerceIn(0f, 1f)
            )
        }

        // Twin neon comet orbs orbiting continuously 360° around all 4 edges (top -> right -> bottom -> left -> top)
        val t1 = (spinDeg / 360f) % 1f
        val t2 = (t1 + 0.5f) % 1f
        val flareRadius = (if (isActive) 155.dp else 118.dp).toPx()

        val pos1 = perimeterOffset(t1, w, h)
        val pos2 = perimeterOffset(t2, w, h)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isActive) 0.55f else 0.30f),
                    secondary.copy(alpha = 0.45f),
                    primary.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = pos1,
                radius = flareRadius
            ),
            radius = flareRadius,
            center = pos1
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isActive) 0.48f else 0.25f),
                    primary.copy(alpha = 0.44f),
                    secondary.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = pos2,
                radius = flareRadius
            ),
            radius = flareRadius,
            center = pos2
        )
    }
}

private fun perimeterOffset(t: Float, w: Float, h: Float): Offset {
    val perimeter = 2f * (w + h)
    val d = t.coerceIn(0f, 1f) * perimeter
    return when {
        d <= w -> Offset(d, 2f)
        d <= w + h -> Offset(w - 2f, d - w)
        d <= 2f * w + h -> Offset(w - (d - (w + h)), h - 2f)
        else -> Offset(2f, h - (d - (2f * w + h)))
    }
}

