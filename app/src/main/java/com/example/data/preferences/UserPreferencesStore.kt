package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.CartSortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.waroengkuDataStore: DataStore<Preferences> by preferencesDataStore(name = "waroengku_prefs")

class UserPreferencesStore(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("language_code")
    private val keyDarkTheme = booleanPreferencesKey("dark_theme")
    private val keyCartSortOrder = stringPreferencesKey("cart_sort_order")

    val language: Flow<AppLanguage> = context.waroengkuDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[keyLanguage])
    }

    val darkTheme: Flow<Boolean> = context.waroengkuDataStore.data.map { prefs ->
        prefs[keyDarkTheme] ?: false
    }

    val cartSortOrder: Flow<CartSortOrder> = context.waroengkuDataStore.data.map { prefs ->
        CartSortOrder.fromCode(prefs[keyCartSortOrder])
    }

    private fun cloudInitKey(uid: String) = booleanPreferencesKey("cloud_initialized_$uid")

    suspend fun isCloudInitialized(uid: String): Boolean =
        context.waroengkuDataStore.data.first()[cloudInitKey(uid)] ?: false

    suspend fun markCloudInitialized(uid: String) {
        context.waroengkuDataStore.edit { prefs ->
            prefs[cloudInitKey(uid)] = true
        }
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

    suspend fun setCartSortOrder(order: CartSortOrder) {
        context.waroengkuDataStore.edit { prefs ->
            prefs[keyCartSortOrder] = order.code
        }
    }
}
