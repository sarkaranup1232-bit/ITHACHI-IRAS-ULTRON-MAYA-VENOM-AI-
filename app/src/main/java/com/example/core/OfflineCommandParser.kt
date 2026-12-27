package com.example.core

import java.util.Locale

sealed interface OfflineCommandIntent {
    data class OpenApp(val query: String) : OfflineCommandIntent
    data class SetTorch(val enable: Boolean) : OfflineCommandIntent
    data class SetAlarm(val hour: Int, val minute: Int, val label: String) : OfflineCommandIntent
    data class DialNumber(val target: String) : OfflineCommandIntent
    data class SendSms(val target: String, val message: String) : OfflineCommandIntent
    data class SetDnd(val enable: Boolean) : OfflineCommandIntent
    data object ReadDeviceStatus : OfflineCommandIntent
    data object ReadInstalledAppsSummary : OfflineCommandIntent
    data object TriggerMorningBriefing : OfflineCommandIntent
    data object OpenCamera : OfflineCommandIntent
    data object OpenDiagnostics : OfflineCommandIntent
    data object RunMemoryBoost : OfflineCommandIntent
    data object PerformLockScreen : OfflineCommandIntent
    data object OpenWifiSettings : OfflineCommandIntent
    data object OpenBluetoothSettings : OfflineCommandIntent
    data object OpenSoundSettings : OfflineCommandIntent
    data object OpenDisplaySettings : OfflineCommandIntent
    data class AdjustVolume(val deltaSteps: Int) : OfflineCommandIntent
    data object TakeScreenshot : OfflineCommandIntent
}

/**
 * Deterministic local command parser so core phone controls, app launching,
 * status checks, alarms, calls, and SMS work cleanly even offline.
 */
object OfflineCommandParser {

    private val OPEN_APP_REGEX = Regex(
        "^(?:open|launch|start|run)\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val OPEN_APP_BN_REGEX = Regex(
        "^(.+?)\\s+(?:খোলো|খুলুন|চালু করো|ওপেন করো)$"
    )
    private val ALARM_REGEX = Regex(
        "(?:set\\s+alarm|alarm|অ্যালার্ম).*?(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?",
        RegexOption.IGNORE_CASE
    )
    private val DIAL_REGEX = Regex(
        "^(?:call|dial|কল করো|ফোন করো)\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val SMS_REGEX = Regex(
        "^(?:sms|text|message|মেসেজ)\\s+(?:to\\s+)?([^:]+?)(?:\\s*[:\\-]\\s*|\\s+saying\\s+)(.+)$",
        RegexOption.IGNORE_CASE
    )

    fun parse(rawInput: String): OfflineCommandIntent? {
        val text = rawInput.trim()
        if (text.isEmpty()) return null
        val lower = text.lowercase(Locale.ROOT)

        when {
            lower in setOf("flashlight on", "torch on", "turn on flashlight", "turn on torch", "টর্চ অন", "লাইট জ্বালাও") ->
                return OfflineCommandIntent.SetTorch(true)

            lower in setOf("flashlight off", "torch off", "turn off flashlight", "turn off torch", "টর্চ অফ", "লাইট বন্ধ") ->
                return OfflineCommandIntent.SetTorch(false)

            lower.contains("dnd on") || lower.contains("do not disturb on") || lower.contains("silent mode on") ->
                return OfflineCommandIntent.SetDnd(true)

            lower.contains("dnd off") || lower.contains("do not disturb off") ->
                return OfflineCommandIntent.SetDnd(false)

            lower.contains("wifi settings") || lower == "open wifi" || lower == "wifi" || lower.contains("ওয়াইফাই সেটিং") ->
                return OfflineCommandIntent.OpenWifiSettings

            lower.contains("bluetooth settings") || lower == "open bluetooth" || lower == "bluetooth" || lower.contains("ব্লুটুথ সেটিং") ->
                return OfflineCommandIntent.OpenBluetoothSettings

            lower.contains("sound settings") || lower.contains("volume settings") || lower.contains("সাউন্ড সেটিং") ->
                return OfflineCommandIntent.OpenSoundSettings

            lower.contains("display settings") || lower.contains("brightness settings") || lower.contains("ডিসপ্লে সেটিং") ->
                return OfflineCommandIntent.OpenDisplaySettings

            lower in setOf("volume up", "increase volume", "সাউন্ড বাড়াও", "ভলিউম বাড়াও") ->
                return OfflineCommandIntent.AdjustVolume(2)

            lower in setOf("volume down", "decrease volume", "সাউন্ড কমাও", "ভলিউম কমাও") ->
                return OfflineCommandIntent.AdjustVolume(-2)

            lower == "screenshot" || lower == "take screenshot" || lower == "স্ক্রিনশট" ->
                return OfflineCommandIntent.TakeScreenshot

            lower == "open camera" || lower == "camera" || lower == "ক্যামেরা" ->
                return OfflineCommandIntent.OpenCamera

            lower.contains("installed app") || lower.contains("how many apps") || lower.contains("top apps") ||
                lower.contains("most used app") || lower.contains("most used") || lower.contains("app usage") ||
                lower.contains("screen time") || lower.contains("app info") ||
                lower.contains("অ্যাপ কয়টা") || lower.contains("বেশি ব্যবহার") || lower.contains("কোন অ্যাপ") ||
                lower.contains("অ্যাপ ইনফো") ->
                return OfflineCommandIntent.ReadInstalledAppsSummary

            lower.contains("battery") || lower.contains("ram status") || lower.contains("device status") ||
                lower.contains("storage") || lower.contains("phone info") || lower.contains("ব্যাটারি") ||
                lower.contains("ফোন ইনফো") ->
                return OfflineCommandIntent.ReadDeviceStatus

            lower.contains("morning briefing") || lower.contains("daily briefing") || lower.contains("সকালের ব্রিফিং") ->
                return OfflineCommandIntent.TriggerMorningBriefing

            lower.contains("diagnostic") || lower.contains("bug hunter") || lower.contains("error log") ->
                return OfflineCommandIntent.OpenDiagnostics

            lower == "boost" || lower == "boost ram" || lower == "clean ram" ->
                return OfflineCommandIntent.RunMemoryBoost

            lower == "lock screen" || lower == "lock phone" || lower == "স্ক্রিন লক" ->
                return OfflineCommandIntent.PerformLockScreen
        }

        ALARM_REGEX.find(text)?.let { m ->
            var hour = m.groupValues[1].toIntOrNull() ?: 7
            val minute = m.groupValues[2].toIntOrNull() ?: 0
            val amPm = m.groupValues[3].lowercase(Locale.ROOT)
            if (amPm == "pm" && hour in 1..11) hour += 12
            if (amPm == "am" && hour == 12) hour = 0
            if (hour in 0..23 && minute in 0..59) {
                return OfflineCommandIntent.SetAlarm(hour, minute, "MOUSOMI AI")
            }
        }

        SMS_REGEX.find(text)?.let { m ->
            val target = m.groupValues[1].trim()
            val msg = m.groupValues[2].trim()
            if (target.isNotBlank() && msg.isNotBlank()) {
                return OfflineCommandIntent.SendSms(target, msg)
            }
        }

        DIAL_REGEX.find(text)?.let { m ->
            val target = m.groupValues[1].trim()
            if (target.isNotBlank()) return OfflineCommandIntent.DialNumber(target)
        }

        OPEN_APP_REGEX.find(text)?.let { m ->
            val target = m.groupValues[1].trim()
            if (target.isNotBlank()) return OfflineCommandIntent.OpenApp(target)
        }

        OPEN_APP_BN_REGEX.find(text)?.let { m ->
            val target = m.groupValues[1].trim()
            if (target.isNotBlank()) return OfflineCommandIntent.OpenApp(target)
        }

        return null
    }
}
