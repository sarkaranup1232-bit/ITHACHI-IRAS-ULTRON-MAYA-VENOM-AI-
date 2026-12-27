package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwipeDown
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.core.GuideStep
import com.example.core.ItachiAuditReport
import com.example.core.RiskSeverity
import com.example.core.UltronRoutineId
import com.example.core.VenomCacheReport
import com.example.core.VenomMacroPreset
import com.example.ui.theme.HudSilver
import com.example.ui.theme.HudWhite
import com.example.ui.theme.IrisCyan
import com.example.ui.theme.SharinganCrimson
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusError
import com.example.ui.theme.UltronCyan
import com.example.ui.theme.VenomCrimson
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reusable animated Robotic Reticle + Directional Arrow Canvas drawn over screenshots or previews
 * inside the app when Accessibility overlay is not active or during visual image guidance.
 */
@Composable
fun RoboticReticleOverlayCanvas(
    activeStep: GuideStep?,
    modifier: Modifier = Modifier
) {
    if (activeStep == null) return
    val transition = rememberInfiniteTransition(label = "robotic_reticle_canvas")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )
    val tint = runCatching { Color(android.graphics.Color.parseColor(activeStep.accentHex)) }.getOrDefault(IrisCyan)

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val bw = (activeStep.normalizedW * w).coerceIn(64f, w * 0.72f)
        val bh = (activeStep.normalizedH * h).coerceIn(36f, h * 0.45f)
        val cx = (activeStep.normalizedX * w).coerceIn(bw / 2f + 16f, w - bw / 2f - 16f)
        val cy = (activeStep.normalizedY * h).coerceIn(bh / 2f + 16f, h - bh / 2f - 16f)
        val pulse = 0.5f + 0.5f * sin(phase * 2f * PI.toFloat())
        val radius = maxOf(bw, bh) * 0.58f

        drawRoundRect(
            color = tint.copy(alpha = 0.16f + pulse * 0.12f),
            topLeft = Offset(cx - bw / 2f, cy - bh / 2f),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(14f, 14f)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(cx - bw / 2f, cy - bh / 2f),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(14f, 14f),
            style = Stroke(width = 3.5f)
        )

        drawCircle(
            color = tint.copy(alpha = 0.75f + 0.2f * pulse),
            radius = radius + pulse * 10f,
            center = Offset(cx, cy),
            style = Stroke(width = 3f)
        )
        rotate(degrees = phase * 360f, pivot = Offset(cx, cy)) {
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = radius * 0.80f,
                center = Offset(cx, cy),
                style = Stroke(
                    width = 2.2f,
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
                )
            )
        }

        // Animated arrow pointing directly at the target
        val fromAbove = cy > h * 0.35f
        val fromLeft = cx > w * 0.5f
        val bounce = sin(phase * 4f * PI.toFloat()) * 10f
        val tipX = if (fromLeft) cx - bw / 2f - 10f else cx + bw / 2f + 10f
        val tipY = if (fromAbove) cy - bh / 2f - 10f else cy + bh / 2f + 10f
        val tailX = (if (fromLeft) tipX - 68f else tipX + 68f) - (if (fromLeft) bounce else -bounce)
        val tailY = (if (fromAbove) tipY - 68f else tipY + 68f) - (if (fromAbove) bounce else -bounce)
        val shiftedTipX = tipX + (if (fromLeft) bounce * 0.4f else -bounce * 0.4f)
        val shiftedTipY = tipY + (if (fromAbove) bounce * 0.4f else -bounce * 0.4f)
        val angle = atan2((shiftedTipY - tailY).toDouble(), (shiftedTipX - tailX).toDouble())
        val head = 18f
        val arrowPath = Path().apply {
            moveTo(tailX, tailY)
            lineTo(shiftedTipX, shiftedTipY)
            moveTo(shiftedTipX - head * cos(angle - 0.52).toFloat(), shiftedTipY - head * sin(angle - 0.52).toFloat())
            lineTo(shiftedTipX, shiftedTipY)
            lineTo(shiftedTipX - head * cos(angle + 0.52).toFloat(), shiftedTipY - head * sin(angle + 0.52).toFloat())
        }
        drawPath(
            path = arrowPath,
            color = tint,
            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun ItachiAuditDialog(
    report: ItachiAuditReport,
    onDismiss: () -> Unit,
    onOpenAccess: () -> Unit
) {
    val scoreColor = when (report.overallSeverity) {
        RiskSeverity.SAFE -> StatusEmerald
        RiskSeverity.WARNING -> StatusAmber
        RiskSeverity.HIGH -> StatusError
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ObsidianCard,
            border = BorderStroke(1.5.dp, SharinganCrimson.copy(alpha = 0.85f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = SharinganCrimson)
                        Column {
                            Text("ITACHI FORENSIC AUDIT", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                            Text("Score ${report.safetyScore}/100 • ${report.overallSeverity.label}", style = MaterialTheme.typography.labelSmall, color = scoreColor)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close audit", tint = HudSilver)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusBadge("${report.scannedAlerts} ALERTS SCANNED", SharinganCrimson)
                    StatusBadge("${report.flaggedAlerts} FLAGGED", if (report.flaggedAlerts > 0) StatusError else StatusEmerald)
                    StatusBadge("${report.activeShields}/${report.totalShields} SHIELDS", StatusEmerald)
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(report.findings, key = { it.id }) { item ->
                        val c = when (item.severity) {
                            RiskSeverity.SAFE -> StatusEmerald
                            RiskSeverity.WARNING -> StatusAmber
                            RiskSeverity.HIGH -> StatusError
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianVoid.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, c.copy(alpha = 0.55f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        imageVector = if (item.severity == RiskSeverity.SAFE) Icons.Filled.Shield else Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = c,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(item.title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                                }
                                Text(item.detail, style = MaterialTheme.typography.bodySmall, color = HudSilver)
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenAccess,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SharinganCrimson),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("PERMISSIONS", color = HudWhite, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SharinganCrimson, contentColor = HudWhite),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("ACKNOWLEDGED", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun UltronRoutineSheetDialog(
    onRunRoutine: (UltronRoutineId) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ObsidianCard,
            border = BorderStroke(1.5.dp, UltronCyan.copy(alpha = 0.85f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = UltronCyan)
                        Column {
                            Text("ULTRON ROUTINE ORCHESTRATOR", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                            Text("এক ট্যাপে মাল্টি-স্টেপ অটোমেশন প্রোটোকল", style = MaterialTheme.typography.labelSmall, color = UltronCyan)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = HudSilver)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(UltronRoutineId.entries) { routine ->
                        Surface(
                            onClick = { onRunRoutine(routine) },
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianVoid.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, UltronCyan.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("${routine.titleEn} • ${routine.titleBn}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                                    Text(routine.subtitle, style = MaterialTheme.typography.bodySmall, color = HudSilver)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = UltronCyan.copy(alpha = 0.2f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = "Run routine", tint = UltronCyan)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VenomCleanupConsentDialog(
    report: VenomCacheReport,
    dryRunEnabled: Boolean,
    onConfirmClean: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        icon = { Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = VenomCrimson, modifier = Modifier.size(32.dp)) },
        title = {
            Text(
                "VENOM + ULTRON CLEANUP GATE",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = HudWhite
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "ITACHI verified safe app cache & temp artifacts (${report.totalFiles} files • ${report.formattedSize}). Documents, media, and personal memories remain untouched.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudSilver
                )
                report.buckets.forEach { b ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(b.name, style = MaterialTheme.typography.labelMedium, color = HudWhite)
                        Text("${b.fileCount} files", style = MaterialTheme.typography.labelSmall, color = VenomCrimson)
                    }
                }
                if (dryRunEnabled) {
                    Text(
                        "DRY-RUN MODE ON: Confirming will simulate only without deleting files.",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusAmber
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirmClean) {
                Text(
                    if (dryRunEnabled) "SIMULATE SWEEP" else "APPROVE & CLEAN",
                    color = if (dryRunEnabled) StatusAmber else StatusEmerald,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = HudSilver) }
        }
    )
}

@Composable
fun VenomMacroSheetDialog(
    presets: List<VenomMacroPreset>,
    onRunMacro: (VenomMacroPreset) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ObsidianCard,
            border = BorderStroke(1.5.dp, VenomCrimson.copy(alpha = 0.85f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.SwipeDown, contentDescription = null, tint = VenomCrimson)
                        Column {
                            Text("VENOM MACRO EXECUTOR", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                            Text("অ্যাক্সেসিবিলিটি দিয়ে নিরাপদ অটো-ট্যাপ/স্ক্রল চেইন", style = MaterialTheme.typography.labelSmall, color = VenomCrimson)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = HudSilver)
                    }
                }
                presets.forEach { preset ->
                    Surface(
                        onClick = { onRunMacro(preset) },
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianVoid.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, VenomCrimson.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(preset.name, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                                Text(preset.description, style = MaterialTheme.typography.bodySmall, color = HudSilver)
                                Text("${preset.steps.size} steps • ITACHI loop-guarded", style = MaterialTheme.typography.labelSmall, color = VenomCrimson)
                            }
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Run macro", tint = VenomCrimson)
                        }
                    }
                }
            }
        }
    }
}
