package com.fooddash.app.screens.admin


import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp


enum class AdminTab { DASHBOARD, MENU, ORDERS, INVENTORY, MORE }


@Composable
fun AdminBottomBar(current: AdminTab, onTabSelected: (AdminTab) -> Unit) {
    NavigationBar {
        NavigationBarItem(
            selected = current == AdminTab.DASHBOARD,
            onClick = { onTabSelected(AdminTab.DASHBOARD) },
            icon = { Icon(Icons.Filled.Dashboard, "Dashboard", Modifier.size(22.dp)) },
            label = { Text("Dashboard") }
        )
        NavigationBarItem(
            selected = current == AdminTab.MENU,
            onClick = { onTabSelected(AdminTab.MENU) },
            icon = { Icon(Icons.Filled.Restaurant, "Menu", Modifier.size(22.dp)) },
            label = { Text("Menu") }
        )
        NavigationBarItem(
            selected = current == AdminTab.ORDERS,
            onClick = { onTabSelected(AdminTab.ORDERS) },
            icon = { Icon(Icons.Filled.ShoppingBag, "Orders", Modifier.size(22.dp)) },
            label = { Text("Orders") }
        )
        NavigationBarItem(
            selected = current == AdminTab.INVENTORY,
            onClick = { onTabSelected(AdminTab.INVENTORY) },
            icon = { Icon(Icons.Filled.Inventory, "Inventory", Modifier.size(22.dp)) },
            label = { Text("Inventory") }
        )
        NavigationBarItem(
            selected = current == AdminTab.MORE,
            onClick = { onTabSelected(AdminTab.MORE) },
            icon = { Icon(Icons.Filled.MoreHoriz, "More", Modifier.size(22.dp)) },
            label = { Text("More") }
        )
    }
}
