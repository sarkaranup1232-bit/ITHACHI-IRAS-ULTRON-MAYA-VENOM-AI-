package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.AgentPowerEngine
import com.example.core.HudSound
import com.example.core.PermissionStatusItem
import com.example.core.SocialPlatform
import com.example.core.configureAppCheck
import com.example.service.FloatingOrbService
import com.example.service.OrbitGuardService
import com.example.ui.OrbitViewModel
import com.example.ui.components.AgentDeckSheet
import com.example.ui.components.AutomationModesHubDialog
import com.example.ui.components.BugHunterDiagnosticsDialog
import com.example.ui.components.HudBackdrop
import com.example.ui.components.IrisAnnotationDialog
import com.example.ui.components.ItachiAuditDialog
import com.example.ui.components.MechaShatterOverlay
import com.example.ui.components.NeonBorderLightOverlay
import com.example.ui.components.PermissionSetupWizard
import com.example.ui.components.SafetyApprovalDialog
import com.example.ui.components.StartupBootOverlay
import com.example.ui.components.UltronRoutineSheetDialog
import com.example.ui.components.VenomCleanupConsentDialog
import com.example.ui.components.VenomMacroSheetDialog
import com.example.ui.screens.AccessCenterScreen
import com.example.ui.screens.CommsConsoleScreen
import com.example.ui.screens.DataApiHubScreen
import com.example.ui.screens.MemoryCoreScreen
import com.example.ui.screens.OrbitCoreScreen
import com.example.ui.theme.CrimsonOrbitTheme
import com.example.ui.theme.HudMuted
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianBase

private const val ROUTE_CORE = "core"
private const val ROUTE_COMMS = "comms"
private const val ROUTE_MEMORY = "memory"
private const val ROUTE_DATA_HUB = "data_hub"
private const val ROUTE_ACCESS = "access"

private data class MousomiNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_ITEMS = listOf(
    MousomiNavItem(ROUTE_CORE, "CORE", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_core"),
    MousomiNavItem(ROUTE_COMMS, "COMMS", Icons.Filled.Forum, Icons.Outlined.Forum, "nav_comms"),
    MousomiNavItem(ROUTE_MEMORY, "MEMORY", Icons.Filled.Memory, Icons.Outlined.Memory, "nav_memory"),
    MousomiNavItem(ROUTE_DATA_HUB, "API HUB", Icons.Filled.Hub, Icons.Outlined.Hub, "nav_data_hub"),
    MousomiNavItem(ROUTE_ACCESS, "ACCESS", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_access")
)

class MainActivity : ComponentActivity() {
    private var voiceTriggerNonce = mutableIntStateOf(0)
    private var wakeTriggerNonce = mutableIntStateOf(0)
    private var pendingWakeMode = mutableStateOf<String?>(null)
    private var pendingWakeCommand = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check before UI or ViewModels.
        configureAppCheck(this, intent)

        // STEP 2: Full-bleed edge-to-edge HUD.
        enableEdgeToEdge()

        processLaunchIntent(intent)

        setContent {
            MousomiAiApp(
                voiceLaunchTrigger = voiceTriggerNonce.intValue,
                wakeLaunchTrigger = wakeTriggerNonce.intValue,
                wakeModeName = pendingWakeMode.value,
                wakeCommandText = pendingWakeCommand.value
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        processLaunchIntent(intent)
    }

    private fun processLaunchIntent(intent: Intent?) {
        if (intent == null) return
        val wakeMode = intent.getStringExtra(OrbitGuardService.EXTRA_WAKE_MODE)
        val wakeCmd = intent.getStringExtra(OrbitGuardService.EXTRA_WAKE_COMMAND)
        if (!wakeMode.isNullOrBlank() || !wakeCmd.isNullOrBlank()) {
            pendingWakeMode.value = wakeMode
            pendingWakeCommand.value = wakeCmd
            wakeTriggerNonce.intValue += 1
            return
        }
        if (isVoiceLaunchIntent(intent)) {
            voiceTriggerNonce.intValue += 1
        }
    }

    private fun isVoiceLaunchIntent(intent: Intent?): Boolean {
        if (intent == null) return false
        return intent.getBooleanExtra(FloatingOrbService.EXTRA_START_VOICE, false) ||
            intent.action == Intent.ACTION_ASSIST ||
            intent.action == Intent.ACTION_VOICE_COMMAND
    }
}

@Composable
private fun MousomiAiApp(
    voiceLaunchTrigger: Int = 0,
    wakeLaunchTrigger: Int = 0,
    wakeModeName: String? = null,
    wakeCommandText: String? = null,
    viewModel: OrbitViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val memories by viewModel.allMemories.collectAsStateWithLifecycle()
    val logs by viewModel.automationLogs.collectAsStateWithLifecycle()
    val creatorVideos by viewModel.creatorVideos.collectAsStateWithLifecycle()
    val scheduledTasks by viewModel.scheduledTasks.collectAsStateWithLifecycle()
    val diagnosticEvents by viewModel.diagnosticEvents.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val floatingOrbActive by viewModel.floatingOrbActive.collectAsStateWithLifecycle()
    val backgroundWakeListening by viewModel.backgroundWakeActive.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val voiceBackend by viewModel.activeVoiceBackend.collectAsStateWithLifecycle()
    val hubProviders by viewModel.hubProviders.collectAsStateWithLifecycle()
    val hubSummary by viewModel.hubSummary.collectAsStateWithLifecycle()
    val hubTestingAll by viewModel.hubTestingAll.collectAsStateWithLifecycle()
    val metaLinkStatus by viewModel.metaLinkStatus.collectAsStateWithLifecycle()
    val socialDrafts by viewModel.socialDrafts.collectAsStateWithLifecycle()
    val socialActivityLogs by viewModel.socialActivityLogs.collectAsStateWithLifecycle()
    val pickedSocialImageUri by viewModel.pickedSocialImageUri.collectAsStateWithLifecycle()
    val socialPayloadPreview by viewModel.socialPayloadPreview.collectAsStateWithLifecycle()
    val isPublishingSocial by viewModel.isPublishingSocial.collectAsStateWithLifecycle()
    var showStartupBoot by rememberSaveable { mutableStateOf(voiceLaunchTrigger == 0 && wakeLaunchTrigger == 0) }
    var showManualWizard by rememberSaveable { mutableStateOf(false) }
    var showAgentDeck by rememberSaveable { mutableStateOf(false) }
    var showUltronRoutines by rememberSaveable { mutableStateOf(false) }
    var showVenomMacros by rememberSaveable { mutableStateOf(false) }
    var showAutomationHub by rememberSaveable { mutableStateOf(false) }
    var showBugHunter by rememberSaveable { mutableStateOf(false) }
    var pendingZipPassphrase by remember { mutableStateOf("") }

    val context = LocalContext.current
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: ROUTE_CORE

    var pickedIrisBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingSocialPlatform by remember { mutableStateOf<SocialPlatform?>(null) }

    val exportZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupZip(uri, pendingZipPassphrase)
        }
        pendingZipPassphrase = ""
    }

    val importZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackupZip(uri, pendingZipPassphrase)
        }
        pendingZipPassphrase = ""
    }

    val socialMediaPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val platform = pendingSocialPlatform
        pendingSocialPlatform = null
        if (uri != null && platform != null) {
            val mime = context.contentResolver.getType(uri) ?: "image/*"
            viewModel.shareMediaToSocial(
                uri = uri,
                mimeType = mime,
                caption = "Shared via MOUSOMI AI",
                platform = platform
            )
        }
    }

    val hubSocialPhotoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        viewModel.setPickedSocialImageUri(uri)
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startVoiceInput()
        else viewModel.showNotice("Microphone permission required for voice commands.")
    }

    val genericPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshPermissions() }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.setGuardEnabled(true)
        viewModel.refreshPermissions()
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissions()
        if (granted) viewModel.refreshWeather(speakSummary = false)
    }

    val wakeMicLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.setBackgroundWakeEnabled(true)
        else viewModel.showNotice("Microphone permission required for Always-On Voice Wake.")
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    pickedIrisBitmap = BitmapFactory.decodeStream(stream)
                }
            } catch (_: Exception) {
                viewModel.showNotice("Could not load selected image.")
            }
        }
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val granted = result.resultCode == Activity.RESULT_OK && result.data != null
        viewModel.setScreenCaptureActive(granted)
        viewModel.showNotice(
            if (granted) "Screen capture consent granted for IRIS session."
            else "Screen capture cancelled."
        )
    }

    val handleMicClick: () -> Unit = {
        if (isListening) {
            viewModel.stopVoiceInput()
        } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            viewModel.startVoiceInput()
        } else {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val handlePickIrisImage: () -> Unit = {
        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val assistantRoleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshPermissions()
        viewModel.showNotice(
            if (viewModel.permissionInspector.isDefaultAssistant()) "MOUSOMI AI set as Default Digital Assistant."
            else "Assistant role unchanged."
        )
    }

    val handleGuardToggle: (Boolean) -> Unit = { enable ->
        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.setGuardEnabled(enable)
        }
    }

    val handleBackgroundWakeToggle: (Boolean) -> Unit = { enable ->
        if (enable && ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            wakeMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            viewModel.setBackgroundWakeEnabled(enable)
        }
    }

    val handleRequestAssistantRole: () -> Unit = {
        val roleIntent = viewModel.permissionInspector.createAssistantRoleIntent()
        if (roleIntent != null) {
            assistantRoleLauncher.launch(roleIntent)
        } else {
            viewModel.permissionInspector.openAssistantSettings()
        }
    }

    val handleConfigurePermission: (PermissionStatusItem) -> Unit = { perm ->
        when {
            perm.runtimePermission != null -> genericPermLauncher.launch(perm.runtimePermission)
            perm.id == "notif_listener" -> viewModel.permissionInspector.openNotificationListenerSettings()
            perm.id == "overlay" -> viewModel.permissionInspector.openOverlaySettings()
            perm.id == "write_settings" -> viewModel.permissionInspector.openWriteSettings()
            perm.id == "dnd_policy" -> viewModel.permissionInspector.openDndPolicySettings()
            perm.id == "assistant_role" -> handleRequestAssistantRole()
            perm.id == "battery" -> viewModel.permissionInspector.openBatteryOptimizationSettings()
            perm.id == "guard_service" -> handleGuardToggle(!uiState.settings.guardEnabled)
            perm.id == "screen_capture" -> {
                if (uiState.isScreenCaptureActive) {
                    viewModel.setScreenCaptureActive(false)
                    viewModel.showNotice("Screen capture session stopped.")
                } else {
                    val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
                }
            }
            else -> viewModel.permissionInspector.openAppDetailsSettings()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, uiState.settings.backgroundWakeEnabled, uiState.settings.voiceLocaleTag) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.refreshPermissions()
                    viewModel.refreshDeviceInsights()
                    OrbitGuardService.setForegroundUiBusy(
                        context = context,
                        busy = true,
                        bgWakeEnabled = uiState.settings.backgroundWakeEnabled,
                        locale = uiState.settings.voiceLocaleTag
                    )
                }
                Lifecycle.Event.ON_PAUSE -> {
                    OrbitGuardService.setForegroundUiBusy(
                        context = context,
                        busy = false,
                        bgWakeEnabled = uiState.settings.backgroundWakeEnabled,
                        locale = uiState.settings.voiceLocaleTag
                    )
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(voiceLaunchTrigger) {
        if (voiceLaunchTrigger > 0) {
            showStartupBoot = false
            handleMicClick()
        }
    }

    LaunchedEffect(wakeLaunchTrigger) {
        if (wakeLaunchTrigger > 0) {
            showStartupBoot = false
            viewModel.handleExternalWake(wakeModeName, wakeCommandText)
        }
    }

    LaunchedEffect(uiState.replayBootNonce) {
        if (uiState.replayBootNonce > 0) {
            showStartupBoot = true
        }
    }

    LaunchedEffect(uiState.openDiagnosticsNonce) {
        if (uiState.openDiagnosticsNonce > 0) {
            showBugHunter = true
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        if (route != currentRoute) {
            viewModel.playUiSound(HudSound.SCIENTIFIC_OPEN, haptic = false)
            navController.navigate(route) {
                popUpTo(ROUTE_CORE) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    CrimsonOrbitTheme(
        mode = uiState.settings.visualMode,
        emotion = uiState.activeEmotion,
        surfacePreset = uiState.settings.themeSurfacePreset
    ) {
        val accents = LocalHudAccents.current
        val isActiveGlow = isListening || isSpeaking || uiState.isLiveModeActive || uiState.isBoosted

        HudBackdrop(isBoosted = uiState.isBoosted) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp
                val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

                Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets.systemBars,
                        bottomBar = {
                            if (!useRail && !imeVisible) {
                                NavigationBar(
                                    containerColor = ObsidianBase.copy(alpha = 0.92f),
                                    tonalElevation = 0.dp
                                ) {
                                    NAV_ITEMS.forEach { item ->
                                        val selected = currentRoute == item.route
                                        val iconScale by animateFloatAsState(
                                            targetValue = if (selected) 1.18f else 1f,
                                            animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
                                            label = "nav_scale_${item.route}"
                                        )
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateTo(item.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = item.label,
                                                    modifier = Modifier.scale(iconScale)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = item.label,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium,
                                                        letterSpacing = 0.7.sp
                                                    )
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = accents.primaryGlow,
                                                selectedTextColor = HudWhite,
                                                indicatorColor = accents.primaryGlow.copy(alpha = 0.22f),
                                                unselectedIconColor = HudMuted,
                                                unselectedTextColor = HudMuted
                                            ),
                                            modifier = Modifier.testTag(item.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = ObsidianBase.copy(alpha = 0.90f),
                                    modifier = Modifier.windowInsetsPadding(WindowInsets(top = 8.dp))
                                ) {
                                    NAV_ITEMS.forEach { item ->
                                        val selected = currentRoute == item.route
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { navigateTo(item.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = item.label
                                                )
                                            },
                                            label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                            colors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = accents.primaryGlow,
                                                selectedTextColor = HudWhite,
                                                indicatorColor = accents.primaryGlow.copy(alpha = 0.16f),
                                                unselectedIconColor = HudMuted,
                                                unselectedTextColor = HudMuted
                                            ),
                                            modifier = Modifier.testTag(item.testTag)
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .imePadding()
                            ) {
                                if (!uiState.isOnline) {
                                    Surface(
                                        color = Color(0xFF4A0E16),
                                        border = BorderStroke(1.dp, Color(0xFFFF4D5A)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                            .testTag("offline_warning_banner")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Filled.WifiOff, contentDescription = "Offline", tint = Color(0xFFFF6B76), modifier = Modifier.size(18.dp))
                                            Text(
                                                text = "OFFLINE • Internet disconnected (live AI & cloud voice paused)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = HudWhite
                                            )
                                        }
                                    }
                                }
                                NavHost(
                                    navController = navController,
                                    startDestination = ROUTE_CORE,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                ) {
                                composable(ROUTE_CORE) {
                                    OrbitCoreScreen(
                                        uiState = uiState,
                                        isListening = isListening,
                                        isSpeaking = isSpeaking,
                                        floatingOrbActive = floatingOrbActive,
                                        partialTranscript = partialTranscript,
                                        audioLevel = audioLevel,
                                        voiceBackendLabel = voiceBackend,
                                        whatsAppAlertCount = notifications.count { it.isWhatsApp },
                                        onSelectMode = { viewModel.setVisualMode(it, triggerShatter = true, speakActivation = true) },
                                        onMicClick = handleMicClick,
                                        onToggleLiveMode = {
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                                viewModel.toggleLiveMode()
                                            } else {
                                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        },
                                        onStopAllClick = { viewModel.stopAllAutomation() },
                                        onBoostClick = { viewModel.triggerShatterBoost() },
                                        onPickImageForIris = handlePickIrisImage,
                                        onStartRoboticGuide = { viewModel.startRoboticScreenGuide() },
                                        onItachiShieldFocus = { viewModel.triggerItachiShieldFocus() },
                                        onItachiScamAudit = { viewModel.runItachiForensicAudit() },
                                        onOpenUltronRoutines = {
                                            viewModel.playUiSound(HudSound.SCIENTIFIC_OPEN)
                                            showUltronRoutines = true
                                        },
                                        onScanVenomCache = { viewModel.scanVenomCacheForConsent() },
                                        onOpenVenomMacros = {
                                            viewModel.playUiSound(HudSound.SCIENTIFIC_OPEN)
                                            showVenomMacros = true
                                        },
                                        onSummarizeWhatsApp = {
                                            viewModel.summarizeWhatsAppNotifications()
                                            navigateTo(ROUTE_COMMS)
                                        },
                                        onGenerateDailyBrief = {
                                            viewModel.generateCreatorDailyBrief()
                                            navigateTo(ROUTE_COMMS)
                                        },
                                        onReadScreenNow = { viewModel.runOpenSkydiveReadScreen() },
                                        onScrollScreenDown = { viewModel.runOpenSkydiveScrollDown() },
                                        onToggleDryRun = { viewModel.setDryRunEnabled(it) },
                                        onWeatherClick = { viewModel.refreshWeather(speakSummary = true) },
                                        onTorchClick = { viewModel.toggleTorch() },
                                        onToggleFloatingOrb = { viewModel.toggleFloatingOrb(!floatingOrbActive) },
                                        onLockScreenClick = { viewModel.requestLockScreen() },
                                        onToggleMuteClick = { viewModel.toggleSoundMute() },
                                        onOpenSettings = { navigateTo(ROUTE_ACCESS) },
                                        onOpenAgentDeck = {
                                            viewModel.playUiSound(HudSound.SCIENTIFIC_OPEN)
                                            showAgentDeck = true
                                        },
                                        onReplaySpeech = { viewModel.replayLastSpeech() },
                                        onStopSpeech = { viewModel.stopSpeech() },
                                        onSelectEmotion = { emotion -> viewModel.setAgentEmotion(emotion, manual = true) },
                                        onPacifyMaya = { viewModel.pacifyMaya() },
                                        onOpenUrl = { viewModel.openExternalUrl(it) },
                                        onSaveSearchCard = { viewModel.saveSearchCardToIrisMemory(it) },
                                        onStepRoboticGuide = { viewModel.stepRoboticGuide(it) },
                                        onDismissRoboticGuide = { viewModel.dismissRoboticGuide() },
                                        onSendCommand = { viewModel.sendCommand(it) },
                                        onOpenComms = { navigateTo(ROUTE_COMMS) },
                                        onTogglePause = { viewModel.toggleCorePause() },
                                        onToggleDnd = { viewModel.toggleDndFromUi() },
                                        onToggleRinger = { viewModel.toggleRingerFromUi() },
                                        onAdjustVolume = { delta -> viewModel.adjustMediaVolumeFromUi(delta) },
                                        onCycleBrightness = { viewModel.cycleBrightnessFromUi() },
                                        onOpenWifi = { viewModel.openSystemWifi() },
                                        onOpenBluetooth = { viewModel.openSystemBluetooth() },
                                        onOpenAlarm = { viewModel.openSystemAlarms() },
                                        onOpenCamera = { viewModel.openSystemCamera() },
                                        onScreenshot = { viewModel.requestScreenshot() },
                                        onOpenSystemSettings = { viewModel.openSystemSettingsHome() },
                                        onLaunchApp = { app -> viewModel.launchInstalledApp(app) },
                                        onSpeakPhoneInsights = { viewModel.speakPhoneAndAppInsights() },
                                        onRefreshPhoneInsights = { viewModel.refreshDeviceInsights() },
                                        onGrantUsageAccess = { viewModel.insightsCollector.openUsageAccessSettings() },
                                        onPlayHudSound = { viewModel.playUiSound(it) }
                                    )
                                }

                                composable(ROUTE_COMMS) {
                                    CommsConsoleScreen(
                                        uiState = uiState,
                                        notifications = notifications,
                                        isListening = isListening,
                                        onSendCommand = { viewModel.sendCommand(it) },
                                        onSpeakMessage = { reply ->
                                            viewModel.voiceEngine.speak(
                                                text = reply,
                                                mode = uiState.settings.visualMode,
                                                preferredLocaleTag = uiState.settings.voiceLocaleTag,
                                                preferElevenLabs = uiState.settings.elevenLabsPreferred,
                                                emotion = uiState.activeEmotion
                                            )
                                        },
                                        onSelectEmotion = { emotion -> viewModel.setAgentEmotion(emotion, manual = true) },
                                        onPacifyMaya = { viewModel.pacifyMaya() },
                                        onCopiedNotice = { viewModel.showNotice("Copied to clipboard.") },
                                        onMicClick = handleMicClick,
                                        onPickImageForIris = handlePickIrisImage,
                                        onStartRoboticGuide = { viewModel.startRoboticScreenGuide() },
                                        onProjectGuideOnScreen = { steps -> viewModel.projectGuideStepsOnScreen(steps) },
                                        onStepVisualGuide = { step, speak -> viewModel.inspectVisualGuideStep(step, speak) },
                                        onPlayHudSound = { viewModel.playUiSound(it) },
                                        onOpenUrl = { viewModel.openExternalUrl(it) },
                                        onSaveSearchCard = { viewModel.saveSearchCardToIrisMemory(it) },
                                        onSummarizeWhatsApp = { viewModel.summarizeWhatsAppNotifications() },
                                        onClearComms = { viewModel.clearComms() }
                                    )
                                }

                                composable(ROUTE_MEMORY) {
                                    MemoryCoreScreen(
                                        uiState = uiState,
                                        memories = memories,
                                        logs = logs,
                                        creatorVideos = creatorVideos,
                                        onSaveMemory = { title, content, cat, agentTag, editId, force ->
                                            viewModel.saveMemory(title, content, cat, agentTag, editId, force)
                                        },
                                        onToggleApproval = { viewModel.toggleMemoryApproval(it) },
                                        onDeleteMemory = { viewModel.deleteMemory(it) },
                                        onClearConflict = { viewModel.clearMemoryConflict() },
                                        onClearLogs = { viewModel.clearAuditLogs() },
                                        onBoostClick = { viewModel.triggerShatterBoost() },
                                        onActivateAgent = { mode ->
                                            viewModel.setVisualMode(mode, triggerShatter = true, speakActivation = true)
                                            navigateTo(ROUTE_CORE)
                                        },
                                        onSaveVideo = { title, sponsor, due, notes, stage ->
                                            viewModel.saveCreatorVideo(title, sponsor, due, notes, stage)
                                        },
                                        onAdvanceVideoStage = { viewModel.advanceVideoStage(it) },
                                        onDeleteVideo = { viewModel.deleteCreatorVideo(it) },
                                        onGenerateDailyBrief = {
                                            viewModel.generateCreatorDailyBrief()
                                            navigateTo(ROUTE_COMMS)
                                        },
                                        onExportMemoriesJson = { viewModel.buildMemoryExportJson() },
                                        onExportCopied = { viewModel.showNotice("Memory JSON exported to clipboard.") },
                                        onExportBackupZip = { pass ->
                                            pendingZipPassphrase = pass
                                            exportZipLauncher.launch("mousomi_backup_${System.currentTimeMillis()}.zip")
                                        },
                                        onImportBackupZip = { pass ->
                                            pendingZipPassphrase = pass
                                            importZipLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                                        }
                                    )
                                }

                                composable(ROUTE_ACCESS) {
                                    AccessCenterScreen(
                                        uiState = uiState,
                                        floatingOrbActive = floatingOrbActive,
                                        backgroundWakeListening = backgroundWakeListening,
                                        voiceBackendLabel = voiceBackend,
                                        elevenLabsConfigured = viewModel.voiceEngine.isElevenLabsConfigured(),
                                        onRefreshPermissions = { viewModel.refreshPermissions() },
                                        onOpenPermissionWizard = { showManualWizard = true },
                                        onOpenAgentDeck = {
                                            viewModel.playUiSound(HudSound.SCIENTIFIC_OPEN)
                                            showAgentDeck = true
                                        },
                                        onConfigurePermission = handleConfigurePermission,
                                        onToggleGuard = handleGuardToggle,
                                        onToggleBackgroundWake = handleBackgroundWakeToggle,
                                        onToggleFloatingOrb = { viewModel.toggleFloatingOrb(it) },
                                        onToggleDryRun = { viewModel.setDryRunEnabled(it) },
                                        onToggleQuietMode = { viewModel.setQuietModeEnabled(it) },
                                        onToggleReducedMotion = { viewModel.setReducedMotionEnabled(it) },
                                        onSelectAutonomy = { viewModel.setAutonomyMode(it) },
                                        onSelectDiscipline = { viewModel.setDisciplineMode(it) },
                                        onUploadCadenceChange = { viewModel.setUploadCadenceDays(it) },
                                        onRequestAssistantRole = handleRequestAssistantRole,
                                        onLockScreenClick = { viewModel.requestLockScreen() },
                                        onToggleBorderLight = { viewModel.setBorderLightEnabled(it) },
                                        onToggleSound = { viewModel.toggleSoundMute() },
                                        onVolumeChange = { viewModel.setSoundVolume(it) },
                                        onToggleAutoSpeak = { viewModel.setAutoSpeak(it) },
                                        onToggleElevenLabs = { viewModel.setElevenLabsPreferred(it) },
                                        onSelectLocale = { viewModel.setVoiceLocale(it) },
                                        onSaveCallSign = { viewModel.setCallSign(it) },
                                        onSaveGeminiApiKey = { viewModel.setGeminiApiKey(it) },
                                        onTestGeminiApiKey = { viewModel.testGeminiApiAndVoice() },
                                        onSaveElevenLabsApiKey = { viewModel.setElevenLabsApiKey(it) },
                                        onTestElevenLabsVoice = { viewModel.testElevenLabsVoice() },
                                        onToggleStrictCloudVoice = { viewModel.setStrictCloudVoiceOnly(it) },
                                        onAuditionVoice = { viewModel.auditionVoice(it) },
                                        onPreviewSound = { viewModel.previewSound(it) },
                                        onOpenAccessibilitySettings = { viewModel.permissionInspector.openAccessibilitySettings() },
                                        onPickAndShareSocial = { platform ->
                                            pendingSocialPlatform = platform
                                            socialMediaPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                            )
                                        },
                                        onOpenAutomationHub = {
                                            viewModel.playUiSound(HudSound.SCIENTIFIC_OPEN)
                                            viewModel.refreshDeviceInsights()
                                            showAutomationHub = true
                                        },
                                        onOpenBugHunter = {
                                            viewModel.playUiSound(HudSound.SCIENTIFIC_OPEN)
                                            viewModel.refreshDeviceInsights()
                                            showBugHunter = true
                                        },
                                        onOpenDataHub = {
                                            navigateTo(ROUTE_DATA_HUB)
                                        },
                                        onReplayWakeDemo = {
                                            navigateTo(ROUTE_CORE)
                                            viewModel.replayWakeUpDemo()
                                        },
                                        onSelectGreetingStyle = { viewModel.setGreetingStyle(it) },
                                        onSelectThemePreset = { viewModel.setThemeSurfacePreset(it) },
                                        onSelectAppIcon = { viewModel.setAppIconPreset(it) },
                                        onWaveformChange = { sz, st, sp -> viewModel.setWaveformControls(sz, st, sp) },
                                        onToggleChimeBeforeTts = { viewModel.setPlayChimeBeforeTts(it) },
                                        onToggleInterruptQueue = { viewModel.setTtsInterruptOnNewCommand(it) },
                                        onSpeechRateChange = { viewModel.setTtsSpeechRate(it) },
                                        onSpeechPitchChange = { viewModel.setTtsSpeechPitch(it) },
                                        onToggleCallFocusStop = { viewModel.setCallFocusStopAndRelease(it) },
                                        onToggleMediaFocusPause = { viewModel.setMediaFocusPause(it) }
                                    )
                                }

                                composable(ROUTE_DATA_HUB) {
                                    DataApiHubScreen(
                                        providers = hubProviders,
                                        summary = hubSummary,
                                        isTestingAll = hubTestingAll,
                                        metaLinkStatus = metaLinkStatus,
                                        socialDrafts = socialDrafts,
                                        socialActivityLogs = socialActivityLogs,
                                        pickedSocialImageUri = pickedSocialImageUri,
                                        socialPayloadPreview = socialPayloadPreview,
                                        isPublishingSocial = isPublishingSocial,
                                        onTestAllConnections = { viewModel.testAllHubConnections() },
                                        onToggleProviderEnabled = { id, en -> viewModel.toggleHubProviderEnabled(id, en) },
                                        onSaveProviderConfig = { id, pk, sec, e1, e2, e3, e4, proxy, exp ->
                                            viewModel.saveHubProviderConfig(id, pk, sec, e1, e2, e3, e4, proxy, exp)
                                        },
                                        onTestProviderConnection = { id -> viewModel.testHubProviderConnection(id) },
                                        onRevealSecretForView = { id, sec -> viewModel.revealHubSecretForView(id, sec) },
                                        onCopySecret = { id, sec -> viewModel.copyHubSecretToClipboard(id, sec) },
                                        onClearProviderSecrets = { id -> viewModel.clearHubProviderSecrets(id) },
                                        onPickSocialPhoto = {
                                            hubSocialPhotoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        onSaveSocialDraft = { draft -> viewModel.saveSocialDraft(draft) },
                                        onDeleteSocialDraft = { id -> viewModel.deleteSocialDraft(id) },
                                        onTestSocialPayload = { draft -> viewModel.testSocialPayload(draft) },
                                        onPublishSocialNow = { draft -> viewModel.publishSocialDraft(draft) }
                                    )
                                }
                            }
                            }
                        }
                    }

                    // Global Locked Wide-Feathered Neon Border Light around entire phone display
                    NeonBorderLightOverlay(
                        enabled = uiState.settings.borderLightEnabled,
                        isActive = isActiveGlow
                    )

                    // Global ~2.3s Mecha Shatter & Magnetic Reassemble Transformation Overlay
                    MechaShatterOverlay(
                        triggerKey = uiState.shatterTriggerKey,
                        bannerTitle = uiState.shatterBannerTitle,
                        bannerSubtitle = uiState.shatterBannerSubtitle,
                        reducedMotion = uiState.settings.reducedMotionEnabled,
                        onShatterImpact = { viewModel.onShatterImpactSfx() },
                        onArmorLock = { viewModel.onArmorLockSfx() },
                        onFinished = { viewModel.onShatterCompleteSfx() }
                    )

                    // Skippable Cold-Launch Startup Sequence Overlay (DORMANT -> READY)
                    StartupBootOverlay(
                        visible = showStartupBoot,
                        reducedMotion = uiState.settings.reducedMotionEnabled,
                        greetingStyle = uiState.settings.greetingStyle,
                        callSign = uiState.settings.callSign,
                        onBootStart = { viewModel.onBootStartSfx() },
                        onBootMilestone = { stage -> viewModel.onBootMilestoneSfx(stage) },
                        onComplete = {
                            showStartupBoot = false
                            viewModel.announceStartupCoreReady()
                        }
                    )

                    // Guided Step-by-Step Permission Setup Wizard on initial startup or manual trigger
                    if (!showStartupBoot && (!uiState.settings.onboardingCompleted || showManualWizard)) {
                        PermissionSetupWizard(
                            permissions = uiState.permissions,
                            onConfigurePermission = handleConfigurePermission,
                            onEnableAccessibilityDirect = { viewModel.permissionInspector.openAccessibilitySettings() },
                            onRequestLocation = { locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                            onRequestAssistantRole = handleRequestAssistantRole,
                            onComplete = {
                                viewModel.setOnboardingCompleted(true)
                                showManualWizard = false
                                viewModel.refreshPermissions()
                            }
                        )
                    }
                }
            }
        }

        // IRIS Live-Drawing Annotation Dialog
        pickedIrisBitmap?.let { bmp ->
            IrisAnnotationDialog(
                bitmap = bmp,
                onAnalyze = { question ->
                    viewModel.analyzeImageWithIris(bmp, question)
                    pickedIrisBitmap = null
                    navigateTo(ROUTE_COMMS)
                },
                onDismiss = { pickedIrisBitmap = null }
            )
        }

        // Automation Safety Engine Approval Dialog
        uiState.pendingAutomation?.let { pending ->
            SafetyApprovalDialog(
                pending = pending,
                onApprove = { viewModel.approvePendingAutomation() },
                onCancel = { viewModel.cancelPendingAutomation() }
            )
        }

        // Contact-Safety Verification Consent Dialog (Unknown / Ambiguous WhatsApp or SMS recipient)
        uiState.pendingContactConsent?.let { consent ->
            AlertDialog(
                onDismissRequest = { viewModel.dismissPendingContactConsent() },
                containerColor = ObsidianBase,
                title = {
                    Text(
                        text = if (consent.isUnknown) "Unknown Contact Warning" else "Select Verified Contact",
                        color = HudWhite
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (consent.isUnknown) {
                                "'${consent.query}' was not found in Contacts. Confirm before messaging to avoid contacting the wrong person."
                            } else {
                                "Multiple contacts match '${consent.query}'. Select the exact recipient:"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = HudMuted
                        )
                        consent.matches.take(5).forEach { match ->
                            Surface(
                                onClick = { viewModel.confirmPendingContactSend(match.phoneNumber) },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF141822),
                                border = BorderStroke(1.dp, Color(0xFF28F0B4).copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(match.displayName, color = HudWhite, style = MaterialTheme.typography.titleSmall)
                                    Text(match.phoneNumber, color = HudMuted, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    if (consent.isUnknown && consent.query.any { it.isDigit() }) {
                        TextButton(onClick = { viewModel.confirmPendingContactSend(consent.query) }) {
                            Text("PROCEED ANYWAY", color = Color(0xFFFF6B76))
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissPendingContactConsent() }) {
                        Text("CANCEL", color = HudWhite)
                    }
                }
            )
        }

        // Interactive GitHub Agent & Repo Power Hub (Roamies + open-skydive + 5 Cores)
        if (showAgentDeck) {
            AgentDeckSheet(
                floatingOrbActive = floatingOrbActive,
                backgroundWakeEnabled = uiState.settings.backgroundWakeEnabled,
                dryRunEnabled = uiState.settings.dryRunEnabled,
                accessibilityReady = uiState.permissions.any { it.id == "accessibility" && it.isGranted },
                onToggleFloatingOrb = { viewModel.toggleFloatingOrb(!floatingOrbActive) },
                onToggleBackgroundWake = { handleBackgroundWakeToggle(!uiState.settings.backgroundWakeEnabled) },
                onToggleDryRun = { viewModel.setDryRunEnabled(!uiState.settings.dryRunEnabled) },
                onReadScreenNow = {
                    showAgentDeck = false
                    viewModel.runOpenSkydiveReadScreen()
                },
                onScrollScreenDown = {
                    showAgentDeck = false
                    viewModel.runOpenSkydiveScrollDown()
                },
                onOpenAccessibility = { viewModel.permissionInspector.openAccessibilitySettings() },
                onStartRoboticGuide = { viewModel.startRoboticScreenGuide() },
                onRunItachiAudit = { viewModel.runItachiForensicAudit() },
                onOpenUltronRoutines = { showUltronRoutines = true },
                onScanVenomCache = { viewModel.scanVenomCacheForConsent() },
                onActivateCore = { core -> viewModel.setVisualMode(core, triggerShatter = true, speakActivation = true) },
                onDismiss = { showAgentDeck = false }
            )
        }

        uiState.latestAuditReport?.let { report ->
            ItachiAuditDialog(
                report = report,
                onDismiss = { viewModel.dismissItachiAudit() },
                onOpenAccess = {
                    viewModel.dismissItachiAudit()
                    navigateTo(ROUTE_ACCESS)
                }
            )
        }

        if (showUltronRoutines) {
            UltronRoutineSheetDialog(
                onRunRoutine = { routine ->
                    showUltronRoutines = false
                    viewModel.runUltronRoutine(routine)
                },
                onDismiss = { showUltronRoutines = false }
            )
        }

        uiState.pendingCacheReport?.let { cacheReport ->
            VenomCleanupConsentDialog(
                report = cacheReport,
                dryRunEnabled = uiState.settings.dryRunEnabled,
                onConfirmClean = { viewModel.confirmVenomCacheSweep() },
                onDismiss = { viewModel.dismissVenomCacheDialog() }
            )
        }

        if (showVenomMacros) {
            VenomMacroSheetDialog(
                presets = AgentPowerEngine.defaultVenomMacros,
                onRunMacro = { preset ->
                    showVenomMacros = false
                    viewModel.runVenomMacro(preset)
                },
                onDismiss = { showVenomMacros = false }
            )
        }

        if (showBugHunter) {
            BugHunterDiagnosticsDialog(
                events = diagnosticEvents,
                voiceBackendLabel = voiceBackend,
                isOnline = uiState.isOnline,
                insights = uiState.deviceInsights,
                onClearCache = { viewModel.clearAppCache() },
                onResetQueue = { viewModel.resetTtsQueue() },
                onClearLogs = { viewModel.clearDiagnostics() },
                onExportReport = { viewModel.buildDiagnosticsText() },
                onExportCopied = { viewModel.showNotice("Diagnostic report copied to clipboard.") },
                onDismiss = { showBugHunter = false }
            )
        }

        if (showAutomationHub) {
            AutomationModesHubDialog(
                settings = uiState.settings,
                insights = uiState.deviceInsights,
                scheduledTasks = scheduledTasks,
                onRefreshInsights = { viewModel.refreshDeviceInsights() },
                onOpenUsageAccess = { viewModel.insightsCollector.openUsageAccessSettings() },
                onTestAppLaunch = { query ->
                    showAutomationHub = false
                    viewModel.launchAppByQuery(query)
                },
                onToggleTriggers = { charger, bt, shake -> viewModel.setAutomationTriggers(charger, bt, shake) },
                onSaveSleepMode = { en, sH, eH, rep -> viewModel.setSleepMode(en, sH, eH, rep) },
                onSaveDrivingMode = { en, reply -> viewModel.setDrivingMode(en, reply) },
                onSaveAccessPin = { pin -> viewModel.setAccessPin(pin) },
                onCreateTask = { title, type, target, payload, delayMin, repeatDaily ->
                    viewModel.createScheduledTask(title, type, target, payload, delayMin, repeatDaily)
                },
                onToggleTask = { viewModel.toggleScheduledTask(it) },
                onDeleteTask = { viewModel.deleteScheduledTask(it) },
                onTriggerMorningBriefing = {
                    showAutomationHub = false
                    viewModel.runMorningBriefing()
                    navigateTo(ROUTE_COMMS)
                },
                onDismiss = { showAutomationHub = false }
            )
        }
    }
}
