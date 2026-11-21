package com.fooddash.app.viewmodel

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.UserProfile
import com.fooddash.app.repository.AuthRepository
import com.fooddash.app.repository.MenuRepository
import com.fooddash.app.repository.PendingCartRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val TAG = "FoodDashAuth"

enum class AuthStatus { IDLE, LOADING, SUCCESS, ERROR }

class AuthViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = AuthRepository()
    private val pendingCartRepository = PendingCartRepository(application)
    private val menuRepository = MenuRepository()

    var status by mutableStateOf(AuthStatus.IDLE)
    var errorMessage by mutableStateOf<String?>(null)
    var infoMessage by mutableStateOf<String?>(null)

    // Observable list of pending admin requests for Main Admin
    val pendingAdminRequests = mutableStateListOf<UserProfile>()

    // Passcode set for 1st Admin authorization
    private val FIRST_ADMIN_PASSCODE = "FOODDASH2026"

    fun login(email: String, password: String, onSuccess: () -> Unit) {
        if (email.isBlank() || password.isBlank()) {
            errorMessage = "Please fill in both email and password."
            return
        }
        status = AuthStatus.LOADING
        viewModelScope.launch {
            try {
                val result = repository.login(email, password)
                result.onSuccess {
                    val uid = repository.currentUser?.uid ?: ""
                    val role = try { repository.getCurrentUserRole() } catch (e: Exception) { "Customer" }
                    val isApproved = try { repository.isUserApproved(uid) } catch (e: Exception) { true }

                    if (role == "Admin" && !isApproved) {
                        status = AuthStatus.ERROR
                        errorMessage = "Your admin account is pending approval from the Main Admin."
                        try { repository.logout() } catch (_: Exception) {}
                        return@launch
                    }

                    status = AuthStatus.SUCCESS
                    errorMessage = null
                    onSuccess()
                }.onFailure {
                    status = AuthStatus.ERROR
                    errorMessage = it.localizedMessage ?: "Login failed. Please try again."
                }
            } catch (e: Exception) {
                status = AuthStatus.ERROR
                errorMessage = e.localizedMessage ?: "Login failed. Please try again."
            }
        }
    }

    fun loginWithRole(email: String, password: String, onSuccess: (isAdmin: Boolean) -> Unit) {
        if (email.isBlank() || password.isBlank()) {
            errorMessage = "Please fill in both email and password."
            return
        }
        status = AuthStatus.LOADING
        viewModelScope.launch {
            try {
                val result = repository.login(email, password)
                result.onSuccess {
                    val uid = repository.currentUser?.uid ?: ""
                    val role = try { repository.getCurrentUserRole() } catch (e: Exception) { "Customer" }
                    val isApproved = try { repository.isUserApproved(uid) } catch (e: Exception) { true }

                    if (role == "Admin" && !isApproved) {
                        status = AuthStatus.ERROR
                        errorMessage = "Your admin account is pending approval from the Main Admin."
                        try { repository.logout() } catch (_: Exception) {}
                        return@launch
                    }

                    status = AuthStatus.SUCCESS
                    errorMessage = null
                    onSuccess(role == "Admin")
                }.onFailure {
                    status = AuthStatus.ERROR
                    errorMessage = it.localizedMessage ?: "Login failed. Please try again."
                }
            } catch (e: Exception) {
                status = AuthStatus.ERROR
                errorMessage = e.localizedMessage ?: "Login failed. Please try again."
            }
        }
    }

    fun register(
        fullName: String,
        email: String,
        password: String,
        role: String,
        adminPasscode: String? = null,
        onSuccess: () -> Unit
    ) {
        if (fullName.isBlank() || email.isBlank() || password.length < 6) {
            errorMessage = "Please complete all fields. Password must be at least 6 characters."
            return
        }

        if (role == "Admin") {
            if (adminPasscode.isNullOrBlank()) {
                errorMessage = "Admin passcode is required to register as Admin."
                return
            }
            if (adminPasscode != FIRST_ADMIN_PASSCODE) {
                errorMessage = "Incorrect Admin passcode."
                return
            }
        }

        status = AuthStatus.LOADING
        viewModelScope.launch {
            try {
                val result = repository.register(fullName, email, password, role)
                result.onSuccess {
                    status = AuthStatus.SUCCESS
                    errorMessage = null
                    if (role == "Admin") {
                        infoMessage = "Admin registration submitted! Waiting for Main Admin approval."
                    }
                    onSuccess()
                }.onFailure {
                    status = AuthStatus.ERROR
                    errorMessage = it.localizedMessage ?: "Registration failed."
                }
            } catch (e: Exception) {
                status = AuthStatus.ERROR
                errorMessage = e.localizedMessage ?: "Registration failed."
            }
        }
    }

    suspend fun handlePostAuthRouting(onRouted: (destination: String, message: String?) -> Unit = { _, _ -> }) {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        try {
            val role = try { repository.getCurrentUserRole() } catch (e: Exception) { "Customer" }

            if (role == "Admin") {
                try { pendingCartRepository.clear() } catch (_: Exception) {}
                onRouted(com.fooddash.app.navigation.Routes.ADMIN_DASHBOARD, null)
                return
            }

            // Student Flow: Check Pending Cart Intent
            val pendingIntent = try { pendingCartRepository.pendingIntent.firstOrNull() } catch (e: Exception) { null }
            if (pendingIntent == null) {
                onRouted(com.fooddash.app.navigation.Routes.HOME, null)
                return
            }

            // Verify item availability
            val liveItem = try { menuRepository.getLandingItemById(pendingIntent.itemId) } catch (e: Exception) { null }
            if (liveItem == null) {
                try { pendingCartRepository.clear() } catch (_: Exception) {}
                onRouted(com.fooddash.app.navigation.Routes.HOME, "That item is no longer available.")
                return
            }

            // Add to user-specific cart collection in Firestore
            val cartRef = FirebaseFirestore.getInstance()
                .collection("users")
                .document(user.uid)
                .collection("cart")
                .document(liveItem.id)

            val cartDoc = cartRef.get().await()
            if (cartDoc.exists()) {
                val currentQty = cartDoc.getLong("quantity") ?: 1
                cartRef.update("quantity", currentQty + pendingIntent.quantity).await()
            } else {
                val cartItemMap = mapOf(
                    "itemId" to liveItem.id,
                    "name" to liveItem.name,
                    "price" to liveItem.price,
                    "imageUrl" to liveItem.imageUrl,
                    "quantity" to pendingIntent.quantity
                )
                cartRef.set(cartItemMap).await()
            }

            try { pendingCartRepository.clear() } catch (_: Exception) {}
            onRouted(com.fooddash.app.navigation.Routes.CART, null)

        } catch (e: Exception) {
            Log.e(TAG, "Post-auth routing error: ${e.message}", e)
            onRouted(com.fooddash.app.navigation.Routes.HOME, null)
        }
    }

    fun sendPasswordReset(email: String, onSuccess: () -> Unit) {
        if (email.isBlank()) {
            errorMessage = "Please enter your email."
            return
        }
        status = AuthStatus.LOADING
        viewModelScope.launch {
            try {
                val result = repository.sendPasswordResetEmail(email)
                result.onSuccess {
                    status = AuthStatus.SUCCESS
                    infoMessage = "Reset link sent! Check your inbox."
                    onSuccess()
                }.onFailure {
                    status = AuthStatus.ERROR
                    errorMessage = it.localizedMessage ?: "Couldn't send reset link."
                }
            } catch (e: Exception) {
                status = AuthStatus.ERROR
                errorMessage = e.localizedMessage ?: "Couldn't send reset link."
            }
        }
    }

    fun resendVerification() {
        viewModelScope.launch {
            try {
                repository.resendVerificationEmail()
                infoMessage = "Verification email resent."
            } catch (_: Exception) {}
        }
    }

    fun checkEmailVerified(onVerified: (isAdmin: Boolean) -> Unit, onNotYet: () -> Unit) {
        status = AuthStatus.LOADING
        viewModelScope.launch {
            try {
                val verified = repository.isEmailVerified()
                val uid = repository.currentUser?.uid ?: ""
                val role = try { repository.getCurrentUserRole() } catch (e: Exception) { "Customer" }
                val isApproved = try { repository.isUserApproved(uid) } catch (e: Exception) { true }

                status = AuthStatus.IDLE

                if (verified || (role == "Admin" && isApproved)) {
                    onVerified(role == "Admin")
                } else {
                    onNotYet()
                }
            } catch (e: Exception) {
                status = AuthStatus.IDLE
                onNotYet()
            }
        }
    }

    fun currentDisplayName(): String {
        val user = repository.currentUser
        return user?.email?.substringBefore("@") ?: "Customer"
    }

    fun fetchPendingRequests() {
        viewModelScope.launch {
            try {
                val requests = repository.getPendingAdminRequests()
                pendingAdminRequests.clear()
                pendingAdminRequests.addAll(requests)
            } catch (_: Exception) {}
        }
    }

    fun approveUser(uid: String) {
        viewModelScope.launch {
            try {
                repository.approveAdminUser(uid).onSuccess {
                    fetchPendingRequests()
                }
            } catch (_: Exception) {}
        }
    }

    fun rejectUser(uid: String) {
        viewModelScope.launch {
            try {
                repository.rejectAdminUser(uid).onSuccess {
                    fetchPendingRequests()
                }
            } catch (_: Exception) {}
        }
    }

    fun clearMessages() {
        errorMessage = null
        infoMessage = null
    }

    fun clearState() {
        status = AuthStatus.IDLE
        errorMessage = null
        infoMessage = null
        pendingAdminRequests.clear()
    }

    fun logout() {
        try {
            repository.logout()
        } catch (_: Exception) {}
        clearState()
    }
}