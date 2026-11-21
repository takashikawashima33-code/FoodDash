package com.fooddash.app.screens.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.screens.admin.components.*
import com.google.firebase.auth.FirebaseAuth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminMoreScreen(
    onAdminApprovalsClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onLogout: () -> Unit,
    onTabSelected: (AdminTab) -> Unit
) {
    var showLogoutDialog by remember { mutableStateOf(false) }

    // Dynamically retrieve the current Firebase Auth user details including photoUrl
    val currentUser = FirebaseAuth.getInstance().currentUser
    val adminName = currentUser?.displayName.takeIf { !it.isNullOrBlank() } ?: "Administrator"
    val adminEmail = currentUser?.email.takeIf { !it.isNullOrBlank() } ?: "admin@fooddash.com"
    val adminPhotoUrl = currentUser?.photoUrl?.toString()

    // Logout Confirmation Dialog
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = CardSurfaceColor,
            title = {
                Text(
                    text = "Log Out",
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to log out?",
                    color = TextMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Log Out", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel", color = TextMuted, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    Scaffold(
        bottomBar = {
            AdminBottomBar(current = AdminTab.MORE, onTabSelected = onTabSelected)
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            // Header Section
            Text(
                text = "More Options",
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = TextDark
            )
            Text(
                text = "Account preferences & administration settings",
                fontSize = 13.sp,
                color = TextMuted,
                modifier = Modifier.padding(bottom = 20.dp)
            )

            // Admin Profile Card Header (Dynamic Name, Email & Photo)
            AdminProfileCard(
                adminName = adminName,
                adminEmail = adminEmail,
                adminPhotoUrl = adminPhotoUrl
            )

            Spacer(modifier = Modifier.height(24.dp))

            // --- Messages & Approvals Section ---
            Text(
                text = "MESSAGES & APPROVALS",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextMuted,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CardSurfaceColor,
                border = androidx.compose.foundation.BorderStroke(1.dp, CardBorderColor)
            ) {
                Column {
                    MoreMenuItem(
                        icon = Icons.Default.MarkEmailUnread,
                        iconBgColor = PrimaryOrange.copy(alpha = 0.15f),
                        iconTint = PrimaryOrange,
                        title = "Admin Approvals & Messages",
                        subtitle = "Review pending requests & notifications",
                        onClick = onAdminApprovalsClick
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // --- Preferences Section ---
            Text(
                text = "PREFERENCES",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextMuted,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CardSurfaceColor,
                border = androidx.compose.foundation.BorderStroke(1.dp, CardBorderColor)
            ) {
                Column {
                    MoreMenuItem(
                        icon = Icons.Default.Settings,
                        iconBgColor = Color(0xFF1A73E8).copy(alpha = 0.15f),
                        iconTint = Color(0xFF1A73E8),
                        title = "Settings",
                        subtitle = "App configuration & system preferences",
                        onClick = onSettingsClick
                    )

                    HorizontalDivider(
                        color = CardBorderColor,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    MoreMenuItem(
                        icon = Icons.AutoMirrored.Filled.ExitToApp,
                        iconBgColor = Color(0xFFD32F2F).copy(alpha = 0.15f),
                        iconTint = Color(0xFFD32F2F),
                        title = "Log Out",
                        subtitle = "Sign out of your admin account",
                        titleColor = Color(0xFFD32F2F),
                        showArrow = false,
                        onClick = { showLogoutDialog = true }
                    )
                }
            }
        }
    }
}