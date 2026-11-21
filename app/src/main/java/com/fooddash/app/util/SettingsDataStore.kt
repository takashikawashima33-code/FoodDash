package com.fooddash.app.util

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.settingsDataStore by preferencesDataStore(name = "fooddash_settings")

class SettingsDataStore(private val context: Context) {
    companion object {
        val DARK_MODE_KEY = intPreferencesKey("dark_mode")
        val NOTIF_ORDER_KEY = booleanPreferencesKey("notif_order")
        val NOTIF_MENU_KEY = booleanPreferencesKey("notif_menu")
        val NOTIF_SOUND_KEY = booleanPreferencesKey("notif_sound")
    }

    val darkModeFlow: Flow<Int> = context.settingsDataStore.data.map { prefs ->
        prefs[DARK_MODE_KEY] ?: androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    }

    val notifOrderFlow: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[NOTIF_ORDER_KEY] ?: true
    }

    val notifMenuFlow: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[NOTIF_MENU_KEY] ?: true
    }

    val notifSoundFlow: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[NOTIF_SOUND_KEY] ?: true
    }

    suspend fun saveDarkMode(mode: Int) {
        context.settingsDataStore.edit { prefs -> prefs[DARK_MODE_KEY] = mode }
    }

    suspend fun saveNotifOrder(enabled: Boolean) {
        context.settingsDataStore.edit { prefs -> prefs[NOTIF_ORDER_KEY] = enabled }
    }

    suspend fun saveNotifMenu(enabled: Boolean) {
        context.settingsDataStore.edit { prefs -> prefs[NOTIF_MENU_KEY] = enabled }
    }

    suspend fun saveNotifSound(enabled: Boolean) {
        context.settingsDataStore.edit { prefs -> prefs[NOTIF_SOUND_KEY] = enabled }
    }
}