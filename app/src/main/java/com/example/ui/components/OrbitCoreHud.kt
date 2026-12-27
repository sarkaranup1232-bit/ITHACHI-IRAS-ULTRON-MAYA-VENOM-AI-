package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.CoreVisualMode
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SharinganCrimson
import com.example.ui.theme.VenomBioMagenta
import com.example.ui.theme.VenomCrimson
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun OrbitCoreHud(
    mode: CoreVisualMode,
    isListening: Boolean,
    isThinking: Boolean,
    isSpeaking: Boolean,
    isBoosted: Boolean,
    isDeepPath: Boolean = false,
    isWakeChime: Boolean = false,
    isPaused: Boolean = false,
    isError: Boolean = false,
    reducedMotion: Boolean = false,
    waveformStrokeDp: Float = 3.5f,
    waveformSpeed: Float = 1.0f,
    audioLevel: Float,
    onCoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalHudAccents.current
    val primaryColor by animateColorAsState(
        targetValue = if (isError) Color(0xFFFF4D5A) else accents.primaryGlow,
        animationSpec = tween(420),
        label = "orb_primary"
    )
    val secondaryColor by animateColorAsState(
        targetValue = if (isWakeChime) Color(0xFF66FFE3) else accents.secondaryGlow,
        animationSpec = tween(420),
        label = "orb_secondary"
    )

    val advancedOptical = isThinking || isBoosted || isDeepPath
    val mangekyoMorph by animateFloatAsState(
        targetValue = if (advancedOptical) 1f else 0f,
        animationSpec = tween(if (reducedMotion) 120 else 650, easing = FastOutSlowInEasing),
        label = "mangekyo_morph"
    )

    val baseSpeedFactor = when {
        isPaused -> 2.4f
        isWakeChime -> 0.50f
        isBoosted -> 0.44f
        isThinking -> 0.52f
        isListening -> 0.68f
        isSpeaking -> 0.74f
        mode == CoreVisualMode.VENOM -> 0.72f
        mode == CoreVisualMode.ULTRON -> 0.85f
        mode == CoreVisualMode.IRIS -> 0.92f
        mode == CoreVisualMode.ITACHI -> 1.25f
        mode == CoreVisualMode.MAYA -> 1.18f
        else -> 1f
    }
    val speedFactor = (baseSpeedFactor / (accents.emotionSpeedMultiplier * waveformSpeed).coerceAtLeast(0.45f)).coerceIn(0.25f, 2.5f)

    val infinite = rememberInfiniteTransition(label = "mousomi_orb")
    val ringRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween((14000 * speedFactor).toInt().coerceAtLeast(2200), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_rotation"
    )
    val counterRotation by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween((9200 * speedFactor).toInt().coerceAtLeast(2000), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "counter_rotation"
    )
    val baseBreatheMs = when {
        isListening || isSpeaking -> 480
        mode == CoreVisualMode.VENOM -> 1050
        mode == CoreVisualMode.ULTRON -> 1300
        mode == CoreVisualMode.IRIS -> 1500
        mode == CoreVisualMode.MAYA -> 2100
        else -> 1850
    }
    val breathe by infinite.animateFloat(
        initialValue = 0.965f,
        targetValue = if (isListening || isSpeaking || isBoosted) 1.055f else 1.025f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (baseBreatheMs / accents.emotionPulseMultiplier.coerceAtLeast(0.55f)).toInt().coerceIn(360, 3600),
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breathe"
    )
    val scanWave by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (mode == CoreVisualMode.IRIS) 1600 else 2500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_wave"
    )

    val smoothLevel by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = tween(90),
        label = "smooth_voice_level"
    )

    val effectiveBreathe = if (reducedMotion) 1f else breathe
    val effectiveSpin = if (reducedMotion) 0f else ringRotation
    val effectiveCounter = if (reducedMotion) 0f else counterRotation
    val orbScale = effectiveBreathe + smoothLevel * 0.06f

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val diameter = minOf(maxWidth, maxHeight).coerceAtMost(360.dp)
        val orbSize = diameter * 0.72f

        Box(
            modifier = Modifier.size(diameter),
            contentAlignment = Alignment.Center
        ) {
            // 5 COMPLETELY DISTINCT OUTER ORBITAL & ANIMATION SYSTEMS PER AGENT
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f

                // Ambient bloom aura
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = if (isListening || isSpeaking || isBoosted) 0.65f else 0.42f),
                            secondaryColor.copy(alpha = if (isListening || isSpeaking || isBoosted) 0.30f else 0.20f),
                            primaryColor.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxR
                    ),
                    radius = maxR,
                    center = center
                )

                // Voice-reactive harmonic spectrum bars (present across modes with distinct density/cap)
                val waveBase = maxR * 0.74f
                val bars = when (mode) {
                    CoreVisualMode.ULTRON -> 36
                    CoreVisualMode.VENOM -> 32
                    CoreVisualMode.MAYA -> 60
                    else -> 48
                }
                for (i in 0 until bars) {
                    val deg = i * (360f / bars)
                    val rad = Math.toRadians(deg.toDouble())
                    val harmonic = (sin(rad * 4.0 + Math.toRadians(effectiveSpin.toDouble())) * 0.5 + 0.5).toFloat()
                    val amp = when {
                        isPaused -> 0.05f
                        isWakeChime -> 0.42f + harmonic * 0.58f
                        isError -> 0.35f + harmonic * 0.55f
                        isListening -> 0.25f + smoothLevel * 0.98f * (0.4f + harmonic * 0.6f)
                        isSpeaking -> 0.32f + harmonic * 0.64f
                        isThinking -> 0.24f + harmonic * 0.44f
                        isBoosted -> 0.28f + harmonic * 0.48f
                        else -> 0.09f + harmonic * 0.16f
                    }
                    val len = maxR * 0.105f * amp
                    drawLine(
                        color = if (i % 4 == 0) secondaryColor.copy(alpha = if (isPaused) 0.45f else 0.95f)
                        else primaryColor.copy(alpha = if (isPaused) 0.35f else 0.74f),
                        start = Offset(
                            center.x + (cos(rad) * waveBase).toFloat(),
                            center.y + (sin(rad) * waveBase).toFloat()
                        ),
                        end = Offset(
                            center.x + (cos(rad) * (waveBase + len)).toFloat(),
                            center.y + (sin(rad) * (waveBase + len)).toFloat()
                        ),
                        strokeWidth = waveformStrokeDp.coerceIn(1.5f, 8f) * if (mode == CoreVisualMode.ULTRON) 1.2f else 1f,
                        cap = if (mode == CoreVisualMode.ULTRON) StrokeCap.Square else StrokeCap.Round
                    )
                }

                when (mode) {
                    CoreVisualMode.ITACHI -> {
                        // Shinobi Seal 8-point kunai rune markers + crimson Sharingan seal rings
                        val sealR = maxR * 0.87f
                        rotate(degrees = effectiveSpin, pivot = center) {
                            drawCircle(
                                color = SharinganCrimson.copy(alpha = 0.65f),
                                radius = sealR,
                                center = center,
                                style = Stroke(width = 2.4f)
                            )
                            for (k in 0 until 6) {
                                val angle = k * (PI.toFloat() / 3f)
                                val sx = center.x + cos(angle) * sealR
                                val sy = center.y + sin(angle) * sealR
                                drawCircle(
                                    color = if (k % 2 == 0) SharinganCrimson else secondaryColor,
                                    radius = 5.5f,
                                    center = Offset(sx, sy)
                                )
                            }
                        }
                        rotate(degrees = effectiveCounter, pivot = center) {
                            val arcR = maxR * 0.94f
                            for (q in 0 until 4) {
                                drawArc(
                                    color = primaryColor.copy(alpha = 0.84f),
                                    startAngle = q * 90f + 16f,
                                    sweepAngle = 54f,
                                    useCenter = false,
                                    topLeft = Offset(center.x - arcR, center.y - arcR),
                                    size = Size(arcR * 2f, arcR * 2f),
                                    style = Stroke(width = 3.2f, cap = StrokeCap.Square)
                                )
                            }
                        }
                    }

                    CoreVisualMode.ULTRON -> {
                        // Titanium Hexagonal Armor Polygon + Diagonal Mecha Crosshairs + Rotating Segmented Bus
                        val hexR = maxR * 0.89f
                        rotate(degrees = effectiveSpin * 0.7f, pivot = center) {
                            val hexPath = Path()
                            for (v in 0 until 6) {
                                val a = v * (PI.toFloat() / 3f)
                                val px = center.x + cos(a) * hexR
                                val py = center.y + sin(a) * hexR
                                if (v == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
                            }
                            hexPath.close()
                            drawPath(hexPath, color = primaryColor.copy(alpha = 0.65f), style = Stroke(width = 2.6f))
                        }
                        rotate(degrees = effectiveCounter, pivot = center) {
                            val arcR = maxR * 0.83f
                            for (s in 0 until 8) {
                                drawArc(
                                    color = if (s % 2 == 0) secondaryColor.copy(alpha = 0.92f) else primaryColor.copy(alpha = 0.70f),
                                    startAngle = s * 45f + 5f,
                                    sweepAngle = 32f,
                                    useCenter = false,
                                    topLeft = Offset(center.x - arcR, center.y - arcR),
                                    size = Size(arcR * 2f, arcR * 2f),
                                    style = Stroke(width = 5.5f, cap = StrokeCap.Butt)
                                )
                            }
                        }
                        // Tactical corner crosshairs
                        for (c in 0 until 4) {
                            val a = (c * 90f + 45f) * (PI.toFloat() / 180f)
                            drawLine(
                                color = secondaryColor.copy(alpha = 0.85f),
                                start = Offset(center.x + cos(a) * maxR * 0.78f, center.y + sin(a) * maxR * 0.78f),
                                end = Offset(center.x + cos(a) * maxR * 0.98f, center.y + sin(a) * maxR * 0.98f),
                                strokeWidth = 3f
                            )
                        }
                    }

                    CoreVisualMode.IRIS -> {
                        // Expanding twin sonar rings + 360° sweeping radar beam + HUD prism ticks
                        if (!reducedMotion) {
                            for (waveIdx in 0..1) {
                                val phase = (scanWave + waveIdx * 0.5f) % 1f
                                val wr = maxR * (0.56f + phase * 0.43f)
                                drawCircle(
                                    color = secondaryColor.copy(alpha = (1f - phase) * 0.78f),
                                    radius = wr,
                                    center = center,
                                    style = Stroke(width = 3f)
                                )
                            }
                        }
                        val sweepR = maxR * 0.92f
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(Color.Transparent, primaryColor.copy(alpha = 0.32f), secondaryColor.copy(alpha = 0.65f)),
                                center = center
                            ),
                            startAngle = effectiveSpin,
                            sweepAngle = 65f,
                            useCenter = true,
                            topLeft = Offset(center.x - sweepR, center.y - sweepR),
                            size = Size(sweepR * 2f, sweepR * 2f)
                        )
                    }

                    CoreVisualMode.MAYA -> {
                        // Flowing double harmonic aurora sine-wave orbit + orbiting rose starlight pearls
                        val baseOrbit = maxR * 0.87f
                        val phaseRad = effectiveSpin * (PI.toFloat() / 180f)
                        val wavePath1 = Path()
                        val wavePath2 = Path()
                        val steps = 72
                        for (i in 0..steps) {
                            val a = (i.toFloat() / steps) * 2f * PI.toFloat()
                            val r1 = baseOrbit + sin(a * 5f + phaseRad * 2f) * (maxR * 0.055f)
                            val r2 = baseOrbit - sin(a * 5f - phaseRad * 1.5f) * (maxR * 0.045f)
                            val x1 = center.x + cos(a) * r1
                            val y1 = center.y + sin(a) * r1
                            val x2 = center.x + cos(a) * r2
                            val y2 = center.y + sin(a) * r2
                            if (i == 0) {
                                wavePath1.moveTo(x1, y1)
                                wavePath2.moveTo(x2, y2)
                            } else {
                                wavePath1.lineTo(x1, y1)
                                wavePath2.lineTo(x2, y2)
                            }
                        }
                        drawPath(wavePath1, color = primaryColor.copy(alpha = 0.78f), style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                        drawPath(wavePath2, color = secondaryColor.copy(alpha = 0.64f), style = Stroke(width = 2.2f, cap = StrokeCap.Round))
                        for (p in 0 until 5) {
                            val a = p * (2f * PI.toFloat() / 5f) + phaseRad
                            val pr = maxR * 0.94f
                            drawCircle(
                                color = HudWhite.copy(alpha = 0.88f),
                                radius = 4f,
                                center = Offset(center.x + cos(a) * pr, center.y + sin(a) * pr)
                            )
                        }
                    }

                    CoreVisualMode.VENOM -> {
                        // External writhing symbiote tentacles + jagged crimson claw spikes beyond orb rim
                        val radPhase = effectiveSpin * (PI.toFloat() / 180f)
                        for (t in 0 until 10) {
                            val a = t * (2f * PI.toFloat() / 10f) + radPhase * 0.5f
                            val startDist = maxR * 0.68f
                            val midDist = maxR * 0.84f
                            val endDist = maxR * (0.94f + 0.05f * sin(radPhase * 3f + t))
                            val bend = sin(radPhase * 2.4f + t * 1.3f) * 0.32f
                            val p = Path().apply {
                                moveTo(center.x + cos(a) * startDist, center.y + sin(a) * startDist)
                                quadraticTo(
                                    center.x + cos(a + bend) * midDist,
                                    center.y + sin(a + bend) * midDist,
                                    center.x + cos(a - bend * 0.5f) * endDist,
                                    center.y + sin(a - bend * 0.5f) * endDist
                                )
                            }
                            drawPath(p, color = Color.Black.copy(alpha = 0.85f), style = Stroke(width = 9.5f, cap = StrokeCap.Round))
                            drawPath(
                                p,
                                color = if (t % 2 == 0) VenomCrimson.copy(alpha = 0.88f) else VenomBioMagenta.copy(alpha = 0.72f),
                                style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                            )
                        }
                    }
                }
            }

            // Center Core Orb
            Box(
                modifier = Modifier
                    .size(orbSize)
                    .scale(orbScale)
                    .clip(CircleShape)
                    .background(ObsidianVoid)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true, color = primaryColor),
                        onClick = onCoreClick
                    )
                    .testTag("orbit_core_center_button"),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = mode,
                    transitionSpec = {
                        (fadeIn(tween(380)) + scaleIn(tween(380), initialScale = 0.86f))
                            .togetherWith(fadeOut(tween(260)))
                    },
                    label = "orb_mode_switch"
                ) { targetMode ->
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(targetMode.orbDrawable)
                    } else null
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = targetMode.orbDrawable,
                            contentDescription = "${targetMode.displayName} 3D orb",
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (targetMode == CoreVisualMode.VENOM) {
                            VenomSymbioteOrbCanvas(
                                phaseDeg = effectiveSpin,
                                pulse = if (isListening || isSpeaking || isBoosted) 1f else 0.55f,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // Optical Sharingan / Mangekyo overlay for ITACHI or deep thinking
                if (mode == CoreVisualMode.ITACHI || advancedOptical) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawOpticalSharinganLayer(
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.minDimension / 2f,
                            rotationDeg = effectiveSpin,
                            mangekyoMorph = mangekyoMorph,
                            accent = if (mode == CoreVisualMode.ITACHI) SharinganCrimson else primaryColor,
                            secondary = secondaryColor
                        )
                    }
                }

                // Glowing neon rim bevel
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                secondaryColor,
                                primaryColor.copy(alpha = 0.35f),
                                primaryColor
                            )
                        ),
                        radius = size.minDimension / 2f - 2f,
                        style = Stroke(width = 4.5f)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawOpticalSharinganLayer(
    center: Offset,
    radius: Float,
    rotationDeg: Float,
    mangekyoMorph: Float,
    accent: Color,
    secondary: Color
) {
    val irisRingR = radius * 0.56f
    val tomoeAlpha = (1f - mangekyoMorph).coerceIn(0f, 1f) * 0.85f
    val bladeAlpha = mangekyoMorph.coerceIn(0f, 1f) * 0.92f

    drawCircle(
        color = accent.copy(alpha = 0.42f),
        radius = irisRingR,
        center = center,
        style = Stroke(width = 2.4f)
    )
    drawCircle(
        color = ObsidianVoid.copy(alpha = 0.58f),
        radius = radius * 0.14f,
        center = center
    )
    drawCircle(
        color = secondary.copy(alpha = 0.85f),
        radius = radius * 0.14f,
        center = center,
        style = Stroke(width = 2f)
    )

    rotate(degrees = rotationDeg, pivot = center) {
        if (tomoeAlpha > 0.02f) {
            for (k in 0 until 3) {
                val baseAngle = k * 120.0
                val rad = Math.toRadians(baseAngle)
                val tx = center.x + (cos(rad) * irisRingR).toFloat()
                val ty = center.y + (sin(rad) * irisRingR).toFloat()

                val tailRad = Math.toRadians(baseAngle + 28.0)
                val tailX = center.x + (cos(tailRad) * (irisRingR * 0.97f)).toFloat()
                val tailY = center.y + (sin(tailRad) * (irisRingR * 0.97f)).toFloat()

                drawLine(
                    color = accent.copy(alpha = tomoeAlpha),
                    start = Offset(tx, ty),
                    end = Offset(tailX, tailY),
                    strokeWidth = radius * 0.065f,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = accent.copy(alpha = tomoeAlpha),
                    radius = radius * 0.078f,
                    center = Offset(tx, ty)
                )
                drawCircle(
                    color = HudWhite.copy(alpha = tomoeAlpha * 0.7f),
                    radius = radius * 0.026f,
                    center = Offset(tx, ty)
                )
            }
        }

        if (bladeAlpha > 0.02f) {
            val bladeOuter = radius * 0.64f * (0.4f + 0.6f * mangekyoMorph)
            val bladeInner = radius * 0.15f
            for (k in 0 until 3) {
                val angleDeg = k * 120f
                rotate(degrees = angleDeg, pivot = center) {
                    val path = Path().apply {
                        moveTo(center.x, center.y - bladeInner)
                        cubicTo(
                            center.x + radius * 0.34f, center.y - radius * 0.22f,
                            center.x + radius * 0.42f, center.y - radius * 0.56f,
                            center.x + radius * 0.04f, center.y - bladeOuter
                        )
                        cubicTo(
                            center.x - radius * 0.14f, center.y - radius * 0.52f,
                            center.x - radius * 0.10f, center.y - radius * 0.26f,
                            center.x, center.y - bladeInner
                        )
                        close()
                    }
                    drawPath(path = path, color = accent.copy(alpha = bladeAlpha * 0.42f))
                    drawPath(path = path, color = accent.copy(alpha = bladeAlpha), style = Stroke(width = 2.6f))
                }
            }
        }
    }
}

@Composable
private fun VenomSymbioteOrbCanvas(
    phaseDeg: Float,
    pulse: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension / 2f
        val radPhase = (phaseDeg * PI / 180.0).toFloat()

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    VenomCrimson.copy(alpha = (0.20f * pulse).coerceAtMost(0.32f)),
                    Color.Transparent,
                    Color(0xFF0A0105).copy(alpha = 0.55f)
                ),
                center = Offset(cx, cy),
                radius = r
            ),
            radius = r,
            center = Offset(cx, cy)
        )

        for (i in 0 until 12) {
            val sporeAngle = (i * (2f * PI.toFloat() / 12f)) - radPhase * 0.7f
            val dist = r * (0.76f + sin(radPhase * 1.8f + i * 1.4f) * 0.14f)
            val sx = cx + cos(sporeAngle) * dist
            val sy = cy + sin(sporeAngle) * dist
            drawCircle(
                color = if (i % 3 == 0) VenomBioMagenta.copy(alpha = 0.72f) else VenomCrimson.copy(alpha = 0.85f),
                radius = (if (i % 2 == 0) 4.2f else 2.8f) * (0.8f + pulse * 0.35f),
                center = Offset(sx, sy)
            )
        }

        for (i in 0 until 8) {
            val baseAngle = (i * (2f * PI.toFloat() / 8f)) + radPhase * 0.45f
            val path = Path().apply {
                val startR = r * 0.34f
                val midR = r * 0.64f
                val wave = sin(radPhase * 2f + i * 1.15f) * 0.28f
                val endR = r * 0.96f
                moveTo(cx + cos(baseAngle) * startR, cy + sin(baseAngle) * startR)
                quadraticTo(
                    cx + cos(baseAngle + wave) * midR,
                    cy + sin(baseAngle + wave) * midR,
                    cx + cos(baseAngle - wave * 0.6f) * endR,
                    cy + sin(baseAngle - wave * 0.6f) * endR
                )
            }
            drawPath(
                path = path,
                color = if (i % 2 == 0) VenomCrimson.copy(alpha = 0.72f) else VenomBioMagenta.copy(alpha = 0.54f),
                style = Stroke(width = 3.2f, cap = StrokeCap.Round)
            )
        }

        val eyeLift = cy - r * 0.06f
        val leftEye = Path().apply {
            moveTo(cx - r * 0.52f, eyeLift - r * 0.17f)
            quadraticTo(cx - r * 0.24f, eyeLift - r * 0.04f, cx - r * 0.11f, eyeLift + r * 0.13f)
            quadraticTo(cx - r * 0.34f, eyeLift + r * 0.16f, cx - r * 0.52f, eyeLift - r * 0.17f)
            close()
        }
        val rightEye = Path().apply {
            moveTo(cx + r * 0.52f, eyeLift - r * 0.17f)
            quadraticTo(cx + r * 0.24f, eyeLift - r * 0.04f, cx + r * 0.11f, eyeLift + r * 0.13f)
            quadraticTo(cx + r * 0.34f, eyeLift + r * 0.16f, cx + r * 0.52f, eyeLift - r * 0.17f)
            close()
        }
        drawPath(path = leftEye, color = VenomCrimson.copy(alpha = 0.45f), style = Stroke(width = 6.5f))
        drawPath(path = rightEye, color = VenomCrimson.copy(alpha = 0.45f), style = Stroke(width = 6.5f))
        drawPath(path = leftEye, color = HudWhite.copy(alpha = 0.96f))
        drawPath(path = leftEye, color = VenomCrimson, style = Stroke(width = 2.2f))
        drawPath(path = rightEye, color = HudWhite.copy(alpha = 0.96f))
        drawPath(path = rightEye, color = VenomCrimson, style = Stroke(width = 2.2f))
    }
}
