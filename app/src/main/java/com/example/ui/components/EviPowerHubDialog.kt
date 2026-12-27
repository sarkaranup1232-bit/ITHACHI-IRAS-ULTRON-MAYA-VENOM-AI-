package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.DiagnosticEvent
import com.example.core.DiagnosticLevel
import com.example.core.SafeDeviceInsights
import com.example.data.OrbitSettings
import com.example.data.ScheduledTaskEntity
import com.example.data.ScheduledTaskType
import com.example.ui.theme.HudMuted
import com.example.ui.theme.HudSilver
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusError
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BugHunterDiagnosticsDialog(
    events: List<DiagnosticEvent>,
    voiceBackendLabel: String,
    isOnline: Boolean,
    insights: SafeDeviceInsights,
    onClearCache: () -> Unit,
    onResetQueue: () -> Unit,
    onClearLogs: () -> Unit,
    onExportReport: () -> String,
    onExportCopied: () -> Unit,
    onDismiss: () -> Unit
) {
    val accents = LocalHudAccents.current
    val clipboard = LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.BugReport, contentDescription = null, tint = accents.primaryGlow)
                Text("BUG HUNTER & DIAGNOSTICS", color = HudWhite, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianVoid.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, accents.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("SYSTEM HEALTH", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = accents.secondaryGlow)
                        Text("Network: ${if (isOnline) "ONLINE" else "OFFLINE"} • Voice: $voiceBackendLabel", style = MaterialTheme.typography.labelSmall, color = HudWhite)
                        Text("Launcher Apps: ${insights.installedLauncherAppCount} • Usage Access: ${if (insights.usageAccessGranted) "GRANTED" else "OFF"}", style = MaterialTheme.typography.labelSmall, color = HudSilver)
                        Text("Ring Buffer: ${events.size} diagnostic event(s)", style = MaterialTheme.typography.labelSmall, color = HudMuted)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onClearCache,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accents.primaryGlow.copy(alpha = 0.22f), contentColor = HudWhite),
                        border = BorderStroke(1.dp, accents.primaryGlow),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("diag_clear_cache_btn")
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("CLEAR CACHE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    Button(
                        onClick = onResetQueue,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accents.secondaryGlow.copy(alpha = 0.22f), contentColor = HudWhite),
                        border = BorderStroke(1.dp, accents.secondaryGlow),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("diag_reset_queue_btn")
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("RESET TTS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(onExportReport()))
                            onExportCopied()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("diag_export_btn")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusEmerald)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("COPY REPORT", color = HudWhite, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    OutlinedButton(
                        onClick = onClearLogs,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp).testTag("diag_clear_logs_btn")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "Clear buffer", tint = HudMuted, modifier = Modifier.size(16.dp))
                    }
                }

                if (events.isEmpty()) {
                    Text("No errors or diagnostic events logged yet.", style = MaterialTheme.typography.bodySmall, color = HudMuted)
                } else {
                    events.take(40).forEach { ev ->
                        val badgeColor = when (ev.level) {
                            DiagnosticLevel.INFO -> StatusEmerald
                            DiagnosticLevel.WARN -> StatusAmber
                            DiagnosticLevel.ERROR, DiagnosticLevel.CRASH -> StatusError
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ObsidianVoid.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "[${ev.timestamp}] ${ev.level.name} • ${ev.tag}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = badgeColor
                                )
                                Text(ev.message, style = MaterialTheme.typography.labelSmall, color = HudWhite)
                                if (ev.stackTrace.isNotBlank()) {
                                    Text(ev.stackTrace.take(180), style = MaterialTheme.typography.labelSmall, color = HudMuted)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("CLOSE", color = accents.primaryGlow) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutomationModesHubDialog(
    settings: OrbitSettings,
    insights: SafeDeviceInsights,
    scheduledTasks: List<ScheduledTaskEntity>,
    onRefreshInsights: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onTestAppLaunch: (String) -> Unit,
    onToggleTriggers: (charger: Boolean, bluetooth: Boolean, shake: Boolean) -> Unit,
    onSaveSleepMode: (enabled: Boolean, startHour: Int, endHour: Int, repeatCall: Boolean) -> Unit,
    onSaveDrivingMode: (enabled: Boolean, autoReply: String) -> Unit,
    onSaveAccessPin: (String) -> Unit,
    onCreateTask: (title: String, type: ScheduledTaskType, target: String, payload: String, delayMinutes: Int, repeatDaily: Boolean) -> Unit,
    onToggleTask: (ScheduledTaskEntity) -> Unit,
    onDeleteTask: (ScheduledTaskEntity) -> Unit,
    onTriggerMorningBriefing: () -> Unit,
    onDismiss: () -> Unit
) {
    val accents = LocalHudAccents.current
    var taskTitle by remember { mutableStateOf("") }
    var taskType by remember { mutableStateOf(ScheduledTaskType.BIRTHDAY) }
    var taskTarget by remember { mutableStateOf("") }
    var taskPayload by remember { mutableStateOf("") }
    var delayMinutesDraft by remember { mutableStateOf("5") }
    var appQueryDraft by remember { mutableStateOf("ff") }
    var drivingReplyDraft by remember(settings.drivingAutoReplyText) { mutableStateOf(settings.drivingAutoReplyText) }
    var pinDraft by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Schedule, contentDescription = null, tint = accents.primaryGlow)
                Text("AUTOMATION, MODES & CONTEXT", color = HudWhite, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Safe Device Context & Quick App Launcher Test
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianVoid.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, accents.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Apps, contentDescription = null, tint = accents.secondaryGlow, modifier = Modifier.size(16.dp))
                                Text("SAFE DEVICE CONTEXT", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                            }
                            IconButton(onClick = onRefreshInsights) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Refresh device insights", tint = accents.primaryGlow)
                            }
                        }
                        Text(
                            "Installed Launcher Apps: ${insights.installedLauncherAppCount} • Steps Today: ${insights.stepCountToday?.toString() ?: if (insights.stepSensorAvailable) "Active" else "No step sensor"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = HudSilver
                        )
                        if (insights.usageAccessGranted) {
                            Text(
                                "Today's Screen Time: ${insights.screenTimeMinutesToday} min",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusEmerald
                            )
                            insights.topApps.take(3).forEach { app ->
                                Text("• ${app.appName}: ${app.foregroundMinutes} min", style = MaterialTheme.typography.labelSmall, color = HudMuted)
                            }
                        } else {
                            OutlinedButton(
                                onClick = onOpenUsageAccess,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("GRANT USAGE ACCESS (TOP APPS & SCREEN TIME)", color = HudWhite, style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = appQueryDraft,
                                onValueChange = { appQueryDraft = it },
                                label = { Text("App / Alias (e.g. ff, yt)") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudWhite, unfocusedTextColor = HudWhite, focusedBorderColor = accents.primaryGlow),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { onTestAppLaunch(appQueryDraft) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accents.primaryGlow, contentColor = ObsidianVoid),
                                modifier = Modifier.height(52.dp).testTag("launch_app_test_btn")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Launch app")
                            }
                        }
                    }
                }

                // Trigger Engine (Charger / Bluetooth / Shake)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianVoid.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, accents.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("HARDWARE & GESTURE TRIGGERS", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = accents.secondaryGlow)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(16.dp))
                                Text("Charger Connected/Removed", style = MaterialTheme.typography.labelMedium, color = HudWhite)
                            }
                            Switch(
                                checked = settings.chargerTriggerEnabled,
                                onCheckedChange = { onToggleTriggers(it, settings.bluetoothTriggerEnabled, settings.shakeTriggerEnabled) },
                                colors = SwitchDefaults.colors(checkedThumbColor = ObsidianVoid, checkedTrackColor = accents.primaryGlow)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Bluetooth, contentDescription = null, tint = accents.secondaryGlow, modifier = Modifier.size(16.dp))
                                Text("Bluetooth Device Connect/Disconnect", style = MaterialTheme.typography.labelMedium, color = HudWhite)
                            }
                            Switch(
                                checked = settings.bluetoothTriggerEnabled,
                                onCheckedChange = { onToggleTriggers(settings.chargerTriggerEnabled, it, settings.shakeTriggerEnabled) },
                                colors = SwitchDefaults.colors(checkedThumbColor = ObsidianVoid, checkedTrackColor = accents.primaryGlow)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Vibration, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(16.dp))
                                Text("Shake Gesture Wake Voice", style = MaterialTheme.typography.labelMedium, color = HudWhite)
                            }
                            Switch(
                                checked = settings.shakeTriggerEnabled,
                                onCheckedChange = { onToggleTriggers(settings.chargerTriggerEnabled, settings.bluetoothTriggerEnabled, it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = ObsidianVoid, checkedTrackColor = accents.primaryGlow)
                            )
                        }
                    }
                }

                // Sleep Mode, Driving Mode, Morning Briefing & Secret PIN
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianVoid.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, accents.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("SMART MODES & ACCESS PIN", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = accents.secondaryGlow)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Bedtime, contentDescription = null, tint = accents.primaryGlow, modifier = Modifier.size(16.dp))
                                Column {
                                    Text("Sleep Mode (${settings.sleepStartHour}:00–${settings.sleepEndHour}:00)", style = MaterialTheme.typography.labelMedium, color = HudWhite)
                                    Text("Repeat-call urgent alert: ${if (settings.sleepRepeatCallAlert) "ON" else "OFF"}", style = MaterialTheme.typography.labelSmall, color = HudMuted)
                                }
                            }
                            Switch(
                                checked = settings.sleepModeEnabled,
                                onCheckedChange = { onSaveSleepMode(it, settings.sleepStartHour, settings.sleepEndHour, settings.sleepRepeatCallAlert) }
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(16.dp))
                                Text("Driving Mode (Smart Auto-Reply)", style = MaterialTheme.typography.labelMedium, color = HudWhite)
                            }
                            Switch(
                                checked = settings.drivingModeEnabled,
                                onCheckedChange = { onSaveDrivingMode(it, drivingReplyDraft) }
                            )
                        }
                        OutlinedTextField(
                            value = drivingReplyDraft,
                            onValueChange = { drivingReplyDraft = it },
                            label = { Text("Driving Auto-Reply Draft") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudWhite, unfocusedTextColor = HudWhite),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = onTriggerMorningBriefing,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accents.secondaryGlow.copy(alpha = 0.22f), contentColor = HudWhite),
                            border = BorderStroke(1.dp, accents.secondaryGlow),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Filled.WbSunny, contentDescription = null, modifier = Modifier.size(16.dp), tint = accents.secondaryGlow)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("RUN MORNING BRIEFING NOW", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = pinDraft,
                                onValueChange = { pinDraft = it },
                                label = { Text(if (settings.accessPinHash.isBlank()) "Set Access PIN (optional)" else "Change / Clear PIN") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudWhite, unfocusedTextColor = HudWhite),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    onSaveAccessPin(pinDraft)
                                    pinDraft = ""
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = "Save PIN")
                            }
                        }
                    }
                }

                // WorkManager Scheduled Tasks
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianVoid.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, accents.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("WORKMANAGER SCHEDULER", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = accents.secondaryGlow)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ScheduledTaskType.entries.forEach { t ->
                                val selected = taskType == t
                                Surface(
                                    onClick = { taskType = t },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) accents.primaryGlow.copy(alpha = 0.24f) else ObsidianCard,
                                    border = BorderStroke(1.dp, if (selected) accents.primaryGlow else accents.cardBorder),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Row(modifier = Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(t.label, style = MaterialTheme.typography.labelSmall, color = HudWhite)
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = taskTitle,
                            onValueChange = { taskTitle = it },
                            label = { Text("Task Title") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudWhite, unfocusedTextColor = HudWhite),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = taskTarget,
                                onValueChange = { taskTarget = it },
                                label = { Text("Contact / App") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudWhite, unfocusedTextColor = HudWhite),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = delayMinutesDraft,
                                onValueChange = { delayMinutesDraft = it.filter { ch -> ch.isDigit() } },
                                label = { Text("In (min)") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudWhite, unfocusedTextColor = HudWhite),
                                modifier = Modifier.width(86.dp)
                            )
                        }
                        OutlinedTextField(
                            value = taskPayload,
                            onValueChange = { taskPayload = it },
                            label = { Text("Greeting / Message / Note") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudWhite, unfocusedTextColor = HudWhite),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val mins = delayMinutesDraft.toIntOrNull()?.coerceIn(1, 10_080) ?: 5
                                val title = taskTitle.ifBlank { taskType.label }
                                onCreateTask(title, taskType, taskTarget, taskPayload, mins, false)
                                taskTitle = ""
                                taskTarget = ""
                                taskPayload = ""
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accents.primaryGlow, contentColor = ObsidianVoid),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_scheduled_task_btn")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SCHEDULE WORKMANAGER TASK", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                        }

                        scheduledTasks.forEach { task ->
                            val timeStr = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(task.triggerAtMillis))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ObsidianCard,
                                border = BorderStroke(1.dp, accents.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${task.title} (${task.taskType})", style = MaterialTheme.typography.labelMedium, color = HudWhite)
                                        Text("Due: $timeStr • Target: ${task.target.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, color = HudMuted)
                                    }
                                    Switch(checked = task.enabled, onCheckedChange = { onToggleTask(task) })
                                    IconButton(onClick = { onDeleteTask(task) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete scheduled task", tint = HudMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("DONE", color = accents.primaryGlow) }
        }
    )
}
