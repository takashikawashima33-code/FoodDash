package com.fooddash.app.screens.common

import android.util.Log
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val TAG = "FoodDashDebug"

// Matches the orange in HomeScreen
private val BrandOrange = Color(0xFFF4820A)

enum class BottomTab(val label: String) {
    HOME("Home"),
    ORDERS("Orders"),
    CART("Cart"),
    PROFILE("Profile")
}

private data class NavItem(
    val tab: BottomTab,
    val icon: ImageVector
)

private val navItems = listOf(
    NavItem(BottomTab.HOME,    Icons.Filled.Home),
    NavItem(BottomTab.ORDERS,  Icons.Filled.ReceiptLong),
    NavItem(BottomTab.CART,    Icons.Filled.ShoppingCart),
    NavItem(BottomTab.PROFILE, Icons.Filled.Person),
)

@Composable
fun FoodDashBottomBar(
    current: BottomTab,
    cartBadgeCount: Int = 0,
    onTabSelected: (BottomTab) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .navigationBarsPadding()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            navItems.forEach { item ->
                val isSelected = current == item.tab

                // Pill background color: orange when selected, transparent otherwise
                val pillColor by animateColorAsState(
                    targetValue = if (isSelected) BrandOrange else Color.Transparent,
                    animationSpec = tween(250, easing = FastOutSlowInEasing),
                    label = "pill_${item.tab}"
                )

                // Icon tint: white on orange pill, grey when inactive
                val iconTint by animateColorAsState(
                    targetValue = if (isSelected) Color.White
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    animationSpec = tween(200),
                    label = "tint_${item.tab}"
                )

                // Label color
                val labelColor by animateColorAsState(
                    targetValue = if (isSelected) BrandOrange
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    animationSpec = tween(200),
                    label = "label_${item.tab}"
                )

                // Subtle spring scale on tap
                val scale by animateFloatAsState(
                    targetValue = if (isSelected) 1.08f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "scale_${item.tab}"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .scale(scale)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {
                            Log.d(TAG, "BottomBar clicked: ${item.tab}")
                            onTabSelected(item.tab)
                        }
                ) {
                    // Orange rounded pill wrapping the icon
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(pillColor)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BadgedBox(
                            badge = {
                                if (item.tab == BottomTab.CART && cartBadgeCount > 0) {
                                    Badge(
                                        containerColor = Color.Red,
                                        contentColor = Color.White
                                    ) {
                                        Text(
                                            text = if (cartBadgeCount > 9) "9+"
                                            else cartBadgeCount.toString(),
                                            fontSize = 9.sp
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.tab.label,
                                tint = iconTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(3.dp))

                    // Label always visible — orange when active, grey when not
                    Text(
                        text = item.tab.label,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = labelColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}