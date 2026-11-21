package com.fooddash.app.repository

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.Date

data class UserModel(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val studentId: String = "",
    val phone: String = "",
    val role: String = "customer", // customer, admin
    val status: String = "active", // active or disabled
    val createdAt: Timestamp = Timestamp.now(),
    val orderCount: Int = 0
)

class UsersRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val usersRef = firestore.collection("users")

    suspend fun fetchAllUsers(): List<UserModel> {
        return try {
            val snapshot = usersRef.get().await()
            Log.d("UsersRepository", "Successfully fetched ${snapshot.documents.size} users from Firestore.")

            snapshot.documents.map { doc ->
                val id = doc.id
                // Support both 'name' and 'fullName' fields from Firestore
                val name = doc.getString("name") ?: doc.getString("fullName") ?: "Unnamed User"
                val email = doc.getString("email") ?: ""
                val studentId = doc.getString("studentId") ?: doc.getString("student_id") ?: ""
                val phone = doc.getString("phone") ?: doc.getString("phoneNumber") ?: ""

                // Map Firestore role ("Student", "customer", "admin") to app roles ("customer", "admin")
                val rawRole = doc.getString("role") ?: "customer"
                val role = if (rawRole.equals("student", true)) "customer" else rawRole

                val status = doc.getString("status") ?: "active"

                // Robust timestamp extraction with fallback to current time if missing
                val rawTimestamp = doc.get("createdAt") ?: doc.get("created_at")
                val timestamp = when (rawTimestamp) {
                    is Timestamp -> rawTimestamp
                    is Date -> Timestamp(rawTimestamp)
                    is Long -> Timestamp(Date(rawTimestamp))
                    else -> Timestamp.now()
                }

                val orderCount = doc.getLong("orderCount")?.toInt()
                    ?: doc.getLong("order_count")?.toInt()
                    ?: 0

                UserModel(
                    id = id,
                    name = name,
                    email = email,
                    studentId = studentId,
                    phone = phone,
                    role = role,
                    status = status,
                    createdAt = timestamp,
                    orderCount = orderCount
                )
            }
        } catch (e: Exception) {
            Log.e("UsersRepository", "Error fetching users: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun updateUserStatus(userId: String, newStatus: String) {
        usersRef.document(userId).update("status", newStatus).await()
    }

    suspend fun updateUserRole(userId: String, newRole: String) {
        usersRef.document(userId).update("role", newRole).await()
    }

    suspend fun sendPasswordReset(email: String) {
        FirebaseAuth.getInstance().sendPasswordResetEmail(email).await()
    }

    suspend fun deleteUser(userId: String) {
        usersRef.document(userId).delete().await()
    }
}