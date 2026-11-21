package com.fooddash.app.screens.admin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.model.MenuItem
import com.fooddash.app.ui.theme.*
import com.fooddash.app.viewmodel.InventoryViewModel

@Composable
fun DishMenuScreen(
    viewModel: InventoryViewModel,
    onEditDish: ((MenuItem) -> Unit)? = null,
    onDeleteDish: ((String) -> Unit)? = null
) {
    val menuItems by viewModel.menuItems.collectAsState()
    val successMessage by viewModel.successMessage.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    var selectedDishForCooking by remember { mutableStateOf<MenuItem?>(null) }
    var dishToDelete by remember { mutableStateOf<MenuItem?>(null) }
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
                        Text(
                            text = "• No ingredients specified",
                            fontSize = 13.sp,
                            color = Brown50
                        )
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

    // Delete Confirmation Dialog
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
        containerColor = Cream10
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Text(
                text = "Dish Menu (Auto-Deduct)",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Brown90
            )
            Text(
                text = "Tap a dish to cook and automatically deduct required stock.",
                fontSize = 12.sp,
                color = Brown50
            )

            Spacer(modifier = Modifier.height(16.dp))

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
                                Text(
                                    text = "Recipe ingredients:",
                                    fontSize = 11.sp,
                                    color = Brown50,
                                    fontWeight = FontWeight.Bold
                                )

                                if (parsedIngredients.isEmpty()) {
                                    Text(
                                        text = "• None added",
                                        fontSize = 11.sp,
                                        color = Brown50
                                    )
                                } else {
                                    parsedIngredients.forEach { (ing, qty) ->
                                        Text(
                                            text = "• $ing: $qty",
                                            fontSize = 11.sp,
                                            color = Brown50
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // Action Buttons Row: Edit, Delete, & Cook/Serve
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = { onEditDish?.invoke(dish) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Brown50, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = { dishToDelete = dish },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFD32F2F), modifier = Modifier.size(16.dp))
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = OrangeLight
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