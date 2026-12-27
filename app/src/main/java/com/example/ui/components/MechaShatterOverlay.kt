package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoreVisualMode
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SharinganCrimson
import com.example.ui.theme.VenomBioMagenta
import com.example.ui.theme.VenomCrimson
import com.example.ui.theme.neonGlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ArmorShard(
    val angleRad: Float,
    val baseRadiusFrac: Float,
    val explodeDistanceFrac: Float,
    val widthPx: Float,
    val heightPx: Float,
    val spinDeg: Float,
    val sides: Int,
    val jitterOffset: Float
)

private data class SparkEmber(
    val angleRad: Float,
    val speedFrac: Float,
    val sizePx: Float,
    val delay: Float
)

/**
 * Distinct per-mode transformation & boost explosion engine:
 * - VENOM: Pitch-black & crimson organic symbiotic tendrils erupting outward + bio-fluid splatter particles
 * - ITACHI: Sharingan crimson eclipse + swirling crow feather blades + crimson slash waves
 * - ULTRON: Heavy 3D beveled mecha armor plates + jagged plasma lightning + magnetic armor lock-in
 * - IRIS: Holographic hexagonal prism shatter + sweeping laser rings + data sparks
 * - MAYA: Radiant violet/magenta silk ribbon burst + luminous blossom stardust halo
 */
@Composable
fun MechaShatterOverlay(
    triggerKey: Int,
    bannerTitle: String = "ARMOR LOCKED • OVERDRIVE",
    bannerSubtitle: String = "SYSTEM TRANSFORMED",
    reducedMotion: Boolean = false,
    onShatterImpact: () -> Unit = {},
    onArmorLock: () -> Unit = {},
    onFinished: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accents = LocalHudAccents.current
    val mode = accents.mode
    val progress = remember { Animatable(0f) }

    val shards = remember {
        val rng = Random(7331)
        List(82) { idx ->
            val angle = ((idx.toFloat() / 82f) * 2f * PI.toFloat()) + (rng.nextFloat() - 0.5f) * 0.14f
            ArmorShard(
                angleRad = angle,
                baseRadiusFrac = 0.10f + rng.nextFloat() * 0.21f,
                explodeDistanceFrac = 0.26f + rng.nextFloat() * 0.54f,
                widthPx = 24f + rng.nextFloat() * 58f,
                heightPx = 15f + rng.nextFloat() * 40f,
                spinDeg = (if (rng.nextBoolean()) 1f else -1f) * (220f + rng.nextFloat() * 460f),
                sides = when {
                    idx % 4 == 0 -> 6
                    idx % 2 == 0 -> 4
                    else -> 3
                },
                jitterOffset = (rng.nextFloat() - 0.5f) * 0.12f
            )
        }
    }

    val sparks = remember {
        val rng = Random(1337)
        List(120) {
            SparkEmber(
                angleRad = rng.nextFloat() * 2f * PI.toFloat(),
                speedFrac = 0.18f + rng.nextFloat() * 0.74f,
                sizePx = 2.6f + rng.nextFloat() * 7.6f,
                delay = rng.nextFloat() * 0.22f
            )
        }
    }

    LaunchedEffect(triggerKey) {
        if (triggerKey <= 0) return@LaunchedEffect
        progress.snapTo(0f)
        onShatterImpact()
        val scale = if (reducedMotion) 0.42f else 1f
        progress.animateTo(
            targetValue = 0.48f,
            animationSpec = tween(durationMillis = (980 * scale).toInt(), easing = FastOutSlowInEasing)
        )
        onArmorLock()
        progress.animateTo(
            targetValue = 0.80f,
            animationSpec = tween(durationMillis = (760 * scale).toInt(), easing = FastOutSlowInEasing)
        )
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = (560 * scale).toInt(), easing = LinearEasing)
        )
        onFinished()
    }

    val p = progress.value
    if (triggerKey <= 0 || p <= 0f || p >= 1f) return

    val explodeCurve = when {
        p < 0.12f -> (p / 0.12f) * 0.20f
        p < 0.48f -> {
            val t = (p - 0.12f) / 0.36f
            0.20f + 0.80f * (1f - (1f - t) * (1f - t))
        }
        p < 0.80f -> {
            val t = (p - 0.48f) / 0.32f
            (1f - t) * (1f - t)
        }
        else -> 0f
    }

    val flashAlpha = when {
        p < 0.08f -> (p / 0.08f) * 0.54f
        p < 0.24f -> (1f - (p - 0.08f) / 0.16f) * 0.54f
        p in 0.46f..0.60f -> (1f - abs(p - 0.50f) / 0.10f).coerceIn(0f, 1f) * 0.40f
        else -> 0f
    }

    val shakeIntensity = if (reducedMotion) 0f else when {
        mode == CoreVisualMode.VENOM && p < 0.34f -> (1f - p / 0.34f) * 26f
        p < 0.28f -> (1f - p / 0.28f) * 19f
        p in 0.47f..0.58f -> (1f - (p - 0.47f) / 0.11f) * 15f
        else -> 0f
    }

    val globalFade = if (p > 0.82f) ((1f - p) / 0.18f).coerceIn(0f, 1f) else 1f
    val bannerAlpha = when {
        p < 0.46f -> 0f
        p < 0.58f -> (p - 0.46f) / 0.12f
        p < 0.86f -> 1f
        else -> ((1f - p) / 0.14f).coerceIn(0f, 1f)
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val shakeX = if (shakeIntensity > 0f) sin(p * 195f) * shakeIntensity else 0f
            val shakeY = if (shakeIntensity > 0f) cos(p * 235f) * shakeIntensity else 0f
            val cx = size.width / 2f + shakeX
            val cy = size.height * 0.44f + shakeY
            val maxDim = size.minDimension

            // Cinematic radial vignette tinted per mode
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (mode == CoreVisualMode.VENOM) VenomCrimson.copy(alpha = 0.24f * globalFade)
                        else accents.primaryGlow.copy(alpha = 0.16f * globalFade),
                        ObsidianVoid.copy(alpha = if (mode == CoreVisualMode.VENOM) 0.72f * globalFade else 0.58f * globalFade)
                    ),
                    center = Offset(cx, cy),
                    radius = maxDim * 0.90f
                )
            )

            // Triple layered expanding shockwave rings
            val ringRadius1 = maxDim * (0.10f + p * 0.80f)
            drawCircle(
                color = accents.primaryGlow.copy(alpha = (1f - p).coerceIn(0f, 1f) * 0.96f),
                radius = ringRadius1,
                center = Offset(cx, cy),
                style = Stroke(width = 9f * (1f - p * 0.50f))
            )
            if (p > 0.16f) {
                val mp = ((p - 0.16f) / 0.84f).coerceIn(0f, 1f)
                drawCircle(
                    color = HudWhite.copy(alpha = (1f - mp) * 0.55f),
                    radius = maxDim * (0.08f + mp * 0.72f),
                    center = Offset(cx, cy),
                    style = Stroke(width = 4.5f * (1f - mp * 0.55f))
                )
            }
            if (p > 0.40f) {
                val lp = ((p - 0.40f) / 0.60f).coerceIn(0f, 1f)
                drawCircle(
                    color = accents.secondaryGlow.copy(alpha = (1f - lp) * 0.98f),
                    radius = maxDim * (0.14f + lp * 0.66f),
                    center = Offset(cx, cy),
                    style = Stroke(width = 11f * (1f - lp * 0.60f))
                )
            }

            when (mode) {
                CoreVisualMode.VENOM -> {
                    // Dense organic pitch-black & glowing crimson symbiote tendril eruption
                    val tendrils = 28
                    for (i in 0 until tendrils) {
                        val baseAngle = i * (2f * PI.toFloat() / tendrils) + explodeCurve * 0.5f
                        val reach = maxDim * (0.20f + explodeCurve * (0.58f + (i % 3) * 0.14f))
                        val wave1 = sin(p * 14f + i * 1.3f) * 0.26f
                        val wave2 = cos(p * 18f + i * 0.9f) * 0.22f
                        val path = Path().apply {
                            moveTo(cx, cy)
                            cubicTo(
                                cx + cos(baseAngle + wave1) * (reach * 0.35f),
                                cy + sin(baseAngle + wave1) * (reach * 0.35f),
                                cx + cos(baseAngle - wave2) * (reach * 0.70f),
                                cy + sin(baseAngle - wave2) * (reach * 0.70f),
                                cx + cos(baseAngle + wave1 * 0.5f) * reach,
                                cy + sin(baseAngle + wave1 * 0.5f) * reach
                            )
                        }
                        // Outer crimson glow
                        drawPath(
                            path = path,
                            color = (if (i % 3 == 0) VenomBioMagenta else VenomCrimson).copy(alpha = 0.75f * globalFade),
                            style = Stroke(width = 18f * (1f - p * 0.45f), cap = StrokeCap.Round)
                        )
                        // Pitch-black liquid symbiote core
                        drawPath(
                            path = path,
                            color = Color.Black.copy(alpha = 0.94f * globalFade),
                            style = Stroke(width = 10f * (1f - p * 0.45f), cap = StrokeCap.Round)
                        )
                        // Hot bio-neon tip splatter
                        val tipX = cx + cos(baseAngle + wave1 * 0.5f) * reach
                        val tipY = cy + sin(baseAngle + wave1 * 0.5f) * reach
                        drawCircle(
                            color = VenomCrimson.copy(alpha = 0.92f * globalFade),
                            radius = (11f - p * 6f).coerceAtLeast(3f),
                            center = Offset(tipX, tipY)
                        )
                    }

                    // Organic black-and-crimson splatter droplets
                    sparks.forEachIndexed { idx, spark ->
                        val sp = ((p - spark.delay) / (1f - spark.delay)).coerceIn(0f, 1f)
                        if (sp > 0f && sp < 1f) {
                            val r = maxDim * (0.08f + sp * spark.speedFrac)
                            val ex = cx + cos(spark.angleRad) * r
                            val ey = cy + sin(spark.angleRad) * r
                            drawCircle(
                                color = if (idx % 3 == 0) Color.Black.copy(alpha = (1f - sp) * 0.95f)
                                else if (idx % 2 == 0) VenomCrimson.copy(alpha = (1f - sp) * 0.98f)
                                else VenomBioMagenta.copy(alpha = (1f - sp) * 0.90f),
                                radius = spark.sizePx * 1.35f * (1f - sp * 0.35f),
                                center = Offset(ex, ey)
                            )
                            if (idx % 3 == 0) {
                                drawCircle(
                                    color = VenomCrimson.copy(alpha = (1f - sp) * 0.9f),
                                    radius = spark.sizePx * 1.45f * (1f - sp * 0.35f),
                                    center = Offset(ex, ey),
                                    style = Stroke(width = 1.8f)
                                )
                            }
                        }
                    }
                }

                CoreVisualMode.ITACHI -> {
                    // Dense swirling Sharingan crow-feather blades + triple seal ring
                    val feathers = 36
                    for (i in 0 until feathers) {
                        val a = i * (2f * PI.toFloat() / feathers) + p * 2.6f
                        val dist = maxDim * (0.12f + explodeCurve * (0.52f + (i % 4) * 0.09f))
                        val fx = cx + cos(a) * dist
                        val fy = cy + sin(a) * dist
                        rotate(degrees = Math.toDegrees(a.toDouble()).toFloat() + p * 260f, pivot = Offset(fx, fy)) {
                            val fPath = Path().apply {
                                moveTo(fx - 32f, fy)
                                quadraticTo(fx, fy - 15f, fx + 36f, fy)
                                quadraticTo(fx, fy + 11f, fx - 32f, fy)
                                close()
                            }
                            drawPath(path = fPath, color = Color(0xFF090B0E).copy(alpha = 0.95f * globalFade))
                            drawPath(
                                path = fPath,
                                color = (if (i % 2 == 0) SharinganCrimson else accents.primaryGlow).copy(alpha = 0.94f * globalFade),
                                style = Stroke(width = 2.8f)
                            )
                        }
                    }
                    // Massive Sharingan multi-seal optical lock-in ring
                    val irisR = maxDim * (0.18f + 0.07f * (1f - explodeCurve))
                    drawCircle(
                        color = SharinganCrimson.copy(alpha = 0.90f * globalFade),
                        radius = irisR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 5.5f)
                    )
                    drawCircle(
                        color = accents.primaryGlow.copy(alpha = 0.65f * globalFade),
                        radius = irisR * 1.32f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 3.2f)
                    )
                    rotate(degrees = p * 560f, pivot = Offset(cx, cy)) {
                        for (k in 0 until 6) {
                            val a = (k * 60f) * (PI.toFloat() / 180f)
                            val tip = Offset(cx + cos(a) * irisR * 0.92f, cy + sin(a) * irisR * 0.92f)
                            drawLine(
                                color = (if (k % 2 == 0) SharinganCrimson else accents.primaryGlow).copy(alpha = 0.95f * globalFade),
                                start = Offset(cx, cy),
                                end = tip,
                                strokeWidth = if (k % 2 == 0) 7f else 4f,
                                cap = StrokeCap.Round
                            )
                            drawCircle(color = HudWhite.copy(alpha = globalFade), radius = 5.5f, center = tip)
                        }
                    }
                }

                CoreVisualMode.MAYA -> {
                    // Dense radiant violet/magenta silk ribbon spirals & luminous lotus blossom burst
                    for (ring in 0 until 4) {
                        val ringRadius = maxDim * (0.13f + explodeCurve * (0.18f + ring * 0.14f))
                        val spinOffset = if (ring % 2 == 0) p * 200f else -p * 260f
                        rotate(degrees = spinOffset, pivot = Offset(cx, cy)) {
                            drawCircle(
                                color = (if (ring % 2 == 0) accents.primaryGlow else accents.secondaryGlow).copy(alpha = 0.56f * globalFade),
                                radius = ringRadius,
                                center = Offset(cx, cy),
                                style = Stroke(width = 4.6f)
                            )
                        }
                    }
                    for (i in 0 until 24) {
                        val a = i * (2f * PI.toFloat() / 24f) + p * 1.9f
                        val r = maxDim * (0.10f + explodeCurve * (0.54f + (i % 3) * 0.10f))
                        val px = cx + cos(a) * r
                        val py = cy + sin(a) * r
                        rotate(degrees = Math.toDegrees(a.toDouble()).toFloat() + 45f, pivot = Offset(px, py)) {
                            val petal = Path().apply {
                                moveTo(px - 26f, py)
                                cubicTo(px - 8f, py - 28f, px + 20f, py - 20f, px + 32f, py)
                                cubicTo(px + 20f, py + 20f, px - 8f, py + 28f, px - 26f, py)
                                close()
                            }
                            drawPath(
                                path = petal,
                                color = (if (i % 2 == 0) accents.primaryGlow else accents.secondaryGlow).copy(alpha = 0.62f * globalFade)
                            )
                            drawPath(
                                path = petal,
                                color = HudWhite.copy(alpha = 0.88f * globalFade),
                                style = Stroke(width = 2.2f)
                            )
                        }
                    }
                }

                CoreVisualMode.IRIS -> {
                    // Dense 360° holographic cyan laser iris aperture + quad scan beams + prism shatter
                    val apertureR = maxDim * (0.20f + explodeCurve * 0.25f)
                    rotate(degrees = p * 380f, pivot = Offset(cx, cy)) {
                        for (b in 0 until 12) {
                            val startDeg = b * 30f
                            drawArc(
                                color = accents.primaryGlow.copy(alpha = 0.90f * globalFade),
                                startAngle = startDeg + 3f,
                                sweepAngle = 22f,
                                useCenter = false,
                                topLeft = Offset(cx - apertureR, cy - apertureR),
                                size = Size(apertureR * 2f, apertureR * 2f),
                                style = Stroke(width = 9f, cap = StrokeCap.Round)
                            )
                        }
                    }
                    // Twin counter-sweeping laser scan beams
                    val beamLen = maxDim * 0.88f
                    for (bIdx in 0 until 3) {
                        val sweepDeg = p * 720f + bIdx * 120f
                        val beamRad = Math.toRadians(sweepDeg.toDouble()).toFloat()
                        drawLine(
                            brush = Brush.linearGradient(
                                colors = listOf(HudWhite.copy(alpha = 0.92f * globalFade), accents.primaryGlow.copy(alpha = 0.68f * globalFade), Color.Transparent),
                                start = Offset(cx, cy),
                                end = Offset(cx + cos(beamRad) * beamLen, cy + sin(beamRad) * beamLen)
                            ),
                            start = Offset(cx, cy),
                            end = Offset(cx + cos(beamRad) * beamLen, cy + sin(beamRad) * beamLen),
                            strokeWidth = 5.5f,
                            cap = StrokeCap.Round
                        )
                    }
                    // Translucent hexagonal holographic prism shards
                    shards.filterIndexed { idx, _ -> idx % 2 == 0 }.forEachIndexed { idx, shard ->
                        val dist = maxDim * (shard.baseRadiusFrac + explodeCurve * (shard.explodeDistanceFrac + 0.08f))
                        val sx = cx + cos(shard.angleRad) * dist
                        val sy = cy + sin(shard.angleRad) * dist
                        rotate(degrees = p * 230f * (if (idx % 2 == 0) 1f else -1f), pivot = Offset(sx, sy)) {
                            val hex = Path().apply {
                                val r = shard.widthPx * 0.48f
                                for (k in 0 until 6) {
                                    val a = k * (PI.toFloat() / 3f)
                                    val px = sx + cos(a) * r
                                    val py = sy + sin(a) * r
                                    if (k == 0) moveTo(px, py) else lineTo(px, py)
                                }
                                close()
                            }
                            drawPath(
                                path = hex,
                                color = accents.primaryGlow.copy(alpha = 0.28f * globalFade)
                            )
                            drawPath(
                                path = hex,
                                color = (if (idx % 2 == 0) HudWhite else accents.secondaryGlow).copy(alpha = 0.94f * globalFade),
                                style = Stroke(width = 2.6f)
                            )
                        }
                    }
                }

                CoreVisualMode.ULTRON -> {
                    // Dense Brutalist Ultron Titanium Matrix: jagged cyber lightning arcs + 3D mecha armor plates
                    if (p < 0.64f) {
                        val crackAlpha = (1f - p / 0.64f).coerceIn(0f, 1f)
                        for (i in 0 until 24) {
                            val angle = i * (2f * PI.toFloat() / 24f) + 0.08f
                            val innerR = maxDim * 0.06f
                            val outerR = maxDim * (0.34f + 0.62f * (p / 0.64f))
                            val r1 = innerR + (outerR - innerR) * 0.34f
                            val r2 = innerR + (outerR - innerR) * 0.68f
                            val zig1 = angle + (if (i % 2 == 0) 0.085f else -0.085f)
                            val zig2 = angle + (if (i % 2 == 0) -0.07f else 0.07f)
                            val path = Path().apply {
                                moveTo(cx + cos(angle) * innerR, cy + sin(angle) * innerR)
                                lineTo(cx + cos(zig1) * r1, cy + sin(zig1) * r1)
                                lineTo(cx + cos(zig2) * r2, cy + sin(zig2) * r2)
                                lineTo(cx + cos(angle) * outerR, cy + sin(angle) * outerR)
                            }
                            drawPath(
                                path = path,
                                color = accents.primaryGlow.copy(alpha = crackAlpha * 0.50f),
                                style = Stroke(width = 8.5f, cap = StrokeCap.Round)
                            )
                            drawPath(
                                path = path,
                                color = if (i % 3 == 0) HudWhite.copy(alpha = crackAlpha * 0.94f) else accents.secondaryGlow.copy(alpha = crackAlpha * 0.96f),
                                style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                            )
                        }
                    }

                    // Counter-rotating segmented mecha armor collar
                    val collarRadius = maxDim * (0.28f + explodeCurve * 0.21f)
                    val collarSpin = explodeCurve * 135f + p * 65f
                    for (seg in 0 until 8) {
                        val startAngle = seg * 45f + collarSpin
                        drawArc(
                            color = Color(0xFF151C2A).copy(alpha = 0.94f * globalFade),
                            startAngle = startAngle,
                            sweepAngle = 31f,
                            useCenter = false,
                            topLeft = Offset(cx - collarRadius, cy - collarRadius),
                            size = Size(collarRadius * 2f, collarRadius * 2f),
                            style = Stroke(width = 22f, cap = StrokeCap.Butt)
                        )
                        drawArc(
                            color = accents.primaryGlow.copy(alpha = 0.95f * globalFade),
                            startAngle = startAngle + 2f,
                            sweepAngle = 27f,
                            useCenter = false,
                            topLeft = Offset(cx - collarRadius, cy - collarRadius),
                            size = Size(collarRadius * 2f, collarRadius * 2f),
                            style = Stroke(width = 4.5f, cap = StrokeCap.Square)
                        )
                    }

                    // 52 Flying 3D beveled titanium mecha shards
                    shards.forEachIndexed { idx, shard ->
                        val dist = maxDim * (
                            shard.baseRadiusFrac +
                                explodeCurve * (shard.explodeDistanceFrac + shard.jitterOffset)
                            )
                        val sx = cx + cos(shard.angleRad) * dist
                        val sy = cy + sin(shard.angleRad) * dist
                        val deg = Math.toDegrees(shard.angleRad.toDouble()).toFloat() + explodeCurve * shard.spinDeg

                        rotate(degrees = deg, pivot = Offset(sx, sy)) {
                            val path = Path().apply {
                                when (shard.sides) {
                                    3 -> {
                                        moveTo(sx + shard.widthPx * 0.65f, sy)
                                        lineTo(sx - shard.widthPx * 0.45f, sy - shard.heightPx * 0.55f)
                                        lineTo(sx - shard.widthPx * 0.30f, sy + shard.heightPx * 0.55f)
                                        close()
                                    }
                                    4 -> {
                                        moveTo(sx + shard.widthPx * 0.55f, sy)
                                        lineTo(sx, sy - shard.heightPx * 0.50f)
                                        lineTo(sx - shard.widthPx * 0.55f, sy)
                                        lineTo(sx, sy + shard.heightPx * 0.50f)
                                        close()
                                    }
                                    else -> {
                                        val rx = shard.widthPx * 0.52f
                                        val ry = shard.heightPx * 0.44f
                                        for (k in 0 until 6) {
                                            val a = k * (PI.toFloat() / 3f)
                                            val px = sx + cos(a) * rx
                                            val py = sy + sin(a) * ry
                                            if (k == 0) moveTo(px, py) else lineTo(px, py)
                                        }
                                        close()
                                    }
                                }
                            }
                            drawPath(
                                path = path,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF283754).copy(alpha = 0.96f * globalFade),
                                        Color(0xFF0A0F1A).copy(alpha = 0.96f * globalFade)
                                    ),
                                    start = Offset(sx - shard.widthPx * 0.5f, sy - shard.heightPx * 0.5f),
                                    end = Offset(sx + shard.widthPx * 0.5f, sy + shard.heightPx * 0.5f)
                                )
                            )
                            drawPath(
                                path = path,
                                color = if (idx % 3 == 0) accents.secondaryGlow.copy(alpha = 0.98f * globalFade)
                                else accents.primaryGlow.copy(alpha = 0.98f * globalFade),
                                style = Stroke(width = 3.2f)
                            )
                            drawLine(
                                color = HudWhite.copy(alpha = 0.48f * globalFade),
                                start = Offset(sx - shard.widthPx * 0.28f, sy - shard.heightPx * 0.14f),
                                end = Offset(sx + shard.widthPx * 0.26f, sy + shard.heightPx * 0.08f),
                                strokeWidth = 1.8f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }

            // Dense glowing neon debris ember particles + high-speed streaks (all non-Venom modes)
            if (mode != CoreVisualMode.VENOM) {
                sparks.forEach { spark ->
                    val sp = ((p - spark.delay) / (1f - spark.delay)).coerceIn(0f, 1f)
                    if (sp > 0f && sp < 1f) {
                        val r = maxDim * (0.08f + sp * spark.speedFrac)
                        val ex = cx + cos(spark.angleRad) * r
                        val ey = cy + sin(spark.angleRad) * r
                        val sparkCol = if (spark.sizePx > 5.5f) {
                            accents.secondaryGlow.copy(alpha = (1f - sp) * 0.98f)
                        } else {
                            accents.primaryGlow.copy(alpha = (1f - sp) * 0.96f)
                        }
                        if (spark.speedFrac > 0.45f) {
                            val tailR = (r - 24f).coerceAtLeast(0f)
                            drawLine(
                                color = sparkCol.copy(alpha = (1f - sp) * 0.75f),
                                start = Offset(cx + cos(spark.angleRad) * tailR, cy + sin(spark.angleRad) * tailR),
                                end = Offset(ex, ey),
                                strokeWidth = spark.sizePx * 0.65f,
                                cap = StrokeCap.Round
                            )
                        }
                        drawCircle(
                            color = sparkCol,
                            radius = spark.sizePx * (1f - sp * 0.42f),
                            center = Offset(ex, ey)
                        )
                    }
                }
            }

            // Core impact flash
            if (flashAlpha > 0f) {
                drawRect(color = HudWhite.copy(alpha = flashAlpha * 0.34f))
                drawCircle(
                    color = accents.primaryGlow.copy(alpha = flashAlpha * 0.78f),
                    radius = maxDim * 0.48f,
                    center = Offset(cx, cy)
                )
            }
        }

        // High-contrast neon confirmation banner on magnetic lock-in
        if (bannerAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 132.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianVoid.copy(alpha = 0.92f * bannerAlpha),
                    border = BorderStroke(
                        1.8.dp,
                        accents.primaryGlow.copy(alpha = bannerAlpha)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 26.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = accents.primaryGlow.copy(alpha = bannerAlpha),
                                modifier = Modifier.size(8.dp)
                            ) {}
                            Text(
                                text = bannerTitle,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.6.sp
                                ).neonGlow(accents.primaryGlow, blur = 18f, alpha = 0.9f),
                                color = accents.primaryGlow.copy(alpha = bannerAlpha)
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = bannerSubtitle,
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                            color = HudWhite.copy(alpha = 0.94f * bannerAlpha)
                        )
                    }
                }
            }
        }
    }
}
