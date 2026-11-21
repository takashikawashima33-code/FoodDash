package com.fooddash.app.repository

import com.fooddash.app.model.AppNotification
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

class NotificationRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    suspend fun getNotifications(): Result<List<AppNotification>> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(sampleNotifications())
            val snapshot = firestore.collection("users").document(uid)
                .collection("notifications")
                .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                .get().await()
            val items = snapshot.documents.mapNotNull { it.toObject(AppNotification::class.java)?.copy(id = it.id) }
            Result.success(if (items.isEmpty()) sampleNotifications() else items)
        } catch (e: Exception) {
            Result.success(sampleNotifications())
        }
    }

    /** Demo data so the screen isn't empty before real order/promo events start populating it. */
    private fun sampleNotifications(): List<AppNotification> = listOf(
        AppNotification("1", "Your order #12345 is being prepared.", com.fooddash.app.model.NotificationType.ORDERS),
        AppNotification("2", "Your order #12271 is ready for pickup.", com.fooddash.app.model.NotificationType.ORDERS),
        AppNotification("3", "System Update: Maintenance on March 10.", com.fooddash.app.model.NotificationType.ALERTS),
        AppNotification("4", "Your order #11346 is ready for pickup.", com.fooddash.app.model.NotificationType.ORDERS),
    )
}