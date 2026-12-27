package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ThemeSurfacePreset
import com.example.ui.theme.CoreVisualMode
import com.example.ui.theme.HudSilver
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SharinganCrimson
import com.example.ui.theme.neonGlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HudBackdrop(
    isBoosted: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val accents = LocalHudAccents.current
    val tintColor by animateColorAsState(
        targetValue = accents.primaryGlow.copy(alpha = if (isBoosted) 0.46f else 0.32f),
        animationSpec = tween(420),
        label = "backdrop_tint"
    )
    val secondaryTint by animateColorAsState(
        targetValue = accents.secondaryGlow.copy(alpha = if (isBoosted) 0.24f else 0.16f),
        animationSpec = tween(420),
        label = "backdrop_sec_tint"
    )
    val deepBg by animateColorAsState(
        targetValue = accents.deepTint,
        animationSpec = tween(480),
        label = "backdrop_deep"
    )
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hud_backdrop_1798286927229)
    } else {
        null
    }
    val infinite = rememberInfiniteTransition(label = "backdrop_alive")
    val ambientPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambient_phase"
    )

    val baseBg = when (accents.surfacePreset) {
        ThemeSurfacePreset.DARK_NEON -> ObsidianVoid
        ThemeSurfacePreset.OLED_BLACK -> Color.Black
        ThemeSurfacePreset.LIGHT_HUD -> Color(0xFF14213D)
    }
    val imgAlpha = when (accents.surfacePreset) {
        ThemeSurfacePreset.DARK_NEON -> 0.62f
        ThemeSurfacePreset.OLED_BLACK -> 0.16f
        ThemeSurfacePreset.LIGHT_HUD -> 0.25f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
    ) {
        AsyncImage(
            model = R.drawable.img_hud_backdrop_1798286927229,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(imgAlpha)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            tintColor,
                            deepBg.copy(alpha = if (accents.surfacePreset == ThemeSurfacePreset.OLED_BLACK) 0.50f else 0.72f),
                            baseBg.copy(alpha = if (accents.surfacePreset == ThemeSurfacePreset.OLED_BLACK) 0.96f else 0.84f)
                        ),
                        radius = 1280f
                    )
                )
        )
        // Secondary ambient neon corner nebula for luxurious multi-layered dark depth
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val phaseRad = ambientPhase * 2f * PI.toFloat()

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryTint, Color.Transparent),
                    center = Offset(w * 0.85f, h * 0.14f),
                    radius = w * 0.75f
                ),
                radius = w * 0.75f,
                center = Offset(w * 0.85f, h * 0.14f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tintColor.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(w * 0.15f, h * 0.82f),
                    radius = w * 0.70f
                ),
                radius = w * 0.70f,
                center = Offset(w * 0.15f, h * 0.82f)
            )

            when (accents.mode) {
                CoreVisualMode.VENOM -> {
                    // Creeping crimson symbiote veins from screen corners + pulsing bio nodules
                    for (v in 0 until 10) {
                        val fromLeft = v % 2 == 0
                        val startX = if (fromLeft) 0f else w
                        val startY = (v / 10f) * h + sin(phaseRad + v) * 26f
                        val ctrlX = if (fromLeft) w * (0.22f + 0.06f * sin(phaseRad + v)) else w * (0.78f - 0.06f * sin(phaseRad + v))
                        val ctrlY = startY + cos(phaseRad * 2f + v) * 62f
                        val endX = if (fromLeft) w * 0.36f else w * 0.64f
                        val endY = startY + (if (v < 5) 95f else -95f)
                        val p = Path().apply {
                            moveTo(startX, startY)
                            quadraticTo(ctrlX, ctrlY, endX, endY)
                        }
                        drawPath(path = p, color = Color.Black.copy(alpha = 0.60f), style = Stroke(width = 16f, cap = StrokeCap.Round))
                        drawPath(path = p, color = accents.primaryGlow.copy(alpha = 0.32f), style = Stroke(width = 3.5f, cap = StrokeCap.Round))
                    }
                    for (i in 0 until 16) {
                        val px = ((i * 73.1f) % 100f) / 100f * w + sin(phaseRad + i) * 20f
                        val py = ((1f - (ambientPhase + i * 0.08f) % 1f)) * h
                        drawCircle(
                            color = if (i % 3 == 0) accents.secondaryGlow.copy(alpha = 0.42f)
                            else accents.primaryGlow.copy(alpha = 0.32f),
                            radius = if (i % 4 == 0) 5f else 3f,
                            center = Offset(px, py)
                        )
                    }
                }
                CoreVisualMode.ULTRON -> {
                    // Precision diagonal + orthogonal cyber tactical matrix + sweeping scanbeam
                    val step = w / 7f
                    for (x in 0..7) {
                        drawLine(
                            color = accents.primaryGlow.copy(alpha = 0.11f),
                            start = Offset(x * step, 0f),
                            end = Offset(x * step, h),
                            strokeWidth = 1.4f
                        )
                    }
                    val yOffset = (ambientPhase * step) % step
                    var y = -step + yOffset
                    while (y < h + step) {
                        drawLine(
                            color = accents.secondaryGlow.copy(alpha = 0.09f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.4f
                        )
                        y += step
                    }
                    val scanY = ambientPhase * h
                    drawLine(
                        brush = Brush.horizontalGradient(listOf(Color.Transparent, accents.secondaryGlow.copy(alpha = 0.38f), Color.Transparent)),
                        start = Offset(0f, scanY),
                        end = Offset(w, scanY),
                        strokeWidth = 4f
                    )
                }
                CoreVisualMode.IRIS -> {
                    // Holographic cyan radar sweep + concentric interference arcs
                    val sweepY = ambientPhase * h
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, accents.primaryGlow.copy(alpha = 0.16f), Color.Transparent),
                            startY = sweepY - 90f,
                            endY = sweepY + 90f
                        ),
                        topLeft = Offset(0f, sweepY - 90f),
                        size = Size(w, 180f)
                    )
                    for (r in 1..3) {
                        val pulseR = ((ambientPhase + r * 0.33f) % 1f) * w * 0.85f
                        drawCircle(
                            color = accents.secondaryGlow.copy(alpha = (1f - pulseR / (w * 0.85f)) * 0.18f),
                            radius = pulseR,
                            center = Offset(w / 2f, h * 0.38f),
                            style = Stroke(width = 2.2f)
                        )
                    }
                }
                CoreVisualMode.MAYA -> {
                    // Flowing dual-strand aurora silk ribbons + glowing starlight bokeh
                    val ribbon = Path()
                    val baseY = h * 0.36f
                    ribbon.moveTo(0f, baseY)
                    for (stepX in 0..16) {
                        val x = (stepX / 16f) * w
                        val y = baseY + sin(phaseRad + stepX * 0.55f) * 58f
                        ribbon.lineTo(x, y)
                    }
                    drawPath(
                        path = ribbon,
                        brush = Brush.horizontalGradient(listOf(Color.Transparent, accents.primaryGlow.copy(alpha = 0.24f), accents.secondaryGlow.copy(alpha = 0.24f), Color.Transparent)),
                        style = Stroke(width = 18f, cap = StrokeCap.Round)
                    )
                    for (i in 0 until 18) {
                        val px = ((i * 63.7f) % 100f) / 100f * w + cos(phaseRad + i) * 24f
                        val py = ((1f - (ambientPhase * 0.55f + i * 0.08f) % 1f)) * h
                        val r = if (i % 5 == 0) 28f else if (i % 3 == 0) 6.5f else 3.4f
                        drawCircle(
                            color = (if (i % 2 == 0) accents.primaryGlow else accents.secondaryGlow)
                                .copy(alpha = if (r > 10f) 0.09f else 0.38f),
                            radius = r,
                            center = Offset(px, py)
                        )
                    }
                }
                CoreVisualMode.ITACHI -> {
                    // Floating Sharingan crimson & emerald embers + drifting mist rings
                    for (r in 1..2) {
                        val ringR = ((ambientPhase + r * 0.45f) % 1f) * w * 0.78f
                        drawCircle(
                            color = SharinganCrimson.copy(alpha = (1f - ringR / (w * 0.78f)) * 0.14f),
                            radius = ringR,
                            center = Offset(w * 0.5f, h * 0.36f),
                            style = Stroke(width = 2.0f)
                        )
                    }
                    for (i in 0 until 24) {
                        val px = ((i * 57.3f) % 100f) / 100f * w + sin(phaseRad * 1.5f + i) * 26f
                        val py = ((1f - (ambientPhase + i * 0.06f) % 1f)) * h
                        drawCircle(
                            color = if (i % 3 == 0) SharinganCrimson.copy(alpha = 0.44f)
                            else accents.primaryGlow.copy(alpha = 0.32f),
                            radius = if (i % 4 == 0) 4.8f else 2.8f,
                            center = Offset(px, py)
                        )
                    }
                }
            }
        }
        content()
    }
}

@Composable
fun HudGlassCard(
    modifier: Modifier = Modifier,
    highlightBorder: Boolean = false,
    shape: Shape? = null,
    content: @Composable () -> Unit
) {
    val accents = LocalHudAccents.current
    val resolvedShape = shape ?: accents.cardShape
    val infinite = rememberInfiniteTransition(label = "card_border_spill")
    val sheenPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (accents.mode) {
                    CoreVisualMode.VENOM -> if (highlightBorder) 1400 else 2400
                    CoreVisualMode.ULTRON -> if (highlightBorder) 1800 else 3000
                    CoreVisualMode.IRIS -> if (highlightBorder) 2000 else 3200
                    CoreVisualMode.MAYA -> if (highlightBorder) 2600 else 4400
                    CoreVisualMode.ITACHI -> if (highlightBorder) 2200 else 3800
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "card_sheen_phase"
    )
    val glowAlpha = (if (highlightBorder) 0.78f else 0.48f) + sheenPhase * (if (highlightBorder) 0.22f else 0.32f)
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            accents.primaryGlow.copy(alpha = glowAlpha.coerceAtMost(1f)),
            accents.secondaryGlow.copy(alpha = (0.58f + sheenPhase * 0.38f).coerceAtMost(1f)),
            Color.White.copy(alpha = if (highlightBorder) 0.56f * sheenPhase else 0.24f * sheenPhase),
            accents.cardBorder.copy(alpha = 0.94f),
            accents.primaryGlow.copy(alpha = glowAlpha.coerceAtMost(1f))
        ),
        start = Offset(sheenPhase * 220f, 0f),
        end = Offset(480f - sheenPhase * 180f, 260f)
    )
    Surface(
        modifier = modifier,
        shape = resolvedShape,
        color = accents.cardColor.copy(alpha = 0.84f),
        border = BorderStroke(if (highlightBorder) 1.65.dp else 1.25.dp, borderBrush),
        tonalElevation = 4.dp
    ) {
        Box {
            // Agent-unique animated neon card overlay layer
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val spillAlpha = if (highlightBorder) 0.24f + sheenPhase * 0.12f else 0.12f + sheenPhase * 0.08f

                // Radiant neon spill gradient across top and subtle bottom aura
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            accents.primaryGlow.copy(alpha = spillAlpha * 0.65f),
                            accents.secondaryGlow.copy(alpha = spillAlpha * 0.35f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = h * 0.48f
                    )
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, accents.primaryGlow.copy(alpha = spillAlpha * 0.42f)),
                        startY = h * 0.65f,
                        endY = h
                    )
                )

                when (accents.mode) {
                    CoreVisualMode.ITACHI -> {
                        // Top-right rotating crimson seal ring + corner kunai brackets
                        val sealCenter = Offset(w - 22f, 22f)
                        rotate(degrees = sheenPhase * 180f, pivot = sealCenter) {
                            drawCircle(
                                color = SharinganCrimson.copy(alpha = 0.32f),
                                radius = 12f,
                                center = sealCenter,
                                style = Stroke(width = 1.8f)
                            )
                            drawLine(
                                color = SharinganCrimson.copy(alpha = 0.45f),
                                start = Offset(sealCenter.x - 10f, sealCenter.y),
                                end = Offset(sealCenter.x + 10f, sealCenter.y),
                                strokeWidth = 1.4f
                            )
                        }
                    }
                    CoreVisualMode.ULTRON -> {
                        // Traveling cyan data pulse along top & bottom cyber rail
                        val beamX = sheenPhase * w
                        drawLine(
                            brush = Brush.horizontalGradient(listOf(Color.Transparent, accents.secondaryGlow.copy(alpha = 0.7f), Color.Transparent)),
                            start = Offset(beamX - 55f, 2f),
                            end = Offset(beamX + 55f, 2f),
                            strokeWidth = 2.6f
                        )
                        drawCircle(color = accents.primaryGlow.copy(alpha = 0.5f), radius = 3f, center = Offset(14f, 14f))
                        drawCircle(color = accents.primaryGlow.copy(alpha = 0.5f), radius = 3f, center = Offset(w - 14f, h - 14f))
                    }
                    CoreVisualMode.IRIS -> {
                        // Vertical holographic sonar sweep across card face
                        val scanX = sheenPhase * w
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, accents.primaryGlow.copy(alpha = 0.14f), Color.Transparent),
                                startX = scanX - 45f,
                                endX = scanX + 45f
                            ),
                            topLeft = Offset(scanX - 45f, 0f),
                            size = Size(90f, h)
                        )
                    }
                    CoreVisualMode.MAYA -> {
                        // Flowing soft aurora wave across bottom edge of card
                        val p = Path()
                        p.moveTo(0f, h - 6f)
                        for (s in 0..8) {
                            val px = (s / 8f) * w
                            val py = h - 8f + sin(sheenPhase * 2f * PI.toFloat() + s * 0.9f) * 4f
                            p.lineTo(px, py)
                        }
                        drawPath(
                            path = p,
                            color = accents.primaryGlow.copy(alpha = 0.35f),
                            style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                        )
                    }
                    CoreVisualMode.VENOM -> {
                        // Crawling crimson symbiote veins hugging top-left and bottom-right corners
                        val v1 = Path().apply {
                            moveTo(0f, 18f)
                            quadraticTo(28f + sheenPhase * 18f, 6f, 58f + sheenPhase * 20f, 22f)
                        }
                        val v2 = Path().apply {
                            moveTo(w, h - 16f)
                            quadraticTo(w - 28f - sheenPhase * 18f, h - 6f, w - 58f - sheenPhase * 20f, h - 22f)
                        }
                        drawPath(v1, color = accents.primaryGlow.copy(alpha = 0.48f), style = Stroke(width = 2.8f, cap = StrokeCap.Round))
                        drawPath(v2, color = accents.secondaryGlow.copy(alpha = 0.45f), style = Stroke(width = 2.8f, cap = StrokeCap.Round))
                    }
                }
            }
            content()
        }
    }
}

@Composable
fun NeonGearButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Open Control Center & Settings"
) {
    val accents = LocalHudAccents.current
    val infinite = rememberInfiniteTransition(label = "gear_spin")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (accents.mode) {
                    CoreVisualMode.VENOM -> 8000
                    CoreVisualMode.ULTRON -> 12000
                    CoreVisualMode.IRIS -> 15000
                    CoreVisualMode.MAYA -> 22000
                    CoreVisualMode.ITACHI -> 18000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "gear_deg"
    )

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(accents.primaryGlow.copy(alpha = 0.14f))
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(listOf(accents.primaryGlow, accents.secondaryGlow)),
                shape = CircleShape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = accents.primaryGlow),
                role = Role.Button,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription }
            .testTag("top_settings_gear_button"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(24.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension * 0.46f
            val innerR = size.minDimension * 0.32f
            val teeth = 8

            rotate(degrees = spin, pivot = Offset(cx, cy)) {
                val path = Path()
                for (i in 0 until teeth) {
                    val a1 = (i * (2.0 * PI / teeth)).toFloat()
                    val step = (2.0 * PI / (teeth * 4)).toFloat()
                    val p0 = Offset(cx + cos(a1 - step) * innerR, cy + sin(a1 - step) * innerR)
                    val p1 = Offset(cx + cos(a1 - step * 0.55f) * outerR, cy + sin(a1 - step * 0.55f) * outerR)
                    val p2 = Offset(cx + cos(a1 + step * 0.55f) * outerR, cy + sin(a1 + step * 0.55f) * outerR)
                    val p3 = Offset(cx + cos(a1 + step) * innerR, cy + sin(a1 + step) * innerR)
                    if (i == 0) path.moveTo(p0.x, p0.y) else path.lineTo(p0.x, p0.y)
                    path.lineTo(p1.x, p1.y)
                    path.lineTo(p2.x, p2.y)
                    path.lineTo(p3.x, p3.y)
                }
                path.close()
                drawPath(path = path, color = accents.primaryGlow.copy(alpha = 0.25f))
                drawPath(
                    path = path,
                    brush = Brush.linearGradient(listOf(accents.secondaryGlow, accents.primaryGlow)),
                    style = Stroke(width = 2.1f, cap = StrokeCap.Round)
                )
            }
            drawCircle(
                color = accents.secondaryGlow,
                radius = size.minDimension * 0.14f,
                center = Offset(cx, cy),
                style = Stroke(width = 2f)
            )
            drawCircle(
                color = HudWhite,
                radius = size.minDimension * 0.055f,
                center = Offset(cx, cy)
            )
        }
    }
}

@Composable
fun StatusBadge(
    label: String,
    activeColor: Color,
    pulsing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accents = LocalHudAccents.current
    val infinite = rememberInfiniteTransition(label = "badge_pulse")
    val dotScale by infinite.animateFloat(
        initialValue = if (pulsing) 0.85f else 1f,
        targetValue = if (pulsing) 1.38f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "badge_dot"
    )
    Surface(
        modifier = modifier,
        shape = accents.buttonShape,
        color = activeColor.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, activeColor.copy(alpha = if (pulsing) 0.92f else 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .scale(dotScale)
                    .clip(CircleShape)
                    .background(activeColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    .neonGlow(activeColor, blur = 10f, alpha = 0.65f),
                color = activeColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun TelemetryRingCard(
    title: String,
    valueText: String,
    subtitle: String,
    progress: Float,
    accentColor: Color,
    modifier: Modifier = Modifier,
    ringSize: Dp = 86.dp
) {
    HudGlassCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = HudSilver,
                maxLines = 1
            )
            Box(
                modifier = Modifier.size(ringSize),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 7.dp.toPx()
                    val inset = strokeW / 2f + 2f
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)
                    drawArc(
                        color = accentColor.copy(alpha = 0.16f),
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = accentColor,
                        startAngle = 135f,
                        sweepAngle = 270f * progress.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        .neonGlow(accentColor, blur = 10f),
                    color = HudWhite,
                    maxLines = 1
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                maxLines = 1
            )
        }
    }
}
