package com.fooddash.app.screens.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fooddash.app.model.Ingredient
import com.fooddash.app.viewmodel.InventoryViewModel
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditIngredientScreen(
    viewModel: InventoryViewModel,
    ingredientId: String? = null,
    onNavigateBack: () -> Unit
) {
    val ingredients by viewModel.ingredients.collectAsState()
    val existingIngredient = remember(ingredients, ingredientId) {
        ingredients.find { it.id == ingredientId }
    }

    var name by remember { mutableStateOf(existingIngredient?.name ?: "") }
    var category by remember { mutableStateOf(existingIngredient?.category ?: "") }
    var unit by remember { mutableStateOf(existingIngredient?.unit ?: "kg") }
    var stockQuantityText by remember { mutableStateOf(existingIngredient?.stockQuantity?.toString() ?: "0.0") }
    var lowStockThresholdText by remember { mutableStateOf(existingIngredient?.lowStockThreshold?.toString() ?: "5.0") }
    var expiryDateText by remember {
        mutableStateOf(
            existingIngredient?.expiryDate?.let {
                SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(it.toDate())
            } ?: ""
        )
    }
    var editReason by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existingIngredient == null) "Add New Ingredient" else "Edit Ingredient") },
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
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Ingredient Name*") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                label = { Text("Category* (e.g. Produce, Meat, Grains)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = unit,
                onValueChange = { unit = it },
                label = { Text("Unit of Measurement* (kg, L, g, ml, pcs)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = stockQuantityText,
                onValueChange = { stockQuantityText = it },
                label = { Text("Initial Stock Quantity*") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                enabled = existingIngredient == null, // Edits to current stock go through actions/adjustment
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = lowStockThresholdText,
                onValueChange = { lowStockThresholdText = it },
                label = { Text("Low Stock Alert Threshold*") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = expiryDateText,
                onValueChange = { expiryDateText = it },
                label = { Text("Expiry Date (YYYY-MM-DD) (Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            if (existingIngredient != null) {
                OutlinedTextField(
                    value = editReason,
                    onValueChange = { editReason = it },
                    label = { Text("Reason for Editing") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
            }

            errorMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(8.dp))
            }

            Button(
                onClick = {
                    val stock = stockQuantityText.toDoubleOrNull()
                    val threshold = lowStockThresholdText.toDoubleOrNull()
                    val parsedExpiry: Timestamp? = if (expiryDateText.isNotBlank()) {
                        try {
                            val format = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                            val date: Date? = format.parse(expiryDateText.trim())
                            date?.let { Timestamp(it) }
                        } catch (e: Exception) {
                            null
                        }
                    } else null

                    if (name.isBlank() || category.isBlank() || unit.isBlank()) {
                        errorMessage = "Please fill in all required fields marked with *"
                    } else if (stock == null || stock < 0.0) {
                        errorMessage = "Please enter a valid non-negative initial stock quantity"
                    } else if (threshold == null || threshold < 0.0) {
                        errorMessage = "Please enter a valid non-negative low stock threshold"
                    } else if (expiryDateText.isNotBlank() && parsedExpiry == null) {
                        errorMessage = "Expiry date must be in YYYY-MM-DD format"
                    } else {
                        if (existingIngredient == null) {
                            viewModel.addIngredient(name, category, unit, stock, threshold, parsedExpiry)
                        } else {
                            viewModel.updateIngredient(
                                id = existingIngredient.id,
                                name = name,
                                category = category,
                                unit = unit,
                                currentStock = existingIngredient.stockQuantity,
                                lowStockThreshold = threshold,
                                expiryDate = parsedExpiry,
                                editReason = editReason
                            )
                        }
                        onNavigateBack()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(if (existingIngredient == null) "Save Ingredient" else "Update Ingredient")
            }
        }
    }
}