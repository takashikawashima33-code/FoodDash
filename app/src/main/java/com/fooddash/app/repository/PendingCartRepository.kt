package com.fooddash.app.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pendingCartDataStore: DataStore<Preferences> by preferencesDataStore(name = "pending_cart_prefs")

data class PendingCartIntent(val itemId: String, val quantity: Int)

class PendingCartRepository(private val context: Context) {

    private val itemIdKey = stringPreferencesKey("pending_item_id")
    private val quantityKey = intPreferencesKey("pending_quantity")

    val pendingIntent: Flow<PendingCartIntent?> = context.pendingCartDataStore.data
        .map { preferences ->
            val id = preferences[itemIdKey]
            val qty = preferences[quantityKey] ?: 1
            if (!id.isNullOrBlank()) {
                PendingCartIntent(id, qty)
            } else {
                null
            }
        }

    suspend fun save(itemId: String, quantity: Int = 1) {
        context.pendingCartDataStore.edit { preferences ->
            preferences[itemIdKey] = itemId
            preferences[quantityKey] = quantity
        }
    }

    suspend fun clear() {
        context.pendingCartDataStore.edit { preferences ->
            preferences.remove(itemIdKey)
            preferences.remove(quantityKey)
        }
    }
}