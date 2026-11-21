package com.fooddash.app.viewmodel

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.Category
import com.fooddash.app.model.MenuItem
import com.fooddash.app.repository.MenuRepository
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AdminMenuViewModel(
    private val menuRepo: MenuRepository = MenuRepository()
) : ViewModel() {

    var items by mutableStateOf<List<MenuItem>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var isRefreshing by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
    var successMessage by mutableStateOf<String?>(null)
    var snackbarMessage by mutableStateOf<String?>(null)
        private set

    // Search and Filter States
    var searchQuery by mutableStateOf("")
        private set
    var selectedCategoryFilter by mutableStateOf<String?>(null)
        private set
    var selectedStatusFilter by mutableStateOf<String?>(null)
        private set

    // Dynamic Category List
    var categories by mutableStateOf<List<Category>>(
        listOf(
            Category(id = "1", name = "Meals"),
            Category(id = "2", name = "Drinks"),
            Category(id = "3", name = "Snacks"),
            Category(id = "4", name = "Dessert")
        )
    )
        private set

    var editingItem by mutableStateOf<MenuItem?>(null)
    var showDialog by mutableStateOf(false)
    var fieldName by mutableStateOf("")
    var fieldPrice by mutableStateOf("")
    var fieldCategory by mutableStateOf("")
    var fieldDescription by mutableStateOf("")
    var fieldStock by mutableStateOf("")
    var fieldImageUrl by mutableStateOf("")

    // Track pending image upload Uri if user picked one before hitting save
    var pendingImageUri by mutableStateOf<Uri?>(null)
        private set

    // Bulk import state
    var showBulkDialog by mutableStateOf(false)
    var bulkText by mutableStateOf("")
    var isBulkImporting by mutableStateOf(false)
    var bulkErrorMessage by mutableStateOf<String?>(null)

    private var observeJob: Job? = null

    init {
        observeMenu()
        refreshMenu() // Force fetch server state on init to prevent stale UI
    }

    val filteredAdminItems: List<MenuItem>
        get() = items.filter { item ->
            val matchesSearch = item.name.contains(searchQuery, ignoreCase = true)
            val matchesCategory = selectedCategoryFilter == null || item.category == selectedCategoryFilter

            val stock = item.stock
            val matchesStatus = when (selectedStatusFilter) {
                "Available" -> item.available && !item.soldOut && (stock == null || stock > 0)
                "Sold Out" -> item.soldOut || (stock != null && stock <= 0)
                "Unavailable" -> !item.available
                else -> true
            }
            matchesSearch && matchesCategory && matchesStatus
        }

    fun onSearchQueryChange(query: String) {
        searchQuery = query
    }

    fun onCategoryFilterSelect(category: String?) {
        selectedCategoryFilter = category
    }

    fun onStatusFilterSelect(status: String?) {
        selectedStatusFilter = status
    }

    fun clearSnackbarMessage() {
        snackbarMessage = null
    }

    private fun observeMenu() {
        isLoading = true
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            menuRepo.observeAllItems().collect { menuList ->
                items = menuList
                isLoading = false
            }
        }
    }

    fun refreshMenu() {
        viewModelScope.launch {
            isRefreshing = true
            val result = menuRepo.getMenuItemsFromServer()
            result.onSuccess { freshList ->
                items = freshList
            }
            isRefreshing = false
        }
    }

    fun toggleAvailability(itemId: String, currentStatus: Boolean) {
        viewModelScope.launch {
            val updatedStatus = !currentStatus
            val target = items.find { it.id == itemId } ?: return@launch
            val updatedItem = target.copy(available = updatedStatus)
            items = items.map { if (it.id == itemId) updatedItem else it }

            menuRepo.updateAvailability(itemId, updatedStatus).onFailure {
                snackbarMessage = "Failed to update availability status."
            }
            refreshMenu()
        }
    }

    fun toggleSoldOut(itemId: String, currentStatus: Boolean) {
        viewModelScope.launch {
            val updatedStatus = !currentStatus
            val target = items.find { it.id == itemId } ?: return@launch
            val newStock = if (updatedStatus) 0 else if ((target.stock ?: 0) <= 0) 1 else target.stock

            val updatedItem = target.copy(soldOut = updatedStatus, stock = newStock)
            items = items.map { if (it.id == itemId) updatedItem else it }

            menuRepo.updateSoldOutStatus(itemId, updatedStatus).onFailure {
                snackbarMessage = "Failed to update sold out status."
            }
            refreshMenu()
        }
    }

    fun setBulkAvailability(isAvailable: Boolean) {
        viewModelScope.launch {
            items = items.map { it.copy(available = isAvailable) }
            val result = menuRepo.updateBulkAvailability(isAvailable)
            snackbarMessage = if (result.isFailure) {
                "Failed to update some items."
            } else {
                "All items set to ${if (isAvailable) "Available" else "Unavailable"}"
            }
            refreshMenu()
        }
    }

    fun deleteMenuItem(itemId: String) {
        viewModelScope.launch {
            menuRepo.deleteMenuItem(itemId)
                .onSuccess {
                    items = items.filterNot { it.id == itemId }
                    snackbarMessage = "Item deleted successfully."
                }
                .onFailure {
                    snackbarMessage = it.localizedMessage ?: "Failed to delete item."
                }
            refreshMenu()
        }
    }

    fun moveItemOrder(itemFrom: MenuItem, itemTo: MenuItem) {
        val mutableList = items.toMutableList()
        val indexFrom = mutableList.indexOf(itemFrom)
        val indexTo = mutableList.indexOf(itemTo)
        if (indexFrom != -1 && indexTo != -1) {
            mutableList.removeAt(indexFrom)
            mutableList.add(indexTo, itemFrom)
            items = mutableList
        }
    }

    fun openAddDialog() {
        editingItem = null
        fieldName = ""; fieldPrice = ""; fieldCategory = categories.first().name
        fieldDescription = ""; fieldStock = ""; fieldImageUrl = ""
        pendingImageUri = null
        showDialog = true
    }

    fun openEditDialog(item: MenuItem) {
        editingItem = item
        fieldName = item.name
        fieldPrice = item.price.toString()
        fieldCategory = item.category
        fieldDescription = item.description
        fieldStock = item.stock?.toString() ?: ""
        fieldImageUrl = item.imageUrl
        pendingImageUri = null
        showDialog = true
    }

    fun openDuplicateDialog(item: MenuItem) {
        editingItem = null
        fieldName = item.name
        fieldPrice = item.price.toString()
        fieldCategory = item.category
        fieldDescription = item.description
        fieldStock = item.stock?.toString() ?: ""
        fieldImageUrl = item.imageUrl
        pendingImageUri = null
        showDialog = true
    }

    fun openBulkDialog() {
        bulkText = ""
        bulkErrorMessage = null
        showBulkDialog = true
    }

    // Suspend function to upload image to Firebase Storage and return the permanent HTTPS URL
    suspend fun uploadImageToStorage(uri: Uri): String = suspendCancellableCoroutine { continuation ->
        val storageRef = FirebaseStorage.getInstance().reference
            .child("menu_images/${System.currentTimeMillis()}.jpg")

        storageRef.putFile(uri)
            .continueWithTask { task ->
                if (!task.isSuccessful) {
                    task.exception?.let { throw it }
                }
                storageRef.downloadUrl
            }
            .addOnSuccessListener { downloadUri ->
                val url = downloadUri.toString()
                continuation.resume(url)
            }
            .addOnFailureListener { e ->
                continuation.resumeWithException(e)
            }
    }

    fun uploadAndSetMenuItemImage(
        imageUri: Uri,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        pendingImageUri = imageUri
        fieldImageUrl = imageUri.toString() // temporary local preview
        onSuccess(imageUri.toString())
    }

    fun submitBulkImport() {
        val lines = bulkText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) {
            bulkErrorMessage = "Paste at least one item first."
            return
        }

        val parsedItems = mutableListOf<MenuItem>()
        for ((index, line) in lines.withIndex()) {
            val parts = line.split(",").map { it.trim() }
            if (parts.size < 4) {
                bulkErrorMessage = "Line ${index + 1} needs at least Name, Price, Category, Stock."
                return
            }
            val price = parts[1].toDoubleOrNull()
            val stock = parts[3].toIntOrNull()
            if (parts[0].isBlank() || price == null || stock == null) {
                bulkErrorMessage = "Line ${index + 1} has an invalid price or stock number."
                return
            }
            parsedItems.add(
                MenuItem(
                    name = parts[0],
                    price = price,
                    category = parts.getOrNull(2)?.ifBlank { "Meals" } ?: "Meals",
                    stock = stock,
                    soldOut = stock <= 0,
                    description = parts.getOrNull(4) ?: ""
                )
            )
        }

        isBulkImporting = true
        bulkErrorMessage = null
        viewModelScope.launch {
            var failCount = 0
            parsedItems.forEach { item ->
                menuRepo.addMenuItem(item).onFailure { failCount++ }
            }
            isBulkImporting = false
            if (failCount == 0) {
                successMessage = "Imported ${parsedItems.size} items!"
                showBulkDialog = false
                refreshMenu()
            } else {
                bulkErrorMessage = "$failCount of ${parsedItems.size} items failed to import."
            }
        }
    }

    fun saveItem(onComplete: (Boolean) -> Unit = {}) {
        val price = fieldPrice.toDoubleOrNull()
        val stock = fieldStock.toIntOrNull()

        if (fieldName.isBlank() || price == null) {
            errorMessage = "Please enter a valid dish name and price."
            onComplete(false)
            return
        }

        viewModelScope.launch {
            errorMessage = null
            var finalImageUrl = fieldImageUrl

            // If user selected a new image locally before saving, upload it to Firebase Storage right now!
            if (pendingImageUri != null) {
                try {
                    finalImageUrl = uploadImageToStorage(pendingImageUri!!)
                    fieldImageUrl = finalImageUrl
                    pendingImageUri = null
                } catch (e: Exception) {
                    errorMessage = e.localizedMessage ?: "Failed to upload image to Cloud."
                    onComplete(false)
                    return@launch
                }
            }

            val item = MenuItem(
                id = editingItem?.id ?: "",
                name = fieldName.trim(),
                price = price,
                category = fieldCategory.ifBlank { "Meals" },
                description = fieldDescription.trim(),
                stock = stock,
                servingsAvailable = stock,
                soldOut = if (editingItem != null && fieldStock.isBlank()) {
                    editingItem!!.soldOut
                } else {
                    stock != null && stock <= 0
                },
                imageUrl = finalImageUrl.trim(),
                available = editingItem?.available ?: true,
                createdAt = editingItem?.createdAt
            )

            val result = if (editingItem == null) menuRepo.addMenuItem(item)
            else menuRepo.updateMenuItem(item)

            result.onSuccess {
                successMessage = if (editingItem == null) "Item added!" else "Item updated!"
                showDialog = false
                refreshMenu()
                onComplete(true)
            }.onFailure {
                errorMessage = it.localizedMessage ?: "Failed to save."
                onComplete(false)
            }
        }
    }

    fun deleteItem(itemId: String) {
        viewModelScope.launch {
            menuRepo.deleteMenuItem(itemId).onSuccess {
                successMessage = "Item deleted."
                refreshMenu()
            }.onFailure {
                errorMessage = it.localizedMessage ?: "Failed to delete."
            }
        }
    }
}