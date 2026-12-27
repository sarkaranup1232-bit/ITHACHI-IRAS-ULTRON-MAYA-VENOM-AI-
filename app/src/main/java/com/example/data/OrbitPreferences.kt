package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.CoreVisualMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.orbitDataStore by preferencesDataStore(name = "mousomi_ai_prefs")

enum class AutonomyMode(val label: String) {
    OBSERVER("Observer"),
    BALANCED("Balanced"),
    AUTONOMOUS("Autonomous")
}

enum class DisciplineMode(val label: String) {
    DISABLED("Disabled"),
    GENTLE("Gentle"),
    CONTEXTUAL("Contextual"),
    ENFORCEMENT("Enforced")
}

enum class GreetingStyle(val label: String) {
    FRIENDLY("Friendly"),
    DIRECT("Direct"),
    FORMAL("Formal"),
    CUSTOM("Custom");

    companion object {
        fun fromName(raw: String): GreetingStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FRIENDLY
    }
}

enum class ThemeSurfacePreset(val label: String) {
    DARK_NEON("Dark Neon"),
    OLED_BLACK("OLED Black"),
    LIGHT_HUD("Light HUD");

    companion object {
        fun fromName(raw: String): ThemeSurfacePreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DARK_NEON
    }
}

data class OrbitSettings(
    val visualMode: CoreVisualMode = CoreVisualMode.ITACHI,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.88f,
    val autoSpeakTts: Boolean = true,
    val elevenLabsPreferred: Boolean = true,
    val borderLightEnabled: Boolean = true,
    val liveSessionMinutes: Int = 10,
    val voiceLocaleTag: String = "en-US",
    val guardEnabled: Boolean = false,
    val dryRunEnabled: Boolean = false,
    val floatingOrbEnabled: Boolean = false,
    val quietModeEnabled: Boolean = false,
    val reducedMotionEnabled: Boolean = false,
    val autonomyMode: AutonomyMode = AutonomyMode.BALANCED,
    val disciplineMode: DisciplineMode = DisciplineMode.CONTEXTUAL,
    val uploadCadenceDays: Int = 3,
    val onboardingCompleted: Boolean = false,
    val backgroundWakeEnabled: Boolean = false,
    val callSign: String = "Boss",
    val geminiApiKey: String = "",
    val elevenLabsApiKey: String = "",
    val strictCloudVoiceOnly: Boolean = false,
    // EVI 1.0.4 additions
    val greetingStyle: GreetingStyle = GreetingStyle.FRIENDLY,
    val playChimeBeforeTts: Boolean = true,
    val ttsInterruptOnNewCommand: Boolean = true,
    val ttsSpeechRate: Float = 1.0f,
    val ttsSpeechPitch: Float = 1.0f,
    val callFocusStopAndRelease: Boolean = true,
    val mediaFocusPause: Boolean = false,
    val waveformSizeDp: Float = 220f,
    val waveformStrokeDp: Float = 3.5f,
    val waveformSpeed: Float = 1.0f,
    val themeSurfacePreset: ThemeSurfacePreset = ThemeSurfacePreset.DARK_NEON,
    val appIconPreset: String = "DEFAULT",
    val chargerTriggerEnabled: Boolean = false,
    val bluetoothTriggerEnabled: Boolean = false,
    val shakeTriggerEnabled: Boolean = false,
    val sleepModeEnabled: Boolean = false,
    val sleepStartHour: Int = 23,
    val sleepEndHour: Int = 7,
    val sleepRepeatCallAlert: Boolean = true,
    val drivingModeEnabled: Boolean = false,
    val drivingAutoReplyText: String = "I am driving right now and will reply shortly.",
    val accessPinHash: String = ""
) {
    val hasVoiceApiKey: Boolean
        get() = geminiApiKey.isNotBlank() || elevenLabsApiKey.isNotBlank()
}

class OrbitPreferences(private val context: Context) {
    private object Keys {
        val VISUAL_MODE = stringPreferencesKey("visual_mode")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val ELEVEN_LABS = booleanPreferencesKey("eleven_labs_preferred")
        val BORDER_LIGHT = booleanPreferencesKey("border_light_enabled")
        val LIVE_MINUTES = intPreferencesKey("live_session_minutes")
        val VOICE_LOCALE = stringPreferencesKey("voice_locale")
        val GUARD_ENABLED = booleanPreferencesKey("guard_enabled")
        val DRY_RUN_ENABLED = booleanPreferencesKey("dry_run_enabled")
        val FLOATING_ORB_ENABLED = booleanPreferencesKey("floating_orb_enabled")
        val QUIET_MODE = booleanPreferencesKey("quiet_mode_enabled")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion_enabled")
        val AUTONOMY_MODE = stringPreferencesKey("autonomy_mode")
        val DISCIPLINE_MODE = stringPreferencesKey("discipline_mode")
        val UPLOAD_CADENCE = intPreferencesKey("upload_cadence_days")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val BACKGROUND_WAKE = booleanPreferencesKey("background_wake_enabled")
        val CALL_SIGN = stringPreferencesKey("call_sign")
        val GEMINI_API_KEY = stringPreferencesKey("user_gemini_api_key")
        val ELEVENLABS_API_KEY = stringPreferencesKey("user_elevenlabs_api_key")
        val STRICT_CLOUD_VOICE = booleanPreferencesKey("strict_cloud_voice_only")
        val GREETING_STYLE = stringPreferencesKey("greeting_style")
        val PLAY_CHIME_BEFORE_TTS = booleanPreferencesKey("play_chime_before_tts")
        val TTS_INTERRUPT_MODE = booleanPreferencesKey("tts_interrupt_mode")
        val TTS_SPEECH_RATE = floatPreferencesKey("tts_speech_rate")
        val TTS_SPEECH_PITCH = floatPreferencesKey("tts_speech_pitch")
        val CALL_FOCUS_STOP = booleanPreferencesKey("call_focus_stop")
        val MEDIA_FOCUS_PAUSE = booleanPreferencesKey("media_focus_pause")
        val WAVEFORM_SIZE_DP = floatPreferencesKey("waveform_size_dp")
        val WAVEFORM_STROKE_DP = floatPreferencesKey("waveform_stroke_dp")
        val WAVEFORM_SPEED = floatPreferencesKey("waveform_speed")
        val THEME_SURFACE_PRESET = stringPreferencesKey("theme_surface_preset")
        val APP_ICON_PRESET = stringPreferencesKey("app_icon_preset")
        val CHARGER_TRIGGER = booleanPreferencesKey("charger_trigger_enabled")
        val BLUETOOTH_TRIGGER = booleanPreferencesKey("bluetooth_trigger_enabled")
        val SHAKE_TRIGGER = booleanPreferencesKey("shake_trigger_enabled")
        val SLEEP_MODE = booleanPreferencesKey("sleep_mode_enabled")
        val SLEEP_START_HOUR = intPreferencesKey("sleep_start_hour")
        val SLEEP_END_HOUR = intPreferencesKey("sleep_end_hour")
        val SLEEP_REPEAT_CALL = booleanPreferencesKey("sleep_repeat_call_alert")
        val DRIVING_MODE = booleanPreferencesKey("driving_mode_enabled")
        val DRIVING_AUTO_REPLY = stringPreferencesKey("driving_auto_reply")
        val ACCESS_PIN_HASH = stringPreferencesKey("access_pin_hash")
    }

    companion object {
        fun hashPin(pin: String): String {
            val clean = pin.trim()
            if (clean.isEmpty()) return ""
            val digest = MessageDigest.getInstance("SHA-256").digest(clean.toByteArray())
            return digest.joinToString("") { "%02x".format(it) }
        }
    }

    val settingsFlow: Flow<OrbitSettings> = context.orbitDataStore.data.map { prefs ->
        val modeName = prefs[Keys.VISUAL_MODE] ?: CoreVisualMode.ITACHI.name
        val mode = runCatching { CoreVisualMode.valueOf(modeName) }.getOrDefault(CoreVisualMode.ITACHI)
        val autonomy = runCatching {
            AutonomyMode.valueOf(prefs[Keys.AUTONOMY_MODE] ?: AutonomyMode.BALANCED.name)
        }.getOrDefault(AutonomyMode.BALANCED)
        val discipline = runCatching {
            DisciplineMode.valueOf(prefs[Keys.DISCIPLINE_MODE] ?: DisciplineMode.CONTEXTUAL.name)
        }.getOrDefault(DisciplineMode.CONTEXTUAL)

        OrbitSettings(
            visualMode = mode,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            soundVolume = prefs[Keys.SOUND_VOLUME] ?: 0.88f,
            autoSpeakTts = prefs[Keys.AUTO_SPEAK] ?: true,
            elevenLabsPreferred = prefs[Keys.ELEVEN_LABS] ?: true,
            borderLightEnabled = prefs[Keys.BORDER_LIGHT] ?: true,
            liveSessionMinutes = (prefs[Keys.LIVE_MINUTES] ?: 10).coerceIn(1, 30),
            voiceLocaleTag = prefs[Keys.VOICE_LOCALE] ?: "en-US",
            guardEnabled = prefs[Keys.GUARD_ENABLED] ?: false,
            dryRunEnabled = prefs[Keys.DRY_RUN_ENABLED] ?: false,
            floatingOrbEnabled = prefs[Keys.FLOATING_ORB_ENABLED] ?: false,
            quietModeEnabled = prefs[Keys.QUIET_MODE] ?: false,
            reducedMotionEnabled = prefs[Keys.REDUCED_MOTION] ?: false,
            autonomyMode = autonomy,
            disciplineMode = discipline,
            uploadCadenceDays = (prefs[Keys.UPLOAD_CADENCE] ?: 3).coerceIn(1, 14),
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            backgroundWakeEnabled = prefs[Keys.BACKGROUND_WAKE] ?: false,
            callSign = prefs[Keys.CALL_SIGN]?.takeIf { it.isNotBlank() } ?: "Boss",
            geminiApiKey = prefs[Keys.GEMINI_API_KEY].orEmpty(),
            elevenLabsApiKey = prefs[Keys.ELEVENLABS_API_KEY].orEmpty(),
            strictCloudVoiceOnly = prefs[Keys.STRICT_CLOUD_VOICE] ?: false,
            greetingStyle = GreetingStyle.fromName(prefs[Keys.GREETING_STYLE] ?: GreetingStyle.FRIENDLY.name),
            playChimeBeforeTts = prefs[Keys.PLAY_CHIME_BEFORE_TTS] ?: true,
            ttsInterruptOnNewCommand = prefs[Keys.TTS_INTERRUPT_MODE] ?: true,
            ttsSpeechRate = (prefs[Keys.TTS_SPEECH_RATE] ?: 1.0f).coerceIn(0.6f, 1.8f),
            ttsSpeechPitch = (prefs[Keys.TTS_SPEECH_PITCH] ?: 1.0f).coerceIn(0.6f, 1.6f),
            callFocusStopAndRelease = prefs[Keys.CALL_FOCUS_STOP] ?: true,
            mediaFocusPause = prefs[Keys.MEDIA_FOCUS_PAUSE] ?: false,
            waveformSizeDp = (prefs[Keys.WAVEFORM_SIZE_DP] ?: 220f).coerceIn(140f, 300f),
            waveformStrokeDp = (prefs[Keys.WAVEFORM_STROKE_DP] ?: 3.5f).coerceIn(1.5f, 8f),
            waveformSpeed = (prefs[Keys.WAVEFORM_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            themeSurfacePreset = ThemeSurfacePreset.fromName(prefs[Keys.THEME_SURFACE_PRESET] ?: ThemeSurfacePreset.DARK_NEON.name),
            appIconPreset = prefs[Keys.APP_ICON_PRESET] ?: "DEFAULT",
            chargerTriggerEnabled = prefs[Keys.CHARGER_TRIGGER] ?: false,
            bluetoothTriggerEnabled = prefs[Keys.BLUETOOTH_TRIGGER] ?: false,
            shakeTriggerEnabled = prefs[Keys.SHAKE_TRIGGER] ?: false,
            sleepModeEnabled = prefs[Keys.SLEEP_MODE] ?: false,
            sleepStartHour = (prefs[Keys.SLEEP_START_HOUR] ?: 23).coerceIn(0, 23),
            sleepEndHour = (prefs[Keys.SLEEP_END_HOUR] ?: 7).coerceIn(0, 23),
            sleepRepeatCallAlert = prefs[Keys.SLEEP_REPEAT_CALL] ?: true,
            drivingModeEnabled = prefs[Keys.DRIVING_MODE] ?: false,
            drivingAutoReplyText = prefs[Keys.DRIVING_AUTO_REPLY]
                ?: "I am driving right now and will reply shortly.",
            accessPinHash = prefs[Keys.ACCESS_PIN_HASH].orEmpty()
        )
    }

    suspend fun setVisualMode(mode: CoreVisualMode) {
        context.orbitDataStore.edit { it[Keys.VISUAL_MODE] = mode.name }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setSoundVolume(volume: Float) {
        context.orbitDataStore.edit { it[Keys.SOUND_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setElevenLabsPreferred(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.ELEVEN_LABS] = enabled }
    }

    suspend fun setBorderLightEnabled(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.BORDER_LIGHT] = enabled }
    }

    suspend fun setLiveSessionMinutes(minutes: Int) {
        context.orbitDataStore.edit { it[Keys.LIVE_MINUTES] = minutes.coerceIn(1, 30) }
    }

    suspend fun setVoiceLocale(localeTag: String) {
        context.orbitDataStore.edit { it[Keys.VOICE_LOCALE] = localeTag }
    }

    suspend fun setGuardEnabled(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.GUARD_ENABLED] = enabled }
    }

    suspend fun setDryRunEnabled(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.DRY_RUN_ENABLED] = enabled }
    }

    suspend fun setFloatingOrbEnabled(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.FLOATING_ORB_ENABLED] = enabled }
    }

    suspend fun setQuietModeEnabled(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.QUIET_MODE] = enabled }
    }

    suspend fun setReducedMotionEnabled(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setAutonomyMode(mode: AutonomyMode) {
        context.orbitDataStore.edit { it[Keys.AUTONOMY_MODE] = mode.name }
    }

    suspend fun setDisciplineMode(mode: DisciplineMode) {
        context.orbitDataStore.edit { it[Keys.DISCIPLINE_MODE] = mode.name }
    }

    suspend fun setUploadCadenceDays(days: Int) {
        context.orbitDataStore.edit { it[Keys.UPLOAD_CADENCE] = days.coerceIn(1, 14) }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.orbitDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setBackgroundWakeEnabled(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.BACKGROUND_WAKE] = enabled }
    }

    suspend fun setCallSign(name: String) {
        val cleaned = name.trim().take(24).ifEmpty { "Boss" }
        context.orbitDataStore.edit { it[Keys.CALL_SIGN] = cleaned }
    }

    suspend fun setGeminiApiKey(key: String) {
        context.orbitDataStore.edit { it[Keys.GEMINI_API_KEY] = key.trim() }
    }

    suspend fun setElevenLabsApiKey(key: String) {
        context.orbitDataStore.edit { it[Keys.ELEVENLABS_API_KEY] = key.trim() }
    }

    suspend fun setStrictCloudVoiceOnly(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.STRICT_CLOUD_VOICE] = enabled }
    }

    suspend fun setGreetingStyle(style: GreetingStyle) {
        context.orbitDataStore.edit { it[Keys.GREETING_STYLE] = style.name }
    }

    suspend fun setPlayChimeBeforeTts(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.PLAY_CHIME_BEFORE_TTS] = enabled }
    }

    suspend fun setTtsInterruptOnNewCommand(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.TTS_INTERRUPT_MODE] = enabled }
    }

    suspend fun setTtsSpeechRate(rate: Float) {
        context.orbitDataStore.edit { it[Keys.TTS_SPEECH_RATE] = rate.coerceIn(0.6f, 1.8f) }
    }

    suspend fun setTtsSpeechPitch(pitch: Float) {
        context.orbitDataStore.edit { it[Keys.TTS_SPEECH_PITCH] = pitch.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setCallFocusStopAndRelease(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.CALL_FOCUS_STOP] = enabled }
    }

    suspend fun setMediaFocusPause(pause: Boolean) {
        context.orbitDataStore.edit { it[Keys.MEDIA_FOCUS_PAUSE] = pause }
    }

    suspend fun setWaveformControls(sizeDp: Float, strokeDp: Float, speed: Float) {
        context.orbitDataStore.edit {
            it[Keys.WAVEFORM_SIZE_DP] = sizeDp.coerceIn(140f, 300f)
            it[Keys.WAVEFORM_STROKE_DP] = strokeDp.coerceIn(1.5f, 8f)
            it[Keys.WAVEFORM_SPEED] = speed.coerceIn(0.5f, 2.0f)
        }
    }

    suspend fun setThemeSurfacePreset(preset: ThemeSurfacePreset) {
        context.orbitDataStore.edit { it[Keys.THEME_SURFACE_PRESET] = preset.name }
    }

    suspend fun setAppIconPreset(presetId: String) {
        context.orbitDataStore.edit { it[Keys.APP_ICON_PRESET] = presetId }
    }

    suspend fun setAutomationTriggers(charger: Boolean, bluetooth: Boolean, shake: Boolean) {
        context.orbitDataStore.edit {
            it[Keys.CHARGER_TRIGGER] = charger
            it[Keys.BLUETOOTH_TRIGGER] = bluetooth
            it[Keys.SHAKE_TRIGGER] = shake
        }
    }

    suspend fun setSleepMode(enabled: Boolean, startHour: Int, endHour: Int, repeatCallAlert: Boolean) {
        context.orbitDataStore.edit {
            it[Keys.SLEEP_MODE] = enabled
            it[Keys.SLEEP_START_HOUR] = startHour.coerceIn(0, 23)
            it[Keys.SLEEP_END_HOUR] = endHour.coerceIn(0, 23)
            it[Keys.SLEEP_REPEAT_CALL] = repeatCallAlert
        }
    }

    suspend fun setDrivingMode(enabled: Boolean, autoReplyText: String) {
        context.orbitDataStore.edit {
            it[Keys.DRIVING_MODE] = enabled
            it[Keys.DRIVING_AUTO_REPLY] = autoReplyText.trim().take(180)
        }
    }

    suspend fun setAccessPin(pin: String) {
        context.orbitDataStore.edit { it[Keys.ACCESS_PIN_HASH] = hashPin(pin) }
    }
}
