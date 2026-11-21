package com.fooddash.app.repository

import com.fooddash.app.model.Order
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Streams live updates for a single order, so the Order Tracking screen
 * reflects status changes (e.g. an admin marking it "Preparing") without
 * the user needing to refresh manually.
 */
class OrderTrackingRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun observeOrder(orderId: String): Flow<Order?> = callbackFlow {
        val registration = firestore.collection("orders").document(orderId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                trySend(snapshot?.toObject(Order::class.java))
            }
        awaitClose { registration.remove() }
    }
}