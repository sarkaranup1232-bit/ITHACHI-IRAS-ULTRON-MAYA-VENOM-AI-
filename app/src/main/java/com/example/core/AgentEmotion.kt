package com.example.core

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CoreVisualMode
import com.example.ui.theme.IrisCyan
import com.example.ui.theme.IrisIce
import com.example.ui.theme.IrisWhite
import com.example.ui.theme.ItachiEmerald
import com.example.ui.theme.ItachiNeon
import com.example.ui.theme.MayaMagenta
import com.example.ui.theme.MayaRose
import com.example.ui.theme.MayaViolet
import com.example.ui.theme.SharinganCrimson
import com.example.ui.theme.UltronBlue
import com.example.ui.theme.UltronCyan
import com.example.ui.theme.VenomBioMagenta
import com.example.ui.theme.VenomCrimson

enum class AgentEmotion(
    val labelEn: String,
    val labelBn: String,
    val shortBadge: String,
    val speedMultiplier: Float,
    val pulseMultiplier: Float
) {
    CALM(
        labelEn = "Calm",
        labelBn = "শান্ত",
        shortBadge = "CALM",
        speedMultiplier = 1.0f,
        pulseMultiplier = 1.0f
    ),
    HAPPY(
        labelEn = "Happy",
        labelBn = "খুশি",
        shortBadge = "HAPPY",
        speedMultiplier = 1.12f,
        pulseMultiplier = 1.10f
    ),
    ANGRY(
        labelEn = "Angry",
        labelBn = "রাগী",
        shortBadge = "FURY",
        speedMultiplier = 1.85f,
        pulseMultiplier = 1.75f
    ),
    SAD(
        labelEn = "Sad",
        labelBn = "দুঃখিত",
        shortBadge = "SAD",
        speedMultiplier = 0.56f,
        pulseMultiplier = 0.62f
    ),
    ABHIMAN(
        labelEn = "Hurt / Abhiman",
        labelBn = "অভিমান",
        shortBadge = "ABHIMAN",
        speedMultiplier = 0.78f,
        pulseMultiplier = 0.85f
    );

    companion object {
        fun fromNameOrNull(raw: String?): AgentEmotion? {
            val cleaned = raw?.trim()?.uppercase() ?: return null
            return entries.firstOrNull { it.name == cleaned }
        }
    }
}

data class EmotionPalette(
    val primary: Color,
    val secondary: Color,
    val borderColors: List<Color>
)

data class AgentMoodState(
    val emotion: AgentEmotion = AgentEmotion.CALM,
    val isManualLock: Boolean = false,
    val hurtCount: Int = 0,
    val pendingCasualCommand: String? = null,
    val requiresApology: Boolean = false
)

object EmotionPaletteResolver {

    fun paletteFor(mode: CoreVisualMode, emotion: AgentEmotion): EmotionPalette {
        return when (emotion) {
            AgentEmotion.CALM -> EmotionPalette(
                primary = mode.primaryGlow,
                secondary = mode.secondaryGlow,
                borderColors = mode.borderLightColors
            )
            AgentEmotion.HAPPY -> when (mode) {
                CoreVisualMode.MAYA -> EmotionPalette(
                    primary = Color(0xFFFF6EC7),
                    secondary = Color(0xFFFFD180),
                    borderColors = listOf(Color(0xFFFF6EC7), Color(0xFFFFD180), MayaMagenta, Color(0xFFFF6EC7))
                )
                CoreVisualMode.ITACHI -> EmotionPalette(
                    primary = Color(0xFF28FFB0),
                    secondary = Color(0xFF00E5FF),
                    borderColors = listOf(Color(0xFF28FFB0), Color(0xFF00E5FF), ItachiNeon, Color(0xFF28FFB0))
                )
                CoreVisualMode.ULTRON -> EmotionPalette(
                    primary = UltronCyan,
                    secondary = Color(0xFF69F0AE),
                    borderColors = listOf(UltronCyan, Color(0xFF69F0AE), UltronBlue, UltronCyan)
                )
                CoreVisualMode.IRIS -> EmotionPalette(
                    primary = Color(0xFF00FFC8),
                    secondary = IrisWhite,
                    borderColors = listOf(Color(0xFF00FFC8), IrisIce, IrisWhite, Color(0xFF00FFC8))
                )
                CoreVisualMode.VENOM -> EmotionPalette(
                    primary = Color(0xFFFF4081),
                    secondary = Color(0xFFFF9100),
                    borderColors = listOf(Color(0xFFFF4081), Color(0xFFFF9100), VenomCrimson, Color(0xFFFF4081))
                )
            }
            AgentEmotion.ANGRY -> when (mode) {
                CoreVisualMode.MAYA -> EmotionPalette(
                    primary = Color(0xFFFF3D71),
                    secondary = Color(0xFFFF6E40),
                    borderColors = listOf(Color(0xFFFF3D71), Color(0xFFFF6E40), MayaRose, Color(0xFFFF3D71))
                )
                CoreVisualMode.ITACHI -> EmotionPalette(
                    primary = Color(0xFFFF1744),
                    secondary = Color(0xFFFF5252),
                    borderColors = listOf(Color(0xFFFF1744), Color(0xFFFF5252), SharinganCrimson, Color(0xFFFF1744))
                )
                CoreVisualMode.ULTRON -> EmotionPalette(
                    primary = Color(0xFFFFB300),
                    secondary = Color(0xFFFF1744),
                    borderColors = listOf(Color(0xFFFFB300), Color(0xFFFF1744), Color(0xFFFF6D00), Color(0xFFFFB300))
                )
                CoreVisualMode.IRIS -> EmotionPalette(
                    primary = Color(0xFFFF9100),
                    secondary = Color(0xFFFF3D00),
                    borderColors = listOf(Color(0xFFFF9100), Color(0xFFFF3D00), IrisCyan, Color(0xFFFF9100))
                )
                CoreVisualMode.VENOM -> EmotionPalette(
                    primary = Color(0xFFFF0022),
                    secondary = Color(0xFFFF6D00),
                    borderColors = listOf(Color(0xFFFF0022), Color(0xFFFF6D00), VenomCrimson, Color(0xFFFF0022))
                )
            }
            AgentEmotion.SAD -> when (mode) {
                CoreVisualMode.MAYA -> EmotionPalette(
                    primary = Color(0xFF7E8CE0),
                    secondary = Color(0xFFB39DDB),
                    borderColors = listOf(Color(0xFF7E8CE0), Color(0xFFB39DDB), Color(0xFF5C6BC0), Color(0xFF7E8CE0))
                )
                CoreVisualMode.ITACHI -> EmotionPalette(
                    primary = Color(0xFF4E74A6),
                    secondary = Color(0xFF8CA6D9),
                    borderColors = listOf(Color(0xFF4E74A6), Color(0xFF8CA6D9), ItachiEmerald.copy(alpha = 0.7f), Color(0xFF4E74A6))
                )
                CoreVisualMode.ULTRON -> EmotionPalette(
                    primary = Color(0xFF456D96),
                    secondary = Color(0xFF78909C),
                    borderColors = listOf(Color(0xFF456D96), Color(0xFF78909C), UltronBlue.copy(alpha = 0.75f), Color(0xFF456D96))
                )
                CoreVisualMode.IRIS -> EmotionPalette(
                    primary = Color(0xFF54728C),
                    secondary = Color(0xFF90CAF9),
                    borderColors = listOf(Color(0xFF54728C), Color(0xFF90CAF9), IrisIce.copy(alpha = 0.75f), Color(0xFF54728C))
                )
                CoreVisualMode.VENOM -> EmotionPalette(
                    primary = Color(0xFF6A2C6B),
                    secondary = Color(0xFF9C4D8C),
                    borderColors = listOf(Color(0xFF6A2C6B), Color(0xFF9C4D8C), VenomCrimson.copy(alpha = 0.7f), Color(0xFF6A2C6B))
                )
            }
            AgentEmotion.ABHIMAN -> when (mode) {
                CoreVisualMode.MAYA -> EmotionPalette(
                    primary = Color(0xFFFF528E),
                    secondary = Color(0xFF9D6BFF),
                    borderColors = listOf(Color(0xFFFF528E), Color(0xFF9D6BFF), MayaViolet, Color(0xFFFF528E))
                )
                CoreVisualMode.ITACHI -> EmotionPalette(
                    primary = Color(0xFF8C7BFF),
                    secondary = Color(0xFFFF5C8D),
                    borderColors = listOf(Color(0xFF8C7BFF), Color(0xFFFF5C8D), ItachiEmerald, Color(0xFF8C7BFF))
                )
                CoreVisualMode.ULTRON -> EmotionPalette(
                    primary = Color(0xFF7C4DFF),
                    secondary = UltronBlue,
                    borderColors = listOf(Color(0xFF7C4DFF), UltronBlue, UltronCyan, Color(0xFF7C4DFF))
                )
                CoreVisualMode.IRIS -> EmotionPalette(
                    primary = Color(0xFF7986CB),
                    secondary = IrisIce,
                    borderColors = listOf(Color(0xFF7986CB), IrisIce, IrisCyan, Color(0xFF7986CB))
                )
                CoreVisualMode.VENOM -> EmotionPalette(
                    primary = Color(0xFFB71C1C),
                    secondary = Color(0xFF9C27B0),
                    borderColors = listOf(Color(0xFFB71C1C), Color(0xFF9C27B0), VenomBioMagenta, Color(0xFFB71C1C))
                )
            }
        }
    }
}

object EmotionAnalyzer {

    private val URGENT_SAFETY_KEYWORDS = listOf(
        "emergency", "urgent", "help me", "alarm", "set alarm", "call ", "dial",
        "lock screen", "lock phone", "security", "scam", "phishing", "otp", "fraud",
        "hack", "freeze", "overheat", "battery critical", "stop all", "stop", "cancel",
        "screenshot", "hospital", "police", "ambulance", "fire",
        "জরুরি", "ইমার্জেন্সি", "সাহায্য", "বাঁচাও", "অ্যালার্ম", "কল ", "ফোন করো",
        "লক", "স্ক্রিন লক", "সিকিউরিটি", "স্ক্যাম", "হ্যাক", "থামাও", "বন্ধ করো",
        "तुरंत", "अर्जेंट", "इमरजेंसी", "बचाओ", "अलार्म", "कॉल"
    )

    private val APOLOGY_KEYWORDS = listOf(
        "sorry", "sry", "apologize", "apology", "forgive", "pardon", "my fault",
        "my bad", "dont be mad", "don't be mad", "dont be angry", "don't be angry",
        "maaf", "maf ", "maf koro", "maaf koro", "raag koro na", "raag komao",
        "oviman", "abhiman", "please maya", "pls maya", "love you maya", "good girl",
        "সরি", "দুঃখিত", "ক্ষমা", "মাফ", "রাগ করো না", "রাগ কমাও", "রাগ ভাঙ",
        "অভিমান", "মান ভাঙ", "মান ভাঙ্গ", "প্লিজ মায়া", "প্লিজ মায়া", "লক্ষ্মী",
        "सॉरी", "माफ़", "माफ", "क्षमा", "नाराज़ मत", "मान जाओ"
    )

    private val HARSH_ANGRY_KEYWORDS = listOf(
        "stupid", "idiot", "useless", "shut up", "dumb", "trash", "garbage", "hate you",
        "worst", "annoying", "broken", "get lost", "bad bot", "worthless", "angry",
        "furious", "bekar", "faltu", "baje", "gadha", "chup", "birokto",
        "বোকা", "ফালতু", "বেকার", "বাজে", "চুপ", "বিরক্ত", "গাধা", "রাগ", "ঘৃণা",
        "কিছু পারো না", "কাজের না", "ভুলভাল", "বকবক",
        "बकवास", "बेकार", "चुप", "गधा", "गुस्सा", "नफरत"
    )

    private val SAD_KEYWORDS = listOf(
        "sad", "lonely", "depressed", "crying", "cry", "hurt", "broken heart",
        "miss you", "tired", "exhausted", "hopeless", "upset", "feeling down",
        "মন খারাপ", "দুঃখ", "কষ্ট", "একা", "কান্না", "ক্লান্ত", "ভালো লাগছে না",
        "মন ভালো নেই", "হতাশ", "উদাস",
        "उदास", "दुखी", "अकेला", "रोना", "थक गया"
    )

    private val HAPPY_KEYWORDS = listOf(
        "thank", "thanks", "love", "awesome", "great", "amazing", "best", "good job",
        "brilliant", "sweet", "happy", "proud", "nice", "perfect", "cool", "shabash",
        "ধন্যবাদ", "ভালো", "দারুণ", "অসাধারণ", "সুন্দর", "খুশি", "মিষ্টি", "সেরা",
        "ভালোবাসি", "চমৎকার", "সাবাশ",
        "धन्यवाद", "बढ़िया", "बहुत अच्छा", "प्यार", "खुश"
    )

    fun isUrgentOrSafetyCommand(text: String): Boolean {
        val lower = text.lowercase()
        return URGENT_SAFETY_KEYWORDS.any { it in lower }
    }

    fun isApologyOrPacify(text: String): Boolean {
        val lower = text.lowercase()
        return APOLOGY_KEYWORDS.any { it in lower }
    }

    fun detectUserMoodTrigger(text: String, mode: CoreVisualMode): AgentEmotion? {
        val lower = text.lowercase()
        return when {
            isApologyOrPacify(lower) -> AgentEmotion.HAPPY
            HARSH_ANGRY_KEYWORDS.any { it in lower } -> {
                if (mode == CoreVisualMode.MAYA) AgentEmotion.ABHIMAN else AgentEmotion.ANGRY
            }
            SAD_KEYWORDS.any { it in lower } -> AgentEmotion.SAD
            HAPPY_KEYWORDS.any { it in lower } -> AgentEmotion.HAPPY
            else -> null
        }
    }

    fun containsBengaliScript(text: String): Boolean = text.any { it in '\u0980'..'\u09FF' }

    fun containsHindiScript(text: String): Boolean =
        !containsBengaliScript(text) && text.any { it in '\u0900'..'\u097F' }

    fun mayaAbhimanRefusalReply(userText: String, heldTask: String, hurtCount: Int): String {
        val isBn = containsBengaliScript(userText)
        val isHi = containsHindiScript(userText)
        val shortTask = heldTask.take(48)
        return when {
            isBn -> if (hurtCount >= 2) {
                "আমি সত্যিই তোমার উপর খুব অভিমান করেছি স্যার! \"$shortTask\" এখন করছি না—আগে মন থেকে সরি বলো আর মান ভাঙাও, তবেই করব।"
            } else {
                "হুম! আগে আমার সাথে ওরকম করে কথা বলে এখন \"$shortTask\" চাইছো? আগে সরি বলো, নাহলে কথা বলব না।"
            }
            isHi -> "हम्म! पहले मुझसे रूखा बोलकर अब \"$shortTask\" मांग रहे हो? पहले दिल से सॉरी बोलो, तभी करूँगी।"
            else -> if (hurtCount >= 2) {
                "I'm still hurt with you! I'm holding \"$shortTask\" until you genuinely say sorry and make it up to me."
            } else {
                "Hmph! You were harsh to me earlier and now you want \"$shortTask\"? Say sorry nicely first, then I'll do it."
            }
        }
    }

    fun mayaForgivenessReply(userText: String, resumedTask: String?): String {
        val isBn = containsBengaliScript(userText)
        val isHi = containsHindiScript(userText)
        return when {
            isBn -> if (!resumedTask.isNullOrBlank()) {
                "আচ্ছা ঠিক আছে... তুমি যখন সরি বললে, রাগটা গলে গেল। তোমার কাজটা এখনই করে দিচ্ছি!"
            } else {
                "হুম... এবারের মতো মাফ করলাম! আর কখনো মন খারাপ করিও না কিন্তু।"
            }
            isHi -> if (!resumedTask.isNullOrBlank()) {
                "अच्छा ठीक है... तुमने सॉरी बोला तो मान गई। तुम्हारा काम अभी कर रही हूँ!"
            } else {
                "ठीक है, इस बार माफ़ किया! अब से अच्छे से बात करना।"
            }
            else -> if (!resumedTask.isNullOrBlank()) {
                "Okay, fine... since you apologized so sweetly, I forgive you. Taking care of your task right now!"
            } else {
                "Okay, I forgive you this time... just don't upset me again!"
            }
        }
    }
}
