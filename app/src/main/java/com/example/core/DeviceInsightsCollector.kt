package com.example.core

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Process
import android.provider.Settings

data class AppUsageEntry(
    val appName: String,
    val packageName: String,
    val foregroundMinutes: Long
)

data class SafeDeviceInsights(
    val installedLauncherAppCount: Int = 0,
    val usageAccessGranted: Boolean = false,
    val screenTimeMinutesToday: Long = 0L,
    val topApps: List<AppUsageEntry> = emptyList(),
    val stepCountToday: Int? = null,
    val stepSensorAvailable: Boolean = false
) {
    val mostUsedApp: AppUsageEntry? get() = topApps.firstOrNull()
}

enum class AppIconPreset(val id: String, val label: String, val aliasClassName: String) {
    DEFAULT("DEFAULT", "MOUSOMI Core", "com.example.MainActivityAliasDefault"),
    MAYA("MAYA", "MAYA Aurora", "com.example.MainActivityAliasMaya"),
    VENOM("VENOM", "VENOM Symbiote", "com.example.MainActivityAliasVenom");

    companion object {
        fun fromId(id: String): AppIconPreset =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DEFAULT
    }
}

object AppIconSwitcher {
    fun applyPreset(context: Context, preset: AppIconPreset): Boolean {
        return try {
            val pm = context.packageManager
            // Enable target FIRST so the launcher icon is never missing even momentarily
            val targetComp = ComponentName(context.packageName, preset.aliasClassName)
            pm.setComponentEnabledSetting(
                targetComp,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            AppIconPreset.entries.filter { it != preset }.forEach { other ->
                pm.setComponentEnabledSetting(
                    ComponentName(context.packageName, other.aliasClassName),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
            true
        } catch (e: Exception) {
            DiagnosticLogBuffer.recordError("AppIconSwitcher", "Failed switching icon preset", e)
            false
        }
    }
}

class DeviceInsightsCollector(
    private val context: Context,
    private val launcherEngine: AppLauncherEngine
) {
    fun isUsageAccessGranted(): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }

    fun openUsageAccessSettings() {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun readInsights(stepCount: Int?): SafeDeviceInsights {
        val installed = launcherEngine.getInstalledLauncherApps()
        val labelMap = installed.associate { it.packageName to it.appName }
        val usageOk = isUsageAccessGranted()
        var totalMinutes = 0L
        var topApps = emptyList<AppUsageEntry>()

        if (usageOk) {
            runCatching {
                val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                val now = System.currentTimeMillis()
                val startOfDay = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }.timeInMillis

                val stats = usm?.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfDay, now).orEmpty()
                val grouped = stats
                    .filter { it.totalTimeInForeground > 60_000L }
                    .groupBy { it.packageName }
                    .mapValues { (_, list) -> list.sumOf { it.totalTimeInForeground } }
                    .entries
                    .sortedByDescending { it.value }

                totalMinutes = grouped.sumOf { it.value } / 60_000L
                topApps = grouped.take(10).map { (pkg, ms) ->
                    AppUsageEntry(
                        appName = labelMap[pkg] ?: pkg.substringAfterLast('.'),
                        packageName = pkg,
                        foregroundMinutes = ms / 60_000L
                    )
                }
            }
        }

        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val hasStepSensor = sm?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null

        return SafeDeviceInsights(
            installedLauncherAppCount = installed.size,
            usageAccessGranted = usageOk,
            screenTimeMinutesToday = totalMinutes,
            topApps = topApps,
            stepCountToday = stepCount,
            stepSensorAvailable = hasStepSensor
        )
    }

    companion object {
        fun buildSpokenPhoneAndAppReport(
            isBn: Boolean,
            telemetry: DeviceTelemetry,
            insights: SafeDeviceInsights
        ): String {
            val top = insights.topApps.take(3)
            val steps = insights.stepCountToday
            return if (isBn) {
                val usageLine = if (insights.usageAccessGranted && top.isNotEmpty()) {
                    val topName = top.first().appName
                    val topMins = top.first().foregroundMinutes
                    val others = top.drop(1).joinToString(", ") { "${it.appName} ${it.foregroundMinutes} মিনিট" }
                    val othersClause = if (others.isNotBlank()) " এর পরে আছে $others।" else ""
                    "আজ আপনার সবচেয়ে বেশি ব্যবহৃত অ্যাপ $topName ($topMins মিনিট)।$othersClause মোট স্ক্রিন টাইম ${insights.screenTimeMinutesToday} মিনিট।"
                } else if (insights.usageAccessGranted) {
                    "আজ এখনো পর্যাপ্ত অ্যাপ ব্যবহারের ডেটা জমা হয়নি।"
                } else {
                    "সবচেয়ে বেশি ব্যবহৃত অ্যাপ জানতে Usage Access পারমিশন চালু করুন।"
                }
                val stepClause = if (steps != null) " আজকের স্টেপ কাউন্ট $steps।" else ""
                "স্যার, আপনার ফোনে ${insights.installedLauncherAppCount}টি অ্যাপ ইনস্টল আছে। $usageLine ফোনের ব্যাটারি ${telemetry.batteryPercent} শতাংশ, র‍্যাম ${telemetry.ramPercent} শতাংশ ও স্টোরেজ ${telemetry.storagePercent} শতাংশ ব্যবহৃত হচ্ছে।$stepClause"
            } else {
                val usageLine = if (insights.usageAccessGranted && top.isNotEmpty()) {
                    val topName = top.first().appName
                    val topMins = top.first().foregroundMinutes
                    val others = top.drop(1).joinToString(", ") { "${it.appName} (${it.foregroundMinutes}m)" }
                    val othersClause = if (others.isNotBlank()) " Next: $others." else ""
                    "Your most used app today is $topName at $topMins minutes.$othersClause Total screen time is ${insights.screenTimeMinutesToday} minutes."
                } else if (insights.usageAccessGranted) {
                    "No foreground app usage recorded yet today."
                } else {
                    "Grant Usage Access to rank your most-used apps and screen time."
                }
                val stepClause = if (steps != null) " Steps today: $steps." else ""
                "Sir, you have ${insights.installedLauncherAppCount} apps installed. $usageLine Battery is ${telemetry.batteryPercent}%, RAM ${telemetry.ramPercent}%, and Storage ${telemetry.storagePercent}%.$stepClause"
            }
        }
    }
}

class StepCounterMonitor(private val context: Context) {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private var listener: SensorEventListener? = null
    private var baselineSteps: Float? = null

    fun start(onStepsUpdated: (Int) -> Unit) {
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return
        if (listener != null) return
        val eventListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val totalSinceBoot = event?.values?.firstOrNull() ?: return
                val base = baselineSteps ?: totalSinceBoot.also { baselineSteps = it }
                val delta = (totalSinceBoot - base).toInt().coerceAtLeast(0)
                onStepsUpdated(delta)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        listener = eventListener
        sensorManager.registerListener(eventListener, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        listener?.let { sensorManager?.unregisterListener(it) }
        listener = null
    }
}
