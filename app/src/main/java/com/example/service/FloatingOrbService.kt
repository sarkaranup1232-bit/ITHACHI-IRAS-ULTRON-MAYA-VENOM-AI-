package com.example.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import com.example.MainActivity
import com.example.R
import com.example.core.AgentEmotion
import com.example.core.EmotionPaletteResolver
import com.example.ui.theme.CoreVisualMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

sealed interface FloatingOverlayEvent {
    data class SwitchAgent(val modeName: String) : FloatingOverlayEvent
    data object CycleEmotion : FloatingOverlayEvent
    data object PacifyMaya : FloatingOverlayEvent
}

/**
 * Dual-Window System-Wide Non-Blocking Floating Overlay:
 * 1) Fullscreen Pass-Through 360° Neon Edge Border Light Window:
 *    - Renders across all apps on the phone perimeter (MATCH_PARENT x MATCH_PARENT)
 *    - Uses FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE | FLAG_LAYOUT_IN_SCREEN | FLAG_LAYOUT_NO_LIMITS
 *      so 100% of user taps, scrolling, typing, and gestures pass straight through uninterrupted.
 * 2) Draggable Floating Orb + Compact Gemini-Style Control Pill:
 *    - Uses FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCH_MODAL so background scrolling never freezes.
 *    - Synchronizes live active Agent + active Emotion (Calm, Happy, Angry, Sad, Abhiman)
 *      with quick MIC, MOOD, SORRY (when MAYA needs apology), NEXT, HUD, and collapse chips.
 */
class FloatingOrbService : Service() {
    private var windowManager: WindowManager? = null
    private var fullscreenEdgeView: FullscreenEdgeGlowView? = null
    private var rootView: NeonBorderShell? = null
    private var orbImage: ImageView? = null
    private var miniPillPanel: LinearLayout? = null
    private var modeLabelView: TextView? = null
    private var pacifyChip: TextView? = null
    private var moodChip: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    private var borderAnimator: ValueAnimator? = null

    private var currentMode: CoreVisualMode = CoreVisualMode.ITACHI
    private var currentEmotion: AgentEmotion = AgentEmotion.CALM
    private var requiresApology: Boolean = false
    private var isExpanded: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            removeOverlay()
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Settings.canDrawOverlays(this)) {
            _isActive.value = false
            stopSelf()
            return START_NOT_STICKY
        }
        val modeArg = intent?.getStringExtra(EXTRA_MODE)?.uppercase()
        val emotionArg = intent?.getStringExtra(EXTRA_EMOTION)?.uppercase()
        currentMode = CoreVisualMode.entries.firstOrNull { it.name == modeArg } ?: currentMode
        currentEmotion = AgentEmotion.fromNameOrNull(emotionArg) ?: currentEmotion
        requiresApology = intent?.getBooleanExtra(EXTRA_REQUIRES_APOLOGY, requiresApology) ?: requiresApology

        if (rootView == null || fullscreenEdgeView == null) {
            removeOverlay()
            showOverlays()
        } else {
            updateAppearance()
        }
        _isActive.value = true
        return START_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showOverlays() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val density = resources.displayMetrics.density

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        // WINDOW 1: Fullscreen 360° pass-through neon screen border light over every app
        val edgeLp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val edgeView = FullscreenEdgeGlowView(this, density)
        fullscreenEdgeView = edgeView
        runCatching { wm.addView(edgeView, edgeLp) }

        // WINDOW 2: Compact draggable Gemini-style floating orb & mini control pill
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (16 * density).toInt()
            y = (220 * density).toInt()
        }
        params = lp

        val shell = NeonBorderShell(this, density)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val pad = (6 * density).toInt()
            setPadding(pad, pad, pad, pad)
        }

        val orbSize = (54 * density).toInt()
        val orbContainer = FrameLayout(this)
        val img = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
        }
        orbImage = img
        orbContainer.addView(img, FrameLayout.LayoutParams(orbSize, orbSize))
        row.addView(orbContainer, LinearLayout.LayoutParams(orbSize, orbSize))

        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding((10 * density).toInt(), 0, (6 * density).toInt(), 0)
        }

        val agentTitle = TextView(this).apply {
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(0, 0, (6 * density).toInt(), 0)
        }
        modeLabelView = agentTitle
        pill.addView(agentTitle)

        val sorryChip = makePillButton("SORRY ♥", density, fillHex = "#FF3D7F", strokeHex = "#FFD1DC") {
            _events.tryEmit(FloatingOverlayEvent.PacifyMaya)
            currentEmotion = AgentEmotion.HAPPY
            requiresApology = false
            updateAppearance()
        }.apply {
            visibility = View.GONE
        }
        pacifyChip = sorryChip

        val aiChip = makePillButton("AI", density) {
            wakeMainHud(startVoice = false, wakeMode = currentMode.name, preferOverlay = true)
            toggleExpanded(false)
        }
        val mChip = makePillButton("MOOD", density) {
            cycleLocalEmotion()
        }
        moodChip = mChip
        val switchChip = makePillButton("NEXT", density) {
            cycleNextAgent(wakeHud = false)
        }
        val openChip = makePillButton("HUD", density) {
            wakeMainHud(startVoice = false, wakeMode = currentMode.name)
            toggleExpanded(false)
        }
        val hideChip = makePillButton("×", density) {
            toggleExpanded(false)
        }

        pill.addView(sorryChip)
        pill.addView(aiChip)
        pill.addView(mChip)
        pill.addView(switchChip)
        pill.addView(openChip)
        pill.addView(hideChip)

        miniPillPanel = pill
        row.addView(pill)
        shell.addView(row)

        // Synchronized smooth 360° spin driver shared by BOTH fullscreen edge frame and floating pill
        borderAnimator = ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 6800L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            interpolator = LinearInterpolator()
            var lastTimeMs = System.currentTimeMillis()
            var spinAccum = 0f
            var pulseAccum = 0f
            addUpdateListener {
                val now = System.currentTimeMillis()
                val dt = ((now - lastTimeMs).coerceIn(0L, 80L)) / 1000f
                lastTimeMs = now

                val degPerSec = (360f / 6.8f) * currentEmotion.speedMultiplier
                spinAccum = (spinAccum + degPerSec * dt) % 360f
                pulseAccum = (pulseAccum + dt * 1.4f * currentEmotion.pulseMultiplier) % (2f * PI.toFloat())
                val breath = (0.72f + 0.28f * ((sin(pulseAccum.toDouble()) + 1.0) * 0.5).toFloat())

                shell.spinAngle = spinAccum
                shell.breathFactor = breath
                shell.invalidate()

                edgeView.spinAngle = spinAccum
                edgeView.breathFactor = breath
                edgeView.invalidate()
            }
            start()
        }

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        var longPressed = false
        val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()
        val longPressTask = Runnable {
            if (!moved) {
                longPressed = true
                shell.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                cycleNextAgent(wakeHud = true)
            }
        }

        orbContainer.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = lp.x
                    startY = lp.y
                    moved = false
                    longPressed = false
                    orbContainer.postDelayed(longPressTask, longPressTimeout)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        moved = true
                        orbContainer.removeCallbacks(longPressTask)
                    }
                    lp.x = startX + dx
                    lp.y = startY + dy
                    runCatching { wm.updateViewLayout(shell, lp) }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    orbContainer.removeCallbacks(longPressTask)
                    if (!moved && !longPressed && event.action == MotionEvent.ACTION_UP) {
                        toggleExpanded(!isExpanded)
                    }
                    true
                }
                else -> false
            }
        }

        rootView = shell
        updateAppearance()
        wm.addView(shell, lp)
    }

    private fun makePillButton(
        label: String,
        density: Float,
        fillHex: String = "#33FFFFFF",
        strokeHex: String = "#66FFFFFF",
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            minHeight = (44 * density).toInt()
            val hp = (10 * density).toInt()
            val vp = (6 * density).toInt()
            setPadding(hp, vp, hp, vp)
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = (4 * density).toInt()
            }
            layoutParams = lp
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 20 * density
                setColor(Color.parseColor(fillHex))
                setStroke((1.2f * density).toInt(), Color.parseColor(strokeHex))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun toggleExpanded(expand: Boolean) {
        isExpanded = expand
        miniPillPanel?.visibility = if (expand) View.VISIBLE else View.GONE
        val shell = rootView ?: return
        val lp = params ?: return
        runCatching { windowManager?.updateViewLayout(shell, lp) }
    }

    private fun cycleNextAgent(wakeHud: Boolean) {
        val entries = CoreVisualMode.entries
        val next = entries[(entries.indexOf(currentMode) + 1) % entries.size]
        currentMode = next
        _events.tryEmit(FloatingOverlayEvent.SwitchAgent(next.name))
        updateAppearance()
        if (wakeHud) {
            wakeMainHud(startVoice = false, wakeMode = next.name)
        }
    }

    private fun cycleLocalEmotion() {
        val entries = AgentEmotion.entries
        val next = entries[(entries.indexOf(currentEmotion) + 1) % entries.size]
        currentEmotion = next
        requiresApology = currentMode == CoreVisualMode.MAYA &&
            (next == AgentEmotion.ABHIMAN || next == AgentEmotion.ANGRY)
        _events.tryEmit(FloatingOverlayEvent.CycleEmotion)
        updateAppearance()
    }

    private fun wakeMainHud(
        startVoice: Boolean,
        wakeMode: String?,
        preferOverlay: Boolean = false
    ) {
        if (preferOverlay) {
            // Try native Android VoiceInteractionSession first (zero Activity launch, pure Home-Page overlay)
            if (MousomiVoiceInteractionService.showHomeOverlay()) {
                return
            }
        }
        val targetClass = if (preferOverlay || startVoice) {
            com.example.AssistantOverlayActivity::class.java
        } else {
            MainActivity::class.java
        }
        val open = Intent(this, targetClass).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra(EXTRA_START_VOICE, startVoice)
            if (wakeMode != null) {
                putExtra(OrbitGuardService.EXTRA_WAKE_MODE, wakeMode)
            }
        }
        startActivity(open)
    }

    private fun updateAppearance() {
        val img = orbImage ?: return
        val shell = rootView ?: return
        val edge = fullscreenEdgeView
        val density = resources.displayMetrics.density

        val palette = EmotionPaletteResolver.paletteFor(currentMode, currentEmotion)
        val primary = palette.primary.toArgb()
        val secondary = palette.secondary.toArgb()
        val midAccent = palette.borderColors.getOrElse(2) { palette.secondary }.toArgb()

        img.setImageResource(currentMode.orbDrawable)
        img.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#E6050811"))
            setStroke((2.4f * density).toInt(), primary)
        }
        modeLabelView?.apply {
            text = "${currentMode.displayName} • ${currentEmotion.shortBadge}"
            setTextColor(secondary)
        }
        moodChip?.text = currentEmotion.shortBadge
        val showApologyChip = currentMode == CoreVisualMode.MAYA &&
            (requiresApology || currentEmotion == AgentEmotion.ABHIMAN || currentEmotion == AgentEmotion.ANGRY)
        pacifyChip?.visibility = if (showApologyChip) View.VISIBLE else View.GONE

        shell.setAccentColors(primary, secondary, midAccent)
        edge?.setAccentColors(primary, secondary, midAccent, currentEmotion)

        runCatching {
            val lp = params ?: return@runCatching
            windowManager?.updateViewLayout(shell, lp)
        }
    }

    private fun removeOverlay() {
        borderAnimator?.cancel()
        borderAnimator = null
        try {
            rootView?.let { windowManager?.removeView(it) }
        } catch (_: Exception) {
        }
        try {
            fullscreenEdgeView?.let { windowManager?.removeView(it) }
        } catch (_: Exception) {
        }
        rootView = null
        fullscreenEdgeView = null
        orbImage = null
        miniPillPanel = null
        modeLabelView = null
        pacifyChip = null
        moodChip = null
        _isActive.value = false
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }

    /**
     * Pass-through fullscreen View rendering a 360° spinning neon edge glow + twin orbital comet flares
     * across the entire Android display over any active app.
     */
    private class FullscreenEdgeGlowView(
        context: Context,
        private val density: Float
    ) : View(context) {

        var spinAngle: Float = 0f
        var breathFactor: Float = 1f
        private var primaryColor = Color.parseColor("#00FF8C")
        private var secondaryColor = Color.parseColor("#FF1E42")
        private var midColor = Color.parseColor("#72FFB8")
        private var emotion = AgentEmotion.CALM

        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val flarePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val rect = RectF()
        private val matrix = Matrix()
        private var cachedShader: SweepGradient? = null
        private var lastW = 0f
        private var lastH = 0f

        fun setAccentColors(primary: Int, secondary: Int, mid: Int, activeEmotion: AgentEmotion) {
            primaryColor = primary
            secondaryColor = secondary
            midColor = mid
            emotion = activeEmotion
            cachedShader = null
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val cornerRadius = 34f * density
            if (cachedShader == null || lastW != w || lastH != h) {
                lastW = w
                lastH = h
                val colors = intArrayOf(
                    primaryColor,
                    secondaryColor,
                    Color.WHITE,
                    midColor,
                    primaryColor,
                    secondaryColor,
                    Color.WHITE,
                    primaryColor
                )
                cachedShader = SweepGradient(w / 2f, h / 2f, colors, null)
            }

            matrix.setRotate(spinAngle, w / 2f, h / 2f)
            cachedShader?.setLocalMatrix(matrix)

            val angerBoost = if (emotion == AgentEmotion.ANGRY) 1.24f else if (emotion == AgentEmotion.SAD) 0.72f else 1.0f
            val strokeLayers = listOf(
                (20f * density) to (0.045f * breathFactor * angerBoost),
                (12f * density) to (0.085f * breathFactor * angerBoost),
                (6.5f * density) to (0.20f * breathFactor * angerBoost),
                (3.2f * density) to (0.58f * breathFactor * angerBoost),
                (1.6f * density) to (0.94f)
            )

            glowPaint.shader = cachedShader
            for ((strokeWidthPx, alphaFloat) in strokeLayers) {
                val inset = (strokeWidthPx * 0.25f).coerceAtLeast(1.5f)
                rect.set(inset, inset, w - inset, h - inset)
                glowPaint.strokeWidth = strokeWidthPx
                glowPaint.alpha = (alphaFloat.coerceIn(0f, 1f) * 255).toInt()
                canvas.drawRoundRect(rect, cornerRadius, cornerRadius, glowPaint)
            }

            // Twin glowing comet flares orbiting the outer display edge smoothly
            val t1 = (spinAngle / 360f) % 1f
            val t2 = (t1 + 0.5f) % 1f
            val flareR = 72f * density * breathFactor
            drawEdgeFlare(canvas, t1, w, h, flareR, secondaryColor)
            drawEdgeFlare(canvas, t2, w, h, flareR, primaryColor)
        }

        private fun drawEdgeFlare(canvas: Canvas, t: Float, w: Float, h: Float, radius: Float, tint: Int) {
            val perimeter = 2f * (w + h)
            val d = t.coerceIn(0f, 1f) * perimeter
            val (fx, fy) = when {
                d <= w -> d to 2f
                d <= w + h -> (w - 2f) to (d - w)
                d <= 2f * w + h -> (w - (d - (w + h))) to (h - 2f)
                else -> 2f to (h - (d - (2f * w + h)))
            }
            val tintedOuter = Color.argb(90, Color.red(tint), Color.green(tint), Color.blue(tint))
            flarePaint.shader = RadialGradient(
                fx,
                fy,
                radius,
                intArrayOf(Color.argb(145, 255, 255, 255), tintedOuter, Color.TRANSPARENT),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(fx, fy, radius, flarePaint)
        }
    }

    /**
     * Custom FrameLayout rendering a continuously spinning 360° AMOLED neon border
     * with soft feathered glow directly on the compact floating overlay pill.
     */
    private class NeonBorderShell(
        context: Context,
        private val density: Float
    ) : FrameLayout(context) {

        var spinAngle: Float = 0f
        var breathFactor: Float = 1f
        private var primaryColor = Color.parseColor("#00FF88")
        private var secondaryColor = Color.parseColor("#FF1744")
        private var midColor = Color.parseColor("#72FFB8")

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#E6070B14")
        }
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6.5f * density
        }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f * density
        }
        private val rect = RectF()
        private val matrix = Matrix()
        private var cachedShader: SweepGradient? = null
        private var lastW = 0f
        private var lastH = 0f

        init {
            setWillNotDraw(false)
        }

        fun setAccentColors(primary: Int, secondary: Int, mid: Int) {
            primaryColor = primary
            secondaryColor = secondary
            midColor = mid
            cachedShader = null
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) {
                super.onDraw(canvas)
                return
            }

            val inset = 3.5f * density
            rect.set(inset, inset, w - inset, h - inset)
            val radius = h / 2f

            if (cachedShader == null || lastW != w || lastH != h) {
                lastW = w
                lastH = h
                val colors = intArrayOf(
                    primaryColor,
                    secondaryColor,
                    Color.WHITE,
                    midColor,
                    primaryColor,
                    Color.WHITE,
                    primaryColor
                )
                cachedShader = SweepGradient(w / 2f, h / 2f, colors, null)
            }

            matrix.setRotate(spinAngle, w / 2f, h / 2f)
            cachedShader?.setLocalMatrix(matrix)

            canvas.drawRoundRect(rect, radius, radius, bgPaint)

            glowPaint.shader = cachedShader
            glowPaint.alpha = (118 * breathFactor).toInt().coerceIn(50, 180)
            canvas.drawRoundRect(rect, radius, radius, glowPaint)

            borderPaint.shader = cachedShader
            borderPaint.alpha = 248
            canvas.drawRoundRect(rect, radius, radius, borderPaint)

            super.onDraw(canvas)
        }
    }

    companion object {
        const val ACTION_START = "com.example.action.FLOAT_ORB_START"
        const val ACTION_STOP = "com.example.action.FLOAT_ORB_STOP"
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_EMOTION = "extra_emotion"
        const val EXTRA_REQUIRES_APOLOGY = "extra_requires_apology"
        const val EXTRA_START_VOICE = "extra_start_voice"

        private val _isActive = MutableStateFlow(false)
        val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

        private val _events = MutableSharedFlow<FloatingOverlayEvent>(extraBufferCapacity = 16)
        val events: SharedFlow<FloatingOverlayEvent> = _events.asSharedFlow()

        fun start(
            context: Context,
            modeName: String,
            emotionName: String = AgentEmotion.CALM.name,
            requiresApology: Boolean = false
        ) {
            if (!Settings.canDrawOverlays(context)) return
            val i = Intent(context, FloatingOrbService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MODE, modeName)
                putExtra(EXTRA_EMOTION, emotionName)
                putExtra(EXTRA_REQUIRES_APOLOGY, requiresApology)
            }
            context.startService(i)
        }

        fun stop(context: Context) {
            val i = Intent(context, FloatingOrbService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(i)
        }
    }
}
