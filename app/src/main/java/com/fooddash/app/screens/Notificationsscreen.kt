package com.fooddash.app.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.model.AppNotification
import com.fooddash.app.navigation.Routes
import com.fooddash.app.screens.admin.AdminBottomBar
import com.fooddash.app.screens.admin.AdminTab
import com.fooddash.app.screens.common.BottomTab
import com.fooddash.app.screens.common.FoodDashBottomBar
import com.fooddash.app.viewmodel.CartViewModel
import com.fooddash.app.viewmodel.NotificationTab
import com.fooddash.app.viewmodel.NotificationsViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    viewModel: NotificationsViewModel,
    cartViewModel: CartViewModel,
    onBack: () -> Unit,
    onTabSelected: (BottomTab) -> Unit,
    onAdminTabSelected: (String) -> Unit = {},
    onNotificationClick: (String) -> Unit
) {
    var isAdmin by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid != null) {
            try {
                val doc = FirebaseFirestore.getInstance().collection("users").document(uid).get().await()
                isAdmin = doc.getString("role").orEmpty().equals("Admin", ignoreCase = true)
            } catch (_: Exception) {}
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notifications") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (isAdmin) {
                AdminBottomBar(
                    current = AdminTab.DASHBOARD,
                    onTabSelected = { adminTab ->
                        when (adminTab) {
                            AdminTab.DASHBOARD -> onAdminTabSelected(Routes.ADMIN_DASHBOARD)
                            AdminTab.MENU -> onAdminTabSelected(Routes.ADMIN_MENU)
                            AdminTab.ORDERS -> onAdminTabSelected(Routes.ADMIN_ORDERS)
                            AdminTab.INVENTORY -> onAdminTabSelected(Routes.ADMIN_INVENTORY)
                            AdminTab.MORE -> onAdminTabSelected(Routes.ADMIN_MORE)
                        }
                    }
                )
            } else {
                FoodDashBottomBar(
                    current = BottomTab.HOME,
                    cartBadgeCount = cartViewModel.itemCount,
                    onTabSelected = onTabSelected
                )
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            ScrollableTabRow(
                selectedTabIndex = NotificationTab.values().indexOf(viewModel.selectedTab),
                edgePadding = 16.dp
            ) {
                NotificationTab.values().forEach { tab ->
                    Tab(
                        selected = viewModel.selectedTab == tab,
                        onClick = { viewModel.selectedTab = tab },
                        text = { Text(tab.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            if (viewModel.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (viewModel.filteredNotifications.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No notifications here yet.", color = Color.Gray)
                }
            } else {
                LazyColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
                    items(viewModel.filteredNotifications, key = { it.id }) { notification ->
                        NotificationRow(
                            notification = notification,
                            onClick = {
                                val orderId = notification.relatedOrderId.ifBlank {
                                    if (notification.id.startsWith("ORD-", ignoreCase = true) || notification.id.startsWith("admin_ORD-", ignoreCase = true)) {
                                        notification.id.removePrefix("admin_")
                                    } else ""
                                }
                                onNotificationClick(orderId)
                            }
                        )
                        Divider()
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(notification: AppNotification, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(Icons.Filled.Notifications, contentDescription = null, tint = Color.Gray)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(notification.title, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(
                SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(notification.createdAtMillis)),
                color = Color.Gray,
                fontSize = 12.sp
            )
        }
    }
}