package com.example.core

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.ArrayDeque
import java.util.Locale
import java.util.UUID

data class TtsQueuedUtterance(
    val id: String,
    val text: String,
    val localeTag: String,
    val rate: Float,
    val pitch: Float,
    val isFemaleVoice: Boolean = false,
    val onStart: (() -> Unit)? = null,
    val onComplete: (() -> Unit)? = null
)

/**
 * Offline & Google-TTS fallback manager using UtteranceProgressListener FIFO queue,
 * high-quality Google voice selector (avoiding robotic eSpeak defaults), locale fallback chain,
 * and centralized AudioFocus.
 */
class LocalTtsQueueManager(
    private val context: Context,
    private val audioFocus: AudioFocusCoordinator
) {
    companion object {
        private const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"

        fun buildLocaleFallbackChain(preferredTag: String): List<Locale> {
            val tags = listOf(preferredTag, "bn-BD", "bn-IN", "hi-IN", "en-IN", "en-US")
                .distinctBy { it.lowercase(Locale.ROOT) }
            return tags.map { Locale.forLanguageTag(it) } + Locale.getDefault()
        }

        internal fun scoreVoiceCandidate(
            voiceName: String,
            voiceLocale: Locale,
            quality: Int,
            requiresNetwork: Boolean,
            notInstalled: Boolean,
            targetLocale: Locale,
            preferFemale: Boolean
        ): Int {
            if (notInstalled) return Int.MIN_VALUE
            if (!voiceLocale.language.equals(targetLocale.language, ignoreCase = true)) {
                return Int.MIN_VALUE
            }
            var score = 0
            if (voiceLocale.country.equals(targetLocale.country, ignoreCase = true)) {
                score += 60
            }
            score += when {
                quality >= Voice.QUALITY_VERY_HIGH -> 100
                quality >= Voice.QUALITY_HIGH -> 75
                quality >= Voice.QUALITY_NORMAL -> 35
                else -> -80
            }
            val lowerName = voiceName.lowercase(Locale.ROOT)
            if ("espeak" in lowerName || "pico" in lowerName) {
                score -= 200
            }
            if ("wavenet" in lowerName || "neural" in lowerName || "studio" in lowerName || "-x-" in lowerName || "local" in lowerName) {
                score += 25
            }
            if (!requiresNetwork) {
                score += 10
            }
            if (preferFemale) {
                if ("female" in lowerName || "sfg" in lowerName || "x-bn" in lowerName || "iob" in lowerName) {
                    score += 18
                } else if ("male" in lowerName && "female" !in lowerName) {
                    score -= 12
                }
            } else {
                if ("male" in lowerName && "female" !in lowerName) {
                    score += 14
                }
            }
            return score
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val queue = ArrayDeque<TtsQueuedUtterance>()
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var isInitializing = false
    private var activeUtterance: TtsQueuedUtterance? = null
    private var engineLabel: String = "GOOGLE VOICE (OFFLINE)"

    fun currentEngineLabel(): String = engineLabel

    fun enqueue(
        utterance: TtsQueuedUtterance,
        interruptExisting: Boolean
    ) {
        mainHandler.post {
            if (interruptExisting) {
                queue.clear()
                activeUtterance = null
                runCatching { tts?.stop() }
            }
            queue.addLast(utterance)
            if (!isInitialized) {
                initEngine()
            } else if (activeUtterance == null) {
                drainNext()
            }
        }
    }

    fun stopAndClear() {
        mainHandler.post {
            queue.clear()
            activeUtterance = null
            runCatching { tts?.stop() }
            audioFocus.abandonFocus()
        }
    }

    fun release() {
        mainHandler.post {
            queue.clear()
            activeUtterance = null
            runCatching {
                tts?.stop()
                tts?.shutdown()
            }
            tts = null
            isInitialized = false
            isInitializing = false
            audioFocus.abandonFocus()
        }
    }

    private fun initEngine(preferGoogle: Boolean = true) {
        if (isInitializing || isInitialized) return
        isInitializing = true
        val targetEngine = if (preferGoogle) GOOGLE_TTS_PACKAGE else null
        try {
            tts = TextToSpeech(context.applicationContext, { status ->
                mainHandler.post {
                    isInitializing = false
                    if (status == TextToSpeech.SUCCESS) {
                        val engine = tts
                        val hasAnySupportedLocale = engine != null && (
                            buildLocaleFallbackChain("bn-BD").any {
                                runCatching { engine.isLanguageAvailable(it) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED) >= TextToSpeech.LANG_AVAILABLE
                            } || runCatching { engine.isLanguageAvailable(Locale.getDefault()) }
                                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED) >= TextToSpeech.LANG_AVAILABLE
                        )
                        if (preferGoogle && !hasAnySupportedLocale) {
                            DiagnosticLogBuffer.recordWarn("LocalTTS", "Google TTS initialized with 0 supported locales; switching to system TTS.")
                            runCatching { tts?.shutdown() }
                            tts = null
                            initEngine(preferGoogle = false)
                            return@post
                        }
                        isInitialized = true
                        engineLabel = if (preferGoogle) "GOOGLE VOICE (OFFLINE)" else "DEVICE VOICE (OFFLINE)"
                        attachListener()
                        drainNext()
                    } else if (preferGoogle) {
                        DiagnosticLogBuffer.recordWarn("LocalTTS", "Google TTS unavailable; falling back to system default.")
                        runCatching { tts?.shutdown() }
                        tts = null
                        initEngine(preferGoogle = false)
                    } else {
                        DiagnosticLogBuffer.recordError("LocalTTS", "Local TTS initialization failed (status=$status)")
                        failAllPending()
                    }
                }
            }, targetEngine)
        } catch (e: Exception) {
            isInitializing = false
            if (preferGoogle) {
                initEngine(preferGoogle = false)
            } else {
                DiagnosticLogBuffer.recordError("LocalTTS", "TTS creation error", e)
                failAllPending()
            }
        }
    }

    private fun attachListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                mainHandler.post {
                    activeUtterance?.onStart?.invoke()
                }
            }

            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    val finished = activeUtterance
                    activeUtterance = null
                    finished?.onComplete?.invoke()
                    if (queue.isEmpty()) {
                        audioFocus.abandonFocus()
                    } else {
                        drainNext()
                    }
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                mainHandler.post {
                    DiagnosticLogBuffer.recordWarn("LocalTTS", "Utterance error ($errorCode) for $utteranceId")
                    val failed = activeUtterance
                    activeUtterance = null
                    failed?.onComplete?.invoke()
                    if (queue.isEmpty()) audioFocus.abandonFocus() else drainNext()
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                onError(utteranceId, TextToSpeech.ERROR)
            }
        })
    }

    private fun drainNext() {
        val engine = tts ?: return
        if (!isInitialized || activeUtterance != null) return
        val next = queue.pollFirst() ?: run {
            audioFocus.abandonFocus()
            return
        }

        val focusGranted = audioFocus.requestSpeechFocus(
            onLossStop = { stopAndClear() },
            onTransientPause = { stopAndClear() }
        )
        if (!focusGranted) {
            DiagnosticLogBuffer.recordWarn("LocalTTS", "Speech focus not immediately granted; speaking anyway.")
        }

        activeUtterance = next
        val chosenLocale = selectAvailableLocale(engine, next.localeTag)
        engine.language = chosenLocale
        selectBestGoogleVoice(engine, chosenLocale, next.isFemaleVoice)?.let { bestVoice ->
            runCatching { engine.voice = bestVoice }
        }
        engine.setSpeechRate(next.rate.coerceIn(0.6f, 1.8f))
        engine.setPitch(next.pitch.coerceIn(0.6f, 1.6f))

        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, next.id)
        }
        val result = engine.speak(next.text, TextToSpeech.QUEUE_FLUSH, params, next.id)
        if (result != TextToSpeech.SUCCESS) {
            DiagnosticLogBuffer.recordWarn("LocalTTS", "speak() returned error=$result on $engineLabel")
            activeUtterance = null
            next.onComplete?.invoke()
            drainNext()
        }
    }

    private fun selectBestGoogleVoice(
        engine: TextToSpeech,
        targetLocale: Locale,
        preferFemale: Boolean
    ): Voice? {
        val voices = runCatching { engine.voices }.getOrNull() ?: return null
        return voices.maxByOrNull { voice ->
            val notInstalled = voice.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true
            scoreVoiceCandidate(
                voiceName = voice.name.orEmpty(),
                voiceLocale = voice.locale ?: Locale.ROOT,
                quality = voice.quality,
                requiresNetwork = voice.isNetworkConnectionRequired,
                notInstalled = notInstalled,
                targetLocale = targetLocale,
                preferFemale = preferFemale
            )
        }?.takeIf { candidate ->
            val notInstalled = candidate.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true
            scoreVoiceCandidate(
                voiceName = candidate.name.orEmpty(),
                voiceLocale = candidate.locale ?: Locale.ROOT,
                quality = candidate.quality,
                requiresNetwork = candidate.isNetworkConnectionRequired,
                notInstalled = notInstalled,
                targetLocale = targetLocale,
                preferFemale = preferFemale
            ) > Int.MIN_VALUE
        }
    }

    private fun selectAvailableLocale(engine: TextToSpeech, preferredTag: String): Locale {
        for (candidate in buildLocaleFallbackChain(preferredTag)) {
            val res = runCatching { engine.isLanguageAvailable(candidate) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (res >= TextToSpeech.LANG_AVAILABLE) {
                return candidate
            }
        }
        val defRes = runCatching { engine.isLanguageAvailable(Locale.getDefault()) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        return if (defRes >= TextToSpeech.LANG_AVAILABLE) Locale.getDefault() else Locale.US
    }

    private fun failAllPending() {
        while (queue.isNotEmpty()) {
            queue.pollFirst()?.onComplete?.invoke()
        }
        activeUtterance = null
        audioFocus.abandonFocus()
    }
}

fun newUtteranceId(): String = UUID.randomUUID().toString()
