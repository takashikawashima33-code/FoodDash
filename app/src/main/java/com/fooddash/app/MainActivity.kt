package com.fooddash.app

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge          // ← ADD THIS IMPORT
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.fooddash.app.navigation.FoodDashNavGraph
import com.fooddash.app.ui.theme.FoodDashTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()                         // ← ADD THIS LINE

        setContent {
            val context = androidx.compose.ui.platform.LocalContext.current
            val prefs = remember {
                context.getSharedPreferences("fooddash_theme_prefs", Context.MODE_PRIVATE)
            }
            var currentTheme by remember {
                mutableStateOf(
                    prefs.getString("theme_preference", "System Default") ?: "System Default"
                )
            }

            // Listen for theme changes from SettingsScreen instantly
            DisposableEffect(Unit) {
                val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                    if (key == "theme_preference") {
                        currentTheme =
                            prefs.getString("theme_preference", "System Default") ?: "System Default"
                    }
                }
                prefs.registerOnSharedPreferenceChangeListener(listener)
                onDispose {
                    prefs.unregisterOnSharedPreferenceChangeListener(listener)
                }
            }

            FoodDashTheme(themePreference = currentTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    FoodDashNavGraph()
                }
            }
        }
    }
}