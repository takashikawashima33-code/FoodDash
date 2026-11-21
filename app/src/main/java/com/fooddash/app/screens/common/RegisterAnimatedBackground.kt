package com.fooddash.app.screens.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.DinnerDining
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Icecream
import androidx.compose.material.icons.filled.LocalPizza
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fooddash.app.ui.theme.Cream10
import com.fooddash.app.ui.theme.Orange60
import com.fooddash.app.ui.theme.OrangeLight

@Composable
fun RegisterAnimatedBackground(content: @Composable () -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "RichRegisterBackgroundAnimation")

    // Vibrant background color palette
    val warmOrangeGlow = Orange60.copy(alpha = 0.45f)
    val amberYellowGlow = Color(0xFFFFB300).copy(alpha = 0.35f)
    val coralGlow = Color(0xFFFF5722).copy(alpha = 0.30f)
    val vibrantIconTint = Orange60.copy(alpha = 0.55f)

    // Dynamic animation parameters
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    val floatY1 by infiniteTransition.animateFloat(
        initialValue = -25f,
        targetValue = 25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatY1"
    )

    val floatY2 by infiniteTransition.animateFloat(
        initialValue = 20f,
        targetValue = -30f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatY2"
    )

    val floatX1 by infiniteTransition.animateFloat(
        initialValue = -18f,
        targetValue = 18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatX1"
    )

    val rotationContinuous by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotationContinuous"
    )

    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.40f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Cream10,
                        OrangeLight.copy(alpha = 0.6f),
                        Cream10
                    )
                )
            )
    ) {
        // High-contrast glowing ambient light dynamic blobs
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .blur(50.dp)
        ) {
            // Top-Right Orange Energy Orb
            drawCircle(
                color = warmOrangeGlow,
                radius = 380f * pulseScale,
                center = Offset(size.width * 0.85f + floatX1 * 2, size.height * 0.18f + floatY1 * 2)
            )
            // Left Amber Yellow Warm Glow
            drawCircle(
                color = amberYellowGlow,
                radius = 420f * (2.1f - pulseScale),
                center = Offset(size.width * 0.15f + floatX1 * 3, size.height * 0.45f + floatY2 * 2)
            )
            // Bottom Coral Flame Accent
            drawCircle(
                color = coralGlow,
                radius = 360f * pulseScale,
                center = Offset(size.width * 0.70f + floatY2 * 2, size.height * 0.82f + floatY1 * 3)
            )
        }

        // Vibrant Floating Food Elements
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(pulseAlpha)
        ) {
            // Floating Pizza Top Left
            Icon(
                imageVector = Icons.Filled.LocalPizza,
                contentDescription = null,
                tint = vibrantIconTint,
                modifier = Modifier
                    .size(54.dp)
                    .align(Alignment.TopStart)
                    .offset(x = 20.dp, y = 60.dp + floatY1.dp)
                    .rotate(rotationContinuous)
                    .scale(pulseScale * 0.9f)
            )

            // Floating Burger Top Right
            Icon(
                imageVector = Icons.Filled.Fastfood,
                contentDescription = null,
                tint = vibrantIconTint,
                modifier = Modifier
                    .size(50.dp)
                    .align(Alignment.TopEnd)
                    .offset(x = (-24).dp, y = 110.dp + floatY2.dp)
                    .rotate(-rotationContinuous)
            )

            // Floating Ice Cream Mid Left
            Icon(
                imageVector = Icons.Filled.Icecream,
                contentDescription = null,
                tint = vibrantIconTint,
                modifier = Modifier
                    .size(48.dp)
                    .align(Alignment.CenterStart)
                    .offset(x = 12.dp, y = (-40).dp + floatY2.dp + floatX1.dp)
                    .rotate(floatY1 * 1.5f)
            )

            // Floating Croissant Mid Right
            Icon(
                imageVector = Icons.Filled.BakeryDining,
                contentDescription = null,
                tint = vibrantIconTint,
                modifier = Modifier
                    .size(52.dp)
                    .align(Alignment.CenterEnd)
                    .offset(x = (-16).dp, y = 60.dp + floatY1.dp)
                    .rotate(rotationContinuous * 0.6f)
            )

            // Floating Dinner Plate Bottom Left
            Icon(
                imageVector = Icons.Filled.DinnerDining,
                contentDescription = null,
                tint = vibrantIconTint,
                modifier = Modifier
                    .size(46.dp)
                    .align(Alignment.BottomStart)
                    .offset(x = 32.dp, y = (-110).dp + floatY2.dp)
                    .rotate(-rotationContinuous * 0.8f)
            )

            // Floating Utensils Bottom Right
            Icon(
                imageVector = Icons.Filled.Restaurant,
                contentDescription = null,
                tint = vibrantIconTint,
                modifier = Modifier
                    .size(48.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = (-28).dp, y = (-70).dp + floatY1.dp)
                    .rotate(rotationContinuous)
            )
        }

        // Main Screen UI content
        content()
    }
}