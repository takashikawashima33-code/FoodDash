package com.fooddash.app.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.model.MenuItem
import com.fooddash.app.viewmodel.MenuAvailabilityViewModel

/**
 * The admin's daily landing screen for the Menu tab: a fast on/off checklist
 * for what's being served today. No typing, no dialogs — just toggle and go.
 * "Add New Dish" and full edit/delete/bulk-import live one tap away via the
 * tune icon, since those are occasional tasks, not a daily one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuAvailabilityScreen(
    viewModel: MenuAvailabilityViewModel,
    onManageCatalog: () -> Unit,
    onAddNewDish: () -> Unit,
    onTabSelected: (AdminTab) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Today's Menu") },
                actions = {
                    IconButton(onClick = onAddNewDish) {
                        Icon(Icons.Filled.Add, contentDescription = "Add New Dish")
                    }
                    IconButton(onClick = onManageCatalog) {
                        Icon(Icons.Filled.Tune, contentDescription = "Manage Catalog")
                    }
                }
            )
        },
        bottomBar = { AdminBottomBar(current = AdminTab.MENU, onTabSelected = onTabSelected) }
    ) { padding ->
        if (viewModel.isLoading) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${viewModel.availableCount} of ${viewModel.items.size} available today",
                    color = Color.Gray,
                    fontSize = 13.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { viewModel.markAllAvailable() }) { Text("All On") }
                    TextButton(onClick = { viewModel.markAllUnavailable() }) { Text("All Off") }
                }
            }

            viewModel.errorMessage?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            if (viewModel.items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No dishes in your catalog yet. Tap + to add your first one.", color = Color.Gray)
                }
                return@Scaffold
            }

            LazyColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
                viewModel.groupedByCategory.forEach { (category, categoryItems) ->
                    item {
                        Text(
                            category,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color.Gray,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                        )
                    }
                    items(categoryItems, key = { it.id }) { item ->
                        AvailabilityRow(item = item, onToggle = { viewModel.toggleAvailability(item) })
                        HorizontalDivider()
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun AvailabilityRow(item: MenuItem, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFE0E0E0)),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Filled.BrokenImage, contentDescription = null, tint = Color.Gray) }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.name, fontWeight = FontWeight.Medium)
            Text(
                "\u20b1${item.price.toInt()} \u00b7 ${item.servingsAvailable ?: 0} in stock",
                fontSize = 12.sp,
                color = Color.Gray
            )
        }
        Switch(checked = item.available, onCheckedChange = { onToggle() })
    }
}