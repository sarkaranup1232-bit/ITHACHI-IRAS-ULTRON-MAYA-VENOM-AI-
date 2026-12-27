package com.example.core

import android.content.Context
import com.example.service.CapturedNotification
import java.io.File
import java.util.Locale
import java.util.UUID

// ---------------- ITACHI: Forensic Scam, URL & Permission Risk Auditor ----------------

enum class RiskSeverity(val label: String) {
    SAFE("SAFE"),
    WARNING("CAUTION"),
    HIGH("HIGH RISK")
}

data class SecurityFinding(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val detail: String,
    val severity: RiskSeverity,
    val source: String
)

data class ItachiAuditReport(
    val safetyScore: Int,
    val overallSeverity: RiskSeverity,
    val scannedAlerts: Int,
    val flaggedAlerts: Int,
    val activeShields: Int,
    val totalShields: Int,
    val findings: List<SecurityFinding>,
    val timestampMs: Long = System.currentTimeMillis()
)

// ---------------- ULTRON: Multi-Step Automation Routines ----------------

enum class UltronRoutineId(
    val titleEn: String,
    val titleBn: String,
    val subtitle: String,
    val steps: List<String>
) {
    GAMING_OVERDRIVE(
        titleEn = "Gaming Overdrive",
        titleBn = "গেমিং ওভারড্রাইভ",
        subtitle = "Trim RAM + Check Thermal + Enable Quiet Shield",
        steps = listOf("Trim background RAM", "Inspect battery thermal load", "Silence stray voice readouts")
    ),
    NIGHT_SHIELD(
        titleEn = "Night Shield",
        titleBn = "নাইট শিল্ড প্রোটোকল",
        subtitle = "Mute auto-TTS + Enable DND (if granted) + Arm Focus",
        steps = listOf("Switch to Quiet Mode", "Enable Do Not Disturb if permitted", "Run ITACHI alert scan")
    ),
    CREATOR_STUDIO(
        titleEn = "Creator Studio Prep",
        titleBn = "ক্রিয়েটর স্টুডিও প্রস্তুতি",
        subtitle = "RAM boost + Dry-Run check + Open Creator Brief",
        steps = listOf("Clear app temp memory", "Verify quiet recording posture", "Generate daily pipeline brief")
    ),
    POWER_GOVERNOR(
        titleEn = "Battery & Thermal Governor",
        titleBn = "ব্যাটারি ও থার্মাল গভর্নর",
        subtitle = "Inspect thermal spike + Trim RAM + Battery Saver check",
        steps = listOf("Measure battery & thermal delta", "Trim memory pressure", "Open Battery Saver if thermal high")
    )
}

// ---------------- VENOM: Consent-Gated Safe Cache & Accessibility Macro Engine ----------------

data class CacheBucketSummary(
    val name: String,
    val fileCount: Int,
    val sizeBytes: Long
)

data class VenomCacheReport(
    val totalFiles: Int,
    val totalBytes: Long,
    val buckets: List<CacheBucketSummary>,
    val requiresConsent: Boolean = true
) {
    val formattedSize: String
        get() {
            val kb = totalBytes / 1024.0
            val mb = kb / 1024.0
            return when {
                mb >= 1.0 -> String.format(Locale.US, "%.2f MB", mb)
                kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
                else -> "$totalBytes B"
            }
        }
}

data class VenomMacroStep(
    val action: String, // SCROLL_DOWN, SCROLL_UP, READ_SCREEN, TAP_TEXT, BACK, HOME
    val arg: String = ""
)

data class VenomMacroPreset(
    val id: String,
    val name: String,
    val description: String,
    val steps: List<VenomMacroStep>
)

object AgentPowerEngine {

    private val URL_REGEX = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val SUSPICIOUS_SCAM_PHRASES = listOf(
        "kyc", "account blocked", "suspended", "lottery", "claim prize", "free diamond",
        "free fire topup", "bit.ly", "tinyurl", "ngrok", "verify immediately", "urgent action",
        "bank otp", "pin share", "আপনার অ্যাকাউন্ট বন্ধ", "পুরস্কার জিতেছেন", "ক্লিক করুন"
    )
    private val SHORTENER_HOSTS = listOf("bit.ly", "tinyurl.com", "t.co", "rb.gy", "is.gd", "cutt.ly")

    fun runItachiAudit(
        notifications: List<CapturedNotification>,
        permissions: List<PermissionStatusItem>,
        dryRunEnabled: Boolean
    ): ItachiAuditReport {
        val findings = mutableListOf<SecurityFinding>()
        var flaggedCount = 0

        notifications.take(25).forEach { notif ->
            val combined = "${notif.sender} ${notif.text}".lowercase()
            val urls = URL_REGEX.findAll(notif.text).map { it.value }.toList()
            val scamPhraseHit = SUSPICIOUS_SCAM_PHRASES.firstOrNull { it in combined }
            val shortLinkHit = urls.firstOrNull { u -> SHORTENER_HOSTS.any { h -> u.lowercase().contains(h) } }
            val insecureHttp = urls.firstOrNull { it.lowercase().startsWith("http://") }

            when {
                scamPhraseHit != null -> {
                    flaggedCount++
                    findings.add(
                        SecurityFinding(
                            title = "Suspicious Phishing / Urgency Pattern",
                            detail = "${notif.sender}: matched \"$scamPhraseHit\" — verify via IRIS before tapping.",
                            severity = RiskSeverity.HIGH,
                            source = notif.packageName.substringAfterLast('.')
                        )
                    )
                }
                shortLinkHit != null -> {
                    flaggedCount++
                    findings.add(
                        SecurityFinding(
                            title = "Obfuscated Short Link Detected",
                            detail = "${notif.sender} sent a shortened URL ($shortLinkHit).",
                            severity = RiskSeverity.WARNING,
                            source = notif.packageName.substringAfterLast('.')
                        )
                    )
                }
                insecureHttp != null -> {
                    flaggedCount++
                    findings.add(
                        SecurityFinding(
                            title = "Unencrypted HTTP Link",
                            detail = "${notif.sender} contains an unencrypted HTTP URL.",
                            severity = RiskSeverity.WARNING,
                            source = notif.packageName.substringAfterLast('.')
                        )
                    )
                }
            }
        }

        val missingCore = permissions.filter { !it.isGranted && it.id in setOf("notif_listener", "accessibility", "overlay") }
        missingCore.forEach { perm ->
            findings.add(
                SecurityFinding(
                    title = "Shield Disabled: ${perm.title}",
                    detail = "Enable ${perm.title} in Access Center for full real-time monitoring.",
                    severity = RiskSeverity.WARNING,
                    source = "Permission Inspector"
                )
            )
        }

        if (dryRunEnabled) {
            findings.add(
                SecurityFinding(
                    title = "Dry-Run Guard Armed",
                    detail = "Destructive & automated UI execution is locked to preview-only verification.",
                    severity = RiskSeverity.SAFE,
                    source = "ITACHI Guard"
                )
            )
        }

        if (findings.isEmpty()) {
            findings.add(
                SecurityFinding(
                    title = "Clean Perimeter",
                    detail = "No phishing triggers or unverified redirects detected across recent alerts.",
                    severity = RiskSeverity.SAFE,
                    source = "ITACHI Forensic Core"
                )
            )
        }

        val activeCount = permissions.count { it.isGranted }
        val totalCount = permissions.size.coerceAtLeast(1)
        val rawScore = (100 - flaggedCount * 24 - missingCore.size * 8).coerceIn(18, 100)
        val overall = when {
            findings.any { it.severity == RiskSeverity.HIGH } -> RiskSeverity.HIGH
            findings.any { it.severity == RiskSeverity.WARNING } -> RiskSeverity.WARNING
            else -> RiskSeverity.SAFE
        }

        return ItachiAuditReport(
            safetyScore = rawScore,
            overallSeverity = overall,
            scannedAlerts = notifications.size,
            flaggedAlerts = flaggedCount,
            activeShields = activeCount,
            totalShields = totalCount,
            findings = findings
        )
    }

    /**
     * Play-policy compliant app-scoped cache & temp artifact scanner (no broad storage permission needed).
     */
    fun scanSafeCacheTargets(context: Context): VenomCacheReport {
        val bucketTargets = listOf(
            "App Cache" to context.cacheDir,
            "Code & Shader Cache" to context.codeCacheDir,
            "External App Cache" to context.externalCacheDir
        )
        val buckets = bucketTargets.mapNotNull { (label, dir) ->
            if (dir == null || !dir.exists()) return@mapNotNull null
            var count = 0
            var bytes = 0L
            dir.walkTopDown().forEach { f ->
                if (f.isFile) {
                    count++
                    bytes += f.length()
                }
            }
            CacheBucketSummary(label, count, bytes)
        }
        return VenomCacheReport(
            totalFiles = buckets.sumOf { it.fileCount },
            totalBytes = buckets.sumOf { it.sizeBytes },
            buckets = buckets,
            requiresConsent = true
        )
    }

    fun executeSafeCacheSweep(context: Context): Pair<Int, Long> {
        var deletedCount = 0
        var reclaimedBytes = 0L
        val dirs = listOfNotNull(context.cacheDir, context.codeCacheDir, context.externalCacheDir)
        for (root in dirs) {
            if (!root.exists()) continue
            root.listFiles()?.forEach { child ->
                // Preserve active TTS audio files if just written? Keep safe deletion of temp files
                if (child.name.startsWith("gemini_direct_tts")) return@forEach
                val size = measureDir(child)
                val files = countFiles(child)
                if (child.deleteRecursively()) {
                    deletedCount += files.coerceAtLeast(1)
                    reclaimedBytes += size
                }
            }
        }
        return deletedCount to reclaimedBytes
    }

    private fun measureDir(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { measureDir(it) } ?: 0L
    }

    private fun countFiles(file: File): Int {
        if (!file.exists()) return 0
        if (file.isFile) return 1
        return file.listFiles()?.sumOf { countFiles(it) } ?: 0
    }

    val defaultVenomMacros: List<VenomMacroPreset> = listOf(
        VenomMacroPreset(
            id = "macro_scan_scroll",
            name = "Deep Feed Scan",
            description = "Read screen → Scroll down → Read next section",
            steps = listOf(
                VenomMacroStep("READ_SCREEN"),
                VenomMacroStep("SCROLL_DOWN"),
                VenomMacroStep("READ_SCREEN")
            )
        ),
        VenomMacroPreset(
            id = "macro_scroll_twice",
            name = "Turbo Dual Scroll",
            description = "Smooth downward scroll x2 with ITACHI safety pace",
            steps = listOf(
                VenomMacroStep("SCROLL_DOWN"),
                VenomMacroStep("SCROLL_DOWN")
            )
        ),
        VenomMacroPreset(
            id = "macro_return_top",
            name = "Rewind & Inspect",
            description = "Scroll back up + extract active screen labels",
            steps = listOf(
                VenomMacroStep("SCROLL_UP"),
                VenomMacroStep("READ_SCREEN")
            )
        )
    )
}
