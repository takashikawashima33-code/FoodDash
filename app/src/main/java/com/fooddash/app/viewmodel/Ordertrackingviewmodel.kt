package com.fooddash.app.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.Order
import com.fooddash.app.repository.OrderTrackingRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class OrderTrackingViewModel(
    private val repository: OrderTrackingRepository = OrderTrackingRepository()
) : ViewModel() {

    var order by mutableStateOf<Order?>(null)
        private set
    var isLoading by mutableStateOf(true)
        private set

    private var trackingJob: Job? = null

    fun track(orderId: String) {
        trackingJob?.cancel()
        isLoading = true
        trackingJob = viewModelScope.launch {
            repository.observeOrder(orderId).collect { fetched ->
                order = fetched
                isLoading = false
            }
        }
    }
}