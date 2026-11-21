package com.fooddash.app.screens.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.viewmodel.InventoryViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryLogScreen(
    viewModel: InventoryViewModel,
    initialIngredientId: String? = null,
    onNavigateBack: () -> Unit
) {
    val logs by viewModel.logs.collectAsState()
    val ingredients by viewModel.ingredients.collectAsState()
    val usageReports by viewModel.usageReports.collectAsState()
    var selectedTab by remember { mutableStateOf(0) } // 0 = Audit Logs, 1 = Usage Reports
    var selectedIngredientId by remember { mutableStateOf(initialIngredientId) }

    val filteredLogs = remember(logs, selectedIngredientId) {
        if (selectedIngredientId.isNullOrBlank()) logs
        else logs.filter { it.ingredientId == selectedIngredientId }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Inventory History & Usage") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Audit Logs") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Usage Report (7/30 Days)") }
                )
            }

            if (selectedTab == 0) {
                // Ingredient Filter Chips
                LazyRow(
                    modifier = Modifier.padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedIngredientId == null,
                            onClick = { selectedIngredientId = null },
                            label = { Text("All Ingredients") }
                        )
                    }
                    items(ingredients) { ingredient ->
                        FilterChip(
                            selected = selectedIngredientId == ingredient.id,
                            onClick = { selectedIngredientId = ingredient.id },
                            label = { Text(ingredient.name) }
                        )
                    }
                }

                HorizontalDivider()

                if (filteredLogs.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No log entries found.", color = Color.Gray)
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(filteredLogs, key = { it.id }) { log ->
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(log.ingredientName, fontWeight = FontWeight.Bold)
                                    val typeColor = when (log.type) {
                                        "restock" -> Color(0xFF2E7D32)
                                        "usage" -> Color(0xFFC62828)
                                        "adjustment" -> Color(0xFFE65100)
                                        else -> Color.Gray
                                    }
                                    Text(log.type.uppercase(), color = typeColor, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                Text("Change: ${if (log.changeAmount > 0) "+${log.changeAmount}" else "${log.changeAmount}"}")
                                Text("Before: ${log.quantityBefore} -> After: ${log.quantityAfter}")
                                Text("Reason/Note: ${log.reason.ifBlank { "N/A" }}", fontSize = 12.sp)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("By: ${log.performedBy}", fontSize = 11.sp, color = Color.Gray)
                                    val dateStr = log.timestamp?.let {
                                        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(it.toDate())
                                    } ?: ""
                                    Text(dateStr, fontSize = 11.sp, color = Color.Gray)
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            } else {
                // Usage Reports View
                if (usageReports.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No usage data recorded.", color = Color.Gray)
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        items(usageReports) { report ->
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                elevation = CardDefaults.cardElevation(2.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(report.ingredientName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Spacer(Modifier.height(4.dp))
                                    Text("7-Day Usage: ${report.totalUsed7Days} ${report.unit}")
                                    Text("30-Day Usage: ${report.totalUsed30Days} ${report.unit}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}