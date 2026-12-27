package com.example.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.example.R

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
    val cardShape: Shape,
    val buttonShape: Shape,
    val dockItemShape: Shape,
    val hudBadgeLabel: String
) {
    ITACHI(
        displayName = "ITACHI",
        roleTitle = "Sharingan Optical & Guardian Core",
        wakeAliases = listOf("itachi", "hitachi", "ইটাচি", "ইতাচি", "হিটাচি", "sharingan"),
        orbDrawable = R.drawable.orb_itachi,
        primaryGlow = ItachiEmerald,
        secondaryGlow = ItachiNeon,
        deepTint = ItachiForest,
        cardColor = ItachiCard,
        borderColor = ItachiOutline,
        borderLightColors = listOf(ItachiEmerald, SharinganCrimson, ItachiNeon, ItachiEmerald),
        geminiVoiceName = "Puck",
        isFemaleVoice = false,
        elevenLabsVoiceId = "ErXwobaYiN019PkySvjV",
        ttsPitch = 0.92f,
        ttsRate = 0.96f,
        greetingBn = "Itachi active. Observing. সব কোর আপনার অনুমতি ও নিরাপত্তার অধীনে প্রস্তুত।",
        activatedPhraseEn = "Itachi active. Observing.",
        activatedPhraseBn = "ইটাচি সক্রিয়। সব সিস্টেম নজরে রয়েছে।",
        cardShape = CutCornerShape(topStart = 20.dp, topEnd = 5.dp, bottomEnd = 20.dp, bottomStart = 5.dp),
        buttonShape = CutCornerShape(topStart = 12.dp, topEnd = 3.dp, bottomEnd = 12.dp, bottomStart = 3.dp),
        dockItemShape = CutCornerShape(topStart = 14.dp, topEnd = 4.dp, bottomEnd = 14.dp, bottomStart = 4.dp),
        hudBadgeLabel = "SHINOBI SEAL"
    ),
    ULTRON(
        displayName = "ULTRON",
        roleTitle = "Full Phone Automation Brain",
        wakeAliases = listOf("ultron", "আলট্রন", "আল্ট্রন"),
        orbDrawable = R.drawable.orb_ultron,
        primaryGlow = UltronBlue,
        secondaryGlow = UltronCyan,
        deepTint = UltronNavy,
        cardColor = UltronCard,
        borderColor = UltronOutline,
        borderLightColors = listOf(UltronBlue, UltronCyan, Color(0xFF536DFE), UltronBlue),
        geminiVoiceName = "Orus",
        isFemaleVoice = false,
        elevenLabsVoiceId = "pNInz6obpgDQGcFmaJgB",
        ttsPitch = 0.90f,
        ttsRate = 0.97f,
        greetingBn = "Ultron online. Protocol initiated. আপনার অনুমতিতে ফোন অটোমেশন প্রস্তুত।",
        activatedPhraseEn = "Ultron online. Protocol initiated.",
        activatedPhraseBn = "আলট্রন অনলাইন। প্রোটোকল চালু হয়েছে।",
        cardShape = CutCornerShape(10.dp),
        buttonShape = CutCornerShape(8.dp),
        dockItemShape = CutCornerShape(10.dp),
        hudBadgeLabel = "TITANIUM MATRIX"
    ),
    IRIS(
        displayName = "IRIS",
        roleTitle = "Vision, Screen & Weather Intel",
        wakeAliases = listOf("iris", "আইরিস", "আইরিশ"),
        orbDrawable = R.drawable.orb_iris,
        primaryGlow = IrisCyan,
        secondaryGlow = IrisIce,
        deepTint = IrisSurface,
        cardColor = IrisCard,
        borderColor = IrisOutline,
        borderLightColors = listOf(IrisCyan, IrisWhite, IrisIce, UltronBlue, IrisCyan),
        geminiVoiceName = "Fenrir",
        isFemaleVoice = false,
        elevenLabsVoiceId = "TxGEqnHWrfWFTfGW9XjX",
        ttsPitch = 0.96f,
        ttsRate = 0.99f,
        greetingBn = "IRIS connected. Systems ready. ভিশন, স্ক্রিন ও লাইভ ওয়েদার স্ক্যানার প্রস্তুত।",
        activatedPhraseEn = "IRIS connected. Systems ready.",
        activatedPhraseBn = "আইরিস কানেক্টেড। ভিশন ও সিস্টেম প্রস্তুত।",
        cardShape = RoundedCornerShape(topStart = 24.dp, topEnd = 6.dp, bottomEnd = 24.dp, bottomStart = 24.dp),
        buttonShape = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 16.dp),
        dockItemShape = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 16.dp),
        hudBadgeLabel = "HOLO PRISM"
    ),
    MAYA(
        displayName = "MAYA",
        roleTitle = "Female Companion, Memory & Social",
        wakeAliases = listOf("maya", "মায়া", "মায়া"),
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
        ttsPitch = 1.06f,
        ttsRate = 0.98f,
        greetingBn = "মায়া সক্রিয়। বলুন, কীভাবে সাহায্য করতে পারি?",
        activatedPhraseEn = "Maya active. How can I help you?",
        activatedPhraseBn = "মায়া সক্রিয়। বলুন, কীভাবে সাহায্য করতে পারি?",
        cardShape = RoundedCornerShape(28.dp),
        buttonShape = RoundedCornerShape(50),
        dockItemShape = RoundedCornerShape(22.dp),
        hudBadgeLabel = "AURORA SILK"
    ),
    VENOM(
        displayName = "VENOM",
        roleTitle = "Symbiote Overdrive & Max Boost",
        wakeAliases = listOf("venom", "ভেনম", "ভেনোম", "বেনম", "বেনোম"),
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
        ttsPitch = 0.80f,
        ttsRate = 0.92f,
        greetingBn = "We are Venom. Ready to hunt. সিম্বায়োট ওভারড্রাইভ অনলাইন।",
        activatedPhraseEn = "We are Venom. Ready to hunt.",
        activatedPhraseBn = "ভেনম সক্রিয়। সিম্বায়োট ওভারড্রাইভ প্রস্তুত।",
        cardShape = CutCornerShape(topStart = 2.dp, topEnd = 22.dp, bottomEnd = 2.dp, bottomStart = 22.dp),
        buttonShape = CutCornerShape(topStart = 2.dp, topEnd = 16.dp, bottomEnd = 2.dp, bottomStart = 16.dp),
        dockItemShape = CutCornerShape(topStart = 2.dp, topEnd = 14.dp, bottomEnd = 2.dp, bottomStart = 14.dp),
        hudBadgeLabel = "SYMBIOTE CLAW"
    );

    companion object {
        fun detectFromTranscript(text: String): CoreVisualMode? {
            val lower = text.lowercase()
            return entries.firstOrNull { mode ->
                mode.wakeAliases.any { alias -> lower.contains(alias) }
            }
        }
    }
}

@Immutable
data class HudAccentColors(
    val mode: CoreVisualMode,
    val emotion: com.example.core.AgentEmotion,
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
    content: @Composable () -> Unit
) {
    val resolvedPalette = com.example.core.EmotionPaletteResolver.paletteFor(mode, emotion)
    val colorScheme = darkColorScheme(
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

    val accents = HudAccentColors(
        mode = mode,
        emotion = emotion,
        primaryGlow = resolvedPalette.primary,
        secondaryGlow = resolvedPalette.secondary,
        deepTint = mode.deepTint,
        cardColor = mode.cardColor,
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
