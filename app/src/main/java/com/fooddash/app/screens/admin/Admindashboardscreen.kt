package com.fooddash.app.screens.admin
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.fooddash.app.model.Ingredient
import com.fooddash.app.navigation.Routes
import com.fooddash.app.screens.admin.components.*
import com.fooddash.app.viewmodel.AdminDashboardViewModel
import com.fooddash.app.viewmodel.AuthViewModel
import com.fooddash.app.viewmodel.DateFilterOption
import com.fooddash.app.viewmodel.TopSellingDish
import com.fooddash.app.viewmodel.CookLogItem
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    viewModel: AdminDashboardViewModel,
    authViewModel: AuthViewModel,
    navController: NavHostController,
    onTabSelected: (AdminTab) -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    LaunchedEffect(Unit) {
        viewModel.fetchDashboardData()
        authViewModel.fetchPendingRequests()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Dashboard",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp,
                            color = TextDark
                        )
                        Text(
                            text = "FoodDash Management",
                            fontSize = 11.sp,
                            color = TextMuted,
                            fontWeight = FontWeight.Medium
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {}) {
                        Icon(Icons.Filled.Menu, contentDescription = "Menu Navigation", tint = TextDark)
                    }
                },
                actions = {
                    BadgedBox(
                        badge = {
                            if (viewModel.newOrderCount > 0) {
                                Badge(
                                    containerColor = PrimaryOrange,
                                    contentColor = Color.White
                                ) {
                                    Text("${viewModel.newOrderCount}")
                                }
                            }
                        }
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = CardSurfaceColor,
                            shadowElevation = 2.dp,
                            border = BorderStroke(1.dp, CardBorderColor)
                        ) {
                            IconButton(
                                onClick = {
                                    viewModel.markOrdersSeen()
                                    navController.navigate(Routes.NOTIFICATIONS)
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Filled.Notifications, contentDescription = "Notifications", tint = TextDark, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = { AdminBottomBar(current = AdminTab.DASHBOARD, onTabSelected = onTabSelected) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { navController.navigate("chatbot") },
                containerColor = PrimaryOrange,
                contentColor = Color.White,
                modifier = Modifier.size(56.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Chat,
                    contentDescription = "Open AI Chat Assistant",
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = viewModel.isRefreshing,
            onRefresh = { viewModel.refreshDashboard() },
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            if (viewModel.isLoading && !viewModel.isRefreshing) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = PrimaryOrange)
                }
                return@PullToRefreshBox
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Welcome Banner
                item {
                    AdminHeaderCard(adminName = viewModel.adminName)
                }

                // 1. Low Stock Alert Strip (Dismissible banner directly below Welcome card)
                if (!viewModel.isLowStockStripDismissed && viewModel.lowStockIngredients.isNotEmpty()) {
                    item {
                        Surface(
                            onClick = { onTabSelected(AdminTab.INVENTORY) },
                            color = if (isDark) Color(0xFF3B1A1A) else Color(0xFFFFEBEE),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (isDark) Color(0xFF5C2424) else Color(0xFFFFCDD2)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Text(text = "⚠️", fontSize = 16.sp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${viewModel.lowStockIngredients.size} ingredients are low or out of stock — tap to view",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) Color(0xFFFF8A80) else Color(0xFFC62828)
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.dismissLowStockStrip() },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = if (isDark) Color(0xFFFF8A80) else Color(0xFFC62828), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                // Pending Admin Requests Banner
                val pendingAdminCount = authViewModel.pendingAdminRequests.size
                if (pendingAdminCount > 0) {
                    item {
                        val bannerBg = if (isDark) Color(0xFF33200A) else Color(0xFFFFF3E0)
                        val iconBg = if (isDark) Color(0xFF4A3010) else Color(0xFFFFE0B2)
                        val titleColor = if (isDark) Color(0xFFFFCC80) else Color(0xFF5D4037)
                        val subtitleColor = if (isDark) Color(0xFFFFE0B2) else Color(0xFF8D6E63)
                        val buttonBg = if (isDark) Color(0xFFFF8A65) else Color(0xFF5D4037)

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = bannerBg),
                            shape = RoundedCornerShape(18.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(iconBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = null,
                                            tint = PrimaryOrange,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Pending Admin Approvals",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = titleColor
                                        )
                                        Text(
                                            text = "$pendingAdminCount request(s) awaiting verification",
                                            fontSize = 12.sp,
                                            color = subtitleColor
                                        )
                                    }
                                }
                                Button(
                                    onClick = { navController.navigate(Routes.ADMIN_APPROVALS) },
                                    colors = ButtonDefaults.buttonColors(containerColor = buttonBg),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text("Review", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.ArrowForward,
                                        contentDescription = "Review",
                                        modifier = Modifier.size(14.dp),
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Low Stock Warning Banner
                if (viewModel.lowStockCount > 0) {
                    item {
                        val warningBg = if (isDark) Color(0xFF3B1A1A) else Color(0xFFFFEBEE)
                        val iconBg = if (isDark) Color(0xFF5C2424) else Color(0xFFFFCDD2)
                        val warningTitle = if (isDark) Color(0xFFFF8A80) else Color(0xFF3E2723)
                        val warningText = if (isDark) Color(0xFFFFCDD2) else Color(0xFF5D4037)

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = warningBg),
                            shape = RoundedCornerShape(18.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(iconBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = Color(0xFFE53935),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "${viewModel.lowStockCount} Low Stock Item(s)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = warningTitle
                                        )
                                        val names = viewModel.lowStockSampleNames.joinToString(", ")
                                        if (names.isNotEmpty()) {
                                            Text(
                                                text = "Needs restock: $names",
                                                fontSize = 12.sp,
                                                color = warningText,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                TextButton(
                                    onClick = { onTabSelected(AdminTab.INVENTORY) }
                                ) {
                                    Text("Manage", color = Color(0xFFE53935), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Date Filter Chips & Section Header
                item {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Overview",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = TextDark
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(DateFilterOption.entries.toTypedArray()) { option ->
                                FilterChip(
                                    selected = viewModel.selectedFilter == option,
                                    onClick = { viewModel.setDateFilter(option) },
                                    label = { Text(option.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PrimaryOrange,
                                        selectedLabelColor = Color.White,
                                        containerColor = CardSurfaceColor,
                                        labelColor = TextDark
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = viewModel.selectedFilter == option,
                                        borderColor = CardBorderColor
                                    )
                                )
                            }
                        }
                    }
                }

                // 3. Quick Actions row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        QuickActionItem(label = "Cook Dish", icon = "🍳", boxColor = PrimaryOrange) {
                            onTabSelected(AdminTab.INVENTORY)
                        }
                        QuickActionItem(label = "Restock", icon = "📦", boxColor = Color(0xFF2E7D32)) {
                            onTabSelected(AdminTab.INVENTORY)
                        }
                        QuickActionItem(label = "Add Dish", icon = "🍽️", boxColor = Color(0xFF7B1FA2)) {
                            onTabSelected(AdminTab.INVENTORY)
                        }
                        QuickActionItem(label = "View Log", icon = "📋", boxColor = Color(0xFFC62828)) {
                            navController.navigate("activity_log")
                        }
                    }
                }

                // Key Metric Stat Cards with Trend Indicators
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Orders Stat Card - Fixed to switch tab via onTabSelected
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    onTabSelected(AdminTab.ORDERS)
                                }
                        ) {
                            Column {
                                StatCard(
                                    title = "Orders",
                                    value = viewModel.totalOrders.toString(),
                                    subtitle = "Total received",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = viewModel.ordersTrendText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (viewModel.ordersTrendPositive) Color(0xFF2E7D32) else Color(0xFFC62828),
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    navController.navigate("sales_screen/${viewModel.selectedFilter.label}")
                                }
                        ) {
                            Column {
                                StatCard(
                                    title = "Sales",
                                    value = "₱${String.format(Locale.US, "%,.0f", viewModel.totalSales)}",
                                    subtitle = "Total revenue",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = viewModel.salesTrendText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (viewModel.salesTrendPositive) Color(0xFF2E7D32) else Color(0xFFC62828),
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    navController.navigate("users_screen/${viewModel.selectedFilter.label}")
                                }
                        ) {
                            Column {
                                StatCard(
                                    title = "Users",
                                    value = viewModel.totalUsers.toString(),
                                    subtitle = "Registered",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = viewModel.usersTrendText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (viewModel.usersTrendPositive) Color(0xFF2E7D32) else Color(0xFFC62828),
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Dynamic Sales Trend Chart
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = CardSurfaceColor),
                        border = BorderStroke(1.dp, CardBorderColor),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Sales Performance",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = TextDark
                                    )
                                    Text(
                                        text = "Revenue analytics over time",
                                        fontSize = 11.sp,
                                        color = TextMuted
                                    )
                                }
                                Surface(
                                    color = PrimaryOrange.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = viewModel.selectedFilter.label,
                                        fontSize = 11.sp,
                                        color = PrimaryOrange,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(PrimaryOrange, CircleShape)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Current Period", fontSize = 11.sp, color = TextMuted, fontWeight = FontWeight.Medium)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(TextMuted.copy(alpha = 0.6f), CircleShape)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Previous Period", fontSize = 11.sp, color = TextMuted, fontWeight = FontWeight.Medium)
                                }
                            }

                            Spacer(Modifier.height(16.dp))

                            SalesTrendLineChart(
                                currentData = viewModel.salesChartData,
                                previousData = viewModel.previousSalesChartData,
                                primaryColor = PrimaryOrange,
                                comparisonColor = TextMuted.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                            )
                        }
                    }
                }

                // 4. Top Selling Dishes Section
                item {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Top Selling Dishes",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = TextDark
                            )
                            TextButton(onClick = { onTabSelected(AdminTab.MENU) }) {
                                Text("View all", color = PrimaryOrange, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        val topDishes by viewModel.topSellingDishes.collectAsState()
                        if (topDishes.isEmpty()) {
                            Text("No sales orders recorded for this period.", fontSize = 12.sp, color = TextMuted)
                        } else {
                            topDishes.forEachIndexed { index, dish ->
                                TopSellingRow(rank = index + 1, dish = dish)
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }

                // 5. Low Stock Alerts Section
                item {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Low Stock Alerts",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = TextDark
                            )
                            TextButton(onClick = { onTabSelected(AdminTab.INVENTORY) }) {
                                Text("Go to Inventory", color = PrimaryOrange, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        if (viewModel.lowStockIngredients.isEmpty()) {
                            Text("All ingredient stock levels are healthy.", fontSize = 12.sp, color = TextMuted)
                        } else {
                            viewModel.lowStockIngredients.take(3).forEach { ingredient ->
                                LowStockAlertRow(ingredient = ingredient)
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }

                // 6. Today's Cook Log Section
                item {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Today's Cook Log",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = TextDark
                            )
                            TextButton(onClick = { navController.navigate("activity_log") }) {
                                Text("Full log", color = PrimaryOrange, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        val cookLogs by viewModel.todaysCookLogs.collectAsState()
                        if (cookLogs.isEmpty()) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = CardSurfaceColor),
                                border = BorderStroke(1.dp, CardBorderColor)
                            ) {
                                Text(
                                    text = "No dishes cooked yet today",
                                    fontSize = 13.sp,
                                    color = TextMuted,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            cookLogs.forEach { log ->
                                CookLogRow(log = log)
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }

                // Recent Orders List Section
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Recent Orders",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = TextDark
                            )
                            if (viewModel.pendingOrdersCount > 0) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = PrimaryOrange.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = "${viewModel.pendingOrdersCount} pending",
                                        color = PrimaryOrange,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        TextButton(onClick = { onTabSelected(AdminTab.ORDERS) }) {
                            Text("View all", color = PrimaryOrange, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (viewModel.recentOrders.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = CardSurfaceColor),
                            border = BorderStroke(1.dp, CardBorderColor),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("No recent orders available", color = TextMuted, fontSize = 14.sp)
                            }
                        }
                    }
                } else {
                    items(
                        items = viewModel.recentOrders,
                        key = { order -> order.id }
                    ) { order ->
                        AdminOrderRow(order = order, onStatusChange = null)
                    }
                }
            }
        }
    }
}

// ── Supporting UI Composable Helpers ───────────────────────────────────────

@Composable
fun QuickActionItem(label: String, icon: String, boxColor: Color, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(boxColor.copy(alpha = 0.15f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = icon, fontSize = 24.sp)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextDark)
    }
}

@Composable
fun TopSellingRow(rank: Int, dish: TopSellingDish) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurfaceColor),
        border = BorderStroke(1.dp, CardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("#$rank", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = PrimaryOrange)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text = "🍲 ${dish.dishName}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextDark)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(text = "${dish.orderCount} orders", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextDark)
                    Text(text = "₱${String.format(Locale.US, "%,.0f", dish.totalRevenue)}", fontSize = 11.sp, color = TextMuted)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            val progress = (dish.orderCount.toFloat() / dish.maxCount.toFloat()).coerceIn(0.1f, 1.0f)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = PrimaryOrange,
                trackColor = PrimaryOrange.copy(alpha = 0.1f),
            )
        }
    }
}

@Composable
fun LowStockAlertRow(ingredient: Ingredient) {
    val stock = ingredient.stockQuantity
    val threshold = ingredient.lowStockThreshold
    val isOut = stock <= 0.0

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurfaceColor),
        border = BorderStroke(1.dp, CardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "📦", fontSize = 20.sp)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(text = ingredient.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextDark)
                    Text(text = "Current: $stock ${ingredient.unit} (Limit: $threshold)", fontSize = 11.sp, color = TextMuted)
                }
            }
            Surface(
                color = if (isOut) Color.Red.copy(alpha = 0.15f) else Color(0xFFFFF9C4),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = if (isOut) "Out of Stock" else "Low Stock",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isOut) Color.Red else Color(0xFFF57F17),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun CookLogRow(log: CookLogItem) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurfaceColor),
        border = BorderStroke(1.dp, CardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "🍳", fontSize = 20.sp)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "${log.dishName} — ${log.batchSize} ${log.batchUnit} batch",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = TextDark
                    )
                    Text(text = log.changesSummary, fontSize = 11.sp, color = TextMuted)
                }
            }
        }
    }
}