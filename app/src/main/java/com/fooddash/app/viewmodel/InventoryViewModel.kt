package com.fooddash.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.Ingredient
import com.fooddash.app.model.InventoryLog
import com.fooddash.app.model.MenuItem
import com.fooddash.app.repository.InventoryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class UsageReportItem(
    val ingredientName: String,
    val unit: String,
    val totalUsed7Days: Double,
    val totalUsed30Days: Double
)

class InventoryViewModel(
    private val repository: InventoryRepository = InventoryRepository()
) : ViewModel() {

    private val _ingredients = MutableStateFlow<List<Ingredient>>(emptyList())
    val ingredients: StateFlow<List<Ingredient>> = _ingredients.asStateFlow()

    private val _logs = MutableStateFlow<List<InventoryLog>>(emptyList())
    val logs: StateFlow<List<InventoryLog>> = _logs.asStateFlow()

    private val _menuItems = MutableStateFlow<List<MenuItem>>(emptyList())
    val menuItems: StateFlow<List<MenuItem>> = _menuItems.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _successMessage = MutableStateFlow<String?>(null)
    val successMessage: StateFlow<String?> = _successMessage.asStateFlow()

    // Search and Filtering States
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _showLowStockOnly = MutableStateFlow(false)
    val showLowStockOnly: StateFlow<Boolean> = _showLowStockOnly.asStateFlow()

    private val _selectedLogIngredientId = MutableStateFlow<String?>(null)
    val selectedLogIngredientId: StateFlow<String?> = _selectedLogIngredientId.asStateFlow()

    // Dynamic Filtered Ingredients
    val filteredIngredients: StateFlow<List<Ingredient>> = combine(
        _ingredients,
        _searchQuery,
        _selectedCategory,
        _showLowStockOnly
    ) { list, query, category, lowStockOnly ->
        list.filter { item ->
            val matchesSearch = item.name.contains(query, ignoreCase = true)
            val matchesCategory = category == "All" || item.category.equals(category, ignoreCase = true)
            val matchesLowStock = !lowStockOnly || item.lowStock || item.outOfStock
            matchesSearch && matchesCategory && matchesLowStock
        }
    }.toStateFlow(viewModelScope, emptyList())

    val categories: StateFlow<List<String>> = combine(_ingredients) { items ->
        val catList = items[0].map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
        listOf("All") + catList
    }.toStateFlow(viewModelScope, listOf("All"))

    val lowStockAlertCount: StateFlow<Int> = combine(_ingredients) { items ->
        items[0].count { it.lowStock || it.outOfStock }
    }.toStateFlow(viewModelScope, 0)

    val usageReports: StateFlow<List<UsageReportItem>> = combine(_ingredients, _logs) { ingredientList, logList ->
        val now = System.currentTimeMillis()
        val sevenDaysMs = 7 * 24 * 60 * 60 * 1000L
        val thirtyDaysMs = 30 * 24 * 60 * 60 * 1000L

        ingredientList.map { ingredient ->
            val ingredientLogs = logList.filter { it.ingredientId == ingredient.id && it.type == "usage" }

            val used7Days = ingredientLogs.filter { log ->
                val time = log.timestamp?.seconds?.times(1000) ?: 0L
                (now - time) <= sevenDaysMs
            }.sumOf { kotlin.math.abs(it.changeAmount) }

            val used30Days = ingredientLogs.filter { log ->
                val time = log.timestamp?.seconds?.times(1000) ?: 0L
                (now - time) <= thirtyDaysMs
            }.sumOf { kotlin.math.abs(it.changeAmount) }

            UsageReportItem(
                ingredientName = ingredient.name,
                unit = ingredient.unit,
                totalUsed7Days = used7Days,
                totalUsed30Days = used30Days
            )
        }
    }.toStateFlow(viewModelScope, emptyList())

    init {
        loadData()
        fetchMenuItems()
    }

    private fun loadData() {
        _isLoading.value = true
        viewModelScope.launch {
            repository.observeIngredients()
                .catch { e ->
                    _errorMessage.value = e.message ?: "Failed to load ingredients."
                    _isLoading.value = false
                }
                .collect { list ->
                    _ingredients.value = list
                    _isLoading.value = false
                }
        }

        viewModelScope.launch {
            repository.observeInventoryLogs()
                .catch { e ->
                    _errorMessage.value = e.message ?: "Failed to load logs."
                }
                .collect { list ->
                    _logs.value = list
                }
        }
    }

    fun fetchMenuItems() {
        viewModelScope.launch {
            try {
                _menuItems.value = repository.getMenuItemsWithIngredients()
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Failed to load menu recipes."
            }
        }
    }

    fun deductIngredients(menuItemId: String) {
        viewModelScope.launch {
            repository.deductIngredients(menuItemId)
                .onSuccess {
                    _successMessage.value = "Recipe ingredients successfully deducted from inventory."
                }
                .onFailure {
                    _errorMessage.value = it.message ?: "Failed to deduct ingredients."
                }
        }
    }

    fun setSearchQuery(query: String) { _searchQuery.value = query }
    fun setSelectedCategory(category: String) { _selectedCategory.value = category }
    fun setShowLowStockOnly(show: Boolean) { _showLowStockOnly.value = show }
    fun setSelectedLogIngredientId(id: String?) { _selectedLogIngredientId.value = id }
    fun clearMessages() {
        _errorMessage.value = null
        _successMessage.value = null
    }

    fun addIngredient(
        name: String,
        category: String,
        unit: String,
        initialStock: Double,
        lowStockThreshold: Double,
        expiryDate: com.google.firebase.Timestamp?
    ) {
        viewModelScope.launch {
            val ingredient = Ingredient(
                name = name.trim(),
                category = category.trim(),
                unit = unit.trim(),
                stockQuantity = initialStock,
                lowStockThreshold = lowStockThreshold,
                expiryDate = expiryDate
            )
            repository.addIngredient(ingredient)
                .onSuccess { _successMessage.value = "Ingredient '${ingredient.name}' added." }
                .onFailure { _errorMessage.value = it.message ?: "Failed to add ingredient." }
        }
    }

    fun updateIngredient(
        id: String,
        name: String,
        category: String,
        unit: String,
        currentStock: Double,
        lowStockThreshold: Double,
        expiryDate: com.google.firebase.Timestamp?,
        editReason: String
    ) {
        viewModelScope.launch {
            val ingredient = Ingredient(
                id = id,
                name = name.trim(),
                category = category.trim(),
                unit = unit.trim(),
                stockQuantity = currentStock,
                lowStockThreshold = lowStockThreshold,
                expiryDate = expiryDate
            )
            repository.updateIngredient(ingredient, editReason)
                .onSuccess { _successMessage.value = "Ingredient updated successfully." }
                .onFailure { _errorMessage.value = it.message ?: "Failed to update ingredient." }
        }
    }

    fun deleteIngredient(ingredientId: String) {
        viewModelScope.launch {
            repository.deleteIngredient(ingredientId)
                .onSuccess { _successMessage.value = "Ingredient deleted." }
                .onFailure { _errorMessage.value = it.message ?: "Failed to delete ingredient." }
        }
    }

    fun restock(ingredientId: String, amount: Double, note: String) {
        viewModelScope.launch {
            repository.restockIngredient(ingredientId, amount, note)
                .onSuccess { _successMessage.value = "Restocked successfully." }
                .onFailure { _errorMessage.value = it.message ?: "Failed to restock." }
        }
    }

    fun recordUsage(ingredientId: String, amount: Double, note: String) {
        viewModelScope.launch {
            repository.recordUsage(ingredientId, amount, note)
                .onSuccess { _successMessage.value = "Usage recorded successfully." }
                .onFailure { _errorMessage.value = it.message ?: "Failed to record usage." }
        }
    }

    fun adjustStock(ingredientId: String, newQuantity: Double, reason: String) {
        viewModelScope.launch {
            repository.adjustStock(ingredientId, newQuantity, reason)
                .onSuccess { _successMessage.value = "Stock adjusted successfully." }
                .onFailure { _errorMessage.value = it.message ?: "Failed to adjust stock." }
        }
    }
}

private fun <T> kotlinx.coroutines.flow.Flow<T>.toStateFlow(
    scope: kotlinx.coroutines.CoroutineScope,
    initialValue: T
): StateFlow<T> {
    val state = MutableStateFlow(initialValue)
    scope.launch {
        collect { state.value = it }
    }
    return state.asStateFlow()
}