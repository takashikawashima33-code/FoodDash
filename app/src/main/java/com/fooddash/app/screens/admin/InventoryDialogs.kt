package com.fooddash.app.screens.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fooddash.app.model.Ingredient

@Composable
fun RestockDialog(
    ingredient: Ingredient,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, note: String) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restock: ${ingredient.name}") },
        text = {
            Column {
                Text("Current Stock: ${ingredient.stockQuantity} ${ingredient.unit}")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorText = null },
                    label = { Text("Quantity to Add (${ingredient.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = errorText != null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note / Supplier (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (amount == null || amount <= 0) {
                        errorText = "Enter a valid amount greater than 0"
                    } else {
                        onConfirm(amount, note.trim())
                    }
                }
            ) {
                Text("Restock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun UsageDialog(
    ingredient: Ingredient,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, note: String) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Usage: ${ingredient.name}") },
        text = {
            Column {
                Text("Available Stock: ${ingredient.stockQuantity} ${ingredient.unit}")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorText = null },
                    label = { Text("Quantity Used (${ingredient.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = errorText != null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Usage Purpose / Note (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (amount == null || amount <= 0) {
                        errorText = "Enter a valid amount greater than 0"
                    } else if (amount > ingredient.stockQuantity) {
                        errorText = "Amount exceeds current stock (${ingredient.stockQuantity})"
                    } else {
                        onConfirm(amount, note.trim())
                    }
                }
            ) {
                Text("Record Usage")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AdjustmentDialog(
    ingredient: Ingredient,
    onDismiss: () -> Unit,
    onConfirm: (newQuantity: Double, reason: String) -> Unit
) {
    var newQuantityText by remember { mutableStateOf(ingredient.stockQuantity.toString()) }
    var selectedReason by remember { mutableStateOf("Waste") }
    var customReason by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val reasons = listOf("Waste", "Spoilage", "Miscount", "Other")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust Stock: ${ingredient.name}") },
        text = {
            Column {
                Text("Current Recorded Stock: ${ingredient.stockQuantity} ${ingredient.unit}")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = newQuantityText,
                    onValueChange = { newQuantityText = it; errorText = null },
                    label = { Text("Corrected Quantity (${ingredient.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = errorText != null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text("Reason for Adjustment*", fontWeight = FontWeight.Bold)
                reasons.forEach { reason ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = (selectedReason == reason),
                            onClick = { selectedReason = reason }
                        )
                        Text(reason)
                    }
                }
                if (selectedReason == "Other") {
                    OutlinedTextField(
                        value = customReason,
                        onValueChange = { customReason = it },
                        label = { Text("Specify Other Reason*") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                errorText?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val newQty = newQuantityText.toDoubleOrNull()
                    val finalReason = if (selectedReason == "Other") customReason.trim() else selectedReason
                    if (newQty == null || newQty < 0) {
                        errorText = "Enter a valid positive stock quantity"
                    } else if (finalReason.isBlank()) {
                        errorText = "Please provide a reason for adjustment"
                    } else {
                        onConfirm(newQty, finalReason)
                    }
                }
            ) {
                Text("Adjust Stock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun DeleteConfirmationDialog(
    ingredientName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Ingredient") },
        text = { Text("Are you sure you want to permanently delete '$ingredientName'? This action cannot be undone.") },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Delete", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}