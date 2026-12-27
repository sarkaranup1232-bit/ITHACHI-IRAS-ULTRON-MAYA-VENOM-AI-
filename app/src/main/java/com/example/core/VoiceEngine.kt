package com.example.core

import android.content.Context
import android.content.Intent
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
    private val onErrorMessage: (String) -> Unit
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val geminiCloudTts = GeminiCloudTtsClient(context)
    private val geminiDirectTts = GeminiDirectClient(context)
    private val elevenLabs = ElevenLabsTtsClient(context)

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

    fun setStrictCloudVoiceOnly(@Suppress("UNUSED_PARAMETER") strict: Boolean) {
        // Robotic offline Android TextToSpeech is permanently disabled; natural cloud voices only.
    }

    private fun refreshVoiceBackendBadge() {
        _activeVoiceBackend.value = when {
            elevenLabs.isConfigured(userElevenLabsApiKey) && userGeminiApiKey.isNotBlank() -> "GEMINI + ELEVENLABS"
            elevenLabs.isConfigured(userElevenLabsApiKey) -> "ELEVENLABS HD"
            userGeminiApiKey.isNotBlank() -> "GEMINI CLOUD TTS"
            else -> "FIREBASE GEMINI TTS"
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

    fun speak(
        text: String,
        mode: CoreVisualMode,
        @Suppress("UNUSED_PARAMETER") preferredLocaleTag: String,
        preferElevenLabs: Boolean = false,
        initialDelayMs: Long = 0L,
        emotion: AgentEmotion = AgentEmotion.CALM,
        onFinished: (() -> Unit)? = null
    ) {
        val cleaned = sanitizeForSpeech(text)
        if (cleaned.isEmpty()) {
            onFinished?.invoke()
            return
        }

        stopSpeaking()
        speakJob = scope.launch {
            if (initialDelayMs > 0L) {
                kotlinx.coroutines.delay(initialDelayMs)
            }
            try {
                val hasElevenLabs = elevenLabs.isConfigured(userElevenLabsApiKey)
                val notifyComplete: () -> Unit = {
                    _isSpeaking.value = false
                    onFinished?.invoke()
                }

                // Priority 1: ElevenLabs HD if explicitly preferred AND key configured
                if (preferElevenLabs && hasElevenLabs) {
                    val ok = elevenLabs.speak(
                        text = cleaned,
                        mode = mode,
                        emotion = emotion,
                        overrideKey = userElevenLabsApiKey,
                        onStart = { modelLabel ->
                            _activeVoiceBackend.value = "$modelLabel (${mode.displayName})"
                            _isSpeaking.value = true
                        },
                        onComplete = notifyComplete
                    )
                    if (ok) return@launch
                }

                // Priority 2: Direct Gemini API Natural Cloud Voice (2.5-preview-tts / 3.1 / 3.8)
                val userKey = userGeminiApiKey
                if (userKey.isNotBlank()) {
                    val directOk = geminiDirectTts.speakWithDirectTts(
                        apiKey = userKey,
                        text = cleaned,
                        mode = mode,
                        emotion = emotion,
                        onStart = { modelLabel ->
                            _activeVoiceBackend.value = "$modelLabel (${mode.geminiVoiceName.uppercase()})"
                            _isSpeaking.value = true
                        },
                        onComplete = notifyComplete
                    )
                    if (directOk) return@launch
                }

                // Priority 3: Firebase AI Logic Gemini Natural Cloud Voice (zero API key)
                val cloudOk = geminiCloudTts.speak(
                    text = cleaned,
                    mode = mode,
                    emotion = emotion,
                    onStart = {
                        _activeVoiceBackend.value = "GEMINI CLOUD (${mode.geminiVoiceName.uppercase()})"
                        _isSpeaking.value = true
                    },
                    onComplete = notifyComplete
                )
                if (cloudOk) return@launch

                // Priority 4: Secondary ElevenLabs HD backup
                if (!preferElevenLabs && hasElevenLabs) {
                    val backupOk = elevenLabs.speak(
                        text = cleaned,
                        mode = mode,
                        emotion = emotion,
                        overrideKey = userElevenLabsApiKey,
                        onStart = { modelLabel ->
                            _activeVoiceBackend.value = "$modelLabel (${mode.displayName})"
                            _isSpeaking.value = true
                        },
                        onComplete = notifyComplete
                    )
                    if (backupOk) return@launch
                }

                _isSpeaking.value = false
                _activeVoiceBackend.value = "CLOUD VOICE UNAVAILABLE"
                onErrorMessage("Natural cloud voice unavailable — check internet or enter Gemini / ElevenLabs key in Access Center.")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _isSpeaking.value = false
                _activeVoiceBackend.value = "CLOUD VOICE UNAVAILABLE"
                onErrorMessage("Cloud voice request failed. Check network or API key.")
            }
        }
    }

    fun stopSpeaking() {
        speakJob?.cancel()
        geminiDirectTts.stop()
        geminiCloudTts.stop()
        elevenLabs.stop()
        _isSpeaking.value = false
    }

    fun release() {
        scope.cancel()
        geminiDirectTts.stop()
        geminiCloudTts.stop()
        elevenLabs.stop()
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
