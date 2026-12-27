package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GreetingStyle
import com.example.ui.theme.HudMuted
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.neonGlow

/**
 * Brief ~2.2s skippable cold-launch startup sequence inspired by Project ITACHI v2.0:
 * DORMANT -> ASSEMBLY -> ALIGNMENT -> OPTICAL ACTIVATION -> READY
 */
@Composable
fun StartupBootOverlay(
    visible: Boolean,
    reducedMotion: Boolean = false,
    greetingStyle: GreetingStyle = GreetingStyle.FRIENDLY,
    callSign: String = "Boss",
    onBootStart: () -> Unit,
    onBootMilestone: (Int) -> Unit = {},
    onComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    val accents = LocalHudAccents.current
    val progress = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        progress.snapTo(0f)
        onBootStart()
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = if (reducedMotion) 650 else 2250, easing = FastOutSlowInEasing)
        )
        onComplete()
    }

    val p = progress.value
    val milestoneStage = when {
        p >= 0.88f -> 4
        p >= 0.82f -> 3
        p >= 0.65f -> 2
        p >= 0.45f -> 1
        p >= 0.25f -> 0
        else -> -1
    }
    LaunchedEffect(milestoneStage) {
        if (milestoneStage >= 0) {
            onBootMilestone(milestoneStage)
        }
    }

    val phaseLabel = when {
        p < 0.20f -> "DORMANT"
        p < 0.45f -> "ASSEMBLY"
        p < 0.70f -> "ALIGNMENT"
        p < 0.90f -> "OPTICAL ACTIVATION"
        else -> "READY"
    }

    val fadeOut = if (p > 0.88f) ((1f - p) / 0.12f).coerceIn(0f, 1f) else 1f
    val modules = listOf(
        "CORTEX" to (p >= 0.25f),
        "MEMORY" to (p >= 0.45f),
        "VOICE" to (p >= 0.65f),
        "GUARDIAN" to (p >= 0.82f)
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accents.primaryGlow.copy(alpha = 0.18f * fadeOut),
                        ObsidianVoid.copy(alpha = 0.98f * fadeOut)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(260.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val baseR = size.minDimension * 0.42f

            // Outer stationary frame ring
            drawCircle(
                color = accents.primaryGlow.copy(alpha = 0.26f * fadeOut),
                radius = baseR,
                center = Offset(cx, cy),
                style = Stroke(width = 3f)
            )

            // Assembling sweep arc
            drawArc(
                color = accents.primaryGlow.copy(alpha = 0.95f * fadeOut),
                startAngle = -90f,
                sweepAngle = 360f * p,
                useCenter = false,
                topLeft = Offset(cx - baseR, cy - baseR),
                size = Size(baseR * 2f, baseR * 2f),
                style = Stroke(width = 6f, cap = StrokeCap.Round)
            )

            // Inner counter-aligning segmented ring
            val innerR = baseR * (0.62f + 0.14f * (1f - p))
            val rot = (1f - p) * 240f
            for (i in 0 until 6) {
                drawArc(
                    color = accents.secondaryGlow.copy(alpha = 0.82f * fadeOut),
                    startAngle = i * 60f + rot,
                    sweepAngle = 32f,
                    useCenter = false,
                    topLeft = Offset(cx - innerR, cy - innerR),
                    size = Size(innerR * 2f, innerR * 2f),
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )
            }

            // Optical activation shockwave ring near READY
            if (p >= 0.72f) {
                val waveT = ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)
                drawCircle(
                    color = accents.secondaryGlow.copy(alpha = (1f - waveT) * 0.72f),
                    radius = baseR * (0.55f + 0.65f * waveT),
                    center = Offset(cx, cy),
                    style = Stroke(width = (1f - waveT) * 6f + 1.5f)
                )
            }

            // Optical activation iris pulse
            drawCircle(
                color = accents.primaryGlow.copy(alpha = (0.20f + 0.52f * p) * fadeOut),
                radius = baseR * (0.18f + 0.20f * p),
                center = Offset(cx, cy)
            )
            drawCircle(
                color = HudWhite.copy(alpha = (0.22f + 0.72f * p) * fadeOut),
                radius = baseR * (0.06f + 0.05f * p),
                center = Offset(cx, cy)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 420.dp)
                .padding(horizontal = 24.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "MOUSOMI AI • ${accents.mode.displayName} CORE",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.0.sp
                ).neonGlow(accents.primaryGlow, blur = 18f, alpha = 0.85f),
                color = HudWhite.copy(alpha = fadeOut)
            )
            Spacer(modifier = Modifier.height(4.dp))
            val welcomeLine = when (greetingStyle) {
                GreetingStyle.FRIENDLY -> "Hello $callSign, systems are waking up smoothly."
                GreetingStyle.DIRECT -> "$callSign • Core online and ready."
                GreetingStyle.FORMAL -> "Good day $callSign. Diagnostics synchronized."
                GreetingStyle.CUSTOM -> "Welcome back, $callSign."
            }
            Text(
                text = welcomeLine,
                style = MaterialTheme.typography.bodySmall,
                color = HudWhite.copy(alpha = 0.85f * fadeOut)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = phaseLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.8.sp
                ).neonGlow(accents.primaryGlow, blur = 14f, alpha = 0.75f),
                color = accents.primaryGlow.copy(alpha = fadeOut)
            )
            Spacer(modifier = Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                modules.forEach { (name, ready) ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (ready) StatusEmerald.copy(alpha = 0.16f * fadeOut) else Color.White.copy(alpha = 0.05f * fadeOut),
                        border = BorderStroke(
                            1.dp,
                            if (ready) StatusEmerald.copy(alpha = 0.8f * fadeOut) else HudMuted.copy(alpha = 0.35f * fadeOut)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = (if (ready) StatusEmerald else HudMuted).copy(alpha = fadeOut),
                                modifier = Modifier.size(6.dp)
                            ) {}
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = (if (ready) HudWhite else HudMuted).copy(alpha = fadeOut)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            TextButton(
                onClick = onComplete,
                modifier = Modifier.testTag("skip_boot_button")
            ) {
                Text(
                    text = "SKIP BOOT",
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.4.sp),
                    color = HudMuted.copy(alpha = fadeOut)
                )
            }
        }
    }
}
