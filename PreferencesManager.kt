package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.officePrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "master_printers_prefs"
)

data class AppPreferences(
    val darkMode: Boolean = false,
    val bgMusicEnabled: Boolean = false, // Strictly OFF by default
    val clickSfxEnabled: Boolean = false
)

class PreferencesManager(private val context: Context) {
    private val dataStore = context.applicationContext.officePrefsDataStore

    val preferencesFlow: Flow<AppPreferences> = dataStore.data.map { prefs ->
        AppPreferences(
            darkMode = prefs[KEY_DARK_MODE] ?: false,
            bgMusicEnabled = prefs[KEY_BG_MUSIC] ?: false,
            clickSfxEnabled = prefs[KEY_CLICK_SFX] ?: false
        )
    }

    suspend fun setDarkMode(enabled: Boolean) {
        dataStore.edit { it[KEY_DARK_MODE] = enabled }
    }

    suspend fun setBgMusicEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_BG_MUSIC] = enabled }
    }

    suspend fun setClickSfxEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_CLICK_SFX] = enabled }
    }

    private companion object {
        val KEY_DARK_MODE = booleanPreferencesKey("dark_mode")
        val KEY_BG_MUSIC = booleanPreferencesKey("bg_music_enabled")
        val KEY_CLICK_SFX = booleanPreferencesKey("click_sfx_enabled")
    }
}
