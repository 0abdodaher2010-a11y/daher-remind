package com.daher.remind.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.settingsStore by preferencesDataStore(name = "user_settings")

data class UserSettings(
    val defaultInterval: Int = 5,
    val vibration: Boolean = true,
    val darkTheme: Boolean = true,
    val language: String = "ar"
)

class SettingsRepository(private val context: Context) {
    val settings = context.settingsStore.data.map { preferences ->
        UserSettings(
            defaultInterval = preferences[intPreferencesKey("default_interval")] ?: 5,
            vibration = preferences[booleanPreferencesKey("vibration")] ?: true,
            darkTheme = preferences[booleanPreferencesKey("dark_theme")] ?: true,
            language = preferences[stringPreferencesKey("language")] ?: "ar"
        )
    }

    suspend fun setDefaultInterval(value: Int) = context.settingsStore.edit {
        it[intPreferencesKey("default_interval")] = value
    }

    suspend fun setVibration(value: Boolean) = context.settingsStore.edit {
        it[booleanPreferencesKey("vibration")] = value
    }

    suspend fun setDarkTheme(value: Boolean) = context.settingsStore.edit {
        it[booleanPreferencesKey("dark_theme")] = value
    }

    suspend fun setLanguage(value: String) = context.settingsStore.edit {
        it[stringPreferencesKey("language")] = value
    }
}
