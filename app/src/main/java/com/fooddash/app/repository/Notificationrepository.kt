package com.fooddash.app.repository

import android.util.Log
import com.fooddash.app.model.AppNotification
import com.fooddash.app.model.NotificationType
import com.fooddash.app.model.Order
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

private const val TAG = "NotificationRepo"

class NotificationRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    suspend fun createNotification(uid: String, notification: AppNotification): Result<Unit> {
        return try {
            if (uid.isBlank()) return Result.success(Unit)
            val docRef = firestore.collection("users").document(uid)
                .collection("notifications").document()
            val finalNotification = notification.copy(id = docRef.id)
            docRef.set(finalNotification).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error creating notification: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun createAdminNotification(notification: AppNotification): Result<Unit> {
        return try {
            val docRef = firestore.collection("admin_notifications").document()
            val finalNotification = notification.copy(id = docRef.id)
            docRef.set(finalNotification).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error creating admin notification: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun getNotifications(): Result<List<AppNotification>> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(emptyList())
            val snapshot = firestore.collection("users").document(uid)
                .collection("notifications")
                .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                .get().await()
            val items = snapshot.documents.mapNotNull { it.toObject(AppNotification::class.java)?.copy(id = it.id) }
            Result.success(items)
        } catch (e: Exception) {
            Result.success(emptyList())
        }
    }

    fun observeUserNotifications(uid: String): Flow<List<AppNotification>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyList())
            return@callbackFlow
        }

        val listener = firestore.collection("users").document(uid)
            .collection("notifications")
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "observeUserNotifications error: ${error.message}", error)
                    return@addSnapshotListener
                }

                if (snapshot != null && !snapshot.isEmpty) {
                    val notifs = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(AppNotification::class.java)?.copy(id = doc.id)
                    }
                    trySend(notifs)
                } else {
                    // Fallback: Generate real notification objects directly from user's active orders
                    firestore.collection("orders")
                        .whereEqualTo("userId", uid)
                        .get()
                        .addOnSuccessListener { orderSnap ->
                            val generated = orderSnap.documents.mapNotNull { doc ->
                                val order = doc.toObject(Order::class.java)?.apply {
                                    if (id.isBlank()) id = doc.id
                                } ?: return@mapNotNull null

                                val displayId = if (order.id.startsWith("ORD-", ignoreCase = true)) {
                                    "#${order.id.uppercase()}"
                                } else if (order.id.length >= 6) {
                                    "#ORD-${order.id.takeLast(6).uppercase()}"
                                } else {
                                    "#${order.id.uppercase()}"
                                }

                                val title = when (order.status) {
                                    "Order Placed", "Pending" -> "Your order $displayId has been placed."
                                    "Preparing" -> "Your order $displayId is being prepared."
                                    "Ready For Pickup", "Ready for Pickup", "Ready" -> "Your order $displayId is ready for pickup!"
                                    "Completed" -> "Your order $displayId was completed."
                                    else -> "Your order $displayId status: ${order.status}"
                                }

                                AppNotification(
                                    id = order.id,
                                    title = title,
                                    type = NotificationType.ORDERS,
                                    createdAtMillis = order.createdAtMillis,
                                    relatedOrderId = order.id
                                )
                            }.sortedByDescending { it.createdAtMillis }

                            trySend(generated)
                        }
                        .addOnFailureListener {
                            trySend(emptyList())
                        }
                }
            }

        awaitClose { listener.remove() }
    }

    fun observeAdminNotifications(): Flow<List<AppNotification>> = callbackFlow {
        val listener = firestore.collection("admin_notifications")
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "observeAdminNotifications error: ${error.message}", error)
                    return@addSnapshotListener
                }

                val notifs = mutableListOf<AppNotification>()

                if (snapshot != null && !snapshot.isEmpty) {
                    notifs.addAll(snapshot.documents.mapNotNull { doc ->
                        doc.toObject(AppNotification::class.java)?.copy(id = doc.id)
                    })
                }

                // Query recent orders and generate admin order notifications if admin_notifications is empty/sparse
                firestore.collection("orders")
                    .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                    .limit(20)
                    .get()
                    .addOnSuccessListener { orderSnap ->
                        val orderNotifs = orderSnap.documents.mapNotNull { doc ->
                            val order = doc.toObject(Order::class.java)?.apply {
                                if (id.isBlank()) id = doc.id
                            } ?: return@mapNotNull null

                            val displayId = if (order.id.startsWith("ORD-", ignoreCase = true)) {
                                "#${order.id.uppercase()}"
                            } else if (order.id.length >= 6) {
                                "#ORD-${order.id.takeLast(6).uppercase()}"
                            } else {
                                "#${order.id.uppercase()}"
                            }

                            AppNotification(
                                id = "admin_${order.id}",
                                title = "New order received $displayId — ₱${order.total.toInt()}",
                                type = NotificationType.ORDERS,
                                createdAtMillis = order.createdAtMillis,
                                relatedOrderId = order.id
                            )
                        }

                        val combined = (notifs + orderNotifs)
                            .distinctBy { it.id }
                            .sortedByDescending { it.createdAtMillis }

                        trySend(combined)
                    }
                    .addOnFailureListener {
                        trySend(notifs.sortedByDescending { it.createdAtMillis })
                    }
            }

        awaitClose { listener.remove() }
    }
}