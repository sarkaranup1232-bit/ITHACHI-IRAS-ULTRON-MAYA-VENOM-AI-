package com.example.core

import android.content.Context
import android.media.PlaybackParams
import android.os.Build
import com.example.ui.theme.CoreVisualMode
import java.io.File
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Per-agent acoustic character shaping & cached activation audio lookup:
 * - VENOM: eerie, ghostly symbiote dual-voice ("একটু ভূতের মত") with sub-octave shadow,
 *   multi-tap haunting cavern echo, and subtle spectral shimmer.
 * - ULTRON: cold titanium chamber comb resonance & heavy commanding presence.
 * - ITACHI: calm, meditative shinobi temple air tail.
 * - IRIS: crisp holographic presence sheen.
 * - MAYA: pure warm natural silk voice.
 */
object PersonaAudioProcessor {

    private const val CACHE_DIR_NAME = "mousomi_voice_cache_v3"

    fun playbackParamsFor(mode: CoreVisualMode): Pair<Float, Float> {
        val pitch = mode.ttsPitch.coerceIn(0.58f, 1.32f)
        val speed = mode.ttsRate.coerceIn(0.82f, 1.18f)
        return pitch to speed
    }

    fun applyPlaybackParams(player: android.media.MediaPlayer, mode: CoreVisualMode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val (pitch, speed) = playbackParamsFor(mode)
        runCatching {
            player.playbackParams = PlaybackParams()
                .setPitch(pitch)
                .setSpeed(speed)
        }
    }

    fun resolveCacheFile(context: Context, providerTag: String, cacheKey: String, ext: String): File {
        val dir = File(context.cacheDir, CACHE_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
        val safeKey = "${providerTag}_${cacheKey}".replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(dir, "$safeKey.$ext")
    }

    /**
     * Shapes raw 16-bit signed little-endian mono PCM per agent character before WAV framing.
     */
    fun applyPersonaAudioFx(pcmBytes: ByteArray, sampleRate: Int, mode: CoreVisualMode): ByteArray {
        val inputSamplesCount = pcmBytes.size / 2
        if (inputSamplesCount < 64) return pcmBytes

        val src = FloatArray(inputSamplesCount)
        for (i in 0 until inputSamplesCount) {
            val lo = pcmBytes[i * 2].toInt() and 0xFF
            val hi = pcmBytes[i * 2 + 1].toInt()
            val sample = (hi shl 8) or lo
            src[i] = sample.toFloat() / 32768f
        }

        val shaped: FloatArray = when (mode) {
            CoreVisualMode.VENOM -> shapeVenomGhostSymbiote(src, sampleRate)
            CoreVisualMode.ULTRON -> shapeUltronTitaniumAi(src, sampleRate)
            CoreVisualMode.ITACHI -> shapeItachiShinobiHall(src, sampleRate)
            CoreVisualMode.IRIS -> shapeIrisHoloClarity(src, sampleRate)
            CoreVisualMode.MAYA -> shapeMayaWarmSilk(src)
        }

        val out = ByteArray(shaped.size * 2)
        for (i in shaped.indices) {
            // Soft headroom ceiling guard prevents harsh digital clipping on combined echoes
            val limited = tanh(shaped[i].toDouble() * 1.04).toFloat().coerceIn(-0.98f, 0.98f)
            val s = (limited * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i * 2] = (s and 0xFF).toByte()
            out[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }
        return out
    }

    private fun shapeVenomGhostSymbiote(src: FloatArray, sampleRate: Int): FloatArray {
        // Tail padding (+300ms) so the eerie ghostly cavern decay isn't cut short
        val tailSamples = (sampleRate * 0.30f).toInt().coerceAtLeast(1000)
        val total = src.size + tailSamples
        val out = FloatArray(total)

        val dSub = (sampleRate * 0.015f).toInt().coerceAtLeast(1)
        val dTap1 = (sampleRate * 0.036f).toInt().coerceAtLeast(1)
        val dTap2 = (sampleRate * 0.084f).toInt().coerceAtLeast(1)
        val dTap3 = (sampleRate * 0.155f).toInt().coerceAtLeast(1)
        val tremoloFreq = 5.4 * 2.0 * PI / sampleRate.toDouble()

        var lowShadow = 0f
        var chestBass = 0f
        for (i in 0 until total) {
            val dry = if (i < src.size) src[i] else 0f
            // Heavy chest low-pass resonance thickens vocal body for monstrous symbiote weight
            chestBass = chestBass * 0.87f + dry * 0.13f
            val growlDry = tanh((dry * 0.92f + chestBass * 0.62f).toDouble() * 1.38).toFloat() * 0.90f

            // Staggered half-speed deep symbiote under-voice shadow + eerie cavern reflections
            val subIdx = (i / 2)
            val rawSub = if (subIdx < src.size) src[subIdx] else 0f
            lowShadow = lowShadow * 0.80f + rawSub * 0.20f

            val tap1 = if (i >= dTap1 && i - dTap1 < src.size) src[i - dTap1] else 0f
            val tap2 = if (i >= dTap2 && i - dTap2 < src.size) src[i - dTap2] else 0f
            val tap3 = if (i >= dTap3 && i - dTap3 < src.size) src[i - dTap3] else 0f
            val subDelay = if (i >= dSub && i - dSub < src.size) src[i - dSub] else 0f

            // Sinister spectral shimmer on the ghostly reflections
            val shimmer = (0.76f + 0.24f * sin(i * tremoloFreq).toFloat())
            val ghostLayer = (tap1 * 0.34f - subDelay * 0.16f + tap2 * 0.29f + tap3 * 0.20f) * shimmer

            out[i] = growlDry + lowShadow * 0.38f + ghostLayer
        }
        return out
    }

    private fun shapeUltronTitaniumAi(src: FloatArray, sampleRate: Int): FloatArray {
        val tailSamples = (sampleRate * 0.11f).toInt().coerceAtLeast(512)
        val out = FloatArray(src.size + tailSamples)
        val combDelay = (sampleRate * 0.0095f).toInt().coerceAtLeast(1)
        val chamberDelay = (sampleRate * 0.024f).toInt().coerceAtLeast(1)
        var chestBass = 0f

        for (i in out.indices) {
            val dry = if (i < src.size) src[i] else 0f
            chestBass = chestBass * 0.84f + dry * 0.16f
            val comb = if (i >= combDelay && i - combDelay < src.size) src[i - combDelay] else 0f
            val chamber = if (i >= chamberDelay && i - chamberDelay < src.size) src[i - chamberDelay] else 0f
            out[i] = dry * 0.86f + chestBass * 0.32f + comb * 0.25f + chamber * 0.14f
        }
        return out
    }

    private fun shapeItachiShinobiHall(src: FloatArray, sampleRate: Int): FloatArray {
        val tailSamples = (sampleRate * 0.14f).toInt().coerceAtLeast(512)
        val out = FloatArray(src.size + tailSamples)
        val tap1 = (sampleRate * 0.044f).toInt().coerceAtLeast(1)
        val tap2 = (sampleRate * 0.096f).toInt().coerceAtLeast(1)
        var chestBass = 0f

        for (i in out.indices) {
            val dry = if (i < src.size) src[i] else 0f
            chestBass = chestBass * 0.82f + dry * 0.18f
            val e1 = if (i >= tap1 && i - tap1 < src.size) src[i - tap1] else 0f
            val e2 = if (i >= tap2 && i - tap2 < src.size) src[i - tap2] else 0f
            out[i] = dry * 0.88f + chestBass * 0.24f + e1 * 0.19f + e2 * 0.09f
        }
        return out
    }

    private fun shapeIrisHoloClarity(src: FloatArray, sampleRate: Int): FloatArray {
        val tailSamples = (sampleRate * 0.05f).toInt().coerceAtLeast(256)
        val out = FloatArray(src.size + tailSamples)
        val microAir = (sampleRate * 0.014f).toInt().coerceAtLeast(1)
        var prev = 0f

        for (i in out.indices) {
            val dry = if (i < src.size) src[i] else 0f
            val bright = dry + (dry - prev) * 0.18f
            prev = dry
            val air = if (i >= microAir && i - microAir < src.size) src[i - microAir] else 0f
            out[i] = bright * 0.93f + air * 0.10f
        }
        return out
    }

    private fun shapeMayaWarmSilk(src: FloatArray): FloatArray {
        val out = FloatArray(src.size)
        var smooth = 0f
        for (i in src.indices) {
            smooth = smooth * 0.28f + src[i] * 0.72f
            out[i] = src[i] * 0.88f + smooth * 0.14f
        }
        return out
    }
}
