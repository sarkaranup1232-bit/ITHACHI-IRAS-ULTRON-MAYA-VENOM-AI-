package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Privacy-safe Accessibility Service implementing open-skydive-inspired visible UI automation:
 * - Global nav (Home, Back, Recents, Notifications, Quick Settings, Lock Screen, Screenshot)
 * - Read non-password visible labels for IRIS / ULTRON screen awareness
 * - Tap matching UI buttons/items by visible text
 * - Smooth directional scroll/swipe gestures
 */
class MousomiAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isRunning.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Never logs keystrokes or reads password fields.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        instance = null
        _isRunning.value = false
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instance: MousomiAccessibilityService? = null

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun performHome(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_HOME) == true
        fun performBack(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_BACK) == true
        fun performRecents(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_RECENTS) == true
        fun openNotifications(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) == true
        fun openQuickSettings(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS) == true

        fun lockScreen(): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                instance?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) == true
            } else {
                false
            }
        }

        fun takeScreenshot(): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                instance?.performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT) == true
            } else {
                false
            }
        }

        fun readScreenSummary(maxItems: Int = 22): String? {
            val svc = instance ?: return null
            val root = svc.rootInActiveWindow ?: return null
            val labels = LinkedHashSet<String>()
            collectSafeLabels(root, labels, maxItems)
            return if (labels.isEmpty()) null else labels.joinToString(" | ")
        }

        fun captureVisibleTargets(maxItems: Int = 28): List<com.example.core.UiNodeTarget> {
            val svc = instance ?: return emptyList()
            val root = svc.rootInActiveWindow ?: return emptyList()
            val results = mutableListOf<com.example.core.UiNodeTarget>()
            collectVisibleTargets(root, results, maxItems)
            return results
        }

        private fun collectVisibleTargets(
            node: AccessibilityNodeInfo?,
            out: MutableList<com.example.core.UiNodeTarget>,
            maxItems: Int
        ) {
            if (node == null || out.size >= maxItems) return
            if (node.isPassword) return

            val label = listOfNotNull(node.text?.toString(), node.contentDescription?.toString())
                .firstOrNull { it.isNotBlank() }
                ?.trim()

            if (!label.isNullOrBlank() && label.length <= 64 && node.isVisibleToUser) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (!rect.isEmpty && rect.width() >= 18 && rect.height() >= 18) {
                    out.add(
                        com.example.core.UiNodeTarget(
                            label = label,
                            bounds = rect,
                            clickable = node.isClickable || (node.parent?.isClickable == true),
                            className = node.className?.toString()?.substringAfterLast('.').orEmpty()
                        )
                    )
                }
            }
            for (i in 0 until node.childCount) {
                if (out.size >= maxItems) break
                collectVisibleTargets(node.getChild(i), out, maxItems)
            }
        }

        private fun collectSafeLabels(
            node: AccessibilityNodeInfo?,
            out: MutableSet<String>,
            maxItems: Int
        ) {
            if (node == null || out.size >= maxItems) return
            if (node.isPassword) return
            val label = listOfNotNull(node.text?.toString(), node.contentDescription?.toString())
                .firstOrNull { it.isNotBlank() }
                ?.trim()
            if (!label.isNullOrBlank() && label.length <= 64) {
                out.add(label)
            }
            for (i in 0 until node.childCount) {
                if (out.size >= maxItems) break
                collectSafeLabels(node.getChild(i), out, maxItems)
            }
        }

        fun clickNodeByText(query: String): Boolean {
            val svc = instance ?: return false
            val root = svc.rootInActiveWindow ?: return false
            val clean = query.trim()
            if (clean.isEmpty()) return false

            val directMatches = root.findAccessibilityNodeInfosByText(clean)
            for (node in directMatches) {
                if (node.isPassword) continue
                var target: AccessibilityNodeInfo? = node
                while (target != null) {
                    if (target.isClickable && target.isEnabled) {
                        if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
                    }
                    target = target.parent
                }
                // Fallback gesture tap on node bounds if container didn't expose isClickable
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (!rect.isEmpty && tapAt(rect.centerX().toFloat(), rect.centerY().toFloat())) {
                    return true
                }
            }
            return false
        }

        fun tapAt(x: Float, y: Float): Boolean {
            val svc = instance ?: return false
            val path = Path().apply { moveTo(x, y) }
            val stroke = GestureDescription.StrokeDescription(path, 0L, 48L)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            return svc.dispatchGesture(gesture, null, null)
        }

        fun scrollScreen(direction: String): Boolean {
            val svc = instance ?: return false
            val dm = svc.resources.displayMetrics
            val cx = dm.widthPixels * 0.5f
            val cy = dm.heightPixels * 0.5f
            val (sx, sy, ex, ey) = when (direction.uppercase()) {
                "DOWN" -> listOf(cx, dm.heightPixels * 0.72f, cx, dm.heightPixels * 0.28f)
                "UP" -> listOf(cx, dm.heightPixels * 0.28f, cx, dm.heightPixels * 0.72f)
                "LEFT" -> listOf(dm.widthPixels * 0.80f, cy, dm.widthPixels * 0.20f, cy)
                "RIGHT" -> listOf(dm.widthPixels * 0.20f, cy, dm.widthPixels * 0.80f, cy)
                else -> listOf(cx, dm.heightPixels * 0.72f, cx, dm.heightPixels * 0.28f)
            }
            val path = Path().apply {
                moveTo(sx, sy)
                lineTo(ex, ey)
            }
            val stroke = GestureDescription.StrokeDescription(path, 0L, 340L)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            return svc.dispatchGesture(gesture, null, null)
        }
    }
}
