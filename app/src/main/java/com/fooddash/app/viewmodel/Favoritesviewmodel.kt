package com.fooddash.app.viewmodel

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.AndroidViewModel
import com.fooddash.app.model.MenuItem
import com.fooddash.app.repository.FavoritesPreferences

class FavoritesViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = FavoritesPreferences(application)

    val favoriteIds = mutableStateListOf<String>().also { list ->
        list.addAll(prefs.loadFavorites())
    }

    fun isFavorite(itemId: String): Boolean = favoriteIds.contains(itemId)

    fun toggleFavorite(itemId: String) {
        if (favoriteIds.contains(itemId)) {
            favoriteIds.remove(itemId)
        } else {
            favoriteIds.add(itemId)
        }
        prefs.saveFavorites(favoriteIds.toList())
    }

    fun favoriteItems(allItems: List<MenuItem>): List<MenuItem> =
        allItems.filter { favoriteIds.contains(it.id) }
}