package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assistant
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Schedule
import com.example.core.AppIconPreset
import com.example.core.HudSound
import com.example.core.PermissionStatusItem
import com.example.core.SocialPlatform
import com.example.data.AutonomyMode
import com.example.data.DisciplineMode
import com.example.data.GreetingStyle
import com.example.data.OrbitPreferences
import com.example.data.ThemeSurfacePreset
import com.example.ui.OrbitUiState
import com.example.ui.components.HudGlassCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CoreVisualMode
import com.example.ui.theme.HudMuted
import com.example.ui.theme.HudSilver
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.neonGlow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccessCenterScreen(
    uiState: OrbitUiState,
    floatingOrbActive: Boolean,
    backgroundWakeListening: Boolean,
    voiceBackendLabel: String,
    elevenLabsConfigured: Boolean,
    onRefreshPermissions: () -> Unit,
    onOpenPermissionWizard: () -> Unit,
    onOpenAgentDeck: () -> Unit,
    onConfigurePermission: (PermissionStatusItem) -> Unit,
    onToggleGuard: (Boolean) -> Unit,
    onToggleBackgroundWake: (Boolean) -> Unit,
    onToggleFloatingOrb: (Boolean) -> Unit,
    onToggleDryRun: (Boolean) -> Unit,
    onToggleQuietMode: (Boolean) -> Unit,
    onToggleReducedMotion: (Boolean) -> Unit,
    onSelectAutonomy: (AutonomyMode) -> Unit,
    onSelectDiscipline: (DisciplineMode) -> Unit,
    onUploadCadenceChange: (Int) -> Unit,
    onRequestAssistantRole: () -> Unit,
    onLockScreenClick: () -> Unit,
    onToggleBorderLight: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onToggleElevenLabs: (Boolean) -> Unit,
    onSelectLocale: (String) -> Unit,
    onSaveCallSign: (String) -> Unit,
    onSaveGeminiApiKey: (String) -> Unit,
    onTestGeminiApiKey: () -> Unit,
    onSaveElevenLabsApiKey: (String) -> Unit,
    onTestElevenLabsVoice: () -> Unit,
    onToggleStrictCloudVoice: (Boolean) -> Unit,
    onAuditionVoice: (CoreVisualMode) -> Unit,
    onPreviewSound: (HudSound) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onPickAndShareSocial: (SocialPlatform) -> Unit,
    onOpenAutomationHub: () -> Unit = {},
    onOpenBugHunter: () -> Unit = {},
    onOpenDataHub: () -> Unit = {},
    onReplayWakeDemo: () -> Unit = {},
    onSelectGreetingStyle: (GreetingStyle) -> Unit = {},
    onSelectThemePreset: (ThemeSurfacePreset) -> Unit = {},
    onSelectAppIcon: (AppIconPreset) -> Unit = {},
    onWaveformChange: (sizeDp: Float, strokeDp: Float, speed: Float) -> Unit = { _, _, _ -> },
    onToggleChimeBeforeTts: (Boolean) -> Unit = {},
    onToggleInterruptQueue: (Boolean) -> Unit = {},
    onSpeechRateChange: (Float) -> Unit = {},
    onSpeechPitchChange: (Float) -> Unit = {},
    onToggleCallFocusStop: (Boolean) -> Unit = {},
    onToggleMediaFocusPause: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accents = LocalHudAccents.current
    val settings = uiState.settings
    var callSignDraft by remember(settings.callSign) { mutableStateOf(settings.callSign) }
    var geminiKeyDraft by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var elevenLabsKeyDraft by remember(settings.elevenLabsApiKey) { mutableStateOf(settings.elevenLabsApiKey) }
    var showGeminiKey by remember { mutableStateOf(false) }
    var showElevenLabsKey by remember { mutableStateOf(false) }
    var showA11yDisclosure by remember { mutableStateOf(false) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pinEntryDraft by remember { mutableStateOf("") }
    var pinMismatch by remember { mutableStateOf(false) }

    fun runWithOptionalPin(action: () -> Unit) {
        if (settings.accessPinHash.isBlank()) {
            action()
        } else {
            pinEntryDraft = ""
            pinMismatch = false
            pendingPinAction = action
        }
    }

    val locales = listOf(
        "en-US" to "English (US)",
        "en-IN" to "English (IN)",
        "bn-BD" to "Bengali (BD)",
        "bn-IN" to "Bengali (IN)",
        "hi-IN" to "Hindi (IN)"
    )
    val previewSounds = listOf(
        HudSound.STARTUP_ASSEMBLY,
        HudSound.SCIENTIFIC_OPEN,
        HudSound.APP_WARP_LAUNCH,
        HudSound.ITACHI_ACTIVATE,
        HudSound.ITACHI_LOCK,
        HudSound.MECHA_SHATTER,
        HudSound.MECHA_LOCK,
        HudSound.IRIS_ACTIVATE,
        HudSound.IRIS_LOCK,
        HudSound.MAYA_ACTIVATE,
        HudSound.MAYA_LOCK,
        HudSound.VENOM_ACTIVATE,
        HudSound.VENOM_LOCK,
        HudSound.LOCK_SCREEN
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = accents.buttonShape,
                    color = accents.primaryGlow.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accents.primaryGlow.copy(alpha = 0.72f)),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            tint = accents.primaryGlow,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "ITACHI CONTROL & ACCESS",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            .neonGlow(accents.primaryGlow, blur = 16f, alpha = 0.85f),
                        color = HudWhite
                    )
                    val grantedCount = uiState.permissions.count { it.isGranted }
                    Text(
                        text = "$grantedCount/${uiState.permissions.size} Phone Control Permissions Active",
                        style = MaterialTheme.typography.labelSmall,
                        color = accents.secondaryGlow
                    )
                }
            }
            IconButton(
                onClick = onRefreshPermissions,
                modifier = Modifier.testTag("refresh_permissions_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Recheck permissions", tint = accents.primaryGlow)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = onOpenDataHub,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accents.primaryGlow.copy(alpha = 0.18f),
                contentColor = HudWhite
            ),
            border = BorderStroke(1.dp, accents.primaryGlow.copy(alpha = 0.82f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .height(48.dp)
                .testTag("access_open_data_hub_btn")
        ) {
            Icon(Icons.Filled.Hub, contentDescription = null, tint = accents.primaryGlow, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("OPEN DATA & API HUB (VAULT & META GRAPH)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Border Light, Floating Orb, Safety Dry-Run & Live Guard Controls
        HudGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("PULSING NEON BORDER", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                        Text("Smooth breathing & traveling edge light glow wave.", style = MaterialTheme.typography.labelSmall, color = HudSilver)
                    }
                    Switch(
                        checked = settings.borderLightEnabled,
                        onCheckedChange = onToggleBorderLight,
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianVoid, checkedTrackColor = accents.primaryGlow)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("FLOATING MINI-ORB", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                        Text("Hover ITACHI orb over apps for instant voice access.", style = MaterialTheme.typography.labelSmall, color = HudSilver)
                    }
                    Switch(
                        checked = floatingOrbActive,
                        onCheckedChange = onToggleFloatingOrb,
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianVoid, checkedTrackColor = accents.secondaryGlow)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ALWAYS-ON LIVE GUARD", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                        Text("Foreground notification tray quick-launch.", style = MaterialTheme.typography.labelSmall, color = HudSilver)
                    }
                    Switch(
                        checked = settings.guardEnabled,
                        onCheckedChange = onToggleGuard,
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianVoid, checkedTrackColor = StatusEmerald)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("ALWAYS-ON VOICE WAKE", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                            if (settings.backgroundWakeEnabled) {
                                StatusBadge(
                                    label = if (backgroundWakeListening) "ARMED" else "STANDBY",
                                    activeColor = if (backgroundWakeListening) StatusEmerald else StatusAmber
                                )
                            }
                        }
                        Text("Wake HUD forward when you call Venom, Maya, Ultron, Iris or Itachi while app is closed.", style = MaterialTheme.typography.labelSmall, color = HudSilver)
                    }
                    Switch(
                        checked = settings.backgroundWakeEnabled,
                        onCheckedChange = onToggleBackgroundWake,
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianVoid, checkedTrackColor = accents.primaryGlow)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("DRY-RUN SAFETY MODE", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                        Text("Preview phone actions in logs without executing them.", style = MaterialTheme.typography.labelSmall, color = HudSilver)
                    }
                    Switch(
                        checked = settings.dryRunEnabled,
                        onCheckedChange = onToggleDryRun,
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianVoid, checkedTrackColor = StatusAmber)
                    )
                }
                Button(
                    onClick = onOpenPermissionWizard,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accents.secondaryGlow.copy(alpha = 0.22f), contentColor = HudWhite),
                    border = BorderStroke(1.dp, accents.secondaryGlow.copy(alpha = 0.75f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_permission_wizard_button")
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = accents.secondaryGlow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("RUN 5-STEP PERMISSION WIZARD", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                }
                Button(
                    onClick = onOpenAgentDeck,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accents.primaryGlow.copy(alpha = 0.24f), contentColor = HudWhite),
                    border = BorderStroke(1.dp, accents.primaryGlow.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_agent_hub_button")
                ) {
                    Icon(Icons.Filled.Hub, contentDescription = null, tint = accents.primaryGlow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("OPEN AGENT & REPO HUB (ROAMIES + SKYDIVE)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onRequestAssistantRole,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accents.primaryGlow.copy(alpha = 0.22f), contentColor = HudWhite),
                        border = BorderStroke(1.dp, accents.primaryGlow.copy(alpha = 0.65f)),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.Assistant, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("DEFAULT AI", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                    }
                    Button(
                        onClick = onLockScreenClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ObsidianVoid.copy(alpha = 0.72f), contentColor = HudWhite),
                        border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.65f)),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("LOCK TEST", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // EVI 1.0.4 Suite: Wake Demo, Theme Presets, Icon Switcher, Waveform & Automation/Bug Hunter Hubs
        HudGlassCard(
            highlightBorder = true,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "EVI 1.0.4 • DEMO, VISUALS & AUTOMATION",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        .neonGlow(accents.primaryGlow, blur = 12f, alpha = 0.78f),
                    color = HudWhite
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { runWithOptionalPin(onOpenAutomationHub) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accents.primaryGlow.copy(alpha = 0.24f), contentColor = HudWhite),
                        border = BorderStroke(1.dp, accents.primaryGlow),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("open_automation_hub_button")
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = accents.primaryGlow, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("MODES & TASKS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                    }
                    Button(
                        onClick = { runWithOptionalPin(onOpenBugHunter) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accents.secondaryGlow.copy(alpha = 0.24f), contentColor = HudWhite),
                        border = BorderStroke(1.dp, accents.secondaryGlow),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("open_bug_hunter_button")
                    ) {
                        Icon(Icons.Filled.BugReport, contentDescription = null, tint = accents.secondaryGlow, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("BUG HUNTER", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                    }
                }

                Button(
                    onClick = onReplayWakeDemo,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accents.primaryGlow, contentColor = ObsidianVoid),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("replay_wake_demo_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("REPLAY 11:06 WAKE-UP DEMO", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                }

                Text("GREETING STYLE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = accents.secondaryGlow)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GreetingStyle.entries.forEach { style ->
                        val selected = settings.greetingStyle == style
                        Surface(
                            onClick = { onSelectGreetingStyle(style) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accents.primaryGlow.copy(alpha = 0.24f) else ObsidianVoid.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, if (selected) accents.primaryGlow else accents.cardBorder),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(style.label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (selected) HudWhite else HudSilver)
                            }
                        }
                    }
                }

                Text("THEME SURFACE PRESET", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = accents.secondaryGlow)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThemeSurfacePreset.entries.forEach { preset ->
                        val selected = settings.themeSurfacePreset == preset
                        Surface(
                            onClick = { onSelectThemePreset(preset) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accents.secondaryGlow.copy(alpha = 0.24f) else ObsidianVoid.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, if (selected) accents.secondaryGlow else accents.cardBorder),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("theme_preset_${preset.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(preset.label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (selected) HudWhite else HudSilver)
                            }
                        }
                    }
                }

                Text("APP ICON SWITCHER", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = accents.secondaryGlow)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppIconPreset.entries.forEach { preset ->
                        val selected = settings.appIconPreset.equals(preset.id, ignoreCase = true)
                        Surface(
                            onClick = { onSelectAppIcon(preset) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accents.primaryGlow.copy(alpha = 0.24f) else ObsidianVoid.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, if (selected) accents.primaryGlow else accents.cardBorder),
                            modifier = Modifier.height(48.dp).testTag("app_icon_${preset.id.lowercase()}")
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(preset.label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (selected) HudWhite else HudSilver)
                            }
                        }
                    }
                }

                Text("ORB WAVEFORM: SIZE ${settings.waveformSizeDp.toInt()}dp • STROKE ${String.format("%.1f", settings.waveformStrokeDp)}dp • SPEED ${String.format("%.1fx", settings.waveformSpeed)}", style = MaterialTheme.typography.labelSmall, color = HudWhite)
                Slider(
                    value = settings.waveformSizeDp,
                    onValueChange = { onWaveformChange(it, settings.waveformStrokeDp, settings.waveformSpeed) },
                    valueRange = 140f..300f,
                    colors = SliderDefaults.colors(thumbColor = accents.primaryGlow, activeTrackColor = accents.primaryGlow)
                )
                Slider(
                    value = settings.waveformStrokeDp,
                    onValueChange = { onWaveformChange(settings.waveformSizeDp, it, settings.waveformSpeed) },
                    valueRange = 1.5f..8f,
                    colors = SliderDefaults.colors(thumbColor = accents.secondaryGlow, activeTrackColor = accents.secondaryGlow)
                )
                Slider(
                    value = settings.waveformSpeed,
                    onValueChange = { onWaveformChange(settings.waveformSizeDp, settings.waveformStrokeDp, it) },
                    valueRange = 0.5f..2.0f,
                    colors = SliderDefaults.colors(thumbColor = StatusEmerald, activeTrackColor = StatusEmerald)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Zero-Permission Social Media Share Hub (Android Photo Picker)
        HudGlassCard(
            highlightBorder = true,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Hub, contentDescription = null, tint = accents.primaryGlow)
                        Text(
                            text = "SOCIAL MEDIA SHARE HUB",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                .neonGlow(accents.primaryGlow, blur = 12f, alpha = 0.78f),
                            color = HudWhite
                        )
                    }
                    StatusBadge(label = "PHOTO PICKER", activeColor = StatusEmerald)
                }
                Text(
                    text = "Select media via Android Photo Picker and share directly to Instagram, YouTube, or Facebook (zero storage permission required).",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudSilver
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        SocialPlatform.INSTAGRAM to "INSTAGRAM",
                        SocialPlatform.YOUTUBE to "YOUTUBE",
                        SocialPlatform.FACEBOOK to "FACEBOOK"
                    ).forEach { (platform, label) ->
                        Surface(
                            onClick = { onPickAndShareSocial(platform) },
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianVoid.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, accents.secondaryGlow.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_social_${platform.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = HudWhite,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // ITACHI Protocol Suite (Quiet/Recording, Reduced Motion, Autonomy, Discipline, Upload Cadence)
        HudGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ITACHI PROTOCOLS",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        .neonGlow(accents.primaryGlow, blur = 12f, alpha = 0.78f),
                    color = HudWhite
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("QUIET / RECORDING MODE", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                        Text("Silences unsolicited auto-voice during screen recording or calls.", style = MaterialTheme.typography.labelSmall, color = HudSilver)
                    }
                    Switch(
                        checked = settings.quietModeEnabled,
                        onCheckedChange = onToggleQuietMode,
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianVoid, checkedTrackColor = accents.primaryGlow)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("REDUCED MOTION", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                        Text("Subtle Sharingan optics and condensed mecha assembly.", style = MaterialTheme.typography.labelSmall, color = HudSilver)
                    }
                    Switch(
                        checked = settings.reducedMotionEnabled,
                        onCheckedChange = onToggleReducedMotion,
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianVoid, checkedTrackColor = accents.secondaryGlow)
                    )
                }
                Text("AUTONOMY LEVEL", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = accents.secondaryGlow)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AutonomyMode.entries.forEach { aMode ->
                        val selected = settings.autonomyMode == aMode
                        Surface(
                            onClick = { onSelectAutonomy(aMode) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accents.primaryGlow.copy(alpha = 0.24f) else ObsidianVoid.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, if (selected) accents.primaryGlow else accents.cardBorder),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(aMode.label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (selected) HudWhite else HudSilver)
                            }
                        }
                    }
                }
                Text("DISCIPLINE MODE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = accents.secondaryGlow)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DisciplineMode.entries.forEach { dMode ->
                        val selected = settings.disciplineMode == dMode
                        Surface(
                            onClick = { onSelectDiscipline(dMode) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accents.secondaryGlow.copy(alpha = 0.22f) else ObsidianVoid.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, if (selected) accents.secondaryGlow else accents.cardBorder),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(dMode.label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (selected) HudWhite else HudSilver)
                            }
                        }
                    }
                }
                Text("CREATOR UPLOAD CADENCE: EVERY ${settings.uploadCadenceDays} DAYS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                Slider(
                    value = settings.uploadCadenceDays.toFloat(),
                    onValueChange = { onUploadCadenceChange(it.toInt().coerceIn(1, 14)) },
                    valueRange = 1f..14f,
                    steps = 12,
                    colors = SliderDefaults.colors(thumbColor = accents.primaryGlow, activeTrackColor = accents.primaryGlow)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Direct Gemini API Key Memory Box (Real-Time Google Search + Gemini 3.8 Cloud Voice)
        val hasGeminiKey = settings.geminiApiKey.isNotBlank()
        HudGlassCard(
            highlightBorder = hasGeminiKey,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Key, contentDescription = null, tint = accents.secondaryGlow)
                        Text(
                            text = "GEMINI API & LIVE ENGINE",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                .neonGlow(accents.secondaryGlow, blur = 12f, alpha = 0.78f),
                            color = HudWhite
                        )
                    }
                    val geminiBadge = when {
                        !hasGeminiKey -> "KEYLESS FIREBASE" to StatusAmber
                        uiState.geminiKeyVerified == true -> "API VERIFIED" to StatusEmerald
                        uiState.geminiKeyVerified == false -> "CHECK KEY" to StatusAmber
                        else -> "LIVE KEY SAVED" to StatusEmerald
                    }
                    StatusBadge(
                        label = geminiBadge.first,
                        activeColor = geminiBadge.second
                    )
                }

                Text(
                    text = "Firebase AI Logic is active natively — Google Cloud TTS (gemini-3.1-flash-tts-preview) and Live AI work out of the box without any separate key. You may optionally save a personal Gemini API key below.",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudSilver
                )

                OutlinedTextField(
                    value = geminiKeyDraft,
                    onValueChange = { geminiKeyDraft = it },
                    label = { Text("Paste Gemini API Key (stored locally)") },
                    placeholder = { Text("AIza…", color = HudMuted) },
                    singleLine = true,
                    visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { showGeminiKey = !showGeminiKey },
                            modifier = Modifier.testTag("toggle_gemini_key_visibility")
                        ) {
                            Icon(
                                imageVector = if (showGeminiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showGeminiKey) "Hide API key" else "Show API key",
                                tint = accents.secondaryGlow
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.secondaryGlow,
                        unfocusedBorderColor = accents.cardBorder,
                        focusedTextColor = HudWhite,
                        unfocusedTextColor = HudWhite,
                        cursorColor = accents.secondaryGlow
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_api_key_input")
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSaveGeminiApiKey(geminiKeyDraft) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accents.primaryGlow, contentColor = ObsidianVoid),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_gemini_key_button")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SAVE KEY", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Button(
                        onClick = onTestGeminiApiKey,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accents.secondaryGlow.copy(alpha = 0.22f), contentColor = HudWhite),
                        border = BorderStroke(1.dp, accents.secondaryGlow.copy(alpha = 0.78f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("test_gemini_voice_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = accents.secondaryGlow, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("TEST 3.8 TTS", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    if (hasGeminiKey) {
                        IconButton(
                            onClick = {
                                geminiKeyDraft = ""
                                onSaveGeminiApiKey("")
                            },
                            modifier = Modifier.size(48.dp).testTag("clear_gemini_key_button")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Clear Gemini API key", tint = HudMuted)
                        }
                    }
                }

                Text(
                    text = "Privacy: This key stays strictly in your device's local DataStore memory and is never bundled in APKs or shared with external servers.",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // ElevenLabs HD Natural Multilingual Voice Card (with in-app API Key box)
        val hasElevenKey = elevenLabsConfigured
        HudGlassCard(
            highlightBorder = hasElevenKey,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = accents.primaryGlow)
                        Text(
                            text = "ELEVENLABS HD VOICE",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                .neonGlow(accents.primaryGlow, blur = 12f, alpha = 0.78f),
                            color = HudWhite
                        )
                    }
                    StatusBadge(
                        label = if (hasElevenKey) "ELEVENLABS READY" else "NOT SET",
                        activeColor = if (hasElevenKey) StatusEmerald else StatusAmber
                    )
                }

                Text(
                    text = "Save your ElevenLabs API key for studio-grade multilingual voices across English, Bengali, and Hindi (eleven_multilingual_v2 + eleven_flash_v2_5).",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudSilver
                )

                OutlinedTextField(
                    value = elevenLabsKeyDraft,
                    onValueChange = { elevenLabsKeyDraft = it },
                    label = { Text("Paste ElevenLabs API Key (stored locally)") },
                    placeholder = { Text("sk_…", color = HudMuted) },
                    singleLine = true,
                    visualTransformation = if (showElevenLabsKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { showElevenLabsKey = !showElevenLabsKey },
                            modifier = Modifier.testTag("toggle_elevenlabs_key_visibility")
                        ) {
                            Icon(
                                imageVector = if (showElevenLabsKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showElevenLabsKey) "Hide ElevenLabs key" else "Show ElevenLabs key",
                                tint = accents.primaryGlow
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.primaryGlow,
                        unfocusedBorderColor = accents.cardBorder,
                        focusedTextColor = HudWhite,
                        unfocusedTextColor = HudWhite,
                        cursorColor = accents.primaryGlow
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("elevenlabs_api_key_input")
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSaveElevenLabsApiKey(elevenLabsKeyDraft) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accents.primaryGlow, contentColor = ObsidianVoid),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_elevenlabs_key_button")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SAVE KEY", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Button(
                        onClick = onTestElevenLabsVoice,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accents.secondaryGlow.copy(alpha = 0.22f), contentColor = HudWhite),
                        border = BorderStroke(1.dp, accents.secondaryGlow.copy(alpha = 0.78f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("test_elevenlabs_voice_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = accents.secondaryGlow, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("TEST ELEVENLABS", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    if (settings.elevenLabsApiKey.isNotBlank()) {
                        IconButton(
                            onClick = {
                                elevenLabsKeyDraft = ""
                                onSaveElevenLabsApiKey("")
                            },
                            modifier = Modifier.size(48.dp).testTag("clear_elevenlabs_key_button")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Clear ElevenLabs key", tint = HudMuted)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Voice Engine (Google Cloud Gemini Natural Multilingual + ElevenLabs HD)
        HudGlassCard(
            highlightBorder = true,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = accents.primaryGlow)
                        Text(
                            text = "CLOUD VOICE ENGINE",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                .neonGlow(accents.primaryGlow, blur = 12f, alpha = 0.78f),
                            color = HudWhite
                        )
                    }
                    StatusBadge(
                        label = voiceBackendLabel,
                        activeColor = StatusEmerald
                    )
                }

                Text(
                    text = "Priority 1: Cloud ElevenLabs HD (if key set) → Priority 2: Google Firebase Safety TTS (built-in keyless studio voice + Ghostly Symbiote DSP) → MAYA: Kore ♀, ULTRON: Fenrir ♂, IRIS: Puck ♂, VENOM: Charon 👻, ITACHI: Orus ♂.",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudSilver
                )
                StatusBadge(
                    label = if (settings.hasVoiceApiKey) "ACTIVATION VOICE: API KEY ARMED" else "ACTIVATION VOICE: ADD API KEY TO SPEAK",
                    activeColor = if (settings.hasVoiceApiKey) StatusEmerald else StatusAmber
                )

                Text("AUDITION VOICE PER CORE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = accents.secondaryGlow)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CoreVisualMode.entries.forEach { modeItem ->
                        val label = if (modeItem.isFemaleVoice) "${modeItem.displayName} ♀" else modeItem.displayName
                        Surface(
                            onClick = { onAuditionVoice(modeItem) },
                            shape = RoundedCornerShape(50),
                            color = modeItem.primaryGlow.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, modeItem.primaryGlow.copy(alpha = 0.75f)),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Test ${modeItem.displayName} voice", tint = modeItem.primaryGlow, modifier = Modifier.size(16.dp))
                                Text(label, style = MaterialTheme.typography.labelMedium, color = HudWhite)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Strict Cloud Voice Only", style = MaterialTheme.typography.bodyMedium, color = HudWhite)
                        Text(
                            if (settings.strictCloudVoiceOnly) "Cloud voices only — offline Android TTS disabled."
                            else "Cloud TTS first, automatic Offline Google TTS fallback.",
                            style = MaterialTheme.typography.labelSmall,
                            color = HudSilver
                        )
                    }
                    Switch(
                        checked = settings.strictCloudVoiceOnly,
                        onCheckedChange = onToggleStrictCloudVoice,
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianVoid, checkedTrackColor = StatusEmerald)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Prioritize ElevenLabs HD First", style = MaterialTheme.typography.bodyMedium, color = HudWhite)
                    Switch(
                        checked = settings.elevenLabsPreferred,
                        onCheckedChange = onToggleElevenLabs,
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianVoid, checkedTrackColor = accents.primaryGlow)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Auto-Speak AI Replies", style = MaterialTheme.typography.bodyMedium, color = HudWhite)
                    Switch(
                        checked = settings.autoSpeakTts,
                        onCheckedChange = onToggleAutoSpeak
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Play Wake Chime Before TTS", style = MaterialTheme.typography.bodyMedium, color = HudWhite)
                    Switch(
                        checked = settings.playChimeBeforeTts,
                        onCheckedChange = onToggleChimeBeforeTts
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Interrupt Speech on New Command (Off = FIFO)", style = MaterialTheme.typography.bodyMedium, color = HudWhite)
                    Switch(
                        checked = settings.ttsInterruptOnNewCommand,
                        onCheckedChange = onToggleInterruptQueue
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Stop & Release TTS on Incoming Call", style = MaterialTheme.typography.bodyMedium, color = HudWhite)
                    Switch(
                        checked = settings.callFocusStopAndRelease,
                        onCheckedChange = onToggleCallFocusStop
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Pause Media During Voice (Off = Duck)", style = MaterialTheme.typography.bodyMedium, color = HudWhite)
                    Switch(
                        checked = settings.mediaFocusPause,
                        onCheckedChange = onToggleMediaFocusPause
                    )
                }

                Text("TTS SPEED ${String.format("%.2fx", settings.ttsSpeechRate)} • PITCH ${String.format("%.2fx", settings.ttsSpeechPitch)}", style = MaterialTheme.typography.labelSmall, color = HudWhite)
                Slider(
                    value = settings.ttsSpeechRate,
                    onValueChange = onSpeechRateChange,
                    valueRange = 0.6f..1.8f,
                    colors = SliderDefaults.colors(thumbColor = accents.primaryGlow, activeTrackColor = accents.primaryGlow)
                )
                Slider(
                    value = settings.ttsSpeechPitch,
                    onValueChange = onSpeechPitchChange,
                    valueRange = 0.6f..1.6f,
                    colors = SliderDefaults.colors(thumbColor = accents.secondaryGlow, activeTrackColor = accents.secondaryGlow)
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    locales.forEach { (tag, label) ->
                        val selected = settings.voiceLocaleTag == tag
                        Surface(
                            onClick = { onSelectLocale(tag) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) accents.primaryGlow.copy(alpha = 0.22f) else ObsidianVoid.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, if (selected) accents.primaryGlow else accents.cardBorder),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(label, style = MaterialTheme.typography.bodyMedium, color = if (selected) HudWhite else HudSilver)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = callSignDraft,
                        onValueChange = { callSignDraft = it },
                        label = { Text("Your Call-Sign") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accents.primaryGlow,
                            focusedTextColor = HudWhite,
                            unfocusedTextColor = HudWhite
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onSaveCallSign(callSignDraft) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accents.primaryGlow, contentColor = ObsidianVoid),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = "Save call-sign")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Sound FX Engine & Soundboard
        HudGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = accents.primaryGlow)
                        Text("SOUND FX (${(settings.soundVolume * 100).toInt()}%)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                    }
                    Switch(checked = settings.soundEnabled, onCheckedChange = onToggleSound)
                }
                Slider(
                    value = settings.soundVolume,
                    onValueChange = onVolumeChange,
                    valueRange = 0f..1f,
                    enabled = settings.soundEnabled,
                    colors = SliderDefaults.colors(thumbColor = accents.primaryGlow, activeTrackColor = accents.primaryGlow)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    previewSounds.forEach { sound ->
                        Surface(
                            onClick = { onPreviewSound(sound) },
                            shape = RoundedCornerShape(50),
                            color = ObsidianVoid.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, accents.cardBorder),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = accents.primaryGlow, modifier = Modifier.size(16.dp))
                                Text(sound.label, style = MaterialTheme.typography.labelMedium, color = HudWhite)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Verified Live Permission Center Dashboard
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Filled.Shield, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(18.dp))
            Text("LIVE PERMISSION CENTER", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = HudWhite)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            uiState.permissions.forEach { item ->
                val permIcon = when (item.id) {
                    "mic" -> Icons.Filled.Mic
                    "notifications" -> Icons.Filled.Notifications
                    "accessibility" -> Icons.Filled.AccessibilityNew
                    "overlay" -> Icons.Filled.BubbleChart
                    "notif_listener" -> Icons.Filled.NotificationsActive
                    "write_settings" -> Icons.Filled.Tune
                    "dnd_policy" -> Icons.Filled.DoNotDisturbOn
                    "assistant_role" -> Icons.Filled.Assistant
                    "battery" -> Icons.Filled.BatteryChargingFull
                    "bluetooth" -> Icons.Filled.Bluetooth
                    "location" -> Icons.Filled.LocationOn
                    "camera" -> Icons.Filled.CameraAlt
                    "contacts" -> Icons.Filled.Contacts
                    "call_phone" -> Icons.Filled.Call
                    "screen_capture" -> Icons.Filled.ScreenShare
                    else -> Icons.Filled.Security
                }
                val permColor = if (item.isGranted) StatusEmerald else accents.primaryGlow
                HudGlassCard(highlightBorder = item.isGranted, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = accents.buttonShape,
                            color = permColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, permColor.copy(alpha = 0.65f)),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = permIcon,
                                    contentDescription = null,
                                    tint = permColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite, modifier = Modifier.weight(1f, fill = false))
                                StatusBadge(
                                    label = if (item.isGranted) "ACTIVE" else "OFF",
                                    activeColor = if (item.isGranted) StatusEmerald else StatusAmber
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(item.explanation, style = MaterialTheme.typography.labelSmall, color = HudSilver)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            onClick = {
                                if (item.id == "accessibility") {
                                    showA11yDisclosure = true
                                } else {
                                    onConfigurePermission(item)
                                }
                            },
                            shape = accents.buttonShape,
                            color = accents.primaryGlow.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, accents.primaryGlow.copy(alpha = 0.7f)),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (item.isGranted) "CHECK" else "ENABLE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = HudWhite
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Honest Architecture & GitHub Reference Audit Card
        HudGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = accents.secondaryGlow, modifier = Modifier.size(18.dp))
                    Text("UNIFIED ARCHITECTURE & REFERENCES", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                }
                Text(
                    text = "Architect / Developer: Anup Sarkar (Anup h4x)\nForum: Ultron | IRIS | Venom | Maya | Itachi",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accents.secondaryGlow
                )
                Text(
                    text = "Modules: ULTRON (router, async queue, scam shield, consent gate) • IRIS (Google Search grounding, domain verifier, inbox taxonomy) • VENOM (UI macros & consent-gated cleanup) • MAYA (live commander, Screen-Share Armor & memory) • ITACHI (silent observer, dry-run audit & loop breaker).",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudSilver
                )
                Text(
                    text = "• KenKaiii/Roamies (desktop sidekick): Adapted on Android via the draggable Floating Mini-Orb overlay + permission-first design.\n• Anil-matcha/open-skydive (MIT agent): Adapted via Dry-Run Safety Mode, confirmation gates on Lock Screen/Calls/Messages, and instant STOP ALL emergency halt.",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    if (showA11yDisclosure) {
        AlertDialog(
            onDismissRequest = { showA11yDisclosure = false },
            containerColor = ObsidianCard,
            title = { Text("Accessibility Disclosure", color = HudWhite) },
            text = {
                Text(
                    "MOUSOMI AI uses AccessibilityService strictly for user-approved visible actions (Home, Back, Recents, Notifications, Quick Settings).\n\n• Never collects passwords or payment data.\n• Never bypasses secure lock screens.\n• You can disable it anytime in Android Accessibility Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudSilver
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showA11yDisclosure = false
                        onOpenAccessibilitySettings()
                    }
                ) { Text("OPEN SETTINGS", color = StatusEmerald) }
            },
            dismissButton = {
                TextButton(onClick = { showA11yDisclosure = false }) { Text("CANCEL", color = HudSilver) }
            }
        )
    }

    if (pendingPinAction != null) {
        AlertDialog(
            onDismissRequest = { pendingPinAction = null },
            containerColor = ObsidianCard,
            title = { Text("Enter Access PIN", color = HudWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter your EVI Access PIN to open sensitive hub controls.", style = MaterialTheme.typography.bodySmall, color = HudSilver)
                    OutlinedTextField(
                        value = pinEntryDraft,
                        onValueChange = {
                            pinEntryDraft = it
                            pinMismatch = false
                        },
                        label = { Text("PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        isError = pinMismatch,
                        modifier = Modifier.fillMaxWidth().testTag("access_pin_verify_input")
                    )
                    if (pinMismatch) {
                        Text("Incorrect PIN.", color = com.example.ui.theme.StatusError, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (OrbitPreferences.hashPin(pinEntryDraft) == settings.accessPinHash) {
                            val act = pendingPinAction
                            pendingPinAction = null
                            act?.invoke()
                        } else {
                            pinMismatch = true
                        }
                    }
                ) { Text("UNLOCK", color = StatusEmerald) }
            },
            dismissButton = {
                TextButton(onClick = { pendingPinAction = null }) { Text("CANCEL", color = HudSilver) }
            }
        )
    }
}
