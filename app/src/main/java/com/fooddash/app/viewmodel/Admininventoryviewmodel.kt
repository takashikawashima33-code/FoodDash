package com.fooddash.app.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.Ingredient
import com.fooddash.app.model.MenuItem
import com.fooddash.app.repository.InventoryRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class AdminInventoryViewModel(
    private val inventoryRepo: InventoryRepository = InventoryRepository()
) : ViewModel() {

    private val db = FirebaseFirestore.getInstance()
    private var dishesListener: ListenerRegistration? = null

    var selectedTab by mutableStateOf(0)

    var ingredients by mutableStateOf<List<Ingredient>>(emptyList())
        private set

    private val _menuItems = MutableStateFlow<List<MenuItem>>(emptyList())
    val menuItems: StateFlow<List<MenuItem>> = _menuItems.asStateFlow()

    var isLoading by mutableStateOf(false)
        private set

    var successMessage by mutableStateOf<String?>(null)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    init {
        load()
        fetchMenuItems()
    }

    fun load() {
        viewModelScope.launch {
            isLoading = true
            inventoryRepo.observeIngredients()
                .catch { e ->
                    errorMessage = e.message ?: "Failed to load inventory"
                    isLoading = false
                }
                .collect { list ->
                    ingredients = list
                    isLoading = false
                }
        }
    }

    fun fetchMenuItems() {
        if (dishesListener != null) return
        dishesListener = db.collection("dishes")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    errorMessage = error.message ?: "Failed to load dish menu"
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                _menuItems.value = items
            }
    }

    private fun extractRecipeMap(dish: MenuItem): Map<String, Double> {
        return dish.ingredients
            .filterKeys { it.isNotBlank() }
            .mapValues { (_, qty) -> (qty as? Number)?.toDouble() ?: 0.0 }
    }

    fun deductIngredients(dishId: String, batchSize: Int = 1) {
        val dish = _menuItems.value.find { it.id == dishId } ?: return
        val recipeMap = extractRecipeMap(dish)

        if (recipeMap.isEmpty()) {
            errorMessage = "No recipe mapping found for ${dish.name}"
            return
        }

        viewModelScope.launch {
            try {
                db.runTransaction { transaction ->
                    val stockUpdates = mutableMapOf<
                            com.google.firebase.firestore.DocumentReference,
                            Pair<Double, com.google.firebase.firestore.DocumentSnapshot>
                            >()

                    recipeMap.forEach { (ingredientName, reqQty) ->
                        val matchingIng = ingredients.find { it.name.equals(ingredientName, ignoreCase = true) }
                        if (matchingIng != null) {
                            val ingRef = db.collection("ingredients").document(matchingIng.id)
                            val snapshot = transaction.get(ingRef)
                            stockUpdates[ingRef] = Pair(reqQty, snapshot)
                        }
                    }

                    stockUpdates.forEach { (ingRef, data) ->
                        val reqQty = data.first
                        val snapshot = data.second

                        val currentStock = snapshot.getDouble("stockQuantity")
                            ?: snapshot.getDouble("currentStock")
                            ?: snapshot.getDouble("stock")
                            ?: 0.0

                        val newStock = (currentStock - (reqQty * batchSize)).coerceAtLeast(0.0)

                        when {
                            snapshot.contains("stockQuantity") -> transaction.update(ingRef, "stockQuantity", newStock)
                            snapshot.contains("currentStock") -> transaction.update(ingRef, "currentStock", newStock)
                            else -> transaction.update(ingRef, "stock", newStock)
                        }
                    }
                }.await()

                successMessage = "Successfully cooked ${dish.name} ($batchSize units)! Stock updated."
            } catch (e: Exception) {
                errorMessage = "Failed to deduct ingredients: ${e.localizedMessage}"
            }
        }
    }

    fun addDishWithRecipe(name: String, price: Double, recipeMap: Map<String, Double>) {
        viewModelScope.launch {
            try {
                val newDish = mapOf(
                    "name" to name.trim(),
                    "price" to price,
                    "ingredients" to recipeMap
                )
                db.collection("dishes").add(newDish).await()
                successMessage = "Dish '${name.trim()}' created with recipe!"
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Failed to create dish"
            }
        }
    }

    fun updateDishWithRecipe(
        dishId: String,
        name: String,
        price: Double,
        recipeMap: Map<String, Double>,
        fallbackName: String = ""
    ) {
        viewModelScope.launch {
            try {
                val cleanName = name.trim()
                val updates = mapOf(
                    "name" to cleanName,
                    "price" to price,
                    "ingredients" to recipeMap
                )

                if (dishId.isNotBlank()) {
                    db.collection("dishes").document(dishId).update(updates).await()
                } else if (fallbackName.isNotBlank()) {
                    val query = db.collection("dishes").whereEqualTo("name", fallbackName).get().await()
                    if (query.isEmpty) {
                        errorMessage = "Dish '$fallbackName' not found in database"
                        return@launch
                    }
                    query.documents.forEach { it.reference.update(updates).await() }
                } else {
                    errorMessage = "Cannot update dish: missing ID"
                    return@launch
                }

                successMessage = "Dish '$cleanName' updated!"
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Failed to update dish"
            }
        }
    }

    fun deleteDish(dishId: String, dishName: String = "") {
        viewModelScope.launch {
            try {
                if (dishId.isNotBlank()) {
                    db.collection("dishes").document(dishId).delete().await()
                } else if (dishName.isNotBlank()) {
                    val query = db.collection("dishes").whereEqualTo("name", dishName).get().await()
                    if (query.isEmpty) {
                        errorMessage = "Dish '$dishName' not found in database"
                        return@launch
                    }
                    query.documents.forEach { it.reference.delete().await() }
                } else {
                    errorMessage = "Cannot delete dish: missing ID"
                    return@launch
                }

                successMessage = if (dishName.isNotBlank()) {
                    "Deleted '$dishName'"
                } else {
                    "Dish deleted"
                }
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Failed to delete dish"
            }
        }
    }

    fun addIngredient(name: String, stock: Double, unit: String, lowStockThreshold: Double = 5.0) {
        viewModelScope.launch {
            val newItem = Ingredient(
                name = name,
                stockQuantity = stock,
                unit = unit,
                lowStockThreshold = lowStockThreshold
            )
            inventoryRepo.addIngredient(newItem)
                .onSuccess {
                    successMessage = "Ingredient added successfully!"
                }
                .onFailure { e ->
                    errorMessage = e.message ?: "Failed to add ingredient"
                }
        }
    }

    fun updateIngredient(ingredient: Ingredient, reason: String = "Manual update") {
        viewModelScope.launch {
            inventoryRepo.updateIngredient(ingredient, reason)
                .onSuccess {
                    successMessage = "Ingredient updated successfully!"
                }
                .onFailure { e ->
                    errorMessage = e.message ?: "Failed to update ingredient"
                }
        }
    }

    fun deleteIngredient(ingredientId: String, ingredientName: String = "") {
        viewModelScope.launch {
            try {
                if (ingredientId.isNotBlank()) {
                    db.collection("ingredients").document(ingredientId).delete().await()
                } else if (ingredientName.isNotBlank()) {
                    val query = db.collection("ingredients").whereEqualTo("name", ingredientName).get().await()
                    if (query.isEmpty) {
                        errorMessage = "Ingredient '$ingredientName' not found in database"
                        return@launch
                    }
                    query.documents.forEach { it.reference.delete().await() }
                } else {
                    errorMessage = "Cannot delete ingredient: missing ID"
                    return@launch
                }

                successMessage = if (ingredientName.isNotBlank()) {
                    "Deleted '$ingredientName'"
                } else {
                    "Ingredient deleted"
                }
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Failed to delete ingredient"
            }
        }
    }

    fun restock(ingredientId: String, amount: Double, note: String = "") {
        viewModelScope.launch {
            inventoryRepo.restockIngredient(ingredientId, amount, note)
                .onSuccess {
                    successMessage = "Stock restocked successfully!"
                }
                .onFailure { e ->
                    errorMessage = e.message ?: "Failed to restock ingredient"
                }
        }
    }

    fun recordUsage(ingredientId: String, amount: Double, note: String = "") {
        viewModelScope.launch {
            inventoryRepo.recordUsage(ingredientId, amount, note)
                .onSuccess {
                    successMessage = "Usage recorded!"
                }
                .onFailure { e ->
                    errorMessage = e.message ?: "Failed to record usage"
                }
        }
    }

    fun clearMessages() {
        successMessage = null
        errorMessage = null
    }

    override fun onCleared() {
        dishesListener?.remove()
        dishesListener = null
        super.onCleared()
    }
}