package com.example.ui.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "voxstudio_theme_prefs"
)

private val SELECTED_THEME_KEY = stringPreferencesKey("selected_studio_theme")

object ThemePreferences {
    fun observeSelectedTheme(context: Context): Flow<StudioThemeOption> {
        return context.themeDataStore.data.map { prefs ->
            StudioThemeOption.fromKey(prefs[SELECTED_THEME_KEY])
        }
    }

    suspend fun saveSelectedTheme(context: Context, option: StudioThemeOption) {
        context.themeDataStore.edit { prefs ->
            prefs[SELECTED_THEME_KEY] = option.key
        }
    }
}
