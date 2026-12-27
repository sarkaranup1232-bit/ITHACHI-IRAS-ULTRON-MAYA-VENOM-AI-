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

data class OrbitSettings(
    val visualMode: CoreVisualMode = CoreVisualMode.ITACHI,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.88f,
    val autoSpeakTts: Boolean = true,
    val elevenLabsPreferred: Boolean = false,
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
    val strictCloudVoiceOnly: Boolean = true
)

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
            elevenLabsPreferred = prefs[Keys.ELEVEN_LABS] ?: false,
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
            strictCloudVoiceOnly = prefs[Keys.STRICT_CLOUD_VOICE] ?: true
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
}
