package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ui.theme.CoreVisualMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Always-On Live Guard & Background Wake Listener Service:
 * - Maintains persistent foreground status notification with instant Stop & Voice triggers
 * - When Background Wake is enabled + Microphone granted + UI is backgrounded,
 *   listens for wake-word calls ("Venom activate", "Maya", "Ultron", "Iris", "Itachi")
 *   and immediately pops the HUD forward with full shatter activation & voice greeting.
 */
class OrbitGuardService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var wakeRecognizer: SpeechRecognizer? = null
    private var currentModeLabel: String = "ITACHI"
    private var backgroundWakeRequested: Boolean = false
    private var localeTag: String = "bn-BD"
    private var isRestartScheduled: Boolean = false

    private val restartRunnable = Runnable {
        isRestartScheduled = false
        maybeSyncBackgroundListener()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopWakeListener()
                _isActive.value = false
                _isWakeListening.value = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SYNC_LISTENER -> {
                backgroundWakeRequested = intent.getBooleanExtra(EXTRA_BG_WAKE, backgroundWakeRequested)
                localeTag = intent.getStringExtra(EXTRA_LOCALE) ?: localeTag
                maybeSyncBackgroundListener()
                return START_STICKY
            }
            else -> {
                currentModeLabel = intent?.getStringExtra(EXTRA_MODE_LABEL) ?: "ITACHI"
                backgroundWakeRequested = intent?.getBooleanExtra(EXTRA_BG_WAKE, backgroundWakeRequested) ?: backgroundWakeRequested
                localeTag = intent?.getStringExtra(EXTRA_LOCALE) ?: localeTag

                ensureChannel()
                val notification = buildNotification(currentModeLabel)
                val micGranted = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED

                val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    if (backgroundWakeRequested && micGranted) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    } else {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    }
                } else {
                    0
                }
                try {
                    ServiceCompat.startForeground(this, NOTIF_ID, notification, fgsType)
                } catch (_: Exception) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        ServiceCompat.startForeground(
                            this,
                            NOTIF_ID,
                            notification,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                        )
                    }
                }
                _isActive.value = true
                maybeSyncBackgroundListener()
                return START_STICKY
            }
        }
    }

    private fun maybeSyncBackgroundListener() {
        val micGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val shouldListen = backgroundWakeRequested &&
            micGranted &&
            !isForegroundUiBusy &&
            SpeechRecognizer.isRecognitionAvailable(this)

        if (shouldListen) {
            startWakeListenerCycle()
        } else {
            stopWakeListener()
        }
    }

    private fun startWakeListenerCycle() {
        if (wakeRecognizer != null) return
        handler.post {
            if (wakeRecognizer != null || isForegroundUiBusy || !backgroundWakeRequested) return@post
            try {
                val sr = SpeechRecognizer.createSpeechRecognizer(applicationContext)
                wakeRecognizer = sr
                sr.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isWakeListening.value = true
                    }

                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit

                    override fun onError(error: Int) {
                        cleanupRecognizer()
                        val delayMs = when (error) {
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 2200L
                            SpeechRecognizer.ERROR_AUDIO,
                            SpeechRecognizer.ERROR_CLIENT -> 1800L
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> 2400L
                            else -> 650L
                        }
                        scheduleRestart(delayMs)
                    }

                    override fun onResults(results: Bundle?) {
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()?.trim().orEmpty()
                        cleanupRecognizer()
                        if (!handlePotentialWakePhrase(text)) {
                            scheduleRestart(600L)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()?.trim().orEmpty()
                        if (CoreVisualMode.detectFromTranscript(partial) != null) {
                            cleanupRecognizer()
                            handlePotentialWakePhrase(partial)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })

                val listenIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                sr.startListening(listenIntent)
            } catch (_: Exception) {
                cleanupRecognizer()
                scheduleRestart(2000L)
            }
        }
    }

    private fun handlePotentialWakePhrase(transcript: String): Boolean {
        if (transcript.isBlank()) return false
        val detectedMode = CoreVisualMode.detectFromTranscript(transcript)
        val genericWake = listOf("hey jarvis", "activate", "wake up", "hello system", "অ্যাক্টিভেট")
            .any { transcript.lowercase().contains(it) }
        if (detectedMode == null && !genericWake) return false

        val launch = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra(EXTRA_WAKE_MODE, (detectedMode ?: CoreVisualMode.ITACHI).name)
            putExtra(EXTRA_WAKE_COMMAND, transcript)
        }
        startActivity(launch)
        return true
    }

    private fun scheduleRestart(delayMs: Long) {
        if (isRestartScheduled || !backgroundWakeRequested || isForegroundUiBusy) return
        isRestartScheduled = true
        handler.postDelayed(restartRunnable, delayMs)
    }

    private fun cleanupRecognizer() {
        _isWakeListening.value = false
        try {
            wakeRecognizer?.cancel()
            wakeRecognizer?.destroy()
        } catch (_: Exception) {
        }
        wakeRecognizer = null
    }

    private fun stopWakeListener() {
        handler.removeCallbacks(restartRunnable)
        isRestartScheduled = false
        handler.post { cleanupRecognizer() }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.guard_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = getString(R.string.guard_channel_desc)
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(modeLabel: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val voiceIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(FloatingOrbService.EXTRA_START_VOICE, true)
        }
        val voicePending = PendingIntent.getActivity(
            this,
            102,
            voiceIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, OrbitGuardService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val subtitle = if (backgroundWakeRequested) {
            "Core $modeLabel • Always-On Voice Wake Ready"
        } else {
            getString(R.string.guard_notif_text, modeLabel)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.guard_notif_title))
            .setContentText(subtitle)
            .setOngoing(true)
            .setContentIntent(openPending)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "VOICE HUD", voicePending)
            .addAction(0, getString(R.string.guard_notif_stop), stopPending)
            .build()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (backgroundWakeRequested) {
            isForegroundUiBusy = false
            scheduleRestart(1000L)
        }
    }

    override fun onDestroy() {
        stopWakeListener()
        _isActive.value = false
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "crimson_orbit_guard"
        const val NOTIF_ID = 4107
        const val ACTION_START = "com.example.action.GUARD_START"
        const val ACTION_STOP = "com.example.action.GUARD_STOP"
        const val ACTION_SYNC_LISTENER = "com.example.action.GUARD_SYNC"
        const val EXTRA_MODE_LABEL = "extra_mode_label"
        const val EXTRA_BG_WAKE = "extra_bg_wake"
        const val EXTRA_LOCALE = "extra_locale"
        const val EXTRA_WAKE_MODE = "extra_wake_mode"
        const val EXTRA_WAKE_COMMAND = "extra_wake_command"

        @Volatile
        private var isForegroundUiBusy: Boolean = false

        private val _isActive = MutableStateFlow(false)
        val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

        private val _isWakeListening = MutableStateFlow(false)
        val isWakeListening: StateFlow<Boolean> = _isWakeListening.asStateFlow()

        fun setForegroundUiBusy(context: Context, busy: Boolean, bgWakeEnabled: Boolean, locale: String) {
            isForegroundUiBusy = busy
            if (_isActive.value) {
                val i = Intent(context, OrbitGuardService::class.java).apply {
                    action = ACTION_SYNC_LISTENER
                    putExtra(EXTRA_BG_WAKE, bgWakeEnabled)
                    putExtra(EXTRA_LOCALE, locale)
                }
                context.startService(i)
            }
        }

        fun start(
            context: Context,
            modeLabel: String,
            backgroundWakeEnabled: Boolean = false,
            localeTag: String = "bn-BD"
        ) {
            val intent = Intent(context, OrbitGuardService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MODE_LABEL, modeLabel)
                putExtra(EXTRA_BG_WAKE, backgroundWakeEnabled)
                putExtra(EXTRA_LOCALE, localeTag)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, OrbitGuardService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
