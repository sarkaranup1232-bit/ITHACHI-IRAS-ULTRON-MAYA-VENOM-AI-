package com.example.core

import com.example.ui.theme.CoreVisualMode

data class AgentDutySpec(
    val mode: CoreVisualMode,
    val titleBn: String,
    val titleEn: String,
    val summaryBn: String,
    val summaryEn: String,
    val powerTools: List<String>,
    val memoryFocus: String
)

object AgentCapabilities {
    val specs: Map<CoreVisualMode, AgentDutySpec> = mapOf(
        CoreVisualMode.ITACHI to AgentDutySpec(
            mode = CoreVisualMode.ITACHI,
            titleBn = "সিকিউরিটি গার্ডিয়ান ও ফরেনসিক অডিট",
            titleEn = "Security Guardian & Forensic Audit",
            summaryBn = "স্ক্যাম/ফিশিং লিংক ধরা, পারমিশন ঝুঁকি যাচাই, ডিলিট ড্রাই-রান চেক এবং অসীম লুপ থামানো।",
            summaryEn = "Scam & phishing URL detection, permission risk audit, dry-run delete veto, and loop guard.",
            powerTools = listOf("Scam & Link Scan", "Permission Auditor", "Focus Shield", "Dry-Run Guard"),
            memoryFocus = "Security rules, blocked threats, audit logs"
        ),
        CoreVisualMode.ULTRON to AgentDutySpec(
            mode = CoreVisualMode.ULTRON,
            titleBn = "মাস্টার অটোমেশন ও রুটিন কমান্ডার",
            titleEn = "Master Automation & Routine Router",
            summaryBn = "জটিল কাজ ভাগ করে দেওয়া, মাল্টি-স্টেপ রুটিন চালানো, ব্যাটারি ও থার্মাল গভর্নর এবং টাস্ক কিউ নিয়ন্ত্রণ।",
            summaryEn = "Multi-agent routing, chained device routines, thermal/battery governor, and priority queue.",
            powerTools = listOf("Multi-Step Routines", "Thermal Governor", "Priority Queue", "Consent Gate"),
            memoryFocus = "Routines, device preferences, schedules"
        ),
        CoreVisualMode.IRIS to AgentDutySpec(
            mode = CoreVisualMode.IRIS,
            titleBn = "লাইভ গুগল সার্চ, ছবি ও রোবটিক স্ক্রিন গাইড",
            titleEn = "Live Google Search, Vision & Robotic Guide",
            summaryBn = "ছবিসহ গুগল সার্চ কার্ড, স্ক্রিন ও ছবি বিশ্লেষণ এবং স্ক্রিনের ওপর রোবটিক অ্যারো ও রিং দিয়ে পথ দেখানো।",
            summaryEn = "Image-rich Google Search cards, screenshot vision diagnosis, and floating robotic arrow/ring guide.",
            powerTools = listOf("Robotic Arrow Guide", "Visual Google Cards", "Image Annotation", "Domain Check"),
            memoryFocus = "Research briefs, verified facts, screen guides"
        ),
        CoreVisualMode.MAYA to AgentDutySpec(
            mode = CoreVisualMode.MAYA,
            titleBn = "লাইভ কমান্ডার, মেমোরি ও ইমোশনাল পার্টনার",
            titleEn = "Live Commander, Memory & Emotional Core",
            summaryBn = "বহুভাষিক কথোপকথন, স্ক্রিন-শেয়ার ট্রাবলশুটিং, হোয়াটসঅ্যাপ সারসংক্ষেপ, অভিমান/ক্ষমা এবং মেমোরি সিঙ্ক।",
            summaryEn = "Multilingual dialogue, 5-stage screen troubleshooting, inbox briefs, emotional bond, and memory sync.",
            powerTools = listOf("WhatsApp Brief", "Creator Daily Brief", "Abhiman & Care", "Memory Sync"),
            memoryFocus = "Personal notes, contacts, creator context"
        ),
        CoreVisualMode.VENOM to AgentDutySpec(
            mode = CoreVisualMode.VENOM,
            titleBn = "হাই-স্পিড ম্যাক্রো, ওভারড্রাইভ ও জাঙ্ক ক্লিন",
            titleEn = "High-Speed Macro, Overdrive & Cache Sweep",
            summaryBn = "অ্যাক্সেসিবিলিটি ট্যাপ/স্ক্রল ম্যাক্রো, র‍্যাম ওভারড্রাইভ এবং অনুমোদন সাপেক্ষে নিরাপদ ক্যাশ/টেম্প স্ক্যান।",
            summaryEn = "Accessibility tap/scroll macros, RAM/thermal overdrive, and consent-gated cache/temp sweep.",
            powerTools = listOf("Cache & Temp Scan", "Macro Runner", "Symbiote Overdrive", "Auto Scroll/Tap"),
            memoryFocus = "Saved UI macros, cleanup history, speed presets"
        )
    )

    fun forMode(mode: CoreVisualMode): AgentDutySpec =
        specs[mode] ?: specs.getValue(CoreVisualMode.MAYA)
}
