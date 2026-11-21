package com.fooddash.app.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "landing_preferences")

class LandingPreferences(private val context: Context) {

    private val hasSeenLandingKey = booleanPreferencesKey("has_seen_landing")

    val hasSeenLanding: Flow<Boolean> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[hasSeenLandingKey] ?: false
        }

    suspend fun setSeen(seen: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[hasSeenLandingKey] = seen
        }
    }
}