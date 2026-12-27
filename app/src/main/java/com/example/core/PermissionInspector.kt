package com.example.core

import android.Manifest
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.service.MousomiAccessibilityService

data class PermissionStatusItem(
    val id: String,
    val title: String,
    val explanation: String,
    val isGranted: Boolean,
    val runtimePermission: String? = null,
    val requiresSpecialSettings: Boolean = false
)

class PermissionInspector(private val context: Context) {

    fun inspectAll(guardServiceActive: Boolean, screenShareActive: Boolean): List<PermissionStatusItem> {
        val micGranted = isGranted(Manifest.permission.RECORD_AUDIO)
        val locationGranted = isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)
        val cameraGranted = isGranted(Manifest.permission.CAMERA)
        val contactsGranted = isGranted(Manifest.permission.READ_CONTACTS)
        val callGranted = isGranted(Manifest.permission.CALL_PHONE)
        val btGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            isGranted(Manifest.permission.BLUETOOTH_CONNECT)
        } else true
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isGranted(Manifest.permission.POST_NOTIFICATIONS)
        } else true
        val notifAccess = isNotificationListenerEnabled()
        val accessibilityEnabled = isAccessibilityEnabled()
        val overlayGranted = canDrawOverlays()
        val writeSettingsGranted = canWriteSystemSettings()
        val dndGranted = isDndPolicyGranted()
        val assistantRoleHeld = isDefaultAssistant()
        val batteryUnrestricted = isIgnoringBatteryOptimizations()

        return listOf(
            PermissionStatusItem(
                id = "mic",
                title = "Microphone (Live Voice)",
                explanation = "Required for multilingual voice commands (English, Bengali, Hindi) and waking any agent.",
                isGranted = micGranted,
                runtimePermission = Manifest.permission.RECORD_AUDIO
            ),
            PermissionStatusItem(
                id = "notifications",
                title = "Notifications (Live Guard)",
                explanation = "Keeps Live Guard and quick audio controls active in the notification bar.",
                isGranted = notifGranted,
                runtimePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Manifest.permission.POST_NOTIFICATIONS
                } else null
            ),
            PermissionStatusItem(
                id = "accessibility",
                title = "Accessibility (Full Screen Control)",
                explanation = "Required for Home, Back, Recents, Scroll, Tap, Screenshot, and Screen Lock actions.",
                isGranted = accessibilityEnabled,
                requiresSpecialSettings = true
            ),
            PermissionStatusItem(
                id = "overlay",
                title = "Floating Gemini Overlay",
                explanation = "Allows the floating neon orb and voice bar to hover cleanly over other apps.",
                isGranted = overlayGranted,
                requiresSpecialSettings = true
            ),
            PermissionStatusItem(
                id = "notif_listener",
                title = "Notification Access (WhatsApp / Alerts)",
                explanation = "Lets MAYA summarize important WhatsApp and system alerts on demand.",
                isGranted = notifAccess,
                requiresSpecialSettings = true
            ),
            PermissionStatusItem(
                id = "write_settings",
                title = "Modify System Settings (Brightness / Audio)",
                explanation = "Allows voice and tile commands to adjust display brightness and system settings.",
                isGranted = writeSettingsGranted,
                requiresSpecialSettings = true
            ),
            PermissionStatusItem(
                id = "dnd_policy",
                title = "Do Not Disturb Control (Focus Shield)",
                explanation = "Allows ITACHI Focus Shield to toggle Do Not Disturb and Silent mode automatically.",
                isGranted = dndGranted,
                requiresSpecialSettings = true
            ),
            PermissionStatusItem(
                id = "assistant_role",
                title = "Default Digital Assistant",
                explanation = "Select MOUSOMI AI to summon the Liquid Glass Orbit from any screen via navigation hold.",
                isGranted = assistantRoleHeld,
                requiresSpecialSettings = true
            ),
            PermissionStatusItem(
                id = "battery",
                title = "Battery Optimization Exemption",
                explanation = "Prevents Android from putting background voice wake and Live Guard to sleep.",
                isGranted = batteryUnrestricted,
                requiresSpecialSettings = true
            ),
            PermissionStatusItem(
                id = "bluetooth",
                title = "Bluetooth & Audio Devices",
                explanation = "Detects headset, earbuds, and Bluetooth audio routing for crystal-clear voice.",
                isGranted = btGranted,
                runtimePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Manifest.permission.BLUETOOTH_CONNECT
                } else null
            ),
            PermissionStatusItem(
                id = "location",
                title = "Location (Live Weather)",
                explanation = "Used to fetch accurate live weather and temperature for your city.",
                isGranted = locationGranted,
                runtimePermission = Manifest.permission.ACCESS_COARSE_LOCATION
            ),
            PermissionStatusItem(
                id = "camera",
                title = "Camera & Flashlight Torch",
                explanation = "Used for IRIS visual scanner and quick flashlight torch toggle.",
                isGranted = cameraGranted,
                runtimePermission = Manifest.permission.CAMERA
            ),
            PermissionStatusItem(
                id = "contacts",
                title = "Contacts Lookup",
                explanation = "Matches contact names safely before confirming calls or messages.",
                isGranted = contactsGranted,
                runtimePermission = Manifest.permission.READ_CONTACTS
            ),
            PermissionStatusItem(
                id = "call_phone",
                title = "Phone Call (Approval Gated)",
                explanation = "Places calls only after your explicit approval confirmation.",
                isGranted = callGranted,
                runtimePermission = Manifest.permission.CALL_PHONE
            ),
            PermissionStatusItem(
                id = "screen_capture",
                title = "Screen Capture Session (IRIS)",
                explanation = "Allows IRIS to analyze live screen captures with step-by-step targets.",
                isGranted = screenShareActive,
                requiresSpecialSettings = true
            ),
            PermissionStatusItem(
                id = "guard_service",
                title = "Foreground Live Guard",
                explanation = "Keeps the Live Guard service and quick-access trigger active in the system tray.",
                isGranted = guardServiceActive,
                requiresSpecialSettings = true
            )
        )
    }

    fun isNotificationListenerEnabled(): Boolean {
        return try {
            NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName)
        } catch (_: Exception) {
            false
        }
    }

    fun isAccessibilityEnabled(): Boolean {
        if (MousomiAccessibilityService.isRunning.value) return true
        return try {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            enabled.contains(context.packageName, ignoreCase = true)
        } catch (_: Exception) {
            false
        }
    }

    fun canWriteSystemSettings(): Boolean {
        return try {
            Settings.System.canWrite(context)
        } catch (_: Exception) {
            false
        }
    }

    fun isDndPolicyGranted(): Boolean {
        return try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.isNotificationPolicyAccessGranted == true
        } catch (_: Exception) {
            false
        }
    }

    fun isIgnoringBatteryOptimizations(): Boolean {
        return try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        } catch (_: Exception) {
            false
        }
    }

    fun openNotificationListenerSettings() {
        launchSafe(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    fun openAccessibilitySettings() {
        launchSafe(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    fun openWriteSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
        if (!launchSafe(intent)) {
            openAppDetailsSettings()
        }
    }

    fun openDndPolicySettings() {
        if (!launchSafe(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))) {
            openAppDetailsSettings()
        }
    }

    fun openBatteryOptimizationSettings() {
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        if (!launchSafe(direct)) {
            launchSafe(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun isDefaultAssistant(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            rm?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
        } else {
            false
        }
    }

    fun createAssistantRoleIntent(): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT) && !rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                rm.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
            } else {
                null
            }
        } else {
            null
        }
    }

    fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        if (!launchSafe(intent)) {
            openAppDetailsSettings()
        }
    }

    fun openAssistantSettings() {
        if (!launchSafe(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))) {
            launchSafe(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        }
    }

    fun openAppDetailsSettings() {
        launchSafe(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        )
    }

    private fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun launchSafe(intent: Intent): Boolean {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
