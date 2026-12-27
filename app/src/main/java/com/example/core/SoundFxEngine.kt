package com.example.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.ui.theme.CoreVisualMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class HudSound(val label: String) {
    STARTUP_ASSEMBLY("Core Boot"),
    UI_TICK("UI Tick"),
    WAKE_CHIME("Wake Chime"),
    ULTRON_ACTIVATE("Ultron Shatter"),
    IRIS_ACTIVATE("Iris Laser"),
    ITACHI_ACTIVATE("Itachi Eclipse"),
    MAYA_ACTIVATE("Maya Blossom"),
    VENOM_ACTIVATE("Venom Roar"),
    ITACHI_LOCK("Itachi Seal"),
    IRIS_LOCK("Iris Focus"),
    MAYA_LOCK("Maya Aurora"),
    VENOM_LOCK("Venom Fang"),
    ITACHI_READY("Itachi Ready"),
    IRIS_READY("Iris Ready"),
    MAYA_READY("Maya Ready"),
    VENOM_READY("Venom Surge"),
    SHARINGAN_CHIME("Sharingan Spin"),
    MECHA_SHATTER("Mecha Shatter"),
    MECHA_LOCK("Ultron Lock"),
    BOOST_READY("Ultron Ready"),
    LOCK_SCREEN("Screen Lock"),
    OVERLAY_DEPLOY("Float Orb"),
    AI_TRANSMIT("Uplink Ping"),
    AI_COMPLETE("Reply Ready"),
    MAYA_POUT("Maya Abhiman"),
    MAYA_FORGIVE("Maya Forgive"),
    ROBOTIC_LOCK("Robotic Target Lock"),
    ROBOTIC_STEP("Robotic Arrow Step"),
    ROBOTIC_SCAN("Robotic Screen Scan"),
    SCIENTIFIC_OPEN("Panel Unfold"),
    APP_WARP_LAUNCH("App Launch"),
    API_ACTIVATED("API Key Activated"),
    ERROR_BUZZ("Alert Tone");

    companion object {
        fun forMode(mode: CoreVisualMode): HudSound = impactForMode(mode)

        fun impactForMode(mode: CoreVisualMode): HudSound = when (mode) {
            CoreVisualMode.ULTRON -> MECHA_SHATTER
            CoreVisualMode.IRIS -> IRIS_ACTIVATE
            CoreVisualMode.ITACHI -> ITACHI_ACTIVATE
            CoreVisualMode.MAYA -> MAYA_ACTIVATE
            CoreVisualMode.VENOM -> VENOM_ACTIVATE
        }

        fun lockForMode(mode: CoreVisualMode): HudSound = when (mode) {
            CoreVisualMode.ULTRON -> MECHA_LOCK
            CoreVisualMode.IRIS -> IRIS_LOCK
            CoreVisualMode.ITACHI -> ITACHI_LOCK
            CoreVisualMode.MAYA -> MAYA_LOCK
            CoreVisualMode.VENOM -> VENOM_LOCK
        }

        fun readyForMode(mode: CoreVisualMode): HudSound = when (mode) {
            CoreVisualMode.ULTRON -> BOOST_READY
            CoreVisualMode.IRIS -> IRIS_READY
            CoreVisualMode.ITACHI -> ITACHI_READY
            CoreVisualMode.MAYA -> MAYA_READY
            CoreVisualMode.VENOM -> VENOM_READY
        }
    }
}

class SoundFxEngine(private val context: Context) {
    private val sampleRate = 44100
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val cache = mutableMapOf<HudSound, ShortArray>()

    @Volatile var soundEnabled: Boolean = true
    @Volatile var volume: Float = 0.88f

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun play(sound: HudSound, haptic: Boolean = false, volumeScale: Float = 1.0f) {
        if (haptic) vibrateFor(sound)
        if (!soundEnabled || volume <= 0.01f) return
        val vol = (volume * volumeScale).coerceIn(0f, 1f)
        scope.launch {
            val pcm = synchronized(cache) { cache.getOrPut(sound) { synthesize(sound) } }
            playPcm(pcm, vol)
        }
    }

    private fun vibrateFor(sound: HudSound) {
        try {
            val vib = vibrator ?: return
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = when (sound) {
                    HudSound.MECHA_SHATTER, HudSound.ULTRON_ACTIVATE -> VibrationEffect.createWaveform(
                        longArrayOf(0, 38, 22, 65, 22, 42, 18, 30),
                        intArrayOf(0, 210, 0, 255, 0, 195, 0, 120), -1
                    )
                    HudSound.VENOM_ACTIVATE, HudSound.VENOM_LOCK -> VibrationEffect.createWaveform(
                        longArrayOf(0, 65, 70, 90, 45, 55),
                        intArrayOf(0, 230, 0, 255, 0, 160), -1
                    )
                    HudSound.ITACHI_ACTIVATE, HudSound.ITACHI_LOCK -> VibrationEffect.createWaveform(
                        longArrayOf(0, 24, 38, 24, 38, 45),
                        intArrayOf(0, 180, 0, 210, 0, 240), -1
                    )
                    HudSound.IRIS_ACTIVATE, HudSound.IRIS_LOCK -> VibrationEffect.createWaveform(
                        longArrayOf(0, 18, 45, 22),
                        intArrayOf(0, 140, 0, 175), -1
                    )
                    HudSound.MAYA_ACTIVATE, HudSound.MAYA_LOCK -> VibrationEffect.createWaveform(
                        longArrayOf(0, 28, 50, 35),
                        intArrayOf(0, 95, 0, 125), -1
                    )
                    HudSound.STARTUP_ASSEMBLY -> VibrationEffect.createWaveform(
                        longArrayOf(0, 28, 60, 45, 50, 75),
                        intArrayOf(0, 120, 0, 175, 0, 235), -1
                    )
                    HudSound.MECHA_LOCK, HudSound.LOCK_SCREEN -> VibrationEffect.createOneShot(60, 230)
                    HudSound.ROBOTIC_LOCK -> VibrationEffect.createWaveform(
                        longArrayOf(0, 16, 26, 28),
                        intArrayOf(0, 165, 0, 230), -1
                    )
                    HudSound.ROBOTIC_STEP -> VibrationEffect.createOneShot(18, 130)
                    HudSound.ROBOTIC_SCAN -> VibrationEffect.createWaveform(
                        longArrayOf(0, 14, 24, 14, 24, 24),
                        intArrayOf(0, 110, 0, 150, 0, 195), -1
                    )
                    else -> VibrationEffect.createOneShot(18, 95)
                }
                vib.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(if (sound == HudSound.MECHA_SHATTER || sound == HudSound.VENOM_ACTIVATE) 85L else 22L)
            }
        } catch (_: Exception) {
        }
    }

    private fun playPcm(pcm: ShortArray, vol: Float) {
        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            if (track.state != AudioTrack.STATE_INITIALIZED) {
                DiagnosticLogBuffer.recordWarn("SoundFxEngine", "AudioTrack failed to initialize (state=${track.state})")
                return
            }
            track.write(pcm, 0, pcm.size)
            track.setVolume(vol)
            track.play()
            Thread.sleep((pcm.size * 1000L / sampleRate) + 70L)
        } catch (e: Exception) {
            DiagnosticLogBuffer.recordWarn("SoundFxEngine", "AudioTrack playback error: ${e.message}")
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun warmTone(freq: Double, t: Double): Double {
        return 0.62 * sin(2.0 * PI * freq * t) +
            0.26 * sin(2.0 * PI * (freq * 1.0045) * t) +
            0.12 * sin(2.0 * PI * (freq * 2.0) * t)
    }

    private fun synthesize(sound: HudSound): ShortArray = when (sound) {
        HudSound.STARTUP_ASSEMBLY -> {
            val rng = Random(9001)
            buildPcm(1.25) { t, dur ->
                val p = t / dur
                val sub = 0.44 * sin(PI * p.coerceIn(0.0, 1.0)) * (
                    sin(2.0 * PI * (54.0 + 44.0 * p) * t) + 0.35 * sin(2.0 * PI * (108.0 + 88.0 * p) * t)
                    )
                val click = listOf(0.18, 0.34, 0.50, 0.68).sumOf { mark ->
                    if (t >= mark && t < mark + 0.048) {
                        val dt = t - mark
                        0.32 * (1.0 - exp(-dt * 180.0)) * exp(-dt * 85.0) *
                            (warmTone(1120.0, dt) + 0.35 * (rng.nextDouble() * 2 - 1))
                    } else 0.0
                }
                val lock = if (t >= 0.72) {
                    val dt = t - 0.72
                    0.34 * (1.0 - exp(-dt * 60.0)) * exp(-dt * 3.4) * (
                        warmTone(329.63, dt) +
                            0.72 * warmTone(493.88, dt) +
                            0.55 * warmTone(659.25, dt) +
                            0.35 * sin(2.0 * PI * 987.77 * dt)
                        )
                } else 0.0
                (sub + click + lock).coerceIn(-0.96, 0.96)
            }
        }

        HudSound.UI_TICK -> buildPcm(0.055) { t, dur ->
            0.30 * exp(-t * 72.0) * (1.0 - exp(-t * 900.0)) * warmTone(1480.0 - 420.0 * (t / dur), t)
        }

        HudSound.WAKE_CHIME -> buildPcm(0.34) { t, _ ->
            val a = if (t < 0.17) (1.0 - exp(-t * 90.0)) * exp(-t * 15.0) * warmTone(659.25, t) else 0.0
            val b = if (t >= 0.08) (1.0 - exp(-(t - 0.08) * 90.0)) * exp(-(t - 0.08) * 11.0) * warmTone(987.77, t - 0.08) else 0.0
            val c = if (t >= 0.16) (1.0 - exp(-(t - 0.16) * 90.0)) * exp(-(t - 0.16) * 9.0) * 0.52 * warmTone(1318.51, t - 0.16) else 0.0
            (0.36 * (a + b + c)).coerceIn(-0.95, 0.95)
        }

        HudSound.ULTRON_ACTIVATE -> buildPcm(0.72) { t, dur ->
            val p = t / dur
            val sub = 0.54 * (1.0 - exp(-t * 32.0)) * exp(-t * 2.4) * (
                sin(2.0 * PI * (64.0 + 78.0 * p) * t) + 0.4 * sin(2.0 * PI * (128.0 + 156.0 * p) * t)
                )
            val turbine = 0.32 * sin(PI * p) * (
                warmTone(185.0 + 440.0 * p * p, t) + 0.48 * sin(2.0 * PI * (370.0 + 640.0 * p * p) * t)
                )
            val latch = if (t >= 0.42) {
                val dt = t - 0.42
                0.38 * (1.0 - exp(-dt * 95.0)) * exp(-dt * 7.8) * (warmTone(440.0, dt) + 0.65 * warmTone(659.25, dt))
            } else 0.0
            (sub + turbine + latch).coerceIn(-0.96, 0.96)
        }

        // IRIS: Lush quantum laser sweep + sparkling crystal prism harmonics
        HudSound.IRIS_ACTIVATE -> buildPcm(0.72) { t, dur ->
            val p = t / dur
            val laser = 0.36 * exp(-t * 2.5) * (1.0 - exp(-t * 110.0)) * (
                warmTone(760.0 + 1580.0 * p, t) +
                    0.38 * sin(2.0 * PI * (1520.0 + 720.0 * sin(2.0 * PI * 4.2 * t)) * t)
                )
            val prism = listOf(0.06, 0.22, 0.38).sumOf { mark ->
                if (t >= mark) {
                    val dt = t - mark
                    0.26 * (1.0 - exp(-dt * 120.0)) * exp(-dt * 12.5) *
                        (warmTone(1760.0 + mark * 900.0, dt) + 0.42 * sin(2.0 * PI * 2637.0 * dt))
                } else 0.0
            }
            (laser + prism).coerceIn(-0.95, 0.95)
        }

        HudSound.IRIS_LOCK -> buildPcm(0.42) { t, _ ->
            val pings = listOf(0.0 to 1318.51, 0.11 to 1760.0, 0.22 to 2349.32)
            pings.sumOf { (mark, freq) ->
                if (t >= mark) {
                    val dt = t - mark
                    0.34 * (1.0 - exp(-dt * 140.0)) * exp(-dt * 12.5) * warmTone(freq, dt)
                } else 0.0
            }.coerceIn(-0.95, 0.95)
        }

        HudSound.IRIS_READY -> buildPcm(0.24) { t, _ ->
            0.30 * (1.0 - exp(-t * 120.0)) * exp(-t * 12.0) * (warmTone(1567.98, t) + 0.45 * sin(2.0 * PI * 2349.32 * t))
        }

        // ITACHI: Airy crow flutter + crisp katana ring + resonant bronze-crystal Sharingan temple bell
        HudSound.ITACHI_ACTIVATE -> {
            val rng = Random(333)
            buildPcm(0.74) { t, dur ->
                val p = t / dur
                val crowFlutter = (rng.nextDouble() * 2.0 - 1.0) * 0.24 * (0.5 + 0.5 * sin(2.0 * PI * 15.0 * t)) * exp(-t * 3.5)
                val katana = 0.36 * exp(-t * 8.5) * (1.0 - exp(-t * 180.0)) * warmTone(2320.0 - 1320.0 * p, t)
                val sub = 0.52 * (1.0 - exp(-t * 28.0)) * exp(-t * 2.3) * sin(2.0 * PI * (88.0 - 34.0 * p) * t)
                val bell = if (t >= 0.20) {
                    val dt = t - 0.20
                    0.36 * (1.0 - exp(-dt * 110.0)) * exp(-dt * 3.2) * (
                        warmTone(587.33, dt) + 0.65 * warmTone(880.0, dt) + 0.4 * sin(2.0 * PI * 1479.98 * dt)
                        )
                } else 0.0
                (crowFlutter + katana + sub + bell).coerceIn(-0.96, 0.96)
            }
        }

        HudSound.ITACHI_LOCK -> buildPcm(0.46) { t, _ ->
            val gong = 0.42 * (1.0 - exp(-t * 35.0)) * exp(-t * 3.6) * (warmTone(146.83, t) + 0.5 * sin(2.0 * PI * 220.0 * t))
            val tomoe = listOf(0.0 to 1046.5, 0.12 to 1174.66, 0.24 to 1396.91).sumOf { (mark, freq) ->
                if (t >= mark) 0.28 * (1.0 - exp(-(t - mark) * 120.0)) * exp(-(t - mark) * 11.0) * warmTone(freq, t - mark) else 0.0
            }
            (gong + tomoe).coerceIn(-0.95, 0.95)
        }

        HudSound.ITACHI_READY -> buildPcm(0.24) { t, _ ->
            0.30 * (1.0 - exp(-t * 100.0)) * exp(-t * 10.0) * (warmTone(587.33, t) + 0.48 * sin(2.0 * PI * 1174.66 * t))
        }

        // MAYA: Warm velvet chorus pad + lush cascading crystal harp arpeggio
        HudSound.MAYA_ACTIVATE -> buildPcm(0.76) { t, dur ->
            val p = t / dur
            val warmPad = 0.28 * sin(PI * p.coerceIn(0.0, 1.0)) * (
                warmTone(261.63, t) + 0.45 * warmTone(392.0, t)
                )
            val harp = listOf(523.25 to 0.0, 659.25 to 0.08, 783.99 to 0.16, 987.77 to 0.24, 1318.51 to 0.34)
            val cascade = harp.sumOf { (freq, delay) ->
                if (t >= delay) {
                    val dt = t - delay
                    0.24 * (1.0 - exp(-dt * 55.0)) * exp(-dt * 3.8) * warmTone(freq, dt)
                } else 0.0
            }
            (warmPad + cascade).coerceIn(-0.95, 0.95)
        }

        HudSound.MAYA_LOCK -> buildPcm(0.46) { t, _ ->
            val bell1 = 0.28 * (1.0 - exp(-t * 60.0)) * exp(-t * 4.4) * (warmTone(783.99, t) + 0.6 * warmTone(1174.66, t))
            val bell2 = if (t >= 0.11) {
                val dt = t - 0.11
                0.30 * (1.0 - exp(-dt * 60.0)) * exp(-dt * 4.5) * (warmTone(987.77, dt) + 0.55 * warmTone(1567.98, dt))
            } else 0.0
            (bell1 + bell2).coerceIn(-0.95, 0.95)
        }

        HudSound.MAYA_READY -> buildPcm(0.26) { t, _ ->
            val a = (1.0 - exp(-t * 80.0)) * exp(-t * 9.0) * warmTone(1046.50, t)
            val b = if (t > 0.07) (1.0 - exp(-(t - 0.07) * 80.0)) * exp(-(t - 0.07) * 8.0) * warmTone(1318.51, t - 0.07) else 0.0
            0.28 * (a + b)
        }

        // VENOM: Deep growling detuned symbiote monster sub + organic tendril whip + chitin snap
        HudSound.VENOM_ACTIVATE -> {
            val rng = Random(616)
            buildPcm(0.76) { t, dur ->
                val p = t / dur
                val growlMod = 44.0 + 17.0 * sin(2.0 * PI * 8.2 * t)
                val growl = 0.58 * (1.0 - exp(-t * 24.0)) * exp(-t * 2.0) * (
                    sin(2.0 * PI * growlMod * t) +
                        0.55 * sin(2.0 * PI * (growlMod * 2.01) * t) +
                        0.28 * sin(2.0 * PI * (growlMod * 3.04) * t)
                    )
                val whip = if (t >= 0.10 && t < 0.36) {
                    val dt = t - 0.10
                    (rng.nextDouble() * 2.0 - 1.0) * 0.30 * exp(-dt * 10.0) * sin(2.0 * PI * (380.0 + 950.0 * (dt / 0.26)) * dt)
                } else 0.0
                val snap = if (t >= 0.40) {
                    val dt = t - 0.40
                    0.44 * (1.0 - exp(-dt * 120.0)) * exp(-dt * 10.0) * (warmTone(145.0, dt) + 0.5 * sin(2.0 * PI * 218.0 * dt))
                } else 0.0
                (growl + whip + snap * (1.0 - 0.2 * p)).coerceIn(-0.96, 0.96)
            }
        }

        HudSound.VENOM_LOCK -> buildPcm(0.46) { t, _ ->
            val lub = 0.58 * (1.0 - exp(-t * 45.0)) * exp(-t * 15.0) * sin(2.0 * PI * (66.0 - 24.0 * t) * t)
            val dub = if (t >= 0.16) {
                val dt = t - 0.16
                0.62 * (1.0 - exp(-dt * 45.0)) * exp(-dt * 12.0) * (sin(2.0 * PI * (76.0 - 28.0 * dt) * dt) + 0.42 * warmTone(285.0, dt))
            } else 0.0
            (lub + dub).coerceIn(-0.96, 0.96)
        }

        HudSound.VENOM_READY -> buildPcm(0.28) { t, _ ->
            0.40 * (1.0 - exp(-t * 50.0)) * exp(-t * 8.5) * (warmTone(110.0, t) + 0.45 * sin(2.0 * PI * 164.81 * t))
        }

        HudSound.SHARINGAN_CHIME -> buildPcm(0.72) { t, dur ->
            val p = t / dur
            val sweep = 0.34 * sin(PI * p) * warmTone(680.0 - 260.0 * p, t)
            val rings = listOf(0.0, 0.14, 0.28).sumOf { mark ->
                if (t >= mark) 0.24 * (1.0 - exp(-(t - mark) * 110.0)) * exp(-(t - mark) * 11.0) * warmTone(1396.91, t - mark) else 0.0
            }
            (sweep + rings).coerceIn(-0.95, 0.95)
        }

        HudSound.MECHA_SHATTER -> {
            val rng = Random(42)
            buildPcm(0.76) { t, dur ->
                val p = t / dur
                val impactEnv = exp(-t * 9.5) * (1.0 - exp(-t * 520.0))
                val noise = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 7.8) * 0.40
                val crystalShards = listOf(0.02, 0.09, 0.17, 0.27).sumOf { mark ->
                    if (t >= mark) {
                        val dt = t - mark
                        0.28 * (1.0 - exp(-dt * 260.0)) * exp(-dt * 22.0) *
                            (warmTone(1480.0 + mark * 2600.0, dt) + 0.42 * sin(2.0 * PI * 3150.0 * dt))
                    } else 0.0
                }
                val clang = impactEnv * (
                    0.54 * warmTone(340.0, t) +
                        0.36 * sin(2.0 * PI * 695.0 * t) +
                        0.24 * sin(2.0 * PI * 1240.0 * t)
                    )
                val subDrop = (1.0 - exp(-t * 48.0)) * exp(-t * 3.1) * 0.58 * sin(2.0 * PI * (145.0 - 102.0 * p) * t)
                (noise + crystalShards + clang + subDrop).coerceIn(-0.96, 0.96)
            }
        }

        HudSound.MECHA_LOCK -> buildPcm(0.45) { t, _ ->
            val snap1 = (1.0 - exp(-t * 140.0)) * exp(-t * 38.0) * (0.62 * warmTone(510.0, t) + 0.42 * sin(2.0 * PI * 1190.0 * t))
            val snap2 = if (t >= 0.095) {
                val dt = t - 0.095
                (1.0 - exp(-dt * 140.0)) * exp(-dt * 24.0) * (0.62 * warmTone(685.0, dt) + 0.45 * sin(2.0 * PI * 1440.0 * dt))
            } else 0.0
            val lockChord = if (t >= 0.16) {
                val dt = t - 0.16
                (1.0 - exp(-dt * 90.0)) * exp(-dt * 6.0) * 0.36 * (
                    warmTone(440.0, dt) + 0.72 * warmTone(659.25, dt) + 0.45 * sin(2.0 * PI * 880.0 * dt)
                    )
            } else 0.0
            (snap1 + snap2 + lockChord).coerceIn(-0.96, 0.96)
        }

        HudSound.BOOST_READY -> buildPcm(0.36) { t, dur ->
            val p = t / dur
            val env = (1.0 - exp(-t * 35.0)) * exp(-t * 3.6)
            val turbine = 0.44 * env * (warmTone(330.0 + 660.0 * p * p, t) + 0.60 * sin(2.0 * PI * (495.0 + 990.0 * p * p) * t))
            val ping = if (t > 0.18) 0.36 * (1.0 - exp(-(t - 0.18) * 120.0)) * exp(-(t - 0.18) * 11.5) * warmTone(1320.0, t - 0.18) else 0.0
            (turbine + ping).coerceIn(-0.95, 0.95)
        }

        HudSound.LOCK_SCREEN -> buildPcm(0.32) { t, dur ->
            val p = t / dur
            val latch = (1.0 - exp(-t * 120.0)) * exp(-t * 44.0) * 0.54 * warmTone(920.0, t)
            val powerDown = exp(-t * 7.5) * 0.45 * sin(2.0 * PI * (320.0 - 240.0 * p) * t)
            (latch + powerDown).coerceIn(-0.95, 0.95)
        }

        HudSound.OVERLAY_DEPLOY -> buildPcm(0.36) { t, dur ->
            val p = t / dur
            0.38 * exp(-t * 6.0) * (1.0 - exp(-t * 85.0)) * warmTone(440.0 + 520.0 * p, t)
        }

        HudSound.AI_TRANSMIT -> buildPcm(0.14) { t, dur ->
            0.30 * (1.0 - exp(-t * 120.0)) * exp(-t * 18.0) * warmTone(740.0 + 660.0 * (t / dur), t)
        }

        HudSound.AI_COMPLETE -> buildPcm(0.28) { t, _ ->
            val a = (1.0 - exp(-t * 120.0)) * exp(-t * 14.0) * warmTone(880.0, t)
            val b = if (t > 0.08) (1.0 - exp(-(t - 0.08) * 120.0)) * exp(-(t - 0.08) * 11.0) * warmTone(1174.66, t - 0.08) else 0.0
            0.34 * (a + b)
        }

        HudSound.MAYA_POUT -> buildPcm(0.36) { t, _ ->
            val a = (1.0 - exp(-t * 65.0)) * exp(-t * 9.0) * warmTone(587.33, t)
            val b = if (t > 0.11) (1.0 - exp(-(t - 0.11) * 65.0)) * exp(-(t - 0.11) * 7.5) * warmTone(440.0, t - 0.11) else 0.0
            0.30 * (a + b)
        }

        HudSound.MAYA_FORGIVE -> buildPcm(0.44) { t, _ ->
            val notes = listOf(0.0 to 523.25, 0.09 to 659.25, 0.18 to 783.99, 0.27 to 1046.50)
            notes.sumOf { (mark, freq) ->
                if (t >= mark) {
                    val dt = t - mark
                    0.26 * (1.0 - exp(-dt * 75.0)) * exp(-dt * 5.2) * warmTone(freq, dt)
                } else 0.0
            }.coerceIn(-0.95, 0.95)
        }

        // Crisp robotic target-lock radar beep + telemetry double chirp
        HudSound.ROBOTIC_LOCK -> buildPcm(0.36) { t, dur ->
            val p = t / dur
            val servoSweep = 0.28 * (1.0 - exp(-t * 160.0)) * exp(-t * 11.0) *
                (warmTone(920.0 + 760.0 * p, t) + 0.35 * sin(2.0 * PI * 2400.0 * t))
            val lockPing = if (t >= 0.15) {
                val dt = t - 0.15
                0.38 * (1.0 - exp(-dt * 200.0)) * exp(-dt * 14.0) *
                    (warmTone(1860.0, dt) + 0.45 * sin(2.0 * PI * 2790.0 * dt))
            } else 0.0
            (servoSweep + lockPing).coerceIn(-0.95, 0.95)
        }

        // Fast futuristic HUD arrow step servo tick
        HudSound.ROBOTIC_STEP -> buildPcm(0.14) { t, dur ->
            val p = t / dur
            val tick = 0.34 * (1.0 - exp(-t * 240.0)) * exp(-t * 22.0) *
                (warmTone(1380.0 + 480.0 * p, t) + 0.35 * sin(2.0 * PI * 2760.0 * t))
            tick.coerceIn(-0.95, 0.95)
        }

        // Fullscreen cyber HUD laser scan sweep
        HudSound.ROBOTIC_SCAN -> buildPcm(0.48) { t, dur ->
            val p = t / dur
            val mod = 780.0 + 1140.0 * p + 120.0 * sin(2.0 * PI * 18.0 * t)
            val sweep = 0.34 * sin(PI * p.coerceIn(0.0, 1.0)) *
                (warmTone(mod, t) + 0.28 * sin(2.0 * PI * (mod * 1.5) * t))
            val confirm = if (t >= 0.30) {
                val dt = t - 0.30
                0.32 * (1.0 - exp(-dt * 180.0)) * exp(-dt * 12.0) * warmTone(1975.53, dt)
            } else 0.0
            (sweep + confirm).coerceIn(-0.95, 0.95)
        }

        // Clean scientific panel/hub magnetic unfold + telemetry chime
        HudSound.SCIENTIFIC_OPEN -> buildPcm(0.26) { t, dur ->
            val p = t / dur
            val latch = (1.0 - exp(-t * 220.0)) * exp(-t * 30.0) * 0.34 * warmTone(1180.0, t)
            val sweep = 0.28 * (1.0 - exp(-t * 110.0)) * exp(-t * 9.5) * warmTone(540.0 + 480.0 * p, t)
            val snap = if (t >= 0.09) {
                val dt = t - 0.09
                0.26 * (1.0 - exp(-dt * 190.0)) * exp(-dt * 14.0) * warmTone(1480.0, dt)
            } else 0.0
            (latch + sweep + snap).coerceIn(-0.95, 0.95)
        }

        // Quantum latch + ascending harmonic warp for launching installed apps
        HudSound.APP_WARP_LAUNCH -> buildPcm(0.32) { t, dur ->
            val p = t / dur
            val warp = 0.34 * sin(PI * p.coerceIn(0.0, 1.0)) * (warmTone(480.0 + 760.0 * p * p, t) + 0.35 * sin(2.0 * PI * (960.0 + 980.0 * p) * t))
            val lock = if (t >= 0.14) {
                val dt = t - 0.14
                0.30 * (1.0 - exp(-dt * 160.0)) * exp(-dt * 10.5) * (warmTone(1046.5, dt) + 0.45 * warmTone(1567.98, dt))
            } else 0.0
            (warp + lock).coerceIn(-0.95, 0.95)
        }

        HudSound.API_ACTIVATED -> buildPcm(0.68) { t, _ ->
            val n1 = if (t < 0.22) (1.0 - exp(-t * 140.0)) * exp(-t * 11.0) * warmTone(523.25, t) else 0.0
            val n2 = if (t >= 0.11 && t < 0.34) (1.0 - exp(-(t - 0.11) * 140.0)) * exp(-(t - 0.11) * 10.0) * warmTone(659.25, t - 0.11) else 0.0
            val n3 = if (t >= 0.22 && t < 0.46) (1.0 - exp(-(t - 0.22) * 140.0)) * exp(-(t - 0.22) * 8.5) * warmTone(783.99, t - 0.22) else 0.0
            val n4 = if (t >= 0.33) (1.0 - exp(-(t - 0.33) * 120.0)) * exp(-(t - 0.33) * 4.5) * (warmTone(1046.50, t - 0.33) + 0.42 * sin(2.0 * PI * 1567.98 * (t - 0.33))) else 0.0
            (0.42 * (n1 + n2 + n3 + n4)).coerceIn(-0.96, 0.96)
        }

        HudSound.ERROR_BUZZ -> buildPcm(0.26) { t, _ ->
            0.36 * (1.0 - exp(-t * 90.0)) * exp(-t * 9.5) * (warmTone(205.0, t) + 0.45 * sin(2.0 * PI * 150.0 * t))
        }
    }

    private fun buildPcm(durationSeconds: Double, generator: (Double, Double) -> Double): ShortArray {
        val count = (sampleRate * durationSeconds).toInt()
        val data = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            data[i] = (generator(t, durationSeconds).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return data
    }

    fun release() {
        scope.cancel()
        synchronized(cache) { cache.clear() }
    }
}
