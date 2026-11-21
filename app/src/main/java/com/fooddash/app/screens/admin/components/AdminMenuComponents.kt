package com.fooddash.app.screens.admin.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fooddash.app.model.MenuItem
import com.fooddash.app.viewmodel.AdminMenuViewModel
import java.util.Locale

@Composable
fun CategoryPill(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) PrimaryOrange else CardSurfaceColor,
        border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, CardBorderColor),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (isSelected) Color.White else TextMuted,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun AdminCustomTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    singleLine: Boolean = true,
    minLines: Int = 1,
    readOnly: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp, color = TextMuted) },
        singleLine = singleLine,
        minLines = minLines,
        readOnly = readOnly,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PrimaryOrange,
            unfocusedBorderColor = CardBorderColor,
            focusedLabelColor = PrimaryOrange,
            unfocusedLabelColor = TextMuted,
            focusedTextColor = TextDark,
            unfocusedTextColor = TextDark,
            disabledTextColor = TextDark,
            disabledBorderColor = CardBorderColor,
            disabledLabelColor = TextMuted
        )
    )
}

@Composable
fun StyledAdminMenuItemCard(
    item: MenuItem,
    onToggleAvailable: () -> Unit,
    onToggleSoldOut: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardSurfaceColor,
        border = androidx.compose.foundation.BorderStroke(1.dp, CardBorderColor),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Dish Image
                Box(modifier = Modifier.size(76.dp)) {
                    AsyncImage(
                        model = item.imageUrl.ifBlank { "https://via.placeholder.com/150" },
                        contentDescription = item.name,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(PrimaryOrange.copy(alpha = 0.15f)),
                        contentScale = ContentScale.Crop
                    )

                    if (item.featured) {
                        Surface(
                            shape = CircleShape,
                            color = PrimaryOrange,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(4.dp)
                                .size(18.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.Star,
                                    contentDescription = "Featured",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(12.dp))

                // Item Details
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = TextDark
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = "₱${String.format(Locale.US, "%.2f", item.price)}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PrimaryOrange
                        )
                        Text("•", fontSize = 10.sp, color = TextMuted)
                        Text(
                            text = item.category,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextMuted
                        )
                    }

                    Text(
                        text = "Prep: ${item.prepTimeMinutes} mins | Servings: ${item.effectiveStock ?: "∞"}",
                        fontSize = 10.sp,
                        color = TextMuted
                    )

                    Spacer(Modifier.height(4.dp))

                    val servings = item.effectiveStock
                    val (statusLabel, statusBg, statusColor) = when {
                        !item.available -> Triple("Hidden", Color(0xFFF2EFE9), Color(0xFF756860))
                        item.soldOut || (servings != null && servings <= 0) -> Triple("Sold Out", Color(0xFFFFEBEE), Color(0xFFC62828))
                        else -> Triple("Available", Color(0xFFE8F5E9), Color(0xFF2E7D32))
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = statusBg
                    ) {
                        Text(
                            text = statusLabel,
                            color = statusColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                // Controls
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Active", fontSize = 10.sp, color = TextMuted, fontWeight = FontWeight.Bold)
                        Switch(
                            checked = item.available,
                            onCheckedChange = { onToggleAvailable() },
                            modifier = Modifier.scale(0.65f),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PrimaryOrange,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = CardBorderColor
                            )
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Sold Out", fontSize = 10.sp, color = TextMuted, fontWeight = FontWeight.Bold)
                        Checkbox(
                            checked = item.soldOut,
                            onCheckedChange = { onToggleSoldOut() },
                            modifier = Modifier.scale(0.65f),
                            colors = CheckboxDefaults.colors(
                                checkedColor = Color(0xFFD32F2F),
                                uncheckedColor = TextMuted
                            )
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = CardBorderColor)

            // Bottom Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    onMoveUp?.let {
                        IconButton(onClick = it, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Move Up", tint = TextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                    onMoveDown?.let {
                        IconButton(onClick = it, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "Move Down", tint = TextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PrimaryOrange.copy(alpha = 0.15f),
                        modifier = Modifier.clickable { onEdit() }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = PrimaryOrange, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PrimaryOrange)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFFFEBEE),
                        modifier = Modifier.clickable { onDelete() }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Color(0xFFD32F2F), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD32F2F))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditMenuItemDialog(
    viewModel: AdminMenuViewModel,
    onPickImage: () -> Unit,
    onDismiss: () -> Unit
) {
    var isSaving by remember { mutableStateOf(false) }
    var categoryExpanded by remember { mutableStateOf(false) }

    // Use Firestore categories if available, otherwise fall back to standard defaults
    val categoryOptions = remember(viewModel.categories) {
        if (viewModel.categories.isNotEmpty()) {
            viewModel.categories.map { it.name }
        } else {
            listOf("Meals", "Drinks", "Snacks", "Dessert")
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = CardSurfaceColor,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = PrimaryOrange.copy(alpha = 0.15f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (viewModel.editingItem == null) Icons.Filled.Add else Icons.Filled.Edit,
                            contentDescription = null,
                            tint = PrimaryOrange,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = if (viewModel.editingItem == null) "New Menu Item" else "Edit Item Details",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextDark
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                AdminCustomTextField(value = viewModel.fieldName, onValueChange = { viewModel.fieldName = it }, label = "Dish Title")
                AdminCustomTextField(value = viewModel.fieldPrice, onValueChange = { viewModel.fieldPrice = it }, label = "Price (₱)")

                // Category Dropdown Selector
                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = { categoryExpanded = !categoryExpanded }
                ) {
                    OutlinedTextField(
                        value = viewModel.fieldCategory.ifBlank { "Select Category" },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category", fontSize = 12.sp, color = TextMuted) },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryOrange,
                            unfocusedBorderColor = CardBorderColor,
                            focusedLabelColor = PrimaryOrange,
                            unfocusedLabelColor = TextMuted,
                            focusedTextColor = TextDark,
                            unfocusedTextColor = TextDark
                        )
                    )

                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false },
                        modifier = Modifier.background(CardSurfaceColor)
                    ) {
                        categoryOptions.forEach { categoryName ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = categoryName,
                                        color = TextDark,
                                        fontWeight = if (viewModel.fieldCategory == categoryName) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    viewModel.fieldCategory = categoryName
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }

                AdminCustomTextField(value = viewModel.fieldStock, onValueChange = { viewModel.fieldStock = it }, label = "Servings Stock")

                if (viewModel.fieldImageUrl.isNotBlank()) {
                    AsyncImage(
                        model = viewModel.fieldImageUrl,
                        contentDescription = "Preview",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PrimaryOrange.copy(alpha = 0.1f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, PrimaryOrange.copy(alpha = 0.3f)),
                    modifier = Modifier.clickable(enabled = !isSaving) { onPickImage() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = PrimaryOrange, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (viewModel.fieldImageUrl.isBlank()) "Choose Photo from Gallery" else "Change Photo",
                            color = PrimaryOrange,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                AdminCustomTextField(
                    value = viewModel.fieldImageUrl,
                    onValueChange = {},
                    label = "Cloud Image Direct URL (HTTPS)",
                    readOnly = true
                )

                AdminCustomTextField(value = viewModel.fieldDescription, onValueChange = { viewModel.fieldDescription = it }, label = "Description", singleLine = false, minLines = 2)

                viewModel.errorMessage?.let { err ->
                    Text(err, color = Color(0xFFD32F2F), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isSaving = true
                    viewModel.saveItem { success ->
                        isSaving = false
                        if (success) {
                            onDismiss()
                        }
                    }
                },
                enabled = !isSaving && viewModel.fieldImageUrl.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryOrange,
                    disabledContainerColor = PrimaryOrange.copy(alpha = 0.5f)
                )
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("Saving...", color = Color.White, fontWeight = FontWeight.Bold)
                } else {
                    Text("Save Changes", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving
            ) {
                Text("Cancel", color = TextMuted, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun DeleteMenuItemDialog(
    itemName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurfaceColor,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Delete Dish", fontWeight = FontWeight.Bold, color = TextDark) },
        text = { Text("Are you sure you want to remove '$itemName' from your menu?", color = TextMuted) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
            ) {
                Text("Delete Item", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextMuted)
            }
        }
    )
}

@Composable
fun BulkStatusDialog(
    isAvailable: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurfaceColor,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Bulk Status Update", fontWeight = FontWeight.Bold, color = TextDark) },
        text = { Text("Mark ALL catalog items as ${if (isAvailable) "AVAILABLE" else "UNAVAILABLE"}?", color = TextMuted) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryOrange)
            ) {
                Text("Apply to All", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextMuted)
            }
        }
    )
}