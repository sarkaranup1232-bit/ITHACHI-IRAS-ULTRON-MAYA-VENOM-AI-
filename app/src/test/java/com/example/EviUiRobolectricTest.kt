package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.core.AppUsageEntry
import com.example.core.DeviceTelemetry
import com.example.core.DiagnosticEvent
import com.example.core.DiagnosticLevel
import com.example.core.InstalledAppEntry
import com.example.core.SafeDeviceInsights
import com.example.data.GreetingStyle
import com.example.data.ThemeSurfacePreset
import com.example.ui.components.BugHunterDiagnosticsDialog
import com.example.ui.components.OrbitCoreHud
import com.example.ui.components.PhoneControlAndAppsSection
import com.example.ui.components.StartupBootOverlay
import com.example.ui.theme.CoreVisualMode
import com.example.ui.theme.CrimsonOrbitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EviUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun startupBootOverlay_displaysFriendlyGreetingAndSkips() {
        var skipped = false
        composeRule.setContent {
            CrimsonOrbitTheme(
                mode = CoreVisualMode.ITACHI,
                surfacePreset = ThemeSurfacePreset.DARK_NEON
            ) {
                StartupBootOverlay(
                    visible = true,
                    reducedMotion = true,
                    greetingStyle = GreetingStyle.FRIENDLY,
                    callSign = "Boss",
                    onBootStart = {},
                    onComplete = { skipped = true }
                )
            }
        }

        composeRule.onNodeWithText("Hello Boss, systems are waking up smoothly.").assertIsDisplayed()
        composeRule.onNodeWithTag("skip_boot_button").performClick()
        assertTrue(skipped)
    }

    @Test
    fun bugHunterDialog_triggersCacheResetAndExport() {
        var clearedCache = false
        var resetQueue = false
        var exported = false
        val sampleEvents = listOf(
            DiagnosticEvent(
                id = 1L,
                timestamp = "12:00:00.000",
                level = DiagnosticLevel.WARN,
                tag = "VoiceEngine",
                message = "Switched to Google TTS fallback"
            )
        )

        composeRule.setContent {
            CrimsonOrbitTheme(surfacePreset = ThemeSurfacePreset.OLED_BLACK) {
                BugHunterDiagnosticsDialog(
                    events = sampleEvents,
                    voiceBackendLabel = "GOOGLE TTS",
                    isOnline = false,
                    insights = SafeDeviceInsights(installedLauncherAppCount = 12, usageAccessGranted = false),
                    onClearCache = { clearedCache = true },
                    onResetQueue = { resetQueue = true },
                    onClearLogs = {},
                    onExportReport = { "REPORT_BODY" },
                    onExportCopied = { exported = true },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("diag_clear_cache_btn").performClick()
        composeRule.onNodeWithTag("diag_reset_queue_btn").performClick()
        composeRule.onNodeWithTag("diag_export_btn").performClick()

        assertTrue(clearedCache)
        assertTrue(resetQueue)
        assertTrue(exported)
    }

    @Test
    fun orbitCoreHud_rendersStatesAndRespondsToClick() {
        var clicked = false
        composeRule.setContent {
            CrimsonOrbitTheme(
                mode = CoreVisualMode.MAYA,
                surfacePreset = ThemeSurfacePreset.LIGHT_HUD
            ) {
                OrbitCoreHud(
                    mode = CoreVisualMode.MAYA,
                    isListening = false,
                    isThinking = false,
                    isSpeaking = true,
                    isBoosted = false,
                    isWakeChime = true,
                    isPaused = false,
                    isError = false,
                    reducedMotion = true,
                    waveformStrokeDp = 4.5f,
                    waveformSpeed = 1.4f,
                    audioLevel = 0.7f,
                    onCoreClick = { clicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("orbit_core_center_button").performClick()
        assertTrue(clicked)
    }

    @Test
    fun phoneControlAndAppsSection_switchesTabsSpeaksInfoAndLaunchesApp() {
        var spokeInsights = false
        var launchedPkg = ""
        val apps = listOf(
            InstalledAppEntry("YouTube", "com.google.android.youtube"),
            InstalledAppEntry("WhatsApp", "com.whatsapp")
        )
        val insights = SafeDeviceInsights(
            installedLauncherAppCount = 2,
            usageAccessGranted = true,
            screenTimeMinutesToday = 95,
            topApps = listOf(AppUsageEntry("YouTube", "com.google.android.youtube", 65))
        )

        composeRule.setContent {
            CrimsonOrbitTheme(
                mode = CoreVisualMode.IRIS,
                surfacePreset = ThemeSurfacePreset.DARK_NEON
            ) {
                PhoneControlAndAppsSection(
                    telemetry = DeviceTelemetry(batteryPercent = 90, ramPercent = 35),
                    insights = insights,
                    installedApps = apps,
                    isTorchOn = false,
                    isDndOn = false,
                    ringerModeLabel = "RING",
                    mediaVolumePercent = 60,
                    brightnessPercent = 70,
                    onToggleTorch = {},
                    onToggleDnd = {},
                    onToggleRinger = {},
                    onAdjustVolume = {},
                    onCycleBrightness = {},
                    onOpenWifi = {},
                    onOpenBluetooth = {},
                    onOpenAlarm = {},
                    onOpenCamera = {},
                    onScreenshot = {},
                    onLockScreen = {},
                    onOpenSystemSettings = {},
                    onLaunchApp = { launchedPkg = it.packageName },
                    onSpeakInsights = { spokeInsights = true },
                    onRefreshInsights = {},
                    onGrantUsageAccess = {}
                )
            }
        }

        composeRule.onNodeWithTag("speak_phone_app_insights_button").performClick()
        assertTrue(spokeInsights)

        composeRule.onNodeWithTag("tab_phone_apps").performClick()
        composeRule.onNodeWithTag("most_used_apps_card").assertIsDisplayed()
        composeRule.onNodeWithTag("installed_app_tile_com.google.android.youtube").performClick()
        assertEquals("com.google.android.youtube", launchedPkg)
    }
}
