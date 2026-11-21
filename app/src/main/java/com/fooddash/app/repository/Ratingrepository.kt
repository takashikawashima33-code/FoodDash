package com.fooddash.app.repository

import com.fooddash.app.model.Rating
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

class RatingRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    suspend fun submitRating(rating: Rating): Result<Unit> {
        return try {
            val user = auth.currentUser
            val uid = user?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
            val userName = user.displayName.takeIf { !it.isNullOrBlank() } ?: "Student User"
            val userEmail = user.email ?: "student@spcba.edu.ph"

            // 1. Save rating to the "ratings" collection
            val ratingDocRef = firestore.collection("ratings").document()
            val finalRating = rating.copy(id = ratingDocRef.id, userId = uid)
            ratingDocRef.set(finalRating).await()

            // 2. If the comment/feedback is provided, also send it to the "suggestions"
            // collection so it automatically appears in Admin Approvals & Messages -> Messages tab!
            if (rating.comment.isNotBlank()) {
                val suggestionData = hashMapOf(
                    "userId" to uid,
                    "userEmail" to userEmail,
                    "userName" to userName,
                    "suggestion" to "Rating for ${rating.itemName} (${rating.foodRating}★ Food, ${rating.vendorRating}★ Vendor): ${rating.comment.trim()}",
                    "createdAt" to FieldValue.serverTimestamp()
                )
                firestore.collection("suggestions").add(suggestionData).await()
            }

            // 3. Find the matching menu item in Firestore and atomically update its rating & ratingCount
            val menuQuery = firestore.collection("menuItems")
                .whereEqualTo("name", rating.itemName)
                .get()
                .await()

            for (document in menuQuery.documents) {
                val itemRef = document.reference
                firestore.runTransaction { transaction ->
                    val snapshot = transaction.get(itemRef)
                    val currentRating = snapshot.getDouble("rating") ?: 0.0
                    val currentCount = (snapshot.getLong("ratingCount") ?: 0L).toInt()

                    val newCount = currentCount + 1
                    val newAverage = ((currentRating * currentCount) + rating.foodRating) / newCount
                    val roundedRating = (newAverage * 10.0).roundToInt() / 10.0

                    transaction.update(itemRef, "rating", roundedRating)
                    transaction.update(itemRef, "ratingCount", newCount)
                }.await()
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}