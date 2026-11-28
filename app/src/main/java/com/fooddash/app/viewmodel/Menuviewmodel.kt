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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageReference
import com.google.firebase.storage.UploadTask
import com.google.firebase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

enum class SortOption(val label: String) {
    POPULAR("Popular"),
    PRICE_LOW("Price: Low"),
    PRICE_HIGH("Price: High"),
    RATING("Top Rated"),
    NAME("Name A–Z")
}

class MenuViewModel(
    private val repository: MenuRepository = MenuRepository()
) : ViewModel() {

    // ── Firestore streams ─────────────────────────────────────────────────────

    var allItems by mutableStateOf<List<MenuItem>>(emptyList())
        private set

    var visibleItems by mutableStateOf<List<MenuItem>>(emptyList())
        private set

    var categories by mutableStateOf<List<Category>>(emptyList())
        private set

    var isLoading by mutableStateOf(true)
        private set

    // ── Filter / search / sort state ──────────────────────────────────────────

    var searchQuery by mutableStateOf("")

    var selectedCategoryFilter by mutableStateOf<String?>(null)
        private set

    var selectedStatusFilter by mutableStateOf<String?>(null)
        private set

    var selectedSort by mutableStateOf(SortOption.POPULAR)
        private set

    // Backward-compat alias
    var selectedCategory: String?
        get() = selectedCategoryFilter
        set(value) { selectedCategoryFilter = value }

    // ── Snackbar ──────────────────────────────────────────────────────────────

    var snackbarMessage by mutableStateOf<String?>(null)
        private set

    // ── Admin dialog fields ───────────────────────────────────────────────────

    var showDialog       by mutableStateOf(false)
    var editingItem      by mutableStateOf<MenuItem?>(null)
        private set

    var fieldName        by mutableStateOf("")
    var fieldPrice       by mutableStateOf("")
    var fieldCategory    by mutableStateOf("")
    var fieldStock       by mutableStateOf("")
    var fieldDescription by mutableStateOf("")
    var errorMessage     by mutableStateOf<String?>(null)

    // ── Derived lists ─────────────────────────────────────────────────────────
    // .toList() on every return creates a NEW stable snapshot, preventing the
    // "concurrent change during composition" crash caused by Firestore listeners
    // updating the source list while Compose reads the derived list during measure.

    val filteredItems: List<MenuItem>
        get() = try {
            val base = if (selectedCategoryFilter != null)
                visibleItems.filter {
                    it.category.equals(selectedCategoryFilter, ignoreCase = true)
                }
            else visibleItems

            val searched = if (searchQuery.isBlank()) base
            else base.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                        it.description.contains(searchQuery, ignoreCase = true)
            }

            when (selectedSort) {
                SortOption.POPULAR    -> searched.sortedByDescending { it.ratingCount }
                SortOption.PRICE_LOW  -> searched.sortedBy { it.price }
                SortOption.PRICE_HIGH -> searched.sortedByDescending { it.price }
                SortOption.RATING     -> searched.sortedByDescending { it.rating }
                SortOption.NAME       -> searched.sortedBy { it.name }
            }.toList()                       // ← stable snapshot
        } catch (e: ConcurrentModificationException) {
            emptyList()
        }

    val filteredAdminItems: List<MenuItem>
        get() = try {
            allItems.filter { item ->
                val matchesSearch = searchQuery.isBlank() ||
                        item.name.contains(searchQuery, ignoreCase = true) ||
                        item.description.contains(searchQuery, ignoreCase = true)
                val matchesCategory = selectedCategoryFilter == null ||
                        item.category == selectedCategoryFilter
                val servings = item.servingsAvailable
                val matchesStatus = when (selectedStatusFilter) {
                    "Available"   -> item.available && !item.soldOut &&
                            (servings == null || servings > 0)
                    "Unavailable" -> !item.available
                    "Sold Out"    -> item.available &&
                            (item.soldOut || (servings != null && servings <= 0))
                    else          -> true
                }
                matchesSearch && matchesCategory && matchesStatus
            }.toList()                       // ← stable snapshot
        } catch (e: ConcurrentModificationException) {
            emptyList()
        }

    val featuredItems: List<MenuItem>
        get() = try {
            visibleItems.filter { it.featured }.sortedBy { it.sortOrder }.toList()
        } catch (e: ConcurrentModificationException) {   // ← stable snapshot
            emptyList()
        }

    // ── Jobs & Auth ───────────────────────────────────────────────────────────

    private var allItemsJob:     Job? = null
    private var visibleItemsJob: Job? = null
    private var categoriesJob:   Job? = null
    private val auth    = FirebaseAuth.getInstance()
    private val storage: FirebaseStorage = Firebase.storage

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        if (firebaseAuth.currentUser != null) observeData()
    }

    init {
        auth.addAuthStateListener(authStateListener)
        if (auth.currentUser != null) observeData()
    }

    // Dispatchers.Main ensures Firestore snapshot callbacks always update
    // Compose state on the main thread — eliminates the concurrent-modification crash.
    private fun observeData() {
        isLoading = true

        categoriesJob?.cancel()
        categoriesJob = viewModelScope.launch(Dispatchers.Main) {
            repository.observeCategories()
                .catch { e -> snackbarMessage = "Failed to load categories: ${e.message}" }
                .collect { list -> categories = list.toList() }   // ← stable snapshot
        }

        allItemsJob?.cancel()
        allItemsJob = viewModelScope.launch(Dispatchers.Main) {
            repository.observeAllItems()
                .catch { e ->
                    snackbarMessage = "Failed to load menu items: ${e.message}"
                    isLoading = false
                }
                .collect { list ->
                    allItems  = list.toList()                      // ← stable snapshot
                    isLoading = false
                }
        }

        visibleItemsJob?.cancel()
        visibleItemsJob = viewModelScope.launch(Dispatchers.Main) {
            repository.observeVisibleItems()
                .catch { e -> snackbarMessage = "Failed to load visible items: ${e.message}" }
                .collect { list -> visibleItems = list.toList() } // ← stable snapshot
        }
    }

    // ── Filter / sort actions ─────────────────────────────────────────────────

    fun onSearchQueryChange(query: String) {
        searchQuery = query
        if (query.isNotBlank()) selectedCategoryFilter = null
    }

    fun selectCategory(category: String?) {
        selectedCategoryFilter = category
        selectedSort = SortOption.POPULAR
    }

    fun onCategoryFilterSelect(category: String?) { selectedCategoryFilter = category }
    fun onStatusFilterSelect(status: String?)     { selectedStatusFilter   = status   }
    fun onSortSelected(sort: SortOption)          { selectedSort           = sort     }

    fun clearFilters() {
        selectedCategoryFilter = null
        searchQuery            = ""
        selectedSort           = SortOption.POPULAR
    }

    // ── Admin dialog ──────────────────────────────────────────────────────────

    fun openAddDialog() {
        editingItem      = null
        fieldName        = ""
        fieldPrice       = ""
        fieldCategory    = ""
        fieldStock       = ""
        fieldDescription = ""
        errorMessage     = null
        showDialog       = true
    }

    fun openEditDialog(item: MenuItem) {
        editingItem      = item
        fieldName        = item.name
        fieldPrice       = if (item.price > 0) item.price.toString() else ""
        fieldCategory    = item.category
        fieldStock       = item.servingsAvailable?.toString() ?: ""
        fieldDescription = item.description
        errorMessage     = null
        showDialog       = true
    }

    fun saveItem() {
        if (fieldName.isBlank()) { errorMessage = "Please enter an item name."; return }
        val priceVal = fieldPrice.toDoubleOrNull()
        if (priceVal == null || priceVal < 0) {
            errorMessage = "Please enter a valid price."; return
        }
        val stockVal    = fieldStock.toIntOrNull()
        val currentEdit = editingItem
        val itemToSave  = if (currentEdit != null) {
            currentEdit.copy(
                name              = fieldName.trim(),
                price             = priceVal,
                category          = fieldCategory.ifBlank { "Uncategorized" },
                servingsAvailable = stockVal,
                description       = fieldDescription.trim()
            )
        } else {
            MenuItem(
                id                = "",
                name              = fieldName.trim(),
                price             = priceVal,
                category          = fieldCategory.ifBlank { "Uncategorized" },
                available         = true,
                soldOut           = false,
                servingsAvailable = stockVal,
                description       = fieldDescription.trim()
            )
        }
        saveMenuItem(itemToSave, isEdit = currentEdit != null)
        showDialog = false
    }

    // ── CRUD ──────────────────────────────────────────────────────────────────

    fun refresh() {
        viewModelScope.launch {
            isLoading = true
            repository.getMenuItemsFromServer()
                .onSuccess { items -> allItems = items.toList() } // ← stable snapshot
            isLoading = false
            observeData()
        }
    }

    fun toggleAvailability(itemId: String, currentStatus: Boolean) {
        viewModelScope.launch {
            repository.updateAvailability(itemId, !currentStatus)
                .onFailure { snackbarMessage = "Failed to update availability: ${it.message}" }
        }
    }

    fun toggleSoldOut(itemId: String, currentStatus: Boolean) {
        viewModelScope.launch {
            repository.updateSoldOutStatus(itemId, !currentStatus)
                .onFailure { snackbarMessage = "Failed to update status: ${it.message}" }
        }
    }

    fun setBulkAvailability(available: Boolean) {
        viewModelScope.launch {
            isLoading = true
            repository.updateBulkAvailability(available)
                .onSuccess {
                    snackbarMessage = if (available) "All items set to available."
                    else "All items set to unavailable."
                }
                .onFailure { snackbarMessage = "Bulk update failed: ${it.message}" }
            isLoading = false
        }
    }

    fun deleteMenuItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteMenuItem(itemId)
                .onSuccess { snackbarMessage = "Item deleted successfully." }
                .onFailure { snackbarMessage = "Failed to delete item: ${it.message}" }
        }
    }

    fun saveMenuItem(item: MenuItem, isEdit: Boolean) {
        viewModelScope.launch {
            isLoading = true
            val result = if (isEdit) repository.updateMenuItem(item)
            else        repository.addMenuItem(item)
            result
                .onSuccess { snackbarMessage = if (isEdit) "Item updated." else "Item added." }
                .onFailure { snackbarMessage = "Save operation failed: ${it.message}" }
            isLoading = false
        }
    }

    fun saveMenuItemWithImage(
        selectedUri: Uri?,
        existingImageUrl: String,
        menuItemBuilder: (String) -> MenuItem,
        isEdit: Boolean,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            var finalUrl = existingImageUrl
            if (selectedUri != null) {
                try {
                    val imageRef = storage.reference
                        .child("menu_images/${System.currentTimeMillis()}.jpg")
                    imageRef.putFile(selectedUri).await()
                    finalUrl = imageRef.downloadUrl.await().toString()
                } catch (e: Exception) {
                    snackbarMessage = "Image upload failed: ${e.message}"
                }
            }
            saveMenuItem(menuItemBuilder(finalUrl), isEdit)
            onComplete()
        }
    }

    fun uploadMenuItemImage(
        item: MenuItem,
        imageUri: Uri,
        onSuccess: (String) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val storageRef: StorageReference =
            storage.reference.child("menu_images/${item.id}.jpg")
        storageRef.putFile(imageUri)
            .addOnSuccessListener { _: UploadTask.TaskSnapshot ->
                storageRef.downloadUrl
                    .addOnSuccessListener { uri: Uri -> onSuccess(uri.toString()) }
                    .addOnFailureListener { e: Exception -> onError(e) }
            }
            .addOnFailureListener { e: Exception -> onError(e) }
    }

    // ── Category management ───────────────────────────────────────────────────

    fun addCategory(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addCategory(name)
                .onSuccess { snackbarMessage = "Category created." }
                .onFailure { snackbarMessage = "Failed to add category: ${it.message}" }
        }
    }

    fun deleteCategory(category: Category, onConflict: (List<MenuItem>) -> Unit) {
        viewModelScope.launch {
            val items = repository.getItemsForCategory(category.name)
            if (items.isNotEmpty()) {
                onConflict(items)
            } else {
                repository.deleteCategory(category.id)
                    .onSuccess { snackbarMessage = "Category removed." }
                    .onFailure { snackbarMessage = "Failed to remove category: ${it.message}" }
            }
        }
    }

    fun moveItemOrder(item1: MenuItem, item2: MenuItem) {
        viewModelScope.launch { repository.reorderItems(item1, item2) }
    }

    fun clearSnackbarMessage() { snackbarMessage = null }

    override fun onCleared() {
        super.onCleared()
        auth.removeAuthStateListener(authStateListener)
    }
}