package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.PermissionStatusItem
import com.example.ui.theme.HudMuted
import com.example.ui.theme.HudSilver
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.neonGlow

/**
 * Step-by-step guided Permission Setup Wizard shown on first launch
 * (or re-opened anytime from Control Center) for Mic, Notifications/Guard,
 * Floating Orb Overlay, Accessibility Phone Control, and Live Weather/Battery.
 */
@Composable
fun PermissionSetupWizard(
    permissions: List<PermissionStatusItem>,
    onConfigurePermission: (PermissionStatusItem) -> Unit,
    onEnableAccessibilityDirect: () -> Unit,
    onRequestLocation: () -> Unit,
    onRequestAssistantRole: () -> Unit,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalHudAccents.current
    var stepIndex by remember { mutableIntStateOf(0) }
    val totalSteps = 5

    val permMap = remember(permissions) { permissions.associateBy { it.id } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid.copy(alpha = 0.94f))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        HudGlassCard(
            highlightBorder = true,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ITACHI SETUP WIZARD",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            .neonGlow(accents.primaryGlow, blur = 14f, alpha = 0.85f),
                        color = HudWhite
                    )
                    StatusBadge(
                        label = "STEP ${stepIndex + 1}/$totalSteps",
                        activeColor = accents.primaryGlow
                    )
                }

                LinearProgressIndicator(
                    progress = { (stepIndex + 1).toFloat() / totalSteps.toFloat() },
                    color = accents.primaryGlow,
                    trackColor = accents.cardBorder.copy(alpha = 0.4f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                )

                val (icon, title, subtitle, detail, granted, actionText, onGrant) = when (stepIndex) {
                    0 -> StepSpec(
                        icon = Icons.Filled.Mic,
                        title = "Voice & Always-On Wake",
                        subtitle = "Voice & Live Guard Microphone",
                        detail = "Grant microphone access so ITACHI, ULTRON, IRIS, MAYA, or VENOM respond immediately in English, Bengali, or Hindi.",
                        granted = permMap["mic"]?.isGranted == true,
                        actionText = "GRANT MICROPHONE",
                        onGrant = { permMap["mic"]?.let(onConfigurePermission) }
                    )
                    1 -> StepSpec(
                        icon = Icons.Filled.NotificationsActive,
                        title = "Live Guard & WhatsApp Alerts",
                        subtitle = "Notifications & Background Guard",
                        detail = "Allow notifications and Live Guard so MOUSOMI AI stays ready in the background and MAYA can summarize WhatsApp alerts.",
                        granted = (permMap["notifications"]?.isGranted == true) && (permMap["guard_service"]?.isGranted == true),
                        actionText = if (permMap["notifications"]?.isGranted != true) "ALLOW NOTIFICATIONS" else "START LIVE GUARD",
                        onGrant = {
                            val target = if (permMap["notifications"]?.isGranted != true) permMap["notifications"] else permMap["guard_service"]
                            target?.let(onConfigurePermission)
                        }
                    )
                    2 -> StepSpec(
                        icon = Icons.Filled.BubbleChart,
                        title = "Floating Mini-Orb Overlay",
                        subtitle = "System-Wide Floating Orb",
                        detail = "Enable Display Over Other Apps to float the mini-orb above any app and summon the voice HUD with one tap.",
                        granted = permMap["overlay"]?.isGranted == true,
                        actionText = "ENABLE OVERLAY",
                        onGrant = { permMap["overlay"]?.let(onConfigurePermission) }
                    )
                    3 -> StepSpec(
                        icon = Icons.Filled.AccessibilityNew,
                        title = "Full Phone Control (Accessibility)",
                        subtitle = "Accessibility Phone Control",
                        detail = "Enable Accessibility to allow voice-driven navigation, scrolling, screen reading, and screen lock. Passwords and sensitive fields are never read.",
                        granted = permMap["accessibility"]?.isGranted == true,
                        actionText = "OPEN ACCESSIBILITY",
                        onGrant = onEnableAccessibilityDirect
                    )
                    else -> StepSpec(
                        icon = Icons.Filled.Cloud,
                        title = "Live Weather, Assistant & Battery",
                        subtitle = "Live Weather & Full Assistant",
                        detail = "Allow location for local weather updates and disable battery optimization so background wake remains responsive.",
                        granted = permMap["location"]?.isGranted == true && permMap["battery"]?.isGranted == true,
                        actionText = if (permMap["location"]?.isGranted != true) "ALLOW WEATHER LOCATION" else "DISABLE BATTERY SLEEP",
                        onGrant = {
                            if (permMap["location"]?.isGranted != true) {
                                onRequestLocation()
                            } else if (permMap["battery"]?.isGranted != true) {
                                permMap["battery"]?.let(onConfigurePermission)
                            } else {
                                onRequestAssistantRole()
                            }
                        }
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianVoid.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, if (granted) StatusEmerald.copy(alpha = 0.8f) else accents.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (granted) Icons.Filled.CheckCircle else icon,
                                contentDescription = null,
                                tint = if (granted) StatusEmerald else accents.primaryGlow,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        .neonGlow(accents.secondaryGlow, blur = 10f, alpha = 0.6f),
                                    color = HudWhite
                                )
                                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = accents.secondaryGlow)
                            }
                            StatusBadge(
                                label = if (granted) "GRANTED" else "PENDING",
                                activeColor = if (granted) StatusEmerald else accents.primaryGlow
                            )
                        }
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                            color = HudSilver
                        )
                    }
                }

                Button(
                    onClick = onGrant,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (granted) StatusEmerald else accents.primaryGlow,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("wizard_grant_button")
                ) {
                    Text(
                        text = if (granted) "PERMISSION ACTIVE ✓" else actionText,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                if (stepIndex == totalSteps - 1) {
                    OutlinedButton(
                        onClick = onRequestAssistantRole,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accents.secondaryGlow.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("SET DEFAULT ASSISTANT ROLE", color = HudWhite, style = MaterialTheme.typography.labelMedium)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onComplete,
                        modifier = Modifier.testTag("wizard_skip_button")
                    ) {
                        Text("SKIP SETUP", color = HudMuted)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (stepIndex > 0) {
                            OutlinedButton(
                                onClick = { stepIndex-- },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("BACK", color = HudSilver)
                            }
                        }
                        Button(
                            onClick = {
                                if (stepIndex < totalSteps - 1) stepIndex++ else onComplete()
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accents.secondaryGlow.copy(alpha = 0.25f),
                                contentColor = HudWhite
                            ),
                            border = BorderStroke(1.dp, accents.secondaryGlow),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("wizard_next_button")
                        ) {
                            Text(if (stepIndex < totalSteps - 1) "NEXT" else "LAUNCH HUD")
                        }
                    }
                }
            }
        }
    }
}

private data class StepSpec(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val subtitle: String,
    val detail: String,
    val granted: Boolean,
    val actionText: String,
    val onGrant: () -> Unit
)
