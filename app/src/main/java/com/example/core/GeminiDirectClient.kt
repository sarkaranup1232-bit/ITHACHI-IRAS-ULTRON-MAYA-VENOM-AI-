package com.example.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import android.util.Base64
import android.util.Log
import com.example.ui.theme.CoreVisualMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

private const val TAG = "GeminiDirectClient"
private const val GEMINI_API_BASE = "https://generativelanguage.googleapis.com/v1beta/models"

/**
 * Fast free-tier & natural Cloud TTS Gemini models used when the user saves their
 * own Gemini API key in the app (never hardcoded with a secret key).
 */
object GeminiModelPresets {
    val FAST_TEXT_MODELS = listOf(
        "gemini-4-hydrogen",
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash"
    )
    val CLOUD_TTS_MODELS = listOf(
        "gemini-3.1-flash-tts-preview",
        "gemini-3.8-flash-tts",
        "gemini-3.8-flash-lite-tts"
    )
}

data class GeminiDirectResult(
    val text: String,
    val modelUsed: String,
    val groundedWithGoogle: Boolean,
    val sourceTitles: List<String>,
    val sourceLinks: List<GroundedChunkLink> = emptyList()
)

sealed interface ApiKeyVerificationResult {
    data class Valid(val modelsAvailable: Int) : ApiKeyVerificationResult
    data class Invalid(val reason: String) : ApiKeyVerificationResult
    data object Offline : ApiKeyVerificationResult
}

/**
 * Direct Gemini REST API Client activated when the user supplies their own Gemini API key
 * inside the app's local DataStore box:
 * - Real-time Google Search grounding (`tools: [{ "google_search": {} }]`)
 * - Natural Gemini 3.1 / 3.8 Cloud Voice TTS with cached fast-path model selection & clean WAV playback
 */
class GeminiDirectClient(private val context: Context) {

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(28, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val ttsClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(16, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var mediaPlayer: MediaPlayer? = null

    @Volatile
    private var focusRequest: AudioFocusRequest? = null

    @Volatile
    private var cancelled = false

    @Volatile
    private var workingTtsModel: String? = null

    suspend fun generateWithGoogleSearch(
        apiKey: String,
        systemInstruction: String,
        historyPairs: List<Pair<String, String>>,
        userPrompt: String
    ): GeminiDirectResult? = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) return@withContext null

        for (model in GeminiModelPresets.FAST_TEXT_MODELS) {
            val grounded = callTextModel(
                apiKey = cleanKey,
                model = model,
                systemInstruction = systemInstruction,
                historyPairs = historyPairs,
                userPrompt = userPrompt,
                enableGoogleSearch = true
            )
            if (grounded != null) return@withContext grounded

            val plain = callTextModel(
                apiKey = cleanKey,
                model = model,
                systemInstruction = systemInstruction,
                historyPairs = historyPairs,
                userPrompt = userPrompt,
                enableGoogleSearch = false
            )
            if (plain != null) return@withContext plain
        }
        null
    }

    suspend fun verifyApiKey(apiKey: String): ApiKeyVerificationResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext ApiKeyVerificationResult.Invalid("API key is empty.")
        }
        try {
            val req = Request.Builder()
                .url("$GEMINI_API_BASE?key=$cleanKey")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                when (resp.code) {
                    in 200..299 -> {
                        val bodyStr = resp.body?.string().orEmpty()
                        val count = runCatching {
                            JSONObject(bodyStr).optJSONArray("models")?.length() ?: 1
                        }.getOrDefault(1)
                        ApiKeyVerificationResult.Valid(count.coerceAtLeast(1))
                    }
                    400, 401, 403 -> ApiKeyVerificationResult.Invalid("Invalid or unauthorized Gemini API key.")
                    429 -> ApiKeyVerificationResult.Invalid("API key recognized, but quota rate limit reached.")
                    else -> ApiKeyVerificationResult.Invalid("Verification temporarily unavailable (HTTP ${resp.code}).")
                }
            }
        } catch (_: java.net.UnknownHostException) {
            ApiKeyVerificationResult.Offline
        } catch (_: java.net.ConnectException) {
            ApiKeyVerificationResult.Offline
        } catch (_: java.net.SocketTimeoutException) {
            ApiKeyVerificationResult.Offline
        } catch (_: Exception) {
            ApiKeyVerificationResult.Invalid("Could not verify API key right now. Check connection.")
        }
    }

    private fun callTextModel(
        apiKey: String,
        model: String,
        systemInstruction: String,
        historyPairs: List<Pair<String, String>>,
        userPrompt: String,
        enableGoogleSearch: Boolean
    ): GeminiDirectResult? {
        return try {
            val contents = JSONArray()
            historyPairs.takeLast(10).forEach { (role, text) ->
                if (text.isNotBlank()) {
                    contents.put(
                        JSONObject().apply {
                            put("role", if (role == "user") "user" else "model")
                            put("parts", JSONArray().put(JSONObject().put("text", text)))
                        }
                    )
                }
            }
            contents.put(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                }
            )

            val payload = JSONObject().apply {
                if (systemInstruction.isNotBlank()) {
                    put(
                        "system_instruction",
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", systemInstruction))
                        )
                    )
                }
                put("contents", contents)
                if (enableGoogleSearch) {
                    put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
                }
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("temperature", 0.7)
                        put("maxOutputTokens", 512)
                    }
                )
            }

            val request = Request.Builder()
                .url("$GEMINI_API_BASE/$model:generateContent?key=$apiKey")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    Log.w(TAG, "Direct Gemini $model (search=$enableGoogleSearch) HTTP ${response.code}")
                    return null
                }
                val root = JSONObject(bodyStr)
                val candidates = root.optJSONArray("candidates") ?: return null
                if (candidates.length() == 0) return null
                val candidate = candidates.getJSONObject(0)
                val parts = candidate.optJSONObject("content")?.optJSONArray("parts") ?: return null

                val sb = StringBuilder()
                for (i in 0 until parts.length()) {
                    val t = parts.optJSONObject(i)?.optString("text").orEmpty()
                    if (t.isNotEmpty()) sb.append(t)
                }
                val finalText = sb.toString().trim()
                if (finalText.isBlank()) return null

                val groundingMeta = candidate.optJSONObject("groundingMetadata")
                val webQueries = groundingMeta?.optJSONArray("webSearchQueries")
                val chunks = groundingMeta?.optJSONArray("groundingChunks")
                val titles = mutableListOf<String>()
                val links = mutableListOf<GroundedChunkLink>()
                if (chunks != null) {
                    for (i in 0 until minOf(chunks.length(), 6)) {
                        val web = chunks.optJSONObject(i)?.optJSONObject("web") ?: continue
                        val title = web.optString("title").orEmpty().trim()
                        val uri = web.optString("uri").orEmpty().trim()
                        if (title.isNotBlank()) titles.add(title)
                        if (uri.startsWith("http")) {
                            links.add(
                                GroundedChunkLink(
                                    title = title.ifBlank { uri.removePrefix("https://").substringBefore("/") },
                                    url = uri
                                )
                            )
                        }
                    }
                }
                val grounded = (webQueries != null && webQueries.length() > 0) || titles.isNotEmpty() || links.isNotEmpty()
                GeminiDirectResult(
                    text = finalText,
                    modelUsed = model,
                    groundedWithGoogle = grounded,
                    sourceTitles = titles,
                    sourceLinks = links
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Direct Gemini $model error: ${e.message}")
            null
        }
    }

    suspend fun speakWithDirectTts(
        apiKey: String,
        text: String,
        mode: CoreVisualMode,
        emotion: AgentEmotion = AgentEmotion.CALM,
        cacheKey: String? = null,
        onStart: (modelLabel: String) -> Unit,
        onComplete: () -> Unit
    ): Boolean {
        val cleanKey = apiKey.trim()
        val cleanText = text.trim().take(800)
        if (cleanKey.isBlank() || cleanText.isEmpty()) return false
        cancelled = false

        if (cacheKey != null) {
            val cachedWav = PersonaAudioProcessor.resolveCacheFile(context, "gemini_direct", cacheKey, "wav")
            if (cachedWav.exists() && cachedWav.length() > 512L) {
                if (playFileWithMediaPlayer(cachedWav, mode, { onStart("GEMINI DIRECT") }, onComplete)) {
                    return true
                }
            }
        }

        val prompt = buildNativeSpeechPrompt(cleanText, mode, emotion)

        val orderedModels = buildList {
            workingTtsModel?.let { add(it) }
            GeminiModelPresets.CLOUD_TTS_MODELS.forEach { if (it !in this) add(it) }
        }

        for (ttsModel in orderedModels) {
            if (cancelled) return false
            try {
                val audioPair = withContext(Dispatchers.IO) {
                    val payload = JSONObject().apply {
                        put(
                            "contents",
                            JSONArray().put(
                                JSONObject().apply {
                                    put("role", "user")
                                    put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                                }
                            )
                        )
                        put(
                            "generationConfig",
                            JSONObject().apply {
                                put("responseModalities", JSONArray().put("AUDIO"))
                                put(
                                    "speechConfig",
                                    JSONObject().put(
                                        "voiceConfig",
                                        JSONObject().put(
                                            "prebuiltVoiceConfig",
                                            JSONObject().put("voiceName", mode.geminiVoiceName)
                                        )
                                    )
                                )
                            }
                        )
                    }

                    val request = Request.Builder()
                        .url("$GEMINI_API_BASE/$ttsModel:generateContent?key=$cleanKey")
                        .addHeader("Content-Type", "application/json")
                        .post(payload.toString().toRequestBody("application/json".toMediaType()))
                        .build()

                    ttsClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            Log.w(TAG, "Direct TTS $ttsModel HTTP ${response.code}")
                            return@withContext null
                        }
                        val root = JSONObject(response.body?.string().orEmpty())
                        val parts = root.optJSONArray("candidates")
                            ?.optJSONObject(0)
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts") ?: return@withContext null

                        for (i in 0 until parts.length()) {
                            val inline = parts.optJSONObject(i)?.optJSONObject("inlineData") ?: continue
                            val mime = inline.optString("mimeType").lowercase()
                            val b64 = inline.optString("data")
                            if (b64.isNotBlank() && mime.startsWith("audio/")) {
                                return@withContext mime to Base64.decode(b64, Base64.DEFAULT)
                            }
                        }
                        null
                    }
                } ?: continue

                if (cancelled) return false
                val (mime, bytes) = audioPair
                if (bytes.isEmpty()) continue
                workingTtsModel = ttsModel

                val shortLabel = when {
                    ttsModel.contains("2.5-pro") -> "GEMINI 2.5 PRO TTS"
                    ttsModel.contains("2.5") -> "GEMINI 2.5 TTS"
                    ttsModel.contains("3.8-flash-lite") -> "GEMINI 3.8 LITE TTS"
                    ttsModel.contains("3.8") -> "GEMINI 3.8 TTS"
                    else -> "GEMINI 3.1 TTS"
                }

                val playableFile = withContext(Dispatchers.IO) {
                    if (mime.contains("l16") || mime.contains("pcm")) {
                        val sampleRate = extractSampleRate(mime)
                        val shapedPcm = PersonaAudioProcessor.applyPersonaAudioFx(bytes, sampleRate, mode)
                        val file = if (cacheKey != null) {
                            PersonaAudioProcessor.resolveCacheFile(context, "gemini_direct", cacheKey, "wav")
                        } else {
                            File(context.cacheDir, "gemini_direct_tts.wav")
                        }
                        writePcmAsWavFile(shapedPcm, sampleRate, file)
                        file
                    } else {
                        val ext = when {
                            mime.contains("wav") -> "wav"
                            mime.contains("ogg") -> "ogg"
                            else -> "mp3"
                        }
                        val file = if (cacheKey != null) {
                            PersonaAudioProcessor.resolveCacheFile(context, "gemini_direct", cacheKey, ext)
                        } else {
                            File(context.cacheDir, "gemini_direct_tts.$ext")
                        }
                        FileOutputStream(file).use { it.write(bytes) }
                        file
                    }
                }

                return playFileWithMediaPlayer(playableFile, mode, { onStart(shortLabel) }, onComplete)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Direct TTS $ttsModel error: ${e.message}")
            }
        }
        return false
    }

    private fun extractSampleRate(mime: String): Int {
        val match = Regex("rate=(\\d+)").find(mime)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(8000, 48000) ?: 24000
    }

    private fun requestSpeechFocus() {
        runCatching {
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
                focusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            }
        }
    }

    private fun abandonSpeechFocus() {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        }
    }

    private suspend fun playFileWithMediaPlayer(
        file: File,
        mode: CoreVisualMode,
        onStart: () -> Unit,
        onComplete: () -> Unit
    ): Boolean = withContext(Dispatchers.Main) {
        stopActivePlaybackOnly()
        if (cancelled) return@withContext false
        try {
            requestSpeechFocus()
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setVolume(1.0f, 1.0f)
                setDataSource(file.absolutePath)
                setOnPreparedListener { player ->
                    if (cancelled) {
                        stopActivePlaybackOnly()
                        return@setOnPreparedListener
                    }
                    PersonaAudioProcessor.applyPlaybackParams(player, mode)
                    onStart()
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
            Log.e(TAG, "Direct MediaPlayer playback failed", e)
            abandonSpeechFocus()
            false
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
        abandonSpeechFocus()
    }

    fun stop() {
        cancelled = true
        stopActivePlaybackOnly()
    }
}
