package com.example.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build

enum class CallFocusAction(val label: String) {
    STOP_AND_RELEASE("Stop & Release"),
    PAUSE("Pause")
}

enum class MediaFocusAction(val label: String) {
    DUCK("Duck Media"),
    PAUSE("Pause Media")
}

data class AudioFocusPolicy(
    val onIncomingCall: CallFocusAction = CallFocusAction.STOP_AND_RELEASE,
    val onMediaPlayback: MediaFocusAction = MediaFocusAction.DUCK,
    val duckOnAlerts: Boolean = true
)

/**
 * Centralized Android AudioFocus coordinator for speech output and chime playback.
 */
class AudioFocusCoordinator(private val context: Context) {

    private val audioManager by lazy {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    @Volatile
    private var activeFocusRequest: AudioFocusRequest? = null

    @Volatile
    private var activeListener: AudioManager.OnAudioFocusChangeListener? = null

    @Volatile
    var policy: AudioFocusPolicy = AudioFocusPolicy()

    fun isCallOrRingtoneActive(): Boolean {
        val am = audioManager ?: return false
        return am.mode == AudioManager.MODE_IN_CALL ||
            am.mode == AudioManager.MODE_RINGTONE ||
            am.mode == AudioManager.MODE_IN_COMMUNICATION
    }

    fun requestSpeechFocus(
        onLossStop: () -> Unit,
        onTransientPause: () -> Unit = {}
    ): Boolean {
        val am = audioManager ?: return true
        if (isCallOrRingtoneActive() && policy.onIncomingCall == CallFocusAction.STOP_AND_RELEASE) {
            DiagnosticLogBuffer.recordInfo("AudioFocus", "Blocked speech focus during active call/ringtone.")
            return false
        }

        abandonFocus()

        val focusGain = when (policy.onMediaPlayback) {
            MediaFocusAction.DUCK -> AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            MediaFocusAction.PAUSE -> AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
        }

        val listener = AudioManager.OnAudioFocusChangeListener { change ->
            when (change) {
                AudioManager.AUDIOFOCUS_LOSS -> {
                    DiagnosticLogBuffer.recordInfo("AudioFocus", "Permanent audio focus loss -> stopping speech.")
                    onLossStop()
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    if (isCallOrRingtoneActive() && policy.onIncomingCall == CallFocusAction.STOP_AND_RELEASE) {
                        onLossStop()
                    } else {
                        onTransientPause()
                    }
                }
            }
        }
        activeListener = listener

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(focusGain)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener(listener)
                    .build()
                activeFocusRequest = req
                am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(listener, AudioManager.STREAM_MUSIC, focusGain) ==
                    AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        } catch (e: Exception) {
            DiagnosticLogBuffer.recordWarn("AudioFocus", "Focus request failed: ${e.message}")
            true
        }
    }

    fun abandonFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activeFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                activeFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                activeListener?.let { am.abandonAudioFocus(it) }
            }
            activeListener = null
        }
    }
}
