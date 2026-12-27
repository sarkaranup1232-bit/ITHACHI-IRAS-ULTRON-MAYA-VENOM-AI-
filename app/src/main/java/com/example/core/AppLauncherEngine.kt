package com.example.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.util.Locale
import kotlin.math.min

data class InstalledAppEntry(
    val appName: String,
    val packageName: String,
    val isSystemApp: Boolean = false
)

sealed interface AppLaunchResolution {
    data class Found(
        val app: InstalledAppEntry,
        val confidence: Float,
        val matchedByAlias: Boolean
    ) : AppLaunchResolution

    data class NotInstalled(
        val query: String,
        val suggestions: List<InstalledAppEntry> = emptyList()
    ) : AppLaunchResolution
}

/**
 * Play-compliant dynamic app launcher & fuzzy alias matcher.
 * Queries only launcher activities declared in <queries> (no QUERY_ALL_PACKAGES).
 */
class AppLauncherEngine(private val context: Context) {

    companion object {
        val DEFAULT_ALIASES: Map<String, List<String>> = mapOf(
            "ff" to listOf("free fire", "free fire max", "com.dts.freefireth", "com.dts.freefiremax"),
            "free fire" to listOf("free fire", "free fire max", "com.dts.freefireth", "com.dts.freefiremax"),
            "yt" to listOf("youtube", "com.google.android.youtube"),
            "youtube" to listOf("youtube", "com.google.android.youtube"),
            "ইউটিউব" to listOf("youtube", "com.google.android.youtube"),
            "wa" to listOf("whatsapp", "whatsapp business", "com.whatsapp", "com.whatsapp.w4b"),
            "whatsapp" to listOf("whatsapp", "whatsapp business", "com.whatsapp"),
            "হোয়াটসঅ্যাপ" to listOf("whatsapp", "com.whatsapp"),
            "ig" to listOf("instagram", "com.instagram.android"),
            "insta" to listOf("instagram", "com.instagram.android"),
            "instagram" to listOf("instagram", "com.instagram.android"),
            "fb" to listOf("facebook", "facebook lite", "com.facebook.katana", "com.facebook.lite"),
            "facebook" to listOf("facebook", "com.facebook.katana"),
            "bgmi" to listOf("battlegrounds mobile india", "pubg mobile", "com.pubg.imobile", "com.tencent.ig"),
            "pubg" to listOf("pubg mobile", "battlegrounds mobile india", "com.tencent.ig", "com.pubg.imobile"),
            "cod" to listOf("call of duty", "com.activision.callofduty.shooter"),
            "chrome" to listOf("chrome", "google chrome", "com.android.chrome"),
            "browser" to listOf("chrome", "samsung internet", "firefox", "edge"),
            "spotify" to listOf("spotify", "com.spotify.music"),
            "music" to listOf("spotify", "yt music", "youtube music", "samsung music", "music"),
            "গান" to listOf("spotify", "yt music", "youtube music", "samsung music", "music"),
            "cam" to listOf("camera", "ক্যামেরা"),
            "camera" to listOf("camera"),
            "ক্যামেরা" to listOf("camera"),
            "calc" to listOf("calculator", "samsung calculator"),
            "calculator" to listOf("calculator"),
            "maps" to listOf("maps", "google maps", "com.google.android.apps.maps"),
            "gmail" to listOf("gmail", "com.google.android.gm"),
            "telegram" to listOf("telegram", "org.telegram.messenger"),
            "tg" to listOf("telegram", "org.telegram.messenger"),
            "play store" to listOf("google play store", "play store", "com.android.vending"),
            "settings" to listOf("settings", "com.android.settings"),
            "সেটিংস" to listOf("settings", "com.android.settings")
        )

        fun resolveFromList(
            rawQuery: String,
            apps: List<InstalledAppEntry>,
            customAliases: Map<String, List<String>> = emptyMap()
        ): AppLaunchResolution {
            val query = normalizeQuery(rawQuery)
            if (query.isBlank()) return AppLaunchResolution.NotInstalled(rawQuery.trim())

            val mergedAliases = LinkedHashMap<String, List<String>>(DEFAULT_ALIASES)
            customAliases.forEach { (k, v) -> mergedAliases[k.lowercase(Locale.ROOT)] = v }

            // 1. Exact or alias match
            val aliasTargets = mergedAliases[query]
            if (aliasTargets != null) {
                for (target in aliasTargets) {
                    val found = apps.firstOrNull { app ->
                        app.packageName.equals(target, ignoreCase = true) ||
                            app.appName.lowercase(Locale.ROOT) == target.lowercase(Locale.ROOT) ||
                            app.appName.lowercase(Locale.ROOT).contains(target.lowercase(Locale.ROOT))
                    }
                    if (found != null) {
                        return AppLaunchResolution.Found(found, confidence = 0.98f, matchedByAlias = true)
                    }
                }
            }

            // 2. Direct app name / package exact or substring match
            val exact = apps.firstOrNull {
                it.appName.equals(query, ignoreCase = true) || it.packageName.equals(query, ignoreCase = true)
            }
            if (exact != null) {
                return AppLaunchResolution.Found(exact, confidence = 1.0f, matchedByAlias = false)
            }

            val startsWith = apps.firstOrNull {
                it.appName.lowercase(Locale.ROOT).startsWith(query)
            }
            if (startsWith != null) {
                return AppLaunchResolution.Found(startsWith, confidence = 0.92f, matchedByAlias = false)
            }

            val contains = apps.firstOrNull {
                it.appName.lowercase(Locale.ROOT).contains(query)
            }
            if (contains != null) {
                return AppLaunchResolution.Found(contains, confidence = 0.85f, matchedByAlias = false)
            }

            // 3. Initialism & Fuzzy Levenshtein scoring
            val scored = apps.map { app ->
                val score = similarityScore(query, app.appName.lowercase(Locale.ROOT))
                app to score
            }.sortedByDescending { it.second }

            val best = scored.firstOrNull()
            if (best != null && best.second >= 0.58f) {
                return AppLaunchResolution.Found(best.first, confidence = best.second, matchedByAlias = false)
            }

            val suggestions = scored.filter { it.second >= 0.30f }.take(3).map { it.first }
            return AppLaunchResolution.NotInstalled(rawQuery.trim(), suggestions)
        }

        private fun normalizeQuery(raw: String): String {
            return raw.trim()
                .lowercase(Locale.ROOT)
                .removePrefix("open ")
                .removePrefix("launch ")
                .removePrefix("start ")
                .removePrefix("run ")
                .removeSuffix(" app")
                .removeSuffix(" খোলো")
                .removeSuffix(" চালু করো")
                .trim()
        }

        internal fun similarityScore(query: String, candidate: String): Float {
            if (query.isBlank() || candidate.isBlank()) return 0f
            val initials = candidate.split(Regex("\\s+")).filter { it.isNotBlank() }.map { it.first() }.joinToString("")
            if (initials == query) return 0.90f
            if (initials.startsWith(query) && query.length >= 2) return 0.80f

            val dist = levenshtein(query, candidate)
            val maxLen = maxOf(query.length, candidate.length).coerceAtLeast(1)
            val fullScore = 1f - (dist.toFloat() / maxLen.toFloat())

            val tokenBest = candidate.split(Regex("\\s+")).maxOfOrNull { token ->
                val d = levenshtein(query, token)
                val m = maxOf(query.length, token.length).coerceAtLeast(1)
                1f - (d.toFloat() / m.toFloat())
            } ?: 0f

            return maxOf(fullScore, tokenBest * 0.95f)
        }

        private fun levenshtein(a: String, b: String): Int {
            val dp = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                var prev = dp[0]
                dp[0] = i
                for (j in 1..b.length) {
                    val temp = dp[j]
                    dp[j] = if (a[i - 1] == b[j - 1]) {
                        prev
                    } else {
                        1 + min(prev, min(dp[j], dp[j - 1]))
                    }
                    prev = temp
                }
            }
            return dp[b.length]
        }
    }

    fun getInstalledLauncherApps(): List<InstalledAppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                if (label.isBlank()) return@mapNotNull null
                val appInfo = info.activityInfo?.applicationInfo
                val isSys = appInfo != null &&
                    (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                InstalledAppEntry(label, pkg, isSys)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.appName.lowercase(Locale.ROOT) }
    }

    fun resolveApp(query: String): AppLaunchResolution {
        val apps = getInstalledLauncherApps()
        return resolveFromList(query, apps)
    }

    fun launchApp(entry: InstalledAppEntry): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(entry.packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
