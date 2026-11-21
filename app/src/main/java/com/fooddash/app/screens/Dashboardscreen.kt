package com.fooddash.app.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.fooddash.app.model.Order
import com.fooddash.app.screens.common.BottomTab
import com.fooddash.app.screens.common.FoodDashBottomBar
import com.fooddash.app.viewmodel.CartViewModel
import com.fooddash.app.viewmodel.OrdersViewModel
import com.fooddash.app.viewmodel.SettingsViewModel

private val HeaderYellow = Color(0xFFF5CB58)
private val AccentOrangeRed = Color(0xFFE95322)
private val TextDarkBrown = Color(0xFF391713)
private val SheetOffWhite = Color(0xFFF8F8F8)
private val MutedTextGray = Color(0xFF6B6B6B)
private val CardBorderNeutral = Color(0xFFECE6E0)
private val SoftCreamBadge = Color(0xFFFFF3E0)
private val LogoutRed = Color(0xFFC62828)

@Composable
fun DashboardScreen(
    userName: String,
    userRole: String,
    cartViewModel: CartViewModel,
    ordersViewModel: OrdersViewModel,
    settingsViewModel: SettingsViewModel = viewModel(),
    onMyOrdersClick: () -> Unit,
    onFavoritesClick: () -> Unit,
    onCartClick: () -> Unit,
    onSuggestionsClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onLogout: () -> Unit,
    onSwitchAccount: () -> Unit,
    onTabSelected: (BottomTab) -> Unit
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showSwitchDialog by remember { mutableStateOf(false) }

    // Animate content in on first composition
    var contentVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        settingsViewModel.loadUserProfile()
        contentVisible = true
    }

    val displayName = if (settingsViewModel.fullName.isNotBlank())
        settingsViewModel.fullName else userName

    // ── Dialogs ──────────────────────────────────────────────────────────────

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = {
                Text("Log Out", fontWeight = FontWeight.Bold, color = TextDarkBrown)
            },
            text = {
                Text("Are you sure you want to log out?", color = MutedTextGray)
            },
            confirmButton = {
                TextButton(onClick = { showLogoutDialog = false; onLogout() }) {
                    Text("Log Out", color = LogoutRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel", color = MutedTextGray)
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp)
        )
    }

    if (showSwitchDialog) {
        AlertDialog(
            onDismissRequest = { showSwitchDialog = false },
            title = {
                Text("Switch Account", fontWeight = FontWeight.Bold, color = TextDarkBrown)
            },
            text = {
                Text(
                    "You'll be signed out and taken to login to use a different account.",
                    color = MutedTextGray
                )
            },
            confirmButton = {
                TextButton(onClick = { showSwitchDialog = false; onSwitchAccount() }) {
                    Text("Switch", color = AccentOrangeRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSwitchDialog = false }) {
                    Text("Cancel", color = MutedTextGray)
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp)
        )
    }

    // ── Scaffold ─────────────────────────────────────────────────────────────

    Scaffold(
        containerColor = SheetOffWhite,
        bottomBar = {
            Column(modifier = Modifier.background(SheetOffWhite)) {
                // Switch / Logout strip
                Surface(
                    color = Color.White,
                    shadowElevation = 8.dp,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showSwitchDialog = true },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(50.dp),
                            border = BorderStroke(1.dp, AccentOrangeRed),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = AccentOrangeRed
                            )
                        ) {
                            Icon(
                                Icons.Filled.SwapHoriz,
                                null,
                                modifier = Modifier.size(16.dp),
                                tint = AccentOrangeRed
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Switch", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { showLogoutDialog = true },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(50.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LogoutRed
                            )
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ExitToApp,
                                null,
                                modifier = Modifier.size(16.dp),
                                tint = Color.White
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Log Out",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                FoodDashBottomBar(
                    current = BottomTab.PROFILE,
                    cartBadgeCount = cartViewModel.itemCount,
                    onTabSelected = onTabSelected
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SheetOffWhite)
                .padding(bottom = padding.calculateBottomPadding())
        ) {
            // ── Warm Yellow Top Header ─────────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HeaderYellow)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "My Profile",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDarkBrown
                )
            }

            // ── Curved Off-White Content Sheet ─────────────────────────────
            Surface(
                color = SheetOffWhite,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                AnimatedVisibility(
                    visible = contentVisible,
                    enter = fadeIn(tween(350)) + slideInVertically(
                        initialOffsetY = { it / 10 },
                        animationSpec = tween(400, easing = EaseOutCubic)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        // ── Profile card ──────────────────────────────────
                        ProfileCard(
                            displayName = displayName,
                            userRole = userRole,
                            photoUrl = settingsViewModel.profilePhotoUrl
                        )

                        Spacer(Modifier.height(20.dp))

                        // ── Quick access ──────────────────────────────────
                        SectionLabel("Quick Access")
                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickAccessCard(Icons.Filled.Receipt, "My Orders", Modifier.weight(1f), onMyOrdersClick)
                            QuickAccessCard(Icons.Filled.FavoriteBorder, "Favorites", Modifier.weight(1f), onFavoritesClick)
                            QuickAccessCard(Icons.Filled.ShoppingCart, "Cart", Modifier.weight(1f), onCartClick)
                        }

                        Spacer(Modifier.height(22.dp))

                        // ── Recent orders ─────────────────────────────────
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionLabel("Recent Orders")
                            Text(
                                text = "View all",
                                color = AccentOrangeRed,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable(onClick = onMyOrdersClick)
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        when {
                            ordersViewModel.isLoading -> {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        color = AccentOrangeRed,
                                        strokeWidth = 2.5.dp
                                    )
                                }
                            }
                            ordersViewModel.recentOrders.isEmpty() -> {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, CardBorderNeutral),
                                    shadowElevation = 2.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No orders yet — your first order will show up here.",
                                        color = MutedTextGray,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                            else -> {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ordersViewModel.recentOrders.forEachIndexed { index, order ->
                                        var rowVisible by remember { mutableStateOf(false) }
                                        LaunchedEffect(Unit) {
                                            kotlinx.coroutines.delay(index * 60L)
                                            rowVisible = true
                                        }
                                        AnimatedVisibility(
                                            visible = rowVisible,
                                            enter = fadeIn(tween(250)) + slideInVertically(
                                                initialOffsetY = { it / 5 },
                                                animationSpec = tween(300)
                                            )
                                        ) {
                                            RecentOrderRow(order)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(22.dp))

                        // ── More ──────────────────────────────────────────
                        SectionLabel("More")
                        Spacer(Modifier.height(10.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            MoreRow(Icons.Filled.Settings, "Settings", onSettingsClick)
                            MoreRow(Icons.Filled.Feedback, "Share Suggestions", onSuggestionsClick)
                        }

                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

// ── Sub-components ────────────────────────────────────────────────────────────

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        color = TextDarkBrown,
        modifier = Modifier.padding(start = 2.dp)
    )
}

@Composable
private fun ProfileCard(
    displayName: String,
    userRole: String,
    photoUrl: String?
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorderNeutral),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = SoftCreamBadge,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (!photoUrl.isNullOrEmpty()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = "Profile Picture",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = AccentOrangeRed,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = "Hello, $displayName!",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = TextDarkBrown
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = userRole,
                    color = MutedTextGray,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun QuickAccessCard(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "quick_scale"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorderNeutral),
        shadowElevation = 2.dp,
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(SoftCreamBadge),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = AccentOrangeRed,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = TextDarkBrown
            )
        }
    }
}

@Composable
private fun RecentOrderRow(order: Order) {
    val firstItem = order.items.firstOrNull()
    val label = firstItem?.name?.let {
        if (order.items.size > 1) "$it +${order.items.size - 1} more" else it
    } ?: "Order"

    val (statusColor, statusBg) = when (order.status) {
        "Completed"    -> Color(0xFF2E7D32) to Color(0xFFE8F5E9)
        "Order Placed" -> Color(0xFF1565C0) to Color(0xFFE3F2FD)
        else           -> AccentOrangeRed to SoftCreamBadge
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorderNeutral),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SoftCreamBadge),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Fastfood,
                    contentDescription = null,
                    tint = AccentOrangeRed,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = TextDarkBrown,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "₱${order.total.toInt()}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = AccentOrangeRed
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = statusBg
            ) {
                Text(
                    text = order.status,
                    color = statusColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun MoreRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorderNeutral),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(SoftCreamBadge),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = AccentOrangeRed,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = TextDarkBrown,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MutedTextGray
            )
        }
    }
}

// Easing helper (available in Compose 1.4+)
private val EaseOutCubic = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)