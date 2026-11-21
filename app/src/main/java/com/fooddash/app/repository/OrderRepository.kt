package com.fooddash.app.repository

import android.util.Log
import com.fooddash.app.model.Order
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

private const val TAG = "FoodDashDebug"

class OrderRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val ordersCollection = firestore.collection("orders")

    // The one and only collection where menu items live
    private val menuCollection = firestore.collection("menuItems")

    // --- STUDENT METHODS ---

    /**
     * Creates the order document and immediately deducts stock from menuItems.
     * Looks items up by their itemId first (exact), then falls back to name match.
     * Marks soldOut = true and available = false when stock reaches 0.
     */
    suspend fun placeOrder(order: Order): Result<String> {
        return try {
            val uid = auth.currentUser?.uid
                ?: return Result.failure(IllegalStateException("Not signed in"))

            val docRef = ordersCollection.document()
            val now = System.currentTimeMillis()

            val finalOrder = order.copy(
                id = docRef.id,
                userId = uid,
                createdAtMillis = if (order.createdAtMillis == 0L) now else order.createdAtMillis
            )

            // 1. Save the order
            docRef.set(finalOrder).await()

            // 2. Deduct stock for each ordered item
            val itemsToDeduct = finalOrder.displayItems.ifEmpty { finalOrder.items }
            if (itemsToDeduct.isEmpty()) return Result.success(docRef.id)

            for (orderedItem in itemsToDeduct) {
                val qtyOrdered = if (orderedItem.quantity > 0) orderedItem.quantity else 1

                // --- Try exact ID lookup first (fast, accurate) ---
                val menuDocRef = if (orderedItem.itemId.isNotBlank()) {
                    val snap = menuCollection.document(orderedItem.itemId).get().await()
                    if (snap.exists()) snap.reference else null
                } else null

                // --- Fall back to name match if no itemId ---
                val resolvedRef = menuDocRef ?: run {
                    if (orderedItem.name.isBlank()) return@run null
                    val snap = menuCollection.get().await()
                    snap.documents.firstOrNull { doc ->
                        val docName = doc.getString("name") ?: ""
                        docName.trim().equals(orderedItem.name.trim(), ignoreCase = true)
                    }?.reference
                }

                if (resolvedRef == null) {
                    Log.w(TAG, "placeOrder: could not find menuItem for '${orderedItem.name}' (id='${orderedItem.itemId}') — skipping stock deduct")
                    continue
                }

                // --- Read current stock ---
                val menuSnap = resolvedRef.get().await()
                val rawStock = menuSnap.get("servingsAvailable")
                    ?: menuSnap.get("stock")

                val currentStock = when (rawStock) {
                    is Number -> rawStock.toInt()
                    is String -> rawStock.toIntOrNull()
                    else -> null   // null means unlimited — don't deduct
                }

                if (currentStock == null) {
                    Log.d(TAG, "placeOrder: '${orderedItem.name}' has unlimited stock — skipping deduct")
                    continue
                }

                val newStock = (currentStock - qtyOrdered).coerceAtLeast(0)
                val isSoldOut = newStock <= 0

                Log.d(TAG, "placeOrder: deducting $qtyOrdered from '${orderedItem.name}' — $currentStock → $newStock (soldOut=$isSoldOut)")

                resolvedRef.update(
                    mapOf(
                        // Keep both fields in sync so effectiveStock always resolves
                        "stock"             to newStock,
                        "servingsAvailable" to newStock,
                        "soldOut"           to isSoldOut,
                        // When stock hits 0 mark the item unavailable so students see SOLD OUT
                        "available"         to !isSoldOut,
                        "updatedAt"         to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(docRef.id)
        } catch (e: Exception) {
            Log.e(TAG, "placeOrder error: ${e.message}", e)
            Result.failure(e)
        }
    }

    /** Live-streams a single order's status — used by Order Tracking. */
    fun observeOrder(orderId: String): Flow<Order?> = callbackFlow {
        val registration = ordersCollection.document(orderId)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "observeOrder error: ${error.message}", error)
                    trySend(null)
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    val order = snapshot.toObject(Order::class.java)?.apply {
                        if (id.isEmpty()) id = snapshot.id
                    }
                    trySend(order)
                } else {
                    trySend(null)
                }
            }
        awaitClose { registration.remove() }
    }

    /**
     * Live-streams the signed-in user's order history.
     */
    fun observeUserOrders(): Flow<List<Order>> = callbackFlow {
        var firestoreListener: ListenerRegistration? = null

        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val uid = firebaseAuth.currentUser?.uid
            firestoreListener?.remove()

            if (!uid.isNullOrEmpty()) {
                firestoreListener = ordersCollection
                    .whereEqualTo("userId", uid)
                    .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                        if (error != null) {
                            Log.e(TAG, "observeUserOrders error: ${error.message}", error)
                            trySend(emptyList())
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
            } else {
                trySend(emptyList())
            }
        }

        auth.addAuthStateListener(authListener)

        awaitClose {
            auth.removeAuthStateListener(authListener)
            firestoreListener?.remove()
        }
    }

    /**
     * Forced server fetch bypassing local offline cache for pull-to-refresh sync.
     */
    suspend fun getUserOrdersFromServer(): Result<List<Order>> {
        return try {
            val uid = auth.currentUser?.uid
                ?: return Result.failure(IllegalStateException("Not signed in"))
            val querySnapshot = ordersCollection
                .whereEqualTo("userId", uid)
                .get(Source.SERVER)
                .await()

            val orders = querySnapshot.documents.mapNotNull { doc ->
                doc.toObject(Order::class.java)?.apply {
                    if (id.isEmpty()) id = doc.id
                }
            }.sortedByDescending { it.createdAtMillis }

            Result.success(orders)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- ADMIN ORDER MANAGEMENT METHODS ---

    fun observeAllOrders(): Flow<List<Order>> = callbackFlow {
        var firestoreListener: ListenerRegistration? = null

        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            firestoreListener?.remove()

            if (user != null) {
                firestoreListener = ordersCollection
                    .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                    .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                        if (error != null) {
                            Log.e(TAG, "observeAllOrders error: ${error.message}", error)
                            trySend(emptyList())
                            return@addSnapshotListener
                        }

                        if (snapshot != null) {
                            val orders = snapshot.documents.mapNotNull { doc ->
                                doc.toObject(Order::class.java)?.apply {
                                    if (id.isEmpty()) id = doc.id
                                }
                            }
                            trySend(orders)
                        }
                    }
            } else {
                trySend(emptyList())
            }
        }

        auth.addAuthStateListener(authListener)

        awaitClose {
            auth.removeAuthStateListener(authListener)
            firestoreListener?.remove()
        }
    }

    suspend fun updateOrderStatus(orderId: String, status: String): Result<Unit> = runCatching {
        ordersCollection.document(orderId).update(
            mapOf(
                "status"    to status,
                "updatedAt" to Timestamp.now()
            )
        ).await()
    }

    suspend fun updatePaymentStatus(orderId: String, paymentStatus: String): Result<Unit> = runCatching {
        ordersCollection.document(orderId).update(
            mapOf(
                "paymentStatus" to paymentStatus,
                "updatedAt"     to Timestamp.now()
            )
        ).await()
    }

    suspend fun cancelOrder(orderId: String, reason: String = ""): Result<Unit> = runCatching {
        ordersCollection.document(orderId).update(
            mapOf(
                "status"             to "CANCELLED",
                "cancellationReason" to reason,
                "updatedAt"          to Timestamp.now()
            )
        ).await()
    }

    suspend fun getOrdersByStatus(status: String): Result<List<Order>> {
        return try {
            val snapshot = ordersCollection
                .whereEqualTo("status", status)
                .get(Source.SERVER)
                .await()

            val orders = snapshot.documents.mapNotNull { doc ->
                doc.toObject(Order::class.java)?.apply {
                    if (id.isEmpty()) id = doc.id
                }
            }.sortedByDescending { it.createdAtMillis }

            Result.success(orders)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}