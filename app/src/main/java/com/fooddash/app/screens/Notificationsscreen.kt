package com.fooddash.app.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.model.AppNotification
import com.fooddash.app.screens.common.BottomTab
import com.fooddash.app.screens.common.FoodDashBottomBar
import com.fooddash.app.viewmodel.CartViewModel
import com.fooddash.app.viewmodel.NotificationTab
import com.fooddash.app.viewmodel.NotificationsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    viewModel: NotificationsViewModel,
    cartViewModel: CartViewModel,
    onBack: () -> Unit,
    onTabSelected: (BottomTab) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notifications") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                }
            )
        },
        bottomBar = {
            FoodDashBottomBar(
                current = BottomTab.HOME,
                cartBadgeCount = cartViewModel.itemCount,
                onTabSelected = onTabSelected
            )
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
                        NotificationRow(notification)
                        Divider()
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(notification: AppNotification) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(Icons.Filled.Notifications, contentDescription = null, tint = Color.Gray)
        Spacer(Modifier.width(12.dp))
        Column {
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