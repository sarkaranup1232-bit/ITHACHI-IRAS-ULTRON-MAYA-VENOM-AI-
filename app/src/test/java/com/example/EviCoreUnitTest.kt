package com.example

import com.example.core.AppLaunchResolution
import com.example.core.AppLauncherEngine
import com.example.core.AppUsageEntry
import com.example.core.DeviceInsightsCollector
import com.example.core.DeviceTelemetry
import com.example.core.DiagnosticLevel
import com.example.core.DiagnosticLogBuffer
import com.example.core.InstalledAppEntry
import com.example.core.LocalTtsQueueManager
import com.example.core.OfflineCommandIntent
import com.example.core.OfflineCommandParser
import com.example.core.SafeDeviceInsights
import com.example.data.BackupArchiveManager
import com.example.data.CreatorVideo
import com.example.data.MemoryEntry
import com.example.data.ScheduledTaskEntity
import com.example.data.ScheduledTaskType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EviCoreUnitTest {

    @Before
    fun resetDiagnostics() {
        DiagnosticLogBuffer.clearBuffer()
    }

    @Test
    fun appLauncher_resolvesAliasFuzzyAndMissing() {
        val sampleApps = listOf(
            InstalledAppEntry("Free Fire", "com.dts.freefireth"),
            InstalledAppEntry("YouTube", "com.google.android.youtube"),
            InstalledAppEntry("WhatsApp", "com.whatsapp"),
            InstalledAppEntry("Spotify", "com.spotify.music")
        )

        val ffRes = AppLauncherEngine.resolveFromList("ff", sampleApps)
        assertTrue(ffRes is AppLaunchResolution.Found)
        val ffFound = ffRes as AppLaunchResolution.Found
        assertEquals("com.dts.freefireth", ffFound.app.packageName)
        assertTrue(ffFound.matchedByAlias)

        val fuzzyRes = AppLauncherEngine.resolveFromList("Spotfy", sampleApps)
        assertTrue(fuzzyRes is AppLaunchResolution.Found)
        assertEquals("com.spotify.music", (fuzzyRes as AppLaunchResolution.Found).app.packageName)

        val missingRes = AppLauncherEngine.resolveFromList("xyznonexistentapp", sampleApps)
        assertTrue(missingRes is AppLaunchResolution.NotInstalled)
    }

    @Test
    fun offlineCommandParser_parsesCorePhoneIntents() {
        assertEquals(
            OfflineCommandIntent.OpenApp("ff"),
            OfflineCommandParser.parse("open ff")
        )
        assertEquals(
            OfflineCommandIntent.SetTorch(true),
            OfflineCommandParser.parse("flashlight on")
        )
        assertEquals(
            OfflineCommandIntent.SetTorch(false),
            OfflineCommandParser.parse("torch off")
        )
        assertEquals(
            OfflineCommandIntent.SetAlarm(7, 30, "MOUSOMI AI"),
            OfflineCommandParser.parse("set alarm 7:30 am")
        )
        assertEquals(
            OfflineCommandIntent.DialNumber("Mom"),
            OfflineCommandParser.parse("call Mom")
        )
        assertEquals(
            OfflineCommandIntent.SendSms("John", "hello there"),
            OfflineCommandParser.parse("sms John: hello there")
        )
        assertEquals(
            OfflineCommandIntent.ReadDeviceStatus,
            OfflineCommandParser.parse("battery status")
        )
        assertEquals(
            OfflineCommandIntent.OpenDiagnostics,
            OfflineCommandParser.parse("open diagnostics")
        )
    }

    @Test
    fun backupArchive_plainAndEncryptedZipRoundtrip() {
        val memories = listOf(
            MemoryEntry(title = "Studio Pref", content = "Prefer Bengali voice", category = "PREFERENCES")
        )
        val videos = listOf(
            CreatorVideo(title = "EVI 1.0.4 Demo", stage = "SCRIPT", sponsor = "None")
        )
        val tasks = listOf(
            ScheduledTaskEntity(
                title = "Morning Check",
                taskType = ScheduledTaskType.MORNING_BRIEFING.name,
                triggerAtMillis = 1_800_000_000_000L
            )
        )

        val plainZip = BackupArchiveManager.exportZipBytes(memories, videos, tasks, passphrase = "")
        val plainParsed = BackupArchiveManager.parseZipBytes(plainZip, passphrase = "")
        assertFalse(plainParsed.wasEncrypted)
        assertEquals(1, plainParsed.memories.size)
        assertEquals("Studio Pref", plainParsed.memories.first().title)
        assertEquals(1, plainParsed.videos.size)
        assertEquals(1, plainParsed.tasks.size)

        val encryptedZip = BackupArchiveManager.exportZipBytes(memories, videos, tasks, passphrase = "orbit-secret-pass")
        val encParsed = BackupArchiveManager.parseZipBytes(encryptedZip, passphrase = "orbit-secret-pass")
        assertTrue(encParsed.wasEncrypted)
        assertEquals("Prefer Bengali voice", encParsed.memories.first().content)
        assertEquals("EVI 1.0.4 Demo", encParsed.videos.first().title)
        assertEquals("Morning Check", encParsed.tasks.first().title)

        val wrongPass = runCatching {
            BackupArchiveManager.parseZipBytes(encryptedZip, passphrase = "wrong-password")
        }
        assertTrue(wrongPass.isFailure)
    }

    @Test
    fun diagnosticLogBuffer_capsAt200AndBuildsReport() {
        repeat(205) { idx ->
            DiagnosticLogBuffer.recordInfo("TestTag", "Event #$idx")
        }
        DiagnosticLogBuffer.recordError("Voice", "Simulated TTS fault")

        val events = DiagnosticLogBuffer.events.value
        assertEquals(200, events.size)
        assertEquals(DiagnosticLevel.ERROR, events.first().level)
        assertEquals("Simulated TTS fault", events.first().message)

        val report = DiagnosticLogBuffer.buildExportReport()
        assertTrue(report.contains("MOUSOMI AI — DIAGNOSTIC REPORT"))
        assertTrue(report.contains("Simulated TTS fault"))
    }

    @Test
    fun ttsLocaleFallbackChain_preservesOrderAndPriority() {
        val chain = LocalTtsQueueManager.buildLocaleFallbackChain("bn-BD")
        val tags = chain.map { it.toLanguageTag() }
        assertEquals("bn-BD", tags.first())
        assertTrue(tags.contains("bn-IN"))
        assertTrue(tags.contains("hi-IN"))
        assertTrue(tags.contains("en-IN"))
        assertTrue(tags.contains("en-US"))
    }

    @Test
    fun offlineCommandParser_parsesPhoneControlAndMostUsedAppIntents() {
        assertEquals(OfflineCommandIntent.OpenWifiSettings, OfflineCommandParser.parse("wifi settings"))
        assertEquals(OfflineCommandIntent.OpenBluetoothSettings, OfflineCommandParser.parse("bluetooth settings"))
        assertEquals(OfflineCommandIntent.OpenSoundSettings, OfflineCommandParser.parse("sound settings"))
        assertEquals(OfflineCommandIntent.OpenDisplaySettings, OfflineCommandParser.parse("display settings"))
        assertEquals(OfflineCommandIntent.AdjustVolume(2), OfflineCommandParser.parse("ভলিউম বাড়াও"))
        assertEquals(OfflineCommandIntent.AdjustVolume(-2), OfflineCommandParser.parse("volume down"))
        assertEquals(OfflineCommandIntent.TakeScreenshot, OfflineCommandParser.parse("take screenshot"))
        assertEquals(OfflineCommandIntent.ReadInstalledAppsSummary, OfflineCommandParser.parse("most used app"))
        assertEquals(OfflineCommandIntent.ReadInstalledAppsSummary, OfflineCommandParser.parse("কোন অ্যাপ বেশি ব্যবহার"))
    }

    @Test
    fun spokenPhoneAndAppReport_formatsTopUsedAppsAndFallback() {
        val telemetry = DeviceTelemetry(batteryPercent = 84, ramPercent = 42, storagePercent = 55)
        val grantedInsights = SafeDeviceInsights(
            installedLauncherAppCount = 24,
            usageAccessGranted = true,
            screenTimeMinutesToday = 135,
            topApps = listOf(
                AppUsageEntry("YouTube", "com.google.android.youtube", 75),
                AppUsageEntry("WhatsApp", "com.whatsapp", 40)
            )
        )
        val bnReport = DeviceInsightsCollector.buildSpokenPhoneAndAppReport(true, telemetry, grantedInsights)
        assertTrue(bnReport.contains("YouTube"))
        assertTrue(bnReport.contains("75 মিনিট"))
        assertTrue(bnReport.contains("24টি অ্যাপ"))

        val enReport = DeviceInsightsCollector.buildSpokenPhoneAndAppReport(false, telemetry, grantedInsights)
        assertTrue(enReport.contains("YouTube at 75 minutes"))
        assertTrue(enReport.contains("135 minutes"))

        val ungrantedReport = DeviceInsightsCollector.buildSpokenPhoneAndAppReport(
            isBn = false,
            telemetry = telemetry,
            insights = SafeDeviceInsights(installedLauncherAppCount = 18, usageAccessGranted = false)
        )
        assertTrue(ungrantedReport.contains("Grant Usage Access"))
    }

    @Test
    fun localTtsVoiceScoring_prefersHighQualityGoogleVoiceOverRoboticEspeak() {
        val bnLocale = java.util.Locale.forLanguageTag("bn-BD")
        val espeakScore = LocalTtsQueueManager.scoreVoiceCandidate(
            voiceName = "espeak-bn-robot",
            voiceLocale = bnLocale,
            quality = android.speech.tts.Voice.QUALITY_NORMAL,
            requiresNetwork = false,
            notInstalled = false,
            targetLocale = bnLocale,
            preferFemale = true
        )
        val googleNeuralScore = LocalTtsQueueManager.scoreVoiceCandidate(
            voiceName = "bn-bd-x-sfg-local",
            voiceLocale = bnLocale,
            quality = android.speech.tts.Voice.QUALITY_VERY_HIGH,
            requiresNetwork = false,
            notInstalled = false,
            targetLocale = bnLocale,
            preferFemale = true
        )
        assertTrue(googleNeuralScore > espeakScore)
    }

    @Test
    fun coreVisualModes_haveDistinctVoicesAndExplicitActivationPhrases() {
        val modes = com.example.ui.theme.CoreVisualMode.entries
        assertEquals(5, modes.size)
        assertEquals(5, modes.map { it.geminiVoiceName }.toSet().size)
        assertEquals(5, modes.map { it.elevenLabsVoiceId }.toSet().size)
        assertEquals(5, modes.map { it.ttsPitch to it.ttsRate }.toSet().size)

        for (mode in modes) {
            assertTrue(
                "${mode.displayName} activatedPhraseEn must mention activated",
                mode.activatedPhraseEn.contains("activated", ignoreCase = true)
            )
            assertTrue(
                "${mode.displayName} activatedPhraseBn must mention অ্যাক্টিভেটেড",
                mode.activatedPhraseBn.contains("অ্যাক্টিভেটেড")
            )
        }

        // VENOM must be deepest thick chest-bass pitch, ULTRON/ITACHI baritone
        assertTrue(com.example.ui.theme.CoreVisualMode.VENOM.ttsPitch < 0.65f)
        assertTrue(com.example.ui.theme.CoreVisualMode.ULTRON.ttsPitch <= 0.80f)
        assertTrue(com.example.ui.theme.CoreVisualMode.ITACHI.ttsPitch <= 0.86f)
        for (mode in modes) {
            assertTrue(mode.activatedPhraseHi.isNotBlank())
            assertEquals(mode.activatedPhraseEn, mode.activatedPhraseFor("en-US"))
            assertEquals(mode.activatedPhraseBn, mode.activatedPhraseFor("bn-BD"))
            assertEquals(mode.activatedPhraseHi, mode.activatedPhraseFor("hi-IN"))
        }
        assertEquals(
            com.example.ui.theme.CoreVisualMode.VENOM,
            com.example.ui.theme.CoreVisualMode.detectFromTranscript("वेनम एक्टिवेट")
        )
        // STT Bengali mishearing routing: "ভাইরাস অ্যাক্টিভেট" -> IRIS, "ভাইরাস স্ক্যান" -> null
        assertEquals(
            com.example.ui.theme.CoreVisualMode.IRIS,
            com.example.ui.theme.CoreVisualMode.detectFromTranscript("ভাইরাস অ্যাক্টিভেট")
        )
        assertTrue(com.example.ui.theme.CoreVisualMode.isPureActivationCommand("ভেনম অ্যাক্টিভেট করো"))
        assertEquals(null, com.example.ui.theme.CoreVisualMode.detectFromTranscript("ভাইরাস স্ক্যান করো"))
    }

    @Test
    fun personaAudioProcessor_shapesDistinctPcmAndGhostlyVenomTail() {
        val sampleRate = 24000
        val sampleCount = 2400 // 100ms
        val inputPcm = ByteArray(sampleCount * 2)
        for (i in 0 until sampleCount) {
            val s = (kotlin.math.sin(2.0 * Math.PI * 220.0 * i / sampleRate) * 14000.0).toInt()
            inputPcm[i * 2] = (s and 0xFF).toByte()
            inputPcm[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }

        val venomOut = com.example.core.PersonaAudioProcessor.applyPersonaAudioFx(
            inputPcm, sampleRate, com.example.ui.theme.CoreVisualMode.VENOM
        )
        val mayaOut = com.example.core.PersonaAudioProcessor.applyPersonaAudioFx(
            inputPcm, sampleRate, com.example.ui.theme.CoreVisualMode.MAYA
        )
        val ultronOut = com.example.core.PersonaAudioProcessor.applyPersonaAudioFx(
            inputPcm, sampleRate, com.example.ui.theme.CoreVisualMode.ULTRON
        )

        // Ghostly symbiote adds echo tail beyond Maya's clean frame length
        assertTrue(venomOut.size > mayaOut.size)
        assertTrue(ultronOut.size > mayaOut.size)
        assertTrue(venomOut.any { it.toInt() != 0 })

        // Verify PlaybackParams differ strongly across characters
        val (venomPitch, venomSpeed) = com.example.core.PersonaAudioProcessor.playbackParamsFor(
            com.example.ui.theme.CoreVisualMode.VENOM
        )
        val (irisPitch, irisSpeed) = com.example.core.PersonaAudioProcessor.playbackParamsFor(
            com.example.ui.theme.CoreVisualMode.IRIS
        )
        assertTrue(venomPitch < 0.65f)
        assertTrue(irisPitch > 1.0f)
        assertTrue(venomSpeed < irisSpeed)
    }

    @Test
    fun defaultLocaleIsEnglishAndScientificSoundsExist() {
        val defaults = com.example.data.OrbitSettings()
        assertEquals("en-US", defaults.voiceLocaleTag)
        val allSounds = com.example.core.HudSound.entries.toSet()
        assertTrue(allSounds.contains(com.example.core.HudSound.SCIENTIFIC_OPEN))
        assertTrue(allSounds.contains(com.example.core.HudSound.APP_WARP_LAUNCH))
    }

    @Test
    fun apiKeyGate_controlsActivationVoiceAndAllCoresHaveFixedActivationSfx() {
        val emptySettings = com.example.data.OrbitSettings()
        assertFalse(emptySettings.hasVoiceApiKey)

        val blankSpaceSettings = emptySettings.copy(geminiApiKey = "   ", elevenLabsApiKey = "\t")
        assertFalse(blankSpaceSettings.hasVoiceApiKey)

        val geminiOnly = emptySettings.copy(geminiApiKey = "AIzaTestKey12345")
        assertTrue(geminiOnly.hasVoiceApiKey)

        val elevenOnly = emptySettings.copy(elevenLabsApiKey = "sk_test_12345")
        assertTrue(elevenOnly.hasVoiceApiKey)

        val modes = com.example.ui.theme.CoreVisualMode.entries
        assertEquals(5, modes.map { com.example.core.HudSound.impactForMode(it) }.toSet().size)
        assertEquals(5, modes.map { com.example.core.HudSound.lockForMode(it) }.toSet().size)
        assertEquals(5, modes.map { com.example.core.HudSound.readyForMode(it) }.toSet().size)
        assertTrue(com.example.core.HudSound.entries.contains(com.example.core.HudSound.API_ACTIVATED))
        assertTrue(com.example.core.HudSound.entries.contains(com.example.core.HudSound.MECHA_SHATTER))
    }
}
