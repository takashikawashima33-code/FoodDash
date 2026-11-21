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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

// ── Sort options used by HomeScreen browse mode ───────────────────────────────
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

    // ── FIRESTORE STREAMS ─────────────────────────────────────────────────────

    /** All items (admin view — includes toggled-off items). */
    var allItems by mutableStateOf<List<MenuItem>>(emptyList())
        private set

    /** Student-visible items: available == true (sold-out items stay so the
     *  badge is shown; the UI handles the overlay). */
    var visibleItems by mutableStateOf<List<MenuItem>>(emptyList())
        private set

    var categories by mutableStateOf<List<Category>>(emptyList())
        private set

    var isLoading by mutableStateOf(true)
        private set

    // ── FILTER / SEARCH / SORT STATE ─────────────────────────────────────────

    /** Mutable from UI directly (search text field). */
    var searchQuery by mutableStateOf("")

    var selectedCategoryFilter by mutableStateOf<String?>(null)
        private set

    /** Admin-only: "Available" | "Unavailable" | "Sold Out" | null */
    var selectedStatusFilter by mutableStateOf<String?>(null)
        private set

    /** Active sort for the student browse list. */
    var selectedSort by mutableStateOf(SortOption.POPULAR)
        private set

    // Backward-compat alias used by existing screens
    var selectedCategory: String?
        get() = selectedCategoryFilter
        set(value) { selectedCategoryFilter = value }

    // ── SNACKBAR ──────────────────────────────────────────────────────────────

    var snackbarMessage by mutableStateOf<String?>(null)
        private set

    // ── ADMIN DIALOG FORM FIELDS ──────────────────────────────────────────────

    var showDialog by mutableStateOf(false)
    var editingItem by mutableStateOf<MenuItem?>(null)
        private set

    var fieldName        by mutableStateOf("")
    var fieldPrice       by mutableStateOf("")
    var fieldCategory    by mutableStateOf("")
    var fieldStock       by mutableStateOf("")
    var fieldDescription by mutableStateOf("")
    var errorMessage     by mutableStateOf<String?>(null)

    // ── DERIVED LISTS ─────────────────────────────────────────────────────────

    /**
     * Student browse list: category + search + sort applied together.
     * Used by HomeScreen when a category is selected or search is active.
     */
    val filteredItems: List<MenuItem>
        get() {
            val base = visibleItems.let { list ->
                if (selectedCategoryFilter != null)
                    list.filter {
                        it.category.equals(selectedCategoryFilter, ignoreCase = true)
                    }
                else list
            }
            val searched = if (searchQuery.isBlank()) base
            else base.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                        it.description.contains(searchQuery, ignoreCase = true)
            }
            return when (selectedSort) {
                SortOption.POPULAR    -> searched.sortedByDescending { it.ratingCount }
                SortOption.PRICE_LOW  -> searched.sortedBy { it.price }
                SortOption.PRICE_HIGH -> searched.sortedByDescending { it.price }
                SortOption.RATING     -> searched.sortedByDescending { it.rating }
                SortOption.NAME       -> searched.sortedBy { it.name }
            }
        }

    /** Admin management list: search + category + status filters. */
    val filteredAdminItems: List<MenuItem>
        get() = allItems.filter { item ->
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
        }

    /** Admin-flagged featured items, sorted by sortOrder. Used in Best Seller row. */
    val featuredItems: List<MenuItem>
        get() = visibleItems.filter { it.featured }.sortedBy { it.sortOrder }

    // ── JOBS & AUTH ───────────────────────────────────────────────────────────

    private var allItemsJob: Job? = null
    private var visibleItemsJob: Job? = null
    private var categoriesJob: Job? = null
    private val auth = FirebaseAuth.getInstance()
    private val storage: FirebaseStorage = Firebase.storage

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        if (firebaseAuth.currentUser != null) observeData()
    }

    init {
        auth.addAuthStateListener(authStateListener)
        if (auth.currentUser != null) observeData()
    }

    private fun observeData() {
        isLoading = true

        categoriesJob?.cancel()
        categoriesJob = viewModelScope.launch {
            repository.observeCategories()
                .catch { e -> snackbarMessage = "Failed to load categories: ${e.message}" }
                .collect { list -> categories = list }
        }

        allItemsJob?.cancel()
        allItemsJob = viewModelScope.launch {
            repository.observeAllItems()
                .catch { e ->
                    snackbarMessage = "Failed to load menu items: ${e.message}"
                    isLoading = false
                }
                .collect { list ->
                    allItems = list
                    isLoading = false
                }
        }

        visibleItemsJob?.cancel()
        visibleItemsJob = viewModelScope.launch {
            repository.observeVisibleItems()
                .catch { e -> snackbarMessage = "Failed to load visible items: ${e.message}" }
                .collect { list -> visibleItems = list }
        }
    }

    // ── FILTER / SORT ACTIONS ─────────────────────────────────────────────────

    fun onSearchQueryChange(query: String) {
        searchQuery = query
        // Typing in search clears the category so both filters don't fight
        if (query.isNotBlank()) selectedCategoryFilter = null
    }

    fun selectCategory(category: String?) {
        selectedCategoryFilter = category
        selectedSort = SortOption.POPULAR   // reset sort on every category change
    }

    // Alias kept for existing screens
    fun onCategoryFilterSelect(category: String?) {
        selectedCategoryFilter = category
    }

    fun onStatusFilterSelect(status: String?) {
        selectedStatusFilter = status
    }

    fun onSortSelected(sort: SortOption) {
        selectedSort = sort
    }

    /** Resets all student-side filters back to the home-feed state. */
    fun clearFilters() {
        selectedCategoryFilter = null
        searchQuery = ""
        selectedSort = SortOption.POPULAR
    }

    // ── ADMIN DIALOG CONTROL ──────────────────────────────────────────────────

    fun openAddDialog() {
        editingItem    = null
        fieldName      = ""
        fieldPrice     = ""
        fieldCategory  = ""
        fieldStock     = ""
        fieldDescription = ""
        errorMessage   = null
        showDialog     = true
    }

    fun openEditDialog(item: MenuItem) {
        editingItem    = item
        fieldName      = item.name
        fieldPrice     = if (item.price > 0) item.price.toString() else ""
        fieldCategory  = item.category
        fieldStock     = item.servingsAvailable?.toString() ?: ""
        fieldDescription = item.description
        errorMessage   = null
        showDialog     = true
    }

    fun saveItem() {
        if (fieldName.isBlank()) { errorMessage = "Please enter an item name."; return }
        val priceVal = fieldPrice.toDoubleOrNull()
        if (priceVal == null || priceVal < 0) { errorMessage = "Please enter a valid price."; return }
        val stockVal = fieldStock.toIntOrNull()
        val currentEdit = editingItem
        val itemToSave = if (currentEdit != null) {
            currentEdit.copy(
                name        = fieldName.trim(),
                price       = priceVal,
                category    = fieldCategory.ifBlank { "Uncategorized" },
                servingsAvailable = stockVal,
                description = fieldDescription.trim()
            )
        } else {
            MenuItem(
                id          = "",
                name        = fieldName.trim(),
                price       = priceVal,
                category    = fieldCategory.ifBlank { "Uncategorized" },
                available   = true,
                soldOut     = false,
                servingsAvailable = stockVal,
                description = fieldDescription.trim()
            )
        }
        saveMenuItem(itemToSave, isEdit = currentEdit != null)
        showDialog = false
    }

    // ── CRUD ACTIONS ──────────────────────────────────────────────────────────

    /**
     * Forces a direct server fetch bypassing offline cache, then restarts snapshot listeners.
     */
    fun refresh() {
        viewModelScope.launch {
            isLoading = true
            repository.getMenuItemsFromServer()
                .onSuccess { items -> allItems = items }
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

    /**
     * Uploads an image to Firebase Storage, then saves the MenuItem with the
     * resulting download URL.
     */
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

    /**
     * Callback-based image upload for legacy callers.
     */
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

    // ── CATEGORY MANAGEMENT ───────────────────────────────────────────────────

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

    // ── UTILITY ───────────────────────────────────────────────────────────────

    fun clearSnackbarMessage() { snackbarMessage = null }

    override fun onCleared() {
        super.onCleared()
        auth.removeAuthStateListener(authStateListener)
    }
}