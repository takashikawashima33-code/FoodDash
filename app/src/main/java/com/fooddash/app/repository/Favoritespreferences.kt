package com.fooddash.app.repository

import android.content.Context

class FavoritesPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("fooddash_favorites", Context.MODE_PRIVATE)

    fun saveFavorites(ids: List<String>) {
        prefs.edit().putString("favorite_ids", ids.joinToString(",")).apply()
    }

    fun loadFavorites(): List<String> {
        val saved = prefs.getString("favorite_ids", "") ?: return emptyList()
        return if (saved.isBlank()) emptyList() else saved.split(",")
    }
}