package com.fooddash.app.screens.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.LocalPizza
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.ui.theme.Brown50
import com.fooddash.app.ui.theme.Brown90
import com.fooddash.app.ui.theme.Cream20
import com.fooddash.app.ui.theme.Orange60
import com.fooddash.app.ui.theme.OrangeLight

@Composable
fun LoginHeader(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "floating_bg_anim")

    val floatY1 by infiniteTransition.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float1"
    )

    val floatY2 by infiniteTransition.animateFloat(
        initialValue = 12f,
        targetValue = -12f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float2"
    )

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.38f)
            .background(Cream20),
        contentAlignment = Alignment.Center
    ) {
        // Floating Decorative Background Icons
        Box(modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = Icons.Default.LocalPizza,
                contentDescription = null,
                tint = Orange60.copy(alpha = 0.25f),
                modifier = Modifier
                    .size(38.dp)
                    .offset(x = 35.dp, y = (40 + floatY1).dp)
            )
            Icon(
                imageVector = Icons.Default.DeliveryDining,
                contentDescription = null,
                tint = Orange60.copy(alpha = 0.3f),
                modifier = Modifier
                    .size(46.dp)
                    .align(Alignment.TopEnd)
                    .offset(x = (-30).dp, y = (35 + floatY2).dp)
            )
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = Color(0xFFE53935).copy(alpha = 0.3f),
                modifier = Modifier
                    .size(32.dp)
                    .align(Alignment.BottomStart)
                    .offset(x = 50.dp, y = (-35 + floatY2).dp)
            )
            Icon(
                imageVector = Icons.Default.Restaurant,
                contentDescription = null,
                tint = Brown50.copy(alpha = 0.25f),
                modifier = Modifier
                    .size(36.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = (-45).dp, y = (-40 + floatY1).dp)
            )
        }

        // Animated Logo & Title
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                initialOffsetY = { -it },
                animationSpec = tween(durationMillis = 500)
            ) + fadeIn(animationSpec = tween(500))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(OrangeLight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Fastfood,
                        contentDescription = "FoodDash Logo",
                        tint = Orange60,
                        modifier = Modifier.size(42.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "FoodDash",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Brown90
                )
            }
        }
    }
}