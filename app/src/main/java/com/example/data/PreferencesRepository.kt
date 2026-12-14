package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ChanakyaThemePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.chanakyaDataStore: DataStore<Preferences> by preferencesDataStore(name = "chanakya_prefs")

data class ChanakyaSettings(
    val selectedGreeting: String = DEFAULT_GREETING,
    val customGreetings: List<String> = PRESET_GREETINGS,
    val themePreset: ChanakyaThemePreset = ChanakyaThemePreset.AMOLED_COBALT_VIOLET,
    val continuousSessionSeconds: Int = 14,
    val wakeWordEnabled: Boolean = true,
    val autoRecoverAudioFocus: Boolean = true,
    val cloudEscalationAllowed: Boolean = false,
    val reelsShortsShieldEnabled: Boolean = true,
    val adultFilterEnabled: Boolean = true,
    val krishnaFocusOverlayEnabled: Boolean = true,
    val dailyJeeGoalMinutes: Int = 240,
    val speechLanguageMode: String = "HINGLISH_AUTO" // "HINGLISH_AUTO", "HI_IN", "EN_IN"
) {
    companion object {
        const val DEFAULT_GREETING = "Hello sir, toh shuruaat kis se karein?"
        val PRESET_GREETINGS = listOf(
            "Hello sir, toh shuruaat kis se karein?",
            "Hello boss, main aapki kaise madad karu?",
            "Hey boss, iss nachiz ko kaise yaad kiya?"
        )
    }
}

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val GREETING = stringPreferencesKey("selected_greeting")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val CONTINUOUS_SECONDS = intPreferencesKey("continuous_session_seconds")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val AUTO_RECOVER_AUDIO = booleanPreferencesKey("auto_recover_audio")
        val CLOUD_ALLOWED = booleanPreferencesKey("cloud_escalation_allowed")
        val REELS_SHIELD = booleanPreferencesKey("reels_shorts_shield")
        val ADULT_FILTER = booleanPreferencesKey("adult_filter_enabled")
        val KRISHNA_OVERLAY = booleanPreferencesKey("krishna_overlay_enabled")
        val JEE_GOAL_MIN = intPreferencesKey("daily_jee_goal_minutes")
        val SPEECH_LANG = stringPreferencesKey("speech_language_mode")
    }

    val settingsFlow: Flow<ChanakyaSettings> = context.chanakyaDataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME_PRESET] ?: ChanakyaThemePreset.AMOLED_COBALT_VIOLET.name
        val theme = ChanakyaThemePreset.entries.firstOrNull { it.name == themeName }
            ?: ChanakyaThemePreset.AMOLED_COBALT_VIOLET

        ChanakyaSettings(
            selectedGreeting = prefs[Keys.GREETING] ?: ChanakyaSettings.DEFAULT_GREETING,
            themePreset = theme,
            continuousSessionSeconds = prefs[Keys.CONTINUOUS_SECONDS] ?: 14,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: true,
            autoRecoverAudioFocus = prefs[Keys.AUTO_RECOVER_AUDIO] ?: true,
            cloudEscalationAllowed = prefs[Keys.CLOUD_ALLOWED] ?: false,
            reelsShortsShieldEnabled = prefs[Keys.REELS_SHIELD] ?: true,
            adultFilterEnabled = prefs[Keys.ADULT_FILTER] ?: true,
            krishnaFocusOverlayEnabled = prefs[Keys.KRISHNA_OVERLAY] ?: true,
            dailyJeeGoalMinutes = prefs[Keys.JEE_GOAL_MIN] ?: 240,
            speechLanguageMode = prefs[Keys.SPEECH_LANG] ?: "HINGLISH_AUTO"
        )
    }

    suspend fun updateGreeting(greeting: String) {
        context.chanakyaDataStore.edit { it[Keys.GREETING] = greeting.trim().ifBlank { ChanakyaSettings.DEFAULT_GREETING } }
    }

    suspend fun updateTheme(preset: ChanakyaThemePreset) {
        context.chanakyaDataStore.edit { it[Keys.THEME_PRESET] = preset.name }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.chanakyaDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setReelsShortsShield(enabled: Boolean) {
        context.chanakyaDataStore.edit { it[Keys.REELS_SHIELD] = enabled }
    }

    suspend fun setAdultFilter(enabled: Boolean) {
        context.chanakyaDataStore.edit { it[Keys.ADULT_FILTER] = enabled }
    }

    suspend fun setKrishnaOverlay(enabled: Boolean) {
        context.chanakyaDataStore.edit { it[Keys.KRISHNA_OVERLAY] = enabled }
    }

    suspend fun setCloudEscalationAllowed(enabled: Boolean) {
        context.chanakyaDataStore.edit { it[Keys.CLOUD_ALLOWED] = enabled }
    }

    suspend fun setSpeechLanguageMode(mode: String) {
        context.chanakyaDataStore.edit { it[Keys.SPEECH_LANG] = mode }
    }

    suspend fun setDailyJeeGoalMinutes(minutes: Int) {
        context.chanakyaDataStore.edit { it[Keys.JEE_GOAL_MIN] = minutes.coerceIn(30, 720) }
    }
}
