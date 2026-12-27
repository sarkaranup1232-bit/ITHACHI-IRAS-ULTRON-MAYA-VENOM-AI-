package com.example.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CapturedNotification(
    val id: String,
    val packageName: String,
    val appLabel: String,
    val sender: String,
    val text: String,
    val timeLabel: String,
    val isWhatsApp: Boolean
)

class MousomiNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val item = sbn ?: return
        val pkg = item.packageName ?: return
        if (pkg == packageName) return
        val extras = item.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isEmpty() && body.isEmpty()) return

        val isWa = pkg.contains("whatsapp", ignoreCase = true)
        val appLabel = when {
            isWa -> "WhatsApp"
            pkg.contains("instagram", ignoreCase = true) -> "Instagram"
            pkg.contains("telegram", ignoreCase = true) -> "Telegram"
            pkg.contains("messaging", ignoreCase = true) || pkg.contains("mms", ignoreCase = true) -> "Messages"
            pkg.contains("youtube", ignoreCase = true) -> "YouTube"
            else -> pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }

        val captured = CapturedNotification(
            id = "${item.key}_${item.postTime}",
            packageName = pkg,
            appLabel = appLabel,
            sender = title.ifEmpty { appLabel },
            text = body,
            timeLabel = SimpleDateFormat("HH:mm", Locale.US).format(Date(item.postTime)),
            isWhatsApp = isWa
        )
        _notifications.value = (listOf(captured) + _notifications.value)
            .distinctBy { it.sender + it.text }
            .take(25)
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _notifications = MutableStateFlow<List<CapturedNotification>>(emptyList())
        val notifications: StateFlow<List<CapturedNotification>> = _notifications.asStateFlow()

        fun clearAll() {
            _notifications.value = emptyList()
        }
    }
}
