package com.fooddash.app.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.model.Ingredient
import com.fooddash.app.model.MenuItem
import com.fooddash.app.ui.theme.*
import com.fooddash.app.viewmodel.InventoryViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    viewModel: InventoryViewModel,
    onNavigateToAddEdit: (String?) -> Unit,
    onNavigateToLogs: (String?) -> Unit,
    onEditDish: ((MenuItem) -> Unit)? = null,
    onDeleteDish: ((String) -> Unit)? = null,
    onTabSelected: (AdminTab) -> Unit = {}
) {
    var selectedTab by remember { mutableStateOf(0) } // 0 = Ingredients, 1 = Dish Menu

    val ingredients by viewModel.filteredIngredients.collectAsState()
    val menuItems by viewModel.menuItems.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val showLowStockOnly by viewModel.showLowStockOnly.collectAsState()
    val alertCount by viewModel.lowStockAlertCount.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val successMessage by viewModel.successMessage.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    var restockTarget by remember { mutableStateOf<Ingredient?>(null) }
    var usageTarget by remember { mutableStateOf<Ingredient?>(null) }
    var adjustTarget by remember { mutableStateOf<Ingredient?>(null) }
    var deleteTarget by remember { mutableStateOf<Ingredient?>(null) }
    var dishToDelete by remember { mutableStateOf<MenuItem?>(null) }
    var selectedDishForCooking by remember { mutableStateOf<MenuItem?>(null) }
    var servingCount by remember { mutableStateOf(1) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(successMessage, errorMessage) {
        successMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
        errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    // Cook / Serve Confirmation Dialog with Quantity Selector
    selectedDishForCooking?.let { dish ->
        val parsedIngredients = dish.ingredients

        AlertDialog(
            onDismissRequest = { selectedDishForCooking = null },
            shape = RoundedCornerShape(20.dp),
            containerColor = Cream10,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.RestaurantMenu, contentDescription = null, tint = Orange60)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Cook ${dish.name}?", fontWeight = FontWeight.Bold, color = Brown90)
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "This will deduct the following ingredients per serving:",
                        fontSize = 13.sp,
                        color = Brown50
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (parsedIngredients.isEmpty()) {
                        Text(text = "• No ingredients specified", fontSize = 13.sp, color = Brown50)
                    } else {
                        parsedIngredients.forEach { (ingredient, amount) ->
                            val scaledAmount = amount * servingCount
                            Text(
                                text = "• $ingredient: $scaledAmount",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = Brown90
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(text = "Servings:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Brown90)
                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { if (servingCount > 1) servingCount-- },
                            colors = ButtonDefaults.buttonColors(containerColor = Orange60)
                        ) {
                            Text("-", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "$servingCount",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Brown90
                        )
                        Button(
                            onClick = { servingCount++ },
                            colors = ButtonDefaults.buttonColors(containerColor = Orange60)
                        ) {
                            Text("+", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deductIngredients(dish.id)
                        selectedDishForCooking = null
                        servingCount = 1
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Orange60)
                ) {
                    Text("Confirm & Cook", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedDishForCooking = null; servingCount = 1 }) {
                    Text("Cancel", color = Brown90)
                }
            }
        )
    }

    // Delete Dish Confirmation Dialog
    dishToDelete?.let { dish ->
        AlertDialog(
            onDismissRequest = { dishToDelete = null },
            shape = RoundedCornerShape(20.dp),
            containerColor = Cream10,
            title = {
                Text(text = "Delete ${dish.name}?", fontWeight = FontWeight.Bold, color = Brown90)
            },
            text = {
                Text(text = "Are you sure you want to delete this dish from the menu?", fontSize = 13.sp, color = Brown50)
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteDish?.invoke(dish.id)
                        dishToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { dishToDelete = null }) {
                    Text("Cancel", color = Brown90)
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Cream10)
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Inventory Management",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Brown90
                        )
                        Text(
                            text = "Track ingredient stock levels and record usage",
                            fontSize = 12.sp,
                            color = Brown50
                        )
                    }
                    IconButton(onClick = { onNavigateToLogs(null) }) {
                        Icon(Icons.Default.History, contentDescription = "Inventory Logs", tint = Brown90)
                    }
                }
            }
        },
        bottomBar = { AdminBottomBar(current = AdminTab.INVENTORY, onTabSelected = onTabSelected) },
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = { onNavigateToAddEdit(null) },
                    containerColor = Orange60,
                    contentColor = Color.White,
                    shape = CircleShape
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Ingredient")
                }
            }
        },
        containerColor = Cream10
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            // Low Stock Warning Banner
            if (alertCount > 0 && selectedTab == 0) {
                Surface(
                    color = Color(0xFFFFF3E0),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = "Alert", tint = Color(0xFFE65100))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Warning: $alertCount ingredient(s) are running low or out of stock!",
                            color = Color(0xFFE65100),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Tab Selector Row
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.Transparent,
                contentColor = Orange60
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("🛒 Ingredients", fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        viewModel.fetchMenuItems()
                    },
                    text = { Text("🍽️ Dish Menu", fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (selectedTab == 0) {
                // ── INGREDIENTS TAB CONTENT ──
                Column(modifier = Modifier.fillMaxSize()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        placeholder = { Text("Search ingredients...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(8.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories) { category ->
                            FilterChip(
                                selected = (selectedCategory == category),
                                onClick = { viewModel.setSelectedCategory(category) },
                                label = { Text(category) }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        Switch(
                            checked = showLowStockOnly,
                            onCheckedChange = { viewModel.setShowLowStockOnly(it) }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Show Low / Out of Stock Only", fontSize = 13.sp, color = Brown90)
                    }

                    Spacer(Modifier.height(4.dp))

                    if (isLoading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Orange60)
                        }
                    } else if (ingredients.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No ingredients found.", color = Brown50)
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(ingredients, key = { it.id }) { ingredient ->
                                IngredientItemRow(
                                    ingredient = ingredient,
                                    onRestock = { restockTarget = ingredient },
                                    onUsage = { usageTarget = ingredient },
                                    onAdjust = { adjustTarget = ingredient },
                                    onEdit = { onNavigateToAddEdit(ingredient.id) },
                                    onDelete = { deleteTarget = ingredient },
                                    onViewLogs = { onNavigateToLogs(ingredient.id) }
                                )
                            }
                        }
                    }
                }
            } else {
                // ── DISH MENU TAB CONTENT ──
                Column(modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = "👉 Tap a dish card or 'Cook / Serve' to auto-deduct its ingredients",
                        fontSize = 12.sp,
                        color = Orange60,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (menuItems.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No dishes available in menu.", color = Brown50)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(menuItems, key = { it.id }) { dish ->
                                val parsedIngredients = dish.ingredients

                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedDishForCooking = dish }
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = dish.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = Brown90
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))

                                        if (parsedIngredients.isEmpty()) {
                                            Text(
                                                text = "• No ingredients specified",
                                                fontSize = 11.sp,
                                                color = Brown50
                                            )
                                        } else {
                                            val ingredientsText = parsedIngredients.entries.joinToString(" • ") { "${it.key}: ${it.value}" }
                                            Text(
                                                text = ingredientsText,
                                                fontSize = 11.sp,
                                                color = Brown50,
                                                maxLines = 3
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        // Action Buttons Row: Edit, Delete, & Cook/Serve
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                IconButton(
                                                    onClick = { onEditDish?.invoke(dish) },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Brown50, modifier = Modifier.size(14.dp))
                                                }
                                                IconButton(
                                                    onClick = { dishToDelete = dish },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFD32F2F), modifier = Modifier.size(14.dp))
                                                }
                                            }

                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = OrangeLight,
                                                modifier = Modifier.clickable { selectedDishForCooking = dish }
                                            ) {
                                                Text(
                                                    text = "Cook / Serve",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Orange60,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    restockTarget?.let { ingredient ->
        RestockDialog(
            ingredient = ingredient,
            onDismiss = { restockTarget = null },
            onConfirm = { amount, note ->
                viewModel.restock(ingredient.id, amount, note)
                restockTarget = null
            }
        )
    }

    usageTarget?.let { ingredient ->
        UsageDialog(
            ingredient = ingredient,
            onDismiss = { usageTarget = null },
            onConfirm = { amount, note ->
                viewModel.recordUsage(ingredient.id, amount, note)
                usageTarget = null
            }
        )
    }

    adjustTarget?.let { ingredient ->
        AdjustmentDialog(
            ingredient = ingredient,
            onDismiss = { adjustTarget = null },
            onConfirm = { newQty, reason ->
                viewModel.adjustStock(ingredient.id, newQty, reason)
                adjustTarget = null
            }
        )
    }

    deleteTarget?.let { ingredient ->
        DeleteConfirmationDialog(
            ingredientName = ingredient.name,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                viewModel.deleteIngredient(ingredient.id)
                deleteTarget = null
            }
        )
    }
}

@Composable
fun IngredientItemRow(
    ingredient: Ingredient,
    onRestock: () -> Unit,
    onUsage: () -> Unit,
    onAdjust: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onViewLogs: () -> Unit
) {
    val statusColor = when {
        ingredient.outOfStock -> Color(0xFFC62828)
        ingredient.lowStock -> Color(0xFFE65100)
        else -> Color(0xFF2E7D32)
    }

    val statusText = when {
        ingredient.outOfStock -> "Out of Stock"
        ingredient.lowStock -> "Low Stock"
        else -> "In Stock"
    }

    val backgroundColor = if (ingredient.lowStock || ingredient.outOfStock) {
        statusColor.copy(alpha = 0.05f)
    } else {
        Color.Transparent
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(backgroundColor)
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ingredient.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Brown90,
                        modifier = Modifier.clickable { onViewLogs() }
                    )
                    Text("Category: ${ingredient.category}", fontSize = 12.sp, color = Color.Gray)
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = statusColor.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = statusText,
                        color = statusColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Stock: ${ingredient.stockQuantity} ${ingredient.unit} (Threshold: ${ingredient.lowStockThreshold})",
                    fontSize = 13.sp,
                    color = Brown90
                )

                ingredient.expiryDate?.let { exp ->
                    val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(exp.toDate())
                    val expColor = when {
                        ingredient.expired -> Color.Red
                        ingredient.expiringSoon -> Color(0xFFE65100)
                        else -> Color.Gray
                    }
                    Text(
                        text = "Exp: $dateStr",
                        fontSize = 11.sp,
                        color = expColor,
                        fontWeight = if (ingredient.expired || ingredient.expiringSoon) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Button(
                        onClick = onRestock,
                        colors = ButtonDefaults.buttonColors(containerColor = Orange60),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("+ Restock", fontSize = 11.sp, color = Color.White)
                    }
                    Button(
                        onClick = onUsage,
                        colors = ButtonDefaults.buttonColors(containerColor = Brown70),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("- Usage", fontSize = 11.sp, color = Color.White)
                    }
                    OutlinedButton(
                        onClick = onAdjust,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("Adjust", fontSize = 11.sp, color = Brown90)
                    }
                }

                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Brown50)
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFC62828))
                    }
                }
            }
        }
    }
}