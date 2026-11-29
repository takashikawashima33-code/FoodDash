package com.fooddash.app.screens.admin

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.model.Order
import com.fooddash.app.screens.admin.components.EmptyOrdersView
import com.fooddash.app.screens.admin.components.OrderCategoryFilterRow
import com.fooddash.app.screens.admin.components.PrimaryOrange
import com.fooddash.app.screens.admin.components.TextDark
import com.fooddash.app.screens.admin.components.TextMuted
import com.fooddash.app.ui.theme.Brown50
import com.fooddash.app.ui.theme.Brown90
import com.fooddash.app.ui.theme.Cream20
import com.fooddash.app.ui.theme.Orange60
import com.fooddash.app.util.BluetoothPrinterHelper
import com.fooddash.app.viewmodel.AdminOrderViewModel
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private fun isOrderAlreadyPrinted(context: Context, orderId: String): Boolean {
    val prefs = context.getSharedPreferences("admin_printed_orders_prefs", Context.MODE_PRIVATE)
    return prefs.getBoolean("printed_$orderId", false)
}

private fun markOrderAsPrinted(context: Context, orderId: String) {
    val prefs = context.getSharedPreferences("admin_printed_orders_prefs", Context.MODE_PRIVATE)
    prefs.edit().putBoolean("printed_$orderId", true).apply()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminOrderManagementScreen(
    viewModel: AdminOrderViewModel,
    onTabSelected: (AdminTab) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // ── AUTOMATIC RECEIPT PRINTING ON ADMIN SIDE FOR BRAND NEW ORDERS ONLY ──
    LaunchedEffect(viewModel.allOrders) {
        val now = System.currentTimeMillis()
        val brandNewOrders = viewModel.allOrders.filter { order ->
            val isPendingStatus = order.status.equals("Order Placed", true) || order.status.equals("Pending", true)
            val isNew = (now - order.createdAtMillis) < 120_000L // Created within the last 2 minutes
            val notPrinted = !isOrderAlreadyPrinted(context, order.id)
            isPendingStatus && isNew && notPrinted
        }

        for (order in brandNewOrders) {
            markOrderAsPrinted(context, order.id)
            coroutineScope.launch {
                try {
                    val printerHelper = BluetoothPrinterHelper(context)
                    printerHelper.printOrderReceipt(order) { statusMsg ->
                        Log.d("AutoPrint", statusMsg)
                    }.onSuccess {
                        Toast.makeText(context, "Auto-printed new order #${order.id.take(8).uppercase()}", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Log.e("AutoPrint", "Error: ${e.message}", e)
                }
            }
        }
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)
            ) {
                Text(
                    text = "Orders Management",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextDark
                )
                Text(
                    text = "Track and update customer order statuses",
                    fontSize = 12.sp,
                    color = TextMuted
                )
            }
        },
        bottomBar = { AdminBottomBar(current = AdminTab.ORDERS, onTabSelected = onTabSelected) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = viewModel.isRefreshing,
            onRefresh = { viewModel.refreshOrders() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Category Pills Filter Row
                OrderCategoryFilterRow(
                    categories = viewModel.tabs,
                    selectedCategory = viewModel.selectedTab,
                    onCategorySelected = { viewModel.selectedTab = it }
                )

                viewModel.successMessage?.let {
                    Text(
                        text = it,
                        color = Color(0xFF2E7D32),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Content View
                if (viewModel.isLoading && !viewModel.isRefreshing && viewModel.filteredOrders.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PrimaryOrange)
                    }
                } else if (viewModel.filteredOrders.isEmpty()) {
                    EmptyOrdersView()
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(viewModel.filteredOrders, key = { it.id }) { order ->
                            ModernAdminOrderCard(
                                order = order,
                                onStatusChange = { newStatus ->
                                    viewModel.updateStatus(order.id, newStatus)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ModernAdminOrderCard(
    order: Order,
    onStatusChange: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val statusOptions = listOf("Order Placed", "Preparing", "Ready For Pickup", "Completed")

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isPrinting by remember { mutableStateOf(false) }

    // State with explicit type declaration to avoid compiler inference errors
    var ratingData: Map<String, Any>? by remember { mutableStateOf(null) }

    // Fetch rating/feedback from Firestore matching orderId
    LaunchedEffect(order.id) {
        FirebaseFirestore.getInstance().collection("ratings")
            .whereEqualTo("orderId", order.id)
            .get()
            .addOnSuccessListener { querySnapshot ->
                if (!querySnapshot.isEmpty) {
                    ratingData = querySnapshot.documents.first().data
                }
            }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header: Order ID & Total Price
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(Cream20, shape = RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fastfood,
                            contentDescription = null,
                            tint = Orange60,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        // FIXED: Consistent ID formatting matching user screens (#ORD-XXXXXX or full uppercase ID)
                        val formattedId = if (order.id.startsWith("ORD-", ignoreCase = true)) {
                            "#${order.id.uppercase()}"
                        } else if (order.id.length >= 6) {
                            "#ORD-${order.id.takeLast(6).uppercase()}"
                        } else {
                            "#${order.id.uppercase()}"
                        }

                        Text(
                            text = formattedId,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = Brown90
                        )
                        val totalItemCount = order.displayItems.sumOf { it.quantity }.let { if (it == 0) order.displayItems.size else it }
                        Text(
                            text = "$totalItemCount item(s)",
                            fontSize = 12.sp,
                            color = Brown50
                        )
                    }
                }

                Text(
                    text = "₱${order.total.toInt()}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = Orange60
                )
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = Cream20)
            Spacer(Modifier.height(12.dp))

            // Items List & Special Requests display
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                order.displayItems.forEach { item ->
                    Column {
                        Text(
                            text = "${item.quantity}x ${item.name}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Brown90
                        )

                        // Render Special Request Note under item
                        if (item.specialRequest.isNotBlank()) {
                            Text(
                                text = "Note: ${item.specialRequest}",
                                fontSize = 12.sp,
                                color = Orange60,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(start = 16.dp, top = 2.dp)
                            )
                        }
                    }
                }
            }

            // Render overall Order-level Special Request if present
            val overallNote = order.displaySpecialRequest
            if (overallNote.isNotBlank() && order.displayItems.none { it.specialRequest == overallNote }) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFFF3E0),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Note: $overallNote",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFE65100),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // ── Customer Feedback & Ratings Section ──
            val currentRating = ratingData
            if (currentRating != null) {
                val foodRatingVal = when (val fr = currentRating["foodRating"]) {
                    is Number -> fr.toInt()
                    is String -> fr.toIntOrNull() ?: 0
                    else -> 0
                }
                val vendorRatingVal = when (val vr = currentRating["vendorRating"]) {
                    is Number -> vr.toInt()
                    is String -> vr.toIntOrNull() ?: 0
                    else -> 0
                }
                val commentText = currentRating["comment"] as? String

                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFF8E1),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Customer Feedback",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF8D6E63)
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFFB300), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Food: $foodRatingVal / 5   |   Vendor: $vendorRatingVal / 5",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Brown90
                            )
                        }
                        if (!commentText.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "\"$commentText\"",
                                fontSize = 12.sp,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                color = Brown90
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Status Row & Print Button & Dropdown Menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Cream20
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(Orange60, shape = RoundedCornerShape(3.dp))
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = order.status,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Brown90
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Admin Print Receipt Button
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFE3F2FD),
                        modifier = Modifier.clickable(enabled = !isPrinting) {
                            coroutineScope.launch {
                                isPrinting = true
                                val printerHelper = BluetoothPrinterHelper(context)
                                printerHelper.printOrderReceipt(order) { statusMsg ->
                                    Toast.makeText(context, statusMsg, Toast.LENGTH_SHORT).show()
                                }.onSuccess {
                                    Toast.makeText(context, "Receipt printed successfully!", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Printing failed", Toast.LENGTH_LONG).show()
                                }
                                isPrinting = false
                            }
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            if (isPrinting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    color = Color(0xFF1565C0),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Print,
                                    contentDescription = "Print",
                                    tint = Color(0xFF1565C0),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isPrinting) "Printing..." else "Print",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1565C0)
                            )
                        }
                    }

                    Box {
                        Button(
                            onClick = { expanded = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFF3E0))
                        ) {
                            Text(
                                text = "Update Status ▼",
                                fontSize = 12.sp,
                                color = Orange60,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            statusOptions.forEach { statusOption ->
                                DropdownMenuItem(
                                    text = { Text(statusOption, fontSize = 13.sp) },
                                    onClick = {
                                        expanded = false
                                        onStatusChange(statusOption)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}