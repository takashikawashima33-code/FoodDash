package com.fooddash.app.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.Order
import com.fooddash.app.repository.OrderRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class OrdersViewModel(
    private val repository: OrderRepository = OrderRepository()
) : ViewModel() {

    var orders by mutableStateOf<List<Order>>(emptyList())
        private set
    var isLoading by mutableStateOf(true)
        private set
    var isRefreshing by mutableStateOf(false)
        private set

    val recentOrders: List<Order> get() = orders.take(3)

    private var observeJob: Job? = null

    init {
        loadOrders()
    }

    /**
     * Forced server fetch to bypass local cache when pulling to refresh.
     */
    fun refreshOrders() {
        viewModelScope.launch {
            isRefreshing = true
            repository.getUserOrdersFromServer().fold(
                onSuccess = { serverOrders ->
                    orders = serverOrders
                },
                onFailure = {
                    // Fallback to observer if network fails
                }
            )
            isRefreshing = false
        }
    }

    private fun loadOrders() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            isLoading = true
            repository.observeUserOrders().collect { updatedOrders ->
                orders = updatedOrders
                isLoading = false
            }
        }
    }
}