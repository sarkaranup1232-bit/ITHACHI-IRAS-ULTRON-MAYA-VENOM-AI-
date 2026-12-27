package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.service.FloatingOrbService
import com.example.ui.OrbitViewModel
import com.example.ui.components.FloatingAssistantOverlayContent

/**
 * Translucent Liquid-Glass fallback overlay Activity used for:
 * - Devices/launchers invoking ACTION_ASSIST / ACTION_VOICE_COMMAND directly
 * - Floating Orb trigger when MOUSOMI AI is not yet bound as the Default Digital Assistant
 * - Requesting RECORD_AUDIO runtime permission cleanly from the VoiceInteractionSession
 *
 * Uses the exact same [FloatingAssistantOverlayContent] as the native system session.
 */
class AssistantOverlayActivity : ComponentActivity() {
    private val autoVoiceTrigger = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureAppCheck(this, intent)
        enableEdgeToEdge()
        applyLiquidGlassWindow()

        if (intent?.getBooleanExtra(EXTRA_REQUEST_MIC, false) == true ||
            intent?.getBooleanExtra(FloatingOrbService.EXTRA_START_VOICE, false) == true
        ) {
            autoVoiceTrigger.intValue += 1
        }

        setContent {
            val viewModel: OrbitViewModel = viewModel()
            val isListening by viewModel.isListening.collectAsStateWithLifecycle()
            val context = LocalContext.current
            var entered by remember { mutableStateOf(false) }

            val micLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) viewModel.startVoiceInput()
                else viewModel.showNotice("Microphone permission required for voice commands.")
            }

            val handleMicToggle: () -> Unit = {
                if (isListening) {
                    viewModel.stopVoiceInput()
                } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    viewModel.startVoiceInput()
                } else {
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }

            LaunchedEffect(Unit) { entered = true }

            LaunchedEffect(autoVoiceTrigger.intValue) {
                if (autoVoiceTrigger.intValue > 0) {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        viewModel.startVoiceInput()
                    } else {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            }

            BackHandler(onBack = { closeOverlay() })

            FloatingAssistantOverlayContent(
                viewModel = viewModel,
                entered = entered,
                onMicToggle = handleMicToggle,
                onDismiss = { closeOverlay() },
                onExpandToFullHud = {
                    val fullIntent = Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                    }
                    startActivity(fullIntent)
                    closeOverlay()
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_REQUEST_MIC, false) ||
            intent.getBooleanExtra(FloatingOrbService.EXTRA_START_VOICE, false)
        ) {
            autoVoiceTrigger.intValue += 1
        }
    }

    private fun applyLiquidGlassWindow() {
        window.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
        window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.attributes = window.attributes.apply {
            dimAmount = 0.10f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurBehindRadius = 12
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            runCatching { window.setBackgroundBlurRadius(10) }
        }
    }

    private fun closeOverlay() {
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, android.R.anim.fade_out)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, android.R.anim.fade_out)
        }
    }

    companion object {
        const val EXTRA_REQUEST_MIC = "extra_request_mic"
    }
}
