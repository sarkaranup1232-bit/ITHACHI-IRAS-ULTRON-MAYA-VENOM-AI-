package com.example.core

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.ui.theme.CoreVisualMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class VoiceEngine(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit,
    private val onErrorMessage: (String) -> Unit,
    private val soundEngine: SoundFxEngine? = null
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val geminiCloudTts = GeminiCloudTtsClient(context)
    private val prewarmCloudTts = GeminiCloudTtsClient(context)
    private val geminiDirectTts = GeminiDirectClient(context)
    private val elevenLabs = ElevenLabsTtsClient(context)
    val audioFocus = AudioFocusCoordinator(context)
    private val localTts = LocalTtsQueueManager(context, audioFocus)

    @Volatile
    private var userGeminiApiKey: String = ""

    @Volatile
    private var userElevenLabsApiKey: String = ""

    private var recognizer: SpeechRecognizer? = null
    private var speakJob: Job? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _activeVoiceBackend = MutableStateFlow("GEMINI CLOUD VOICE")
    val activeVoiceBackend: StateFlow<String> = _activeVoiceBackend.asStateFlow()

    private var noiseFloorDb: Float = 2.0f
    private var sustainedSpeechFrames: Int = 0
    @Volatile
    private var bargeInEnabled: Boolean = true
    private var onBargeInCallback: (() -> Unit)? = null

    fun configureBargeIn(enabled: Boolean, onBargeIn: (() -> Unit)? = null) {
        bargeInEnabled = enabled
        onBargeInCallback = onBargeIn
    }

    /**
     * Adaptive RMS noise-floor gate: ignores constant ambient drone (TV, fan, fridge hum)
     * and stops active TTS only on clear sustained human speech energy.
     */
    fun monitorSpeechEnergyForBargeIn(rmsdB: Float) {
        if (!bargeInEnabled || !_isSpeaking.value) {
            sustainedSpeechFrames = 0
            // Smoothly track ambient floor when quiet
            noiseFloorDb = (noiseFloorDb * 0.92f + rmsdB.coerceIn(0f, 10f) * 0.08f)
            return
        }
        val speechThreshold = (noiseFloorDb + 4.8f).coerceIn(6.2f, 11.5f)
        if (rmsdB >= speechThreshold) {
            sustainedSpeechFrames += 1
            if (sustainedSpeechFrames >= 3) {
                sustainedSpeechFrames = 0
                stopSpeaking()
                onBargeInCallback?.invoke()
            }
        } else {
            sustainedSpeechFrames = (sustainedSpeechFrames - 1).coerceAtLeast(0)
        }
    }

    fun isElevenLabsConfigured(): Boolean = elevenLabs.isConfigured(userElevenLabsApiKey)

    fun setUserGeminiApiKey(key: String) {
        userGeminiApiKey = key.trim()
        refreshVoiceBackendBadge()
    }

    fun setUserElevenLabsApiKey(key: String) {
        userElevenLabsApiKey = key.trim()
        refreshVoiceBackendBadge()
    }

    @Volatile
    private var strictCloudOnly: Boolean = false

    @Volatile
    private var playChimeBeforeTts: Boolean = true

    @Volatile
    private var interruptQueueOnNewCommand: Boolean = true

    @Volatile
    private var userSpeechRate: Float = 1.0f

    @Volatile
    private var userSpeechPitch: Float = 1.0f

    fun setStrictCloudVoiceOnly(strict: Boolean) {
        strictCloudOnly = strict
        refreshVoiceBackendBadge()
    }

    fun configurePlaybackPreferences(
        chimeBeforeTts: Boolean,
        interruptOnNewCommand: Boolean,
        speechRate: Float,
        speechPitch: Float,
        audioFocusPolicy: AudioFocusPolicy
    ) {
        playChimeBeforeTts = chimeBeforeTts
        interruptQueueOnNewCommand = interruptOnNewCommand
        userSpeechRate = speechRate.coerceIn(0.6f, 1.8f)
        userSpeechPitch = speechPitch.coerceIn(0.6f, 1.6f)
        audioFocus.policy = audioFocusPolicy
    }

    fun resetQueue() {
        stopSpeaking()
        localTts.stopAndClear()
        DiagnosticLogBuffer.recordInfo("VoiceEngine", "TTS & audio focus queue reset.")
    }

    private fun refreshVoiceBackendBadge() {
        _activeVoiceBackend.value = when {
            elevenLabs.isConfigured(userElevenLabsApiKey) -> "ELEVENLABS HD + GOOGLE SAFETY TTS"
            userGeminiApiKey.isNotBlank() -> "GEMINI + GOOGLE SAFETY TTS"
            !strictCloudOnly -> "GOOGLE SAFETY TTS + ${localTts.currentEngineLabel()}"
            else -> "GOOGLE SAFETY TTS (CLOUD)"
        }
    }

    fun startListening(localeTag: String) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onErrorMessage("Speech recognition is unavailable on this device. Use the command bar.")
                return@post
            }
            stopSpeaking()
            try {
                recognizer?.destroy()
                val sr = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
                recognizer = sr
                sr.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isListening.value = true
                        _partialTranscript.value = ""
                        _audioLevel.value = 0.08f
                    }

                    override fun onBeginningOfSpeech() {
                        _isListening.value = true
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        monitorSpeechEnergyForBargeIn(rmsdB)
                        val adjusted = ((rmsdB - noiseFloorDb * 0.55f + 2f) / 11f).coerceIn(0f, 1f)
                        _audioLevel.value = adjusted
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        _audioLevel.value = 0f
                    }

                    override fun onError(error: Int) {
                        _isListening.value = false
                        _audioLevel.value = 0f
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Audio capture error."
                            SpeechRecognizer.ERROR_NO_MATCH -> "No voice command detected."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network needed for speech recognition."
                            else -> null
                        }
                        if (msg != null && error != SpeechRecognizer.ERROR_CLIENT) {
                            onErrorMessage(msg)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        _isListening.value = false
                        _audioLevel.value = 0f
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()?.trim().orEmpty()
                        _partialTranscript.value = ""
                        if (text.isNotEmpty()) {
                            onFinalTranscript(text)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        _partialTranscript.value = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty()
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                sr.startListening(intent)
            } catch (e: Exception) {
                _isListening.value = false
                _audioLevel.value = 0f
                onErrorMessage("Could not start voice listener: ${e.localizedMessage ?: "unknown"}")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                recognizer?.stopListening()
                recognizer?.cancel()
            } catch (_: Exception) {
            }
            _isListening.value = false
            _audioLevel.value = 0f
        }
    }

    private fun sanitizeForSpeech(raw: String): String {
        return raw
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("`[^`]*`"), " ")
            .replace(Regex("\\[(?:ACTION|MOOD|HANDOFF):[^\\]]*]"), "")
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("^(?:Narrator|ULTRON|IRIS|VENOM|MAYA|ITACHI)\\s*:\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("[*_~#>`\\[\\]|]+"), " ")
            .replace(Regex("[\\uD83C-\\uDBFF\\uDC00-\\uDFFF]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun isNetworkAvailable(): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    fun speak(
        text: String,
        mode: CoreVisualMode,
        preferredLocaleTag: String,
        preferElevenLabs: Boolean = true,
        initialDelayMs: Long = 0L,
        emotion: AgentEmotion = AgentEmotion.CALM,
        skipPreChime: Boolean = false,
        cacheKey: String? = null,
        onFinished: (() -> Unit)? = null
    ) {
        val cleaned = sanitizeForSpeech(text)
        if (cleaned.isEmpty()) {
            onFinished?.invoke()
            return
        }

        if (audioFocus.isCallOrRingtoneActive() &&
            audioFocus.policy.onIncomingCall == CallFocusAction.STOP_AND_RELEASE
        ) {
            DiagnosticLogBuffer.recordInfo("VoiceEngine", "Skipped TTS due to active call/ringtone policy.")
            onFinished?.invoke()
            return
        }

        if (interruptQueueOnNewCommand) {
            stopActivePlaybackInternal(abandonAudioFocus = false)
        }
        speakJob = scope.launch {
            if (initialDelayMs > 0L) {
                kotlinx.coroutines.delay(initialDelayMs)
            }
            if (!skipPreChime && playChimeBeforeTts && soundEngine != null) {
                soundEngine.play(HudSound.WAKE_CHIME, haptic = false)
                kotlinx.coroutines.delay(240L)
            }
            try {
                val hasElevenLabs = elevenLabs.isConfigured(userElevenLabsApiKey)
                val notifyComplete: () -> Unit = {
                    _isSpeaking.value = false
                    audioFocus.abandonFocus()
                    onFinished?.invoke()
                }

                val online = isNetworkAvailable()
                if (online) {
                    // Priority 1: Cloud ElevenLabs HD (primary natural human voice when configured)
                    if (preferElevenLabs && hasElevenLabs) {
                        val ok = elevenLabs.speak(
                            text = cleaned,
                            mode = mode,
                            emotion = emotion,
                            overrideKey = userElevenLabsApiKey,
                            cacheKey = cacheKey,
                            onStart = { modelLabel ->
                                _activeVoiceBackend.value = "$modelLabel (${mode.displayName})"
                                _isSpeaking.value = true
                            },
                            onComplete = notifyComplete
                        )
                        if (ok) return@launch
                    }

                    // Priority 2: Google Firebase AI Logic Safety TTS (keyless official Gemini Cloud Voice)
                    val cloudOk = geminiCloudTts.speak(
                        text = cleaned,
                        mode = mode,
                        emotion = emotion,
                        cacheKey = cacheKey,
                        onStart = {
                            _activeVoiceBackend.value = "GOOGLE SAFETY TTS (${mode.geminiVoiceName.uppercase()})"
                            _isSpeaking.value = true
                        },
                        onComplete = notifyComplete
                    )
                    if (cloudOk) return@launch

                    // Priority 3: User Direct Gemini API Cloud Voice (if user supplied a Gemini API key)
                    val userKey = userGeminiApiKey
                    if (userKey.isNotBlank()) {
                        val directOk = geminiDirectTts.speakWithDirectTts(
                            apiKey = userKey,
                            text = cleaned,
                            mode = mode,
                            emotion = emotion,
                            cacheKey = cacheKey,
                            onStart = { modelLabel ->
                                _activeVoiceBackend.value = "$modelLabel (${mode.geminiVoiceName.uppercase()})"
                                _isSpeaking.value = true
                            },
                            onComplete = notifyComplete
                        )
                        if (directOk) return@launch
                    }

                    // Priority 4: Secondary ElevenLabs HD backup if user toggled preferElevenLabs off
                    if (!preferElevenLabs && hasElevenLabs) {
                        val backupOk = elevenLabs.speak(
                            text = cleaned,
                            mode = mode,
                            emotion = emotion,
                            overrideKey = userElevenLabsApiKey,
                            cacheKey = cacheKey,
                            onStart = { modelLabel ->
                                _activeVoiceBackend.value = "$modelLabel (${mode.displayName})"
                                _isSpeaking.value = true
                            },
                            onComplete = notifyComplete
                        )
                        if (backupOk) return@launch
                    }
                } else {
                    DiagnosticLogBuffer.recordInfo("VoiceEngine", "Device offline; routing directly to Local Google Voice.")
                }

                // Priority 5: Offline high-quality Google TTS fallback FIFO Queue
                if (!strictCloudOnly) {
                    localTts.enqueue(
                        utterance = TtsQueuedUtterance(
                            id = newUtteranceId(),
                            text = cleaned,
                            localeTag = preferredLocaleTag,
                            rate = (mode.ttsRate * userSpeechRate).coerceIn(0.6f, 1.8f),
                            pitch = (mode.ttsPitch * userSpeechPitch).coerceIn(0.6f, 1.6f),
                            isFemaleVoice = mode.isFemaleVoice,
                            onStart = {
                                _activeVoiceBackend.value = "${localTts.currentEngineLabel()} ($preferredLocaleTag)"
                                _isSpeaking.value = true
                            },
                            onComplete = notifyComplete
                        ),
                        interruptExisting = interruptQueueOnNewCommand
                    )
                    return@launch
                }

                _isSpeaking.value = false
                _activeVoiceBackend.value = "CLOUD VOICE UNAVAILABLE"
                DiagnosticLogBuffer.recordWarn("VoiceEngine", "Cloud voice unavailable and offline fallback disabled.")
                onErrorMessage("Natural cloud voice unavailable — check internet or disable Strict Cloud Voice.")
                onFinished?.invoke()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _isSpeaking.value = false
                _activeVoiceBackend.value = "CLOUD VOICE UNAVAILABLE"
                DiagnosticLogBuffer.recordError("VoiceEngine", "Voice playback error", e)
                onErrorMessage("Cloud voice request failed. Check network or API key.")
                onFinished?.invoke()
            }
        }
    }

    suspend fun prewarmActivationClips(localeTag: String) {
        if (!isNetworkAvailable()) return
        for (mode in CoreVisualMode.entries) {
            val phrase = sanitizeForSpeech(mode.activatedPhraseFor(localeTag))
            val key = activationCacheKey(mode, localeTag, AgentEmotion.CALM)
            runCatching {
                prewarmCloudTts.prewarmCache(
                    text = phrase,
                    mode = mode,
                    emotion = AgentEmotion.CALM,
                    cacheKey = key
                )
            }
        }
    }

    fun activationCacheKey(
        mode: CoreVisualMode,
        localeTag: String,
        emotion: AgentEmotion = AgentEmotion.CALM
    ): String {
        val lang = when {
            localeTag.startsWith("bn", ignoreCase = true) -> "bn"
            localeTag.startsWith("hi", ignoreCase = true) -> "hi"
            else -> "en"
        }
        return "act_v3_${mode.name}_${lang}_${emotion.name}"
    }

    private fun stopActivePlaybackInternal(abandonAudioFocus: Boolean) {
        speakJob?.cancel()
        geminiDirectTts.stop()
        geminiCloudTts.stop()
        elevenLabs.stop()
        localTts.stopAndClear()
        if (abandonAudioFocus) {
            audioFocus.abandonFocus()
        }
        _isSpeaking.value = false
    }

    fun stopSpeaking() {
        stopActivePlaybackInternal(abandonAudioFocus = true)
    }

    fun release() {
        scope.cancel()
        geminiDirectTts.stop()
        geminiCloudTts.stop()
        elevenLabs.stop()
        localTts.release()
        audioFocus.abandonFocus()
        mainHandler.post {
            try {
                recognizer?.destroy()
                recognizer = null
            } catch (_: Exception) {
            }
            _isListening.value = false
            _isSpeaking.value = false
            _audioLevel.value = 0f
        }
    }
}
