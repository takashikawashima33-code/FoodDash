package com.fooddash.app.repository

import android.util.Log
import com.fooddash.app.model.MenuItem
import com.fooddash.app.model.Order
import com.fooddash.app.model.Rating
import com.fooddash.app.model.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Calendar

class AdminRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    // =========================================================================
    // AUTH & USER HELPERS
    // =========================================================================

    /**
     * Observes Firebase Auth state changes to prevent race conditions during session restoration.
     */
    fun observeAuthState(): Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser?.uid)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    /**
     * Retrieves the admin user's display name or email.
     */
    suspend fun getAdminName(uid: String): String = try {
        val doc = firestore.collection("users").document(uid).get().await()
        val userProfile = doc.toObject(UserProfile::class.java)
        userProfile?.fullName ?: doc.getString("name") ?: auth.currentUser?.email?.substringBefore("@") ?: "Admin"
    } catch (e: Exception) {
        "Admin"
    }

    suspend fun getUserRole(uid: String): String = try {
        firestore.collection("users").document(uid)
            .get().await()
            .toObject(UserProfile::class.java)?.role ?: "Student"
    } catch (e: Exception) { "Student" }

    suspend fun getTotalUsers(): Int = try {
        firestore.collection("users").get().await().size()
    } catch (e: Exception) { 0 }


    // =========================================================================
    // DASHBOARD & REALTIME LISTENERS
    // =========================================================================

    /**
     * Live-streams count of pending/preparing orders requiring immediate admin action.
     */
    fun observePendingOrdersCount(): Flow<Int> = callbackFlow {
        val registration = firestore.collection("orders")
            .whereIn("status", listOf("Order Placed", "Pending", "Preparing"))
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(0)
                    return@addSnapshotListener
                }
                trySend(snapshot?.size() ?: 0)
            }
        awaitClose { registration.remove() }
    }

    /**
     * Live-streams low-stock ingredients where stockQuantity <= lowStockThreshold.
     * Returns a pair of (Total Low-Stock Count, Sample Item Names List).
     */
    fun observeLowStockIngredients(): Flow<Pair<Int, List<String>>> = callbackFlow {
        val registration = firestore.collection("ingredients")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(Pair(0, emptyList()))
                    return@addSnapshotListener
                }
                val lowStockNames = snapshot.documents.mapNotNull { doc ->
                    val name = doc.getString("name") ?: ""
                    val stock = doc.getDouble("stockQuantity") ?: doc.getLong("stockQuantity")?.toDouble() ?: 0.0
                    val threshold = doc.getDouble("lowStockThreshold") ?: doc.getLong("lowStockThreshold")?.toDouble() ?: 5.0
                    if (stock <= threshold && name.isNotBlank()) name else null
                }
                trySend(Pair(lowStockNames.size, lowStockNames.take(3)))
            }
        awaitClose { registration.remove() }
    }

    /**
     * Fetches orders filtered from a starting timestamp (for range-based calculations).
     */
    suspend fun getOrdersFromTimestamp(startTimeMs: Long): List<Order> = try {
        val query = if (startTimeMs > 0) {
            firestore.collection("orders")
                .whereGreaterThanOrEqualTo("createdAt", Timestamp(startTimeMs / 1000, 0))
        } else {
            firestore.collection("orders")
        }
        val snapshot = query.get().await()
        snapshot.documents.mapNotNull { doc ->
            doc.toObject(Order::class.java)?.apply {
                if (id.isEmpty()) id = doc.id
            }
        }.sortedByDescending { it.createdAtMillis }
    } catch (e: Exception) { emptyList() }

    /**
     * Fetches orders bounded strictly between two timestamps.
     * Used to pull current and previous period comparison slices.
     */
    suspend fun getOrdersBetweenTimestamps(startMs: Long, endMs: Long): List<Order> = try {
        val snapshot = firestore.collection("orders")
            .whereGreaterThanOrEqualTo("createdAt", Timestamp(startMs / 1000, 0))
            .whereLessThanOrEqualTo("createdAt", Timestamp(endMs / 1000, 0))
            .get()
            .await()

        snapshot.documents.mapNotNull { doc ->
            doc.toObject(Order::class.java)?.apply {
                if (id.isEmpty()) id = doc.id
            }
        }
    } catch (e: Exception) {
        emptyList()
    }

    /**
     * Fetches orders from the last 7 days for sales chart rendering.
     */
    suspend fun getOrdersLast7Days(): List<Order> = try {
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -6)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val snapshot = firestore.collection("orders")
            .whereGreaterThanOrEqualTo("createdAt", Timestamp(cal.time))
            .get()
            .await()

        snapshot.documents.mapNotNull { doc ->
            doc.toObject(Order::class.java)?.apply {
                if (id.isEmpty()) id = doc.id
            }
        }
    } catch (e: Exception) { emptyList() }


    // =========================================================================
    // EXISTING ORDER METHODS
    // =========================================================================

    suspend fun getTotalOrders(): Int = try {
        firestore.collection("orders").get().await().size()
    } catch (e: Exception) { 0 }

    suspend fun getTotalSales(): Double = try {
        firestore.collection("orders").get().await()
            .documents.mapNotNull { doc ->
                doc.toObject(Order::class.java)?.total
            }.sum()
    } catch (e: Exception) { 0.0 }

    /**
     * Fetches all orders directly from local cache or server seamlessly.
     */
    suspend fun getAllOrders(): List<Order> = try {
        firestore.collection("orders")
            .get().await()
            .documents.mapNotNull { doc ->
                doc.toObject(Order::class.java)?.apply {
                    if (id.isEmpty()) id = doc.id
                }
            }.sortedByDescending { it.createdAtMillis }
    } catch (e: Exception) { emptyList() }

    /**
     * Explicit forced server fetch for pull-to-refresh and manual sync operations.
     */
    suspend fun getAllOrdersFromServer(): Result<List<Order>> = try {
        val querySnapshot = firestore.collection("orders")
            .get(Source.SERVER).await()

        val orders = querySnapshot.documents.mapNotNull { doc ->
            doc.toObject(Order::class.java)?.apply {
                if (id.isEmpty()) id = doc.id
            }
        }.sortedByDescending { it.createdAtMillis }

        Result.success(orders)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Live-streams all orders newest first.
     * Evaluates data unconditionally to prevent cold-start empty screens.
     */
    fun observeAllOrders(): Flow<List<Order>> = callbackFlow {
        val registration = firestore.collection("orders")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    Log.e("AdminRepository", "Error observing orders", error)
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val orders = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(Order::class.java)?.apply {
                            if (id.isEmpty()) id = doc.id
                        }
                    }.sortedByDescending { it.createdAtMillis }

                    trySend(orders)
                }
            }
        awaitClose { registration.remove() }
    }

    /**
     * Updates order status writing to both 'orderStatus' and 'status' fields
     * to keep backward and forward database schema consistent.
     */
    suspend fun updateOrderStatus(orderId: String, status: String): Result<Unit> = try {
        firestore.collection("orders").document(orderId)
            .update("orderStatus", status, "status", status).await()
        Result.success(Unit)
    } catch (e: Exception) { Result.failure(e) }


    // =========================================================================
    // MENU METHODS — all targeting "menuItems" collection
    // =========================================================================

    suspend fun addMenuItem(item: MenuItem): Result<Unit> = try {
        val ref = firestore.collection("menuItems").document()
        val data = hashMapOf<String, Any?>(
            "id"              to ref.id,
            "name"            to item.name.trim(),
            "description"     to item.description.trim(),
            "price"           to item.price,
            "category"        to item.category,
            "imageUrl"        to item.imageUrl.trim(),
            "available"       to item.available,
            "soldOut"         to item.soldOut,
            "stock"           to item.stock,
            "prepTimeMinutes" to item.prepTimeMinutes,
            "featured"        to item.featured,
            "sortOrder"       to item.sortOrder,
            "rating"          to item.rating,
            "ratingCount"     to item.ratingCount,
            "createdAt"       to FieldValue.serverTimestamp(),
            "updatedAt"       to FieldValue.serverTimestamp()
        )
        ref.set(data).await()
        Result.success(Unit)
    } catch (e: Exception) { Result.failure(e) }

    suspend fun updateMenuItem(item: MenuItem): Result<Unit> = try {
        val data = hashMapOf<String, Any?>(
            "name"            to item.name.trim(),
            "description"     to item.description.trim(),
            "price"           to item.price,
            "category"        to item.category,
            "imageUrl"        to item.imageUrl.trim(),
            "available"       to item.available,
            "soldOut"         to item.soldOut,
            "stock"           to item.stock,
            "prepTimeMinutes" to item.prepTimeMinutes,
            "featured"        to item.featured,
            "sortOrder"       to item.sortOrder,
            "updatedAt"       to FieldValue.serverTimestamp()
        )
        firestore.collection("menuItems").document(item.id)
            .set(data, SetOptions.merge()).await()
        Result.success(Unit)
    } catch (e: Exception) { Result.failure(e) }

    suspend fun deleteMenuItem(itemId: String): Result<Unit> = try {
        firestore.collection("menuItems").document(itemId).delete().await()
        Result.success(Unit)
    } catch (e: Exception) { Result.failure(e) }

    suspend fun updateStock(itemId: String, newStock: Int): Result<Unit> = try {
        firestore.collection("menuItems").document(itemId)
            .update(
                mapOf(
                    "stock"     to newStock,
                    "soldOut"   to (newStock <= 0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: Exception) { Result.failure(e) }

    /**
     * Updates availability directly targeting the 'available' field matching Firestore model.
     */
    suspend fun updateAvailability(itemId: String, available: Boolean): Result<Unit> = try {
        Log.d("FoodDashDebug", "updateAvailability() WRITING itemId=$itemId available=$available")
        firestore.collection("menuItems").document(itemId)
            .update(
                mapOf(
                    "available"  to available,
                    "updatedAt"  to FieldValue.serverTimestamp()
                )
            ).await()
        Log.d("FoodDashDebug", "updateAvailability() WRITE CONFIRMED itemId=$itemId available=$available")
        Result.success(Unit)
    } catch (e: Exception) {
        Log.e("FoodDashDebug", "updateAvailability() WRITE FAILED itemId=$itemId: ${e.message}", e)
        Result.failure(e)
    }

    /**
     * Updates soldOut status directly in Firestore.
     * Also syncs stock to 0 when marking sold out so both fields stay consistent.
     */
    suspend fun updateSoldOut(itemId: String, soldOut: Boolean): Result<Unit> = try {
        firestore.collection("menuItems").document(itemId)
            .update(
                mapOf(
                    "soldOut"   to soldOut,
                    "stock"     to if (soldOut) 0 else null,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateAllAvailability(itemIds: List<String>, available: Boolean): Result<Unit> = try {
        Log.d("FoodDashDebug", "updateAllAvailability() BATCH WRITING items=$itemIds available=$available")
        val batch = firestore.batch()
        itemIds.forEach { id ->
            val ref = firestore.collection("menuItems").document(id)
            batch.update(
                ref,
                mapOf(
                    "available"  to available,
                    "updatedAt"  to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
        Log.d("FoodDashDebug", "updateAllAvailability() BATCH SUCCESS available=$available")
        Result.success(Unit)
    } catch (e: Exception) {
        Log.e("FoodDashDebug", "updateAllAvailability() BATCH FAILED: ${e.message}", e)
        Result.failure(e)
    }


    // =========================================================================
    // RATINGS
    // =========================================================================

    suspend fun getAllRatings(): List<Rating> = try {
        firestore.collection("ratings")
            .get().await()
            .documents.mapNotNull { it.toObject(Rating::class.java)?.copy(id = it.id) }
    } catch (e: Exception) { emptyList() }
}