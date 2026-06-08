package com.example.smartcctv.app.ui.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aveksha_theme"
)

object ThemePreference {
    private val THEME_KEY = intPreferencesKey("theme_mode")
    
    // 0 = system, 1 = light, 2 = dark
    suspend fun setTheme(context: Context, mode: Int) {
        context.themeDataStore.edit { preferences ->
            preferences[THEME_KEY] = mode
        }
    }

    fun getTheme(context: Context): Flow<Int> =
        context.themeDataStore.data
            .catch { exception ->
                emit(emptyPreferences())
            }
            .map { preferences ->
                preferences[THEME_KEY] ?: 0
            }
}
