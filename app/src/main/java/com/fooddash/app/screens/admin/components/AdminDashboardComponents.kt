package com.fooddash.app.screens.admin.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.model.Order
import java.util.Locale

// ── Brand constants (always fixed, theme-independent) ─────────────────────────
val PrimaryOrange  = Color(0xFFE65100)
val DarkCharcoal   = Color(0xFF1E1E24)   // kept – other screens may import it
val SoftBackground = Color(0xFFF9F6F0)   // kept – other screens may import it
val AccentGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFFE65100), Color(0xFFFF8A65))
)

// ── Theme-aware text helpers ───────────────────────────────────────────────────
// @Composable get() means these read MaterialTheme, so they ALWAYS follow
// the in-app Dark / Light / System-Default toggle – not just the system setting.
val TextDark: Color
    @Composable get() = MaterialTheme.colorScheme.onBackground

val TextMuted: Color
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

// ── Welcome Banner ─────────────────────────────────────────────────────────────
@Composable
fun AdminHeaderCard(adminName: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .background(AccentGradient)
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Welcome back,",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.85f),
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = adminName.ifEmpty { "Admin User" },
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = Color.White.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(Color(0xFF69F0AE), CircleShape)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "System Live",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Admin Avatar",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }
    }
}

// ── Stat Card with icon (used on other admin screens) ─────────────────────────
@Composable
fun StatCard(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                value,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                maxLines = 1,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                label,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// ── Order Row ─────────────────────────────────────────────────────────────────
@Composable
fun AdminOrderRow(order: Order, onStatusChange: ((String) -> Unit)?) {
    var expanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1.2f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PrimaryOrange.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Fastfood,
                        contentDescription = null,
                        tint = PrimaryOrange,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "#${order.id.take(5).uppercase(Locale.US)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = order.items.firstOrNull()?.name ?: "Order",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            Text(
                text = "₱${order.total.toInt()}",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            if (onStatusChange != null) {
                Box {
                    AssistChip(
                        onClick = { expanded = true },
                        label = {
                            Text(
                                order.status,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = AssistChipDefaults.assistChipBorder(
                            enabled = true,
                            borderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                    ) {
                        listOf("Order Placed", "Preparing", "Ready For Pickup", "Completed")
                            .forEach { status ->
                                DropdownMenuItem(
                                    text = {
                                        Text(status, color = MaterialTheme.colorScheme.onSurface)
                                    },
                                    onClick = {
                                        onStatusChange(status)
                                        expanded = false
                                    }
                                )
                            }
                    }
                }
            } else {
                StatusChip(order.status)
            }
        }
    }
}

// ── Status Chip ───────────────────────────────────────────────────────────────
@Composable
fun StatusChip(status: String) {
    // luminance() on the background correctly detects the in-app theme choice,
    // unlike isSystemInDarkTheme() which only reads the system-level setting.
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val (bgColor, textColor) = when (status) {
        "Completed"        -> if (isDark) Color(0xFF1B3822) to Color(0xFF81C784)
        else Color(0xFFE8F5E9) to Color(0xFF2E7D32)
        "Preparing"        -> if (isDark) Color(0xFF3D2614) to Color(0xFFFFB74D)
        else Color(0xFFFFF3E0) to PrimaryOrange
        "Ready For Pickup" -> if (isDark) Color(0xFF113049) to Color(0xFF64B5F6)
        else Color(0xFFE3F2FD) to Color(0xFF1565C0)
        "Cancelled"        -> if (isDark) Color(0xFF3C1F1F) to Color(0xFFE57373)
        else Color(0xFFFFEBEE) to Color(0xFFC62828)
        else               -> if (isDark) Color(0xFF2A2A35) to Color(0xFFB0B0BC)
        else Color(0xFFF5F5F5) to Color(0xFF616161)
    }

    Surface(shape = RoundedCornerShape(10.dp), color = bgColor) {
        Text(
            text = status,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}