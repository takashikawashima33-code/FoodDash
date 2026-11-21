package com.fooddash.app.ui.theme


import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color


private val FoodDashLightColorScheme = lightColorScheme(
    primary = Orange60,
    onPrimary = Color.White,
    primaryContainer = Cream20,
    onPrimaryContainer = Brown90,
    secondary = Orange60,
    onSecondary = Color.White,
    background = Cream10,
    onBackground = Brown90,
    surface = Color.White,
    onSurface = Brown90,
    surfaceVariant = Cream20,
    onSurfaceVariant = Brown50,
    outline = CreamBorder,
    error = StatusCancelled,
    onError = Color.White
)


private val FoodDashDarkColorScheme = darkColorScheme(
    primary = Orange60,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF3E2723),
    onPrimaryContainer = Cream10,
    secondary = Orange60,
    onSecondary = Color.Black,
    background = Color(0xFF121212),
    onBackground = Color(0xFFE0E0E0),
    surface = Color(0xFF1E1E1E),
    onSurface = Color(0xFFE0E0E0),
    surfaceVariant = Color(0xFF2C2C2C),
    onSurfaceVariant = Color(0xFFA0A0A0),
    outline = Color(0xFF444444),
    error = StatusCancelled,
    onError = Color.White
)


@Composable
fun FoodDashTheme(
    themePreference: String = "System Default",
    content: @Composable () -> Unit
) {
    val darkTheme = when (themePreference) {
        "Light" -> false
        "Dark" -> true
        else -> isSystemInDarkTheme()
    }


    val colorScheme = if (darkTheme) FoodDashDarkColorScheme else FoodDashLightColorScheme


    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        content = content
    )
}
