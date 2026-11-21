package com.fooddash.app.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.Order
import com.fooddash.app.repository.AdminRepository
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class AdminOrderViewModel(
    private val repository: AdminRepository = AdminRepository()
) : ViewModel() {

    var allOrders by mutableStateOf<List<Order>>(emptyList())
        private set
    var isLoading by mutableStateOf(true)
        private set
    var isRefreshing by mutableStateOf(false)
        private set
    var selectedTab by mutableStateOf("All")
    var successMessage by mutableStateOf<String?>(null)
        private set

    val tabs = listOf("All", "Pending", "Preparing", "Ready For Pickup", "Completed")

    val filteredOrders: List<Order>
        get() = when (selectedTab) {
            "All" -> allOrders
            "Pending" -> allOrders.filter {
                it.status.equals("Pending", ignoreCase = true) ||
                        it.status.equals("Order Placed", ignoreCase = true)
            }
            else -> allOrders.filter { it.status.equals(selectedTab, ignoreCase = true) }
        }

    private var observeJob: Job? = null

    init {
        observeOrders()
    }

    private fun observeOrders() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            isLoading = true
            repository.observeAllOrders().collect { orders ->
                allOrders = orders
                isLoading = false
            }
        }
    }

    /**
     * Forced server fetch to bypass local cache when pulling to refresh.
     */
    fun refreshOrders() {
        viewModelScope.launch {
            isRefreshing = true
            repository.getAllOrdersFromServer().fold(
                onSuccess = { serverOrders ->
                    allOrders = serverOrders
                },
                onFailure = {
                    // Fallback to cache if offline
                }
            )
            isRefreshing = false
        }
    }

    fun updateStatus(orderId: String, newStatus: String) {
        viewModelScope.launch {
            repository.updateOrderStatus(orderId, newStatus).fold(
                onSuccess = {
                    successMessage = "Order status updated to $newStatus"

                    // Deduct item stock/servings in Firestore when status becomes Completed
                    if (newStatus.equals("Completed", ignoreCase = true)) {
                        deductInventoryForOrder(orderId)
                    }
                },
                onFailure = { error ->
                    successMessage = "Failed to update: ${error.message}"
                }
            )
        }
    }

    /**
     * Helper to decrement servings in the menu collection for each item in the order.
     */
    private fun deductInventoryForOrder(orderId: String) {
        val db = FirebaseFirestore.getInstance()
        val targetOrder = allOrders.find { it.id == orderId } ?: return

        targetOrder.displayItems.forEach { item ->
            val qtyOrdered = if (item.quantity > 0) item.quantity else 1

            db.collection("menu")
                .whereEqualTo("name", item.name)
                .get()
                .addOnSuccessListener { querySnapshot ->
                    for (doc in querySnapshot.documents) {
                        val currentServings = (doc.get("servings") as? Number)?.toInt() ?: 0
                        // Only decrement if servings are configured (skip if infinite or <= 0)
                        if (currentServings > 0) {
                            val newServings = (currentServings - qtyOrdered).coerceAtLeast(0)
                            val isSoldOut = newServings == 0

                            doc.reference.update(
                                mapOf(
                                    "servings" to newServings,
                                    "isSoldOut" to isSoldOut
                                )
                            )
                        }
                    }
                }
        }
    }
}