package com.example.ui

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AgentEmotion
import com.example.core.AgentHubTask
import com.example.core.AgentMoodState
import com.example.core.AgentPowerEngine
import com.example.core.AgentPrompts
import com.example.core.AgentSpecialistRouter
import com.example.core.ApiHubService
import com.example.core.ApiHubSummary
import com.example.core.ApiKeyVerificationResult
import com.example.core.ApiProviderId
import com.example.core.ApiProviderPublicConfig
import com.example.core.AppIconPreset
import com.example.core.AppIconSwitcher
import com.example.core.AppLaunchResolution
import com.example.core.AppLauncherEngine
import com.example.core.AudioFocusPolicy
import com.example.core.AutomationScheduler
import com.example.core.SpecialistHandoff
import com.example.core.BoostCycleResult
import com.example.core.CallFocusAction
import com.example.core.ContactSendCheck
import com.example.core.DeviceInsightsCollector
import com.example.core.DeviceTelemetry
import com.example.core.DeviceTriggerEvent
import com.example.core.DeviceTriggerMonitor
import com.example.core.DiagnosticEvent
import com.example.core.DiagnosticLogBuffer
import com.example.core.EmotionAnalyzer
import com.example.core.GeminiDirectClient
import com.example.core.GroundedChunkLink
import com.example.core.GuideStep
import com.example.core.HudSound
import com.example.core.InstalledAppEntry
import com.example.core.ItachiAuditReport
import com.example.core.MediaFocusAction
import com.example.core.NetworkMonitor
import com.example.core.OfflineCommandIntent
import com.example.core.OfflineCommandParser
import com.example.core.PermissionInspector
import com.example.core.PermissionStatusItem
import com.example.core.RoboticGuidePlanner
import com.example.core.RoboticGuideSession
import com.example.core.ContactMatch
import com.example.core.SafeDeviceInsights
import com.example.core.SearchCardEnricher
import com.example.core.SearchIntelCard
import com.example.core.SocialActivityLogEntry
import com.example.core.SocialAutomationHub
import com.example.core.SocialPlatform
import com.example.core.SocialPostDraft
import com.example.core.SoundFxEngine
import com.example.core.MetaLinkStatus
import com.example.core.StepCounterMonitor
import com.example.core.SystemController
import com.example.core.UltronRoutineId
import com.example.core.VenomCacheReport
import com.example.core.VenomMacroPreset
import com.example.core.VoiceEngine
import com.example.core.WeatherClient
import com.example.core.WeatherSnapshot
import com.example.data.AutonomyMode
import com.example.data.AutomationLog
import com.example.data.BackupArchiveManager
import com.example.data.CreatorVideo
import com.example.data.CreatorVideoStage
import com.example.data.DisciplineMode
import com.example.data.GreetingStyle
import com.example.data.MemoryCategory
import com.example.data.MemoryEntry
import com.example.data.MemoryRepository
import com.example.data.MemorySaveResult
import com.example.data.MousomiDatabase
import com.example.data.OrbitPreferences
import com.example.data.OrbitSettings
import com.example.data.ScheduledTaskEntity
import com.example.data.ScheduledTaskType
import com.example.data.ThemeSurfacePreset
import com.example.service.CapturedNotification
import com.example.service.FloatingOrbService
import com.example.service.FloatingOverlayEvent
import com.example.service.MousomiNotificationListener
import com.example.service.OrbitGuardService
import com.example.service.RoboticGuideOverlayService
import com.example.service.RoboticOverlayEvent
import com.example.ui.components.PendingAutomation
import com.example.ui.theme.CoreVisualMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "MousomiViewModel"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)
private val ACTION_TAG_REGEX = Regex("\\[ACTION:([A-Z0-9_]+)(?::([^\\]]+))?]")
private val MOOD_TAG_REGEX = Regex("\\[MOOD:([A-Z_]+)]")
private val HANDOFF_TAG_REGEX = Regex("\\[HANDOFF:(ITACHI|ULTRON|IRIS|MAYA|VENOM)(?::([^\\]]+))?]", RegexOption.IGNORE_CASE)
private val ANY_CONTROL_TAG_REGEX = Regex("\\[(?:ACTION|MOOD|HANDOFF):[^\\]]+]")

enum class MessageSender { USER, AI, SYSTEM }

enum class TaskState(val label: String) {
    QUEUED("QUEUED"),
    PLANNED("PLANNED"),
    WAITING_FOR_APPROVAL("WAITING APPROVAL"),
    RUNNING("RUNNING"),
    VERIFYING("VERIFYING"),
    SUCCEEDED("SUCCEEDED"),
    BLOCKED("BLOCKED"),
    FAILED("FAILED"),
    CANCELLED("CANCELLED")
}

data class TaskRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val module: String,
    val state: TaskState,
    val evidence: String = "",
    val updatedAt: String = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
)

data class CommsMessage(
    val id: String = UUID.randomUUID().toString(),
    val sender: MessageSender,
    val text: String,
    val modeName: String = "ITACHI",
    val timestamp: String = SimpleDateFormat("HH:mm", Locale.US).format(Date()),
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val searchCards: List<SearchIntelCard> = emptyList(),
    val guideSteps: List<GuideStep> = emptyList(),
    val attachedPreview: Bitmap? = null
)

sealed interface AiCoreState {
    data object Idle : AiCoreState
    data object Loading : AiCoreState
    data class Streaming(val text: String) : AiCoreState
    data class Success(val text: String) : AiCoreState
    data class Error(val message: String) : AiCoreState
}

data class OrbitUiState(
    val settings: OrbitSettings = OrbitSettings(),
    val agentMoods: Map<CoreVisualMode, AgentMoodState> = CoreVisualMode.entries.associateWith { AgentMoodState() },
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val weather: WeatherSnapshot = WeatherSnapshot(),
    val permissions: List<PermissionStatusItem> = emptyList(),
    val aiState: AiCoreState = AiCoreState.Idle,
    val messages: List<CommsMessage> = emptyList(),
    val tasks: List<TaskRecord> = emptyList(),
    val lastAiReply: String = "",
    val activeRoutingPath: String = "FAST PATH",
    val isTorchOn: Boolean = false,
    val isBoosted: Boolean = false,
    val isLiveModeActive: Boolean = false,
    val liveSecondsRemaining: Int = 600,
    val isFocusActive: Boolean = false,
    val focusSecondsRemaining: Int = 1500,
    val isScreenCaptureActive: Boolean = false,
    val pendingAutomation: PendingAutomation? = null,
    val pendingMemoryConflict: MemorySaveResult? = null,
    val roboticGuide: RoboticGuideSession = RoboticGuideSession(),
    val latestAuditReport: ItachiAuditReport? = null,
    val pendingCacheReport: VenomCacheReport? = null,
    val latestSearchCards: List<SearchIntelCard> = emptyList(),
    val isOnline: Boolean = true,
    val networkLabel: String = "ONLINE",
    val geminiKeyVerified: Boolean? = null,
    val pendingContactConsent: PendingContactConsent? = null,
    val shatterTriggerKey: Int = 0,
    val shatterBannerTitle: String = "ITACHI ACTIVATED",
    val shatterBannerSubtitle: String = "UNIFIED SYSTEM ONLINE",
    val boostHistory: List<BoostCycleResult> = emptyList(),
    val statusNotice: String? = null,
    val deviceInsights: SafeDeviceInsights = SafeDeviceInsights(),
    val installedApps: List<InstalledAppEntry> = emptyList(),
    val isDndOn: Boolean = false,
    val ringerModeLabel: String = "RING",
    val mediaVolumePercent: Int = 50,
    val brightnessPercent: Int = 50,
    val isWakeChimeActive: Boolean = false,
    val isCorePaused: Boolean = false,
    val replayBootNonce: Int = 0,
    val openDiagnosticsNonce: Int = 0
) {
    val activeMoodState: AgentMoodState
        get() = agentMoods[settings.visualMode] ?: AgentMoodState()

    val activeEmotion: AgentEmotion
        get() = activeMoodState.emotion
}

class OrbitViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = OrbitPreferences(application)
    private val db = MousomiDatabase.getInstance(application)
    val memoryRepository = MemoryRepository(
        db.memoryDao(),
        db.automationLogDao(),
        db.creatorVideoDao(),
        db.scheduledTaskDao()
    )
    val permissionInspector = PermissionInspector(application)
    val soundEngine = SoundFxEngine(application)
    val systemController = SystemController(application)
    private val appLauncher = AppLauncherEngine(application)
    val insightsCollector = DeviceInsightsCollector(application, appLauncher)
    private val stepMonitor = StepCounterMonitor(application)
    private var latestSteps: Int? = null
    private val triggerMonitor = DeviceTriggerMonitor(application) { event -> handleDeviceTrigger(event) }
    private val geminiDirectClient = GeminiDirectClient(application)
    val apiHubService = ApiHubService(application)
    private val weatherClient = WeatherClient(application)
    private val networkMonitor = NetworkMonitor(application)
    private var hasMigratedLegacyGeminiToVault = false
    private var lastReportedOnline: Boolean? = null
    val voiceEngine = VoiceEngine(
        context = application,
        onFinalTranscript = { transcript -> handleVoiceTranscript(transcript) },
        onErrorMessage = { message ->
            soundEngine.play(HudSound.ERROR_BUZZ)
            DiagnosticLogBuffer.recordWarn("VoiceEngine", message)
            showNotice(message)
        },
        soundEngine = soundEngine
    )

    val allMemories: StateFlow<List<MemoryEntry>> = memoryRepository.allMemories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val automationLogs: StateFlow<List<AutomationLog>> = memoryRepository.automationLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val creatorVideos: StateFlow<List<CreatorVideo>> = memoryRepository.creatorVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scheduledTasks: StateFlow<List<ScheduledTaskEntity>> = memoryRepository.scheduledTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val diagnosticEvents: StateFlow<List<DiagnosticEvent>> = DiagnosticLogBuffer.events

    val notifications: StateFlow<List<CapturedNotification>> = MousomiNotificationListener.notifications
    val floatingOrbActive: StateFlow<Boolean> = FloatingOrbService.isActive
    val backgroundWakeActive: StateFlow<Boolean> = OrbitGuardService.isWakeListening

    private val _uiState = MutableStateFlow(OrbitUiState())
    val uiState: StateFlow<OrbitUiState> = _uiState.asStateFlow()

    val isListening: StateFlow<Boolean> = voiceEngine.isListening
    val isSpeaking: StateFlow<Boolean> = voiceEngine.isSpeaking
    val partialTranscript: StateFlow<String> = voiceEngine.partialTranscript
    val audioLevel: StateFlow<Float> = voiceEngine.audioLevel
    val activeVoiceBackend: StateFlow<String> = voiceEngine.activeVoiceBackend

    val hubProviders: StateFlow<List<ApiProviderPublicConfig>> = apiHubService.providers
    val hubSummary: StateFlow<ApiHubSummary> = apiHubService.summary
    val hubTestingAll: StateFlow<Boolean> = apiHubService.isTestingAll
    val metaLinkStatus: StateFlow<MetaLinkStatus> = apiHubService.metaLinkStatus
    val socialDrafts: StateFlow<List<SocialPostDraft>> = apiHubService.drafts
    val socialActivityLogs: StateFlow<List<SocialActivityLogEntry>> = apiHubService.activityLogs

    private val _pickedSocialImageUri = MutableStateFlow("")
    val pickedSocialImageUri: StateFlow<String> = _pickedSocialImageUri.asStateFlow()
    private val _socialPayloadPreview = MutableStateFlow<String?>(null)
    val socialPayloadPreview: StateFlow<String?> = _socialPayloadPreview.asStateFlow()
    private val _isPublishingSocial = MutableStateFlow(false)
    val isPublishingSocial: StateFlow<Boolean> = _isPublishingSocial.asStateFlow()

    private val chatHistory = mutableListOf<Content>()
    private val plainHistory = mutableListOf<Pair<String, String>>()
    private var activeAiJob: Job? = null
    private var liveTimerJob: Job? = null
    private var focusTimerJob: Job? = null
    private var latestApprovedMemories: List<MemoryEntry> = emptyList()

    private fun buildSystemInstructionFor(mode: CoreVisualMode): Content {
        return content(role = "system") { text(buildSystemInstructionText(mode)) }
    }

    private fun buildSystemInstructionText(mode: CoreVisualMode): String {
        val s = _uiState.value.settings
        val t = _uiState.value.telemetry
        val moodState = _uiState.value.agentMoods[mode] ?: AgentMoodState()
        val memorySnippet = latestApprovedMemories.take(12).joinToString("\n") {
            "- [${it.agentTag} | ${it.category}] ${it.title}: ${it.content}"
        }.ifBlank { "No saved memories yet." }

        val w = _uiState.value.weather
        val weatherSnippet = if (w.isLoaded) {
            "${w.locationLabel}: ${w.tempC}°C (${w.conditionEn} / ${w.conditionBn}), feels ${w.feelsLikeC}°C, humidity ${w.humidityPercent}%, wind ${w.windKmh} km/h, high ${w.highC}°C / low ${w.lowC}°C"
        } else {
            "Live weather waiting to sync (user can ask to refresh weather)."
        }

        return AgentPrompts.buildFullSystemPrompt(
            mode = mode,
            emotion = moodState.emotion,
            mayaRequiresApology = moodState.requiresApology,
            callSign = s.callSign,
            voiceLocaleTag = s.voiceLocaleTag,
            autonomyLabel = s.autonomyMode.label,
            disciplineLabel = s.disciplineMode.label,
            quietMode = s.quietModeEnabled,
            dryRunEnabled = s.dryRunEnabled,
            backgroundWake = s.backgroundWakeEnabled,
            uploadCadenceDays = s.uploadCadenceDays,
            ramPercent = t.ramPercent,
            batteryPercent = t.batteryPercent,
            batteryTempC = t.batteryTempC,
            storagePercent = t.storagePercent,
            networkLabel = t.networkLabel,
            torchOn = _uiState.value.isTorchOn,
            floatingOrbOn = floatingOrbActive.value,
            waAlertCount = notifications.value.count { it.isWhatsApp },
            weatherSnippet = weatherSnippet,
            memorySnippet = memorySnippet,
            apiHubAvailability = apiHubService.buildAgentAvailabilitySummary()
        )
    }

    private fun localizedSpeech(en: String, bn: String, hi: String = en): String {
        val tag = _uiState.value.settings.voiceLocaleTag.lowercase()
        return when {
            tag.startsWith("bn") -> bn
            tag.startsWith("hi") -> hi
            else -> en
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel, mode: CoreVisualMode): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = buildSystemInstructionFor(mode)
        )

    // Lazy models keyed cleanly per mode so failover stays exact
    private fun primaryModelFor(mode: CoreVisualMode) =
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW, mode)

    private fun fallbackModelFor(mode: CoreVisualMode) =
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, mode)

    init {
        DiagnosticLogBuffer.installUncaughtHandler(application)
        DiagnosticLogBuffer.recordInfo("Core", "OrbitViewModel initialized")
        stepMonitor.start { steps -> latestSteps = steps }
        refreshDeviceInsights()
        viewModelScope.launch {
            preferences.settingsFlow.collect { settings ->
                soundEngine.soundEnabled = settings.soundEnabled
                soundEngine.volume = settings.soundVolume
                voiceEngine.setUserGeminiApiKey(settings.geminiApiKey)
                voiceEngine.setUserElevenLabsApiKey(settings.elevenLabsApiKey)
                voiceEngine.setStrictCloudVoiceOnly(settings.strictCloudVoiceOnly)
                voiceEngine.configurePlaybackPreferences(
                    chimeBeforeTts = settings.playChimeBeforeTts,
                    interruptOnNewCommand = settings.ttsInterruptOnNewCommand,
                    speechRate = settings.ttsSpeechRate,
                    speechPitch = settings.ttsSpeechPitch,
                    audioFocusPolicy = AudioFocusPolicy(
                        onIncomingCall = if (settings.callFocusStopAndRelease) CallFocusAction.STOP_AND_RELEASE else CallFocusAction.PAUSE,
                        onMediaPlayback = if (settings.mediaFocusPause) MediaFocusAction.PAUSE else MediaFocusAction.DUCK
                    )
                )
                triggerMonitor.updateRegistration(
                    charger = settings.chargerTriggerEnabled,
                    bluetooth = settings.bluetoothTriggerEnabled,
                    shake = settings.shakeTriggerEnabled
                )
                _uiState.update { state ->
                    // Blank-First contract: do not inject pre-session greeting text on cold idle
                    state.copy(settings = settings)
                }
                if (!hasMigratedLegacyGeminiToVault && settings.geminiApiKey.isNotBlank()) {
                    hasMigratedLegacyGeminiToVault = true
                    val existingGemini = apiHubService.providers.value.firstOrNull { it.id == ApiProviderId.GEMINI }
                    if (existingGemini != null && !existingGemini.hasPrimaryKey) {
                        apiHubService.syncGeminiFromLegacySettings(settings.geminiApiKey)
                    }
                }
                scheduleActivationPrewarmIfNeeded(settings)
            }
        }
        viewModelScope.launch {
            memoryRepository.approvedMemories.collect { list ->
                latestApprovedMemories = list
            }
        }
        viewModelScope.launch {
            FloatingOrbService.events.collect { event ->
                when (event) {
                    is FloatingOverlayEvent.SwitchAgent -> {
                        val target = CoreVisualMode.entries.firstOrNull { it.name == event.modeName.uppercase() }
                        if (target != null && target != _uiState.value.settings.visualMode) {
                            setVisualMode(target, triggerShatter = false, speakActivation = true)
                        }
                    }
                    FloatingOverlayEvent.CycleEmotion -> {
                        val entries = AgentEmotion.entries
                        val current = _uiState.value.activeEmotion
                        val next = entries[(entries.indexOf(current) + 1) % entries.size]
                        setAgentEmotion(next, manual = true)
                    }
                    FloatingOverlayEvent.PacifyMaya -> {
                        pacifyMaya()
                    }
                }
            }
        }
        viewModelScope.launch {
            RoboticGuideOverlayService.events.collect { event ->
                when (event) {
                    RoboticOverlayEvent.NextStep -> stepRoboticGuide(1)
                    RoboticOverlayEvent.PrevStep -> stepRoboticGuide(-1)
                    RoboticOverlayEvent.ReplayVoice -> speakActiveRoboticStep()
                    RoboticOverlayEvent.DismissGuide -> dismissRoboticGuide()
                }
            }
        }
        viewModelScope.launch {
            refreshWeather()
        }
        networkMonitor.start()
        voiceEngine.configureBargeIn(enabled = true) {
            if (_uiState.value.isLiveModeActive) {
                startVoiceInput()
            }
        }
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                val label = networkMonitor.connectionLabel.value
                val prev = lastReportedOnline
                lastReportedOnline = online
                _uiState.update { state ->
                    state.copy(
                        isOnline = online,
                        networkLabel = label,
                        telemetry = state.telemetry.copy(networkLabel = if (online) label else "OFFLINE")
                    )
                }
                if (prev != null && prev != online) {
                    if (!online) {
                        soundEngine.play(HudSound.ERROR_BUZZ, haptic = true)
                        showNotice("Internet disconnected — live AI & cloud voice paused.")
                    } else {
                        soundEngine.play(HudSound.BOOST_READY, haptic = true)
                        showNotice("Internet reconnected ($label).")
                    }
                }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                val tel = systemController.readTelemetry()
                val perms = permissionInspector.inspectAll(
                    guardServiceActive = _uiState.value.settings.guardEnabled,
                    screenShareActive = _uiState.value.isScreenCaptureActive
                )
                val dnd = systemController.isDoNotDisturbActive()
                val ringer = systemController.getRingerModeLabel()
                val vol = systemController.getMediaVolumePercent()
                val brt = systemController.getCurrentBrightnessPercent()
                _uiState.update {
                    it.copy(
                        telemetry = tel,
                        permissions = perms,
                        isDndOn = dnd,
                        ringerModeLabel = ringer,
                        mediaVolumePercent = vol,
                        brightnessPercent = brt
                    )
                }
                delay(3000L)
            }
        }
    }

    fun refreshPermissions() {
        val perms = permissionInspector.inspectAll(
            guardServiceActive = _uiState.value.settings.guardEnabled,
            screenShareActive = _uiState.value.isScreenCaptureActive
        )
        _uiState.update { it.copy(permissions = perms) }
    }

    fun refreshWeather(cityQuery: String? = null, speakSummary: Boolean = false) {
        viewModelScope.launch {
            weatherClient.fetchLiveWeather(cityQuery).onSuccess { snapshot ->
                _uiState.update { it.copy(weather = snapshot) }
                if (speakSummary) {
                    val text = localizedSpeech(
                        en = "Sir, ${snapshot.locationLabel} is currently ${snapshot.tempC}°C with ${snapshot.conditionEn}, humidity ${snapshot.humidityPercent}%, wind ${snapshot.windKmh} km/h.",
                        bn = "স্যার, ${snapshot.locationLabel}-এর তাপমাত্রা ${snapshot.tempC}°C, ${snapshot.conditionBn}। বাতাস ${snapshot.windKmh} কিলোমিটার/ঘণ্টা এবং আর্দ্রতা ${snapshot.humidityPercent}%।",
                        hi = "सर, ${snapshot.locationLabel} में अभी तापमान ${snapshot.tempC} डिग्री सेल्सियस है, नमी ${snapshot.humidityPercent}% और हवा ${snapshot.windKmh} किलोमीटर प्रति घंटा है।"
                    )
                    _uiState.update { it.copy(lastAiReply = text) }
                    if (_uiState.value.settings.autoSpeakTts && !_uiState.value.settings.quietModeEnabled) {
                        val s = _uiState.value.settings
                        voiceEngine.speak(text, s.visualMode, s.voiceLocaleTag, s.elevenLabsPreferred)
                    }
                }
            }.onFailure {
                if (speakSummary) showNotice("Could not sync live weather right now.")
            }
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        mode: CoreVisualMode,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModelFor(mode)) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Transient primary AI failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModelFor(mode)) }
    }

    private var activationPrewarmTriggered = false
    private var startupCoreAnnounced = false

    private fun scheduleActivationPrewarmIfNeeded(settings: OrbitSettings) {
        if (activationPrewarmTriggered) return
        activationPrewarmTriggered = true
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            delay(2500L)
            voiceEngine.prewarmActivationClips(settings.voiceLocaleTag)
        }
    }

    fun announceStartupCoreReady() {
        if (startupCoreAnnounced) return
        startupCoreAnnounced = true
        val s = _uiState.value.settings
        val mode = s.visualMode
        val emotion = _uiState.value.agentMoods[mode]?.emotion ?: AgentEmotion.CALM
        val phrase = mode.activatedPhraseFor(s.voiceLocaleTag)
        soundEngine.play(HudSound.readyForMode(mode), haptic = true, volumeScale = 0.90f)
        if (!s.hasVoiceApiKey) {
            _uiState.update {
                it.copy(
                    lastAiReply = phrase,
                    statusNotice = "${mode.displayName} core ready — add Gemini or ElevenLabs API key in Access Center to speak on activation."
                )
            }
            return
        }
        if (!s.autoSpeakTts || s.quietModeEnabled || isInsideSleepWindow(s)) return
        _uiState.update { it.copy(lastAiReply = phrase) }
        voiceEngine.speak(
            text = phrase,
            mode = mode,
            preferredLocaleTag = s.voiceLocaleTag,
            preferElevenLabs = s.elevenLabsPreferred,
            initialDelayMs = 80L,
            emotion = emotion,
            skipPreChime = true,
            cacheKey = voiceEngine.activationCacheKey(mode, s.voiceLocaleTag, emotion)
        )
    }

    private fun handleVoiceTranscript(transcript: String) {
        val detectedMode = CoreVisualMode.detectFromTranscript(transcript)
        if (detectedMode != null && CoreVisualMode.isPureActivationCommand(transcript)) {
            setVisualMode(detectedMode, triggerShatter = true, speakActivation = true)
            return
        }
        if (detectedMode != null && detectedMode != _uiState.value.settings.visualMode) {
            setVisualMode(detectedMode, triggerShatter = true, speakActivation = false)
        }
        sendCommand(transcript, fromVoice = true)
    }

    fun handleExternalWake(modeName: String?, commandText: String?) {
        val parsed = modeName?.let { runCatching { CoreVisualMode.valueOf(it) }.getOrNull() }
            ?: CoreVisualMode.detectFromTranscript(commandText.orEmpty())
            ?: _uiState.value.settings.visualMode

        setVisualMode(parsed, triggerShatter = true, speakActivation = true)
        val greeting = parsed.activatedPhraseFor(_uiState.value.settings.voiceLocaleTag)
        _uiState.update { it.copy(lastAiReply = greeting) }

        val words = commandText.orEmpty().trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size > 4) {
            viewModelScope.launch {
                delay(1800L)
                sendCommand(commandText.orEmpty(), fromVoice = true)
            }
        }
    }

    private fun classifyRoutingPath(text: String): String {
        val lower = text.lowercase()
        val deepSignals = listOf("script", "plan", "analyze", "বিশ্লেষণ", "লিখে", "explain", "summary", "ব্যাখ্যা", "compare", "caption", "ক্যাপশন", "seo", "youtube")
        return if (text.length > 52 || deepSignals.any { it in lower }) "DEEP PATH" else "FAST PATH"
    }

    private fun syncFloatingOverlay() {
        if (!floatingOrbActive.value) return
        val mode = _uiState.value.settings.visualMode
        val moodState = _uiState.value.agentMoods[mode] ?: AgentMoodState()
        FloatingOrbService.start(
            context = getApplication(),
            modeName = mode.displayName,
            emotionName = moodState.emotion.name,
            requiresApology = moodState.requiresApology
        )
    }

    fun setAgentEmotion(emotion: AgentEmotion?, manual: Boolean = true) {
        val mode = _uiState.value.settings.visualMode
        val targetEmotion = emotion ?: AgentEmotion.CALM
        val needsApology = mode == CoreVisualMode.MAYA &&
            (targetEmotion == AgentEmotion.ABHIMAN || targetEmotion == AgentEmotion.ANGRY)

        _uiState.update { state ->
            val current = state.agentMoods[mode] ?: AgentMoodState()
            val updated = current.copy(
                emotion = targetEmotion,
                isManualLock = emotion != null && manual,
                requiresApology = needsApology,
                pendingCasualCommand = if (needsApology) current.pendingCasualCommand else null,
                hurtCount = if (needsApology) (current.hurtCount + 1).coerceAtLeast(1) else 0
            )
            state.copy(agentMoods = state.agentMoods + (mode to updated))
        }
        when {
            mode == CoreVisualMode.MAYA && needsApology -> {
                soundEngine.play(HudSound.MAYA_POUT, haptic = true)
                showNotice("MAYA is in ${targetEmotion.labelEn} mood — say sorry for casual requests (urgent tasks still run immediately).")
            }
            emotion == null -> {
                soundEngine.play(HudSound.UI_TICK)
                showNotice("${mode.displayName} mood returned to AUTO tone sensing.")
            }
            targetEmotion == AgentEmotion.HAPPY -> {
                soundEngine.play(HudSound.MAYA_FORGIVE)
                showNotice("${mode.displayName} mood: ${targetEmotion.labelEn}.")
            }
            else -> {
                soundEngine.play(HudSound.UI_TICK, haptic = true)
                showNotice("${mode.displayName} mood: ${targetEmotion.labelEn}.")
            }
        }
        syncFloatingOverlay()
    }

    fun pacifyMaya(apologyText: String? = null) {
        val mayaState = _uiState.value.agentMoods[CoreVisualMode.MAYA] ?: AgentMoodState()
        val resumedTask = mayaState.pendingCasualCommand
        val forgivenessLine = EmotionAnalyzer.mayaForgivenessReply(
            userText = apologyText ?: _uiState.value.lastAiReply,
            resumedTask = resumedTask
        )

        _uiState.update { state ->
            val cleared = AgentMoodState(
                emotion = AgentEmotion.HAPPY,
                isManualLock = false,
                hurtCount = 0,
                pendingCasualCommand = null,
                requiresApology = false
            )
            val newMessages = if (apologyText != null) {
                state.messages +
                    CommsMessage(sender = MessageSender.USER, text = apologyText, modeName = CoreVisualMode.MAYA.displayName) +
                    CommsMessage(sender = MessageSender.AI, text = forgivenessLine, modeName = CoreVisualMode.MAYA.displayName)
            } else {
                state.messages +
                    CommsMessage(sender = MessageSender.AI, text = forgivenessLine, modeName = CoreVisualMode.MAYA.displayName)
            }
            state.copy(
                settings = state.settings.copy(visualMode = CoreVisualMode.MAYA),
                agentMoods = state.agentMoods + (CoreVisualMode.MAYA to cleared),
                lastAiReply = forgivenessLine,
                aiState = AiCoreState.Success(forgivenessLine),
                messages = newMessages,
                statusNotice = if (resumedTask != null) "MAYA forgave you — resuming held task!" else "MAYA forgave you!"
            )
        }
        soundEngine.play(HudSound.MAYA_FORGIVE, haptic = true)
        syncFloatingOverlay()

        val s = _uiState.value.settings
        if (s.autoSpeakTts && !s.quietModeEnabled) {
            voiceEngine.speak(
                text = forgivenessLine,
                mode = CoreVisualMode.MAYA,
                preferredLocaleTag = s.voiceLocaleTag,
                preferElevenLabs = s.elevenLabsPreferred,
                emotion = AgentEmotion.HAPPY
            )
        }
        if (!resumedTask.isNullOrBlank()) {
            viewModelScope.launch {
                delay(2400L)
                sendCommand(resumedTask, fromVoice = false, bypassAbhimanGate = true)
            }
        }
    }

    fun sendCommand(
        rawInput: String,
        fromVoice: Boolean = false,
        bypassAbhimanGate: Boolean = false,
        allowAutoHandoff: Boolean = true
    ) {
        val text = rawInput.trim()
        if (text.isEmpty()) return

        val mode = _uiState.value.settings.visualMode
        val isUrgent = EmotionAnalyzer.isUrgentOrSafetyCommand(text)
        val isApology = EmotionAnalyzer.isApologyOrPacify(text)
        val initialMoodState = _uiState.value.agentMoods[mode] ?: AgentMoodState()

        // 0. Strict Specialist Delegation Gate: if another agent owns this job, announce & auto-switch!
        if (allowAutoHandoff && !isApology) {
            val handoff = AgentSpecialistRouter.evaluateTaskOwner(mode, text)
            if (handoff != null) {
                executeAutoHandoff(
                    handoff = handoff,
                    originalCommand = text,
                    fromVoice = fromVoice,
                    includeUserBubble = true,
                    customAnnouncement = null
                )
                return
            }
        }

        // 1. Apology reconciliation for MAYA when hurt/angry/sad
        if (mode == CoreVisualMode.MAYA && isApology &&
            (initialMoodState.emotion == AgentEmotion.ABHIMAN ||
                initialMoodState.emotion == AgentEmotion.ANGRY ||
                initialMoodState.emotion == AgentEmotion.SAD ||
                initialMoodState.requiresApology)
        ) {
            pacifyMaya(apologyText = text)
            return
        }

        // 2. Automatic tone/sentiment detection (unless user manually locked an emotion)
        if (!initialMoodState.isManualLock) {
            val detectedEmotion = EmotionAnalyzer.detectUserMoodTrigger(text, mode)
            if (detectedEmotion != null) {
                val updatedHurtCount = when (detectedEmotion) {
                    AgentEmotion.ABHIMAN, AgentEmotion.ANGRY -> initialMoodState.hurtCount + 1
                    AgentEmotion.HAPPY -> 0
                    else -> initialMoodState.hurtCount
                }
                val newMood = initialMoodState.copy(
                    emotion = detectedEmotion,
                    hurtCount = updatedHurtCount,
                    requiresApology = mode == CoreVisualMode.MAYA &&
                        (detectedEmotion == AgentEmotion.ABHIMAN || detectedEmotion == AgentEmotion.ANGRY)
                )
                _uiState.update { it.copy(agentMoods = it.agentMoods + (mode to newMood)) }
                syncFloatingOverlay()
            }
        }

        val activeMoodNow = _uiState.value.agentMoods[mode] ?: AgentMoodState()

        // 3. MAYA's Abhiman casual gate (ALWAYS bypassed immediately on urgent/safety commands)
        if (!bypassAbhimanGate &&
            mode == CoreVisualMode.MAYA &&
            (activeMoodNow.emotion == AgentEmotion.ABHIMAN || activeMoodNow.emotion == AgentEmotion.ANGRY) &&
            !isUrgent
        ) {
            val refusalText = EmotionAnalyzer.mayaAbhimanRefusalReply(
                userText = text,
                heldTask = text,
                hurtCount = activeMoodNow.hurtCount.coerceAtLeast(1)
            )
            val heldState = activeMoodNow.copy(
                pendingCasualCommand = text,
                requiresApology = true,
                hurtCount = activeMoodNow.hurtCount.coerceAtLeast(1)
            )
            soundEngine.play(HudSound.MAYA_POUT, haptic = true)
            _uiState.update { state ->
                state.copy(
                    agentMoods = state.agentMoods + (CoreVisualMode.MAYA to heldState),
                    aiState = AiCoreState.Success(refusalText),
                    lastAiReply = refusalText,
                    messages = state.messages +
                        CommsMessage(sender = MessageSender.USER, text = text, modeName = mode.displayName) +
                        CommsMessage(sender = MessageSender.AI, text = refusalText, modeName = mode.displayName),
                    statusNotice = "MAYA wants an apology first (urgent tasks always run immediately)."
                )
            }
            syncFloatingOverlay()
            val s = _uiState.value.settings
            if (s.autoSpeakTts && !s.quietModeEnabled) {
                voiceEngine.speak(
                    text = refusalText,
                    mode = CoreVisualMode.MAYA,
                    preferredLocaleTag = s.voiceLocaleTag,
                    preferElevenLabs = s.elevenLabsPreferred,
                    emotion = activeMoodNow.emotion
                )
            }
            return
        }

        // 4. Deterministic Local / Offline Command Parser (App launching, Torch, Status, Alarms, SMS, Diagnostics)
        val localIntent = OfflineCommandParser.parse(text)
        if (localIntent != null && handleOfflineCommand(localIntent, text, mode)) {
            return
        }

        val routePath = classifyRoutingPath(text)
        soundEngine.play(HudSound.AI_TRANSMIT)
        val userMsg = CommsMessage(sender = MessageSender.USER, text = text, modeName = mode.displayName)
        val streamingMsgId = UUID.randomUUID().toString()
        val placeholderMsg = CommsMessage(
            id = streamingMsgId,
            sender = MessageSender.AI,
            text = "",
            modeName = mode.displayName,
            isStreaming = true
        )

        _uiState.update {
            it.copy(
                aiState = AiCoreState.Loading,
                activeRoutingPath = routePath,
                messages = it.messages + userMsg + placeholderMsg,
                statusNotice = if (isUrgent && mode == CoreVisualMode.MAYA && activeMoodNow.requiresApology) {
                    "Urgent priority bypassed MAYA's mood gate immediately."
                } else null
            )
        }

        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            try {
                val lowerCmd = text.lowercase()

                // AI Agent Hub Integration Hook: verify enabled APIs & handle Hub-backed tools
                val hubShortCircuitReply: Pair<String, List<SearchIntelCard>>? = handleAgentHubTaskHook(text, lowerCmd)
                if (hubShortCircuitReply != null) {
                    val (replyText, hubCards) = hubShortCircuitReply
                    soundEngine.play(HudSound.AI_COMPLETE)
                    _uiState.update { state ->
                        state.copy(
                            activeRoutingPath = "DATA & API HUB",
                            aiState = AiCoreState.Success(replyText),
                            lastAiReply = replyText,
                            latestSearchCards = if (hubCards.isNotEmpty()) hubCards else state.latestSearchCards,
                            messages = state.messages.map { m ->
                                if (m.id == streamingMsgId) {
                                    m.copy(text = replyText, isStreaming = false, searchCards = hubCards)
                                } else m
                            }
                        )
                    }
                    if (_uiState.value.settings.autoSpeakTts && !_uiState.value.settings.quietModeEnabled) {
                        voiceEngine.speak(
                            text = replyText,
                            mode = mode,
                            preferredLocaleTag = _uiState.value.settings.voiceLocaleTag,
                            preferElevenLabs = _uiState.value.settings.elevenLabsPreferred,
                            emotion = _uiState.value.agentMoods[mode]?.emotion ?: AgentEmotion.CALM
                        )
                    }
                    return@launch
                }

                val geminiEnabledInHub = apiHubService.isProviderEnabledAndConfigured(ApiProviderId.GEMINI)
                val geminiVaultCfg = apiHubService.providers.value.firstOrNull { it.id == ApiProviderId.GEMINI }
                val legacyKey = _uiState.value.settings.geminiApiKey.trim()
                val userKey = when {
                    geminiEnabledInHub -> apiHubService.requireActiveKey(ApiProviderId.GEMINI).getOrNull().orEmpty()
                    geminiVaultCfg?.hasPrimaryKey == true && !geminiVaultCfg.enabled -> "" // Respect Hub disable toggle
                    else -> legacyKey
                }
                var fullRaw = ""
                var usedLabel = routePath
                var groundedLinks = emptyList<GroundedChunkLink>()

                // Deep Web Research Mode boost (GitHub-style structured brief + verified source points)
                val isDeepResearch = listOf("research", "রিসার্চ", "github", "website", "ওয়েবসাইট", "ওয়েবসাইট", "deep search", "সার্চ করে")
                    .any { it in lowerCmd }
                val effectivePrompt = if (isDeepResearch) {
                    """
                    $text
                    
                    [Research Format: Present a clean GitHub-README-style brief with:
                    ## Overview
                    ## Key Highlights (bullet points)
                    ## Practical Next Steps
                    Include real verified links when available, keep it honest and easy to explain aloud.]
                    """.trimIndent()
                } else {
                    text
                }

                // Fast Real-Time Direct Gemini API + Google Search Grounding when active
                if (userKey.isNotBlank()) {
                    val directResult = geminiDirectClient.generateWithGoogleSearch(
                        apiKey = userKey,
                        systemInstruction = buildSystemInstructionText(mode),
                        historyPairs = plainHistory.toList(),
                        userPrompt = effectivePrompt
                    )
                    if (directResult != null && directResult.text.isNotBlank()) {
                        fullRaw = directResult.text
                        groundedLinks = directResult.sourceLinks
                        usedLabel = if (directResult.groundedWithGoogle) {
                            "LIVE GOOGLE • ${directResult.modelUsed}"
                        } else {
                            "FAST API • ${directResult.modelUsed}"
                        }
                        val partialClean = ANY_CONTROL_TAG_REGEX.replace(fullRaw, "").trim()
                        _uiState.update { state ->
                            state.copy(
                                activeRoutingPath = usedLabel,
                                aiState = AiCoreState.Streaming(partialClean),
                                lastAiReply = partialClean.ifBlank { state.lastAiReply },
                                messages = state.messages.map { m ->
                                    if (m.id == streamingMsgId) m.copy(text = partialClean, isStreaming = true) else m
                                }
                            )
                        }
                    }
                }

                // If Gemini key is off/unavailable and OpenAI/OpenRouter is enabled in Hub, route via Hub
                if (fullRaw.isBlank() && apiHubService.isProviderEnabledAndConfigured(ApiProviderId.OPENAI_COMPAT)) {
                    val openAiRes = apiHubService.executeOpenAiCompatChat(
                        systemPrompt = buildSystemInstructionText(mode),
                        history = plainHistory.toList(),
                        userPrompt = effectivePrompt
                    )
                    openAiRes.onSuccess { reply ->
                        fullRaw = reply
                        usedLabel = "HUB • OPENAI/OPENROUTER"
                    }
                }

                // Fallback or default zero-key path: Firebase AI Logic
                if (fullRaw.isBlank()) {
                    val historySnapshot = chatHistory.toList()
                    fullRaw = runWithFallback(mode) { model ->
                        val chat = model.startChat(history = historySnapshot)
                        val buffer = StringBuilder()
                        chat.sendMessageStream(text).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) {
                                buffer.append(delta)
                                val partialClean = ANY_CONTROL_TAG_REGEX.replace(buffer.toString(), "").trim()
                                _uiState.update { state ->
                                    state.copy(
                                        aiState = AiCoreState.Streaming(partialClean),
                                        lastAiReply = partialClean.ifBlank { state.lastAiReply },
                                        messages = state.messages.map { m ->
                                            if (m.id == streamingMsgId) m.copy(text = partialClean, isStreaming = true) else m
                                        }
                                    )
                                }
                            }
                        }
                        buffer.toString()
                    }
                }

                val match = ACTION_TAG_REGEX.find(fullRaw)
                val handoffMatch = if (allowAutoHandoff) HANDOFF_TAG_REGEX.find(fullRaw) else null
                val moodTag = MOOD_TAG_REGEX.find(fullRaw)?.groupValues?.getOrNull(1)
                val aiEmotionShift = AgentEmotion.fromNameOrNull(moodTag)
                val latestMood = _uiState.value.agentMoods[mode] ?: AgentMoodState()
                if (aiEmotionShift != null && !latestMood.isManualLock) {
                    val shiftedState = latestMood.copy(
                        emotion = aiEmotionShift,
                        requiresApology = mode == CoreVisualMode.MAYA &&
                            (aiEmotionShift == AgentEmotion.ABHIMAN || aiEmotionShift == AgentEmotion.ANGRY)
                    )
                    _uiState.update { it.copy(agentMoods = it.agentMoods + (mode to shiftedState)) }
                    syncFloatingOverlay()
                }

                val effectiveEmotion = _uiState.value.agentMoods[mode]?.emotion ?: AgentEmotion.CALM
                val cleanReply = ANY_CONTROL_TAG_REGEX.replace(fullRaw, "").trim()

                if (cleanReply.isNotBlank()) {
                    chatHistory.add(content("user") { text(text) })
                    chatHistory.add(content("model") { text(cleanReply) })
                    while (chatHistory.size > 20) chatHistory.removeAt(0)
                    plainHistory.add("user" to text)
                    plainHistory.add("model" to cleanReply)
                    while (plainHistory.size > 20) plainHistory.removeAt(0)

                    soundEngine.play(HudSound.AI_COMPLETE)
                    _uiState.update { state ->
                        state.copy(
                            activeRoutingPath = usedLabel,
                            aiState = AiCoreState.Success(cleanReply),
                            lastAiReply = cleanReply,
                            messages = state.messages.map { m ->
                                if (m.id == streamingMsgId) m.copy(text = cleanReply, isStreaming = false) else m
                            }
                        )
                    }

                    // Enrich info / Google Search queries with image-backed Visual Intel Cards (skip if handing off)
                    val targetHandoffMode = handoffMatch?.groupValues?.getOrNull(1)?.uppercase()
                        ?.let { name -> CoreVisualMode.entries.firstOrNull { it.name == name } }
                        ?.takeIf { it != mode }
                    val isHandingOff = targetHandoffMode != null
                    val shouldBuildCards = !isHandingOff && (
                        groundedLinks.isNotEmpty() ||
                            (mode == CoreVisualMode.IRIS && SearchCardEnricher.looksLikeInfoSearchQuery(text)) ||
                            SearchCardEnricher.looksLikeInfoSearchQuery(text)
                        )
                    if (shouldBuildCards) {
                        viewModelScope.launch {
                            val cards = SearchCardEnricher.buildIntelCards(text, cleanReply, groundedLinks)
                            if (cards.isNotEmpty()) {
                                soundEngine.play(HudSound.IRIS_LOCK)
                                _uiState.update { st ->
                                    st.copy(
                                        latestSearchCards = cards,
                                        messages = st.messages.map { m ->
                                            if (m.id == streamingMsgId) m.copy(searchCards = cards) else m
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (!isHandingOff && _uiState.value.settings.autoSpeakTts && !_uiState.value.settings.quietModeEnabled) {
                        val resumeListeningAfter = _uiState.value.isLiveModeActive
                        voiceEngine.speak(
                            text = cleanReply,
                            mode = mode,
                            preferredLocaleTag = _uiState.value.settings.voiceLocaleTag,
                            preferElevenLabs = _uiState.value.settings.elevenLabsPreferred,
                            emotion = effectiveEmotion,
                            onFinished = {
                                if (resumeListeningAfter && _uiState.value.isLiveModeActive) {
                                    startVoiceInput()
                                }
                            }
                        )
                    } else if (!isHandingOff && _uiState.value.settings.quietModeEnabled) {
                        showNotice("Quiet/Recording Mode active — voice readout muted.")
                    }
                } else {
                    val emptyMsg = "Core returned an empty transmission."
                    soundEngine.play(HudSound.ERROR_BUZZ)
                    _uiState.update { state ->
                        state.copy(
                            aiState = AiCoreState.Error(emptyMsg),
                            messages = state.messages.map { m ->
                                if (m.id == streamingMsgId) m.copy(text = emptyMsg, isStreaming = false, isError = true) else m
                            }
                        )
                    }
                }

                // Runtime LLM-driven handoff: if the active agent itself decided another specialist owns it
                if (handoffMatch != null) {
                    val targetName = handoffMatch.groupValues[1].uppercase()
                    val targetMode = CoreVisualMode.entries.firstOrNull { it.name == targetName }
                    val reason = handoffMatch.groupValues.getOrNull(2).orEmpty().trim()
                    if (targetMode != null && targetMode != mode) {
                        val isBn = _uiState.value.settings.voiceLocaleTag.startsWith("bn")
                        val dynamicHandoff = AgentSpecialistRouter.buildHandoff(
                            fromMode = mode,
                            toMode = targetMode,
                            taskLabelBn = reason.ifBlank { AgentSpecialistRouter.domainDutyBn(targetMode) },
                            taskLabelEn = reason.ifBlank { targetMode.roleTitle }
                        )
                        executeAutoHandoff(
                            handoff = dynamicHandoff,
                            originalCommand = text,
                            fromVoice = fromVoice,
                            includeUserBubble = false,
                            customAnnouncement = cleanReply.ifBlank {
                                if (isBn) dynamicHandoff.announcementBn else dynamicHandoff.announcementEn
                            },
                            postAssistantMessage = false
                        )
                        return@launch
                    }
                }

                if (match != null) {
                    routeActionThroughSafetyEngine(
                        action = match.groupValues[1],
                        arg = match.groupValues.getOrNull(2).orEmpty(),
                        command = text,
                        mode = mode
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI timed out", e)
                failMessage(streamingMsgId, "Transmission timed out. Tap retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI inference error", e)
                failMessage(streamingMsgId, e.localizedMessage ?: "AI link error.")
            }
        }
    }

    fun analyzeImageWithIris(bitmap: Bitmap, question: String) {
        setVisualMode(CoreVisualMode.IRIS, triggerShatter = false, speakActivation = false)
        val promptText = question.trim().ifBlank { "Explain this image step by step and highlight key UI controls or important details." }
        val visionPrompt = """
            $promptText
            Also identify 2 to 4 key UI elements, buttons, warnings, or focus areas in sequential order (Step 1, Step 2...) at the very end using normalized 0.0-1.0 X and Y format:
            [TARGET:Short Label|0.50|0.45]
        """.trimIndent()
        soundEngine.play(HudSound.ROBOTIC_SCAN, haptic = true)

        val scaledBitmap = scaleBitmapForVision(bitmap)
        val userMsg = CommsMessage(
            sender = MessageSender.USER,
            text = "IRIS Vision Scan: $promptText",
            modeName = "IRIS",
            attachedPreview = scaledBitmap
        )
        val streamingId = UUID.randomUUID().toString()
        val placeholder = CommsMessage(
            id = streamingId,
            sender = MessageSender.AI,
            text = "",
            modeName = "IRIS",
            isStreaming = true,
            attachedPreview = scaledBitmap
        )

        _uiState.update {
            it.copy(
                aiState = AiCoreState.Loading,
                activeRoutingPath = "DEEP PATH",
                messages = it.messages + userMsg + placeholder
            )
        }

        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            try {
                val inputContent = content {
                    image(scaledBitmap)
                    text(visionPrompt)
                }
                val rawReply = runWithFallback(CoreVisualMode.IRIS) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(inputContent).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            val partial = RoboticGuidePlanner.stripTargetTags(buffer.toString())
                            _uiState.update { state ->
                                state.copy(
                                    aiState = AiCoreState.Streaming(partial),
                                    lastAiReply = partial,
                                    messages = state.messages.map { m ->
                                        if (m.id == streamingId) m.copy(text = partial, isStreaming = true) else m
                                    }
                                )
                            }
                        }
                    }
                    buffer.toString()
                }
                val cleanReply = RoboticGuidePlanner.stripTargetTags(rawReply)
                val extractedSteps = RoboticGuidePlanner.extractStepsFromVisionReply(rawReply, promptText)
                if (cleanReply.isNotBlank()) {
                    soundEngine.play(HudSound.ROBOTIC_LOCK, haptic = true)
                    _uiState.update { state ->
                        state.copy(
                            aiState = AiCoreState.Success(cleanReply),
                            lastAiReply = cleanReply,
                            roboticGuide = RoboticGuideSession(
                                isActive = true,
                                query = promptText,
                                steps = extractedSteps,
                                currentIndex = 0,
                                overlayActive = false
                            ),
                            messages = state.messages.map { m ->
                                if (m.id == streamingId) {
                                    m.copy(
                                        text = cleanReply,
                                        isStreaming = false,
                                        guideSteps = extractedSteps,
                                        attachedPreview = scaledBitmap
                                    )
                                } else m
                            }
                        )
                    }
                    if (_uiState.value.settings.autoSpeakTts && !_uiState.value.settings.quietModeEnabled) {
                        voiceEngine.speak(cleanReply, CoreVisualMode.IRIS, _uiState.value.settings.voiceLocaleTag, _uiState.value.settings.elevenLabsPreferred)
                    }
                    memoryRepository.recordAutomation("IRIS", promptText, "Visual screenshot guided scan (${extractedSteps.size} targets)", "EXECUTED")
                } else {
                    failMessage(streamingId, "IRIS could not interpret that image.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "IRIS vision failed", e)
                failMessage(streamingId, e.localizedMessage ?: "IRIS vision scan failed.")
            }
        }
    }

    private fun scaleBitmapForVision(source: Bitmap): Bitmap {
        val maxSide = 1024
        val w = source.width
        val h = source.height
        if (w <= maxSide && h <= maxSide) return source
        val ratio = minOf(maxSide.toFloat() / w, maxSide.toFloat() / h)
        val scaled = Bitmap.createScaledBitmap(source, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
        // Compress check keeps inline media far below 20MB limit
        ByteArrayOutputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        return scaled
    }

    private fun failMessage(streamingId: String, msg: String) {
        soundEngine.play(HudSound.ERROR_BUZZ)
        _uiState.update { state ->
            state.copy(
                aiState = AiCoreState.Error(msg),
                messages = state.messages.map { m ->
                    if (m.id == streamingId) m.copy(text = msg, isStreaming = false, isError = true) else m
                }
            )
        }
    }

    private fun recordTaskTransition(
        taskId: String,
        title: String,
        module: String,
        state: TaskState,
        evidence: String = ""
    ) {
        val now = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        _uiState.update { s ->
            val existing = s.tasks.indexOfFirst { it.id == taskId }
            val record = TaskRecord(taskId, title, module, state, evidence, now)
            val updated = if (existing >= 0) {
                s.tasks.toMutableList().apply { set(existing, record) }
            } else {
                listOf(record) + s.tasks
            }.take(24)
            s.copy(tasks = updated)
        }
    }

    // QUEUED -> PLANNED -> WAITING_FOR_APPROVAL -> RUNNING -> VERIFYING -> SUCCEEDED / BLOCKED / FAILED / CANCELLED
    private fun routeActionThroughSafetyEngine(
        action: String,
        arg: String,
        command: String,
        mode: CoreVisualMode
    ) {
        val taskId = UUID.randomUUID().toString()
        recordTaskTransition(taskId, action, mode.displayName, TaskState.QUEUED, command)

        val isHighImpact = action in setOf("LOCK_SCREEN", "OPEN_WHATSAPP_MSG", "CALL", "OPEN_BATTERY")
        val requiresObserverApproval = _uiState.value.settings.autonomyMode == AutonomyMode.OBSERVER && !action.startsWith("MODE_")
        val pending = when {
            action == "LOCK_SCREEN" -> PendingAutomation(
                action, arg, mode.displayName, command,
                "Lock Phone Screen",
                "Uses Android Accessibility global lock action to lock the display immediately.",
                "Device Lock Control"
            )
            action == "OPEN_WHATSAPP_MSG" -> PendingAutomation(
                action, arg, mode.displayName, command,
                "Draft WhatsApp Message",
                "Open WhatsApp with message: \"$arg\". You must press send manually.",
                "External Messaging"
            )
            action == "CALL" -> PendingAutomation(
                action, arg, mode.displayName, command,
                "Place Phone Call",
                "Open phone dialer for number: $arg",
                "Calling Action"
            )
            action == "OPEN_BATTERY" -> PendingAutomation(
                action, arg, mode.displayName, command,
                "Open Battery Settings",
                "Navigate to Android Battery Saver settings.",
                "Sensitive Setting"
            )
            requiresObserverApproval -> PendingAutomation(
                action, arg, mode.displayName, command,
                "Approve Action: $action",
                "Observer Autonomy Mode requires your approval before executing $action.",
                "Observer Gate"
            )
            else -> null
        }

        recordTaskTransition(taskId, pending?.title ?: action, mode.displayName, TaskState.PLANNED)

        if (_uiState.value.settings.dryRunEnabled && !action.startsWith("MODE_")) {
            val previewLabel = pending?.title ?: action
            recordTaskTransition(taskId, previewLabel, mode.displayName, TaskState.BLOCKED, "Blocked by Dry-Run Mode")
            viewModelScope.launch {
                memoryRepository.recordAutomation(mode.displayName, command, "Dry-Run preview: $previewLabel", "DRY_RUN")
            }
            showNotice("Dry-Run ON: Would run $previewLabel (not executed).")
            return
        }

        if (pending != null || isHighImpact) {
            val approvalItem = pending ?: return
            soundEngine.play(HudSound.ITACHI_ACTIVATE, haptic = true)
            recordTaskTransition(taskId, approvalItem.title, mode.displayName, TaskState.WAITING_FOR_APPROVAL, approvalItem.riskLabel)
            _uiState.update { it.copy(pendingAutomation = approvalItem) }
            viewModelScope.launch {
                memoryRepository.recordAutomation(mode.displayName, command, approvalItem.title, "PENDING_APPROVAL")
            }
        } else {
            executeVerifiedAction(action, arg, command, mode.displayName, taskId)
        }
    }

    fun requestLockScreen() {
        routeActionThroughSafetyEngine(
            action = "LOCK_SCREEN",
            arg = "",
            command = "Manual Lock Screen Request",
            mode = _uiState.value.settings.visualMode
        )
    }

    fun requestScreenshot() {
        routeActionThroughSafetyEngine(
            action = "SCREENSHOT",
            arg = "",
            command = "Manual Screenshot Request",
            mode = _uiState.value.settings.visualMode
        )
    }

    fun approvePendingAutomation() {
        val pending = _uiState.value.pendingAutomation ?: return
        _uiState.update { it.copy(pendingAutomation = null) }
        executeVerifiedAction(pending.action, pending.argument, pending.originalCommand, pending.modeName)
    }

    fun cancelPendingAutomation() {
        val pending = _uiState.value.pendingAutomation ?: return
        _uiState.update { it.copy(pendingAutomation = null) }
        recordTaskTransition(UUID.randomUUID().toString(), pending.title, pending.modeName, TaskState.CANCELLED, "User cancelled")
        soundEngine.play(HudSound.UI_TICK)
        viewModelScope.launch {
            memoryRepository.recordAutomation(pending.modeName, pending.originalCommand, pending.title, "CANCELLED")
        }
        showNotice("Automation stopped by user.")
    }

    private fun executeVerifiedAction(
        action: String,
        arg: String,
        command: String,
        modeName: String,
        taskId: String = UUID.randomUUID().toString()
    ) {
        recordTaskTransition(taskId, action, modeName, TaskState.RUNNING, command)
        var success = true
        val summary = when (action) {
            "TORCH_ON" -> { setTorch(true); "Flashlight turned ON" }
            "TORCH_OFF" -> { setTorch(false); "Flashlight turned OFF" }
            "BOOST" -> { triggerShatterBoost(); "Symbiote / Mecha Boost executed" }
            "WEATHER" -> {
                refreshWeather(arg.ifBlank { null }, speakSummary = true)
                if (arg.isBlank()) "Synced Live Weather" else "Weather check: $arg"
            }
            "READ_SCREEN" -> {
                val screenText = systemController.readScreenSummary()
                if (!screenText.isNullOrBlank()) {
                    _uiState.update { it.copy(lastAiReply = screenText) }
                    val s = _uiState.value.settings
                    if (s.autoSpeakTts && !s.quietModeEnabled) {
                        voiceEngine.speak(screenText, s.visualMode, s.voiceLocaleTag, s.elevenLabsPreferred)
                    }
                    "Read active screen via Accessibility"
                } else {
                    success = false
                    "Enable Accessibility to read active screen"
                }
            }
            "TAP_TEXT" -> {
                success = arg.isNotBlank() && systemController.clickScreenText(arg)
                "Accessibility Tap: $arg"
            }
            "SCROLL" -> {
                val dir = arg.ifBlank { "DOWN" }
                success = systemController.scrollScreen(dir)
                "Accessibility Scroll $dir"
            }
            "LOCK_SCREEN" -> {
                success = systemController.lockScreenNow()
                if (success) {
                    soundEngine.play(HudSound.LOCK_SCREEN, haptic = true)
                    speakActivation("স্ক্রিন লক করা হয়েছে।", "Screen locked.")
                }
                "Lock Phone Screen"
            }
            "SCREENSHOT" -> {
                success = systemController.takeScreenshotNow()
                if (success) {
                    soundEngine.play(HudSound.IRIS_ACTIVATE, haptic = true)
                    speakActivation("স্ক্রিনশট নেওয়া হয়েছে।", "Screenshot captured.")
                }
                "Take Screenshot"
            }
            "OPEN_OVERLAY" -> {
                success = permissionInspector.canDrawOverlays()
                if (success) toggleFloatingOrb(true)
                "Deploy Floating Mini-Orb"
            }
            "MODE_ITACHI" -> { setVisualMode(CoreVisualMode.ITACHI, true); "Switched to ITACHI" }
            "MODE_ULTRON" -> { setVisualMode(CoreVisualMode.ULTRON, true); "Switched to ULTRON" }
            "MODE_IRIS" -> { setVisualMode(CoreVisualMode.IRIS, true); "Switched to IRIS" }
            "MODE_MAYA" -> { setVisualMode(CoreVisualMode.MAYA, true); "Switched to MAYA" }
            "MODE_VENOM" -> { setVisualMode(CoreVisualMode.VENOM, true); "Switched to VENOM" }
            "OPEN_CAMERA" -> {
                success = systemController.openCamera()
                if (success) speakActivation("ক্যামেরা খোলা হচ্ছে।", "Opening Camera.")
                "Open Camera"
            }
            "OPEN_YOUTUBE" -> {
                success = systemController.openYouTube()
                if (success) speakActivation("ইউটিউব খোলা হচ্ছে।", "Opening YouTube.")
                "Open YouTube"
            }
            "OPEN_INSTAGRAM" -> {
                success = SocialAutomationHub.openPlatform(getApplication(), SocialPlatform.INSTAGRAM)
                if (success) speakActivation("ইনস্টাগ্রাম খোলা হচ্ছে।", "Opening Instagram.")
                "Open Instagram"
            }
            "OPEN_FACEBOOK" -> {
                success = SocialAutomationHub.openPlatform(getApplication(), SocialPlatform.FACEBOOK)
                if (success) speakActivation("ফেসবুক খোলা হচ্ছে।", "Opening Facebook.")
                "Open Facebook"
            }
            "LIKE_POST" -> {
                success = SocialAutomationHub.tapLikeOnActiveScreen(systemController)
                "Accessibility Like tap"
            }
            "OPEN_APP" -> {
                success = launchAppByQuery(arg, postToComms = false)
                "Open App: $arg"
            }
            "SEND_SMS" -> {
                val parts = arg.split("|", limit = 2)
                if (parts.size == 2) {
                    sendSafeWhatsAppOrSms(parts[0].trim(), parts[1].trim(), useSms = true)
                    "SMS verification: ${parts[0].trim()}"
                } else {
                    success = false
                    "Specify recipient and message for SMS"
                }
            }
            "OPEN_WHATSAPP" -> {
                success = systemController.openWhatsApp()
                if (success) speakActivation("হোয়াটসঅ্যাপ খোলা হচ্ছে।", "Opening WhatsApp.")
                "Open WhatsApp"
            }
            "OPEN_WHATSAPP_MSG" -> {
                val parts = arg.split("|", limit = 2)
                if (parts.size == 2) {
                    sendSafeWhatsAppOrSms(parts[0].trim(), parts[1].trim(), useSms = false)
                    "Contact-verified WhatsApp check: ${parts[0].trim()}"
                } else {
                    success = systemController.openWhatsApp(arg)
                    if (success) speakActivation("হোয়াটসঅ্যাপ ড্রাফট প্রস্তুত।", "WhatsApp draft ready.")
                    "WhatsApp draft ready"
                }
            }
            "CALL" -> {
                success = systemController.openDialer(arg)
                if (success) speakActivation("ফোন কল করার স্ক্রিন খোলা হয়েছে।", "Opening phone call screen.")
                "Dialer opened for $arg"
            }
            "OPEN_WIFI" -> {
                success = systemController.openWifiSettings()
                if (success) speakActivation("ওয়াইফাই সেটিংস খোলা হচ্ছে।", "Opening Wi-Fi settings.")
                "Open Wi-Fi Settings"
            }
            "OPEN_BT" -> {
                success = systemController.openBluetoothSettings()
                if (success) speakActivation("ব্লুটুথ সেটিংস খোলা হচ্ছে।", "Opening Bluetooth settings.")
                "Open Bluetooth Settings"
            }
            "OPEN_DISPLAY" -> {
                success = systemController.openDisplaySettings()
                if (success) speakActivation("ডিসপ্লে সেটিংস খোলা হচ্ছে।", "Opening Display settings.")
                "Open Display Settings"
            }
            "OPEN_BATTERY" -> {
                success = systemController.openBatterySettings()
                if (success) speakActivation("ব্যাটারি সেটিংস খোলা হচ্ছে।", "Opening Battery settings.")
                "Open Battery Settings"
            }
            "OPEN_SOUND" -> {
                success = systemController.openSoundSettings()
                if (success) speakActivation("সাউন্ড সেটিংস খোলা হচ্ছে।", "Opening Sound settings.")
                "Open Sound Settings"
            }
            "A11Y_HOME" -> { success = systemController.performAccessibilityAction("HOME"); "Accessibility: Home" }
            "A11Y_BACK" -> { success = systemController.performAccessibilityAction("BACK"); "Accessibility: Back" }
            "A11Y_RECENTS" -> { success = systemController.performAccessibilityAction("RECENTS"); "Accessibility: Recents" }
            "A11Y_NOTIFS" -> { success = systemController.performAccessibilityAction("NOTIFICATIONS"); "Accessibility: Notifications" }
            "SET_ALARM" -> {
                val p = arg.split(":")
                success = systemController.setAlarm(p.getOrNull(0)?.toIntOrNull() ?: 7, p.getOrNull(1)?.toIntOrNull() ?: 0)
                if (success) speakActivation("অ্যালার্ম সেট করা হচ্ছে।", "Setting alarm.")
                "Set alarm $arg"
            }
            "SEARCH" -> {
                success = systemController.openBrowserSearch(arg)
                if (success) speakActivation("$arg সার্চ করা হচ্ছে।", "Searching $arg.")
                "Search: $arg"
            }
            else -> { success = false; "Unsupported action: $action" }
        }
        recordTaskTransition(taskId, summary, modeName, TaskState.VERIFYING)
        recordTaskTransition(
            taskId,
            summary,
            modeName,
            if (success) TaskState.SUCCEEDED else TaskState.FAILED,
            if (success) "Verified on device" else "Missing permission or app unavailable"
        )
        viewModelScope.launch {
            memoryRepository.recordAutomation(modeName, command, summary, if (success) "EXECUTED" else "FAILED")
        }
        if (!success) {
            showNotice("Enable required permission or app to perform: $summary")
        }
    }

    fun stopAllAutomation() {
        activeAiJob?.cancel()
        voiceEngine.stopListening()
        voiceEngine.stopSpeaking()
        stopLiveMode()
        _uiState.update { it.copy(pendingAutomation = null, aiState = AiCoreState.Idle) }
        soundEngine.play(HudSound.UI_TICK, haptic = true)
        showNotice("All active automation and speech stopped.")
    }

    fun toggleLiveMode() {
        if (_uiState.value.isLiveModeActive) stopLiveMode() else startLiveMode()
    }

    fun startLiveMode() {
        val totalSeconds = _uiState.value.settings.liveSessionMinutes * 60
        soundEngine.play(HudSound.WAKE_CHIME, haptic = true)
        _uiState.update { it.copy(isLiveModeActive = true, liveSecondsRemaining = totalSeconds) }
        startVoiceInput()
        liveTimerJob?.cancel()
        liveTimerJob = viewModelScope.launch {
            while (isActive && _uiState.value.liveSecondsRemaining > 0) {
                delay(1000L)
                _uiState.update { it.copy(liveSecondsRemaining = (it.liveSecondsRemaining - 1).coerceAtLeast(0)) }
            }
            stopLiveMode()
            showNotice("Live session returned to standby.")
        }
    }

    fun stopLiveMode() {
        liveTimerJob?.cancel()
        voiceEngine.stopListening()
        _uiState.update { it.copy(isLiveModeActive = false) }
    }

    fun toggleFocusSession() {
        if (_uiState.value.isFocusActive) {
            focusTimerJob?.cancel()
            _uiState.update { it.copy(isFocusActive = false, focusSecondsRemaining = 1500) }
            soundEngine.play(HudSound.UI_TICK)
            speakActivation("ইটাচি ফোকাস শিল্ড বন্ধ করা হয়েছে।", "ITACHI Focus shield ended.")
        } else {
            soundEngine.play(HudSound.ITACHI_ACTIVATE, haptic = true)
            _uiState.update { it.copy(isFocusActive = true, focusSecondsRemaining = 1500) }
            speakActivation("ইটাচি ফোকাস শিল্ড চালু হয়েছে।", "ITACHI Focus shield activated.")
            focusTimerJob?.cancel()
            focusTimerJob = viewModelScope.launch {
                while (isActive && _uiState.value.focusSecondsRemaining > 0) {
                    delay(1000L)
                    _uiState.update { it.copy(focusSecondsRemaining = (it.focusSecondsRemaining - 1).coerceAtLeast(0)) }
                }
                _uiState.update { it.copy(isFocusActive = false) }
                soundEngine.play(HudSound.BOOST_READY, haptic = true)
                speakActivation("ফোকাস সেশন সম্পন্ন হয়েছে।", "Focus session completed!")
            }
        }
    }

    fun summarizeWhatsAppNotifications() {
        val wa = notifications.value.filter { it.isWhatsApp }
        if (wa.isEmpty()) {
            showNotice("No recent WhatsApp notifications captured. Ensure Notification Access is enabled.")
            return
        }
        val summaryPrompt = "Summarize these recent WhatsApp messages concisely in Bengali and ask before replying:\n" +
            wa.take(6).joinToString("\n") { "${it.sender} (${it.timeLabel}): ${it.text}" }
        setVisualMode(CoreVisualMode.MAYA, triggerShatter = false, speakActivation = false)
        sendCommand(summaryPrompt)
    }

    fun saveMemory(
        title: String,
        content: String,
        category: MemoryCategory,
        agentTag: String = _uiState.value.settings.visualMode.name,
        editingId: Long? = null,
        forceSave: Boolean = false
    ) {
        viewModelScope.launch {
            val result = memoryRepository.saveWithChecks(
                title = title,
                content = content,
                category = category,
                agentTag = agentTag,
                editingId = editingId,
                forceSave = forceSave
            )
            when (result) {
                is MemorySaveResult.Saved -> {
                    soundEngine.play(HudSound.AI_COMPLETE)
                    _uiState.update { it.copy(pendingMemoryConflict = null) }
                    showNotice("Memory saved under $agentTag tag.")
                }
                is MemorySaveResult.DuplicateDetected,
                is MemorySaveResult.ContradictionDetected -> {
                    soundEngine.play(HudSound.ERROR_BUZZ)
                    _uiState.update { it.copy(pendingMemoryConflict = result) }
                }
            }
        }
    }

    fun saveSearchCardToIrisMemory(card: SearchIntelCard) {
        val summary = buildString {
            append(card.bullets.take(3).joinToString(" • "))
            if (card.sourceUrl.isNotBlank()) {
                append("\nSource: ").append(card.sourceUrl)
            }
        }
        saveMemory(
            title = card.title.take(64),
            content = summary,
            category = MemoryCategory.CONTEXT,
            agentTag = CoreVisualMode.IRIS.name,
            forceSave = true
        )
    }

    fun clearMemoryConflict() {
        _uiState.update { it.copy(pendingMemoryConflict = null) }
    }

    fun toggleMemoryApproval(entry: MemoryEntry) {
        viewModelScope.launch { memoryRepository.toggleApproval(entry) }
    }

    fun deleteMemory(entry: MemoryEntry) {
        viewModelScope.launch {
            memoryRepository.deleteMemory(entry)
            showNotice("Memory deleted.")
        }
    }

    fun clearAuditLogs() {
        viewModelScope.launch { memoryRepository.clearLogs() }
    }

    fun saveCreatorVideo(
        title: String,
        sponsor: String,
        dueDate: String,
        notes: String,
        stage: CreatorVideoStage = CreatorVideoStage.IDEA,
        editingId: Long? = null
    ) {
        viewModelScope.launch {
            memoryRepository.saveCreatorVideo(title, sponsor, dueDate, notes, stage, editingId)
            soundEngine.play(HudSound.AI_COMPLETE)
            showNotice("Video saved to Creator Pipeline.")
        }
    }

    fun advanceVideoStage(video: CreatorVideo) {
        viewModelScope.launch {
            memoryRepository.advanceVideoStage(video)
            soundEngine.play(HudSound.UI_TICK, haptic = true)
        }
    }

    fun deleteCreatorVideo(video: CreatorVideo) {
        viewModelScope.launch {
            memoryRepository.deleteCreatorVideo(video)
            showNotice("Pipeline entry removed.")
        }
    }

    fun startVoiceInput() {
        soundEngine.play(HudSound.WAKE_CHIME, haptic = true)
        voiceEngine.startListening(_uiState.value.settings.voiceLocaleTag)
    }

    fun stopVoiceInput() {
        soundEngine.play(HudSound.UI_TICK)
        voiceEngine.stopListening()
    }

    fun replayLastSpeech() {
        val text = _uiState.value.lastAiReply
        if (text.isNotBlank()) {
            voiceEngine.speak(
                text = text,
                mode = _uiState.value.settings.visualMode,
                preferredLocaleTag = _uiState.value.settings.voiceLocaleTag,
                preferElevenLabs = _uiState.value.settings.elevenLabsPreferred,
                emotion = _uiState.value.activeEmotion
            )
        }
    }

    fun auditionVoice(mode: CoreVisualMode) {
        val localeTag = _uiState.value.settings.voiceLocaleTag
        val sample = mode.activatedPhraseFor(localeTag)
        val emotion = _uiState.value.agentMoods[mode]?.emotion ?: AgentEmotion.CALM
        voiceEngine.speak(
            text = sample,
            mode = mode,
            preferredLocaleTag = localeTag,
            preferElevenLabs = _uiState.value.settings.elevenLabsPreferred,
            emotion = emotion,
            skipPreChime = true,
            cacheKey = voiceEngine.activationCacheKey(mode, localeTag, emotion)
        )
    }

    fun stopSpeech() = voiceEngine.stopSpeaking()

    fun onBootStartSfx() = soundEngine.play(HudSound.STARTUP_ASSEMBLY, haptic = true, volumeScale = 0.94f)

    fun onBootMilestoneSfx(stage: Int) {
        val mode = _uiState.value.settings.visualMode
        when (stage) {
            0, 1 -> soundEngine.play(HudSound.SCIENTIFIC_OPEN, haptic = false, volumeScale = 0.78f)
            2 -> soundEngine.play(HudSound.ROBOTIC_LOCK, haptic = true, volumeScale = 0.84f)
            3 -> soundEngine.play(HudSound.lockForMode(mode), haptic = true, volumeScale = 0.88f)
            4 -> soundEngine.play(HudSound.impactForMode(mode), haptic = true, volumeScale = 0.85f)
        }
    }

    fun setVisualMode(
        mode: CoreVisualMode,
        triggerShatter: Boolean = true,
        speakActivation: Boolean = true
    ) {
        viewModelScope.launch { preferences.setVisualMode(mode) }
        if (!triggerShatter) {
            soundEngine.play(HudSound.impactForMode(mode), haptic = true, volumeScale = 0.86f)
        }
        val currentSettings = _uiState.value.settings
        val localeTag = currentSettings.voiceLocaleTag
        val phrase = mode.activatedPhraseFor(localeTag)
        val awaitingApiKeyNotice = if (speakActivation && !currentSettings.hasVoiceApiKey) {
            "${mode.displayName} activated — add Gemini or ElevenLabs API key in Access Center to hear activation voice."
        } else null
        _uiState.update { state ->
            state.copy(
                settings = state.settings.copy(visualMode = mode),
                lastAiReply = if (speakActivation) phrase else state.lastAiReply,
                statusNotice = awaitingApiKeyNotice ?: state.statusNotice,
                shatterTriggerKey = if (triggerShatter) state.shatterTriggerKey + 1 else state.shatterTriggerKey,
                shatterBannerTitle = "${mode.displayName} ACTIVATED",
                shatterBannerSubtitle = "ANUP H4X FORUM • ${mode.roleTitle.uppercase()}"
            )
        }
        val emotionForMode = _uiState.value.agentMoods[mode]?.emotion ?: AgentEmotion.CALM
        if (speakActivation && currentSettings.hasVoiceApiKey && currentSettings.autoSpeakTts && !currentSettings.quietModeEnabled && !isInsideSleepWindow(currentSettings)) {
            voiceEngine.speak(
                text = phrase,
                mode = mode,
                preferredLocaleTag = localeTag,
                preferElevenLabs = currentSettings.elevenLabsPreferred,
                initialDelayMs = if (triggerShatter) 130L else 0L,
                emotion = emotionForMode,
                skipPreChime = true,
                cacheKey = voiceEngine.activationCacheKey(mode, localeTag, emotionForMode)
            )
        }
        val s = _uiState.value.settings
        if (s.guardEnabled) {
            OrbitGuardService.start(getApplication(), mode.displayName, s.backgroundWakeEnabled, s.voiceLocaleTag)
        }
        syncFloatingOverlay()
    }

    private fun executeAutoHandoff(
        handoff: SpecialistHandoff,
        originalCommand: String,
        fromVoice: Boolean,
        includeUserBubble: Boolean,
        customAnnouncement: String?,
        postAssistantMessage: Boolean = true
    ) {
        val s = _uiState.value.settings
        val isBn = s.voiceLocaleTag.startsWith("bn")
        val announcement = customAnnouncement ?: if (isBn) handoff.announcementBn else handoff.announcementEn
        val fromMode = handoff.fromMode
        val toMode = handoff.toMode
        val fromEmotion = _uiState.value.agentMoods[fromMode]?.emotion ?: AgentEmotion.CALM

        val handoffSystemLine = "AUTO-HANDOFF: ${fromMode.displayName} → ${toMode.displayName} • ${handoff.taskLabelEn}"

        val addedMessages = buildList {
            if (includeUserBubble) {
                add(CommsMessage(sender = MessageSender.USER, text = originalCommand, modeName = fromMode.displayName))
            }
            if (postAssistantMessage) {
                add(CommsMessage(sender = MessageSender.AI, text = announcement, modeName = fromMode.displayName))
            }
            add(CommsMessage(sender = MessageSender.SYSTEM, text = handoffSystemLine, modeName = "HANDOFF"))
        }

        activeAiJob?.cancel()
        soundEngine.play(HudSound.impactForMode(toMode), haptic = true)
        _uiState.update { state ->
            state.copy(
                activeRoutingPath = "HANDOFF ${fromMode.displayName} → ${toMode.displayName}",
                aiState = AiCoreState.Loading,
                lastAiReply = announcement,
                messages = state.messages + addedMessages,
                statusNotice = handoffSystemLine
            )
        }

        viewModelScope.launch {
            memoryRepository.recordAutomation(
                fromMode.displayName,
                originalCommand,
                "Delegated strictly to ${toMode.displayName} (${handoff.taskLabelEn})",
                "HANDOFF"
            )
        }

        val shouldSpeak = s.hasVoiceApiKey && s.autoSpeakTts && !s.quietModeEnabled
        var switchedAndDispatched = false
        val performSwitchAndRun: () -> Unit = {
            if (!switchedAndDispatched) {
                switchedAndDispatched = true
                // Trigger visual shatter with explicit handoff banner subtitle
                viewModelScope.launch { preferences.setVisualMode(toMode) }
                _uiState.update { state ->
                    state.copy(
                        settings = state.settings.copy(visualMode = toMode),
                        shatterTriggerKey = state.shatterTriggerKey + 1,
                        shatterBannerTitle = "${toMode.displayName} ACTIVATED",
                        shatterBannerSubtitle = "HANDOFF: ${fromMode.displayName} → ${toMode.displayName}"
                    )
                }
                if (s.guardEnabled) {
                    OrbitGuardService.start(getApplication(), toMode.displayName, s.backgroundWakeEnabled, s.voiceLocaleTag)
                }
                syncFloatingOverlay()

                viewModelScope.launch {
                    delay(550L)
                    // Execute the original task strictly on the specialist with allowAutoHandoff = false (prevents ping-pong)
                    sendCommand(
                        rawInput = originalCommand,
                        fromVoice = fromVoice,
                        bypassAbhimanGate = false,
                        allowAutoHandoff = false
                    )
                }
            }
        }

        if (shouldSpeak) {
            voiceEngine.speak(
                text = announcement,
                mode = fromMode,
                preferredLocaleTag = s.voiceLocaleTag,
                preferElevenLabs = s.elevenLabsPreferred,
                emotion = fromEmotion,
                onFinished = { performSwitchAndRun() }
            )
            // Safety timeout fallback in case cloud TTS takes longer or is unavailable
            viewModelScope.launch {
                delay(2600L)
                performSwitchAndRun()
            }
        } else {
            viewModelScope.launch {
                delay(350L)
                performSwitchAndRun()
            }
        }
    }

    fun triggerItachiShieldFocus() {
        toggleFocusSession()
        val perms = permissionInspector.inspectAll(
            guardServiceActive = _uiState.value.settings.guardEnabled,
            screenShareActive = _uiState.value.isScreenCaptureActive
        )
        val granted = perms.count { it.isGranted }
        val tel = systemController.readTelemetry()
        val report = localizedSpeech(
            en = "Sir, ITACHI Shield scan: ${granted}/${perms.size} permissions active, Battery ${tel.batteryPercent}% (${String.format(Locale.US, "%.1f", tel.batteryTempC)}°C), Focus ${if (_uiState.value.isFocusActive) "ARMED" else "STANDBY"}.",
            bn = "স্যার, ইটাচি সিকিউরিটি শিল্ড আপডেট: ${granted}/${perms.size} পারমিশন সক্রিয়, ব্যাটারি ${tel.batteryPercent}% (${String.format(Locale.US, "%.1f", tel.batteryTempC)}°C) ও ফোকাস ${if (_uiState.value.isFocusActive) "চালু" else "বিরতিতে"}।",
            hi = "सर, इटाची सुरक्षा स्कैन पूरा: ${granted}/${perms.size} अनुमतियाँ सक्रिय, बैटरी ${tel.batteryPercent}% (${String.format(Locale.US, "%.1f", tel.batteryTempC)}°C), फोकस ${if (_uiState.value.isFocusActive) "सक्रिय" else "तैयार"}।"
        )
        _uiState.update { it.copy(permissions = perms, lastAiReply = report) }
        val s = _uiState.value.settings
        if (s.hasVoiceApiKey && s.autoSpeakTts && !s.quietModeEnabled) {
            voiceEngine.speak(report, CoreVisualMode.ITACHI, s.voiceLocaleTag, s.elevenLabsPreferred)
        }
    }

    fun triggerVenomOverdrive() {
        val result = systemController.runMemoryTrimCycle()
        val updated = systemController.readTelemetry()
        val thermalOk = updated.batteryTempC < 42f
        val statusText = localizedSpeech(
            en = "Sir, Venom Symbiote Overdrive locked! RAM ${result.afterRamPercent}%, thermal ${String.format(Locale.US, "%.1f", updated.batteryTempC)}°C.",
            bn = "স্যার, ভেনম সিম্বায়োট ওভারড্রাইভ সম্পূর্ণ! RAM ${result.afterRamPercent}%, তাপমাত্রা ${String.format(Locale.US, "%.1f", updated.batteryTempC)}°C (${if (thermalOk) "নিরাপদ" else "উচ্চ তাপ"}).",
            hi = "सर, वेनम सिम्बियोट ओवरड्राइव लॉक हो गया! रैम ${result.afterRamPercent}%, तापमान ${String.format(Locale.US, "%.1f", updated.batteryTempC)}°C।"
        )
        soundEngine.play(HudSound.VENOM_ACTIVATE, haptic = true, volumeScale = 0.94f)
        _uiState.update { state ->
            state.copy(
                isBoosted = true,
                telemetry = updated,
                lastAiReply = statusText,
                shatterTriggerKey = state.shatterTriggerKey + 1,
                shatterBannerTitle = "VENOM SYMBIOTE OVERDRIVE",
                shatterBannerSubtitle = if (result.deltaMb > 0) "TRIMMED ${result.deltaMb} MB • THERMAL ${String.format(Locale.US, "%.1f", updated.batteryTempC)}°C"
                else "RAM ${result.afterRamPercent}% • THERMAL ${String.format(Locale.US, "%.1f", updated.batteryTempC)}°C",
                boostHistory = (listOf(result) + state.boostHistory).take(6)
            )
        }
        val s = _uiState.value.settings
        if (s.hasVoiceApiKey && s.autoSpeakTts && !s.quietModeEnabled) {
            voiceEngine.speak(statusText, CoreVisualMode.VENOM, s.voiceLocaleTag, s.elevenLabsPreferred)
        }
        viewModelScope.launch {
            memoryRepository.recordAutomation("VENOM", "Symbiote Overdrive", "Trim ${result.beforeRamPercent}% → ${result.afterRamPercent}% @ ${String.format(Locale.US, "%.1f", updated.batteryTempC)}°C", "EXECUTED")
        }
    }

    fun triggerShatterBoost() {
        val mode = _uiState.value.settings.visualMode
        if (mode == CoreVisualMode.VENOM) {
            triggerVenomOverdrive()
            return
        }
        val result = systemController.runMemoryTrimCycle()
        val updated = systemController.readTelemetry()
        _uiState.update { state ->
            state.copy(
                isBoosted = true,
                telemetry = updated,
                shatterTriggerKey = state.shatterTriggerKey + 1,
                shatterBannerTitle = "${mode.displayName} OVERDRIVE",
                shatterBannerSubtitle = if (result.deltaMb > 0) "TRIMMED ${result.deltaMb} MB" else "RAM ${result.afterRamPercent}% READY",
                boostHistory = (listOf(result) + state.boostHistory).take(6)
            )
        }
        soundEngine.play(HudSound.BOOST_READY, haptic = true, volumeScale = 0.92f)
        speakActivation(
            textBn = "${mode.displayName} বুস্ট চালু! র‍্যাম এখন ${result.afterRamPercent} শতাংশ এবং ব্যাটারি ${updated.batteryPercent} শতাংশ।",
            textEn = "${mode.displayName} boost activated! RAM at ${result.afterRamPercent}%, Battery ${updated.batteryPercent}%.",
            mode = mode,
            delayMs = 320L
        )
        viewModelScope.launch {
            memoryRepository.recordAutomation(mode.displayName, "Shatter Boost", "Memory trim ${result.beforeRamPercent}% → ${result.afterRamPercent}%", "EXECUTED")
        }
    }

    fun onShatterImpactSfx() {
        val mode = _uiState.value.settings.visualMode
        soundEngine.play(HudSound.impactForMode(mode), haptic = true, volumeScale = 0.95f)
        if (mode != CoreVisualMode.ULTRON) {
            soundEngine.play(HudSound.MECHA_SHATTER, haptic = false, volumeScale = 0.70f)
        }
    }

    fun onArmorLockSfx() = soundEngine.play(
        HudSound.lockForMode(_uiState.value.settings.visualMode),
        haptic = true,
        volumeScale = 0.86f
    )

    fun onShatterCompleteSfx() = soundEngine.play(
        HudSound.readyForMode(_uiState.value.settings.visualMode),
        haptic = false,
        volumeScale = 0.78f
    )

    fun toggleTorch() = setTorch(!_uiState.value.isTorchOn)

    private fun setTorch(enable: Boolean) {
        systemController.setTorch(enable).onSuccess { on ->
            soundEngine.play(if (on) HudSound.BOOST_READY else HudSound.UI_TICK, haptic = true)
            _uiState.update { it.copy(isTorchOn = on) }
            speakActivation(
                textBn = if (on) "ফ্ল্যাশলাইট চালু করা হয়েছে।" else "ফ্ল্যাশলাইট বন্ধ করা হয়েছে।",
                textEn = if (on) "Flashlight turned ON." else "Flashlight turned OFF."
            )
        }.onFailure { err ->
            soundEngine.play(HudSound.ERROR_BUZZ)
            showNotice(err.localizedMessage ?: "Flashlight unavailable.")
        }
    }

    fun setScreenCaptureActive(active: Boolean) {
        _uiState.update { it.copy(isScreenCaptureActive = active) }
        refreshPermissions()
    }

    fun toggleSoundMute() {
        val next = !_uiState.value.settings.soundEnabled
        viewModelScope.launch { preferences.setSoundEnabled(next) }
        if (next) {
            soundEngine.soundEnabled = true
            soundEngine.play(HudSound.UI_TICK)
            speakActivation("সাউন্ড এবং ভয়েস ইফেক্ট চালু হয়েছে।", "Sound and voice effects enabled.", updateNoticeAndReply = false)
        } else {
            showNotice("Sound FX muted.")
        }
    }

    fun setSoundVolume(vol: Float) {
        soundEngine.volume = vol
        viewModelScope.launch { preferences.setSoundVolume(vol) }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoSpeak(enabled) }
        if (enabled) {
            soundEngine.play(HudSound.UI_TICK)
            speakActivation("অটো ভয়েস রিডআউট চালু করা হয়েছে।", "Auto voice readout enabled.", updateNoticeAndReply = false)
        }
    }

    fun setElevenLabsPreferred(enabled: Boolean) {
        viewModelScope.launch { preferences.setElevenLabsPreferred(enabled) }
    }

    fun setBorderLightEnabled(enabled: Boolean) {
        soundEngine.play(if (enabled) HudSound.BOOST_READY else HudSound.UI_TICK, haptic = true)
        viewModelScope.launch { preferences.setBorderLightEnabled(enabled) }
        speakActivation(
            textBn = if (enabled) "নিয়ন বর্ডার লাইট চালু হয়েছে।" else "নিয়ন বর্ডার লাইট বন্ধ করা হয়েছে।",
            textEn = if (enabled) "Pulsing neon border light enabled." else "Pulsing neon border light disabled.",
            updateNoticeAndReply = false
        )
    }

    fun setVoiceLocale(tag: String) {
        soundEngine.play(HudSound.UI_TICK)
        viewModelScope.launch { preferences.setVoiceLocale(tag) }
    }

    fun setCallSign(name: String) {
        soundEngine.play(HudSound.UI_TICK)
        viewModelScope.launch { preferences.setCallSign(name) }
    }

    fun setGeminiApiKey(key: String) {
        val cleaned = key.trim()
        voiceEngine.setUserGeminiApiKey(cleaned)
        apiHubService.syncGeminiFromLegacySettings(cleaned)
        viewModelScope.launch { preferences.setGeminiApiKey(cleaned) }
        if (cleaned.isNotBlank()) {
            showNotice("Verifying Gemini API key…")
            verifyAndAnnounceGeminiKey(cleaned, speakVoiceTest = true)
        } else {
            _uiState.update { it.copy(geminiKeyVerified = null) }
            soundEngine.play(HudSound.UI_TICK)
            showNotice("Gemini API key cleared — activation voice paused until an API key is added.")
        }
    }

    fun testGeminiApiAndVoice() {
        val mode = _uiState.value.settings.visualMode
        val key = _uiState.value.settings.geminiApiKey.trim()
        if (key.isBlank()) {
            if (!_uiState.value.isOnline) {
                soundEngine.play(HudSound.ERROR_BUZZ, haptic = true)
                showNotice("No internet connection — cannot test cloud voice right now.")
                return
            }
            showNotice("Testing Firebase Gemini Cloud Voice for ${mode.displayName}…")
            auditionVoice(mode)
            return
        }
        showNotice("Verifying Gemini API & Cloud Voice for ${mode.displayName}…")
        verifyAndAnnounceGeminiKey(key, speakVoiceTest = true)
    }

    private fun verifyAndAnnounceGeminiKey(apiKey: String, speakVoiceTest: Boolean) {
        val mode = _uiState.value.settings.visualMode
        val localeTag = _uiState.value.settings.voiceLocaleTag
        viewModelScope.launch {
            when (val result = geminiDirectClient.verifyApiKey(apiKey)) {
                is ApiKeyVerificationResult.Valid -> {
                    _uiState.update { it.copy(geminiKeyVerified = true) }
                    soundEngine.play(HudSound.API_ACTIVATED, haptic = true, volumeScale = 0.95f)
                    showNotice("Gemini API verified! ${mode.displayName} activation voice unlocked (${result.modelsAvailable} models ready).")
                    if ((speakVoiceTest || _uiState.value.settings.autoSpeakTts) && !_uiState.value.settings.quietModeEnabled) {
                        val emotion = _uiState.value.agentMoods[mode]?.emotion ?: AgentEmotion.CALM
                        val sample = mode.activatedPhraseFor(localeTag)
                        voiceEngine.speak(
                            text = sample,
                            mode = mode,
                            preferredLocaleTag = localeTag,
                            preferElevenLabs = false,
                            initialDelayMs = 420L,
                            emotion = emotion,
                            skipPreChime = true,
                            cacheKey = voiceEngine.activationCacheKey(mode, localeTag, emotion)
                        )
                    }
                }
                is ApiKeyVerificationResult.Invalid -> {
                    _uiState.update { it.copy(geminiKeyVerified = false) }
                    soundEngine.play(HudSound.ERROR_BUZZ, haptic = true)
                    showNotice("Invalid Gemini API Key — ${result.reason}")
                }
                is ApiKeyVerificationResult.Offline -> {
                    _uiState.update { it.copy(geminiKeyVerified = false) }
                    soundEngine.play(HudSound.ERROR_BUZZ, haptic = true)
                    showNotice("Network offline — could not verify Gemini API key.")
                }
            }
        }
    }

    fun setElevenLabsApiKey(key: String) {
        val cleaned = key.trim()
        voiceEngine.setUserElevenLabsApiKey(cleaned)
        viewModelScope.launch {
            preferences.setElevenLabsApiKey(cleaned)
            if (cleaned.isNotBlank()) preferences.setElevenLabsPreferred(true)
        }
        if (cleaned.isNotBlank()) {
            val s = _uiState.value.settings
            val mode = s.visualMode
            soundEngine.play(HudSound.API_ACTIVATED, haptic = true, volumeScale = 0.95f)
            showNotice("ElevenLabs HD API key saved — ${mode.displayName} activation voice unlocked!")
            if (!s.quietModeEnabled) {
                val emotion = _uiState.value.agentMoods[mode]?.emotion ?: AgentEmotion.CALM
                voiceEngine.speak(
                    text = mode.activatedPhraseFor(s.voiceLocaleTag),
                    mode = mode,
                    preferredLocaleTag = s.voiceLocaleTag,
                    preferElevenLabs = true,
                    initialDelayMs = 420L,
                    emotion = emotion,
                    skipPreChime = true,
                    cacheKey = voiceEngine.activationCacheKey(mode, s.voiceLocaleTag, emotion)
                )
            }
        } else {
            soundEngine.play(HudSound.UI_TICK)
            showNotice("ElevenLabs API key cleared.")
        }
    }

    fun testElevenLabsVoice() {
        val mode = _uiState.value.settings.visualMode
        if (!voiceEngine.isElevenLabsConfigured()) {
            showNotice("Paste & save your ElevenLabs API key first.")
            return
        }
        soundEngine.play(HudSound.WAKE_CHIME, haptic = true)
        showNotice("Testing ElevenLabs HD Multilingual Voice for ${mode.displayName}…")
        val localeTag = _uiState.value.settings.voiceLocaleTag
        val sample = mode.activatedPhraseFor(localeTag)
        voiceEngine.speak(
            text = sample,
            mode = mode,
            preferredLocaleTag = localeTag,
            preferElevenLabs = true,
            emotion = _uiState.value.activeEmotion
        )
    }

    fun setStrictCloudVoiceOnly(enabled: Boolean) {
        soundEngine.play(HudSound.UI_TICK)
        voiceEngine.setStrictCloudVoiceOnly(enabled)
        viewModelScope.launch { preferences.setStrictCloudVoiceOnly(enabled) }
        showNotice(
            if (enabled) "Cloud Voice Only ON (Robotic Android TTS blocked)."
            else "Offline Android TTS fallback allowed when no internet."
        )
    }

    fun setQuietModeEnabled(enabled: Boolean) {
        soundEngine.play(HudSound.UI_TICK)
        if (enabled) voiceEngine.stopSpeaking()
        viewModelScope.launch { preferences.setQuietModeEnabled(enabled) }
        showNotice(if (enabled) "Quiet / Recording Mode ON (auto-TTS silenced)." else "Quiet Mode OFF.")
    }

    fun setReducedMotionEnabled(enabled: Boolean) {
        soundEngine.play(HudSound.UI_TICK)
        viewModelScope.launch { preferences.setReducedMotionEnabled(enabled) }
    }

    fun setAutonomyMode(mode: AutonomyMode) {
        soundEngine.play(HudSound.UI_TICK, haptic = true)
        viewModelScope.launch { preferences.setAutonomyMode(mode) }
        showNotice("Autonomy set to ${mode.label}.")
    }

    fun setDisciplineMode(mode: DisciplineMode) {
        soundEngine.play(HudSound.UI_TICK)
        viewModelScope.launch { preferences.setDisciplineMode(mode) }
    }

    fun setUploadCadenceDays(days: Int) {
        soundEngine.play(HudSound.UI_TICK)
        viewModelScope.launch { preferences.setUploadCadenceDays(days) }
    }

    fun generateCreatorDailyBrief() {
        val videos = creatorVideos.value
        val cadence = _uiState.value.settings.uploadCadenceDays
        val pipelineText = if (videos.isEmpty()) {
            "No videos tracked yet."
        } else {
            videos.take(8).joinToString("; ") { "${it.title} [${it.stage}, due=${it.dueDate.ifBlank { "unscheduled" }}]" }
        }
        val prompt = "Give me a practical, honest 3-point creator daily brief based on my current pipeline ($pipelineText) and upload cadence every $cadence days. Highlight today's top bottleneck without inventing numbers."
        setVisualMode(CoreVisualMode.MAYA, triggerShatter = false, speakActivation = false)
        sendCommand(prompt)
    }

    fun buildMemoryExportJson(): String {
        val root = JSONObject()
        root.put("system", "ITACHI_UNIFIED_MEMORY_EXPORT")
        root.put("exportedAt", System.currentTimeMillis())
        val memArr = JSONArray()
        allMemories.value.forEach { m ->
            memArr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("agentTag", m.agentTag)
                    .put("category", m.category)
                    .put("title", m.title)
                    .put("content", m.content)
                    .put("approved", m.approved)
            )
        }
        val vidArr = JSONArray()
        creatorVideos.value.forEach { v ->
            vidArr.put(
                JSONObject()
                    .put("id", v.id)
                    .put("title", v.title)
                    .put("stage", v.stage)
                    .put("sponsor", v.sponsor)
                    .put("dueDate", v.dueDate)
            )
        }
        root.put("memories", memArr)
        root.put("creatorPipeline", vidArr)
        return root.toString(2)
    }

    fun setGuardEnabled(enabled: Boolean) {
        soundEngine.play(if (enabled) HudSound.MECHA_LOCK else HudSound.UI_TICK, haptic = enabled)
        viewModelScope.launch {
            preferences.setGuardEnabled(enabled)
            if (!enabled) preferences.setBackgroundWakeEnabled(false)
        }
        val s = _uiState.value.settings
        if (enabled) {
            OrbitGuardService.start(getApplication(), s.visualMode.displayName, s.backgroundWakeEnabled, s.voiceLocaleTag)
            speakActivation("লাইভ গার্ড সার্ভিস চালু হয়েছে।", "Always-On Live Guard enabled.", updateNoticeAndReply = false)
        } else {
            OrbitGuardService.stop(getApplication())
            speakActivation("লাইভ গার্ড সার্ভিস বন্ধ করা হয়েছে।", "Live Guard stopped.", updateNoticeAndReply = false)
        }
        refreshPermissions()
    }

    fun setOnboardingCompleted(completed: Boolean) {
        viewModelScope.launch { preferences.setOnboardingCompleted(completed) }
    }

    fun setBackgroundWakeEnabled(enabled: Boolean) {
        soundEngine.play(if (enabled) HudSound.MECHA_LOCK else HudSound.UI_TICK, haptic = true)
        viewModelScope.launch {
            preferences.setBackgroundWakeEnabled(enabled)
            if (enabled) preferences.setGuardEnabled(true)
        }
        val s = _uiState.value.settings
        if (enabled) {
            OrbitGuardService.start(getApplication(), s.visualMode.displayName, true, s.voiceLocaleTag)
            speakActivation("ব্যাকগ্রাউন্ড ভয়েস ওয়েক চালু হয়েছে।", "Always-On Background Voice Wake enabled.")
        } else if (s.guardEnabled) {
            OrbitGuardService.start(getApplication(), s.visualMode.displayName, false, s.voiceLocaleTag)
            speakActivation("ব্যাকগ্রাউন্ড ভয়েস ওয়েক বিরতিতে রাখা হয়েছে।", "Background Voice Wake paused.")
        }
        refreshPermissions()
    }

    fun setDryRunEnabled(enabled: Boolean) {
        soundEngine.play(HudSound.UI_TICK, haptic = true)
        viewModelScope.launch { preferences.setDryRunEnabled(enabled) }
        speakActivation(
            textBn = if (enabled) "ড্রাই-রান সেফটি মোড চালু হয়েছে।" else "ড্রাই-রান সেফটি মোড বন্ধ করা হয়েছে।",
            textEn = if (enabled) "Dry-Run Safety Mode enabled." else "Dry-Run Safety Mode disabled.",
            updateNoticeAndReply = false
        )
    }

    fun runOpenSkydiveReadScreen() {
        val s = _uiState.value.settings
        if (s.dryRunEnabled) {
            val preview = "Dry-Run ON: open-skydive would read the active screen text and UI nodes now."
            _uiState.update { it.copy(lastAiReply = preview) }
            showNotice(preview)
            viewModelScope.launch {
                memoryRepository.recordAutomation("OPEN_SKYDIVE", "Read Active Screen", "Dry-Run preview", "DRY_RUN")
            }
            return
        }
        val summary = systemController.readScreenSummary()
        if (!summary.isNullOrBlank()) {
            soundEngine.play(HudSound.IRIS_ACTIVATE, haptic = true)
            _uiState.update { it.copy(lastAiReply = summary) }
            if (s.autoSpeakTts && !s.quietModeEnabled) {
                voiceEngine.speak(summary, s.visualMode, s.voiceLocaleTag, s.elevenLabsPreferred, skipPreChime = true)
            }
            showNotice("Screen read via open-skydive Accessibility engine.")
            viewModelScope.launch {
                memoryRepository.recordAutomation("OPEN_SKYDIVE", "Read Active Screen", summary.take(120), "EXECUTED")
            }
        } else {
            showNotice("Enable Accessibility Service first to read active screen.")
            permissionInspector.openAccessibilitySettings()
        }
    }

    fun runOpenSkydiveScrollDown() {
        val s = _uiState.value.settings
        if (s.dryRunEnabled) {
            showNotice("Dry-Run ON: open-skydive would perform a downward scroll gesture.")
            viewModelScope.launch {
                memoryRepository.recordAutomation("OPEN_SKYDIVE", "Scroll Demo", "Dry-Run preview: SCROLL DOWN", "DRY_RUN")
            }
            return
        }
        val ok = systemController.scrollScreen("DOWN")
        if (ok) {
            soundEngine.play(HudSound.UI_TICK, haptic = true)
            speakActivation("স্ক্রিন নিচে স্ক্রল করা হয়েছে।", "Scrolled down.", updateNoticeAndReply = false)
            viewModelScope.launch {
                memoryRepository.recordAutomation("OPEN_SKYDIVE", "Scroll Demo", "SCROLL DOWN", "EXECUTED")
            }
        } else {
            showNotice("Enable Accessibility Service first for screen scroll control.")
            permissionInspector.openAccessibilitySettings()
        }
    }

    fun toggleFloatingOrb(enabled: Boolean) {
        if (enabled && !permissionInspector.canDrawOverlays()) {
            showNotice("Grant Display Over Other Apps permission first.")
            permissionInspector.openOverlaySettings()
            return
        }
        viewModelScope.launch { preferences.setFloatingOrbEnabled(enabled) }
        if (enabled) {
            soundEngine.play(HudSound.OVERLAY_DEPLOY, haptic = true)
            val mode = _uiState.value.settings.visualMode
            val moodState = _uiState.value.agentMoods[mode] ?: AgentMoodState()
            FloatingOrbService.start(
                context = getApplication(),
                modeName = mode.displayName,
                emotionName = moodState.emotion.name,
                requiresApology = moodState.requiresApology
            )
            speakActivation(
                textBn = "ফ্লোটিং মিনি অর্ব চালু করা হয়েছে।",
                textEn = "Floating Mini-Orb deployed across apps."
            )
        } else {
            soundEngine.play(HudSound.UI_TICK)
            FloatingOrbService.stop(getApplication())
            speakActivation(
                textBn = "ফ্লোটিং মিনি অর্ব বন্ধ করা হয়েছে।",
                textEn = "Floating Mini-Orb closed."
            )
        }
        refreshPermissions()
    }

    // ==================== ROBOTIC SCREEN GUIDE (FLOATING ARROWS & RINGS + AUDIO) ====================

    fun startRoboticScreenGuide(goalQuery: String = "") {
        val ctx = getApplication<Application>()
        val isBn = _uiState.value.settings.voiceLocaleTag.startsWith("bn")
        val dm = ctx.resources.displayMetrics
        val targets = systemController.captureScreenTargets()
        val steps = RoboticGuidePlanner.buildLiveScreenGuideSteps(
            targets = targets,
            screenW = dm.widthPixels,
            screenH = dm.heightPixels,
            query = goalQuery,
            isBn = isBn
        )
        val first = steps.firstOrNull() ?: return

        soundEngine.play(HudSound.ROBOTIC_SCAN, haptic = true)
        val canOverlay = permissionInspector.canDrawOverlays()
        _uiState.update {
            it.copy(
                roboticGuide = RoboticGuideSession(
                    isActive = true,
                    query = goalQuery,
                    steps = steps,
                    currentIndex = 0,
                    overlayActive = canOverlay
                ),
                lastAiReply = first.instruction
            )
        }
        if (canOverlay) {
            RoboticGuideOverlayService.showStep(ctx, first, steps.size)
            soundEngine.play(HudSound.ROBOTIC_LOCK, haptic = true)
            showNotice("Robotic Arrow & Ring Guide projected (${steps.size} step targets).")
        } else {
            showNotice("Grant Display Over Apps to project floating robotic arrows across all screens.")
            permissionInspector.openOverlaySettings()
        }
        speakActiveRoboticStep()
        viewModelScope.launch {
            memoryRepository.recordAutomation(
                "IRIS",
                goalQuery.ifBlank { "Robotic Screen Guide" },
                "Projected ${steps.size} robotic guide target(s)",
                "EXECUTED"
            )
        }
    }

    fun projectGuideStepsOnScreen(steps: List<GuideStep>, query: String = "") {
        if (steps.isEmpty()) return
        val ctx = getApplication<Application>()
        val first = steps.first()
        val canOverlay = permissionInspector.canDrawOverlays()
        soundEngine.play(HudSound.ROBOTIC_LOCK, haptic = true)
        _uiState.update {
            it.copy(
                roboticGuide = RoboticGuideSession(
                    isActive = true,
                    query = query,
                    steps = steps,
                    currentIndex = 0,
                    overlayActive = canOverlay
                )
            )
        }
        if (canOverlay) {
            RoboticGuideOverlayService.showStep(ctx, first, steps.size)
        } else {
            permissionInspector.openOverlaySettings()
        }
        speakActiveRoboticStep()
    }

    fun stepRoboticGuide(delta: Int) {
        val session = _uiState.value.roboticGuide
        if (!session.isActive || session.steps.isEmpty()) return
        val nextIdx = (session.currentIndex + delta).coerceIn(0, session.steps.lastIndex)
        val step = session.steps[nextIdx]
        soundEngine.play(HudSound.ROBOTIC_STEP, haptic = true)
        _uiState.update {
            it.copy(
                roboticGuide = session.copy(currentIndex = nextIdx),
                lastAiReply = step.instruction
            )
        }
        if (session.overlayActive && permissionInspector.canDrawOverlays()) {
            RoboticGuideOverlayService.showStep(getApplication(), step, session.steps.size)
        }
        speakActiveRoboticStep()
    }

    fun speakActiveRoboticStep() {
        val step = _uiState.value.roboticGuide.activeStep ?: return
        val s = _uiState.value.settings
        if (s.autoSpeakTts && !s.quietModeEnabled) {
            voiceEngine.speak(
                text = step.instruction,
                mode = CoreVisualMode.IRIS,
                preferredLocaleTag = s.voiceLocaleTag,
                preferElevenLabs = s.elevenLabsPreferred,
                emotion = _uiState.value.agentMoods[CoreVisualMode.IRIS]?.emotion ?: AgentEmotion.CALM
            )
        }
    }

    fun playUiSound(sound: HudSound, haptic: Boolean = true) {
        soundEngine.play(sound, haptic = haptic)
    }

    fun inspectVisualGuideStep(step: GuideStep, speak: Boolean = true) {
        val s = _uiState.value.settings
        soundEngine.play(HudSound.ROBOTIC_STEP, haptic = true)
        _uiState.update { it.copy(statusNotice = "STEP ${step.stepNumber}: ${step.title}") }
        if (speak && s.autoSpeakTts && !s.quietModeEnabled && !isInsideSleepWindow(s)) {
            voiceEngine.speak(
                text = step.instruction,
                mode = CoreVisualMode.IRIS,
                preferredLocaleTag = s.voiceLocaleTag,
                preferElevenLabs = s.elevenLabsPreferred,
                emotion = _uiState.value.agentMoods[CoreVisualMode.IRIS]?.emotion ?: AgentEmotion.CALM,
                skipPreChime = true
            )
        }
    }

    fun dismissRoboticGuide() {
        RoboticGuideOverlayService.stop(getApplication())
        soundEngine.play(HudSound.UI_TICK)
        _uiState.update { it.copy(roboticGuide = RoboticGuideSession()) }
    }

    // ==================== 5-AGENT POWER SUITES (ITACHI / ULTRON / VENOM) ====================

    fun runItachiForensicAudit() {
        val s = _uiState.value.settings
        val perms = permissionInspector.inspectAll(
            guardServiceActive = s.guardEnabled,
            screenShareActive = _uiState.value.isScreenCaptureActive
        )
        val report = AgentPowerEngine.runItachiAudit(
            notifications = notifications.value,
            permissions = perms,
            dryRunEnabled = s.dryRunEnabled
        )
        soundEngine.play(HudSound.ITACHI_LOCK, haptic = true)
        val summary = if (s.voiceLocaleTag.startsWith("bn")) {
            "স্যার, ইটাচি ফরেনসিক স্ক্যান সম্পূর্ণ: সেফটি স্কোর ${report.safetyScore}/১০০, ${report.flaggedAlerts}টি সতর্কতা এবং ${report.activeShields}/${report.totalShields}টি শিল্ড সক্রিয়।"
        } else {
            "Sir, ITACHI forensic scan complete: safety score ${report.safetyScore}/100, ${report.flaggedAlerts} flagged alerts, ${report.activeShields}/${report.totalShields} shields armed."
        }
        _uiState.update {
            it.copy(
                permissions = perms,
                latestAuditReport = report,
                lastAiReply = summary
            )
        }
        if (s.hasVoiceApiKey && s.autoSpeakTts && !s.quietModeEnabled) {
            voiceEngine.speak(summary, CoreVisualMode.ITACHI, s.voiceLocaleTag, s.elevenLabsPreferred)
        }
        viewModelScope.launch {
            memoryRepository.recordAutomation(
                "ITACHI",
                "Forensic Scam & Permission Audit",
                "Score ${report.safetyScore}/100 • ${report.flaggedAlerts} alerts flagged",
                "EXECUTED"
            )
        }
    }

    fun dismissItachiAudit() {
        _uiState.update { it.copy(latestAuditReport = null) }
    }

    fun runUltronRoutine(routine: UltronRoutineId) {
        val s = _uiState.value.settings
        val taskId = UUID.randomUUID().toString()
        recordTaskTransition(taskId, routine.titleEn, "ULTRON", TaskState.RUNNING, routine.subtitle)
        soundEngine.play(HudSound.MECHA_LOCK, haptic = true)

        val trim = systemController.runMemoryTrimCycle()
        val tel = systemController.readTelemetry()
        when (routine) {
            UltronRoutineId.GAMING_OVERDRIVE -> {
                viewModelScope.launch { preferences.setQuietModeEnabled(true) }
            }
            UltronRoutineId.NIGHT_SHIELD -> {
                viewModelScope.launch { preferences.setQuietModeEnabled(true) }
                systemController.setDoNotDisturb(true)
                runItachiForensicAudit()
            }
            UltronRoutineId.CREATOR_STUDIO -> {
                viewModelScope.launch { preferences.setQuietModeEnabled(true) }
                generateCreatorDailyBrief()
            }
            UltronRoutineId.POWER_GOVERNOR -> {
                if (tel.batteryTempC >= 40f || tel.batteryPercent <= 25) {
                    systemController.openBatterySettings()
                }
            }
        }
        soundEngine.play(HudSound.BOOST_READY)
        val summary = if (s.voiceLocaleTag.startsWith("bn")) {
            "স্যার, আলট্রন '${routine.titleBn}' রুটিন চালু হয়েছে। RAM ${trim.afterRamPercent}%, ব্যাটারি ${tel.batteryPercent}% (${String.format(Locale.US, "%.1f", tel.batteryTempC)}°C)।"
        } else {
            "Sir, ULTRON ${routine.titleEn} complete. RAM ${trim.afterRamPercent}%, Battery ${tel.batteryPercent}% (${String.format(Locale.US, "%.1f", tel.batteryTempC)}°C)."
        }
        recordTaskTransition(taskId, routine.titleEn, "ULTRON", TaskState.SUCCEEDED, summary)
        _uiState.update {
            it.copy(
                telemetry = tel,
                isBoosted = true,
                lastAiReply = summary,
                statusNotice = "ULTRON executed ${routine.titleEn}."
            )
        }
        if (s.hasVoiceApiKey && s.autoSpeakTts && !s.quietModeEnabled && routine != UltronRoutineId.GAMING_OVERDRIVE) {
            voiceEngine.speak(summary, CoreVisualMode.ULTRON, s.voiceLocaleTag, s.elevenLabsPreferred)
        }
        viewModelScope.launch {
            memoryRepository.recordAutomation("ULTRON", routine.titleEn, summary, "EXECUTED")
        }
    }

    fun scanVenomCacheForConsent() {
        soundEngine.play(HudSound.VENOM_LOCK, haptic = true)
        val report = AgentPowerEngine.scanSafeCacheTargets(getApplication())
        _uiState.update {
            it.copy(
                pendingCacheReport = report,
                statusNotice = "VENOM found ${report.totalFiles} cache files (${report.formattedSize}) awaiting consent."
            )
        }
    }

    fun dismissVenomCacheDialog() {
        _uiState.update { it.copy(pendingCacheReport = null) }
    }

    fun confirmVenomCacheSweep() {
        val report = _uiState.value.pendingCacheReport ?: return
        val s = _uiState.value.settings
        _uiState.update { it.copy(pendingCacheReport = null) }

        if (s.dryRunEnabled) {
            val preview = "Dry-Run ON: VENOM would reclaim ${report.totalFiles} cache files (${report.formattedSize})."
            soundEngine.play(HudSound.UI_TICK)
            _uiState.update { it.copy(lastAiReply = preview, statusNotice = preview) }
            viewModelScope.launch {
                memoryRepository.recordAutomation("VENOM", "Safe Cache Sweep", preview, "DRY_RUN")
            }
            return
        }

        val (deleted, bytes) = AgentPowerEngine.executeSafeCacheSweep(getApplication())
        val reclaimedKb = bytes / 1024L
        soundEngine.play(HudSound.VENOM_ACTIVATE, haptic = true)
        val msg = if (s.voiceLocaleTag.startsWith("bn")) {
            "স্যার, ভেনম নিরাপদ ক্লিনআপ সম্পন্ন: $deleted টি টেম্প ফাইল (${reclaimedKb} KB) পরিষ্কার করা হয়েছে।"
        } else {
            "Sir, VENOM safe cache sweep complete: removed $deleted temp files (${reclaimedKb} KB reclaimed)."
        }
        _uiState.update { it.copy(lastAiReply = msg, statusNotice = msg) }
        if (s.hasVoiceApiKey && s.autoSpeakTts && !s.quietModeEnabled) {
            voiceEngine.speak(msg, CoreVisualMode.VENOM, s.voiceLocaleTag, s.elevenLabsPreferred)
        }
        viewModelScope.launch {
            memoryRepository.recordAutomation("VENOM", "Safe Cache Sweep", msg, "EXECUTED")
        }
    }

    fun runVenomMacro(preset: VenomMacroPreset) {
        val s = _uiState.value.settings
        val taskId = UUID.randomUUID().toString()
        if (s.dryRunEnabled) {
            val preview = "Dry-Run ON: VENOM macro '${preset.name}' (${preset.steps.size} steps) previewed."
            recordTaskTransition(taskId, preset.name, "VENOM", TaskState.BLOCKED, "Dry-Run preview")
            showNotice(preview)
            viewModelScope.launch {
                memoryRepository.recordAutomation("VENOM", preset.name, preview, "DRY_RUN")
            }
            return
        }
        if (!permissionInspector.isAccessibilityEnabled()) {
            showNotice("Enable Accessibility Service first so VENOM can run '${preset.name}'.")
            permissionInspector.openAccessibilitySettings()
            return
        }

        soundEngine.play(HudSound.VENOM_ACTIVATE, haptic = true)
        recordTaskTransition(taskId, preset.name, "VENOM", TaskState.RUNNING)
        viewModelScope.launch {
            var completed = 0
            val capturedTexts = mutableListOf<String>()
            // Bounded steps with ITACHI loop-safety pause
            for (step in preset.steps.take(6)) {
                val ok = when (step.action) {
                    "SCROLL_DOWN" -> systemController.scrollScreen("DOWN")
                    "SCROLL_UP" -> systemController.scrollScreen("UP")
                    "READ_SCREEN" -> {
                        val txt = systemController.readScreenSummary()
                        if (!txt.isNullOrBlank()) capturedTexts.add(txt)
                        !txt.isNullOrBlank()
                    }
                    "TAP_TEXT" -> step.arg.isNotBlank() && systemController.clickScreenText(step.arg)
                    else -> false
                }
                if (ok) completed++ else break
                delay(420L)
            }
            val resultSummary = if (capturedTexts.isNotEmpty()) {
                "VENOM '${preset.name}': $completed/${preset.steps.size} steps • ${capturedTexts.last().take(120)}"
            } else {
                "VENOM '${preset.name}': executed $completed/${preset.steps.size} Accessibility steps."
            }
            recordTaskTransition(
                taskId,
                preset.name,
                "VENOM",
                if (completed > 0) TaskState.SUCCEEDED else TaskState.FAILED,
                resultSummary
            )
            _uiState.update { it.copy(lastAiReply = resultSummary, statusNotice = resultSummary) }
            if (s.hasVoiceApiKey && s.autoSpeakTts && !s.quietModeEnabled) {
                voiceEngine.speak(resultSummary, CoreVisualMode.VENOM, s.voiceLocaleTag, s.elevenLabsPreferred)
            }
            memoryRepository.recordAutomation("VENOM", preset.name, resultSummary, if (completed > 0) "EXECUTED" else "FAILED")
        }
    }

    // ==================== SOCIAL AUTOMATION HUB ====================

    fun openSocialPlatform(platform: SocialPlatform) {
        val ok = SocialAutomationHub.openPlatform(getApplication(), platform)
        if (ok) {
            soundEngine.play(HudSound.UI_TICK, haptic = true)
            showNotice("Opened ${platform.displayName}.")
        } else {
            showNotice("Could not open ${platform.displayName}.")
        }
    }

    fun shareMediaToSocial(uri: Uri, mimeType: String, caption: String, platform: SocialPlatform) {
        val ok = SocialAutomationHub.shareMediaToPlatform(
            context = getApplication(),
            uri = uri,
            mimeType = mimeType,
            caption = caption,
            platform = platform
        )
        if (ok) {
            soundEngine.play(HudSound.BOOST_READY, haptic = true)
            showNotice("Ready to upload/post on ${platform.displayName} — tap Post inside app.")
            viewModelScope.launch {
                memoryRepository.recordAutomation("MAYA", "Upload to ${platform.displayName}", "Native share handoff ($mimeType)", "EXECUTED")
            }
        } else {
            showNotice("Could not share media to ${platform.displayName}.")
        }
    }

    fun sendSafeWhatsAppOrSms(recipientQuery: String, message: String, useSms: Boolean = false) {
        val ctx = getApplication<Application>()
        when (val check = SocialAutomationHub.verifyRecipient(ctx, recipientQuery)) {
            is ContactSendCheck.ExactSaved -> {
                val ok = if (useSms) {
                    SocialAutomationHub.openSmsDraft(ctx, check.contact.phoneNumber, message)
                } else {
                    SocialAutomationHub.openVerifiedWhatsAppMessage(ctx, check.contact.phoneNumber, message)
                }
                if (ok) {
                    soundEngine.play(HudSound.AI_COMPLETE, haptic = true)
                    showNotice("Verified saved contact: ${check.contact.displayName} (${check.contact.phoneNumber}).")
                } else {
                    showNotice("Could not open messaging app for ${check.contact.displayName}.")
                }
            }
            is ContactSendCheck.Ambiguous -> {
                soundEngine.play(HudSound.MAYA_POUT, haptic = true)
                _uiState.update {
                    it.copy(
                        pendingContactConsent = PendingContactConsent(
                            query = recipientQuery,
                            message = message,
                            useSms = useSms,
                            matches = check.matches,
                            isUnknown = false
                        )
                    )
                }
                showNotice("Multiple contacts match '$recipientQuery' — choose the exact person first.")
            }
            is ContactSendCheck.UnknownOrUnsaved -> {
                soundEngine.play(HudSound.ERROR_BUZZ, haptic = true)
                _uiState.update {
                    it.copy(
                        pendingContactConsent = PendingContactConsent(
                            query = recipientQuery,
                            message = message,
                            useSms = useSms,
                            matches = emptyList(),
                            isUnknown = true
                        )
                    )
                }
                showNotice("Unknown/unsaved contact '$recipientQuery' — confirm before sending.")
            }
        }
    }

    fun confirmPendingContactSend(phoneNumber: String) {
        val pending = _uiState.value.pendingContactConsent ?: return
        _uiState.update { it.copy(pendingContactConsent = null) }
        val ctx = getApplication<Application>()
        val ok = if (pending.useSms) {
            SocialAutomationHub.openSmsDraft(ctx, phoneNumber, pending.message)
        } else {
            SocialAutomationHub.openVerifiedWhatsAppMessage(ctx, phoneNumber, pending.message)
        }
        if (ok) {
            soundEngine.play(HudSound.AI_COMPLETE, haptic = true)
            showNotice("Opened verified draft for $phoneNumber.")
        } else {
            showNotice("Could not open messaging app.")
        }
    }

    fun dismissPendingContactConsent() {
        _uiState.update { it.copy(pendingContactConsent = null) }
    }

    fun announceAsyncCompletion(title: String, summary: String) {
        val s = _uiState.value.settings
        soundEngine.play(HudSound.BOOST_READY, haptic = true)
        showNotice("$title — $summary")
        if (s.autoSpeakTts && !s.quietModeEnabled) {
            voiceEngine.speak(
                text = summary,
                mode = s.visualMode,
                preferredLocaleTag = s.voiceLocaleTag,
                preferElevenLabs = s.elevenLabsPreferred,
                emotion = _uiState.value.activeEmotion
            )
        }
    }

    // ==================== EVI 1.0.4 WAKE DEMO, OFFLINE ENGINE, BACKUP, TRIGGERS & DIAGNOSTICS ====================

    private fun isInsideSleepWindow(s: OrbitSettings): Boolean {
        if (!s.sleepModeEnabled) return false
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        return if (s.sleepStartHour <= s.sleepEndHour) {
            hour in s.sleepStartHour until s.sleepEndHour
        } else {
            hour >= s.sleepStartHour || hour < s.sleepEndHour
        }
    }

    private fun handleOfflineCommand(
        intent: OfflineCommandIntent,
        rawText: String,
        mode: CoreVisualMode
    ): Boolean {
        val s = _uiState.value.settings
        val userMsg = CommsMessage(sender = MessageSender.USER, text = rawText, modeName = mode.displayName)
        fun postConfirmation(replyText: String, speak: Boolean = true) {
            _uiState.update { state ->
                state.copy(
                    aiState = AiCoreState.Success(replyText),
                    activeRoutingPath = "LOCAL ENGINE",
                    lastAiReply = replyText,
                    messages = state.messages + userMsg + CommsMessage(
                        sender = MessageSender.AI,
                        text = replyText,
                        modeName = mode.displayName
                    )
                )
            }
            if (speak && s.autoSpeakTts && !s.quietModeEnabled && !isInsideSleepWindow(s)) {
                voiceEngine.speak(
                    text = replyText,
                    mode = mode,
                    preferredLocaleTag = s.voiceLocaleTag,
                    preferElevenLabs = s.elevenLabsPreferred,
                    emotion = _uiState.value.activeEmotion,
                    skipPreChime = true
                )
            }
        }

        return when (intent) {
            is OfflineCommandIntent.OpenApp -> {
                val ok = launchAppByQuery(intent.query, postToComms = true, rawCommand = rawText)
                ok || true
            }
            is OfflineCommandIntent.SetTorch -> {
                setTorch(intent.enable)
                val reply = if (s.voiceLocaleTag.startsWith("bn")) {
                    if (intent.enable) "ফ্ল্যাশলাইট চালু করা হয়েছে।" else "ফ্ল্যাশলাইট বন্ধ করা হয়েছে।"
                } else {
                    if (intent.enable) "Flashlight turned ON." else "Flashlight turned OFF."
                }
                postConfirmation(reply, speak = false)
                true
            }
            is OfflineCommandIntent.SetAlarm -> {
                val ok = systemController.setAlarm(intent.hour, intent.minute, intent.label)
                val formatted = String.format(Locale.US, "%02d:%02d", intent.hour, intent.minute)
                postConfirmation(
                    if (ok) "Opening alarm setup for $formatted."
                    else "Could not open Alarm Clock app."
                )
                true
            }
            is OfflineCommandIntent.DialNumber -> {
                routeActionThroughSafetyEngine("CALL", intent.target, rawText, mode)
                true
            }
            is OfflineCommandIntent.SendSms -> {
                sendSafeWhatsAppOrSms(intent.target, intent.message, useSms = true)
                postConfirmation("Preparing SMS draft for ${intent.target}.")
                true
            }
            is OfflineCommandIntent.SetDnd -> {
                val ok = systemController.setDoNotDisturb(intent.enable)
                _uiState.update { it.copy(isDndOn = systemController.isDoNotDisturbActive()) }
                postConfirmation(
                    if (ok) "Do Not Disturb ${if (intent.enable) "enabled" else "disabled"}."
                    else "Please grant Do Not Disturb access in Access Center first."
                )
                true
            }
            OfflineCommandIntent.OpenWifiSettings -> {
                openSystemWifi()
                postConfirmation("Opening Wi-Fi settings.", speak = false)
                true
            }
            OfflineCommandIntent.OpenBluetoothSettings -> {
                openSystemBluetooth()
                postConfirmation("Opening Bluetooth settings.", speak = false)
                true
            }
            OfflineCommandIntent.OpenSoundSettings -> {
                val ok = systemController.openSoundSettings()
                postConfirmation(if (ok) "Opening Sound settings." else "Sound settings unavailable.")
                true
            }
            OfflineCommandIntent.OpenDisplaySettings -> {
                val ok = systemController.openDisplaySettings()
                postConfirmation(if (ok) "Opening Display settings." else "Display settings unavailable.")
                true
            }
            is OfflineCommandIntent.AdjustVolume -> {
                adjustMediaVolumeFromUi(intent.deltaSteps)
                val pct = systemController.getMediaVolumePercent()
                postConfirmation("Media volume set to $pct%.", speak = false)
                true
            }
            OfflineCommandIntent.TakeScreenshot -> {
                requestScreenshot()
                postConfirmation("Screenshot request dispatched.", speak = false)
                true
            }
            OfflineCommandIntent.ReadDeviceStatus -> {
                val tel = systemController.readTelemetry()
                val msg = if (s.voiceLocaleTag.startsWith("bn")) {
                    "ব্যাটারি ${tel.batteryPercent}% (${String.format(Locale.US, "%.1f°C", tel.batteryTempC)}), র‍্যাম ${tel.ramPercent}% এবং স্টোরেজ ${tel.storagePercent}% ব্যবহৃত হচ্ছে।"
                } else {
                    "Battery ${tel.batteryPercent}% (${String.format(Locale.US, "%.1f°C", tel.batteryTempC)}), RAM ${tel.ramPercent}% used, Storage ${tel.storagePercent}% used, Network ${if (_uiState.value.isOnline) tel.networkLabel else "OFFLINE"}."
                }
                postConfirmation(msg)
                true
            }
            OfflineCommandIntent.ReadInstalledAppsSummary -> {
                refreshDeviceInsights()
                val tel = systemController.readTelemetry()
                val insights = _uiState.value.deviceInsights
                val msg = DeviceInsightsCollector.buildSpokenPhoneAndAppReport(
                    isBn = s.voiceLocaleTag.startsWith("bn"),
                    telemetry = tel,
                    insights = insights
                )
                postConfirmation(msg)
                true
            }
            OfflineCommandIntent.TriggerMorningBriefing -> {
                runMorningBriefing()
                true
            }
            OfflineCommandIntent.OpenCamera -> {
                openSystemCamera()
                postConfirmation("Opening Camera.", speak = false)
                true
            }
            OfflineCommandIntent.OpenDiagnostics -> {
                _uiState.update { it.copy(openDiagnosticsNonce = it.openDiagnosticsNonce + 1) }
                postConfirmation("Opening Bug Hunter & Diagnostics panel.", speak = false)
                true
            }
            OfflineCommandIntent.RunMemoryBoost -> {
                triggerShatterBoost()
                true
            }
            OfflineCommandIntent.PerformLockScreen -> {
                requestLockScreen()
                true
            }
        }
    }

    fun launchAppByQuery(
        query: String,
        postToComms: Boolean = true,
        rawCommand: String = "Open $query"
    ): Boolean {
        val mode = _uiState.value.settings.visualMode
        val s = _uiState.value.settings
        val resolution = appLauncher.resolveApp(query)
        return when (resolution) {
            is AppLaunchResolution.Found -> {
                val launched = appLauncher.launchApp(resolution.app)
                val msg = localizedSpeech(
                    en = if (launched) "Opening ${resolution.app.appName}." else "Found ${resolution.app.appName} but failed to launch.",
                    bn = if (launched) "${resolution.app.appName} খোলা হচ্ছে।" else "${resolution.app.appName} খোলা যায়নি।",
                    hi = if (launched) "${resolution.app.appName} खोल रहे हैं।" else "${resolution.app.appName} नहीं खुल सका।"
                )
                val uiNotice = if (launched) "Opening ${resolution.app.appName}." else "Could not launch ${resolution.app.appName}."
                DiagnosticLogBuffer.recordInfo("AppLauncher", "Resolved '$query' -> ${resolution.app.appName} (conf=${resolution.confidence})")
                if (launched) soundEngine.play(HudSound.APP_WARP_LAUNCH, haptic = true) else soundEngine.play(HudSound.ERROR_BUZZ)
                if (postToComms) {
                    _uiState.update { st ->
                        st.copy(
                            lastAiReply = msg,
                            aiState = AiCoreState.Success(msg),
                            statusNotice = uiNotice,
                            messages = st.messages +
                                CommsMessage(sender = MessageSender.USER, text = rawCommand, modeName = mode.displayName) +
                                CommsMessage(sender = MessageSender.AI, text = msg, modeName = mode.displayName)
                        )
                    }
                } else {
                    showNotice(uiNotice)
                }
                if (launched && s.hasVoiceApiKey && s.autoSpeakTts && !s.quietModeEnabled) {
                    voiceEngine.speak(
                        text = msg,
                        mode = mode,
                        preferredLocaleTag = s.voiceLocaleTag,
                        preferElevenLabs = s.elevenLabsPreferred,
                        emotion = _uiState.value.activeEmotion,
                        skipPreChime = true
                    )
                }
                viewModelScope.launch {
                    memoryRepository.recordAutomation(mode.displayName, rawCommand, msg, if (launched) "EXECUTED" else "FAILED")
                }
                launched
            }
            is AppLaunchResolution.NotInstalled -> {
                val sugText = if (resolution.suggestions.isNotEmpty()) {
                    " Closest installed: ${resolution.suggestions.joinToString(", ") { it.appName }}."
                } else ""
                val msg = "App '$query' is not installed on this device.$sugText"
                DiagnosticLogBuffer.recordWarn("AppLauncher", msg)
                soundEngine.play(HudSound.ERROR_BUZZ)
                if (postToComms) {
                    _uiState.update { st ->
                        st.copy(
                            lastAiReply = msg,
                            aiState = AiCoreState.Error(msg),
                            statusNotice = msg,
                            messages = st.messages +
                                CommsMessage(sender = MessageSender.USER, text = rawCommand, modeName = mode.displayName) +
                                CommsMessage(sender = MessageSender.AI, text = msg, modeName = mode.displayName, isError = true)
                        )
                    }
                } else {
                    showNotice(msg)
                }
                if (s.hasVoiceApiKey && s.autoSpeakTts && !s.quietModeEnabled) {
                    voiceEngine.speak(
                        text = msg,
                        mode = mode,
                        preferredLocaleTag = s.voiceLocaleTag,
                        preferElevenLabs = s.elevenLabsPreferred,
                        emotion = _uiState.value.activeEmotion,
                        skipPreChime = true
                    )
                }
                false
            }
        }
    }

    fun replayWakeUpDemo() {
        val s = _uiState.value.settings
        val mode = s.visualMode
        val greeting = when (s.greetingStyle) {
            GreetingStyle.FRIENDLY -> localizedSpeech(
                en = "Hello ${s.callSign}, ${mode.displayName} is awake and ready to help.",
                bn = "হ্যালো ${s.callSign}, ${mode.displayName} কোর প্রস্তুত। বলুন কীভাবে সাহায্য করতে পারি?",
                hi = "नमस्ते ${s.callSign}, ${mode.displayName} कोर तैयार है। बताइए मैं कैसे मदद कर सकता हूँ?"
            )
            GreetingStyle.DIRECT -> "${s.callSign}, ${mode.displayName} online."
            GreetingStyle.FORMAL -> "Greetings ${s.callSign}. ${mode.displayName} diagnostics nominal."
            GreetingStyle.CUSTOM -> "Welcome back ${s.callSign}. ${mode.activatedPhraseFor(s.voiceLocaleTag)}"
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isWakeChimeActive = true,
                    replayBootNonce = it.replayBootNonce + 1,
                    lastAiReply = greeting,
                    statusNotice = if (s.hasVoiceApiKey) {
                        "Replaying ${mode.displayName} wake-up animation & voice."
                    } else {
                        "Wake-up animation & chime replayed — add API key in Access Center to speak on activation."
                    }
                )
            }
            soundEngine.play(HudSound.WAKE_CHIME, haptic = true, volumeScale = 0.94f)
            if (s.hasVoiceApiKey && s.autoSpeakTts && !s.quietModeEnabled) {
                voiceEngine.speak(
                    text = greeting,
                    mode = mode,
                    preferredLocaleTag = s.voiceLocaleTag,
                    preferElevenLabs = s.elevenLabsPreferred,
                    initialDelayMs = 450L,
                    emotion = _uiState.value.activeEmotion,
                    skipPreChime = true
                )
            }
            delay(1800L)
            _uiState.update { it.copy(isWakeChimeActive = false) }
        }
    }

    fun toggleCorePause() {
        val next = !_uiState.value.isCorePaused
        if (next) {
            voiceEngine.stopSpeaking()
            voiceEngine.stopListening()
        }
        soundEngine.play(HudSound.UI_TICK, haptic = true)
        _uiState.update { it.copy(isCorePaused = next) }
        speakActivation(
            textBn = if (next) "কোর অ্যানিমেশন পজ করা হয়েছে।" else "কোর অ্যানিমেশন পুনরায় চালু হয়েছে।",
            textEn = if (next) "Orb animation paused." else "Orb animation resumed.",
            updateNoticeAndReply = false
        )
    }

    private fun speakActivation(
        textBn: String,
        textEn: String,
        mode: CoreVisualMode = _uiState.value.settings.visualMode,
        delayMs: Long = 0L,
        updateNoticeAndReply: Boolean = true,
        textHi: String = textEn
    ) {
        val s = _uiState.value.settings
        val spokenMsg = localizedSpeech(en = textEn, bn = textBn, hi = textHi)
        val noticeLine = if (!s.hasVoiceApiKey) {
            "$textEn (Add Gemini or ElevenLabs API key in Access Center for voice readout)"
        } else textEn
        if (updateNoticeAndReply) {
            _uiState.update { it.copy(statusNotice = noticeLine, lastAiReply = spokenMsg) }
        } else {
            showNotice(noticeLine)
        }
        if (s.hasVoiceApiKey && s.autoSpeakTts && !s.quietModeEnabled && !isInsideSleepWindow(s)) {
            voiceEngine.speak(
                text = spokenMsg,
                mode = mode,
                preferredLocaleTag = s.voiceLocaleTag,
                preferElevenLabs = s.elevenLabsPreferred,
                initialDelayMs = delayMs,
                emotion = _uiState.value.agentMoods[mode]?.emotion ?: AgentEmotion.CALM,
                skipPreChime = true
            )
        }
    }

    fun refreshPhoneControlStates() {
        val tel = systemController.readTelemetry()
        val dnd = systemController.isDoNotDisturbActive()
        val ringer = systemController.getRingerModeLabel()
        val vol = systemController.getMediaVolumePercent()
        val brt = systemController.getCurrentBrightnessPercent()
        _uiState.update {
            it.copy(
                telemetry = tel,
                isDndOn = dnd,
                ringerModeLabel = ringer,
                mediaVolumePercent = vol,
                brightnessPercent = brt
            )
        }
    }

    fun refreshDeviceInsights() {
        val apps = appLauncher.getInstalledLauncherApps()
        val insights = insightsCollector.readInsights(latestSteps)
        val dnd = systemController.isDoNotDisturbActive()
        val ringer = systemController.getRingerModeLabel()
        val vol = systemController.getMediaVolumePercent()
        val brt = systemController.getCurrentBrightnessPercent()
        _uiState.update {
            it.copy(
                deviceInsights = insights,
                installedApps = apps,
                isDndOn = dnd,
                ringerModeLabel = ringer,
                mediaVolumePercent = vol,
                brightnessPercent = brt
            )
        }
    }

    fun toggleDndFromUi() {
        systemController.toggleDoNotDisturb().onSuccess { enabled ->
            soundEngine.play(if (enabled) HudSound.MECHA_LOCK else HudSound.UI_TICK, haptic = true)
            _uiState.update { it.copy(isDndOn = enabled) }
            speakActivation(
                textBn = if (enabled) "ডু নট ডিস্টার্ব চালু হয়েছে।" else "ডু নট ডিস্টার্ব বন্ধ করা হয়েছে।",
                textEn = if (enabled) "Do Not Disturb enabled." else "Do Not Disturb disabled."
            )
        }.onFailure {
            soundEngine.play(HudSound.ERROR_BUZZ, haptic = true)
            speakActivation(
                textBn = "ডু নট ডিস্টার্ব পরিবর্তনের জন্য অনুগ্রহ করে পারমিশন দিন।",
                textEn = "Please grant Do Not Disturb permission first."
            )
            permissionInspector.openDndPolicySettings()
        }
    }

    fun toggleRingerFromUi() {
        systemController.toggleRingerSilentOrNormal().onSuccess { label ->
            soundEngine.play(HudSound.UI_TICK, haptic = true)
            _uiState.update { it.copy(ringerModeLabel = label) }
            val bnLabel = when (label) {
                "VIBRATE" -> "ভাইব্রেট"
                "SILENT" -> "সাইলেন্ট"
                else -> "রিং"
            }
            speakActivation(
                textBn = "রিঙ্গার মোড $bnLabel-এ সেট হয়েছে।",
                textEn = "Ringer mode set to $label."
            )
        }.onFailure {
            soundEngine.play(HudSound.ERROR_BUZZ, haptic = true)
            speakActivation(
                textBn = "রিঙ্গার পরিবর্তনের জন্য ডু নট ডিস্টার্ব পারমিশন দিন।",
                textEn = "Grant Do Not Disturb permission to switch ringer mode."
            )
            permissionInspector.openDndPolicySettings()
        }
    }

    fun adjustMediaVolumeFromUi(deltaSteps: Int) {
        val pct = systemController.adjustMediaVolume(deltaSteps)
        soundEngine.play(HudSound.UI_TICK, haptic = true)
        _uiState.update { it.copy(mediaVolumePercent = pct) }
        speakActivation(
            textBn = "মিডিয়া ভলিউম $pct শতাংশ।",
            textEn = "Media volume $pct percent.",
            updateNoticeAndReply = false
        )
    }

    fun cycleBrightnessFromUi() {
        if (!permissionInspector.canWriteSystemSettings()) {
            soundEngine.play(HudSound.ERROR_BUZZ, haptic = true)
            speakActivation(
                textBn = "ব্রাইটনেস কন্ট্রোলের জন্য Write Settings পারমিশন দিন।",
                textEn = "Grant Write System Settings permission for brightness control."
            )
            permissionInspector.openWriteSettings()
            return
        }
        val current = systemController.getCurrentBrightnessPercent()
        val next = when {
            current < 45 -> 65
            current < 85 -> 100
            else -> 30
        }
        if (systemController.setScreenBrightnessPercent(next)) {
            soundEngine.play(HudSound.UI_TICK, haptic = true)
            _uiState.update { it.copy(brightnessPercent = next) }
            speakActivation(
                textBn = "স্ক্রিন ব্রাইটনেস $next শতাংশ।",
                textEn = "Screen brightness $next percent.",
                updateNoticeAndReply = false
            )
        }
    }

    fun openSystemWifi() {
        if (systemController.openWifiSettings()) {
            soundEngine.play(HudSound.SCIENTIFIC_OPEN, haptic = true)
            speakActivation("ওয়াইফাই সেটিংস খোলা হচ্ছে।", "Opening Wi-Fi settings.", updateNoticeAndReply = false)
        }
    }

    fun openSystemBluetooth() {
        if (systemController.openBluetoothSettings()) {
            soundEngine.play(HudSound.SCIENTIFIC_OPEN, haptic = true)
            speakActivation("ব্লুটুথ সেটিংস খোলা হচ্ছে।", "Opening Bluetooth settings.", updateNoticeAndReply = false)
        }
    }

    fun openSystemAlarms() {
        if (systemController.openClockAlarms()) {
            soundEngine.play(HudSound.SCIENTIFIC_OPEN, haptic = true)
            speakActivation("অ্যালার্ম অ্যাপ খোলা হচ্ছে।", "Opening Clock alarms.", updateNoticeAndReply = false)
        }
    }

    fun openSystemCamera() {
        if (systemController.openCamera()) {
            soundEngine.play(HudSound.IRIS_ACTIVATE, haptic = true)
            speakActivation("ক্যামেরা খোলা হচ্ছে।", "Opening Camera.", updateNoticeAndReply = false)
        }
    }

    fun openSystemSettingsHome() {
        if (systemController.openSystemSettingsHome()) {
            soundEngine.play(HudSound.SCIENTIFIC_OPEN, haptic = true)
            speakActivation("ফোন সেটিংস খোলা হচ্ছে।", "Opening phone settings.", updateNoticeAndReply = false)
        }
    }

    fun launchInstalledApp(entry: InstalledAppEntry) {
        val launched = appLauncher.launchApp(entry)
        val mode = _uiState.value.settings.visualMode
        if (launched) {
            soundEngine.play(HudSound.APP_WARP_LAUNCH, haptic = true)
            speakActivation(
                textBn = "${entry.appName} খোলা হচ্ছে।",
                textEn = "Opening ${entry.appName}.",
                textHi = "${entry.appName} खोल रहे हैं।"
            )
        } else {
            soundEngine.play(HudSound.ERROR_BUZZ, haptic = true)
            showNotice("Could not launch ${entry.appName}.")
        }
        viewModelScope.launch {
            memoryRepository.recordAutomation(
                mode.displayName,
                "App Hub: ${entry.appName}",
                "Launched ${entry.appName}",
                if (launched) "EXECUTED" else "FAILED"
            )
        }
    }

    fun speakPhoneAndAppInsights() {
        refreshDeviceInsights()
        val s = _uiState.value.settings
        val tel = systemController.readTelemetry()
        val insights = _uiState.value.deviceInsights
        val report = DeviceInsightsCollector.buildSpokenPhoneAndAppReport(
            isBn = s.voiceLocaleTag.startsWith("bn"),
            telemetry = tel,
            insights = insights
        )
        soundEngine.play(HudSound.IRIS_ACTIVATE, haptic = true)
        _uiState.update { it.copy(lastAiReply = report, statusNotice = report) }
        if (!s.quietModeEnabled) {
            voiceEngine.speak(
                text = report,
                mode = s.visualMode,
                preferredLocaleTag = s.voiceLocaleTag,
                preferElevenLabs = s.elevenLabsPreferred,
                emotion = _uiState.value.activeEmotion,
                skipPreChime = true
            )
        }
    }

    fun runMorningBriefing() {
        val s = _uiState.value.settings
        val tel = systemController.readTelemetry()
        val w = _uiState.value.weather
        val tasksDue = scheduledTasks.value.count { it.enabled }
        val insights = insightsCollector.readInsights(latestSteps)
        val weatherPart = if (w.isLoaded) {
            "Weather in ${w.locationLabel} is ${w.tempC}°C (${w.conditionEn})."
        } else {
            "Weather sync pending."
        }
        val stepPart = insights.stepCountToday?.let { "Steps today: $it." } ?: ""
        val briefing = "Good morning ${s.callSign}. $weatherPart Battery is ${tel.batteryPercent}%. You have $tasksDue active scheduled task(s). $stepPart"
        _uiState.update { st ->
            st.copy(
                deviceInsights = insights,
                lastAiReply = briefing,
                aiState = AiCoreState.Success(briefing),
                messages = st.messages + CommsMessage(
                    sender = MessageSender.AI,
                    text = briefing,
                    modeName = s.visualMode.displayName
                )
            )
        }
        if (s.autoSpeakTts && !s.quietModeEnabled && !isInsideSleepWindow(s)) {
            voiceEngine.speak(briefing, s.visualMode, s.voiceLocaleTag, s.elevenLabsPreferred, emotion = _uiState.value.activeEmotion)
        }
    }

    private fun handleDeviceTrigger(event: DeviceTriggerEvent) {
        val s = _uiState.value.settings
        val sleepSilent = isInsideSleepWindow(s)
        when (event) {
            is DeviceTriggerEvent.ChargerChanged -> {
                val msg = if (event.connected) "Charger connected." else "Charger disconnected."
                DiagnosticLogBuffer.recordInfo("Trigger", msg)
                showNotice(msg)
                if (s.autoSpeakTts && !s.quietModeEnabled && !sleepSilent) {
                    voiceEngine.speak(msg, s.visualMode, s.voiceLocaleTag, s.elevenLabsPreferred)
                }
            }
            is DeviceTriggerEvent.BluetoothChanged -> {
                val msg = if (event.connected) {
                    "Bluetooth connected: ${event.deviceName}"
                } else {
                    "Bluetooth disconnected: ${event.deviceName}"
                }
                DiagnosticLogBuffer.recordInfo("Trigger", msg)
                showNotice(msg)
                if (s.autoSpeakTts && !s.quietModeEnabled && !sleepSilent) {
                    voiceEngine.speak(msg, s.visualMode, s.voiceLocaleTag, s.elevenLabsPreferred)
                }
            }
            DeviceTriggerEvent.ShakeDetected -> {
                DiagnosticLogBuffer.recordInfo("Trigger", "Shake gesture detected")
                soundEngine.play(HudSound.WAKE_CHIME, haptic = true)
                viewModelScope.launch {
                    _uiState.update { it.copy(isWakeChimeActive = true) }
                    delay(1200L)
                    _uiState.update { it.copy(isWakeChimeActive = false) }
                }
                val hasMic = ContextCompat.checkSelfPermission(
                    getApplication(),
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (hasMic) {
                    startVoiceInput()
                } else {
                    showNotice("Shake detected — grant Microphone permission for hands-free voice.")
                }
            }
        }
    }

    fun createScheduledTask(
        title: String,
        type: ScheduledTaskType,
        target: String,
        payload: String,
        delayMinutes: Int,
        repeatDaily: Boolean
    ) {
        viewModelScope.launch {
            val triggerAt = System.currentTimeMillis() + delayMinutes.coerceAtLeast(1) * 60_000L
            val entity = ScheduledTaskEntity(
                title = title,
                taskType = type.name,
                target = target,
                payload = payload,
                triggerAtMillis = triggerAt,
                repeatDaily = repeatDaily,
                enabled = true
            )
            val savedId = memoryRepository.saveScheduledTask(entity)
            val saved = entity.copy(id = savedId)
            AutomationScheduler.scheduleTask(getApplication(), saved)
            soundEngine.play(HudSound.AI_COMPLETE, haptic = true)
            showNotice("Scheduled '${saved.title}' in $delayMinutes min.")
        }
    }

    fun toggleScheduledTask(task: ScheduledTaskEntity) {
        viewModelScope.launch {
            val nextEnabled = !task.enabled
            memoryRepository.toggleScheduledTask(task)
            if (nextEnabled) {
                AutomationScheduler.scheduleTask(getApplication(), task.copy(enabled = true))
            } else {
                AutomationScheduler.cancelTask(getApplication(), task.id)
            }
        }
    }

    fun deleteScheduledTask(task: ScheduledTaskEntity) {
        viewModelScope.launch {
            AutomationScheduler.cancelTask(getApplication(), task.id)
            memoryRepository.deleteScheduledTask(task)
            showNotice("Scheduled task removed.")
        }
    }

    fun exportBackupZip(uri: Uri, passphrase: String) {
        viewModelScope.launch {
            runCatching {
                val bytes = BackupArchiveManager.exportZipBytes(
                    memories = allMemories.value,
                    videos = creatorVideos.value,
                    tasks = scheduledTasks.value,
                    passphrase = passphrase
                )
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                } ?: error("Cannot open destination URI")
                bytes.size
            }.onSuccess { sizeBytes ->
                soundEngine.play(HudSound.AI_COMPLETE, haptic = true)
                DiagnosticLogBuffer.recordInfo("Backup", "Exported ZIP backup (${sizeBytes / 1024} KB)")
                showNotice("ZIP backup saved (${(sizeBytes / 1024).coerceAtLeast(1)} KB).")
            }.onFailure { err ->
                soundEngine.play(HudSound.ERROR_BUZZ)
                DiagnosticLogBuffer.recordError("Backup", "ZIP export failed", err)
                showNotice("Backup export failed: ${err.localizedMessage}")
            }
        }
    }

    fun importBackupZip(uri: Uri, passphrase: String) {
        viewModelScope.launch {
            runCatching {
                val bytes = getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Cannot read backup URI")
                val parsed = BackupArchiveManager.parseZipBytes(bytes, passphrase)
                val memCount = memoryRepository.importMemories(parsed.memories)
                var vidCount = 0
                parsed.videos.forEach { v ->
                    val stage = runCatching { CreatorVideoStage.valueOf(v.stage) }.getOrDefault(CreatorVideoStage.IDEA)
                    memoryRepository.saveCreatorVideo(v.title, v.sponsor, v.dueDate, v.notes, stage)
                    vidCount++
                }
                var taskCount = 0
                parsed.tasks.forEach { t ->
                    val type = runCatching { ScheduledTaskType.valueOf(t.taskType) }.getOrDefault(ScheduledTaskType.BIRTHDAY)
                    val entity = ScheduledTaskEntity(
                        title = t.title,
                        taskType = type.name,
                        target = t.target,
                        payload = t.payload,
                        triggerAtMillis = t.triggerAtMillis,
                        repeatDaily = t.repeatDaily,
                        enabled = t.enabled
                    )
                    val savedId = memoryRepository.saveScheduledTask(entity)
                    val saved = entity.copy(id = savedId)
                    if (saved.enabled && saved.triggerAtMillis > System.currentTimeMillis()) {
                        AutomationScheduler.scheduleTask(getApplication(), saved)
                    }
                    taskCount++
                }
                Triple(memCount, vidCount, taskCount)
            }.onSuccess { (m, v, t) ->
                soundEngine.play(HudSound.BOOST_READY, haptic = true)
                DiagnosticLogBuffer.recordInfo("Backup", "Restored $m memories, $v videos, $t tasks")
                showNotice("Restored $m memories, $v videos, $t tasks.")
            }.onFailure { err ->
                soundEngine.play(HudSound.ERROR_BUZZ)
                DiagnosticLogBuffer.recordError("Backup", "ZIP import failed", err)
                showNotice("Backup restore failed: ${err.localizedMessage}")
            }
        }
    }

    fun clearAppCache() {
        val freed = DiagnosticLogBuffer.clearAppCache(getApplication())
        soundEngine.play(HudSound.UI_TICK, haptic = true)
        showNotice("Cleared ${freed / 1024} KB app cache.")
    }

    fun resetTtsQueue() {
        voiceEngine.resetQueue()
        soundEngine.play(HudSound.UI_TICK)
        showNotice("TTS speech queue and audio focus reset.")
    }

    fun buildDiagnosticsText(): String = DiagnosticLogBuffer.buildExportReport()

    fun clearDiagnostics() {
        DiagnosticLogBuffer.clearBuffer()
        showNotice("Diagnostic buffer cleared.")
    }

    fun setGreetingStyle(style: GreetingStyle) {
        soundEngine.play(HudSound.UI_TICK)
        viewModelScope.launch { preferences.setGreetingStyle(style) }
    }

    fun setPlayChimeBeforeTts(enabled: Boolean) {
        soundEngine.play(HudSound.UI_TICK)
        viewModelScope.launch { preferences.setPlayChimeBeforeTts(enabled) }
    }

    fun setTtsInterruptOnNewCommand(enabled: Boolean) {
        soundEngine.play(HudSound.UI_TICK)
        viewModelScope.launch { preferences.setTtsInterruptOnNewCommand(enabled) }
    }

    fun setTtsSpeechRate(rate: Float) {
        viewModelScope.launch { preferences.setTtsSpeechRate(rate) }
    }

    fun setTtsSpeechPitch(pitch: Float) {
        viewModelScope.launch { preferences.setTtsSpeechPitch(pitch) }
    }

    fun setCallFocusStopAndRelease(enabled: Boolean) {
        soundEngine.play(HudSound.UI_TICK)
        viewModelScope.launch { preferences.setCallFocusStopAndRelease(enabled) }
    }

    fun setMediaFocusPause(pause: Boolean) {
        soundEngine.play(HudSound.UI_TICK)
        viewModelScope.launch { preferences.setMediaFocusPause(pause) }
    }

    fun setWaveformControls(sizeDp: Float, strokeDp: Float, speed: Float) {
        viewModelScope.launch { preferences.setWaveformControls(sizeDp, strokeDp, speed) }
    }

    fun setThemeSurfacePreset(preset: ThemeSurfacePreset) {
        soundEngine.play(HudSound.UI_TICK, haptic = true)
        viewModelScope.launch { preferences.setThemeSurfacePreset(preset) }
        speakActivation(
            textBn = "${preset.label} থিম চালু হয়েছে।",
            textEn = "Theme preset set to ${preset.label}.",
            updateNoticeAndReply = false
        )
    }

    fun setAppIconPreset(preset: AppIconPreset) {
        val ok = AppIconSwitcher.applyPreset(getApplication(), preset)
        if (ok) {
            soundEngine.play(HudSound.BOOST_READY, haptic = true)
            viewModelScope.launch { preferences.setAppIconPreset(preset.id) }
            speakActivation(
                textBn = "অ্যাপ আইকন ${preset.label}-এ পরিবর্তন করা হয়েছে।",
                textEn = "Launcher icon switched to ${preset.label}.",
                updateNoticeAndReply = false
            )
        } else {
            showNotice("Could not switch launcher icon.")
        }
    }

    fun setAutomationTriggers(charger: Boolean, bluetooth: Boolean, shake: Boolean) {
        soundEngine.play(HudSound.UI_TICK)
        viewModelScope.launch { preferences.setAutomationTriggers(charger, bluetooth, shake) }
    }

    fun setSleepMode(enabled: Boolean, startHour: Int, endHour: Int, repeatCall: Boolean) {
        soundEngine.play(HudSound.UI_TICK)
        viewModelScope.launch { preferences.setSleepMode(enabled, startHour, endHour, repeatCall) }
        speakActivation(
            textBn = if (enabled) "স্লিপ মোড চালু হয়েছে।" else "স্লিপ মোড বন্ধ করা হয়েছে।",
            textEn = if (enabled) "Sleep Mode enabled ($startHour:00–$endHour:00)." else "Sleep Mode disabled.",
            updateNoticeAndReply = false
        )
    }

    fun setDrivingMode(enabled: Boolean, autoReply: String) {
        soundEngine.play(HudSound.UI_TICK)
        viewModelScope.launch { preferences.setDrivingMode(enabled, autoReply) }
        speakActivation(
            textBn = if (enabled) "ড্রাইভিং মোড চালু হয়েছে।" else "ড্রাইভিং মোড বন্ধ করা হয়েছে।",
            textEn = if (enabled) "Driving Mode enabled." else "Driving Mode disabled.",
            updateNoticeAndReply = false
        )
    }

    fun setAccessPin(pin: String) {
        soundEngine.play(HudSound.UI_TICK, haptic = true)
        viewModelScope.launch { preferences.setAccessPin(pin) }
        showNotice(if (pin.isBlank()) "Access PIN cleared." else "Access PIN updated.")
    }

    fun verifyAccessPin(pin: String): Boolean {
        val hash = _uiState.value.settings.accessPinHash
        if (hash.isBlank()) return true
        return OrbitPreferences.hashPin(pin) == hash
    }

    fun openExternalUrl(url: String) {
        if (!systemController.openBrowserUrl(url)) {
            showNotice("Could not open link.")
        }
    }

    fun previewSound(sound: HudSound) = soundEngine.play(sound, haptic = true)
    fun showNotice(message: String) = _uiState.update { it.copy(statusNotice = message) }
    fun clearComms() {
        chatHistory.clear()
        plainHistory.clear()
        _uiState.update { it.copy(messages = emptyList(), aiState = AiCoreState.Idle, latestSearchCards = emptyList()) }
    }

    // ==================== DATA & API HUB + SOCIAL MANAGER ACTIONS ====================

    private suspend fun handleAgentHubTaskHook(
        rawText: String,
        lower: String
    ): Pair<String, List<SearchIntelCard>>? {
        // 1. Social media posting request via AI Agent
        val isSocialPublishPrompt = listOf(
            "post to facebook", "post on facebook", "publish on facebook",
            "post to instagram", "post on instagram", "publish on instagram",
            "publish to meta", "social post", "schedule post"
        ).any { it in lower }
        if (isSocialPublishPrompt) {
            val readinessMsg = apiHubService.checkTaskReadiness(AgentHubTask.META_SOCIAL_POST)
            if (readinessMsg != null) {
                return readinessMsg to emptyList()
            }
            val targetPlat = when {
                "facebook" in lower && "instagram" !in lower -> com.example.core.SocialTargetPlatform.FACEBOOK
                "instagram" in lower && "facebook" !in lower -> com.example.core.SocialTargetPlatform.INSTAGRAM
                else -> com.example.core.SocialTargetPlatform.BOTH
            }
            val cleanedCaption = rawText
                .replace(Regex("^(?:post|publish|create social post)\\s+(?:to|on)\\s+(?:facebook|instagram|meta)\\s*:?\\s*", RegexOption.IGNORE_CASE), "")
                .trim()
                .ifBlank { rawText }
            val saved = apiHubService.saveSocialDraft(
                SocialPostDraft(caption = cleanedCaption, platform = targetPlat, statusLabel = "AGENT DRAFT")
            )
            return ("Saved a ${targetPlat.label} draft in Data & API Hub → Social Manager: \"${saved.caption.take(80)}\". Open the API HUB tab to review preview and tap Publish Now.") to emptyList()
        }

        // 2. YouTube Data API lookup
        val isYouTubeApiPrompt = listOf(
            "youtube lookup", "search youtube", "find youtube", "youtube video", "youtube channel", "youtube data"
        ).any { it in lower }
        if (isYouTubeApiPrompt) {
            val readinessMsg = apiHubService.checkTaskReadiness(AgentHubTask.YOUTUBE_LOOKUP)
            if (readinessMsg != null) return readinessMsg to emptyList()
            val query = rawText.replace(Regex("youtube(?:\\s+data|\\s+lookup|\\s+search)?", RegexOption.IGNORE_CASE), "").trim().ifBlank { rawText }
            val res = apiHubService.executeYouTubeLookup(query)
            return res.fold(
                onSuccess = { cards ->
                    if (cards.isEmpty()) {
                        "YouTube Data API v3 returned no matching videos for \"$query\"." to emptyList()
                    } else {
                        val summary = cards.take(3).joinToString("\n") {
                            "• ${it.title} (${it.bullets.firstOrNull().orEmpty()})"
                        }
                        "YouTube Data API results for \"$query\":\n$summary" to cards
                    }
                },
                onFailure = { err -> (err.message ?: "YouTube Data API lookup failed.") to emptyList() }
            )
        }

        // 3. Explicit Google Custom Search API call
        if ("custom search" in lower || "search api" in lower) {
            val readinessMsg = apiHubService.checkTaskReadiness(AgentHubTask.WEB_SEARCH)
            if (readinessMsg != null) return readinessMsg to emptyList()
            val query = rawText.replace(Regex("custom\\s+search|search\\s+api", RegexOption.IGNORE_CASE), "").trim().ifBlank { rawText }
            val res = apiHubService.executeCustomSearch(query)
            return res.fold(
                onSuccess = { cards ->
                    if (cards.isEmpty()) {
                        "Google Custom Search returned no matches for \"$query\"." to emptyList()
                    } else {
                        val summary = cards.take(3).joinToString("\n") { "• ${it.title} — ${it.sourceDomain}" }
                        "Google Custom Search results for \"$query\":\n$summary" to cards
                    }
                },
                onFailure = { err -> (err.message ?: "Custom Search failed.") to emptyList() }
            )
        }

        // 4. Explicit Google Drive Sync check
        if ("google drive" in lower && ("sync" in lower || "backup" in lower || "upload" in lower)) {
            val readinessMsg = apiHubService.checkTaskReadiness(AgentHubTask.GOOGLE_DRIVE_SYNC)
            if (readinessMsg != null) return readinessMsg to emptyList()
        }

        return null
    }

    fun toggleHubProviderEnabled(id: ApiProviderId, enabled: Boolean) {
        soundEngine.play(HudSound.UI_TICK)
        apiHubService.setProviderEnabled(id, enabled)
        showNotice("${id.displayName} ${if (enabled) "enabled" else "disabled"} for AI Agent.")
    }

    fun saveHubProviderConfig(
        id: ApiProviderId,
        newPrimaryKeyOrNull: String?,
        newSecondarySecretOrNull: String?,
        extra1: String,
        extra2: String,
        extra3: String,
        extra4: String,
        backendProxyUrl: String,
        tokenExpiryDays: Int?
    ) {
        soundEngine.play(HudSound.API_ACTIVATED, haptic = true, volumeScale = 0.85f)
        apiHubService.saveProviderConfig(
            id = id,
            enabled = true,
            newPrimaryKeyOrNull = newPrimaryKeyOrNull,
            newSecondarySecretOrNull = newSecondarySecretOrNull,
            extra1 = extra1,
            extra2 = extra2,
            extra3 = extra3,
            extra4 = extra4,
            backendProxyUrl = backendProxyUrl,
            tokenExpiryDays = tokenExpiryDays
        )
        if (id == ApiProviderId.GEMINI && newPrimaryKeyOrNull != null) {
            voiceEngine.setUserGeminiApiKey(newPrimaryKeyOrNull)
            viewModelScope.launch { preferences.setGeminiApiKey(newPrimaryKeyOrNull) }
        }
        showNotice("${id.displayName} saved securely in encrypted vault.")
    }

    fun testHubProviderConnection(id: ApiProviderId) {
        viewModelScope.launch {
            showNotice("Testing ${id.displayName} connection…")
            val updated = apiHubService.testConnection(id)
            if (updated.connectionState == com.example.core.ApiConnectionState.CONNECTED) {
                soundEngine.play(HudSound.API_ACTIVATED, haptic = true, volumeScale = 0.85f)
            } else {
                soundEngine.play(HudSound.ERROR_BUZZ, haptic = true)
            }
            showNotice("${id.displayName}: ${updated.lastStatusMessage}")
        }
    }

    fun testAllHubConnections() {
        viewModelScope.launch {
            showNotice("Testing all configured API connections…")
            apiHubService.testAllConnections()
            val summary = apiHubService.summary.value
            soundEngine.play(
                if (summary.failingCount == 0) HudSound.AI_COMPLETE else HudSound.ERROR_BUZZ,
                haptic = true
            )
            showNotice("Hub check complete • ${summary.activeCount} active, ${summary.failingCount} failing.")
        }
    }

    fun revealHubSecretForView(id: ApiProviderId, secondary: Boolean): String {
        return apiHubService.readSecretForClipboard(id, secondary)
    }

    fun copyHubSecretToClipboard(id: ApiProviderId, secondary: Boolean) {
        val secret = apiHubService.readSecretForClipboard(id, secondary)
        if (secret.isBlank()) {
            showNotice("No stored secret to copy for ${id.displayName}.")
            return
        }
        val cm = getApplication<Application>().getSystemService(android.content.ClipboardManager::class.java)
        cm?.setPrimaryClip(android.content.ClipData.newPlainText("${id.displayName} secret", secret))
        soundEngine.play(HudSound.UI_TICK)
        showNotice("Copied ${id.displayName} secret to clipboard.")
    }

    fun clearHubProviderSecrets(id: ApiProviderId) {
        soundEngine.play(HudSound.UI_TICK)
        apiHubService.clearProviderSecrets(id)
        if (id == ApiProviderId.GEMINI) {
            voiceEngine.setUserGeminiApiKey("")
            viewModelScope.launch { preferences.setGeminiApiKey("") }
        }
        showNotice("Cleared ${id.displayName} secrets from vault.")
    }

    fun setPickedSocialImageUri(uri: Uri?) {
        _pickedSocialImageUri.value = uri?.toString().orEmpty()
    }

    fun saveSocialDraft(draft: SocialPostDraft) {
        soundEngine.play(HudSound.UI_TICK)
        apiHubService.saveSocialDraft(draft)
        showNotice("Social draft saved to queue.")
    }

    fun deleteSocialDraft(draftId: String) {
        soundEngine.play(HudSound.UI_TICK)
        apiHubService.deleteSocialDraft(draftId)
        showNotice("Draft removed from queue.")
    }

    fun testSocialPayload(draft: SocialPostDraft) {
        val (ok, preview) = apiHubService.testSocialPayload(draft)
        _socialPayloadPreview.value = preview
        soundEngine.play(if (ok) HudSound.AI_COMPLETE else HudSound.ERROR_BUZZ, haptic = true)
        showNotice(if (ok) "Meta Graph payload validated." else "Payload validation needs attention.")
    }

    fun publishSocialDraft(draft: SocialPostDraft) {
        if (_isPublishingSocial.value) return
        viewModelScope.launch {
            _isPublishingSocial.value = true
            try {
                val outcome = apiHubService.publishSocialDraft(draft)
                soundEngine.play(
                    if (outcome.isSuccess) HudSound.BOOST_READY else HudSound.ERROR_BUZZ,
                    haptic = true
                )
                showNotice("${outcome.statusLabel}: ${outcome.summary}")
            } finally {
                _isPublishingSocial.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeAiJob?.cancel()
        liveTimerJob?.cancel()
        focusTimerJob?.cancel()
        networkMonitor.stop()
        triggerMonitor.release()
        stepMonitor.stop()
        RoboticGuideOverlayService.stop(getApplication())
        voiceEngine.release()
        soundEngine.release()
    }
}

data class PendingContactConsent(
    val query: String,
    val message: String,
    val useSms: Boolean,
    val matches: List<ContactMatch>,
    val isUnknown: Boolean
)
