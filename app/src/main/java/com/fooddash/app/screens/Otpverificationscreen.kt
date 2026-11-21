package com.fooddash.app.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
    onVerified: (isAdmin: Boolean) -> Unit
) {
    var secondsLeft by remember { mutableStateOf(60) }

    LaunchedEffect(secondsLeft) {
        if (secondsLeft > 0) {
            delay(1000)
            secondsLeft--
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = { /* intentionally no back: must verify or sign out */ }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(horizontal = 24.dp)
                .fillMaxSize()
        ) {
            Spacer(Modifier.height(24.dp))
            Text(
                "Verify Your Email",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "We sent a verification link to your email address. Open it, then tap Verify below.",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(40.dp))

            viewModel.infoMessage?.let {
                Text(
                    it,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(16.dp))
            }

            Text(
                if (secondsLeft > 0) "Resend link in 0:${secondsLeft.toString().padStart(2, '0')}" else "Didn't receive it?",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    viewModel.clearMessages()
                    viewModel.checkEmailVerified(
                        onVerified = onVerified,
                        onNotYet = { viewModel.infoMessage = "Not verified yet. Check your inbox and tap the link first." }
                    )
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                enabled = viewModel.status != AuthStatus.LOADING
            ) {
                if (viewModel.status == AuthStatus.LOADING) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text("Verify")
                }
            }

            Spacer(Modifier.height(16.dp))
            TextButton(
                onClick = {
                    viewModel.resendVerification()
                    secondsLeft = 60
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = secondsLeft == 0
            ) {
                Text("Resend verification email")
            }
        }
    }
}