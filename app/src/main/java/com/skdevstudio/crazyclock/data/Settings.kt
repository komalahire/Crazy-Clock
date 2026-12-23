package com.skdevstudio.crazyclock.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** App appearance: follow the phone, or always light / always dark. */
enum class ThemeMode(val title: String) { AUTO("Auto"), LIGHT("Light"), DARK("Dark") }

/** Choices made during onboarding; used as defaults for new alarms. */
data class Settings(
    val onboarded: Boolean = false,
    val sound: String = AlarmSound.DEFAULT.id,
    val volume: Float = AlarmSound.DEFAULT_VOLUME,
    val exercise: Exercise = Exercise.SQUATS,
)

class SettingsRepository(context: Context) {

    private val store = context.applicationContext.dataStore
    private val onboardedKey = booleanPreferencesKey("onboarded")
    private val soundKey = stringPreferencesKey("default_sound")
    private val volumeKey = floatPreferencesKey("default_volume")
    private val exerciseKey = stringPreferencesKey("default_exercise")
    private val themeKey = stringPreferencesKey("theme_mode")

    val themeMode: Flow<ThemeMode> = store.data.map { p ->
        p[themeKey]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[themeKey] = mode.name }
    }

    val settings: Flow<Settings> = store.data.map { p ->
        Settings(
            onboarded = p[onboardedKey] ?: false,
            sound = p[soundKey] ?: AlarmSound.DEFAULT.id,
            volume = p[volumeKey] ?: AlarmSound.DEFAULT_VOLUME,
            exercise = p[exerciseKey]?.let { runCatching { Exercise.valueOf(it) }.getOrNull() } ?: Exercise.SQUATS,
        )
    }

    suspend fun completeOnboarding(sound: String, volume: Float, exercise: Exercise) {
        store.edit {
            it[soundKey] = sound
            it[volumeKey] = volume
            it[exerciseKey] = exercise.name
            it[onboardedKey] = true
        }
    }
}
