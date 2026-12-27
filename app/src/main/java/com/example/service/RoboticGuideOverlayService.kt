package com.example.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

sealed interface RoboticOverlayEvent {
    data object NextStep : RoboticOverlayEvent
    data object PrevStep : RoboticOverlayEvent
    data object ReplayVoice : RoboticOverlayEvent
    data object DismissGuide : RoboticOverlayEvent
}

/**
 * Dual-Window System-Wide Robotic Visual Screen Guide:
 * 1) Fullscreen pass-through HUD layer (`FLAG_NOT_TOUCHABLE`) drawing:
 *    - Rotating segmented cyber targeting reticle + bounding box corner brackets
 *    - Animated neon robotic directional arrow pointing directly at the highlighted UI element
 *    - Crisp callout tag above/below the target so the user sees exact tap targets over any app
 * 2) Draggable compact floating step controller bar (`PREV`, `NEXT`, `AUDIO`, `DONE`)
 */
class RoboticGuideOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var canvasView: RoboticHudCanvasView? = null
    private var controlBar: LinearLayout? = null
    private var controlParams: WindowManager.LayoutParams? = null
    private var stepBadgeView: TextView? = null
    private var instructionView: TextView? = null
    private var animator: ValueAnimator? = null

    private var stepTitle = "Target Locked"
    private var stepInstruction = "Tap the highlighted control."
    private var stepCounterText = "STEP 1/1"
    private var normX = 0.5f
    private var normY = 0.45f
    private var normW = 0.28f
    private var normH = 0.09f
    private var pixelRect: Rect? = null
    private var accentColor = Color.parseColor("#00F5D4")

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            removeViews()
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Settings.canDrawOverlays(this)) {
            _isActive.value = false
            stopSelf()
            return START_NOT_STICKY
        }

        stepTitle = intent?.getStringExtra(EXTRA_STEP_TITLE) ?: stepTitle
        stepInstruction = intent?.getStringExtra(EXTRA_STEP_INSTRUCTION) ?: stepInstruction
        stepCounterText = intent?.getStringExtra(EXTRA_STEP_COUNTER) ?: stepCounterText
        normX = intent?.getFloatExtra(EXTRA_NORM_X, normX) ?: normX
        normY = intent?.getFloatExtra(EXTRA_NORM_Y, normY) ?: normY
        normW = intent?.getFloatExtra(EXTRA_NORM_W, normW) ?: normW
        normH = intent?.getFloatExtra(EXTRA_NORM_H, normH) ?: normH
        val hasBounds = intent?.getBooleanExtra(EXTRA_HAS_BOUNDS, false) ?: false
        pixelRect = if (hasBounds) {
            Rect(
                intent?.getIntExtra(EXTRA_LEFT, 0) ?: 0,
                intent?.getIntExtra(EXTRA_TOP, 0) ?: 0,
                intent?.getIntExtra(EXTRA_RIGHT, 0) ?: 0,
                intent?.getIntExtra(EXTRA_BOTTOM, 0) ?: 0
            )
        } else null
        runCatching {
            val hex = intent?.getStringExtra(EXTRA_ACCENT_HEX)
            if (!hex.isNullOrBlank()) accentColor = Color.parseColor(hex)
        }

        if (canvasView == null || controlBar == null) {
            removeViews()
            createOverlayWindows()
        } else {
            syncStepVisuals()
        }
        _isActive.value = true
        return START_NOT_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createOverlayWindows() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val density = resources.displayMetrics.density

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        // WINDOW 1: Pass-through Robotic Reticle + Arrow Canvas
        val hudLp = WindowManager.LayoutParams(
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
        val hudView = RoboticHudCanvasView(this, density)
        canvasView = hudView
        runCatching { wm.addView(hudView, hudLp) }

        // WINDOW 2: Draggable Compact Robotic Step Controller
        val barLp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = (76 * density).toInt()
        }
        controlParams = barLp

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val p = (12 * density).toInt()
            setPadding(p, (10 * density).toInt(), p, (10 * density).toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 18 * density
                setColor(Color.parseColor("#EB070C16"))
                setStroke((1.5f * density).toInt(), accentColor)
            }
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val badge = TextView(this).apply {
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accentColor)
        }
        stepBadgeView = badge
        headerRow.addView(badge)

        val instr = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.WHITE)
            maxLines = 2
            setPadding(0, (4 * density).toInt(), 0, (8 * density).toInt())
        }
        instructionView = instr

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        btnRow.addView(makeActionChip("PREV", density) { _events.tryEmit(RoboticOverlayEvent.PrevStep) })
        btnRow.addView(makeActionChip("NEXT", density, accent = true) { _events.tryEmit(RoboticOverlayEvent.NextStep) })
        btnRow.addView(makeActionChip("VOICE", density) { _events.tryEmit(RoboticOverlayEvent.ReplayVoice) })
        btnRow.addView(makeActionChip("CLOSE", density, danger = true) {
            _events.tryEmit(RoboticOverlayEvent.DismissGuide)
            removeViews()
            stopSelf()
        })

        panel.addView(headerRow)
        panel.addView(instr)
        panel.addView(btnRow)

        // Allow dragging the mini guide bar cleanly out of the way
        var downY = 0f
        var downX = 0f
        var startY = 0
        var startX = 0
        panel.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    startX = barLp.x
                    startY = barLp.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    barLp.x = startX + (ev.rawX - downX).toInt()
                    barLp.y = startY - (ev.rawY - downY).toInt()
                    runCatching { wm.updateViewLayout(panel, barLp) }
                    true
                }
                else -> false
            }
        }

        controlBar = panel
        runCatching { wm.addView(panel, barLp) }

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2200L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                val v = anim.animatedValue as Float
                hudView.phase = v
                hudView.invalidate()
            }
            start()
        }

        syncStepVisuals()
    }

    private fun makeActionChip(
        label: String,
        density: Float,
        accent: Boolean = false,
        danger: Boolean = false,
        onClick: () -> Unit
    ): TextView {
        val fill = when {
            danger -> "#33FF3B5C"
            accent -> "#3300F5D4"
            else -> "#22FFFFFF"
        }
        val stroke = when {
            danger -> "#FFFF4D6D"
            accent -> "#FF00F5D4"
            else -> "#66FFFFFF"
        }
        return TextView(this).apply {
            text = label
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            minHeight = (44 * density).toInt()
            val hp = (11 * density).toInt()
            val vp = (6 * density).toInt()
            setPadding(hp, vp, hp, vp)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = (6 * density).toInt()
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 12 * density
                setColor(Color.parseColor(fill))
                setStroke((1.2f * density).toInt(), Color.parseColor(stroke))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun syncStepVisuals() {
        stepBadgeView?.apply {
            text = "$stepCounterText • $stepTitle"
            setTextColor(accentColor)
        }
        instructionView?.text = stepInstruction
        canvasView?.updateTarget(
            title = "$stepCounterText • $stepTitle",
            nx = normX,
            ny = normY,
            nw = normW,
            nh = normH,
            bounds = pixelRect,
            color = accentColor
        )
    }

    private fun removeViews() {
        animator?.cancel()
        animator = null
        runCatching { canvasView?.let { windowManager?.removeView(it) } }
        runCatching { controlBar?.let { windowManager?.removeView(it) } }
        canvasView = null
        controlBar = null
        stepBadgeView = null
        instructionView = null
        _isActive.value = false
    }

    override fun onDestroy() {
        removeViews()
        super.onDestroy()
    }

    private class RoboticHudCanvasView(
        context: Context,
        private val density: Float
    ) : View(context) {
        var phase: Float = 0f
        private var targetLabel: String = "TARGET LOCKED"
        private var nx = 0.5f
        private var ny = 0.45f
        private var nw = 0.28f
        private var nh = 0.09f
        private var pixelBounds: Rect? = null
        private var tint = Color.parseColor("#00F5D4")

        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f * density
        }
        private val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f * density
            pathEffect = DashPathEffect(floatArrayOf(16f * density, 10f * density), 0f)
        }
        private val glowFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.2f * density
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#E6060B14")
        }
        private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12.5f * density
            typeface = Typeface.DEFAULT_BOLD
        }
        private val targetRect = RectF()
        private val badgeRect = RectF()
        private val arrowPath = Path()

        fun updateTarget(
            title: String,
            nx: Float,
            ny: Float,
            nw: Float,
            nh: Float,
            bounds: Rect?,
            color: Int
        ) {
            targetLabel = title
            this.nx = nx.coerceIn(0.08f, 0.92f)
            this.ny = ny.coerceIn(0.10f, 0.88f)
            this.nw = nw.coerceIn(0.12f, 0.72f)
            this.nh = nh.coerceIn(0.05f, 0.45f)
            pixelBounds = bounds
            tint = color
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val b = pixelBounds
            if (b != null && !b.isEmpty) {
                val pad = 8f * density
                targetRect.set(
                    (b.left - pad).coerceAtLeast(10f),
                    (b.top - pad).coerceAtLeast(10f),
                    (b.right + pad).coerceAtMost(w - 10f),
                    (b.bottom + pad).coerceAtMost(h - 10f)
                )
            } else {
                val bw = (nw * w).coerceAtLeast(72f * density)
                val bh = (nh * h).coerceAtLeast(48f * density)
                val cx = nx * w
                val cy = ny * h
                targetRect.set(cx - bw / 2f, cy - bh / 2f, cx + bw / 2f, cy + bh / 2f)
            }

            val cx = targetRect.centerX()
            val cy = targetRect.centerY()
            val pulse = 0.5f + 0.5f * sin(phase * 2f * PI.toFloat())
            val radius = (maxOf(targetRect.width(), targetRect.height()) * 0.55f).coerceIn(34f * density, 118f * density)

            // Soft fill inside target frame
            glowFillPaint.color = Color.argb((34 + 26 * pulse).toInt(), Color.red(tint), Color.green(tint), Color.blue(tint))
            canvas.drawRoundRect(targetRect, 14f * density, 14f * density, glowFillPaint)

            // Outer pulsing targeting ring
            ringPaint.color = tint
            ringPaint.alpha = (165 + 85 * pulse).toInt()
            canvas.drawCircle(cx, cy, radius + pulse * 10f * density, ringPaint)

            // Rotating dashed HUD radar reticle
            dashPaint.color = Color.WHITE
            dashPaint.alpha = 210
            canvas.save()
            canvas.rotate(phase * 360f, cx, cy)
            canvas.drawCircle(cx, cy, radius * 0.82f, dashPaint)
            canvas.restore()

            // Corner robotic lock brackets around exact UI target bounds
            val bracketLen = 14f * density
            ringPaint.alpha = 255
            val l = targetRect.left
            val t = targetRect.top
            val r = targetRect.right
            val bt = targetRect.bottom
            // TL
            canvas.drawLine(l, t, l + bracketLen, t, ringPaint)
            canvas.drawLine(l, t, l, t + bracketLen, ringPaint)
            // TR
            canvas.drawLine(r - bracketLen, t, r, t, ringPaint)
            canvas.drawLine(r, t, r, t + bracketLen, ringPaint)
            // BL
            canvas.drawLine(l, bt - bracketLen, l, bt, ringPaint)
            canvas.drawLine(l, bt, l + bracketLen, bt, ringPaint)
            // BR
            canvas.drawLine(r - bracketLen, bt, r, bt, ringPaint)
            canvas.drawLine(r, bt - bracketLen, r, bt, ringPaint)

            // Animated Robotic Directional Arrow pointing inward toward target
            val fromAbove = cy > h * 0.34f
            val fromLeft = cx > w * 0.5f
            val bounce = sin(phase * 4f * PI.toFloat()) * 9f * density
            val tipX = if (fromLeft) targetRect.left - 8f * density else targetRect.right + 8f * density
            val tipY = if (fromAbove) targetRect.top - 8f * density else targetRect.bottom + 8f * density
            val tailX = (if (fromLeft) tipX - 68f * density else tipX + 68f * density) -
                (if (fromLeft) bounce else -bounce)
            val tailY = (if (fromAbove) tipY - 68f * density else tipY + 68f * density) -
                (if (fromAbove) bounce else -bounce)
            val shiftedTipX = tipX + (if (fromLeft) bounce * 0.45f else -bounce * 0.45f)
            val shiftedTipY = tipY + (if (fromAbove) bounce * 0.45f else -bounce * 0.45f)

            val angle = atan2((shiftedTipY - tailY).toDouble(), (shiftedTipX - tailX).toDouble())
            val headLen = 17f * density
            arrowPaint.color = tint
            arrowPath.reset()
            arrowPath.moveTo(tailX, tailY)
            arrowPath.lineTo(shiftedTipX, shiftedTipY)
            arrowPath.moveTo(
                shiftedTipX - headLen * cos(angle - 0.52).toFloat(),
                shiftedTipY - headLen * sin(angle - 0.52).toFloat()
            )
            arrowPath.lineTo(shiftedTipX, shiftedTipY)
            arrowPath.lineTo(
                shiftedTipX - headLen * cos(angle + 0.52).toFloat(),
                shiftedTipY - headLen * sin(angle + 0.52).toFloat()
            )
            canvas.drawPath(arrowPath, arrowPaint)

            // Crisp floating HUD tag pill
            val textW = badgeTextPaint.measureText(targetLabel)
            val badgeW = textW + 24f * density
            val badgeH = 28f * density
            val bx = (tailX - badgeW / 2f).coerceIn(14f * density, w - badgeW - 14f * density)
            val by = (if (fromAbove) tailY - badgeH - 8f * density else tailY + 8f * density)
                .coerceIn(40f * density, h - badgeH - 120f * density)
            badgeRect.set(bx, by, bx + badgeW, by + badgeH)
            canvas.drawRoundRect(badgeRect, 14f * density, 14f * density, badgeBgPaint)
            ringPaint.strokeWidth = 1.6f * density
            canvas.drawRoundRect(badgeRect, 14f * density, 14f * density, ringPaint)
            ringPaint.strokeWidth = 3f * density
            canvas.drawText(targetLabel, bx + 12f * density, by + 18.5f * density, badgeTextPaint)
        }
    }

    companion object {
        const val ACTION_START = "com.example.action.ROBOTIC_GUIDE_START"
        const val ACTION_STOP = "com.example.action.ROBOTIC_GUIDE_STOP"
        const val EXTRA_STEP_TITLE = "extra_step_title"
        const val EXTRA_STEP_INSTRUCTION = "extra_step_instruction"
        const val EXTRA_STEP_COUNTER = "extra_step_counter"
        const val EXTRA_NORM_X = "extra_norm_x"
        const val EXTRA_NORM_Y = "extra_norm_y"
        const val EXTRA_NORM_W = "extra_norm_w"
        const val EXTRA_NORM_H = "extra_norm_h"
        const val EXTRA_HAS_BOUNDS = "extra_has_bounds"
        const val EXTRA_LEFT = "extra_left"
        const val EXTRA_TOP = "extra_top"
        const val EXTRA_RIGHT = "extra_right"
        const val EXTRA_BOTTOM = "extra_bottom"
        const val EXTRA_ACCENT_HEX = "extra_accent_hex"

        private val _isActive = MutableStateFlow(false)
        val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

        private val _events = MutableSharedFlow<RoboticOverlayEvent>(extraBufferCapacity = 16)
        val events: SharedFlow<RoboticOverlayEvent> = _events.asSharedFlow()

        fun showStep(context: Context, step: com.example.core.GuideStep, totalSteps: Int) {
            if (!Settings.canDrawOverlays(context)) return
            val i = Intent(context, RoboticGuideOverlayService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_STEP_TITLE, step.title)
                putExtra(EXTRA_STEP_INSTRUCTION, step.instruction)
                putExtra(EXTRA_STEP_COUNTER, "STEP ${step.stepNumber}/$totalSteps")
                putExtra(EXTRA_NORM_X, step.normalizedX)
                putExtra(EXTRA_NORM_Y, step.normalizedY)
                putExtra(EXTRA_NORM_W, step.normalizedW)
                putExtra(EXTRA_NORM_H, step.normalizedH)
                putExtra(EXTRA_ACCENT_HEX, step.accentHex)
                val b = step.pixelBounds
                putExtra(EXTRA_HAS_BOUNDS, b != null && !b.isEmpty)
                if (b != null) {
                    putExtra(EXTRA_LEFT, b.left)
                    putExtra(EXTRA_TOP, b.top)
                    putExtra(EXTRA_RIGHT, b.right)
                    putExtra(EXTRA_BOTTOM, b.bottom)
                }
            }
            context.startService(i)
        }

        fun stop(context: Context) {
            val i = Intent(context, RoboticGuideOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(i)
        }
    }
}
