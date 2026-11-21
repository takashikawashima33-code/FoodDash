package com.fooddash.app.screens.admin.sales

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.repository.OrderModel
import com.fooddash.app.ui.theme.*

@Composable
fun SalesSummaryCard(
    totalRevenue: Double,
    completedOrdersCount: Int,
    averageOrderValue: Double,
    percentageChange: Double,
    selectedPeriod: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Cream20),
        border = BorderStroke(1.dp, CreamBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "Total Revenue", fontSize = 12.sp, color = Brown50)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "₱${totalRevenue.toInt()}",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Orange60
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(text = "Completed Orders", fontSize = 11.sp, color = Brown50)
                    Text(text = "$completedOrdersCount", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Brown90)
                }
                Column {
                    Text(text = "Avg. Order Value", fontSize = 11.sp, color = Brown50)
                    Text(text = "₱${averageOrderValue.toInt()}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Brown90)
                }
            }
            if (selectedPeriod != "All Time") {
                Spacer(modifier = Modifier.height(12.dp))
                val arrow = if (percentageChange >= 0) "▲" else "▼"
                val sign = if (percentageChange >= 0) "+" else ""
                Text(
                    text = "$arrow $sign${String.format("%.1f", percentageChange)}% vs last period",
                    fontSize = 12.sp,
                    color = if (percentageChange >= 0) StatusCompleted else StatusCancelled,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun BreakdownRow(
    title: String,
    subtitleOrQty: String,
    amountOrRevenue: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Brown90)
            Text(text = subtitleOrQty, fontSize = 12.sp, color = Brown50)
        }
        Text(text = amountOrRevenue, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Orange60)
    }
}

@Composable
fun TransactionRow(
    order: OrderModel,
    onClick: () -> Unit
) {
    val statusColor = if (order.status.equals("Completed", true)) StatusCompleted else StatusCancelled
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Cream20),
        border = BorderStroke(1.dp, CreamBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Order #${order.id.take(5).uppercase()}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Brown90)
                Text(text = order.studentName.ifEmpty { "Student" }, fontSize = 12.sp, color = Brown50)
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusColor.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = order.status,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(text = "₱${order.total.toInt()}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Orange60)
                Spacer(modifier = Modifier.height(4.dp))
                Icon(imageVector = Icons.Default.ChevronRight, contentDescription = "View Details", tint = Brown50)
            }
        }
    }
}