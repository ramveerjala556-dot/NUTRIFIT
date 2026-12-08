package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nutriFitDataStore: DataStore<Preferences> by preferencesDataStore(name = "nutrifit_prefs")

class PreferencesManager(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme_preference")
        val LANGUAGE = stringPreferencesKey("preferred_language")
    }

    val themePreference: Flow<ThemePreference> = context.nutriFitDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME] ?: ThemePreference.SYSTEM.name
        enumValues<ThemePreference>().firstOrNull { it.name == raw } ?: ThemePreference.SYSTEM
    }

    val languagePreference: Flow<AppLanguage> = context.nutriFitDataStore.data.map { prefs ->
        val raw = prefs[Keys.LANGUAGE] ?: AppLanguage.EN.name
        enumValues<AppLanguage>().firstOrNull { it.name == raw } ?: AppLanguage.EN
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.nutriFitDataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setLanguagePreference(language: AppLanguage) {
        context.nutriFitDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }
}
