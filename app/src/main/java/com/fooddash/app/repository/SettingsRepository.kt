package com.fooddash.app.repository

import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await

class SettingsRepository {
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()

    suspend fun getUserProfile(): Map<String, Any?> {
        val uid = auth.currentUser?.uid ?: return emptyMap()
        val doc = firestore.collection("users").document(uid).get().await()
        return doc.data.orEmpty()
    }

    suspend fun updateProfile(fullName: String, phone: String, newPhotoUri: Uri?): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: throw Exception("User not logged in")
            val updates = mutableMapOf<String, Any>(
                "fullName" to fullName,
                "phone" to phone
            )

            // If a new photo is selected, upload it to Firebase Storage first
            if (newPhotoUri != null) {
                try {
                    val ref = storage.reference.child("profile_pictures/$uid.jpg")
                    ref.putFile(newPhotoUri).await()
                    val downloadUrl = ref.downloadUrl.await().toString()
                    updates["profilePhotoUrl"] = downloadUrl
                } catch (storageEx: Exception) {
                    throw Exception("Failed to upload profile picture: ${storageEx.localizedMessage}")
                }
            }

            // Save/Merge updates to Firestore users collection
            firestore.collection("users").document(uid).set(updates, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun changePassword(currentPass: String, newPass: String): Result<Unit> {
        return try {
            val user = auth.currentUser ?: throw Exception("User not logged in")
            val email = user.email ?: throw Exception("No email found")
            val credential = com.google.firebase.auth.EmailAuthProvider.getCredential(email, currentPass)
            user.reauthenticate(credential).await()
            user.updatePassword(newPass).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(password: String?): Result<Unit> {
        return try {
            val user = auth.currentUser ?: throw Exception("User not logged in")
            if (!password.isNullOrBlank()) {
                val email = user.email ?: throw Exception("No email found")
                val credential = com.google.firebase.auth.EmailAuthProvider.getCredential(email, password)
                user.reauthenticate(credential).await()
            }
            firestore.collection("users").document(user.uid).delete().await()
            user.delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncNotificationSetting(field: String, enabled: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        firestore.collection("users").document(uid).set(mapOf(field to enabled), SetOptions.merge()).await()
    }
}