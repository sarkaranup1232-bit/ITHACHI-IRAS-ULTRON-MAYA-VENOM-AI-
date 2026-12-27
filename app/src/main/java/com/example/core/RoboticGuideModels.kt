package com.example.core

import android.graphics.Rect
import java.util.UUID

/**
 * Visible non-password UI element captured safely via Accessibility node tree
 * for robotic floating arrow & reticle ring targeting.
 */
data class UiNodeTarget(
    val label: String,
    val bounds: Rect,
    val clickable: Boolean,
    val className: String
)

/**
 * Single robotic HUD visual guidance step projected either over the live phone display
 * (via RoboticGuideOverlayService) or directly over an in-app screenshot canvas.
 */
data class GuideStep(
    val id: String = UUID.randomUUID().toString(),
    val stepNumber: Int,
    val title: String,
    val instruction: String,
    val targetLabel: String,
    val normalizedX: Float,
    val normalizedY: Float,
    val normalizedW: Float = 0.24f,
    val normalizedH: Float = 0.08f,
    val pixelBounds: Rect? = null,
    val accentHex: String = "#00F5D4"
)

data class RoboticGuideSession(
    val isActive: Boolean = false,
    val query: String = "",
    val steps: List<GuideStep> = emptyList(),
    val currentIndex: Int = 0,
    val overlayActive: Boolean = false
) {
    val activeStep: GuideStep?
        get() = steps.getOrNull(currentIndex)
}

object RoboticGuidePlanner {

    private val TARGET_TAG_REGEX = Regex("""\[TARGET:([^|\]]+)\|([0-9.]+)\|([0-9.]+)]""")

    fun stripTargetTags(raw: String): String =
        TARGET_TAG_REGEX.replace(raw, "").replace(Regex("\n{3,}"), "\n\n").trim()

    fun extractStepsFromVisionReply(rawReply: String, fallbackQuestion: String): List<GuideStep> {
        val matches = TARGET_TAG_REGEX.findAll(rawReply).toList()
        if (matches.isNotEmpty()) {
            return matches.take(4).mapIndexed { index, m ->
                val label = m.groupValues[1].trim().ifBlank { "Target ${index + 1}" }
                val nx = m.groupValues[2].toFloatOrNull()?.coerceIn(0.12f, 0.88f) ?: 0.5f
                val ny = m.groupValues[3].toFloatOrNull()?.coerceIn(0.12f, 0.88f) ?: 0.5f
                GuideStep(
                    stepNumber = index + 1,
                    title = label.take(28),
                    instruction = "Step ${index + 1}: Check \"$label\"",
                    targetLabel = label,
                    normalizedX = nx,
                    normalizedY = ny,
                    normalizedW = 0.28f,
                    normalizedH = 0.11f,
                    accentHex = if (index == 0) "#00F5D4" else "#FF3366"
                )
            }
        }
        return listOf(
            GuideStep(
                stepNumber = 1,
                title = "IRIS Focus Zone",
                instruction = fallbackQuestion.take(72).ifBlank { "Inspect highlighted control." },
                targetLabel = "Primary Control",
                normalizedX = 0.5f,
                normalizedY = 0.48f,
                normalizedW = 0.42f,
                normalizedH = 0.16f,
                accentHex = "#00F5D4"
            )
        )
    }

    fun buildLiveScreenGuideSteps(
        targets: List<UiNodeTarget>,
        screenW: Int,
        screenH: Int,
        query: String,
        isBn: Boolean
    ): List<GuideStep> {
        val safeW = screenW.coerceAtLeast(720).toFloat()
        val safeH = screenH.coerceAtLeast(1280).toFloat()
        val cleanQuery = query.trim().lowercase()

        val ranked = targets
            .filter { it.label.isNotBlank() && it.bounds.width() > 20 && it.bounds.height() > 20 }
            .sortedByDescending { node ->
                var score = if (node.clickable) 10 else 2
                if (cleanQuery.isNotBlank() && cleanQuery.split(" ").any { tok ->
                        tok.length >= 3 && node.label.lowercase().contains(tok)
                    }
                ) {
                    score += 50
                }
                score
            }
            .distinctBy { it.label.lowercase() }
            .take(4)

        if (ranked.isEmpty()) {
            return listOf(
                GuideStep(
                    stepNumber = 1,
                    title = if (isBn) "স্ক্রিন স্ক্যান প্রস্তুত" else "Screen Scan Ready",
                    instruction = if (isBn) {
                        "এই অংশে ট্যাপ করুন বা যেকোনো অ্যাপ খুলে IRIS-কে গাইড করতে বলুন।"
                    } else {
                        "Open any app or tap the highlighted zone for IRIS robotic guidance."
                    },
                    targetLabel = "Active Zone",
                    normalizedX = 0.5f,
                    normalizedY = 0.46f,
                    normalizedW = 0.46f,
                    normalizedH = 0.12f
                )
            )
        }

        return ranked.mapIndexed { idx, node ->
            val b = node.bounds
            GuideStep(
                stepNumber = idx + 1,
                title = node.label.take(26),
                instruction = if (isBn) {
                    "ধাপ ${idx + 1}: '${node.label}' অপশনটি দেখুন ও প্রয়োজনে ট্যাপ করুন।"
                } else {
                    "Step ${idx + 1}: Locate and tap '${node.label}'."
                },
                targetLabel = node.label,
                normalizedX = (b.centerX() / safeW).coerceIn(0.08f, 0.92f),
                normalizedY = (b.centerY() / safeH).coerceIn(0.08f, 0.92f),
                normalizedW = (b.width() / safeW).coerceIn(0.14f, 0.78f),
                normalizedH = (b.height() / safeH).coerceIn(0.05f, 0.35f),
                pixelBounds = b,
                accentHex = if (idx % 2 == 0) "#00F5D4" else "#FF3366"
            )
        }
    }
}
