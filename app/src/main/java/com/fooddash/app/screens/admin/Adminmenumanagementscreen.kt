package com.fooddash.app.screens.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.model.MenuItem
import com.fooddash.app.screens.admin.components.*
import com.fooddash.app.viewmodel.AdminMenuViewModel

enum class MenuSortOption(val label: String) {
    DEFAULT("Default Order"),
    NAME_ASC("Name (A-Z)"),
    NAME_DESC("Name (Z-A)"),
    PRICE_LOW_HIGH("Price (Low to High)"),
    PRICE_HIGH_LOW("Price (High to Low)")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminMenuManagementScreen(
    viewModel: AdminMenuViewModel,
    onNavigateToAddItem: () -> Unit,
    onNavigateToEditItem: (String) -> Unit,
    onNavigateToCategories: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    onTabSelected: (AdminTab) -> Unit
) {
    var itemToDelete by remember { mutableStateOf<MenuItem?>(null) }
    var showBulkDialog by remember { mutableStateOf<Boolean?>(null) }
    var selectedSortOption by remember { mutableStateOf(MenuSortOption.DEFAULT) }
    var showSortMenu by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { imageUri ->
            val storageRef = com.google.firebase.storage.FirebaseStorage.getInstance().reference
                .child("menu_images/${System.currentTimeMillis()}.jpg")

            storageRef.putFile(imageUri)
                .continueWithTask { task ->
                    if (!task.isSuccessful) {
                        task.exception?.let { throw it }
                    }
                    storageRef.downloadUrl
                }
                .addOnSuccessListener { downloadUri ->
                    // Instantly sets the permanent HTTPS URL to the form preview and text field!
                    viewModel.fieldImageUrl = downloadUri.toString()
                }
                .addOnFailureListener { e ->
                    viewModel.errorMessage = e.localizedMessage ?: "Failed to upload image"
                }
        }
    }

    LaunchedEffect(viewModel.snackbarMessage) {
        viewModel.snackbarMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearSnackbarMessage()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background, // Dynamic dark/light background
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Menu Catalog",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp,
                            color = TextDark
                        )
                        Text(
                            "Manage availability, pricing & items",
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextDark
                            )
                        }
                    }
                },
                actions = {
                    Button(
                        onClick = { viewModel.openAddDialog() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryOrange,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Add Item", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            AdminBottomBar(
                current = AdminTab.MENU,
                onTabSelected = onTabSelected
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            // Search Bar Component
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                OutlinedTextField(
                    value = viewModel.searchQuery,
                    onValueChange = { viewModel.onSearchQueryChange(it) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search dishes, drinks, appetizers...", color = TextMuted, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = PrimaryOrange) },
                    trailingIcon = {
                        if (viewModel.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear", tint = TextMuted)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CardSurfaceColor,
                        unfocusedContainerColor = CardSurfaceColor,
                        focusedBorderColor = PrimaryOrange,
                        unfocusedBorderColor = CardBorderColor,
                        focusedTextColor = TextDark,
                        unfocusedTextColor = TextDark
                    )
                )
            }

            // Categories Filter Bar
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    CategoryPill(
                        title = "All Items",
                        isSelected = viewModel.selectedCategoryFilter == null,
                        onClick = { viewModel.onCategoryFilterSelect(null) }
                    )
                }
                items(viewModel.categories) { cat ->
                    CategoryPill(
                        title = cat.name,
                        isSelected = viewModel.selectedCategoryFilter == cat.name,
                        onClick = { viewModel.onCategoryFilterSelect(cat.name) }
                    )
                }
            }

            // Status Filter & Sort Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val statusMap = listOf(
                        null to "All Status",
                        "Available" to "Available",
                        "Sold Out" to "Sold Out",
                        "Unavailable" to "Hidden"
                    )
                    items(statusMap) { (status, label) ->
                        val selected = viewModel.selectedStatusFilter == status
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) TextDark else CardSurfaceColor,
                            border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, CardBorderColor),
                            modifier = Modifier.clickable { viewModel.onStatusFilterSelect(status) }
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else TextMuted,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Sorting Trigger Button
                Box {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CardSurfaceColor,
                        border = androidx.compose.foundation.BorderStroke(1.dp, CardBorderColor),
                        modifier = Modifier.clickable { showSortMenu = true }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort", tint = PrimaryOrange, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = TextDark, modifier = Modifier.size(16.dp))
                        }
                    }

                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        modifier = Modifier.background(CardSurfaceColor)
                    ) {
                        MenuSortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextDark) },
                                onClick = {
                                    selectedSortOption = option
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // Quick Bulk Actions Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Quick Controls",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextMuted
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Set All Active",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2E7D32),
                        modifier = Modifier.clickable { showBulkDialog = true }
                    )
                    Text("•", fontSize = 11.sp, color = TextMuted)
                    Text(
                        text = "Set All Inactive",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFD32F2F),
                        modifier = Modifier.clickable { showBulkDialog = false }
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // Main Menu List View
            if (viewModel.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrimaryOrange)
                }
            } else {
                val baseItems = viewModel.filteredAdminItems
                val sortedItems = remember(baseItems, selectedSortOption) {
                    when (selectedSortOption) {
                        MenuSortOption.NAME_ASC -> baseItems.sortedBy { it.name.lowercase() }
                        MenuSortOption.NAME_DESC -> baseItems.sortedByDescending { it.name.lowercase() }
                        MenuSortOption.PRICE_LOW_HIGH -> baseItems.sortedBy { it.price }
                        MenuSortOption.PRICE_HIGH_LOW -> baseItems.sortedByDescending { it.price }
                        MenuSortOption.DEFAULT -> baseItems
                    }
                }

                if (sortedItems.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.RestaurantMenu, contentDescription = null, tint = TextMuted.copy(alpha = 0.5f), modifier = Modifier.size(56.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("No menu items match your filter.", color = TextMuted, fontSize = 14.sp)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp, start = 16.dp, end = 16.dp, top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(
                            items = sortedItems,
                            key = { _, item -> item.id }
                        ) { index, item ->
                            StyledAdminMenuItemCard(
                                item = item,
                                onToggleAvailable = { viewModel.toggleAvailability(item.id, item.available) },
                                onToggleSoldOut = { viewModel.toggleSoldOut(item.id, item.soldOut) },
                                onEdit = { viewModel.openEditDialog(item) },
                                onDelete = { itemToDelete = item },
                                onMoveUp = if (index > 0 && selectedSortOption == MenuSortOption.DEFAULT) {
                                    { viewModel.moveItemOrder(item, sortedItems[index - 1]) }
                                } else null,
                                onMoveDown = if (index < sortedItems.size - 1 && selectedSortOption == MenuSortOption.DEFAULT) {
                                    { viewModel.moveItemOrder(item, sortedItems[index + 1]) }
                                } else null
                            )
                        }
                    }
                }
            }
        }
    }

    // Add / Edit Modal Dialog
    if (viewModel.showDialog) {
        AddEditMenuItemDialog(
            viewModel = viewModel,
            onPickImage = { imagePickerLauncher.launch("image/*") },
            onDismiss = { viewModel.showDialog = false }
        )
    }

    // Delete Confirmation Modal Dialog
    itemToDelete?.let { item ->
        DeleteMenuItemDialog(
            itemName = item.name,
            onConfirm = {
                viewModel.deleteMenuItem(item.id)
                itemToDelete = null
            },
            onDismiss = { itemToDelete = null }
        )
    }

    // Bulk Status Confirmation Modal Dialog
    showBulkDialog?.let { isAvailable ->
        BulkStatusDialog(
            isAvailable = isAvailable,
            onConfirm = {
                viewModel.setBulkAvailability(isAvailable)
                showBulkDialog = null
            },
            onDismiss = { showBulkDialog = null }
        )
    }
}