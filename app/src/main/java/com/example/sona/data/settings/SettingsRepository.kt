package com.example.sona.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.sona.playback.EqualizerConfig
import com.example.sona.playback.decodeBandLevels
import com.example.sona.playback.encodeBandLevels
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class SettingsRepository(
    private val context: Context,
) {
    val themePreference: Flow<ThemePreference> = context.settingsDataStore.data
        .map { preferences ->
            preferences[THEME_PREFERENCE_KEY]?.toThemePreference() ?: ThemePreference.SYSTEM
        }

    val onboardingCompleted: Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            preferences[ONBOARDING_COMPLETED_KEY] ?: false
        }

    val crossfadeSeconds: Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            (preferences[CROSSFADE_SECONDS_KEY] ?: 0).coerceIn(0, 8)
        }

    val equalizerConfig: Flow<EqualizerConfig> = context.settingsDataStore.data
        .map { preferences ->
            EqualizerConfig(
                enabled = preferences[EQ_ENABLED_KEY] ?: false,
                presetIndex = preferences[EQ_PRESET_KEY] ?: -1,
                bandLevelsMb = decodeBandLevels(preferences[EQ_BAND_LEVELS_KEY]),
                bassBoostStrength = (preferences[BASS_BOOST_STRENGTH_KEY] ?: 0).coerceIn(0, 1000),
            )
        }

    suspend fun setThemePreference(themePreference: ThemePreference) {
        context.settingsDataStore.edit { preferences ->
            preferences[THEME_PREFERENCE_KEY] = themePreference.name
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[ONBOARDING_COMPLETED_KEY] = completed
        }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[CROSSFADE_SECONDS_KEY] = seconds.coerceIn(0, 8)
        }
    }

    suspend fun setEqualizerEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[EQ_ENABLED_KEY] = enabled
        }
    }

    suspend fun setEqualizerPreset(presetIndex: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[EQ_PRESET_KEY] = presetIndex
        }
    }

    suspend fun setEqualizerBandLevels(levelsMb: List<Int>) {
        context.settingsDataStore.edit { preferences ->
            preferences[EQ_PRESET_KEY] = -1
            preferences[EQ_BAND_LEVELS_KEY] = encodeBandLevels(levelsMb)
        }
    }

    suspend fun setBassBoostStrength(strength: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[BASS_BOOST_STRENGTH_KEY] = strength.coerceIn(0, 1000)
        }
    }

    private fun String.toThemePreference(): ThemePreference = runCatching {
        ThemePreference.valueOf(this)
    }.getOrDefault(ThemePreference.SYSTEM)

    private companion object {
        val THEME_PREFERENCE_KEY = stringPreferencesKey("theme_preference")
        val ONBOARDING_COMPLETED_KEY = booleanPreferencesKey("onboarding_completed")
        val CROSSFADE_SECONDS_KEY = intPreferencesKey("crossfade_seconds")
        val EQ_ENABLED_KEY = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET_KEY = intPreferencesKey("eq_preset")
        val EQ_BAND_LEVELS_KEY = stringPreferencesKey("eq_band_levels")
        val BASS_BOOST_STRENGTH_KEY = intPreferencesKey("bass_boost_strength")
    }
}
