package com.fooddash.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.viewmodel.AuthStatus
import com.fooddash.app.viewmodel.AuthViewModel
import kotlinx.coroutines.delay

/**
 * Wireframe 5 shows a 6-digit code grid. Firebase Auth's free email flow
 * verifies via a clickable link in the inbox rather than a typed numeric
 * code (a true SMS/email OTP needs a paid provider like Firebase Phone
 * Auth or a third-party service). This screen keeps the same look and
 * UX intent: tell the user to check their inbox, let them tap "Verify"
 * to re-check their status, and offer a resend with a countdown.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtpVerificationScreen(
    viewModel: AuthViewModel,
    onVerified: (isAdmin: Boolean) -> Unit,
    onBackToLogin: () -> Unit = {}
) {
    var secondsLeft by remember { mutableIntStateOf(60) }

    val screenBg = Color(0xFFFBF5EE)
    val surfaceWhite = Color(0xFFFFFFFF)
    val brandOrange = Color(0xFFE95322)
    val badgeBg = Color(0xFFFFEFE6)
    val textDark = Color(0xFF1F1F1F)
    val textMuted = Color(0xFF6B6560)

    LaunchedEffect(secondsLeft) {
        if (secondsLeft > 0) {
            delay(1000)
            secondsLeft--
        }
    }

    Scaffold(
        containerColor = screenBg,
        topBar = {
            TopAppBar(
                title = {},
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBackToLogin,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(surfaceWhite)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Login",
                            tint = textDark
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(horizontal = 24.dp)
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.MarkEmailUnread,
                    contentDescription = null,
                    tint = brandOrange,
                    modifier = Modifier.size(40.dp)
                )
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = "Verify Your Email",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = textDark,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = "We sent a verification link to your email address. Open it in your inbox or spam folder, then tap Verify below.",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            val statusMessage = viewModel.errorMessage ?: viewModel.infoMessage
            statusMessage?.let { message ->
                Spacer(Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = surfaceWhite,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = message,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = brandOrange,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            Button(
                onClick = {
                    viewModel.clearMessages()
                    viewModel.checkEmailVerified(
                        onVerified = onVerified,
                        onNotYet = {
                            if (viewModel.errorMessage == null) {
                                viewModel.infoMessage = "Not verified yet. Check your inbox and tap the link first."
                            }
                        }
                    )
                },
                enabled = viewModel.status != AuthStatus.LOADING,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = brandOrange,
                    contentColor = Color.White,
                    disabledContainerColor = brandOrange.copy(alpha = 0.55f),
                    disabledContentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (viewModel.status == AuthStatus.LOADING) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Verify",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            if (secondsLeft > 0) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = surfaceWhite
                ) {
                    Text(
                        text = "Resend link in 0:${secondsLeft.toString().padStart(2, '0')}",
                        fontSize = 13.sp,
                        color = textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            } else {
                TextButton(
                    onClick = {
                        viewModel.clearMessages()
                        viewModel.resendVerification()
                        secondsLeft = 60
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Resend verification email",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = brandOrange
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}