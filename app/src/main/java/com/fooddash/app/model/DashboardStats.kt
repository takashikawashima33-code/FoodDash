package com.fooddash.app.model

data class DailySalesData(
    val dayLabel: String,
    val salesAmount: Double,
    val timestampMs: Long
)

data class BestSellerItem(
    val name: String,
    val quantitySold: Int,
    val totalRevenue: Double
)

data class LowStockSummary(
    val lowStockCount: Int,
    val sampleNames: List<String>
)

data class DashboardUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val adminName: String = "Admin",
    val unreadNotificationCount: Int = 0,
    val selectedDateRange: DateRange = DateRange.TODAY,
    val totalOrders: Int = 0,
    val totalSales: Double = 0.0,
    val totalUsers: Int = 0,
    val pendingOrdersCount: Int = 0,
    val lowStockSummary: LowStockSummary = LowStockSummary(0, emptyList()),
    val dailySalesChart: List<DailySalesData> = emptyList(),
    val bestSellers: List<BestSellerItem> = emptyList(),
    val recentOrders: List<Order> = emptyList(),
    val errorMessage: String? = null
)