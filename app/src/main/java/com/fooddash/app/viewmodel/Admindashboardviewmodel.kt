package com.fooddash.app.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.Ingredient
import com.fooddash.app.model.Order
import com.fooddash.app.repository.AdminRepository
import com.fooddash.app.util.AdminNotificationHelper
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

// Helper extension for order total
private val Order.resolvedTotal: Double
    get() = this.total

enum class DateFilterOption(val label: String) {
    TODAY("Today"),
    WEEK("This Week"),
    MONTH("This Month"),
    ALL_TIME("All Time")
}

data class SalesTrendPoint(
    val label: String,
    val current: Double,
    val previous: Double
)

data class SalesTrendState(
    val points: List<SalesTrendPoint> = emptyList(),
    val currentRangeLabel: String = "This Week",
    val previousRangeLabel: String = "Last Week",
    val isLoading: Boolean = false,
    val isEmpty: Boolean = true
)

data class TopSellingDish(
    val dishName: String,
    val orderCount: Int,
    val totalRevenue: Double,
    val maxCount: Int
)

data class CookLogItem(
    val id: String,
    val dishName: String,
    val batchSize: Double,
    val batchUnit: String,
    val changesSummary: String,
    val timestamp: Timestamp
)

class AdminDashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AdminRepository()
    private val db = FirebaseFirestore.getInstance()

    // Core Metrics
    var adminName by mutableStateOf("Admin")
        private set
    var totalOrders by mutableIntStateOf(0)
        private set
    var totalSales by mutableDoubleStateOf(0.0)
        private set
    var totalUsers by mutableIntStateOf(0)
        private set
    var recentOrders by mutableStateOf<List<Order>>(emptyList())
        private set

    private var cachedAllOrders: List<Order> = emptyList()

    var selectedFilter by mutableStateOf(DateFilterOption.WEEK)
        private set

    // Unified Sales Trend State
    var salesTrendState by mutableStateOf(SalesTrendState())
        private set

    // Backward Compatibility Data Getters for UI
    val salesChartData: List<Pair<String, Double>>
        get() = salesTrendState.points.map { it.label to it.current }

    val previousSalesChartData: List<Pair<String, Double>>
        get() = salesTrendState.points.map { it.label to it.previous }

    // Alerts & Counts
    var pendingOrdersCount by mutableIntStateOf(0)
        private set
    var lowStockCount by mutableIntStateOf(0)
        private set
    var lowStockSampleNames by mutableStateOf<List<String>>(emptyList())
        private set
    var newOrderCount by mutableIntStateOf(0)
        private set

    // Newly Added Dashboard Data States
    var lowStockIngredients by mutableStateOf<List<Ingredient>>(emptyList())
        private set
    var isLowStockStripDismissed by mutableStateOf(false)
        private set

    private val _topSellingDishes = MutableStateFlow<List<TopSellingDish>>(emptyList())
    val topSellingDishes: StateFlow<List<TopSellingDish>> = _topSellingDishes.asStateFlow()

    private val _todaysCookLogs = MutableStateFlow<List<CookLogItem>>(emptyList())
    val todaysCookLogs: StateFlow<List<CookLogItem>> = _todaysCookLogs.asStateFlow()

    // Trend Indicators vs Previous Period
    var ordersTrendText by mutableStateOf("0% vs last period")
        private set
    var ordersTrendPositive by mutableStateOf(true)
        private set

    var salesTrendText by mutableStateOf("0% vs last period")
        private set
    var salesTrendPositive by mutableStateOf(true)
        private set

    var usersTrendText by mutableStateOf("Stable vs last period")
        private set
    var usersTrendPositive by mutableStateOf(true)
        private set

    // Loading & Refresh States
    var isLoading by mutableStateOf(true)
        private set
    var isRefreshing by mutableStateOf(false)
        private set

    private var previousOrderIds: Set<String>? = null
    private var observeJob: Job? = null
    private var pendingOrdersJob: Job? = null
    private var lowStockJob: Job? = null
    private var authJob: Job? = null
    private var ingredientsJob: Job? = null
    private var cookLogJob: Job? = null

    init {
        observeAuthStateAndInit()
    }

    private fun observeAuthStateAndInit() {
        authJob?.cancel()
        authJob = viewModelScope.launch {
            repository.observeAuthState().distinctUntilChanged().collect { uid ->
                if (uid != null) {
                    adminName = repository.getAdminName(uid)
                    fetchDashboardData()
                } else {
                    clearState()
                }
            }
        }
    }

    fun fetchDashboardData() {
        viewModelScope.launch {
            val initialOrders = repository.getAllOrders()
            if (initialOrders.isNotEmpty()) {
                updateDashboardData(initialOrders)
                isLoading = false
            }
        }

        observeOrders()
        observePendingOrdersCount()
        observeLowStock()
        loadUserCount()
        loadSalesChartData()

        listenToLowStockIngredients()
        fetchTopSellingDishes()
        listenToTodaysCookLogs()
    }

    fun setDateFilter(filter: DateFilterOption) {
        selectedFilter = filter
        applyFilterAndCalculateMetrics()
        loadSalesChartData()
        fetchTopSellingDishes()
    }

    private fun applyFilterAndCalculateMetrics() {
        val startTimeMs = getStartTimeInMillis(selectedFilter)
        val filteredOrders = if (startTimeMs > 0) {
            cachedAllOrders.filter { getOrderTime(it) >= startTimeMs && isCompletedOrPaid(it) }
        } else {
            cachedAllOrders.filter { isCompletedOrPaid(it) }
        }

        totalOrders = filteredOrders.size
        totalSales = filteredOrders.sumOf { it.resolvedTotal }
    }

    private fun isCompletedOrPaid(order: Order): Boolean {
        val status = order.status
        return status.equals("Completed", ignoreCase = true) ||
                status.equals("Ready", ignoreCase = true) ||
                status.equals("Preparing", ignoreCase = true) ||
                status.equals("Pending", ignoreCase = true) ||
                status.equals("Order Placed", ignoreCase = true)
    }

    private fun getOrderTime(order: Order): Long {
        return if (order.createdAtMillis != 0L) order.createdAtMillis else System.currentTimeMillis()
    }

    private fun getStartTimeInMillis(filter: DateFilterOption): Long {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return when (filter) {
            DateFilterOption.TODAY -> calendar.timeInMillis
            DateFilterOption.WEEK -> {
                calendar.firstDayOfWeek = Calendar.MONDAY
                calendar.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                calendar.timeInMillis
            }
            DateFilterOption.MONTH -> {
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                calendar.timeInMillis
            }
            DateFilterOption.ALL_TIME -> 0L
        }
    }

    fun refreshDashboard() {
        viewModelScope.launch {
            isRefreshing = true
            repository.getAllOrdersFromServer().fold(
                onSuccess = { serverOrders ->
                    updateDashboardData(serverOrders)
                },
                onFailure = {}
            )
            totalUsers = repository.getTotalUsers()
            loadSalesChartData()
            fetchTopSellingDishes()
            isRefreshing = false
        }
    }

    private fun observeOrders() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            repository.observeAllOrders().collect { orders ->
                if (orders.isNotEmpty()) {
                    updateDashboardData(orders)
                }
                isLoading = false
            }
        }
    }

    private fun observePendingOrdersCount() {
        pendingOrdersJob?.cancel()
        pendingOrdersJob = viewModelScope.launch {
            repository.observePendingOrdersCount().collect { count ->
                pendingOrdersCount = count
            }
        }
    }

    private fun observeLowStock() {
        lowStockJob?.cancel()
        lowStockJob = viewModelScope.launch {
            repository.observeLowStockIngredients().collect { (count, sampleNames) ->
                lowStockCount = count
                lowStockSampleNames = sampleNames
            }
        }
    }

    private fun updateDashboardData(orders: List<Order>) {
        cachedAllOrders = orders
        recentOrders = orders.take(5)
        applyFilterAndCalculateMetrics()

        val currentIds = orders.map { it.id }.toSet()
        val previous = previousOrderIds
        if (previous != null) {
            val newlyArrived = orders.filter { it.id !in previous }
            if (newlyArrived.isNotEmpty()) {
                newOrderCount += newlyArrived.size
                newlyArrived.forEach { order ->
                    AdminNotificationHelper.notifyNewOrder(getApplication(), order)
                }
            }
        }
        previousOrderIds = currentIds
    }

    private fun loadUserCount() {
        viewModelScope.launch {
            totalUsers = repository.getTotalUsers()
        }
    }

    fun dismissLowStockStrip() {
        isLowStockStripDismissed = true
    }

    private fun listenToLowStockIngredients() {
        ingredientsJob?.cancel()
        ingredientsJob = viewModelScope.launch {
            db.collection("ingredients").addSnapshotListener { snapshot, _ ->
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Ingredient::class.java)?.copy(id = doc.id)
                } ?: emptyList()

                lowStockIngredients = list.filter { ingredient ->
                    val stock = ingredient.stockQuantity
                    val threshold = ingredient.lowStockThreshold
                    stock <= threshold
                }
            }
        }
    }

    private fun fetchTopSellingDishes() {
        val startTime = getStartTimeInMillis(selectedFilter)
        viewModelScope.launch {
            db.collection("orders").get().addOnSuccessListener { result ->
                val dishCounts = mutableMapOf<String, Int>()
                val dishRevenue = mutableMapOf<String, Double>()

                for (doc in result) {
                    val orderTime = doc.getLong("createdAtMillis") ?: doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                    if (startTime > 0 && orderTime < startTime) continue

                    val items = doc.get("items") as? List<*> ?: listOf<Any>()
                    val totalAmount = doc.getDouble("total") ?: doc.getDouble("totalAmount") ?: doc.getDouble("totalPrice") ?: 0.0

                    for (item in items) {
                        val map = item as? Map<*, *> ?: continue
                        val name = map["name"]?.toString() ?: "Dish"
                        val qty = (map["quantity"] as? Number)?.toInt() ?: 1

                        dishCounts[name] = (dishCounts[name] ?: 0) + qty
                        dishRevenue[name] = (dishRevenue[name] ?: 0.0) + (totalAmount / items.size.coerceAtLeast(1))
                    }
                }

                val sorted = dishCounts.entries.sortedByDescending { it.value }.take(3)
                val max = sorted.firstOrNull()?.value ?: 1

                val topList = sorted.map { entry ->
                    TopSellingDish(
                        dishName = entry.key,
                        orderCount = entry.value,
                        totalRevenue = dishRevenue[entry.key] ?: 0.0,
                        maxCount = max
                    )
                }
                _topSellingDishes.value = topList
            }
        }
    }

    private fun listenToTodaysCookLogs() {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = Timestamp(calendar.time)

        cookLogJob?.cancel()
        cookLogJob = viewModelScope.launch {
            db.collection("activityLog")
                .whereGreaterThanOrEqualTo("timestamp", startOfDay)
                .addSnapshotListener { snapshot, _ ->
                    val logs = snapshot?.documents?.mapNotNull { doc ->
                        val action = doc.getString("action") ?: doc.getString("type") ?: ""
                        val isCookAction = action.isBlank() ||
                                action.equals("cook", ignoreCase = true) ||
                                action.equals("prepared", ignoreCase = true) ||
                                action.equals("usage", ignoreCase = true) ||
                                doc.contains("dishName")

                        if (!isCookAction) return@mapNotNull null

                        val id = doc.id
                        val dishName = doc.getString("dishName") ?: doc.getString("name") ?: "Dish"
                        val batchSize = doc.getDouble("batchSize") ?: doc.getDouble("quantity") ?: 1.0
                        val batchUnit = doc.getString("batchUnit") ?: "kg"
                        val timestamp = doc.getTimestamp("timestamp") ?: doc.getTimestamp("createdAt") ?: Timestamp.now()

                        CookLogItem(
                            id = id,
                            dishName = dishName,
                            batchSize = batchSize,
                            batchUnit = batchUnit,
                            changesSummary = "Ingredients deducted successfully",
                            timestamp = timestamp
                        )
                    }?.sortedByDescending { it.timestamp }?.take(3) ?: emptyList()

                    _todaysCookLogs.value = logs
                }
        }
    }

    private fun calculateTrends(currentVal: Double, prevVal: Double, metricLabel: String) {
        if (prevVal <= 0.0) {
            when (metricLabel) {
                "orders" -> { ordersTrendText = "No prior data"; ordersTrendPositive = true }
                "sales" -> { salesTrendText = "No prior data"; salesTrendPositive = true }
            }
            return
        }

        val pctChange = ((currentVal - prevVal) / prevVal) * 100.0
        val formatted = String.format(Locale.US, "%.1f%%", kotlin.math.abs(pctChange))
        val isPositive = pctChange >= 0
        val arrow = if (isPositive) "↑" else "↓"

        val labelText = "$arrow $formatted vs last period"
        when (metricLabel) {
            "orders" -> { ordersTrendText = labelText; ordersTrendPositive = isPositive }
            "sales" -> { salesTrendText = labelText; salesTrendPositive = isPositive }
        }
    }

    fun loadSalesChartData() {
        viewModelScope.launch {
            salesTrendState = salesTrendState.copy(isLoading = true)

            when (selectedFilter) {
                DateFilterOption.TODAY -> loadTodayVsYesterday()
                DateFilterOption.WEEK -> loadThisWeekVsLastWeek()
                DateFilterOption.MONTH -> loadThisMonthVsLastMonth()
                DateFilterOption.ALL_TIME -> loadAllTimeTrend()
            }
        }
    }

    private suspend fun loadTodayVsYesterday() {
        val cal = Calendar.getInstance()
        val currentOrders = cachedAllOrders.filter { isSameDay(getOrderTime(it), cal) && isCompletedOrPaid(it) }

        val prevCal = cal.clone() as Calendar
        prevCal.add(Calendar.DAY_OF_YEAR, -1)
        val previousOrders = cachedAllOrders.filter { isSameDay(getOrderTime(it), prevCal) && isCompletedOrPaid(it) }

        calculateTrends(currentOrders.sumOf { it.resolvedTotal }, previousOrders.sumOf { it.resolvedTotal }, "sales")
        calculateTrends(currentOrders.size.toDouble(), previousOrders.size.toDouble(), "orders")

        val buckets = listOf(6, 9, 12, 15, 18, 21)
        val points = buckets.map { hour ->
            val label = if (hour > 12) "${hour - 12}PM" else if (hour == 12) "12PM" else "${hour}AM"

            val currentSum = currentOrders.filter {
                val h = getHourOfOrder(getOrderTime(it))
                h in (hour - 3)..hour
            }.sumOf { it.resolvedTotal }

            val previousSum = previousOrders.filter {
                val h = getHourOfOrder(getOrderTime(it))
                h in (hour - 3)..hour
            }.sumOf { it.resolvedTotal }

            SalesTrendPoint(label, currentSum, previousSum)
        }

        salesTrendState = SalesTrendState(
            points = points,
            currentRangeLabel = "Today",
            previousRangeLabel = "Yesterday",
            isLoading = false,
            isEmpty = points.all { it.current == 0.0 && it.previous == 0.0 }
        )
    }

    private suspend fun loadThisWeekVsLastWeek() {
        val cal = Calendar.getInstance()
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)

        val thisWeekStart = cal.timeInMillis
        val currentOrders = cachedAllOrders.filter { getOrderTime(it) >= thisWeekStart && isCompletedOrPaid(it) }

        val lastWeekStart = thisWeekStart - (7 * 24 * 60 * 60 * 1000L)
        val lastWeekEnd = thisWeekStart - 1L
        val previousOrders = cachedAllOrders.filter { getOrderTime(it) in lastWeekStart..lastWeekEnd && isCompletedOrPaid(it) }

        calculateTrends(currentOrders.sumOf { it.resolvedTotal }, previousOrders.sumOf { it.resolvedTotal }, "sales")
        calculateTrends(currentOrders.size.toDouble(), previousOrders.size.toDouble(), "orders")

        val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val points = (0 until 7).map { dayOffset ->
            val curCal = Calendar.getInstance().apply {
                timeInMillis = thisWeekStart
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val prevCal = Calendar.getInstance().apply {
                timeInMillis = lastWeekStart
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }

            val currentSum = currentOrders.filter { isSameDay(getOrderTime(it), curCal) }.sumOf { it.resolvedTotal }
            val previousSum = previousOrders.filter { isSameDay(getOrderTime(it), prevCal) }.sumOf { it.resolvedTotal }

            SalesTrendPoint(dayNames[dayOffset], currentSum, previousSum)
        }

        salesTrendState = SalesTrendState(
            points = points,
            currentRangeLabel = "This Week",
            previousRangeLabel = "Last Week",
            isLoading = false,
            isEmpty = points.all { it.current == 0.0 && it.previous == 0.0 }
        )
    }

    private suspend fun loadThisMonthVsLastMonth() {
        val cal = Calendar.getInstance()
        val currentMonth = cal.get(Calendar.MONTH)
        val currentYear = cal.get(Calendar.YEAR)

        val currentOrders = cachedAllOrders.filter {
            val c = Calendar.getInstance().apply { timeInMillis = getOrderTime(it) }
            c.get(Calendar.MONTH) == currentMonth && c.get(Calendar.YEAR) == currentYear && isCompletedOrPaid(it)
        }

        val prevCal = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
        val prevMonth = prevCal.get(Calendar.MONTH)
        val prevYear = prevCal.get(Calendar.YEAR)

        val previousOrders = cachedAllOrders.filter {
            val c = Calendar.getInstance().apply { timeInMillis = getOrderTime(it) }
            c.get(Calendar.MONTH) == prevMonth && c.get(Calendar.YEAR) == prevYear && isCompletedOrPaid(it)
        }

        calculateTrends(currentOrders.sumOf { it.resolvedTotal }, previousOrders.sumOf { it.resolvedTotal }, "sales")
        calculateTrends(currentOrders.size.toDouble(), previousOrders.size.toDouble(), "orders")

        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val step = (daysInMonth / 5).coerceAtLeast(1)
        val bucketDays = (1..daysInMonth step step).take(6)

        val points = bucketDays.map { day ->
            val curSum = currentOrders.filter { getDayOfMonth(getOrderTime(it)) in day..(day + step - 1) }.sumOf { it.resolvedTotal }
            val prevSum = previousOrders.filter { getDayOfMonth(getOrderTime(it)) in day..(day + step - 1) }.sumOf { it.resolvedTotal }

            SalesTrendPoint("Day $day", curSum, prevSum)
        }

        salesTrendState = SalesTrendState(
            points = points,
            currentRangeLabel = "This Month",
            previousRangeLabel = "Last Month",
            isLoading = false,
            isEmpty = points.all { it.current == 0.0 && it.previous == 0.0 }
        )
    }

    private suspend fun loadAllTimeTrend() {
        val allOrders = cachedAllOrders.ifEmpty { repository.getAllOrders() }
        val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

        val points = (0 until 12).map { monthIdx ->
            val curSum = allOrders.filter { getMonthOfYear(getOrderTime(it)) == monthIdx && isCompletedOrPaid(it) }.sumOf { it.resolvedTotal }
            SalesTrendPoint(months[monthIdx], curSum, 0.0)
        }

        salesTrendState = SalesTrendState(
            points = points,
            currentRangeLabel = "All Time",
            previousRangeLabel = "",
            isLoading = false,
            isEmpty = points.all { it.current == 0.0 }
        )
    }

    private fun getHourOfOrder(timeMs: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMs }
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    private fun getDayOfMonth(timeMs: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMs }
        return cal.get(Calendar.DAY_OF_MONTH)
    }

    private fun getMonthOfYear(timeMs: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMs }
        return cal.get(Calendar.MONTH)
    }

    private fun isSameDay(timeMs: Long, targetCal: Calendar): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMs }
        return cal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
                cal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
    }

    fun markOrdersSeen() {
        newOrderCount = 0
    }

    fun clearState() {
        observeJob?.cancel()
        pendingOrdersJob?.cancel()
        lowStockJob?.cancel()
        ingredientsJob?.cancel()
        cookLogJob?.cancel()
        cachedAllOrders = emptyList()
        totalOrders = 0
        totalSales = 0.0
        totalUsers = 0
        recentOrders = emptyList()
        salesTrendState = SalesTrendState()
        pendingOrdersCount = 0
        lowStockCount = 0
        lowStockSampleNames = emptyList()
        previousOrderIds = null
        lowStockIngredients = emptyList()
        isLowStockStripDismissed = false
    }
}