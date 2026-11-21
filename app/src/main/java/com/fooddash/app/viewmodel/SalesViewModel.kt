package com.fooddash.app.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.repository.*
import kotlinx.coroutines.launch

class SalesViewModel : ViewModel() {
    private val repository = SalesRepository()

    var selectedPeriod by mutableStateOf("This Week")
        private set

    var orders by mutableStateOf<List<OrderModel>>(emptyList())
        private set

    var summary by mutableStateOf(SalesSummaryModel(0.0, 0, 0.0, 0.0))
        private set

    var topItems by mutableStateOf<List<TopItemModel>>(emptyList())
        private set

    var categorySales by mutableStateOf<List<CategorySalesModel>>(emptyList())
        private set

    var isLoading by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    fun loadSalesData(period: String) {
        selectedPeriod = period
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            try {
                val fetchedOrders = repository.fetchOrdersForPeriod(period)
                val prevOrders = if (period != "All Time") repository.fetchPreviousPeriodOrders(period) else emptyList()

                processOrdersData(fetchedOrders, prevOrders)
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Failed to load sales data"
            } finally {
                isLoading = false
            }
        }
    }

    fun loadSalesForMonthYear(year: Int, month: Int, monthLabel: String) {
        selectedPeriod = monthLabel
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            try {
                val fetchedOrders = repository.fetchOrdersForMonthYear(year, month)
                val prevYear = if (month == 0) year - 1 else year
                val prevMonth = if (month == 0) 11 else month - 1
                val prevOrders = repository.fetchOrdersForMonthYear(prevYear, prevMonth)

                processOrdersData(fetchedOrders, prevOrders)
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Failed to load sales data for $monthLabel"
            } finally {
                isLoading = false
            }
        }
    }

    private fun processOrdersData(fetchedOrders: List<OrderModel>, prevOrders: List<OrderModel>) {
        orders = fetchedOrders

        val totalRevenue = fetchedOrders.sumOf { order ->
            if (order.total > 0.0) order.total else order.items.sumOf { it.price * it.quantity }
        }
        val count = fetchedOrders.size
        val avg = if (count > 0) totalRevenue / count else 0.0

        val prevRevenue = prevOrders.sumOf { order ->
            if (order.total > 0.0) order.total else order.items.sumOf { it.price * it.quantity }
        }
        val pctChange = if (prevRevenue > 0.0) ((totalRevenue - prevRevenue) / prevRevenue) * 100.0 else 0.0

        summary = SalesSummaryModel(totalRevenue, count, avg, pctChange)

        // Compute Top Items
        val itemMap = mutableMapOf<String, Pair<Int, Double>>()
        fetchedOrders.forEach { order ->
            order.items.forEach { item ->
                val current = itemMap[item.name] ?: Pair(0, 0.0)
                itemMap[item.name] = Pair(
                    current.first + item.quantity,
                    current.second + (item.price * item.quantity)
                )
            }
        }
        topItems = itemMap.map { TopItemModel(it.key, it.value.first, it.value.second) }
            .sortedByDescending { it.quantitySold }

        // Compute Category Sales
        val catMap = mutableMapOf<String, Double>()
        fetchedOrders.forEach { order ->
            order.items.forEach { item ->
                val cat = item.category.ifEmpty { "Meals" }
                catMap[cat] = (catMap[cat] ?: 0.0) + (item.price * item.quantity)
            }
        }
        categorySales = catMap.map { entry ->
            val pct = if (totalRevenue > 0.0) (entry.value / totalRevenue) * 100.0 else 0.0
            CategorySalesModel(entry.key, entry.value, pct)
        }.sortedByDescending { it.revenue }
    }
}