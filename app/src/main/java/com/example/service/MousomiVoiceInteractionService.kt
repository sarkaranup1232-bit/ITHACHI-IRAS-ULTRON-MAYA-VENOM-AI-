package com.example.service

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.speech.RecognitionService
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.AssistantOverlayActivity
import com.example.MainActivity
import com.example.core.configureAppCheck
import com.example.ui.OrbitViewModel
import com.example.ui.components.FloatingAssistantOverlayContent
import java.lang.ref.WeakReference

/**
 * Native Android Default Digital Assistant service.
 * When MOUSOMI AI is selected as the phone's Default Digital Assistant, holding the Home
 * button or swiping the navigation-bar corner triggers [MousomiVoiceInteractionSessionService]
 * to float a true TYPE_VOICE_INTERACTION Liquid-Glass overlay directly over the live Home Page
 * with zero Activity switch, zero task jump, and zero recents card.
 */
class MousomiVoiceInteractionService : VoiceInteractionService() {

    override fun onReady() {
        super.onReady()
        activeInstance = WeakReference(this)
    }

    override fun onShutdown() {
        if (activeInstance?.get() === this) {
            activeInstance = null
        }
        super.onShutdown()
    }

    companion object {
        @Volatile
        private var activeInstance: WeakReference<MousomiVoiceInteractionService>? = null

        /**
         * Attempts to raise the native Home-Page VoiceInteractionSession overlay directly.
         * Returns true if the system assistant service is ready and handled the request.
         */
        fun showHomeOverlay(args: Bundle = Bundle()): Boolean {
            val svc = activeInstance?.get() ?: return false
            return runCatching {
                svc.showSession(args, VoiceInteractionSession.SHOW_WITH_ASSIST)
                true
            }.getOrDefault(false)
        }
    }
}

class MousomiVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        return MousomiVoiceInteractionSession(this)
    }
}

/**
 * Hosts our shared Jetpack Compose Liquid-Glass Floating Assistant HUD directly inside
 * Android's system VoiceInteractionSession overlay window.
 */
class MousomiVoiceInteractionSession(
    context: Context
) : VoiceInteractionSession(context),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val _viewModelStore = ViewModelStore()

    private val sessionVisible = mutableStateOf(false)
    private var orbitViewModel: OrbitViewModel? = null
    private var composeView: ComposeView? = null

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val viewModelStore: ViewModelStore
        get() = _viewModelStore

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        runCatching { configureAppCheck(context, null) }

        val app = context.applicationContext as Application
        orbitViewModel = ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(app)
        )[OrbitViewModel::class.java]
    }

    override fun onCreateContentView(): View {
        applyLiquidGlassWindow()
        val vm = orbitViewModel
            ?: ViewModelProvider(
                this,
                ViewModelProvider.AndroidViewModelFactory.getInstance(context.applicationContext as Application)
            )[OrbitViewModel::class.java].also { orbitViewModel = it }

        val cv = ComposeView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(this@MousomiVoiceInteractionSession)
            setViewTreeViewModelStoreOwner(this@MousomiVoiceInteractionSession)
            setViewTreeSavedStateRegistryOwner(this@MousomiVoiceInteractionSession)
            setContent {
                FloatingAssistantOverlayContent(
                    viewModel = vm,
                    entered = sessionVisible.value,
                    onMicToggle = { handleMicToggle(vm) },
                    onDismiss = { hide() },
                    onExpandToFullHud = { openFullApp() }
                )
            }
        }
        composeView = cv
        return cv
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        applyLiquidGlassWindow()
        // Keep decorView tagged with owners so nested popups/Compose insets attach cleanly
        window?.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }
        if (lifecycleRegistry.currentState < Lifecycle.State.STARTED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }
        if (lifecycleRegistry.currentState < Lifecycle.State.RESUMED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        // Calm idle opening: show hovering Orbit, border light, switcher & chat bar — NO auto-voice or auto-keyboard
        sessionVisible.value = true
    }

    override fun onHide() {
        sessionVisible.value = false
        orbitViewModel?.stopVoiceInput()
        orbitViewModel?.stopSpeech()
        if (lifecycleRegistry.currentState >= Lifecycle.State.RESUMED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        }
        if (lifecycleRegistry.currentState >= Lifecycle.State.STARTED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
        super.onHide()
    }

    override fun onDestroy() {
        sessionVisible.value = false
        orbitViewModel?.stopVoiceInput()
        orbitViewModel?.stopSpeech()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        _viewModelStore.clear()
        composeView = null
        orbitViewModel = null
        super.onDestroy()
    }

    private fun handleMicToggle(vm: OrbitViewModel) {
        if (vm.isListening.value) {
            vm.stopVoiceInput()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            vm.startVoiceInput()
        } else {
            // Services cannot display runtime permission dialogs directly; delegate cleanly to translucent helper Activity
            val permIntent = Intent(context, AssistantOverlayActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(FloatingOrbService.EXTRA_START_VOICE, true)
                putExtra(AssistantOverlayActivity.EXTRA_REQUEST_MIC, true)
            }
            hide()
            context.startActivity(permIntent)
        }
    }

    private fun openFullApp() {
        val fullIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
        hide()
        context.startActivity(fullIntent)
    }

    private fun applyLiquidGlassWindow() {
        val w = window?.window ?: return
        WindowCompat.setDecorFitsSystemWindows(w, false)
        w.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        w.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
        )
        w.addFlags(
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_DIM_BEHIND
        )
        w.attributes = w.attributes.apply {
            dimAmount = 0.10f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurBehindRadius = 12
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            runCatching { w.setBackgroundBlurRadius(10) }
        }
    }
}

/**
 * Lightweight RecognitionService declaration required by Android for complete
 * Default Digital Assistant eligibility across all OEM launchers.
 */
class MousomiRecognitionService : RecognitionService() {
    override fun onStartListening(recognizerIntent: Intent?, listener: Callback?) {
        // Primary voice recognition is executed on-demand by VoiceEngine inside the HUD/overlay.
        listener?.error(android.speech.SpeechRecognizer.ERROR_CLIENT)
    }

    override fun onCancel(listener: Callback?) = Unit
    override fun onStopListening(listener: Callback?) = Unit
}
