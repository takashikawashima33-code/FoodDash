package com.fooddash.app.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.repository.UserModel
import com.fooddash.app.repository.UsersRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.Date
import kotlinx.coroutines.launch

class UserDetailViewModel : ViewModel() {
    private val repository = UsersRepository()
    private val firestore = FirebaseFirestore.getInstance()

    var actionStatusMessage by mutableStateOf<String?>(null)
        private set

    var isLoading by mutableStateOf(false)
        private set

    suspend fun fetchUserById(userId: String): UserModel? {
        return try {
            val doc = firestore.collection("users").document(userId).get().await()
            if (doc.exists()) {
                val id = doc.id
                val name = doc.getString("name") ?: doc.getString("fullName") ?: "Unnamed User"
                val email = doc.getString("email") ?: ""
                val studentId = doc.getString("studentId") ?: doc.getString("student_id") ?: ""
                val phone = doc.getString("phone") ?: doc.getString("phoneNumber") ?: ""

                val rawRole = doc.getString("role") ?: "customer"
                val role = if (rawRole.equals("student", true)) "customer" else rawRole
                val status = doc.getString("status") ?: "active"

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

                UserModel(id, name, email, studentId, phone, role, status, timestamp, orderCount)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    fun updateUserStatus(userId: String, newStatus: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            isLoading = true
            try {
                repository.updateUserStatus(userId, newStatus)
                actionStatusMessage = "Status updated successfully"
                onSuccess()
            } catch (e: Exception) {
                actionStatusMessage = e.localizedMessage
            } finally {
                isLoading = false
            }
        }
    }

    fun updateUserRole(userId: String, newRole: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            isLoading = true
            try {
                repository.updateUserRole(userId, newRole)
                actionStatusMessage = "Role updated successfully"
                onSuccess()
            } catch (e: Exception) {
                actionStatusMessage = e.localizedMessage
            } finally {
                isLoading = false
            }
        }
    }

    fun sendPasswordReset(email: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            isLoading = true
            try {
                repository.sendPasswordReset(email)
                actionStatusMessage = "Password reset email sent."
                onSuccess()
            } catch (e: Exception) {
                actionStatusMessage = e.localizedMessage
            } finally {
                isLoading = false
            }
        }
    }

    fun deleteUser(userId: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            isLoading = true
            try {
                repository.deleteUser(userId)
                actionStatusMessage = "User deleted successfully."
                onSuccess()
            } catch (e: Exception) {
                actionStatusMessage = e.localizedMessage
            } finally {
                isLoading = false
            }
        }
    }

    fun clearMessage() {
        actionStatusMessage = null
    }
}