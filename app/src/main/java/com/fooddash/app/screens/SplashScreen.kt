package com.fooddash.app.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.fooddash.app.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

// ── Brand colors pulled from the logo ────────────────────────────────────────
private val SplashBg       = Color(0xFFFFF3E6)   // warm cream background
private val SplashOrange   = Color(0xFFF4820A)   // main orange
private val SplashOrangeD  = Color(0xFFE65100)   // deep orange (logo outline)
private val SplashSubtext  = Color(0xFFB85C1A)   // muted warm brown

@Composable
fun SplashScreen(
    onNavigateToLanding: () -> Unit,
    onNavigateToHome: () -> Unit,
    onNavigateToAdmin: () -> Unit
) {
    val context = LocalContext.current

    // Pre-cache all menu item images into memory & disk cache during splash launch
    LaunchedEffect(Unit) {
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = FirebaseFirestore.getInstance()
                val snap = db.collection("menuItems").get().await()
                val imageLoader = Coil.imageLoader(context)
                for (doc in snap.documents) {
                    val url = doc.getString("imageUrl")
                    if (!url.isNullOrBlank()) {
                        val request = ImageRequest.Builder(context)
                            .data(url)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .build()
                        imageLoader.enqueue(request)
                    }
                }
            } catch (_: Exception) {}
        }
    }
    // ── Animation states ──────────────────────────────────────────────────────

    // 1. Glow ring behind the logo — fades in first
    val glowAlpha = remember { Animatable(0f) }

    // 2. Logo scale — springs up from 0
    val logoScale = remember { Animatable(0f) }

    // 3. Logo alpha — fades in with scale
    val logoAlpha = remember { Animatable(0f) }

    // 4. Tagline / text — slides up after logo settles
    val textOffsetY = remember { Animatable(40f) }
    val textAlpha   = remember { Animatable(0f) }

    // 5. Persistent glow pulse on the logo after it appears
    val glowPulse = rememberInfiniteTransition(label = "glow_pulse")
    val pulseScale by glowPulse.animateFloat(
        initialValue = 0.95f,
        targetValue  = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    // 6. Whole screen slides up and fades out before nav
    val screenOffsetY = remember { Animatable(0f) }
    val screenAlpha   = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // Step 1: glow ring fades in
        glowAlpha.animateTo(1f, animationSpec = tween(400))

        // Step 2: logo bounces in
        logoAlpha.animateTo(1f, animationSpec = tween(200))
        logoScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness    = Spring.StiffnessMediumLow
            )
        )

        delay(200)

        // Step 3: text slides up
        textOffsetY.animateTo(
            targetValue  = 0f,
            animationSpec = tween(380, easing = FastOutSlowInEasing)
        )
        textAlpha.animateTo(1f, animationSpec = tween(380))

        // Hold for reading
        delay(1200)

        // Step 4: exit — screen slides up + fades
        screenOffsetY.animateTo(
            targetValue  = -120f,
            animationSpec = tween(380, easing = FastOutSlowInEasing)
        )
        screenAlpha.animateTo(0f, animationSpec = tween(300))

        // ── Auth routing ──────────────────────────────────────────────────────
        try {
            val auth = FirebaseAuth.getInstance()
            val initialUser = auth.currentUser
            if (initialUser != null) {
                try {
                    initialUser.reload().await()
                } catch (_: Exception) {
                }

                val freshUser = auth.currentUser ?: initialUser
                val userDoc = FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(freshUser.uid)
                    .get()
                    .await()

                val role = userDoc.getString("role")?.trim().orEmpty()
                if (role.equals("Admin", ignoreCase = true)) {
                    onNavigateToAdmin()
                } else {
                    onNavigateToHome()
                }
            } else {
                onNavigateToLanding()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            onNavigateToLanding()
        }
    }

    // ── Root ──────────────────────────────────────────────────────────────────
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFF8F0),   // warm white center
                        SplashBg            // cream edge
                    )
                )
            )
            .offset(y = screenOffsetY.value.dp)
            .alpha(screenAlpha.value),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {

            // ── Logo area ─────────────────────────────────────────────────────
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(260.dp)
            ) {
                // Outer soft glow ring (blurred, pulsing)
                Box(
                    modifier = Modifier
                        .size(240.dp * pulseScale)
                        .clip(RoundedCornerShape(percent = 30))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    SplashOrange.copy(alpha = 0.18f * glowAlpha.value),
                                    Color.Transparent
                                )
                            )
                        )
                        .blur(24.dp)
                )

                // Middle glow ring
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .clip(RoundedCornerShape(percent = 28))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    SplashOrange.copy(alpha = 0.10f * glowAlpha.value),
                                    Color.Transparent
                                )
                            )
                        )
                        .alpha(glowAlpha.value)
                )

                // Logo image — bounces in with spring
                Image(
                    painter = painterResource(id = R.drawable.logo1),
                    contentDescription = "FoodDash Logo",
                    modifier = Modifier
                        .size(200.dp)
                        .scale(logoScale.value)
                        .alpha(logoAlpha.value)
                )
            }

            Spacer(Modifier.height(28.dp))

            // ── App name + tagline ────────────────────────────────────────────
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .offset(y = textOffsetY.value.dp)
                    .alpha(textAlpha.value)
            ) {
                Text(
                    text = "FoodDash",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = SplashOrangeD,
                    letterSpacing = 0.5.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Your Campus Food, Simplified",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = SplashSubtext,
                    textAlign = TextAlign.Center,
                    letterSpacing = 0.3.sp
                )
            }

            Spacer(Modifier.height(60.dp))

            // ── Loading dots (animates at the bottom while auth resolves) ────
            LoadingDots(alpha = textAlpha.value)
        }
    }
}

// ── Animated loading dots ─────────────────────────────────────────────────────
@Composable
private fun LoadingDots(alpha: Float) {
    val infiniteTransition = rememberInfiniteTransition(label = "dots")

    // Each dot staggers by 180 ms
    val delays = listOf(0, 180, 360)
    val scales = delays.map { delayMs ->
        infiniteTransition.animateFloat(
            initialValue = 0.5f,
            targetValue  = 1f,
            animationSpec = infiniteRepeatable(
                animation    = tween(540, delayMillis = delayMs, easing = FastOutSlowInEasing),
                repeatMode   = RepeatMode.Reverse
            ),
            label = "dot_$delayMs"
        )
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.alpha(alpha)
    ) {
        scales.forEach { scaleAnim ->
            val s by scaleAnim
            Box(
                modifier = Modifier
                    .size(8.dp * s)
                    .clip(CircleShape)
                    .background(SplashOrange.copy(alpha = 0.6f * s))
            )
        }
    }
}