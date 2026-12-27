package com.example.core

import com.example.ui.theme.CoreVisualMode

data class SpecialistHandoff(
    val fromMode: CoreVisualMode,
    val toMode: CoreVisualMode,
    val taskLabelBn: String,
    val taskLabelEn: String,
    val announcementBn: String,
    val announcementEn: String
)

/**
 * Enforces strict single-responsibility domain ownership across the 5-agent forum:
 * - ITACHI: Security, scam/phishing/OTP audit, permission/privacy inspection, dry-run/loop safety, focus shield
 * - ULTRON: System automation routines, RAM/battery/thermal optimization, hardware settings, alarms, lock screen
 * - IRIS: Real-time Google Search, web research, weather, URL verification, photo/vision scan, screen reading & arrows
 * - MAYA: Calls/MAYA Dialer, WhatsApp/SMS, personal conversation, creator briefs/scripts, personal memory, social sharing
 * - VENOM: High-speed UI taps/scrolls/macros, opening apps, Home/Back/Recents/Like, consent-gated cache/junk cleanup
 */
object AgentSpecialistRouter {

    private data class DomainRule(
        val owner: CoreVisualMode,
        val taskLabelBn: String,
        val taskLabelEn: String,
        val strongPhrases: List<String>,
        val regexPatterns: List<Regex> = emptyList()
    )

    private val RULES: List<DomainRule> = listOf(
        // ITACHI — Security, Scam Audit, Privacy, Focus Shield
        DomainRule(
            owner = CoreVisualMode.ITACHI,
            taskLabelBn = "সিকিউরিটি ও স্ক্যাম অডিট",
            taskLabelEn = "Security & scam audit",
            strongPhrases = listOf(
                "scam", "phishing", "fraud", "malware", "hack", "virus", "suspicious link",
                "fake link", "clone site", "otp trap", "security audit", "forensic",
                "permission check", "privacy check", "focus mode", "focus shield", "pomodoro",
                "স্ক্যাম", "ফিশিং", "প্রতারণা", "হ্যাক", "ভাইরাস", "সন্দেহজনক", "ফেক লিংক",
                "সিকিউরিটি", "নিরাপত্তা", "অডিট", "পারমিশন চেক", "ফোকাস মোড", "প্রাইভেসি"
            )
        ),
        // VENOM — Junk/Cache Cleanup, UI Taps/Scrolls/Macros, App Launching
        DomainRule(
            owner = CoreVisualMode.VENOM,
            taskLabelBn = "ক্যাশ ক্লিনআপ ও UI অ্যাকশন",
            taskLabelEn = "Cache cleanup & UI automation",
            strongPhrases = listOf(
                "clean cache", "clear cache", "junk", "temp file", "storage clean", "clean phone",
                "cleanup", "scroll down", "scroll up", "swipe", "tap ", "click ", "run macro",
                "press back", "go home", "recents", "like this post", "like post", "open camera",
                "open youtube", "open instagram", "open facebook", "open chrome", "open whatsapp",
                "ক্যাশ", "জাংক", "ক্লিনআপ", "ক্লিন কর", "পরিষ্কার কর", "স্টোরেজ খালি",
                "স্ক্রল", "স্লাইড", "স্লোইপ", "ট্যাপ কর", "ক্লিক কর", "ম্যাক্রো", "লাইক দাও",
                "ক্যামেরা খোল", "ইউটিউব খোল", "ইনস্টাগ্রাম খোল", "ফেসবুক খোল", "হোয়াটসঅ্যাপ খোল",
                "হোয়াটসঅ্যাপ খোল", "হোমে যাও", "ব্যাক কর", "ডিলিট কর"
            )
        ),
        // IRIS — Google Search, Research, Weather, Vision Scan, Screen Guide Arrows
        DomainRule(
            owner = CoreVisualMode.IRIS,
            taskLabelBn = "গুগল সার্চ, রিসার্চ ও ভিশন গাইড",
            taskLabelEn = "Google Search, research & visual guide",
            strongPhrases = listOf(
                "google search", "search for", "search on google", "deep research", "research ",
                "latest news", "weather", "temperature", "forecast", "price of", "specs of",
                "compare ", "analyze image", "scan image", "read screen", "robotic arrow",
                "screen guide", "show me on screen", "verify link", "verify url", "official site",
                "গুগলে সার্চ", "গুগল সার্চ", "সার্চ করে", "রিসার্চ", "তথ্য খুঁজে", "খবর বল",
                "আবহাওয়া", "আবহাওয়া", "তাপমাত্রা", "বৃষ্টি", "দাম কত", "তুলনা কর",
                "ছবি বিশ্লেষণ", "ছবি দেখ", "স্ক্রিন রিড", "স্ক্রিন পড়", "স্ক্রিন পড়",
                "অ্যারো দেখ", "বুঝিয়ে দাও", "বুঝিয়ে দাও", "ওয়েবসাইট যাচাই", "ওয়েবসাইট যাচাই"
            )
        ),
        // ULTRON — System Optimization, Routines, Settings, Alarm, Battery/RAM/Thermal
        DomainRule(
            owner = CoreVisualMode.ULTRON,
            taskLabelBn = "সিস্টেম অপটিমাইজেশন ও সেটিংস",
            taskLabelEn = "System optimization & settings",
            strongPhrases = listOf(
                "gaming overdrive", "night shield", "power governor", "creator studio prep",
                "ram boost", "free ram", "optimize phone", "battery temp", "thermal",
                "overheat", "battery saver", "turn on torch", "turn off torch", "flashlight",
                "lock screen", "take screenshot", "wifi settings", "bluetooth settings",
                "display settings", "sound settings", "do not disturb", "dnd", "set alarm",
                "alarm for", "wake me at", "routine",
                "ব্যাটারি", "র‍্যাম", "র্যাম", "ফোন গরম", "ওভারহিট", "অপটিমাইজ", "বুস্ট কর",
                "গেমিং মোড", "নাইট শিল্ড", "ফ্ল্যাশলাইট", "টর্চ", "লক স্ক্রিন", "স্ক্রিন লক",
                "স্ক্রিনশট", "ওয়াইফাই", "ওয়াইফাই", "ব্লুটুথ", "অ্যালার্ম", "এলার্ম",
                "রুটিন", "ব্রাইটনেস", "ডিসপ্লে সেটিং", "সাউন্ড সেটিং"
            )
        ),
        // MAYA — Calls/Dialer, WhatsApp/SMS Drafting, Creator Content, Personal Memory
        DomainRule(
            owner = CoreVisualMode.MAYA,
            taskLabelBn = "কল, মেসেজ, ক্রিয়েটর ব্রিফ ও মেমোরি",
            taskLabelEn = "Calls, messaging, creator brief & memory",
            strongPhrases = listOf(
                "call ", "dial ", "phone call", "maya dialer", "incoming call",
                "send whatsapp", "whatsapp message", "reply on whatsapp", "summarize whatsapp",
                "send sms", "text message", "draft message", "youtube script", "video script",
                "caption", "thumbnail idea", "daily brief", "remember that", "save memory",
                "what did i save", "my memory", "upload to instagram", "post on facebook",
                "upload to youtube",
                "কল কর", "ফোন কর", "ডায়াল", "ডায়াল", "কলার", "মেসেজ পাঠাও", "হোয়াটসঅ্যাপ মেসেজ",
                "হোয়াটসঅ্যাপ মেসেজ", "রিপ্লাই দাও", "এসএমএস", "স্ক্রিপ্ট লেখ", "ক্যাপশন লেখ",
                "ডেইলি ব্রিফ", "মনে রাখ", "মেমোরিতে সেভ", "পোস্ট কর", "আপলোড কর"
            ),
            regexPatterns = listOf(
                Regex("""\bcall\s+\+?[0-9a-zA-Z]{2,}""", RegexOption.IGNORE_CASE)
            )
        )
    )

    fun domainDutyBn(mode: CoreVisualMode): String = when (mode) {
        CoreVisualMode.ITACHI -> "সিকিউরিটি, স্ক্যাম/ফিশিং অডিট, প্রাইভেসি ও ফোকাস শিল্ড"
        CoreVisualMode.ULTRON -> "সিস্টেম রুটিন, RAM/ব্যাটারি অপটিমাইজেশন, সেটিংস ও অ্যালার্ম"
        CoreVisualMode.IRIS -> "গুগল সার্চ, ডিপ রিসার্চ, আবহাওয়া, ছবি বিশ্লেষণ ও স্ক্রিন গাইড"
        CoreVisualMode.MAYA -> "কল/ডায়ালার, WhatsApp/SMS, ক্রিয়েটর ব্রিফ ও পার্সোনাল মেমোরি"
        CoreVisualMode.VENOM -> "UI ট্যাপ/স্ক্রল, অ্যাপ খোলা, ম্যাক্রো ও সেফ ক্যাশ ক্লিনআপ"
    }

    fun evaluateTaskOwner(currentMode: CoreVisualMode, rawInput: String): SpecialistHandoff? {
        val text = rawInput.trim()
        val lower = text.lowercase()
        if (text.length < 3) return null

        // Do not override explicit manual agent-switch calls like "Itachi", "Maya online", etc.
        val words = lower.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size <= 3 && CoreVisualMode.detectFromTranscript(text) != null) {
            return null
        }

        // If the user explicitly names the current mode AND asks casually, keep it here unless strongly mismatched.
        val scores = mutableMapOf<CoreVisualMode, Int>()
        val bestRuleByMode = mutableMapOf<CoreVisualMode, DomainRule>()

        for (rule in RULES) {
            var hits = 0
            for (phrase in rule.strongPhrases) {
                if (phrase in lower) hits += if (phrase.contains(' ')) 3 else 2
            }
            for (rx in rule.regexPatterns) {
                if (rx.containsMatchIn(lower)) hits += 3
            }
            if (hits > 0) {
                scores[rule.owner] = (scores[rule.owner] ?: 0) + hits
                if (!bestRuleByMode.containsKey(rule.owner)) bestRuleByMode[rule.owner] = rule
            }
        }

        if (scores.isEmpty()) return null

        val currentScore = scores[currentMode] ?: 0
        val topEntry = scores.maxByOrNull { it.value } ?: return null
        val targetMode = topEntry.key
        val targetScore = topEntry.value

        // Only auto-handoff when a DIFFERENT specialist clearly owns this task.
        if (targetMode == currentMode) return null
        if (currentScore >= targetScore) return null
        if (targetScore < 2) return null

        val rule = bestRuleByMode[targetMode] ?: return null
        return buildHandoff(
            fromMode = currentMode,
            toMode = targetMode,
            taskLabelBn = rule.taskLabelBn,
            taskLabelEn = rule.taskLabelEn
        )
    }

    fun buildHandoff(
        fromMode: CoreVisualMode,
        toMode: CoreVisualMode,
        taskLabelBn: String = domainDutyBn(toMode),
        taskLabelEn: String = toMode.roleTitle
    ): SpecialistHandoff {
        val fromName = fromMode.displayName
        val toName = toMode.displayName

        val announcementBn = when (fromMode) {
            CoreVisualMode.ITACHI -> "স্যার, $taskLabelBn আমার ডিপার্টমেন্ট নয়—এই কাজটা $toName করবে। আমি এখনই $toName-কে সুইচ করে দিচ্ছি।"
            CoreVisualMode.ULTRON -> "স্যার, $taskLabelBn প্রোটোকল $toName-এর দায়িত্ব। আমি সাথে সাথে $toName-এ হ্যান্ডঅফ করছি।"
            CoreVisualMode.IRIS -> "স্যার, $taskLabelBn আমি করি না—এই কাজটা $toName করবে। এখনই $toName-কে চালু করে দিচ্ছি।"
            CoreVisualMode.MAYA -> "স্যার, $taskLabelBn আমার কাজ নয়—এই কাজটা $toName ভালো করবে। আমি এখনি $toName-কে ডেকে দিচ্ছি!"
            CoreVisualMode.VENOM -> "$taskLabelBn আমাদের কাজ নয়—এটা $toName করবে। আমরা এখনই $toName-কে পাঠাচ্ছি!"
        }

        val announcementEn = "$fromName here — $taskLabelEn belongs to $toName, not my specialty. Switching to $toName now!"

        return SpecialistHandoff(
            fromMode = fromMode,
            toMode = toMode,
            taskLabelBn = taskLabelBn,
            taskLabelEn = taskLabelEn,
            announcementBn = announcementBn,
            announcementEn = announcementEn
        )
    }
}
