package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MousomiDialerActivity
import com.example.core.AgentEmotion
import com.example.core.AgentMoodState
import com.example.core.AgentPowerEngine
import com.example.core.AgentPrompts
import com.example.core.AgentSpecialistRouter
import com.example.core.ApiKeyVerificationResult
import com.example.core.SpecialistHandoff
import com.example.core.BoostCycleResult
import com.example.core.ContactSendCheck
import com.example.core.DeviceTelemetry
import com.example.core.EmotionAnalyzer
import com.example.core.GeminiDirectClient
import com.example.core.GroundedChunkLink
import com.example.core.GuideStep
import com.example.core.HudSound
import com.example.core.ItachiAuditReport
import com.example.core.NetworkMonitor
import com.example.core.PermissionInspector
import com.example.core.PermissionStatusItem
import com.example.core.RoboticGuidePlanner
import com.example.core.RoboticGuideSession
import com.example.core.ContactMatch
import com.example.core.SearchCardEnricher
import com.example.core.SearchIntelCard
import com.example.core.SocialAutomationHub
import com.example.core.SocialPlatform
import com.example.core.SoundFxEngine
import com.example.core.SystemController
import com.example.core.UltronRoutineId
import com.example.core.VenomCacheReport
import com.example.core.VenomMacroPreset
import com.example.core.VoiceEngine
import com.example.core.WeatherClient
import com.example.core.WeatherSnapshot
import com.example.data.AutonomyMode
import com.example.data.AutomationLog
import com.example.data.CreatorVideo
import com.example.data.CreatorVideoStage
import com.example.data.DisciplineMode
import com.example.data.MemoryCategory
import com.example.data.MemoryEntry
import com.example.data.MemoryRepository
import com.example.data.MemorySaveResult
import com.example.data.MousomiDatabase
import com.example.data.OrbitPreferences
import com.example.data.OrbitSettings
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
    val statusNotice: String? = null
) {
    val activeMoodState: AgentMoodState
        get() = agentMoods[settings.visualMode] ?: AgentMoodState()

    val activeEmotion: AgentEmotion
        get() = activeMoodState.emotion
}

class OrbitViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = OrbitPreferences(application)
    private val db = MousomiDatabase.getInstance(application)
    val memoryRepository = MemoryRepository(db.memoryDao(), db.automationLogDao(), db.creatorVideoDao())
    val permissionInspector = PermissionInspector(application)
    val soundEngine = SoundFxEngine(application)
    val systemController = SystemController(application)
    private val geminiDirectClient = GeminiDirectClient(application)
    private val weatherClient = WeatherClient(application)
    private val networkMonitor = NetworkMonitor(application)
    private var lastReportedOnline: Boolean? = null
    val voiceEngine = VoiceEngine(
        context = application,
        onFinalTranscript = { transcript -> handleVoiceTranscript(transcript) },
        onErrorMessage = { message ->
            soundEngine.play(HudSound.ERROR_BUZZ)
            showNotice(message)
        }
    )

    val allMemories: StateFlow<List<MemoryEntry>> = memoryRepository.allMemories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val automationLogs: StateFlow<List<AutomationLog>> = memoryRepository.automationLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val creatorVideos: StateFlow<List<CreatorVideo>> = memoryRepository.creatorVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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
            memorySnippet = memorySnippet
        )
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
        viewModelScope.launch {
            preferences.settingsFlow.collect { settings ->
                soundEngine.soundEnabled = settings.soundEnabled
                soundEngine.volume = settings.soundVolume
                voiceEngine.setUserGeminiApiKey(settings.geminiApiKey)
                voiceEngine.setUserElevenLabsApiKey(settings.elevenLabsApiKey)
                voiceEngine.setStrictCloudVoiceOnly(settings.strictCloudVoiceOnly)
                _uiState.update { state ->
                    // Blank-First contract: do not inject pre-session greeting text on cold idle
                    state.copy(settings = settings)
                }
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
                    val isBn = _uiState.value.settings.voiceLocaleTag.startsWith("bn")
                    if (!online) {
                        soundEngine.play(HudSound.ERROR_BUZZ, haptic = true)
                        showNotice(
                            if (isBn) "ইন্টারনেট সংযোগ বিচ্ছিন্ন! লাইভ AI ও ভয়েসের জন্য নেটওয়ার্ক চালু করুন।"
                            else "Internet disconnected — live AI & cloud voice paused."
                        )
                    } else {
                        soundEngine.play(HudSound.BOOST_READY, haptic = true)
                        showNotice(
                            if (isBn) "ইন্টারনেট সংযোগ ফিরে এসেছে ($label)।"
                            else "Internet reconnected ($label)."
                        )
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
                _uiState.update { it.copy(telemetry = tel, permissions = perms) }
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
                    val isBn = _uiState.value.settings.voiceLocaleTag.startsWith("bn")
                    val text = if (isBn) {
                        "স্যার, ${snapshot.locationLabel}-এর তাপমাত্রা ${snapshot.tempC}°C, ${snapshot.conditionBn}। বাতাস ${snapshot.windKmh} কিলোমিটার/ঘণ্টা এবং আর্দ্রতা ${snapshot.humidityPercent}%।"
                    } else {
                        "Sir, ${snapshot.locationLabel} is currently ${snapshot.tempC}°C with ${snapshot.conditionEn}, humidity ${snapshot.humidityPercent}%, wind ${snapshot.windKmh} km/h."
                    }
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

    private fun handleVoiceTranscript(transcript: String) {
        val detectedMode = CoreVisualMode.detectFromTranscript(transcript)
        val wordCount = transcript.trim().split(Regex("\\s+")).size
        if (detectedMode != null && wordCount <= 4) {
            setVisualMode(detectedMode, triggerShatter = true, speakActivation = true)
            val greeting = if (_uiState.value.settings.voiceLocaleTag.startsWith("bn")) {
                detectedMode.activatedPhraseBn
            } else {
                detectedMode.activatedPhraseEn
            }
            _uiState.update { it.copy(lastAiReply = greeting) }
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
        val greeting = if (_uiState.value.settings.voiceLocaleTag.startsWith("bn")) {
            parsed.activatedPhraseBn
        } else {
            parsed.activatedPhraseEn
        }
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
                val userKey = _uiState.value.settings.geminiApiKey.trim()
                var fullRaw = ""
                var usedLabel = routePath
                var groundedLinks = emptyList<GroundedChunkLink>()

                // Deep Web Research Mode boost (GitHub-style structured brief + verified source points)
                val lowerCmd = text.lowercase()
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

                // Fast Real-Time Direct Gemini API + Google Search Grounding when user entered their Gemini API Key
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
        val promptText = question.trim().ifBlank { "Describe this screenshot and highlight key UI controls in Bengali." }
        val visionPrompt = """
            $promptText
            Also identify up to 2 key UI buttons, warnings, or focus targets on this image by appending coordinates at the very end using normalized 0.0-1.0 X and Y format:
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
                if (success) soundEngine.play(HudSound.LOCK_SCREEN, haptic = true)
                "Lock Phone Screen"
            }
            "SCREENSHOT" -> {
                success = systemController.takeScreenshotNow()
                if (success) soundEngine.play(HudSound.IRIS_ACTIVATE, haptic = true)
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
            "OPEN_CAMERA" -> { success = systemController.openCamera(); "Open Camera" }
            "OPEN_YOUTUBE" -> { success = systemController.openYouTube(); "Open YouTube" }
            "OPEN_INSTAGRAM" -> { success = SocialAutomationHub.openPlatform(getApplication(), SocialPlatform.INSTAGRAM); "Open Instagram" }
            "OPEN_FACEBOOK" -> { success = SocialAutomationHub.openPlatform(getApplication(), SocialPlatform.FACEBOOK); "Open Facebook" }
            "LIKE_POST" -> {
                success = SocialAutomationHub.tapLikeOnActiveScreen(systemController)
                "Accessibility Like tap"
            }
            "OPEN_DIALER" -> { launchDialerApp(); "Open MAYA Dialer" }
            "OPEN_WHATSAPP" -> { success = systemController.openWhatsApp(); "Open WhatsApp" }
            "OPEN_WHATSAPP_MSG" -> {
                val parts = arg.split("|", limit = 2)
                if (parts.size == 2) {
                    sendSafeWhatsAppOrSms(parts[0].trim(), parts[1].trim(), useSms = false)
                    "Contact-verified WhatsApp check: ${parts[0].trim()}"
                } else {
                    success = systemController.openWhatsApp(arg)
                    "WhatsApp draft ready"
                }
            }
            "CALL" -> { success = systemController.openDialer(arg); "Dialer opened for $arg" }
            "OPEN_WIFI" -> { success = systemController.openWifiSettings(); "Open Wi-Fi Settings" }
            "OPEN_BT" -> { success = systemController.openBluetoothSettings(); "Open Bluetooth Settings" }
            "OPEN_DISPLAY" -> { success = systemController.openDisplaySettings(); "Open Display Settings" }
            "OPEN_BATTERY" -> { success = systemController.openBatterySettings(); "Open Battery Settings" }
            "OPEN_SOUND" -> { success = systemController.openSoundSettings(); "Open Sound Settings" }
            "A11Y_HOME" -> { success = systemController.performAccessibilityAction("HOME"); "Accessibility: Home" }
            "A11Y_BACK" -> { success = systemController.performAccessibilityAction("BACK"); "Accessibility: Back" }
            "A11Y_RECENTS" -> { success = systemController.performAccessibilityAction("RECENTS"); "Accessibility: Recents" }
            "A11Y_NOTIFS" -> { success = systemController.performAccessibilityAction("NOTIFICATIONS"); "Accessibility: Notifications" }
            "SET_ALARM" -> {
                val p = arg.split(":")
                success = systemController.setAlarm(p.getOrNull(0)?.toIntOrNull() ?: 7, p.getOrNull(1)?.toIntOrNull() ?: 0)
                "Set alarm $arg"
            }
            "SEARCH" -> { success = systemController.openBrowserSearch(arg); "Search: $arg" }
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
            showNotice("ITACHI Focus session ended.")
        } else {
            soundEngine.play(HudSound.ITACHI_ACTIVATE, haptic = true)
            _uiState.update { it.copy(isFocusActive = true, focusSecondsRemaining = 1500) }
            focusTimerJob?.cancel()
            focusTimerJob = viewModelScope.launch {
                while (isActive && _uiState.value.focusSecondsRemaining > 0) {
                    delay(1000L)
                    _uiState.update { it.copy(focusSecondsRemaining = (it.focusSecondsRemaining - 1).coerceAtLeast(0)) }
                }
                _uiState.update { it.copy(isFocusActive = false) }
                soundEngine.play(HudSound.BOOST_READY, haptic = true)
                showNotice("Focus session completed!")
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
        val sample = if (_uiState.value.settings.voiceLocaleTag.startsWith("bn")) {
            mode.activatedPhraseBn
        } else {
            mode.activatedPhraseEn
        }
        val emotion = _uiState.value.agentMoods[mode]?.emotion ?: AgentEmotion.CALM
        voiceEngine.speak(
            text = sample,
            mode = mode,
            preferredLocaleTag = _uiState.value.settings.voiceLocaleTag,
            preferElevenLabs = _uiState.value.settings.elevenLabsPreferred,
            emotion = emotion
        )
    }

    fun stopSpeech() = voiceEngine.stopSpeaking()

    fun onBootStartSfx() = soundEngine.play(HudSound.STARTUP_ASSEMBLY, haptic = true)

    fun setVisualMode(
        mode: CoreVisualMode,
        triggerShatter: Boolean = true,
        speakActivation: Boolean = true
    ) {
        viewModelScope.launch { preferences.setVisualMode(mode) }
        if (!triggerShatter) {
            soundEngine.play(HudSound.impactForMode(mode), haptic = true)
        }
        val isBn = _uiState.value.settings.voiceLocaleTag.startsWith("bn")
        val phrase = if (isBn) mode.activatedPhraseBn else mode.activatedPhraseEn
        _uiState.update { state ->
            state.copy(
                settings = state.settings.copy(visualMode = mode),
                lastAiReply = if (speakActivation) phrase else state.lastAiReply,
                shatterTriggerKey = if (triggerShatter) state.shatterTriggerKey + 1 else state.shatterTriggerKey,
                shatterBannerTitle = "${mode.displayName} ACTIVATED",
                shatterBannerSubtitle = "ANUP H4X FORUM • ${mode.roleTitle.uppercase()}"
            )
        }
        val emotionForMode = _uiState.value.agentMoods[mode]?.emotion ?: AgentEmotion.CALM
        if (speakActivation && _uiState.value.settings.autoSpeakTts && !_uiState.value.settings.quietModeEnabled) {
            voiceEngine.speak(
                text = phrase,
                mode = mode,
                preferredLocaleTag = _uiState.value.settings.voiceLocaleTag,
                preferElevenLabs = _uiState.value.settings.elevenLabsPreferred,
                initialDelayMs = if (triggerShatter) 760L else 0L,
                emotion = emotionForMode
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

        val handoffSystemLine = if (isBn) {
            "অটো-হ্যান্ডঅফ: ${fromMode.displayName} → ${toMode.displayName} • ${handoff.taskLabelBn}"
        } else {
            "AUTO-HANDOFF: ${fromMode.displayName} → ${toMode.displayName} • ${handoff.taskLabelEn}"
        }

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

        val shouldSpeak = s.autoSpeakTts && !s.quietModeEnabled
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
        val report = if (_uiState.value.settings.voiceLocaleTag.startsWith("bn")) {
            "স্যার, ইটাচি সিকিউরিটি শিল্ড আপডেট: ${granted}/${perms.size} পারমিশন সক্রিয়, ব্যাটারি ${tel.batteryPercent}% (${String.format(Locale.US, "%.1f", tel.batteryTempC)}°C) ও ফোকাস ${if (_uiState.value.isFocusActive) "চালু" else "বিরতিতে"}।"
        } else {
            "Sir, ITACHI Shield scan: ${granted}/${perms.size} permissions active, Battery ${tel.batteryPercent}% (${String.format(Locale.US, "%.1f", tel.batteryTempC)}°C), Focus ${if (_uiState.value.isFocusActive) "ARMED" else "STANDBY"}."
        }
        _uiState.update { it.copy(permissions = perms, lastAiReply = report) }
        val s = _uiState.value.settings
        if (s.autoSpeakTts && !s.quietModeEnabled) {
            voiceEngine.speak(report, CoreVisualMode.ITACHI, s.voiceLocaleTag, s.elevenLabsPreferred)
        }
    }

    fun triggerVenomOverdrive() {
        val result = systemController.runMemoryTrimCycle()
        val updated = systemController.readTelemetry()
        val thermalOk = updated.batteryTempC < 42f
        val statusText = if (_uiState.value.settings.voiceLocaleTag.startsWith("bn")) {
            "স্যার, ভেনম সিম্বায়োট ওভারড্রাইভ সম্পূর্ণ! RAM ${result.afterRamPercent}%, তাপমাত্রা ${String.format(Locale.US, "%.1f", updated.batteryTempC)}°C (${if (thermalOk) "নিরাপদ" else "উচ্চ তাপ"})."
        } else {
            "Sir, Venom Symbiote Overdrive locked! RAM ${result.afterRamPercent}%, thermal ${String.format(Locale.US, "%.1f", updated.batteryTempC)}°C."
        }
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
        if (s.autoSpeakTts && !s.quietModeEnabled) {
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
        viewModelScope.launch {
            memoryRepository.recordAutomation(mode.displayName, "Shatter Boost", "Memory trim ${result.beforeRamPercent}% → ${result.afterRamPercent}%", "EXECUTED")
        }
    }

    fun onShatterImpactSfx() = soundEngine.play(
        HudSound.impactForMode(_uiState.value.settings.visualMode),
        haptic = true
    )

    fun onArmorLockSfx() = soundEngine.play(
        HudSound.lockForMode(_uiState.value.settings.visualMode),
        haptic = true,
        volumeScale = 0.62f
    )

    fun onShatterCompleteSfx() = soundEngine.play(
        HudSound.readyForMode(_uiState.value.settings.visualMode),
        haptic = false,
        volumeScale = 0.52f
    )

    fun toggleTorch() = setTorch(!_uiState.value.isTorchOn)

    private fun setTorch(enable: Boolean) {
        systemController.setTorch(enable).onSuccess { on ->
            soundEngine.play(HudSound.UI_TICK, haptic = true)
            _uiState.update { it.copy(isTorchOn = on) }
            showNotice(if (on) "Flashlight ON" else "Flashlight OFF")
        }.onFailure { err ->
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
        }
    }

    fun setSoundVolume(vol: Float) {
        soundEngine.volume = vol
        viewModelScope.launch { preferences.setSoundVolume(vol) }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoSpeak(enabled) }
    }

    fun setElevenLabsPreferred(enabled: Boolean) {
        viewModelScope.launch { preferences.setElevenLabsPreferred(enabled) }
    }

    fun setBorderLightEnabled(enabled: Boolean) {
        soundEngine.play(HudSound.UI_TICK)
        viewModelScope.launch { preferences.setBorderLightEnabled(enabled) }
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
        viewModelScope.launch { preferences.setGeminiApiKey(cleaned) }
        if (cleaned.isNotBlank()) {
            showNotice("Verifying Gemini API key…")
            verifyAndAnnounceGeminiKey(cleaned, speakVoiceTest = false)
        } else {
            _uiState.update { it.copy(geminiKeyVerified = null) }
            soundEngine.play(HudSound.UI_TICK)
            showNotice("Gemini API key cleared (keyless Firebase AI remains active).")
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
        val isBn = _uiState.value.settings.voiceLocaleTag.startsWith("bn")
        viewModelScope.launch {
            when (val result = geminiDirectClient.verifyApiKey(apiKey)) {
                is ApiKeyVerificationResult.Valid -> {
                    _uiState.update { it.copy(geminiKeyVerified = true) }
                    soundEngine.play(HudSound.API_ACTIVATED, haptic = true)
                    val okMsg = if (isBn) {
                        "Gemini API সফলভাবে ভেরিফাই হয়েছে এবং সিস্টেম অ্যাক্টিভেটেড!"
                    } else {
                        "Gemini API verified and system activated (${result.modelsAvailable} models ready)!"
                    }
                    showNotice(okMsg)
                    if (speakVoiceTest || (_uiState.value.settings.autoSpeakTts && !_uiState.value.settings.quietModeEnabled)) {
                        val sample = if (isBn) mode.activatedPhraseBn else mode.activatedPhraseEn
                        voiceEngine.speak(
                            text = sample,
                            mode = mode,
                            preferredLocaleTag = _uiState.value.settings.voiceLocaleTag,
                            preferElevenLabs = false,
                            initialDelayMs = 420L,
                            emotion = _uiState.value.activeEmotion
                        )
                    }
                }
                is ApiKeyVerificationResult.Invalid -> {
                    _uiState.update { it.copy(geminiKeyVerified = false) }
                    soundEngine.play(HudSound.ERROR_BUZZ, haptic = true)
                    showNotice(
                        if (isBn) "অবৈধ Gemini API Key — ${result.reason}"
                        else "Invalid Gemini API Key — ${result.reason}"
                    )
                }
                is ApiKeyVerificationResult.Offline -> {
                    _uiState.update { it.copy(geminiKeyVerified = false) }
                    soundEngine.play(HudSound.ERROR_BUZZ, haptic = true)
                    showNotice(
                        if (isBn) "ইন্টারনেট নেই — Gemini API যাচাই করা যায়নি।"
                        else "Network offline — could not verify Gemini API key."
                    )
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
            soundEngine.play(HudSound.BOOST_READY, haptic = true)
            showNotice("ElevenLabs HD API key saved and prioritized!")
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
        val sample = if (_uiState.value.settings.voiceLocaleTag.startsWith("bn")) {
            mode.activatedPhraseBn
        } else {
            mode.activatedPhraseEn
        }
        voiceEngine.speak(
            text = sample,
            mode = mode,
            preferredLocaleTag = _uiState.value.settings.voiceLocaleTag,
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
        val prompt = "Give me a practical, honest 3-point Bengali creator daily brief based on my current pipeline ($pipelineText) and upload cadence every $cadence days. Highlight today's top bottleneck without inventing numbers."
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
        } else {
            OrbitGuardService.stop(getApplication())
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
            showNotice("Always-On Background Voice Wake enabled.")
        } else if (s.guardEnabled) {
            OrbitGuardService.start(getApplication(), s.visualMode.displayName, false, s.voiceLocaleTag)
            showNotice("Background Voice Wake paused (Live Guard active).")
        }
        refreshPermissions()
    }

    fun setDryRunEnabled(enabled: Boolean) {
        soundEngine.play(HudSound.UI_TICK, haptic = true)
        viewModelScope.launch { preferences.setDryRunEnabled(enabled) }
        showNotice(if (enabled) "Dry-Run Safety Mode enabled (actions preview only)." else "Dry-Run Mode disabled.")
    }

    fun runOpenSkydiveReadScreen() {
        val s = _uiState.value.settings
        if (s.dryRunEnabled) {
            val preview = if (s.voiceLocaleTag.startsWith("bn")) {
                "স্যার, Dry-Run চালু আছে—আমি এখন স্ক্রিন রিড অ্যাকশন প্রিভিউ করলাম।"
            } else {
                "Dry-Run ON: open-skydive would read the active screen text and UI nodes now."
            }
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
                voiceEngine.speak(summary, s.visualMode, s.voiceLocaleTag, s.elevenLabsPreferred)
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
            showNotice("Executed open-skydive scroll gesture.")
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
            showNotice("System-wide Floating Border Light & Mini-Orb deployed.")
        } else {
            soundEngine.play(HudSound.UI_TICK)
            FloatingOrbService.stop(getApplication())
            showNotice("Floating Border Light & Mini-Orb closed.")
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
        if (s.autoSpeakTts && !s.quietModeEnabled) {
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
        if (s.autoSpeakTts && !s.quietModeEnabled && routine != UltronRoutineId.GAMING_OVERDRIVE) {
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
        if (s.autoSpeakTts && !s.quietModeEnabled) {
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
            if (s.autoSpeakTts && !s.quietModeEnabled) {
                voiceEngine.speak(resultSummary, CoreVisualMode.VENOM, s.voiceLocaleTag, s.elevenLabsPreferred)
            }
            memoryRepository.recordAutomation("VENOM", preset.name, resultSummary, if (completed > 0) "EXECUTED" else "FAILED")
        }
    }

    // ==================== LINKED MAYA DIALER & SOCIAL AUTOMATION HUB ====================

    fun launchDialerApp() {
        val ctx = getApplication<Application>()
        val ok = runCatching {
            val intent = Intent(ctx, MousomiDialerActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
            true
        }.getOrDefault(false)
        if (ok) {
            soundEngine.play(HudSound.MAYA_ACTIVATE, haptic = true)
        } else {
            showNotice("Could not launch MAYA Dialer.")
        }
    }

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

    override fun onCleared() {
        super.onCleared()
        activeAiJob?.cancel()
        liveTimerJob?.cancel()
        focusTimerJob?.cancel()
        networkMonitor.stop()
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
