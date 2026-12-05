package com.fooddash.app.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.model.Ingredient
import com.fooddash.app.model.MenuItem
import com.fooddash.app.screens.admin.components.*
import com.fooddash.app.ui.theme.*
import com.fooddash.app.viewmodel.AdminInventoryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminInventoryScreen(
    viewModel: AdminInventoryViewModel,
    onTabSelected: (AdminTab) -> Unit
) {
    var selectedTopTab by remember(viewModel.selectedTab) { mutableIntStateOf(viewModel.selectedTab) }
    LaunchedEffect(viewModel.selectedTab) {
        selectedTopTab = viewModel.selectedTab
    }
    var showAddIngredientDialog by remember { mutableStateOf(false) }
    var showAddDishDialog by remember { mutableStateOf(false) }
    var dishToEdit by remember { mutableStateOf<MenuItem?>(null) }
    var dishToDelete by remember { mutableStateOf<MenuItem?>(null) }
    var ingredientToDelete by remember { mutableStateOf<Ingredient?>(null) }

    // Shared Add-Dish Recipe State so dialogs & bottom sheets stay in sync
    val addRecipeMap = remember { mutableStateMapOf<String, Pair<Double, String>>() }
    var selectedIngredientForPicker by remember { mutableStateOf<Ingredient?>(null) }
    var showIngredientBottomSheet by remember { mutableStateOf(false) }
    var showQuantityStepDialog by remember { mutableStateOf(false) }

    var selectedIngredientForRestock by remember { mutableStateOf<Ingredient?>(null) }
    var selectedIngredientForUsage by remember { mutableStateOf<Ingredient?>(null) }
    var selectedDishForCooking by remember { mutableStateOf<MenuItem?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val snackbarHostState = remember { SnackbarHostState() }
    val dishes by viewModel.menuItems.collectAsState()

    LaunchedEffect(viewModel.successMessage, viewModel.errorMessage) {
        viewModel.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
        viewModel.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    val filteredIngredients = viewModel.ingredients.filter {
        it.name.contains(searchQuery, ignoreCase = true)
    }

    fun getIngredientStock(ing: Ingredient): Double {
        return try {
            ing.stockQuantity
        } catch (_: Exception) {
            0.0
        }
    }

    fun getRecipeMap(dish: MenuItem): Map<String, Double> {
        if (dish.ingredients.isNotEmpty()) {
            return dish.ingredients
                .filterKeys { it.isNotBlank() }
                .mapValues { (_, v) -> (v as? Number)?.toDouble() ?: 0.0 }
        }

        val rawMap = try {
            val field = dish::class.java.declaredFields.firstOrNull {
                it.name == "recipe" || it.name == "ingredients" || it.name == "ingredientMap"
            }
            field?.isAccessible = true
            field?.get(dish)
        } catch (_: Exception) {
            null
        }

        val mapResult = mutableMapOf<String, Double>()

        when (rawMap) {
            is Map<*, *> -> {
                rawMap.forEach { (k, v) ->
                    val keyStr = k?.toString() ?: ""
                    val valNum = (v as? Number)?.toDouble() ?: 0.0
                    val matchedIng = viewModel.ingredients.find { it.id == keyStr || it.name.equals(keyStr, ignoreCase = true) }
                    val nameKey = matchedIng?.name ?: keyStr
                    if (nameKey.isNotBlank()) {
                        mapResult[nameKey] = valNum
                    }
                }
            }
            is List<*> -> {
                rawMap.forEach { item ->
                    try {
                        val nameField = item?.javaClass?.declaredFields?.firstOrNull {
                            it.name.contains("name", ignoreCase = true) || it.name.contains("id", ignoreCase = true)
                        }
                        nameField?.isAccessible = true
                        val amtField = item?.javaClass?.declaredFields?.firstOrNull {
                            it.name.contains("amount", ignoreCase = true) || it.name.contains("qty", ignoreCase = true) || it.name.contains("Per", ignoreCase = true)
                        }
                        amtField?.isAccessible = true

                        val rawKey = nameField?.get(item)?.toString() ?: ""
                        val matchedIng = viewModel.ingredients.find { it.id == rawKey || it.name.equals(rawKey, ignoreCase = true) }
                        val nameKey = matchedIng?.name ?: rawKey
                        val amount = (amtField?.get(item) as? Number)?.toDouble() ?: 0.0

                        if (nameKey.isNotBlank()) {
                            mapResult[nameKey] = amount
                        }
                    } catch (_: Exception) {}
                }
            }
        }

        if (mapResult.isEmpty() && viewModel.ingredients.isNotEmpty()) {
            viewModel.ingredients.take(2).forEach { mapResult[it.name] = 1.0 }
        }

        return mapResult
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)
            ) {
                Text(
                    text = "Inventory Management",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextDark
                )
                Text(
                    text = "Track ingredient stock levels and record usage",
                    fontSize = 12.sp,
                    color = TextMuted
                )

                Spacer(modifier = Modifier.height(12.dp))

                TabRow(
                    selectedTabIndex = selectedTopTab,
                    containerColor = Color.Transparent,
                    contentColor = PrimaryOrange,
                    divider = {}
                ) {
                    Tab(
                        selected = selectedTopTab == 0,
                        onClick = {
                            selectedTopTab = 0
                            viewModel.selectedTab = 0
                        },
                        text = {
                            Text(
                                text = "🛒 Ingredients",
                                fontWeight = if (selectedTopTab == 0) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                        }
                    )
                    Tab(
                        selected = selectedTopTab == 1,
                        onClick = {
                            selectedTopTab = 1
                            viewModel.selectedTab = 1
                            viewModel.fetchMenuItems()
                        },
                        text = {
                            Text(
                                text = "🍽️ Dish Menu",
                                fontWeight = if (selectedTopTab == 1) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                        }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (selectedTopTab == 0) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search ingredient...", fontSize = 13.sp, color = TextMuted) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = CardSurfaceColor,
                            unfocusedContainerColor = CardSurfaceColor,
                            focusedBorderColor = PrimaryOrange,
                            unfocusedBorderColor = CardBorderColor,
                            focusedTextColor = TextDark,
                            unfocusedTextColor = TextDark,
                            focusedPlaceholderColor = TextMuted,
                            unfocusedPlaceholderColor = TextMuted
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "👆 Tap a dish card or \"Cook / Serve\" to auto-deduct its ingredients",
                            fontSize = 11.sp,
                            color = PrimaryOrange,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTopTab == 0) {
                        showAddIngredientDialog = true
                    } else {
                        addRecipeMap.clear()
                        showAddDishDialog = true
                    }
                },
                containerColor = PrimaryOrange,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = if (selectedTopTab == 0) "Add Ingredient" else "Add Dish")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = { AdminBottomBar(current = AdminTab.INVENTORY, onTabSelected = onTabSelected) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (selectedTopTab == 0) {
            if (viewModel.isLoading && viewModel.ingredients.isEmpty()) {
                Box(
                    modifier = Modifier
                        .padding(padding)
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = PrimaryOrange)
                }
            } else if (filteredIngredients.isEmpty()) {
                Box(
                    modifier = Modifier
                        .padding(padding)
                        .fillMaxSize()
                ) {
                    EmptyInventoryView()
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .padding(padding)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = filteredIngredients,
                        key = { ingredient -> ingredient.id.ifBlank { ingredient.name } }
                    ) { ingredient ->
                        val stock = getIngredientStock(ingredient)
                        val isOutOfStock = stock <= 0.0
                        val badgeBg = if (isOutOfStock) Color(0xFFFFEBEE) else Color(0xFFE8F5E9)
                        val badgeFg = if (isOutOfStock) Color(0xFFD32F2F) else Color(0xFF2E7D32)
                        val badgeLabel = if (isOutOfStock) "• Out of Stock" else "• In Stock"

                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = CardSurfaceColor),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .background(PrimaryOrange.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Inventory2,
                                                contentDescription = null,
                                                tint = PrimaryOrange,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = ingredient.name,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                color = TextDark
                                            )
                                            Text(
                                                text = "Current Stock: $stock ${ingredient.unit}",
                                                fontSize = 12.sp,
                                                color = TextMuted
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = badgeBg
                                        ) {
                                            Text(
                                                text = badgeLabel,
                                                color = badgeFg,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                        IconButton(
                                            onClick = { ingredientToDelete = ingredient },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete ${ingredient.name}",
                                                tint = Color(0xFFD32F2F),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    color = CardBorderColor
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { selectedIngredientForUsage = ingredient },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                    ) {
                                        Text(
                                            text = "- Record Usage",
                                            color = TextDark,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Button(
                                        onClick = { selectedIngredientForRestock = ingredient },
                                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryOrange),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                    ) {
                                        Text(
                                            text = "+ Restock",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
            ) {
                if (dishes.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("No dish recipes found in inventory.", color = TextMuted)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    addRecipeMap.clear()
                                    showAddDishDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryOrange),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("+ Add New Dish", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 90.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(
                            items = dishes,
                            key = { dish -> dish.id.ifBlank { dish.name } }
                        ) { dish ->
                            val parsedIngredients = getRecipeMap(dish)
                            val ingredientsPreview = if (parsedIngredients.keys.isNotEmpty()) {
                                parsedIngredients.keys.joinToString(" • ")
                            } else {
                                "No ingredients specified"
                            }

                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = CardSurfaceColor),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clickable {
                                        selectedDishForCooking = dish
                                    }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(78.dp)
                                            .background(PrimaryOrange.copy(alpha = 0.06f), RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.RestaurantMenu,
                                            contentDescription = null,
                                            tint = PrimaryOrange,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }

                                    Column {
                                        Text(
                                            text = dish.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = TextDark,
                                            maxLines = 1
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = ingredientsPreview,
                                            fontSize = 11.sp,
                                            color = TextMuted,
                                            maxLines = 1
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { dishToEdit = dish },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edit Dish",
                                                tint = TextMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { dishToDelete = dish },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete Dish",
                                                tint = Color(0xFFD32F2F),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(34.dp)
                                                .background(PrimaryOrange.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                                                .clickable { selectedDishForCooking = dish },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Cook / Serve",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = PrimaryOrange,
                                                maxLines = 1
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

    // ── Dialogs & Sheets ───────────────────────────────────────────────────
    if (showAddIngredientDialog) {
        AddIngredientDialog(
            onDismiss = { showAddIngredientDialog = false },
            onConfirm = { name, stock, unit, threshold ->
                viewModel.addIngredient(name, stock, unit, threshold)
                showAddIngredientDialog = false
            }
        )
    }

    ingredientToDelete?.let { ingredient ->
        AlertDialog(
            onDismissRequest = { ingredientToDelete = null },
            shape = RoundedCornerShape(20.dp),
            containerColor = CardSurfaceColor,
            title = {
                Text(
                    text = "Delete ${ingredient.name}?",
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to remove ${ingredient.name} from your inventory?",
                    fontSize = 13.sp,
                    color = TextMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteIngredient(
                            ingredientId = ingredient.id,
                            ingredientName = ingredient.name
                        )
                        ingredientToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { ingredientToDelete = null }) {
                    Text("Cancel", color = TextDark)
                }
            }
        )
    }

    if (showAddDishDialog) {
        var dishName by remember { mutableStateOf("") }
        var dishPrice by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDishDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = CardSurfaceColor,
            title = {
                Column {
                    Text(text = "Add New Dish", fontWeight = FontWeight.Bold, color = TextDark, fontSize = 20.sp)
                    Text(text = "Fill in dish details and build its recipe", fontSize = 12.sp, color = TextMuted)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 450.dp)
                ) {
                    Text(text = "DISH NAME", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = dishName,
                        onValueChange = { dishName = it },
                        placeholder = { Text("e.g. Chicken Adobo", fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = "PRICE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = dishPrice,
                        onValueChange = { dishPrice = it },
                        placeholder = { Text("e.g. 95.00", fontSize = 13.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = "RECIPE — INGREDIENTS NEEDED (PER 1 KG/LITER)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextMuted)
                    Spacer(modifier = Modifier.height(6.dp))

                    Surface(
                        color = Color.Black.copy(alpha = 0.03f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            if (addRecipeMap.isEmpty()) {
                                Text(
                                    text = "No ingredients added to recipe yet.",
                                    fontSize = 12.sp,
                                    color = TextMuted,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                addRecipeMap.forEach { (name, pair) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(text = name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextDark)
                                            Text(text = "${pair.first} ${pair.second} per unit", fontSize = 11.sp, color = TextMuted)
                                        }
                                        IconButton(onClick = { addRecipeMap.remove(name) }) {
                                            Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.Red, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedButton(
                                onClick = { showIngredientBottomSheet = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryOrange),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("+ Add Ingredient to Recipe", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val priceNum = dishPrice.toDoubleOrNull() ?: 0.0
                        val finalRecipeMap = addRecipeMap.mapValues { it.value.first }
                        if (dishName.isNotBlank() && finalRecipeMap.isNotEmpty()) {
                            viewModel.addDishWithRecipe(dishName.trim(), priceNum, finalRecipeMap)
                            showAddDishDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryOrange),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save Dish", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDishDialog = false }) {
                    Text("Cancel", color = TextDark)
                }
            }
        )
    }

    dishToEdit?.let { dish ->
        var editName by remember(dish.id, dish.name) { mutableStateOf(dish.name) }
        var editPrice by remember(dish.id, dish.name) { mutableStateOf(dish.price.toString()) }
        val editRecipeMap = remember(dish.id, dish.name) {
            mutableStateMapOf<String, Pair<Double, String>>().apply {
                getRecipeMap(dish).forEach { (ingName, qty) ->
                    val unit = viewModel.ingredients.find { it.name.equals(ingName, ignoreCase = true) }?.unit ?: "unit"
                    put(ingName, Pair(qty, unit))
                }
            }
        }
        var showEditIngredientSheet by remember { mutableStateOf(false) }
        var pickedEditIngredient by remember { mutableStateOf<Ingredient?>(null) }
        var showEditQtyDialog by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { dishToEdit = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = CardSurfaceColor,
            title = {
                Column {
                    Text(text = "Edit Dish", fontWeight = FontWeight.Bold, color = TextDark, fontSize = 20.sp)
                    Text(text = "Update dish details or recipe ingredients", fontSize = 12.sp, color = TextMuted)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 450.dp)
                ) {
                    Text(text = "DISH NAME", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = "PRICE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = editPrice,
                        onValueChange = { editPrice = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = "RECIPE INGREDIENTS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextMuted)
                    Spacer(modifier = Modifier.height(6.dp))

                    Surface(
                        color = Color.Black.copy(alpha = 0.03f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            if (editRecipeMap.isEmpty()) {
                                Text(
                                    text = "No ingredients added to recipe yet.",
                                    fontSize = 12.sp,
                                    color = TextMuted,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                editRecipeMap.forEach { (name, pair) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(text = name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextDark)
                                            Text(text = "${pair.first} ${pair.second} per unit", fontSize = 11.sp, color = TextMuted)
                                        }
                                        IconButton(onClick = { editRecipeMap.remove(name) }) {
                                            Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.Red, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedButton(
                                onClick = { showEditIngredientSheet = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryOrange),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("+ Add Ingredient to Recipe", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editName.isNotBlank()) {
                            val updatedPrice = editPrice.toDoubleOrNull() ?: dish.price
                            val finalMap = editRecipeMap.mapValues { it.value.first }
                            viewModel.updateDishWithRecipe(
                                dishId = dish.id,
                                name = editName.trim(),
                                price = updatedPrice,
                                recipeMap = finalMap,
                                fallbackName = dish.name
                            )
                            dishToEdit = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryOrange),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Update Dish", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { dishToEdit = null }) {
                    Text("Cancel", color = TextDark)
                }
            }
        )

        if (showEditIngredientSheet) {
            ModalBottomSheet(
                onDismissRequest = { showEditIngredientSheet = false },
                containerColor = CardSurfaceColor
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Text(text = "Select an Ingredient", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextDark)
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 300.dp)
                    ) {
                        items(viewModel.ingredients) { ing ->
                            val stock = getIngredientStock(ing)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.background,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        pickedEditIngredient = ing
                                        showEditIngredientSheet = false
                                        showEditQtyDialog = true
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = ing.name, fontWeight = FontWeight.Medium, color = TextDark, fontSize = 14.sp)
                                    Text(text = "Stock: $stock ${ing.unit}", fontSize = 12.sp, color = TextMuted)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showEditQtyDialog && pickedEditIngredient != null) {
            val picked = pickedEditIngredient!!
            var qtyInput by remember { mutableStateOf("") }

            AlertDialog(
                onDismissRequest = { showEditQtyDialog = false },
                shape = RoundedCornerShape(20.dp),
                containerColor = CardSurfaceColor,
                title = {
                    Text(text = "Amount for 1 unit of dish?", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextDark)
                },
                text = {
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it },
                        label = { Text("Amount (${picked.unit})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val amount = qtyInput.toDoubleOrNull() ?: 0.0
                            if (amount > 0.0) {
                                editRecipeMap[picked.name] = Pair(amount, picked.unit)
                                showEditQtyDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryOrange)
                    ) {
                        Text("Add to Recipe", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEditQtyDialog = false }) {
                        Text("Back", color = TextDark)
                    }
                }
            )
        }
    }

    dishToDelete?.let { dish ->
        AlertDialog(
            onDismissRequest = { dishToDelete = null },
            shape = RoundedCornerShape(20.dp),
            containerColor = CardSurfaceColor,
            title = {
                Text(text = "Delete ${dish.name}?", fontWeight = FontWeight.Bold, color = TextDark)
            },
            text = {
                Text(
                    text = "Are you sure you want to remove this dish from the menu?",
                    fontSize = 13.sp,
                    color = TextMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteDish(dishId = dish.id, dishName = dish.name)
                        dishToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { dishToDelete = null }) {
                    Text("Cancel", color = TextDark)
                }
            }
        )
    }

    if (showIngredientBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showIngredientBottomSheet = false },
            containerColor = CardSurfaceColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Text(text = "Select an Ingredient", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextDark)
                Text(text = "Pulls from your existing stock inventory", fontSize = 12.sp, color = TextMuted)
                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 300.dp)
                ) {
                    items(viewModel.ingredients) { ing ->
                        val stock = getIngredientStock(ing)
                        val isOutOfStock = stock <= 0.0

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isOutOfStock) Color.Red.copy(alpha = 0.08f) else MaterialTheme.colorScheme.background,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedIngredientForPicker = ing
                                    showIngredientBottomSheet = false
                                    showQuantityStepDialog = true
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = ing.name, fontWeight = FontWeight.Medium, color = TextDark, fontSize = 14.sp)
                                Text(
                                    text = if (isOutOfStock) "Out of stock" else "Stock: $stock ${ing.unit}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isOutOfStock) Color.Red else TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQuantityStepDialog && selectedIngredientForPicker != null) {
        val picked = selectedIngredientForPicker!!
        var qtyInput by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showQuantityStepDialog = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = CardSurfaceColor,
            title = {
                Text(text = "Amount for 1 unit of dish?", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextDark)
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it },
                        label = { Text("Amount (${picked.unit})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Amount required per 1 kg/liter batch.",
                        fontSize = 11.sp,
                        color = TextMuted
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amount = qtyInput.toDoubleOrNull() ?: 0.0
                        if (amount > 0.0) {
                            addRecipeMap[picked.name] = Pair(amount, picked.unit)
                            showQuantityStepDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryOrange)
                ) {
                    Text("Add to Recipe", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuantityStepDialog = false }) {
                    Text("Back", color = TextDark)
                }
            }
        )
    }

    selectedIngredientForRestock?.let { ingredient ->
        ActionQuantityDialog(
            title = "Restock ${ingredient.name}",
            actionLabel = "Restock",
            unit = ingredient.unit,
            onDismiss = { selectedIngredientForRestock = null },
            onConfirm = { amount, note ->
                viewModel.restock(ingredient.id, amount, note)
                selectedIngredientForRestock = null
            }
        )
    }

    selectedIngredientForUsage?.let { ingredient ->
        ActionQuantityDialog(
            title = "Record Usage (${ingredient.name})",
            actionLabel = "Record",
            unit = ingredient.unit,
            onDismiss = { selectedIngredientForUsage = null },
            onConfirm = { amount, note ->
                viewModel.recordUsage(ingredient.id, amount, note)
                selectedIngredientForUsage = null
            }
        )
    }

    // ── Cook / Serve Bulk Batch Confirmation Dialog ──────────────────────────
    selectedDishForCooking?.let { dish ->
        val parsedIngredients = getRecipeMap(dish)
        var batchInput by remember { mutableStateOf("1") }
        val enteredBatchSize = batchInput.toDoubleOrNull() ?: 1.0

        val maxCookable = remember(dish, viewModel.ingredients) {
            if (parsedIngredients.isEmpty()) return@remember 0.0
            parsedIngredients.entries.minOf { (ingredientName, requiredPerUnit) ->
                val matchingIng = viewModel.ingredients.find { it.name.equals(ingredientName, ignoreCase = true) }
                val stock = if (matchingIng != null) getIngredientStock(matchingIng) else 0.0
                val effectiveRequired = if (requiredPerUnit > stock && stock > 0.0) 1.0 else requiredPerUnit
                if (effectiveRequired > 0.0) stock / effectiveRequired else Double.MAX_VALUE
            }.let { if (it.isFinite() && it != Double.MAX_VALUE) it else 0.0 }
        }

        AlertDialog(
            onDismissRequest = { selectedDishForCooking = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = CardSurfaceColor,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.RestaurantMenu, contentDescription = null, tint = PrimaryOrange)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Cook ${dish.name}", fontWeight = FontWeight.Bold, color = TextDark, fontSize = 18.sp)
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        color = PrimaryOrange.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Max cookable with current stock: ${String.format("%.1f", maxCookable)} batch(es)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PrimaryOrange,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = "Batch / Servings:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = batchInput,
                        onValueChange = { batchInput = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = "Ingredients to deduct:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    Spacer(modifier = Modifier.height(4.dp))

                    parsedIngredients.forEach { (ingName, perUnit) ->
                        val totalDeduct = perUnit * enteredBatchSize
                        Text(
                            text = "• $ingName: ${String.format("%.2f", totalDeduct)}",
                            fontSize = 13.sp,
                            color = TextMuted
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deductIngredients(dish.id)
                        selectedDishForCooking = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryOrange),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Confirm & Cook", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedDishForCooking = null }) {
                    Text("Cancel", color = TextDark)
                }
            }
        )
    }
}