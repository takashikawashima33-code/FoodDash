package com.fooddash.app.repository

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import java.util.Date

data class OrderItemModel(
    val name: String = "",
    val category: String = "Meals",
    val quantity: Int = 1,
    val price: Double = 0.0
)

data class OrderModel(
    val id: String = "",
    val studentName: String = "",
    val studentId: String = "",
    val vendor: String = "",
    val total: Double = 0.0,
    val subtotal: Double = 0.0,
    val status: String = "Completed",
    val createdAt: Timestamp = Timestamp.now(),
    val createdAtMillis: Long = 0L,
    val items: List<OrderItemModel> = emptyList()
)

data class TopItemModel(
    val name: String,
    val quantitySold: Int,
    val revenue: Double
)

data class CategorySalesModel(
    val category: String,
    val revenue: Double,
    val percentage: Double
)

data class SalesSummaryModel(
    val totalRevenue: Double,
    val completedOrdersCount: Int,
    val averageOrderValue: Double,
    val percentageChange: Double
)

class SalesRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val ordersRef = firestore.collection("orders")

    private fun extractMillis(doc: DocumentSnapshot): Long {
        // 1. Try createdAtMillis field
        doc.getLong("createdAtMillis")?.let { if (it > 0L) return it }

        // 2. Try createdAt field as Timestamp, Date, or Long
        when (val obj = doc.get("createdAt")) {
            is Timestamp -> return obj.toDate().time
            is Date -> return obj.time
            is Long -> if (obj > 0L) return obj
        }

        // 3. Try timestamp field as Timestamp, Date, or Long
        when (val obj = doc.get("timestamp")) {
            is Timestamp -> return obj.toDate().time
            is Date -> return obj.time
            is Long -> if (obj > 0L) return obj
        }

        return 0L
    }

    suspend fun fetchOrdersForPeriod(period: String): List<OrderModel> {
        val snapshot = ordersRef.get().await()
        val allOrders = snapshot.documents.map { doc ->
            val millis = extractMillis(doc)
            val timestamp = if (millis > 0L) Timestamp(Date(millis)) else Timestamp.now()
            val order = doc.toObject(OrderModel::class.java) ?: OrderModel()
            order.copy(id = doc.id, createdAt = timestamp, createdAtMillis = millis)
        }

        val startTimeMs = getStartTimeInMillis(period)
        val filteredByTime = if (startTimeMs > 0L) {
            allOrders.filter { it.createdAtMillis >= startTimeMs }
        } else {
            allOrders
        }

        return filteredByTime.filter { isCompletedOrPaid(it.status) }
    }

    suspend fun fetchPreviousPeriodOrders(period: String): List<OrderModel> {
        val snapshot = ordersRef.get().await()
        val allOrders = snapshot.documents.map { doc ->
            val millis = extractMillis(doc)
            val timestamp = if (millis > 0L) Timestamp(Date(millis)) else Timestamp.now()
            val order = doc.toObject(OrderModel::class.java) ?: OrderModel()
            order.copy(id = doc.id, createdAt = timestamp, createdAtMillis = millis)
        }

        val (startMs, endMs) = getPreviousTimeRangeInMillis(period)
        if (startMs == 0L || endMs == 0L) return emptyList()

        return allOrders.filter { order ->
            order.createdAtMillis in startMs..endMs && isCompletedOrPaid(order.status)
        }
    }

    suspend fun fetchOrdersForMonthYear(year: Int, month: Int): List<OrderModel> {
        val snapshot = ordersRef.get().await()
        val allOrders = snapshot.documents.map { doc ->
            val millis = extractMillis(doc)
            val timestamp = if (millis > 0L) Timestamp(Date(millis)) else Timestamp.now()
            val order = doc.toObject(OrderModel::class.java) ?: OrderModel()
            order.copy(id = doc.id, createdAt = timestamp, createdAtMillis = millis)
        }

        val calendar = Calendar.getInstance().apply {
            set(year, month, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = calendar.timeInMillis
        calendar.add(Calendar.MONTH, 1)
        val endMs = calendar.timeInMillis - 1

        return allOrders.filter { order ->
            order.createdAtMillis in startMs..endMs && isCompletedOrPaid(order.status)
        }
    }

    private fun isCompletedOrPaid(status: String): Boolean {
        return status.equals("Completed", ignoreCase = true) ||
                status.equals("Ready", ignoreCase = true) ||
                status.equals("Preparing", ignoreCase = true) ||
                status.equals("Pending", ignoreCase = true)
    }

    private fun getStartTimeInMillis(filter: String): Long {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return when (filter.lowercase().trim().replace("_", " ").replace("-", " ")) {
            "today" -> calendar.timeInMillis
            "this week", "week" -> {
                calendar.firstDayOfWeek = Calendar.MONDAY
                calendar.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                calendar.timeInMillis
            }
            "this month", "month" -> {
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                calendar.timeInMillis
            }
            else -> 0L
        }
    }

    private fun getPreviousTimeRangeInMillis(filter: String): Pair<Long, Long> {
        val calendar = Calendar.getInstance()
        val normalized = filter.lowercase().trim().replace("_", " ").replace("-", " ")
        when (normalized) {
            "today" -> {
                calendar.add(Calendar.DAY_OF_YEAR, -1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                val start = calendar.timeInMillis
                calendar.set(Calendar.HOUR_OF_DAY, 23)
                calendar.set(Calendar.MINUTE, 59)
                calendar.set(Calendar.SECOND, 59)
                return Pair(start, calendar.timeInMillis)
            }
            "this week", "week" -> {
                calendar.firstDayOfWeek = Calendar.MONDAY
                calendar.add(Calendar.WEEK_OF_YEAR, -1)
                calendar.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                val start = calendar.timeInMillis
                val endCal = calendar.clone() as Calendar
                endCal.add(Calendar.DAY_OF_YEAR, 7)
                endCal.add(Calendar.MILLISECOND, -1)
                return Pair(start, endCal.timeInMillis)
            }
            "this month", "month" -> {
                calendar.add(Calendar.MONTH, -1)
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                val start = calendar.timeInMillis
                val endCal = calendar.clone() as Calendar
                endCal.add(Calendar.MONTH, 1)
                endCal.add(Calendar.MILLISECOND, -1)
                return Pair(start, endCal.timeInMillis)
            }
            else -> return Pair(0L, 0L)
        }
    }
}