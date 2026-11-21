package com.fooddash.app.repository

import com.fooddash.app.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    val currentUser get() = auth.currentUser

    suspend fun login(email: String, password: String): Result<Unit> {
        return try {
            auth.signInWithEmailAndPassword(email.trim(), password).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun register(
        fullName: String,
        email: String,
        password: String,
        role: String,
        passcode: String? = null
    ): Result<Unit> {
        return try {
            val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
            val uid = result.user?.uid ?: throw IllegalStateException("No UID returned")

            val isAdmin = role == "Admin"
            val isMainAdminPasscode = passcode == "FOODDASH2026"

            // Main Admins registering with the passcode OR regular Customers are auto-approved.
            // Regular Admins registering without the main passcode will require approval.
            val autoApprove = !isAdmin || isMainAdminPasscode

            val userMap = hashMapOf(
                "uid" to uid,
                "fullName" to fullName,
                "email" to email.trim(),
                "role" to role,
                "isApproved" to autoApprove,
                "approved" to autoApprove,
                "createdAt" to System.currentTimeMillis()
            )

            firestore.collection("users").document(uid).set(userMap).await()

            // Only send standard email verification to Customers
            if (!isAdmin) {
                result.user?.sendEmailVerification()?.await()
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Check if the logged-in user is approved by the Main Admin.
     * Unapproved Admins will return false.
     */
    suspend fun isUserApproved(uid: String): Boolean {
        return try {
            val doc = firestore.collection("users").document(uid).get().await()
            val isApproved = doc.getBoolean("isApproved")
            val approved = doc.getBoolean("approved")
            val role = doc.getString("role")

            // Check either field name ('isApproved' or 'approved'), default to false for Admins and true for non-Admins
            (isApproved ?: approved) ?: (role != "Admin")
        } catch (e: Exception) {
            false
        }
    }

    /** Fetches all unapproved Admin registration requests for the Main Admin to review. */
    suspend fun getPendingAdminRequests(): List<UserProfile> {
        return try {
            val snapshot = firestore.collection("users")
                .whereEqualTo("role", "Admin")
                .whereEqualTo("isApproved", false)
                .get()
                .await()

            snapshot.toObjects(UserProfile::class.java)
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** Approves an admin registration request. */
    suspend fun approveAdminUser(uid: String): Result<Unit> {
        return try {
            val updates = mapOf(
                "isApproved" to true,
                "approved" to true
            )
            firestore.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Rejects and removes an unapproved admin registration request. */
    suspend fun rejectAdminUser(uid: String): Result<Unit> {
        return try {
            firestore.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email.trim()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resendVerificationEmail(): Result<Unit> {
        return try {
            auth.currentUser?.sendEmailVerification()?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun isEmailVerified(): Boolean {
        return try {
            auth.currentUser?.reload()?.await()
            auth.currentUser?.isEmailVerified == true
        } catch (e: Exception) {
            false
        }
    }

    /** Fetches the signed-in user's role from Firestore ("Customer" or "Admin"). */
    suspend fun getCurrentUserRole(): String {
        return try {
            val uid = auth.currentUser?.uid ?: return "Customer"
            firestore.collection("users").document(uid).get().await()
                .getString("role") ?: "Customer"
        } catch (e: Exception) {
            "Customer"
        }
    }

    fun logout() = auth.signOut()
}