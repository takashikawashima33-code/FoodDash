package com.fooddash.app.screens.admin.users

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.ui.theme.*

@Composable
fun UserRoleBadge(role: String) {
    val isCustomer = role.equals("customer", true)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isCustomer) CreamBorder.copy(alpha = 0.5f) else Orange60.copy(alpha = 0.15f)
    ) {
        Text(
            text = role.replaceFirstChar { it.uppercase() },
            color = if (isCustomer) Brown70 else Orange60,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun UserStatusBadge(status: String) {
    val isActive = status.equals("active", true)
    val color = if (isActive) StatusCompleted else StatusCancelled
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.15f)
    ) {
        Text(
            text = if (isActive) "Active" else "Disabled",
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun AdminActionButton(
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val backgroundColor = if (isDestructive) StatusCancelled else Brown70
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(50.dp),
        colors = ButtonDefaults.buttonColors(containerColor = backgroundColor),
        modifier = Modifier.height(48.dp)
    ) {
        Text(text = label, color = Cream10, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}