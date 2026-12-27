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
                explanation = "বাংলা, হিন্দি ও ইংরেজি ভয়েস কমান্ড এবং যেকোনো এজেন্টকে ডাকার জন্য প্রয়োজন।",
                isGranted = micGranted,
                runtimePermission = Manifest.permission.RECORD_AUDIO
            ),
            PermissionStatusItem(
                id = "notifications",
                title = "Notifications (Live Guard)",
                explanation = "স্ট্যাটাস বারে Live Guard ও অডিও কন্ট্রোল চালু রাখার জন্য প্রয়োজন।",
                isGranted = notifGranted,
                runtimePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Manifest.permission.POST_NOTIFICATIONS
                } else null
            ),
            PermissionStatusItem(
                id = "accessibility",
                title = "Accessibility (Full Screen Control)",
                explanation = "Home, Back, Recents, Scroll, Tap, Screenshot ও Screen Lock করার জন্য আবশ্যক।",
                isGranted = accessibilityEnabled,
                requiresSpecialSettings = true
            ),
            PermissionStatusItem(
                id = "overlay",
                title = "Floating Gemini Overlay",
                explanation = "যেকোনো অ্যাপ স্ক্রল করার সময় ফ্লোটিং নিয়ন অর্‌ব ও ভয়েস বার ভাসিয়ে রাখতে অনুমতি দিন।",
                isGranted = overlayGranted,
                requiresSpecialSettings = true
            ),
            PermissionStatusItem(
                id = "notif_listener",
                title = "Notification Access (WhatsApp / Alerts)",
                explanation = "MAYA-কে WhatsApp ও গুরুত্বপূর্ণ অ্যালার্ট পড়ে শোনাতে সাহায্য করে।",
                isGranted = notifAccess,
                requiresSpecialSettings = true
            ),
            PermissionStatusItem(
                id = "write_settings",
                title = "Modify System Settings (Brightness / Audio)",
                explanation = "ভয়েস কমান্ডে ডিসপ্লে ব্রাইটনেস ও সিস্টেম সেটিংস নিয়ন্ত্রণের অনুমতি।",
                isGranted = writeSettingsGranted,
                requiresSpecialSettings = true
            ),
            PermissionStatusItem(
                id = "dnd_policy",
                title = "Do Not Disturb Control (Focus Shield)",
                explanation = "ITACHI Focus Shield চালু হলে ফোন স্বয়ংক্রিয়ভাবে Silent/DND করার অনুমতি।",
                isGranted = dndGranted,
                requiresSpecialSettings = true
            ),
            PermissionStatusItem(
                id = "assistant_role",
                title = "Default Digital Assistant",
                explanation = "নেভিগেশন বার ধরে রাখলে অ্যাপ না খুলেই হোম পেজে লিকুইড গ্লাস অরবিট ভাসাতে MOUSOMI AI একবার সিলেক্ট করুন।",
                isGranted = assistantRoleHeld,
                requiresSpecialSettings = true
            ),
            PermissionStatusItem(
                id = "battery",
                title = "Battery Optimization Exemption",
                explanation = "ব্যাকগ্রাউন্ড ভয়েস ও ফ্লোটিং অর্‌ব যেন সিস্টেম বন্ধ না করে তার জন্য অত্যাবশ্যক।",
                isGranted = batteryUnrestricted,
                requiresSpecialSettings = true
            ),
            PermissionStatusItem(
                id = "bluetooth",
                title = "Bluetooth & Audio Devices",
                explanation = "হেডসেট, ইয়ারবাড ও ব্লুটুথ অডিও কানেকশন শনাক্ত করার জন্য।",
                isGranted = btGranted,
                runtimePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Manifest.permission.BLUETOOTH_CONNECT
                } else null
            ),
            PermissionStatusItem(
                id = "location",
                title = "Location (Live Weather)",
                explanation = "আপনার শহরের লাইভ তাপমাত্রা ও আবহাওয়া দেখানোর জন্য প্রয়োজন।",
                isGranted = locationGranted,
                runtimePermission = Manifest.permission.ACCESS_COARSE_LOCATION
            ),
            PermissionStatusItem(
                id = "camera",
                title = "Camera & Flashlight Torch",
                explanation = "IRIS ভিশন স্ক্যান এবং ফ্ল্যাশলাইট টর্চ অন/অফ করার জন্য।",
                isGranted = cameraGranted,
                runtimePermission = Manifest.permission.CAMERA
            ),
            PermissionStatusItem(
                id = "contacts",
                title = "Contacts Lookup",
                explanation = "ভয়েসে নাম বললে কল করার আগে কনট্যাক্ট খুঁজে বের করার জন্য।",
                isGranted = contactsGranted,
                runtimePermission = Manifest.permission.READ_CONTACTS
            ),
            PermissionStatusItem(
                id = "call_phone",
                title = "Phone Call (Approval Gated)",
                explanation = "আপনার অনুমতির পর সরাসরি কল ডায়াল করার জন্য।",
                isGranted = callGranted,
                runtimePermission = Manifest.permission.CALL_PHONE
            ),
            PermissionStatusItem(
                id = "screen_capture",
                title = "Screen Capture Session (IRIS)",
                explanation = "IRIS-এর মাধ্যমে লাইভ স্ক্রিন বিশ্লেষণ সেশন চালানোর অনুমতি।",
                isGranted = screenShareActive,
                requiresSpecialSettings = true
            ),
            PermissionStatusItem(
                id = "guard_service",
                title = "Foreground Live Guard",
                explanation = "নোটিফিকেশন ট্রে থেকে কুইক-অ্যাক্সেস গার্ড সার্ভিস সক্রিয় রাখে।",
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

    fun isDefaultDialer(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_DIALER) == true
        } else {
            false
        }
    }

    fun createDialerRoleIntent(): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_DIALER) && !rm.isRoleHeld(RoleManager.ROLE_DIALER)) {
                rm.createRequestRoleIntent(RoleManager.ROLE_DIALER)
            } else null
        } else null
    }

    fun isDefaultCallScreener(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
        } else {
            false
        }
    }

    fun createCallScreeningRoleIntent(): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) && !rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
            } else null
        } else null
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
