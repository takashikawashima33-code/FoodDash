package com.fooddash.app.screens.admin.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.model.Order
import java.util.Locale

@Composable
fun RecentOrdersList(
    orders: List<Order>,
    onViewAllClick: () -> Unit,
    onOrderClick: (Order) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Recent Orders", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            TextButton(onClick = onViewAllClick) { Text("View all") }
        }

        if (orders.isEmpty()) {
            Text(
                text = "No recent orders available",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            orders.forEach { order ->
                OrderItemRow(order = order, onClick = { onOrderClick(order) })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
private fun OrderItemRow(order: Order, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "#${order.id.take(5).uppercase(Locale.US)}",
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = formatItemSummary(order),
            modifier = Modifier.weight(2f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = "\u20b1${order.total.toInt()}",
            modifier = Modifier.weight(1f),
            fontWeight = FontWeight.Bold
        )
        StatusBadge(status = order.status)
    }
}

private fun formatItemSummary(order: Order): String {
    val firstItem = order.items.firstOrNull()?.name ?: "Order"
    val extraCount = order.items.size - 1
    return if (extraCount > 0) "$firstItem +$extraCount more" else firstItem
}

@Composable
fun StatusBadge(status: String) {
    val color = when (status) {
        "Completed" -> Color(0xFF2E7D32)
        "Preparing" -> Color(0xFFE65100)
        "Ready" -> Color(0xFF1565C0)
        "Pending" -> Color(0xFFD84315)
        "Cancelled" -> Color(0xFFC62828)
        else -> Color.Gray
    }
    Surface(shape = RoundedCornerShape(20.dp), color = color.copy(alpha = 0.12f)) {
        Text(
            text = status,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}