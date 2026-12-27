package com.example.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.ui.theme.CoreVisualMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

private const val TAG = "ElevenLabsTts"
private const val PLACEHOLDER_KEY = "MY_ELEVENLABS_API_KEY"

private val ELEVENLABS_MODELS = listOf(
    "eleven_multilingual_v2",
    "eleven_flash_v2_5"
)

class ElevenLabsTtsClient(private val context: Context) {
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(16, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var mediaPlayer: MediaPlayer? = null

    @Volatile
    private var activeAudioFocusRequest: AudioFocusRequest? = null

    @Volatile
    private var cancelled = false

    private fun resolveApiKey(overrideKey: String): String {
        val local = overrideKey.trim()
        if (local.isNotBlank() && local != PLACEHOLDER_KEY) return local
        val buildKey = try {
            BuildConfig.ELEVENLABS_API_KEY
        } catch (_: Exception) {
            ""
        }.trim()
        return if (buildKey.isNotBlank() && buildKey != PLACEHOLDER_KEY) buildKey else ""
    }

    fun isConfigured(overrideKey: String = ""): Boolean = resolveApiKey(overrideKey).isNotBlank()

    suspend fun speak(
        text: String,
        mode: CoreVisualMode,
        emotion: AgentEmotion = AgentEmotion.CALM,
        overrideKey: String = "",
        cacheKey: String? = null,
        onStart: (modelLabel: String) -> Unit,
        onComplete: () -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey(overrideKey)
        if (apiKey.isBlank()) return@withContext false
        val trimmed = text.take(900).trim()
        if (trimmed.isEmpty()) return@withContext false
        cancelled = false

        if (cacheKey != null) {
            val cachedMp3 = PersonaAudioProcessor.resolveCacheFile(context, "elevenlabs", cacheKey, "mp3")
            if (cachedMp3.exists() && cachedMp3.length() > 512L) {
                val played = playCachedFile(cachedMp3, mode, "ELEVENLABS HD", onStart, onComplete)
                if (played) return@withContext true
            }
        }

        val hasBengali = trimmed.any { it in '\u0980'..'\u09FF' }
        val hasHindi = trimmed.any { it in '\u0900'..'\u097F' }
        val detectedIsoLang = when {
            hasBengali -> "bn"
            hasHindi -> "hi"
            else -> null
        }

        val (baseStability, similarity, baseStyle) = when (mode) {
            CoreVisualMode.VENOM -> Triple(0.28, 0.88, 0.72)
            CoreVisualMode.MAYA -> Triple(0.46, 0.82, 0.45)
            CoreVisualMode.IRIS -> Triple(0.58, 0.78, 0.28)
            CoreVisualMode.ITACHI -> Triple(0.68, 0.80, 0.16)
            CoreVisualMode.ULTRON -> Triple(0.62, 0.85, 0.34)
        }
        val (stability, style) = when (emotion) {
            AgentEmotion.ANGRY -> (baseStability - 0.14).coerceAtLeast(0.20) to (baseStyle + 0.32).coerceAtMost(0.95)
            AgentEmotion.ABHIMAN -> (baseStability - 0.08).coerceAtLeast(0.25) to (baseStyle + 0.22).coerceAtMost(0.85)
            AgentEmotion.SAD -> (baseStability + 0.12).coerceAtMost(0.85) to (baseStyle - 0.10).coerceAtLeast(0.10)
            AgentEmotion.HAPPY -> (baseStability - 0.04).coerceAtLeast(0.28) to (baseStyle + 0.16).coerceAtMost(0.80)
            AgentEmotion.CALM -> baseStability to baseStyle
        }

        for (modelId in ELEVENLABS_MODELS) {
            if (cancelled) return@withContext false
            try {
                val payload = JSONObject().apply {
                    put("text", trimmed)
                    put("model_id", modelId)
                    if (modelId == "eleven_flash_v2_5" && detectedIsoLang != null) {
                        put("language_code", detectedIsoLang)
                    }
                    put(
                        "voice_settings",
                        JSONObject().apply {
                            put("stability", stability)
                            put("similarity_boost", similarity)
                            put("style", style)
                            put("use_speaker_boost", true)
                        }
                    )
                }

                val request = Request.Builder()
                    .url("https://api.elevenlabs.io/v1/text-to-speech/${mode.elevenLabsVoiceId}")
                    .addHeader("xi-api-key", apiKey)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Accept", "audio/mpeg")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val msg = "ElevenLabs $modelId HTTP ${response.code}"
                        Log.w(TAG, msg)
                        DiagnosticLogBuffer.recordWarn(TAG, "$msg — falling back to Google Safety TTS.")
                        return@use
                    }
                    val bytes = response.body?.bytes() ?: return@use
                    if (bytes.isEmpty()) return@use

                    val cacheFile = if (cacheKey != null) {
                        PersonaAudioProcessor.resolveCacheFile(context, "elevenlabs", cacheKey, "mp3")
                    } else {
                        File(context.cacheDir, "mousomi_elevenlabs_tts.mp3")
                    }
                    FileOutputStream(cacheFile).use { it.write(bytes) }

                    val label = if (modelId.contains("flash")) "ELEVENLABS FLASH" else "ELEVENLABS HD"
                    val played = playCachedFile(cacheFile, mode, label, onStart, onComplete)
                    if (played) return@withContext true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "ElevenLabs $modelId failed: ${e.message}")
                DiagnosticLogBuffer.recordWarn(TAG, "ElevenLabs $modelId error: ${e.localizedMessage}")
            }
        }
        false
    }

    private suspend fun playCachedFile(
        cacheFile: File,
        mode: CoreVisualMode,
        label: String,
        onStart: (modelLabel: String) -> Unit,
        onComplete: () -> Unit
    ): Boolean = withContext(Dispatchers.Main) {
        stopActivePlaybackOnly()
        if (cancelled) return@withContext false
        try {
            requestSpeechAudioFocus()
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setVolume(1.0f, 1.0f)
                setDataSource(cacheFile.absolutePath)
                setOnPreparedListener { player ->
                    if (cancelled) {
                        stopActivePlaybackOnly()
                        return@setOnPreparedListener
                    }
                    PersonaAudioProcessor.applyPlaybackParams(player, mode)
                    onStart(label)
                    player.start()
                }
                setOnCompletionListener {
                    stopActivePlaybackOnly()
                    onComplete()
                }
                setOnErrorListener { _, _, _ ->
                    stopActivePlaybackOnly()
                    onComplete()
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
            true
        } catch (e: Exception) {
            Log.e(TAG, "MediaPlayer ElevenLabs failed", e)
            DiagnosticLogBuffer.recordWarn(TAG, "ElevenLabs playback failed: ${e.localizedMessage}")
            abandonSpeechAudioFocus()
            false
        }
    }

    private fun requestSpeechAudioFocus() {
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .build()
                activeAudioFocusRequest = req
                am.requestAudioFocus(req)
            }
        } catch (_: Exception) {
        }
    }

    private fun abandonSpeechAudioFocus() {
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activeAudioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                activeAudioFocusRequest = null
            }
        } catch (_: Exception) {
        }
    }

    private fun stopActivePlaybackOnly() {
        try {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        } catch (_: Exception) {
        }
        mediaPlayer = null
        abandonSpeechAudioFocus()
    }

    fun stop() {
        cancelled = true
        stopActivePlaybackOnly()
    }
}
