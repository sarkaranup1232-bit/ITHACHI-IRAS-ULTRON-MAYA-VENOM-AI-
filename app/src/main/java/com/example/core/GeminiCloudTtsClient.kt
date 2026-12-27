package com.example.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import android.util.Log
import com.example.ui.theme.CoreVisualMode
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream

private const val TAG = "GeminiCloudTts"
private val FIREBASE_TTS_MODELS = listOf(
    "gemini-3.1-flash-tts-preview"
)
private const val TTS_TIMEOUT_MS = 16_000L

/**
 * Matches instruction script to text script so Bengali/Hindi phrases never inherit
 * an American-English phonetic frontend from an English prompt prefix.
 */
internal fun buildNativeSpeechPrompt(
    clean: String,
    mode: CoreVisualMode,
    emotion: AgentEmotion = AgentEmotion.CALM
): String {
    val hasBengali = clean.any { it in '\u0980'..'\u09FF' }
    val hasHindi = !hasBengali && clean.any { it in '\u0900'..'\u097F' }

    val emotionTagBn = when (emotion) {
        AgentEmotion.ANGRY -> "তীব্র, রাগী ও দৃঢ় আবেগে"
        AgentEmotion.SAD -> "মৃদু, উদাস ও বিষণ্ণ সুরে"
        AgentEmotion.ABHIMAN -> "মিষ্টি অভিমানী ও একটু মনখারাপ করা সুরে"
        AgentEmotion.HAPPY -> "প্রাণবন্ত, হাসিখুশি ও উষ্ণ সুরে"
        AgentEmotion.CALM -> "শান্ত ও স্বাভাবিক সুরে"
    }
    val emotionTagHi = when (emotion) {
        AgentEmotion.ANGRY -> "गंभीर, गुस्से और तीव्र भाव में"
        AgentEmotion.SAD -> "उदास, धीमे और भावुक लहजे में"
        AgentEmotion.ABHIMAN -> "नाराज़ लेकिन प्यारे मान-अभिमान के लहजे में"
        AgentEmotion.HAPPY -> "खुशमिजाज़ और गर्मजोशी भरे लहजे में"
        AgentEmotion.CALM -> "शांत और स्वाभाविक लहजे में"
    }
    val emotionTagEn = when (emotion) {
        AgentEmotion.ANGRY -> "fierce, stern, angry intensity"
        AgentEmotion.SAD -> "soft, melancholic, quiet sorrow"
        AgentEmotion.ABHIMAN -> "sulky, pouty, emotionally hurt tenderness"
        AgentEmotion.HAPPY -> "warm, bright, cheerful warmth"
        AgentEmotion.CALM -> "composed, calm confidence"
    }

    return when {
        hasBengali -> when (mode) {
            CoreVisualMode.MAYA -> "$emotionTagBn, নরম, মধুর, আবেগপূর্ণ ও স্বাভাবিক মিষ্টি বাংলা নারী কণ্ঠে পরিষ্কারভাবে বলুন:\n$clean"
            CoreVisualMode.IRIS -> "$emotionTagBn, ঝকঝকে, চটপটে, স্পষ্ট ও বুদ্ধিদীপ্ত আধুনিক বাংলা কণ্ঠে বলুন:\n$clean"
            CoreVisualMode.VENOM -> "$emotionTagBn, অতি ভারী, মোটা গলা, বুক কাঁপানো গভীর ভৌতিক রাক্ষুসে সিম্বায়োট কণ্ঠে নাটকীয়ভাবে বলুন:\n$clean"
            CoreVisualMode.ITACHI -> "$emotionTagBn, ভারী, ধীর, শান্ত, রহস্যময় ও গভীর গম্ভীর পুরুষ কণ্ঠে বলুন:\n$clean"
            CoreVisualMode.ULTRON -> "$emotionTagBn, শীতল, মোটা গলা, যান্ত্রিক, কর্তৃত্বপূর্ণ ও ভারী গম্ভীর সুপার-এআই পুরুষ কণ্ঠে বলুন:\n$clean"
        }
        hasHindi -> when (mode) {
            CoreVisualMode.MAYA -> "$emotionTagHi, स्वाभाविक मधुर और कोमल हिंदी महिला आवाज़ में बोलें:\n$clean"
            CoreVisualMode.IRIS -> "$emotionTagHi, तेज़, स्पष्ट और बुद्धिमान आधुनिक हिंदी आवाज़ में बोलें:\n$clean"
            CoreVisualMode.VENOM -> "$emotionTagHi, बेहद भारी, मोटी, गूंजती और डरावनी भूतिया राक्षसी सिम्बायोट आवाज़ में बोलें:\n$clean"
            CoreVisualMode.ITACHI -> "$emotionTagHi, शांत, रहस्यमय, गहरी और भारी पुरुष आवाज़ में बोलें:\n$clean"
            CoreVisualMode.ULTRON -> "$emotionTagHi, ठंडी, मोटी, दमदार और भारी सुपर-एआई पुरुष आवाज़ में बोलें:\n$clean"
        }
        else -> when (mode) {
            CoreVisualMode.VENOM -> "Speak in an ultra-deep, thick, heavy chest-rumbling, eerie ghostly dark symbiote monster bass voice with $emotionTagEn:\n$clean"
            CoreVisualMode.MAYA -> "Speak in a warm, natural, expressive feminine voice with $emotionTagEn:\n$clean"
            CoreVisualMode.IRIS -> "Speak in a crisp, energetic, bright intelligent futuristic voice with $emotionTagEn:\n$clean"
            CoreVisualMode.ITACHI -> "Speak in a calm, stoic, thick low baritone shinobi male voice with $emotionTagEn:\n$clean"
            CoreVisualMode.ULTRON -> "Speak in a cold, commanding, thick chest-deep metallic AI commander bass voice with $emotionTagEn:\n$clean"
        }
    }
}

/**
 * Google Cloud Gemini Native Speech synthesis via Firebase AI Logic (zero API key required).
 * Renders natural expressive studio voices per agent over USAGE_MEDIA with WAV/MediaPlayer,
 * per-agent PCM FX shaping (including ghostly symbiote audio for VENOM), and AudioFocus management.
 */
class GeminiCloudTtsClient(private val context: Context) {
    @Volatile
    private var mediaPlayer: MediaPlayer? = null

    @Volatile
    private var focusRequest: AudioFocusRequest? = null

    @Volatile
    private var cancelled = false

    @OptIn(PublicPreviewAPI::class)
    private suspend fun synthesizeToFile(
        text: String,
        mode: CoreVisualMode,
        emotion: AgentEmotion,
        targetBaseFile: (ext: String) -> File
    ): File? {
        val clean = text.trim().take(800)
        if (clean.isEmpty()) return null
        val prompt = buildNativeSpeechPrompt(clean, mode, emotion)

        for (modelName in FIREBASE_TTS_MODELS) {
            if (cancelled) return null
            try {
                val inlineAudio = withContext(Dispatchers.IO) {
                    withTimeout(TTS_TIMEOUT_MS) {
                        val ttsModel = Firebase.ai.generativeModel(
                            modelName = modelName,
                            generationConfig = generationConfig {
                                responseModalities = listOf(ResponseModality.AUDIO)
                                speechConfig = SpeechConfig(voice = Voice(mode.geminiVoiceName))
                            }
                        )
                        val response = ttsModel.generateContent(prompt)
                        response.inlineDataParts.firstOrNull { it.mimeType.startsWith("audio/", ignoreCase = true) }
                    }
                } ?: continue

                if (cancelled) return null
                val bytes = inlineAudio.inlineData
                val mime = inlineAudio.mimeType.lowercase()
                if (bytes.isEmpty()) continue

                return withContext(Dispatchers.IO) {
                    if (mime.contains("l16") || mime.contains("pcm")) {
                        val sampleRate = extractSampleRate(mime)
                        val shapedPcm = PersonaAudioProcessor.applyPersonaAudioFx(bytes, sampleRate, mode)
                        val file = targetBaseFile("wav")
                        writePcmAsWavFile(shapedPcm, sampleRate, file)
                        file
                    } else {
                        val ext = when {
                            mime.contains("wav") -> "wav"
                            mime.contains("ogg") -> "ogg"
                            else -> "mp3"
                        }
                        val file = targetBaseFile(ext)
                        FileOutputStream(file).use { it.write(bytes) }
                        file
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Firebase TTS $modelName failed (${e.localizedMessage})", e)
                DiagnosticLogBuffer.recordWarn(TAG, "Firebase Safety TTS ($modelName) failed: ${e.localizedMessage ?: "error"}")
            }
        }
        Log.w(TAG, "All Firebase Gemini TTS models unavailable for ${mode.displayName}")
        return null
    }

    suspend fun speak(
        text: String,
        mode: CoreVisualMode,
        emotion: AgentEmotion = AgentEmotion.CALM,
        cacheKey: String? = null,
        onStart: () -> Unit,
        onComplete: () -> Unit
    ): Boolean {
        val clean = text.trim().take(800)
        if (clean.isEmpty()) return false
        cancelled = false

        if (cacheKey != null) {
            val cachedWav = PersonaAudioProcessor.resolveCacheFile(context, "gemini", cacheKey, "wav")
            if (cachedWav.exists() && cachedWav.length() > 512L) {
                if (playFileWithMediaPlayer(cachedWav, mode, onStart, onComplete)) {
                    return true
                }
            }
        }

        val playableFile = synthesizeToFile(
            text = clean,
            mode = mode,
            emotion = emotion,
            targetBaseFile = { ext ->
                if (cacheKey != null) {
                    PersonaAudioProcessor.resolveCacheFile(context, "gemini", cacheKey, ext)
                } else {
                    File(context.cacheDir, "gemini_cloud_tts.$ext")
                }
            }
        ) ?: return false

        return playFileWithMediaPlayer(playableFile, mode, onStart, onComplete)
    }

    suspend fun prewarmCache(
        text: String,
        mode: CoreVisualMode,
        emotion: AgentEmotion = AgentEmotion.CALM,
        cacheKey: String
    ): Boolean {
        val existing = PersonaAudioProcessor.resolveCacheFile(context, "gemini", cacheKey, "wav")
        if (existing.exists() && existing.length() > 512L) return true
        return synthesizeToFile(
            text = text,
            mode = mode,
            emotion = emotion,
            targetBaseFile = { ext -> PersonaAudioProcessor.resolveCacheFile(context, "gemini", cacheKey, ext) }
        ) != null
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
            Log.e(TAG, "MediaPlayer Gemini playback failed", e)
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

internal fun writePcmAsWavFile(pcmBytes: ByteArray, sampleRate: Int, outFile: File) {
    val channels = 1
    val bitsPerSample = 16
    val byteRate = sampleRate * channels * bitsPerSample / 8
    val blockAlign = channels * bitsPerSample / 8
    val dataLen = pcmBytes.size
    val totalDataLen = dataLen + 36

    val header = ByteArray(44).apply {
        this[0] = 'R'.code.toByte(); this[1] = 'I'.code.toByte(); this[2] = 'F'.code.toByte(); this[3] = 'F'.code.toByte()
        this[4] = (totalDataLen and 0xff).toByte()
        this[5] = ((totalDataLen shr 8) and 0xff).toByte()
        this[6] = ((totalDataLen shr 16) and 0xff).toByte()
        this[7] = ((totalDataLen shr 24) and 0xff).toByte()
        this[8] = 'W'.code.toByte(); this[9] = 'A'.code.toByte(); this[10] = 'V'.code.toByte(); this[11] = 'E'.code.toByte()
        this[12] = 'f'.code.toByte(); this[13] = 'm'.code.toByte(); this[14] = 't'.code.toByte(); this[15] = ' '.code.toByte()
        this[16] = 16; this[17] = 0; this[18] = 0; this[19] = 0
        this[20] = 1; this[21] = 0
        this[22] = channels.toByte(); this[23] = 0
        this[24] = (sampleRate and 0xff).toByte()
        this[25] = ((sampleRate shr 8) and 0xff).toByte()
        this[26] = ((sampleRate shr 16) and 0xff).toByte()
        this[27] = ((sampleRate shr 24) and 0xff).toByte()
        this[28] = (byteRate and 0xff).toByte()
        this[29] = ((byteRate shr 8) and 0xff).toByte()
        this[30] = ((byteRate shr 16) and 0xff).toByte()
        this[31] = ((byteRate shr 24) and 0xff).toByte()
        this[32] = blockAlign.toByte(); this[33] = 0
        this[34] = bitsPerSample.toByte(); this[35] = 0
        this[36] = 'd'.code.toByte(); this[37] = 'a'.code.toByte(); this[38] = 't'.code.toByte(); this[39] = 'a'.code.toByte()
        this[40] = (dataLen and 0xff).toByte()
        this[41] = ((dataLen shr 8) and 0xff).toByte()
        this[42] = ((dataLen shr 16) and 0xff).toByte()
        this[43] = ((dataLen shr 24) and 0xff).toByte()
    }

    FileOutputStream(outFile).use { fos ->
        fos.write(header)
        fos.write(pcmBytes)
    }
}
