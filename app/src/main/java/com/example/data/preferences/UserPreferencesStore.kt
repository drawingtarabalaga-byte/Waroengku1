package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.waroengkuDataStore: DataStore<Preferences> by preferencesDataStore(name = "waroengku_prefs")

class UserPreferencesStore(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("language_code")
    private val keyDarkTheme = booleanPreferencesKey("dark_theme")
    private val keyLoggedIn = booleanPreferencesKey("is_logged_in")
    private val keyCatalogSeededV1 = booleanPreferencesKey("default_catalog_seeded_v1")

    val language: Flow<AppLanguage> = context.waroengkuDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[keyLanguage])
    }

    val darkTheme: Flow<Boolean> = context.waroengkuDataStore.data.map { prefs ->
        prefs[keyDarkTheme] ?: false
    }

    val isLoggedIn: Flow<Boolean> = context.waroengkuDataStore.data.map { prefs ->
        prefs[keyLoggedIn] ?: false
    }

    val isDefaultCatalogSeededV1: Flow<Boolean> = context.waroengkuDataStore.data.map { prefs ->
        prefs[keyCatalogSeededV1] ?: false
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.waroengkuDataStore.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.waroengkuDataStore.edit { prefs ->
            prefs[keyDarkTheme] = enabled
        }
    }

    suspend fun setLoggedIn(loggedIn: Boolean) {
        context.waroengkuDataStore.edit { prefs ->
            prefs[keyLoggedIn] = loggedIn
        }
    }

    suspend fun markDefaultCatalogSeededV1() {
        context.waroengkuDataStore.edit { prefs ->
            prefs[keyCatalogSeededV1] = true
        }
    }
}
