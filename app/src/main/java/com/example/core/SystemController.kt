package com.example.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.example.service.MousomiAccessibilityService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DeviceTelemetry(
    val ramUsedMb: Long = 0L,
    val ramTotalMb: Long = 1L,
    val ramPercent: Int = 0,
    val batteryPercent: Int = 0,
    val batteryTempC: Float = 0f,
    val isCharging: Boolean = false,
    val storageUsedGb: Float = 0f,
    val storageTotalGb: Float = 1f,
    val storagePercent: Int = 0,
    val networkLabel: String = "OFFLINE",
    val isOnline: Boolean = false
)

data class BoostCycleResult(
    val beforeRamPercent: Int,
    val afterRamPercent: Int,
    val deltaMb: Long,
    val timestampLabel: String
)

class SystemController(private val context: Context) {
    private val cameraManager by lazy {
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    }

    private var torchEnabled = false

    fun readTelemetry(): DeviceTelemetry {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)
        val ramPct = ((usedMb * 100L) / totalMb).toInt().coerceIn(0, 100)

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else 0
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalBytes = stat.totalBytes.coerceAtLeast(1L)
        val availBytes = stat.availableBytes.coerceAtLeast(0L)
        val usedBytes = (totalBytes - availBytes).coerceAtLeast(0L)
        val totalGb = totalBytes / (1024f * 1024f * 1024f)
        val usedGb = usedBytes / (1024f * 1024f * 1024f)
        val storagePct = ((usedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        val (netLabel, online) = when {
            caps == null -> "OFFLINE" to false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WI-FI" to true
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "MOBILE" to true
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "LAN" to true
            else -> "ONLINE" to true
        }

        return DeviceTelemetry(
            ramUsedMb = usedMb,
            ramTotalMb = totalMb,
            ramPercent = ramPct,
            batteryPercent = batteryPct,
            batteryTempC = tempC,
            isCharging = charging,
            storageUsedGb = usedGb,
            storageTotalGb = totalGb,
            storagePercent = storagePct,
            networkLabel = netLabel,
            isOnline = online
        )
    }

    fun runMemoryTrimCycle(): BoostCycleResult {
        val before = readTelemetry()
        System.gc()
        Runtime.getRuntime().gc()
        val after = readTelemetry()
        val deltaMb = (before.ramUsedMb - after.ramUsedMb).coerceAtLeast(0L)
        val now = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        return BoostCycleResult(
            beforeRamPercent = before.ramPercent,
            afterRamPercent = after.ramPercent,
            deltaMb = deltaMb,
            timestampLabel = now
        )
    }

    fun setTorch(enable: Boolean): Result<Boolean> {
        return try {
            val cm = cameraManager ?: return Result.failure(IllegalStateException("Camera service unavailable"))
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return Result.failure(IllegalStateException("No flashlight hardware detected"))
            cm.setTorchMode(cameraId, enable)
            torchEnabled = enable
            Result.success(enable)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun toggleTorch(): Result<Boolean> = setTorch(!torchEnabled)
    fun openSettings(action: String): Boolean = launchIntent(Intent(action))
    fun openCamera(): Boolean = launchIntent(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))

    fun openYouTube(): Boolean {
        val pkgIntent = context.packageManager.getLaunchIntentForPackage("com.google.android.youtube")
        return if (pkgIntent != null) launchIntent(pkgIntent)
        else launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com")))
    }

    fun openWhatsApp(messageDraft: String? = null): Boolean {
        if (!messageDraft.isNullOrBlank()) {
            val encoded = Uri.encode(messageDraft)
            val send = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=$encoded"))
            if (launchIntent(send)) return true
        }
        val pkgIntent = context.packageManager.getLaunchIntentForPackage("com.whatsapp")
        return if (pkgIntent != null) launchIntent(pkgIntent)
        else launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://web.whatsapp.com")))
    }

    fun openDialer(number: String): Boolean {
        val clean = number.filter { it.isDigit() || it == '+' }
        return launchIntent(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
    }

    fun openSmsDraft(number: String, message: String): Boolean {
        val clean = number.filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$clean")).apply {
            putExtra("sms_body", message)
        }
        return launchIntent(intent)
    }

    fun openBrowserSearch(query: String): Boolean {
        return launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")))
    }

    fun openClockAlarms(): Boolean = launchIntent(Intent(AlarmClock.ACTION_SHOW_ALARMS))

    fun setAlarm(hour: Int, minute: Int, label: String = "MOUSOMI AI"): Boolean {
        return launchIntent(
            Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            }
        )
    }

    fun openWifiSettings(): Boolean = openSettings(Settings.ACTION_WIFI_SETTINGS)
    fun openBluetoothSettings(): Boolean = openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
    fun openDisplaySettings(): Boolean = openSettings(Settings.ACTION_DISPLAY_SETTINGS)
    fun openBatterySettings(): Boolean = openSettings(Settings.ACTION_BATTERY_SAVER_SETTINGS)
    fun openSoundSettings(): Boolean = openSettings(Settings.ACTION_SOUND_SETTINGS)
    fun openSystemSettingsHome(): Boolean = openSettings(Settings.ACTION_SETTINGS)

    fun isDoNotDisturbActive(): Boolean {
        return try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
                ?: return false
            nm.currentInterruptionFilter != android.app.NotificationManager.INTERRUPTION_FILTER_ALL
        } catch (_: Exception) {
            false
        }
    }

    fun setDoNotDisturb(enable: Boolean): Boolean {
        return try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
                ?: return false
            if (!nm.isNotificationPolicyAccessGranted) return false
            nm.setInterruptionFilter(
                if (enable) android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY
                else android.app.NotificationManager.INTERRUPTION_FILTER_ALL
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    fun toggleDoNotDisturb(): Result<Boolean> {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
            ?: return Result.failure(IllegalStateException("Notification service unavailable"))
        if (!nm.isNotificationPolicyAccessGranted) {
            return Result.failure(SecurityException("Grant Do Not Disturb permission first"))
        }
        val next = !isDoNotDisturbActive()
        return if (setDoNotDisturb(next)) {
            Result.success(next)
        } else {
            Result.failure(IllegalStateException("Could not toggle Do Not Disturb"))
        }
    }

    fun getMediaVolumePercent(): Int {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager ?: return 50
            val max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val cur = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
            ((cur * 100f) / max).toInt().coerceIn(0, 100)
        } catch (_: Exception) {
            50
        }
    }

    fun adjustMediaVolume(deltaSteps: Int): Int {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager ?: return 50
            val max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val cur = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
            val next = (cur + deltaSteps).coerceIn(0, max)
            am.setStreamVolume(
                android.media.AudioManager.STREAM_MUSIC,
                next,
                android.media.AudioManager.FLAG_SHOW_UI
            )
            ((next * 100f) / max).toInt().coerceIn(0, 100)
        } catch (_: Exception) {
            getMediaVolumePercent()
        }
    }

    fun getRingerModeLabel(): String {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager ?: return "NORMAL"
            when (am.ringerMode) {
                android.media.AudioManager.RINGER_MODE_SILENT -> "SILENT"
                android.media.AudioManager.RINGER_MODE_VIBRATE -> "VIBRATE"
                else -> "RING"
            }
        } catch (_: Exception) {
            "RING"
        }
    }

    fun toggleRingerSilentOrNormal(): Result<String> {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
                ?: return Result.failure(IllegalStateException("Audio service unavailable"))
            val nextMode = when (am.ringerMode) {
                android.media.AudioManager.RINGER_MODE_NORMAL -> android.media.AudioManager.RINGER_MODE_VIBRATE
                android.media.AudioManager.RINGER_MODE_VIBRATE -> android.media.AudioManager.RINGER_MODE_NORMAL
                else -> android.media.AudioManager.RINGER_MODE_NORMAL
            }
            am.ringerMode = nextMode
            Result.success(getRingerModeLabel())
        } catch (e: SecurityException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getCurrentBrightnessPercent(): Int {
        return try {
            val raw = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            ((raw * 100f) / 255f).toInt().coerceIn(5, 100)
        } catch (_: Exception) {
            50
        }
    }

    fun setScreenBrightnessPercent(percent: Int): Boolean {
        return try {
            if (!Settings.System.canWrite(context)) return false
            val level = ((percent.coerceIn(5, 100) / 100f) * 255f).toInt().coerceIn(10, 255)
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, level)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun performAccessibilityAction(action: String): Boolean = when (action.uppercase()) {
        "HOME" -> MousomiAccessibilityService.performHome()
        "BACK" -> MousomiAccessibilityService.performBack()
        "RECENTS" -> MousomiAccessibilityService.performRecents()
        "NOTIFICATIONS" -> MousomiAccessibilityService.openNotifications()
        "QUICK_SETTINGS" -> MousomiAccessibilityService.openQuickSettings()
        "LOCK_SCREEN" -> MousomiAccessibilityService.lockScreen()
        "SCREENSHOT" -> MousomiAccessibilityService.takeScreenshot()
        else -> false
    }

    fun lockScreenNow(): Boolean = MousomiAccessibilityService.lockScreen()
    fun takeScreenshotNow(): Boolean = MousomiAccessibilityService.takeScreenshot()
    fun readScreenSummary(): String? = MousomiAccessibilityService.readScreenSummary()
    fun captureScreenTargets(): List<UiNodeTarget> = MousomiAccessibilityService.captureVisibleTargets()
    fun clickScreenText(query: String): Boolean = MousomiAccessibilityService.clickNodeByText(query)
    fun scrollScreen(direction: String): Boolean = MousomiAccessibilityService.scrollScreen(direction)

    fun openBrowserUrl(rawUrl: String): Boolean {
        val clean = rawUrl.trim()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) return false
        return launchIntent(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(clean)))
    }

    private fun launchIntent(intent: Intent): Boolean {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
