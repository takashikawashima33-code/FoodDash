package com.fooddash.app.viewmodel

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel

class ThemeViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("fooddash_theme_prefs", Context.MODE_PRIVATE)

    var selectedTheme by mutableStateOf("System Default")
        private set

    init {
        selectedTheme = prefs.getString("theme_preference", "System Default") ?: "System Default"
    }

    fun setTheme(theme: String) {
        selectedTheme = theme
        prefs.edit().putString("theme_preference", theme).apply()
    }
}