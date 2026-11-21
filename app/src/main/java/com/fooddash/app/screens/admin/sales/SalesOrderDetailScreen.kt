package com.fooddash.app.screens.admin.sales

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.fooddash.app.viewmodel.SalesViewModel
import com.fooddash.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesOrderDetailScreen(
    orderId: String,
    viewModel: SalesViewModel,
    navController: NavHostController
) {
    val order = viewModel.orders.find { it.id == orderId }
    val statusColor = if (order?.status.equals("Completed", true)) StatusCompleted else StatusCancelled

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Order Detail", fontWeight = FontWeight.Bold, color = Brown90) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Brown90)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Cream10)
            )
        },
        containerColor = Cream10
    ) { padding ->
        if (order == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(text = "Order not found", color = Brown50)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Cream20),
                        border = BorderStroke(1.dp, CreamBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = "Order #${order.id.uppercase()}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Brown90)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = statusColor.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = order.status,
                                        color = statusColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(text = "Student: ${order.studentName} (${order.studentId})", fontSize = 13.sp, color = Brown50)
                            Text(text = "Vendor: ${order.vendor.ifEmpty { "Main Cafeteria" }}", fontSize = 13.sp, color = Brown50)
                            val dateStr = SimpleDateFormat("MMM dd, yyyy - hh:mm a", Locale.getDefault()).format(order.createdAt.toDate())
                            Text(text = "Date: $dateStr", fontSize = 13.sp, color = Brown50)
                        }
                    }
                }

                item {
                    Text(text = "Items Ordered", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Brown90)
                }

                items(order.items) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Cream20),
                        border = BorderStroke(1.dp, CreamBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(text = item.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Brown90)
                                Text(text = "Qty: ${item.quantity} × ₱${item.price.toInt()}", fontSize = 12.sp, color = Brown50)
                            }
                            Text(text = "₱${(item.quantity * item.price).toInt()}", fontWeight = FontWeight.Bold, color = Orange60)
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Cream20),
                        border = BorderStroke(1.dp, CreamBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(text = "Subtotal", color = Brown50, fontSize = 13.sp)
                                Text(text = "₱${order.subtotal.toInt()}", color = Brown90, fontSize = 13.sp)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(text = "Total", fontWeight = FontWeight.Bold, color = Brown90, fontSize = 15.sp)
                                Text(text = "₱${order.total.toInt()}", fontWeight = FontWeight.Bold, color = Orange60, fontSize = 15.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}