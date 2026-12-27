package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppUsageEntry
import com.example.core.DeviceTelemetry
import com.example.core.HudSound
import com.example.core.InstalledAppEntry
import com.example.core.SafeDeviceInsights
import com.example.ui.theme.HudMuted
import com.example.ui.theme.HudSilver
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.neonGlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhoneControlAndAppsSection(
    telemetry: DeviceTelemetry,
    insights: SafeDeviceInsights,
    installedApps: List<InstalledAppEntry>,
    isTorchOn: Boolean,
    isDndOn: Boolean,
    ringerModeLabel: String,
    mediaVolumePercent: Int,
    brightnessPercent: Int,
    onToggleTorch: () -> Unit,
    onToggleDnd: () -> Unit,
    onToggleRinger: () -> Unit,
    onAdjustVolume: (Int) -> Unit,
    onCycleBrightness: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenAlarm: () -> Unit,
    onOpenCamera: () -> Unit,
    onScreenshot: () -> Unit,
    onLockScreen: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onLaunchApp: (InstalledAppEntry) -> Unit,
    onSpeakInsights: () -> Unit,
    onRefreshInsights: () -> Unit,
    onGrantUsageAccess: () -> Unit,
    onPlayHudSound: (HudSound) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accents = LocalHudAccents.current
    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = PHONE CONTROL, 1 = PHONE APPS & USAGE
    var showAllAppsGrid by rememberSaveable { mutableStateOf(false) }
    var appSearchQuery by rememberSaveable { mutableStateOf("") }

    val pulse = rememberInfiniteTransition(label = "phone_apps_pulse")
    val highlightAlpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "most_used_alpha"
    )

    val usageMap = remember(insights.topApps) {
        insights.topApps.mapIndexed { idx, entry -> entry.packageName to (idx + 1 to entry.foregroundMinutes) }.toMap()
    }

    val filteredApps = remember(installedApps, appSearchQuery, usageMap) {
        val q = appSearchQuery.trim()
        val base = if (q.isBlank()) {
            installedApps
        } else {
            installedApps.filter {
                it.appName.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
            }
        }
        // Float most-used apps to the front cleanly so users see top apps immediately
        base.sortedWith(
            compareBy<InstalledAppEntry>(
                { usageMap[it.packageName]?.first ?: Int.MAX_VALUE },
                { it.appName.lowercase() }
            )
        )
    }

    HudGlassCard(
        highlightBorder = true,
        modifier = modifier.testTag("phone_control_apps_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header + Speak Full Insights Trigger
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhoneAndroid,
                        contentDescription = null,
                        tint = accents.primaryGlow,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "PHONE CONTROL & APPS",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                .neonGlow(accents.primaryGlow, blur = 12f, alpha = 0.78f),
                            color = HudWhite,
                            maxLines = 1
                        )
                        val mostUsed = insights.mostUsedApp
                        val subtitle = if (mostUsed != null) {
                            "${installedApps.size} apps • Top: ${mostUsed.appName} (${mostUsed.foregroundMinutes}m)"
                        } else {
                            "${installedApps.size} installed apps • Bat ${telemetry.batteryPercent}% • RAM ${telemetry.ramPercent}%"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = accents.secondaryGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = {
                            onPlayHudSound(HudSound.SCIENTIFIC_OPEN)
                            onRefreshInsights()
                        },
                        modifier = Modifier.testTag("refresh_phone_insights_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh apps and usage stats",
                            tint = accents.secondaryGlow,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Surface(
                        onClick = onSpeakInsights,
                        shape = accents.buttonShape,
                        color = accents.primaryGlow.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, accents.primaryGlow),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("speak_phone_app_insights_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Read phone and app info aloud",
                                tint = accents.primaryGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "READ INFO",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = HudWhite,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Segmented Switcher: PHONE CONTROLS vs INSTALLED APPS & USAGE
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = {
                        if (activeTab != 0) onPlayHudSound(HudSound.SCIENTIFIC_OPEN)
                        activeTab = 0
                    },
                    shape = accents.buttonShape,
                    color = if (activeTab == 0) accents.primaryGlow.copy(alpha = 0.25f) else ObsidianVoid.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, if (activeTab == 0) accents.primaryGlow else accents.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("tab_phone_controls")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "PHONE CONTROLS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (activeTab == 0) HudWhite else HudSilver
                        )
                    }
                }
                Surface(
                    onClick = {
                        if (activeTab != 1) onPlayHudSound(HudSound.SCIENTIFIC_OPEN)
                        activeTab = 1
                    },
                    shape = accents.buttonShape,
                    color = if (activeTab == 1) accents.secondaryGlow.copy(alpha = 0.25f) else ObsidianVoid.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, if (activeTab == 1) accents.secondaryGlow else accents.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("tab_phone_apps")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Apps,
                            contentDescription = null,
                            tint = if (activeTab == 1) accents.secondaryGlow else HudSilver,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "APPS (${installedApps.size})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (activeTab == 1) HudWhite else HudSilver
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    (fadeIn(tween(240)) + scaleIn(tween(240), initialScale = 0.96f))
                        .togetherWith(fadeOut(tween(160)))
                },
                label = "phone_tab_transition"
            ) { tab ->
                if (tab == 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Row 1: Torch, DND, Ringer, Brightness
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AnimatedControlTile(
                                icon = Icons.Filled.FlashlightOn,
                                label = if (isTorchOn) "TORCH ON" else "TORCH",
                                active = isTorchOn,
                                activeColor = accents.primaryGlow,
                                onClick = onToggleTorch,
                                testTag = "phone_ctrl_torch",
                                modifier = Modifier.weight(1f)
                            )
                            AnimatedControlTile(
                                icon = Icons.Filled.DoNotDisturbOn,
                                label = if (isDndOn) "DND ON" else "DND",
                                active = isDndOn,
                                activeColor = StatusAmber,
                                onClick = onToggleDnd,
                                testTag = "phone_ctrl_dnd",
                                modifier = Modifier.weight(1f)
                            )
                            AnimatedControlTile(
                                icon = Icons.Filled.NotificationsOff,
                                label = ringerModeLabel,
                                active = ringerModeLabel != "RING",
                                activeColor = accents.secondaryGlow,
                                onClick = onToggleRinger,
                                testTag = "phone_ctrl_ringer",
                                modifier = Modifier.weight(1f)
                            )
                            AnimatedControlTile(
                                icon = Icons.Filled.Brightness6,
                                label = "BRT $brightnessPercent%",
                                active = brightnessPercent >= 70,
                                activeColor = accents.primaryGlow,
                                onClick = onCycleBrightness,
                                testTag = "phone_ctrl_brightness",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Volume Step Bar + Quick System Settings
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = { onAdjustVolume(-2) },
                                shape = accents.buttonShape,
                                color = ObsidianVoid.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, accents.cardBorder),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("phone_ctrl_vol_down")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeDown,
                                        contentDescription = "Decrease volume",
                                        tint = accents.secondaryGlow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("VOL -", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ObsidianVoid.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, accents.primaryGlow.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "MEDIA VOL $mediaVolumePercent%",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = HudWhite
                                    )
                                }
                            }

                            Surface(
                                onClick = { onAdjustVolume(2) },
                                shape = accents.buttonShape,
                                color = ObsidianVoid.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, accents.cardBorder),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("phone_ctrl_vol_up")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Increase volume",
                                        tint = accents.primaryGlow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("VOL +", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                                }
                            }
                        }

                        // Row 2: Wi-Fi, Bluetooth, Alarm, Camera, Screenshot, Lock, Settings
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AnimatedControlTile(
                                icon = Icons.Filled.Wifi,
                                label = "WI-FI",
                                active = telemetry.networkLabel == "WI-FI",
                                activeColor = StatusEmerald,
                                onClick = onOpenWifi,
                                testTag = "phone_ctrl_wifi",
                                modifier = Modifier.weight(1f)
                            )
                            AnimatedControlTile(
                                icon = Icons.Filled.Bluetooth,
                                label = "BT",
                                active = false,
                                activeColor = accents.secondaryGlow,
                                onClick = onOpenBluetooth,
                                testTag = "phone_ctrl_bluetooth",
                                modifier = Modifier.weight(1f)
                            )
                            AnimatedControlTile(
                                icon = Icons.Filled.Alarm,
                                label = "ALARM",
                                active = false,
                                activeColor = accents.primaryGlow,
                                onClick = onOpenAlarm,
                                testTag = "phone_ctrl_alarm",
                                modifier = Modifier.weight(1f)
                            )
                            AnimatedControlTile(
                                icon = Icons.Filled.CameraAlt,
                                label = "CAMERA",
                                active = false,
                                activeColor = accents.secondaryGlow,
                                onClick = onOpenCamera,
                                testTag = "phone_ctrl_camera",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AnimatedControlTile(
                                icon = Icons.Filled.Screenshot,
                                label = "SHOT",
                                active = false,
                                activeColor = accents.secondaryGlow,
                                onClick = onScreenshot,
                                testTag = "phone_ctrl_screenshot",
                                modifier = Modifier.weight(1f)
                            )
                            AnimatedControlTile(
                                icon = Icons.Filled.Lock,
                                label = "LOCK",
                                active = false,
                                activeColor = StatusAmber,
                                onClick = onLockScreen,
                                testTag = "phone_ctrl_lock",
                                modifier = Modifier.weight(1f)
                            )
                            AnimatedControlTile(
                                icon = Icons.Filled.Settings,
                                label = "SETTINGS",
                                active = false,
                                activeColor = accents.primaryGlow,
                                onClick = onOpenSystemSettings,
                                testTag = "phone_ctrl_settings",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Most-Used App Banner + Top Apps Bar Breakdown
                        if (insights.usageAccessGranted && insights.topApps.isNotEmpty()) {
                            MostUsedAppsBreakdown(
                                topApps = insights.topApps.take(4),
                                screenTimeMinutes = insights.screenTimeMinutesToday,
                                pulseAlpha = highlightAlpha
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ObsidianVoid.copy(alpha = 0.68f),
                                border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (insights.usageAccessGranted) {
                                            "No app usage telemetry recorded yet. Open a few apps and tap Refresh."
                                        } else {
                                            "Grant Usage Access permission to see your most-used apps and screen time telemetry."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = HudSilver
                                    )
                                    if (!insights.usageAccessGranted) {
                                        Button(
                                            onClick = {
                                                onPlayHudSound(HudSound.SCIENTIFIC_OPEN)
                                                onGrantUsageAccess()
                                            },
                                            shape = accents.buttonShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = StatusAmber,
                                                contentColor = ObsidianVoid
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("grant_usage_access_button")
                                        ) {
                                            Text(
                                                "ENABLE USAGE ACCESS (MOST USED APPS)",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Filter Search Box
                        OutlinedTextField(
                            value = appSearchQuery,
                            onValueChange = { appSearchQuery = it },
                            placeholder = { Text("Search installed apps…", style = MaterialTheme.typography.labelMedium, color = HudMuted) },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null, tint = accents.secondaryGlow, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                if (appSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { appSearchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear app search", tint = HudMuted)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = accents.buttonShape,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accents.secondaryGlow,
                                unfocusedBorderColor = accents.cardBorder,
                                focusedTextColor = HudWhite,
                                unfocusedTextColor = HudWhite,
                                focusedContainerColor = ObsidianVoid.copy(alpha = 0.75f),
                                unfocusedContainerColor = ObsidianVoid.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("phone_apps_search_input")
                        )

                        // Animated Horizontal Quick App Strip
                        if (filteredApps.isEmpty()) {
                            Text(
                                text = "No matching apps found.",
                                style = MaterialTheme.typography.labelSmall,
                                color = HudMuted,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 2.dp),
                                modifier = Modifier.testTag("animated_apps_row")
                            ) {
                                itemsIndexed(
                                    items = filteredApps.take(18),
                                    key = { _, app -> app.packageName }
                                ) { idx, app ->
                                    val usageInfo = usageMap[app.packageName]
                                    AnimatedPhoneAppItem(
                                        app = app,
                                        index = idx,
                                        usageRank = usageInfo?.first,
                                        usageMinutes = usageInfo?.second,
                                        onClick = { onLaunchApp(app) }
                                    )
                                }
                            }

                            if (filteredApps.size > 6) {
                                OutlinedButton(
                                    onClick = {
                                        onPlayHudSound(HudSound.SCIENTIFIC_OPEN)
                                        showAllAppsGrid = !showAllAppsGrid
                                    },
                                    shape = accents.buttonShape,
                                    border = BorderStroke(1.dp, accents.cardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("toggle_all_apps_button")
                                ) {
                                    Icon(
                                        imageVector = if (showAllAppsGrid) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = null,
                                        tint = accents.secondaryGlow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (showAllAppsGrid) "HIDE FULL APP LIST" else "SHOW ALL ${filteredApps.size} INSTALLED APPS",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = HudWhite
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = showAllAppsGrid,
                                enter = expandVertically(tween(260)) + fadeIn(tween(240)),
                                exit = shrinkVertically(tween(200)) + fadeOut(tween(180))
                            ) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    filteredApps.take(40).forEachIndexed { idx, app ->
                                        val usageInfo = usageMap[app.packageName]
                                        AnimatedPhoneAppItem(
                                            app = app,
                                            index = idx,
                                            usageRank = usageInfo?.first,
                                            usageMinutes = usageInfo?.second,
                                            onClick = { onLaunchApp(app) }
                                        )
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
private fun MostUsedAppsBreakdown(
    topApps: List<AppUsageEntry>,
    screenTimeMinutes: Long,
    pulseAlpha: Float
) {
    val accents = LocalHudAccents.current
    val maxMins = (topApps.maxOfOrNull { it.foregroundMinutes } ?: 1L).coerceAtLeast(1L)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianVoid.copy(alpha = 0.72f),
        border = BorderStroke(1.2.dp, accents.primaryGlow.copy(alpha = pulseAlpha)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("most_used_apps_card")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(16.dp))
                    Text(
                        text = "MOST USED APPS TODAY",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = HudWhite
                    )
                }
                StatusBadge(label = "${screenTimeMinutes}m TOTAL", activeColor = StatusEmerald)
            }

            topApps.forEachIndexed { idx, entry ->
                val targetRatio = (entry.foregroundMinutes.toFloat() / maxMins.toFloat()).coerceIn(0.08f, 1f)
                var entered by remember(entry.packageName) { mutableStateOf(false) }
                LaunchedEffect(entry.packageName) { entered = true }
                val animatedFill by animateFloatAsState(
                    targetValue = if (entered) targetRatio else 0f,
                    animationSpec = tween(durationMillis = 520 + idx * 110, easing = FastOutSlowInEasing),
                    label = "usage_bar_${entry.packageName}"
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "#${idx + 1} ${entry.appName}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (idx == 0) accents.primaryGlow else HudWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${entry.foregroundMinutes} min",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (idx == 0) StatusAmber else HudSilver
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(ObsidianCard)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedFill)
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        if (idx == 0) listOf(accents.primaryGlow, StatusAmber)
                                        else listOf(accents.secondaryGlow.copy(alpha = 0.8f), accents.primaryGlow.copy(alpha = 0.65f))
                                    )
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedPhoneAppItem(
    app: InstalledAppEntry,
    index: Int,
    usageRank: Int?,
    usageMinutes: Long?,
    onClick: () -> Unit
) {
    val accents = LocalHudAccents.current
    val context = LocalContext.current
    var visible by remember(app.packageName) { mutableStateOf(false) }
    LaunchedEffect(app.packageName) {
        kotlinx.coroutines.delay((index.coerceAtMost(8) * 32).toLong())
        visible = true
    }

    val itemScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.84f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
        label = "app_scale_${app.packageName}"
    )

    val appBitmap by produceState<ImageBitmap?>(initialValue = null, app.packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(app.packageName)
                if (drawable is BitmapDrawable && drawable.bitmap != null) {
                    drawable.bitmap.asImageBitmap()
                } else {
                    val w = drawable.intrinsicWidth.coerceIn(48, 128)
                    val h = drawable.intrinsicHeight.coerceIn(48, 128)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                    drawable.draw(canvas)
                    bmp.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    val isTopUsed = usageRank != null && usageRank <= 3
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isTopUsed) accents.primaryGlow.copy(alpha = 0.16f) else ObsidianVoid.copy(alpha = 0.65f),
        border = BorderStroke(
            width = if (usageRank == 1) 1.5.dp else 1.dp,
            color = when (usageRank) {
                1 -> StatusAmber
                2, 3 -> accents.secondaryGlow.copy(alpha = 0.8f)
                else -> accents.cardBorder
            }
        ),
        modifier = Modifier
            .width(92.dp)
            .scale(itemScale)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("installed_app_tile_${app.packageName}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(ObsidianCard),
                contentAlignment = Alignment.Center
            ) {
                if (appBitmap != null) {
                    Image(
                        bitmap = appBitmap!!,
                        contentDescription = "${app.appName} icon",
                        modifier = Modifier.size(34.dp).clip(CircleShape)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Apps,
                        contentDescription = "${app.appName} icon",
                        tint = accents.secondaryGlow,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Text(
                text = app.appName,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                color = HudWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            if (usageRank != null && usageMinutes != null) {
                Text(
                    text = if (usageRank == 1) "★ #1 • ${usageMinutes}m" else "#$usageRank • ${usageMinutes}m",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = if (usageRank == 1) StatusAmber else accents.secondaryGlow,
                    maxLines = 1
                )
            } else {
                Text(
                    text = "OPEN",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = HudMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun AnimatedControlTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val accents = LocalHudAccents.current
    val scale by animateFloatAsState(
        targetValue = if (active) 1.03f else 1.0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "ctrl_scale_$testTag"
    )
    Surface(
        onClick = onClick,
        shape = accents.buttonShape,
        color = if (active) activeColor.copy(alpha = 0.24f) else ObsidianVoid.copy(alpha = 0.68f),
        border = BorderStroke(1.1.dp, if (active) activeColor else accents.cardBorder),
        modifier = modifier
            .height(48.dp)
            .scale(scale)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeColor else HudSilver,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                color = if (active) HudWhite else HudSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
