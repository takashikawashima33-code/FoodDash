package com.fooddash.app.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.fooddash.app.model.MenuItem
import com.fooddash.app.model.Order
import com.fooddash.app.screens.common.BottomTab
import com.fooddash.app.screens.common.FoodDashBottomBar
import com.fooddash.app.viewmodel.OrdersViewModel
import java.util.Locale

private val HeaderYellow = Color(0xFFF5CB58)
private val AccentOrangeRed = Color(0xFFE95322)
private val TextDarkBrown = Color(0xFF391713)
private val SheetOffWhite = Color(0xFFF8F8F8)
private val MutedTextGray = Color(0xFF6B6B6B)
private val CardBorderNeutral = Color(0xFFECE6E0)
private val SoftCreamBadge = Color(0xFFFFF3E0)

private fun normalizeStatus(raw: String): String =
    raw.trim().lowercase(Locale.ROOT).replace("_", " ")

private fun isCompletedStatus(normalized: String): Boolean =
    normalized == "completed" || normalized == "delivered"

private fun isCancelledStatus(normalized: String): Boolean =
    normalized == "cancelled" || normalized == "canceled" || normalized == "rejected"

private fun isActiveStatus(normalized: String): Boolean =
    !isCompletedStatus(normalized) && !isCancelledStatus(normalized)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(
    ordersViewModel: OrdersViewModel,
    menuItems: List<MenuItem> = emptyList(),
    cartBadgeCount: Int = 0,
    onTrackOrder: (String) -> Unit,
    onOrderAgain: (Order) -> Unit,
    onLeaveReview: (Order) -> Unit,
    onTabSelected: (BottomTab) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Active", "Completed")
    val ordersList = ordersViewModel.orders

    LaunchedEffect(Unit) {
        ordersViewModel.reloadOrders()
    }

    val filteredOrders = remember(ordersList, selectedTab) {
        when (selectedTab) {
            0 -> ordersList.filter { isActiveStatus(normalizeStatus(it.status)) }
            else -> ordersList.filter { isCompletedStatus(normalizeStatus(it.status)) }
        }
    }

    Scaffold(
        containerColor = SheetOffWhite,
        bottomBar = {
            FoodDashBottomBar(
                current = BottomTab.ORDERS,
                cartBadgeCount = cartBadgeCount,
                onTabSelected = onTabSelected
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SheetOffWhite)
                .padding(bottom = paddingValues.calculateBottomPadding())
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
                    text = "My Orders 🧾",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = TextDarkBrown
                )
            }

            // ── Curved Off-White Content Sheet ─────────────────────────────
            Surface(
                color = SheetOffWhite,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Pill-style tab row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 18.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        tabs.forEachIndexed { index, title ->
                            val isSelected = selectedTab == index
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50.dp))
                                    .background(if (isSelected) AccentOrangeRed else Color.White)
                                    .clickable { selectedTab = index }
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else MutedTextGray
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = CardBorderNeutral)

                    PullToRefreshBox(
                        isRefreshing = ordersViewModel.isRefreshing,
                        onRefresh = { ordersViewModel.refreshOrders() },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        when {
                            ordersViewModel.isLoading && ordersList.isEmpty() && !ordersViewModel.isRefreshing -> {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = AccentOrangeRed)
                                }
                            }
                            filteredOrders.isEmpty() && !ordersViewModel.isLoading && !ordersViewModel.isRefreshing -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Surface(
                                            shape = CircleShape,
                                            color = SoftCreamBadge,
                                            modifier = Modifier.size(80.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ShoppingBag,
                                                contentDescription = null,
                                                tint = AccentOrangeRed,
                                                modifier = Modifier.padding(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text(
                                            text = "No ${tabs[selectedTab].lowercase()} orders found!",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextDarkBrown
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Your orders will show up right here.",
                                            fontSize = 13.sp,
                                            color = MutedTextGray,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(14.dp))
                                        OutlinedButton(
                                            onClick = { ordersViewModel.refreshOrders() },
                                            shape = RoundedCornerShape(50.dp),
                                            border = BorderStroke(1.dp, AccentOrangeRed),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AccentOrangeRed)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Refresh Orders", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                            else -> {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .animateContentSize(),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(filteredOrders, key = { it.id }) { order ->
                                        val normalized = normalizeStatus(order.status)
                                        val isCompleted = isCompletedStatus(normalized)
                                        val firstItemName = order.displayItems.firstOrNull()?.name.orEmpty()
                                        val matchedImageUrl = remember(firstItemName, menuItems) {
                                            menuItems.firstOrNull {
                                                it.name.equals(firstItemName, ignoreCase = true)
                                            }?.imageUrl?.trim().orEmpty()
                                        }
                                        OrderItemCard(
                                            order = order,
                                            imageUrl = matchedImageUrl,
                                            isCompleted = isCompleted,
                                            onClick = { onTrackOrder(order.id) },
                                            onOrderAgain = { onOrderAgain(order) },
                                            onLeaveReview = { onLeaveReview(order) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderItemCard(
    order: Order,
    imageUrl: String,
    isCompleted: Boolean,
    onClick: () -> Unit,
    onOrderAgain: () -> Unit,
    onLeaveReview: () -> Unit
) {
    val context = LocalContext.current
    val firstItem = order.displayItems.firstOrNull()
    var imageFailed by remember(imageUrl) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorderNeutral),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // ── Food thumbnail ─────────────────────────────────────────────
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SoftCreamBadge),
                contentAlignment = Alignment.Center
            ) {
                if (imageUrl.isNotBlank() && !imageFailed) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(imageUrl)
                            .crossfade(false)
                            .allowHardware(false)
                            .build(),
                        contentDescription = firstItem?.name ?: "Menu item",
                        contentScale = ContentScale.Crop,
                        onError = { imageFailed = true },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Fastfood,
                        contentDescription = firstItem?.name,
                        tint = AccentOrangeRed,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            // ── Content ────────────────────────────────────────────────────
            Column(modifier = Modifier.weight(1f)) {

                // Name + Price row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = firstItem?.name ?: "Order",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDarkBrown,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "₱${String.format(Locale.US, "%.2f", order.total)}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AccentOrangeRed
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Date + item count
                Text(
                    text = order.formattedDate,
                    fontSize = 11.sp,
                    color = MutedTextGray
                )
                if (order.displayItems.size > 1) {
                    Text(
                        text = "${order.displayItems.size} items",
                        fontSize = 11.sp,
                        color = MutedTextGray
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // ── Delivered / Status badge ───────────────────────────────
                if (isCompleted) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Order delivered",
                            fontSize = 11.sp,
                            color = Color(0xFF2E7D32),
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    val normalized = normalizeStatus(order.status)
                    val (statusBg, statusTextColor, statusLabel) = when (normalized) {
                        "preparing", "in progress" -> Triple(Color(0xFFE3F2FD), Color(0xFF1565C0), "Preparing")
                        "ready", "ready for pickup", "ready for pick up" ->
                            Triple(Color(0xFFE8F5E9), Color(0xFF2E7D32), "Ready for Pickup")
                        "placed", "order placed", "pending" ->
                            Triple(SoftCreamBadge, AccentOrangeRed, "Order Placed")
                        else -> Triple(
                            Color(0xFFEEEEEE),
                            MutedTextGray,
                            normalized.replaceFirstChar { it.titlecase(Locale.ROOT) }
                        )
                    }
                    Surface(shape = RoundedCornerShape(50.dp), color = statusBg) {
                        Text(
                            text = statusLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusTextColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // ── Action buttons ─────────────────────────────────────────
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isCompleted) {
                        OutlinedButton(
                            onClick = onLeaveReview,
                            shape = RoundedCornerShape(50.dp),
                            border = BorderStroke(1.dp, AccentOrangeRed),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AccentOrangeRed),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                        ) {
                            Text("Leave a review", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = onOrderAgain,
                            shape = RoundedCornerShape(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentOrangeRed),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                        ) {
                            Text("Order Again", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        }
                    } else {
                        Button(
                            onClick = onClick,
                            shape = RoundedCornerShape(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentOrangeRed),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp)
                        ) {
                            Text("Track Order", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}