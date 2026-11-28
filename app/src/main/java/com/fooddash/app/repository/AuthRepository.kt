package com.fooddash.app.repository

import com.fooddash.app.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    val currentUser get() = auth.currentUser

    suspend fun login(email: String, password: String): Result<Unit> {
        return try {
            val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
            val user = result.user

            // Sync FirebaseAuth displayName from Firestore if it isn't set yet
            if (user != null && user.displayName.isNullOrBlank()) {
                val doc = firestore.collection("users").document(user.uid).get().await()
                val savedName = doc.getString("fullName")
                if (!savedName.isNullOrBlank()) {
                    user.updateProfile(
                        userProfileChangeRequest { displayName = savedName.trim() }
                    ).await()
                }
            }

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
            val cleanName = fullName.trim()
            val cleanEmail = email.trim()

            val result = auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val firebaseUser = result.user ?: throw IllegalStateException("No UID returned")
            val uid = firebaseUser.uid

            // Save registered name to FirebaseAuth profile so currentUser.displayName is always set
            val profileUpdates = userProfileChangeRequest {
                displayName = cleanName
            }
            firebaseUser.updateProfile(profileUpdates).await()

            val isAdmin = role == "Admin"
            val isMainAdminPasscode = passcode == "FOODDASH2026"

            // Main Admins registering with the passcode OR regular Customers are auto-approved.
            // Regular Admins registering without the main passcode will require approval.
            val autoApprove = !isAdmin || isMainAdminPasscode

            val userMap = hashMapOf(
                "uid" to uid,
                "fullName" to cleanName,
                "email" to cleanEmail,
                "role" to role,
                "isApproved" to autoApprove,
                "approved" to autoApprove,
                "createdAt" to System.currentTimeMillis()
            )

            firestore.collection("users").document(uid).set(userMap).await()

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

    suspend fun isEmailVerified(): Boolean {
        val user = auth.currentUser ?: return false
        return try {
            user.reload().await()
            auth.currentUser?.isEmailVerified == true
        } catch (_: Exception) {
            auth.currentUser?.isEmailVerified == true || user.isEmailVerified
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

    /** Fetches the signed-in user's full profile from Firestore. */
    suspend fun getCurrentUserProfile(): UserProfile? {
        return try {
            val uid = auth.currentUser?.uid ?: return null
            firestore.collection("users").document(uid).get().await()
                .toObject(UserProfile::class.java)
        } catch (e: Exception) {
            null
        }
    }

    fun logout() = auth.signOut()
}