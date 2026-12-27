package com.example.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ThemeSurfacePreset

enum class CoreVisualMode(
    val displayName: String,
    val roleTitle: String,
    val wakeAliases: List<String>,
    @DrawableRes val orbDrawable: Int,
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val deepTint: Color,
    val cardColor: Color,
    val borderColor: Color,
    val borderLightColors: List<Color>,
    val geminiVoiceName: String,
    val isFemaleVoice: Boolean,
    val elevenLabsVoiceId: String,
    val ttsPitch: Float,
    val ttsRate: Float,
    val greetingBn: String,
    val activatedPhraseEn: String,
    val activatedPhraseBn: String,
    val activatedPhraseHi: String,
    val cardShape: Shape,
    val buttonShape: Shape,
    val dockItemShape: Shape,
    val hudBadgeLabel: String
) {
    ITACHI(
        displayName = "ITACHI",
        roleTitle = "Sharingan Optical & Guardian Core",
        wakeAliases = listOf("itachi", "hitachi", "ইটাচি", "ইতাচি", "হিটাচি", "ইটাছি", "इताची", "sharingan"),
        orbDrawable = R.drawable.orb_itachi,
        primaryGlow = ItachiEmerald,
        secondaryGlow = ItachiNeon,
        deepTint = ItachiForest,
        cardColor = ItachiCard,
        borderColor = ItachiOutline,
        borderLightColors = listOf(ItachiEmerald, SharinganCrimson, ItachiNeon, ItachiEmerald),
        geminiVoiceName = "Orus",
        isFemaleVoice = false,
        elevenLabsVoiceId = "ErXwobaYiN019PkySvjV",
        ttsPitch = 0.85f,
        ttsRate = 0.92f,
        greetingBn = "ইটাচি অ্যাক্টিভেটেড। সব কোর আপনার অনুমতি ও নিরাপত্তার অধীনে প্রস্তুত।",
        activatedPhraseEn = "Itachi activated. All systems under watch.",
        activatedPhraseBn = "ইটাচি অ্যাক্টিভেটেড। সব সিস্টেম আমার নজরে রয়েছে।",
        activatedPhraseHi = "इताची सक्रिय है। सभी सिस्टम मेरी निगरानी में हैं।",
        cardShape = CutCornerShape(topStart = 20.dp, topEnd = 5.dp, bottomEnd = 20.dp, bottomStart = 5.dp),
        buttonShape = CutCornerShape(topStart = 12.dp, topEnd = 3.dp, bottomEnd = 12.dp, bottomStart = 3.dp),
        dockItemShape = CutCornerShape(topStart = 14.dp, topEnd = 4.dp, bottomEnd = 14.dp, bottomStart = 4.dp),
        hudBadgeLabel = "SHINOBI SEAL"
    ),
    ULTRON(
        displayName = "ULTRON",
        roleTitle = "Full Phone Automation Brain",
        wakeAliases = listOf("ultron", "আলট্রন", "আল্ট্রন", "আল্ট্রোন", "আলট্রা", "আর্ট্রন", "अल्ट्रॉन"),
        orbDrawable = R.drawable.orb_ultron,
        primaryGlow = UltronBlue,
        secondaryGlow = UltronCyan,
        deepTint = UltronNavy,
        cardColor = UltronCard,
        borderColor = UltronOutline,
        borderLightColors = listOf(UltronBlue, UltronCyan, Color(0xFF536DFE), UltronBlue),
        geminiVoiceName = "Fenrir",
        isFemaleVoice = false,
        elevenLabsVoiceId = "pNInz6obpgDQGcFmaJgB",
        ttsPitch = 0.78f,
        ttsRate = 0.96f,
        greetingBn = "আলট্রন অ্যাক্টিভেটেড। আপনার অনুমতিতে ফোন অটোমেশন প্রস্তুত।",
        activatedPhraseEn = "Ultron activated. Automation protocol initiated.",
        activatedPhraseBn = "আলট্রন অ্যাক্টিভেটেড। অটোমেশন প্রোটোকল চালু হয়েছে।",
        activatedPhraseHi = "अल्ट्रॉन सक्रिय है। ऑटोमेशन प्रोटोकॉल शुरू हो गया है।",
        cardShape = CutCornerShape(10.dp),
        buttonShape = CutCornerShape(8.dp),
        dockItemShape = CutCornerShape(10.dp),
        hudBadgeLabel = "TITANIUM MATRIX"
    ),
    IRIS(
        displayName = "IRIS",
        roleTitle = "Vision, Screen & Weather Intel",
        wakeAliases = listOf("iris", "irise", "আইরিস", "আইরিশ", "ইরিস", "আইডিস", "কেআইডেস", "आइरिस"),
        orbDrawable = R.drawable.orb_iris,
        primaryGlow = IrisCyan,
        secondaryGlow = IrisIce,
        deepTint = IrisSurface,
        cardColor = IrisCard,
        borderColor = IrisOutline,
        borderLightColors = listOf(IrisCyan, IrisWhite, IrisIce, UltronBlue, IrisCyan),
        geminiVoiceName = "Puck",
        isFemaleVoice = false,
        elevenLabsVoiceId = "TxGEqnHWrfWFTfGW9XjX",
        ttsPitch = 1.07f,
        ttsRate = 1.04f,
        greetingBn = "আইরিস অ্যাক্টিভেটেড। ভিশন, স্ক্রিন ও লাইভ ওয়েদার স্ক্যানার প্রস্তুত।",
        activatedPhraseEn = "IRIS activated. Vision and systems ready.",
        activatedPhraseBn = "আইরিস অ্যাক্টিভেটেড। ভিশন ও সিস্টেম প্রস্তুত।",
        activatedPhraseHi = "आइरिस सक्रिय है। विज़न और सिस्टम तैयार हैं।",
        cardShape = RoundedCornerShape(topStart = 24.dp, topEnd = 6.dp, bottomEnd = 24.dp, bottomStart = 24.dp),
        buttonShape = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 16.dp),
        dockItemShape = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 16.dp),
        hudBadgeLabel = "HOLO PRISM"
    ),
    MAYA(
        displayName = "MAYA",
        roleTitle = "Female Companion, Memory & Social",
        wakeAliases = listOf("maya", "মায়া", "মায়া", "মাইয়া", "माया"),
        orbDrawable = R.drawable.orb_maya,
        primaryGlow = MayaMagenta,
        secondaryGlow = MayaViolet,
        deepTint = MayaSurface,
        cardColor = MayaCard,
        borderColor = MayaOutline,
        borderLightColors = listOf(MayaMagenta, MayaViolet, MayaRose, MayaMagenta),
        geminiVoiceName = "Kore",
        isFemaleVoice = true,
        elevenLabsVoiceId = "EXAVITQu4vr4xnSDxMaL",
        ttsPitch = 1.07f,
        ttsRate = 0.98f,
        greetingBn = "মায়া অ্যাক্টিভেটেড। বলুন, কীভাবে সাহায্য করতে পারি?",
        activatedPhraseEn = "Maya activated. How can I help you?",
        activatedPhraseBn = "মায়া অ্যাক্টিভেটেড। বলুন, কীভাবে সাহায্য করতে পারি?",
        activatedPhraseHi = "माया सक्रिय है। बताइए, मैं आपकी कैसे मदद कर सकती हूँ?",
        cardShape = RoundedCornerShape(28.dp),
        buttonShape = RoundedCornerShape(50),
        dockItemShape = RoundedCornerShape(22.dp),
        hudBadgeLabel = "AURORA SILK"
    ),
    VENOM(
        displayName = "VENOM",
        roleTitle = "Symbiote Overdrive & Max Boost",
        wakeAliases = listOf("venom", "ভেনম", "ভেনোম", "ভেনাম", "বেনম", "বেনোম", "वेनम"),
        orbDrawable = R.drawable.img_venom_orb_1798294935718,
        primaryGlow = VenomCrimson,
        secondaryGlow = VenomBioMagenta,
        deepTint = VenomAbyss,
        cardColor = VenomCard,
        borderColor = VenomOutline,
        borderLightColors = listOf(VenomCrimson, VenomBioMagenta, Color(0xFFFF6D00), VenomCrimson),
        geminiVoiceName = "Charon",
        isFemaleVoice = false,
        elevenLabsVoiceId = "VR6AewLTigWG4xSOukaG",
        ttsPitch = 0.62f,
        ttsRate = 0.86f,
        greetingBn = "ভেনম অ্যাক্টিভেটেড। আমরাই ভেনম, সিম্বায়োট ওভারড্রাইভ অনলাইন।",
        activatedPhraseEn = "Venom activated. We are Venom, ready to hunt.",
        activatedPhraseBn = "ভেনম অ্যাক্টিভেটেড। আমরাই ভেনম, শিকারের জন্য প্রস্তুত।",
        activatedPhraseHi = "वेनम सक्रिय है। हम वेनम हैं, शिकार के लिए तैयार।",
        cardShape = CutCornerShape(topStart = 2.dp, topEnd = 22.dp, bottomEnd = 2.dp, bottomStart = 22.dp),
        buttonShape = CutCornerShape(topStart = 2.dp, topEnd = 16.dp, bottomEnd = 2.dp, bottomStart = 16.dp),
        dockItemShape = CutCornerShape(topStart = 2.dp, topEnd = 14.dp, bottomEnd = 2.dp, bottomStart = 14.dp),
        hudBadgeLabel = "SYMBIOTE CLAW"
    );

    fun activatedPhraseFor(localeTag: String): String = when {
        localeTag.startsWith("bn", ignoreCase = true) -> activatedPhraseBn
        localeTag.startsWith("hi", ignoreCase = true) -> activatedPhraseHi
        else -> activatedPhraseEn
    }

    companion object {
        private val ACTIVATION_VERBS = listOf(
            "activate", "activated", "active", "অ্যাক্টিভেট", "এক্টিভেট", "অ্যাক্টিভেটেড",
            "এক্টিভেটেড", "সক্রিয়", "চালু", "অন", "খোলো", "ডাকো", "হলো", "হয়েছে"
        )

        fun detectFromTranscript(text: String): CoreVisualMode? {
            val lower = text.lowercase()
            val direct = entries.firstOrNull { mode ->
                mode.wakeAliases.any { alias -> lower.contains(alias) }
            }
            if (direct != null) return direct
            // Bengali STT frequently hears "IRIS activate" as "ভাইরাস অ্যাক্টিভেট"
            val hasActivationCue = ACTIVATION_VERBS.any { it in lower }
            if (hasActivationCue && ("ভাইরাস" in lower || "virus" in lower || "kides" in lower)) {
                return IRIS
            }
            return null
        }

        fun isPureActivationCommand(text: String): Boolean {
            val lower = text.lowercase().trim()
            val words = lower.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.size > 6) return false
            return detectFromTranscript(lower) != null &&
                (words.size <= 3 || ACTIVATION_VERBS.any { it in lower })
        }
    }
}

@Immutable
data class HudAccentColors(
    val mode: CoreVisualMode,
    val emotion: com.example.core.AgentEmotion,
    val surfacePreset: ThemeSurfacePreset,
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val deepTint: Color,
    val cardColor: Color,
    val cardBorder: Color,
    val borderLightColors: List<Color>,
    val cardShape: Shape,
    val buttonShape: Shape,
    val dockItemShape: Shape,
    val emotionSpeedMultiplier: Float,
    val emotionPulseMultiplier: Float
)

val LocalHudAccents = staticCompositionLocalOf {
    val m = CoreVisualMode.ITACHI
    val e = com.example.core.AgentEmotion.CALM
    HudAccentColors(
        mode = m,
        emotion = e,
        surfacePreset = ThemeSurfacePreset.DARK_NEON,
        primaryGlow = m.primaryGlow,
        secondaryGlow = m.secondaryGlow,
        deepTint = m.deepTint,
        cardColor = m.cardColor,
        cardBorder = m.borderColor,
        borderLightColors = m.borderLightColors,
        cardShape = m.cardShape,
        buttonShape = m.buttonShape,
        dockItemShape = m.dockItemShape,
        emotionSpeedMultiplier = e.speedMultiplier,
        emotionPulseMultiplier = e.pulseMultiplier
    )
}

private val MousomiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun CrimsonOrbitTheme(
    mode: CoreVisualMode = CoreVisualMode.ITACHI,
    emotion: com.example.core.AgentEmotion = com.example.core.AgentEmotion.CALM,
    surfacePreset: ThemeSurfacePreset = ThemeSurfacePreset.DARK_NEON,
    content: @Composable () -> Unit
) {
    val resolvedPalette = com.example.core.EmotionPaletteResolver.paletteFor(mode, emotion)
    val resolvedDeepTint = when (surfacePreset) {
        ThemeSurfacePreset.DARK_NEON -> mode.deepTint
        ThemeSurfacePreset.OLED_BLACK -> Color(0xFF020203)
        ThemeSurfacePreset.LIGHT_HUD -> Color(0xFFEAF0FA)
    }
    val resolvedCardColor = when (surfacePreset) {
        ThemeSurfacePreset.DARK_NEON -> mode.cardColor
        ThemeSurfacePreset.OLED_BLACK -> Color(0xFF080A10)
        ThemeSurfacePreset.LIGHT_HUD -> Color(0xFFDCE5F5)
    }
    val colorScheme = when (surfacePreset) {
        ThemeSurfacePreset.LIGHT_HUD -> lightColorScheme(
            primary = resolvedPalette.primary,
            onPrimary = ObsidianVoid,
            primaryContainer = resolvedCardColor,
            onPrimaryContainer = Color(0xFF0C1629),
            secondary = resolvedPalette.secondary,
            onSecondary = ObsidianVoid,
            secondaryContainer = resolvedDeepTint,
            onSecondaryContainer = Color(0xFF13213B),
            tertiary = ItachiEmerald,
            onTertiary = ObsidianVoid,
            background = Color(0xFFF3F6FC),
            onBackground = Color(0xFF0C1629),
            surface = resolvedDeepTint,
            onSurface = Color(0xFF0C1629),
            surfaceVariant = resolvedCardColor,
            onSurfaceVariant = Color(0xFF334768),
            outline = resolvedPalette.primary.copy(alpha = 0.68f),
            outlineVariant = Color(0xFF9AB0D4),
            error = StatusError,
            onError = HudWhite
        )
        ThemeSurfacePreset.OLED_BLACK -> darkColorScheme(
            primary = resolvedPalette.primary,
            onPrimary = ObsidianVoid,
            primaryContainer = resolvedCardColor,
            onPrimaryContainer = resolvedPalette.secondary,
            secondary = resolvedPalette.secondary,
            onSecondary = ObsidianVoid,
            secondaryContainer = Color.Black,
            onSecondaryContainer = HudWhite,
            tertiary = ItachiEmerald,
            onTertiary = ObsidianVoid,
            background = Color.Black,
            onBackground = HudWhite,
            surface = Color(0xFF040507),
            onSurface = HudWhite,
            surfaceVariant = resolvedCardColor,
            onSurfaceVariant = HudSilver,
            outline = resolvedPalette.primary.copy(alpha = 0.68f),
            outlineVariant = ObsidianGlassStroke,
            error = StatusError,
            onError = ObsidianVoid
        )
        ThemeSurfacePreset.DARK_NEON -> darkColorScheme(
            primary = resolvedPalette.primary,
            onPrimary = ObsidianVoid,
            primaryContainer = mode.cardColor,
            onPrimaryContainer = resolvedPalette.secondary,
            secondary = resolvedPalette.secondary,
            onSecondary = ObsidianVoid,
            secondaryContainer = mode.deepTint,
            onSecondaryContainer = HudWhite,
            tertiary = ItachiEmerald,
            onTertiary = ObsidianVoid,
            background = ObsidianVoid,
            onBackground = HudWhite,
            surface = mode.deepTint,
            onSurface = HudWhite,
            surfaceVariant = mode.cardColor,
            onSurfaceVariant = HudSilver,
            outline = resolvedPalette.primary.copy(alpha = 0.68f),
            outlineVariant = ObsidianGlassStroke,
            error = StatusError,
            onError = ObsidianVoid
        )
    }

    val accents = HudAccentColors(
        mode = mode,
        emotion = emotion,
        surfacePreset = surfacePreset,
        primaryGlow = resolvedPalette.primary,
        secondaryGlow = resolvedPalette.secondary,
        deepTint = resolvedDeepTint,
        cardColor = resolvedCardColor,
        cardBorder = resolvedPalette.primary.copy(alpha = 0.72f),
        borderLightColors = resolvedPalette.borderColors,
        cardShape = mode.cardShape,
        buttonShape = mode.buttonShape,
        dockItemShape = mode.dockItemShape,
        emotionSpeedMultiplier = emotion.speedMultiplier,
        emotionPulseMultiplier = emotion.pulseMultiplier
    )

    CompositionLocalProvider(LocalHudAccents provides accents) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CrimsonOrbitTypography,
            shapes = MousomiShapes,
            content = content
        )
    }
}
