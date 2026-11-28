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
import com.google.firebase.functions.FirebaseFunctions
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
    private val functions = FirebaseFunctions.getInstance()

    var status by mutableStateOf(AuthStatus.IDLE)
    var errorMessage by mutableStateOf<String?>(null)
    var infoMessage by mutableStateOf<String?>(null)

    var needsEmailVerification by mutableStateOf(false)
    var pendingVerificationEmail by mutableStateOf<String?>(null)

    // Always holds the signed-in user's registered full name
    var currentUserName by mutableStateOf(repository.currentUser?.displayName.orEmpty())
        private set

    // Observable list of pending admin requests for Main Admin
    val pendingAdminRequests = mutableStateListOf<UserProfile>()

    // Passcode set for 1st Admin authorization
    private val FIRST_ADMIN_PASSCODE = "FOODDASH2026"

    init {
        refreshCurrentUserName()
    }

    private suspend fun isCurrentUserEmailVerified(): Boolean {
        val user = FirebaseAuth.getInstance().currentUser ?: return false
        return try {
            user.reload().await()
            FirebaseAuth.getInstance().currentUser?.isEmailVerified == true
        } catch (_: Exception) {
            user.isEmailVerified
        }
    }

    fun refreshCurrentUserName() {
        val user = repository.currentUser
        if (user == null) {
            currentUserName = ""
            return
        }

        if (!user.displayName.isNullOrBlank() && user.displayName != "Customer" && user.displayName != "User") {
            currentUserName = user.displayName!!.trim()
        }

        viewModelScope.launch {
            try {
                val profile = repository.getCurrentUserProfile()
                val firestoreName = profile?.fullName?.trim()
                if (!firestoreName.isNullOrBlank() && firestoreName != "Customer" && firestoreName != "User") {
                    currentUserName = firestoreName
                }
            } catch (_: Exception) { }
        }
    }

    private suspend fun triggerCustomVerificationEmail(displayName: String) {
        val payload = hashMapOf(
            "displayName" to displayName.trim().ifBlank { "Foodie" }
        )
        functions
            .getHttpsCallable("sendCustomVerificationEmail")
            .call(payload)
            .await()
    }

    fun login(
        email: String,
        password: String,
        onNeedsEmailVerification: (() -> Unit)? = null,
        onSuccess: () -> Unit
    ) {
        if (email.isBlank() || password.isBlank()) {
            errorMessage = "Please fill in both email and password."
            return
        }
        status = AuthStatus.LOADING
        viewModelScope.launch {
            try {
                val result = repository.login(email, password)
                result.onSuccess {
                    refreshCurrentUserName()
                    val uid = repository.currentUser?.uid ?: ""
                    val role = try { repository.getCurrentUserRole() } catch (e: Exception) { "Customer" }
                    val isApproved = try { repository.isUserApproved(uid) } catch (e: Exception) { true }

                    if (role == "Admin" && !isApproved) {
                        status = AuthStatus.ERROR
                        errorMessage = "Your admin account is pending approval from the Main Admin."
                        try { repository.logout() } catch (_: Exception) {}
                        return@launch
                    }

                    if (role != "Admin") {
                        val verified = isCurrentUserEmailVerified()
                        if (!verified) {
                            needsEmailVerification = true
                            pendingVerificationEmail = email.trim()
                            status = AuthStatus.ERROR
                            errorMessage = "Please verify your email (${email.trim()}) first. Check your inbox or spam folder."
                            onNeedsEmailVerification?.invoke()
                            return@launch
                        }
                    }

                    needsEmailVerification = false
                    pendingVerificationEmail = null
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

    fun loginWithRole(
        email: String,
        password: String,
        onNeedsEmailVerification: (() -> Unit)? = null,
        onSuccess: (isAdmin: Boolean) -> Unit
    ) {
        if (email.isBlank() || password.isBlank()) {
            errorMessage = "Please fill in both email and password."
            return
        }
        status = AuthStatus.LOADING
        viewModelScope.launch {
            try {
                val result = repository.login(email, password)
                result.onSuccess {
                    refreshCurrentUserName()
                    val uid = repository.currentUser?.uid ?: ""
                    val role = try { repository.getCurrentUserRole() } catch (e: Exception) { "Customer" }
                    val isApproved = try { repository.isUserApproved(uid) } catch (e: Exception) { true }

                    if (role == "Admin" && !isApproved) {
                        status = AuthStatus.ERROR
                        errorMessage = "Your admin account is pending approval from the Main Admin."
                        try { repository.logout() } catch (_: Exception) {}
                        return@launch
                    }

                    if (role != "Admin") {
                        val verified = isCurrentUserEmailVerified()
                        if (!verified) {
                            needsEmailVerification = true
                            pendingVerificationEmail = email.trim()
                            status = AuthStatus.ERROR
                            errorMessage = "Please verify your email (${email.trim()}) first. Check your inbox or spam folder."
                            onNeedsEmailVerification?.invoke()
                            return@launch
                        }
                    }

                    needsEmailVerification = false
                    pendingVerificationEmail = null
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
        val cleanName = fullName.trim()
        if (cleanName.isBlank() || email.isBlank() || password.length < 6) {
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
                val result = repository.register(
                    fullName = cleanName,
                    email = email.trim(),
                    password = password,
                    role = role,
                    passcode = adminPasscode
                )
                result.onSuccess {
                    currentUserName = cleanName
                    status = AuthStatus.SUCCESS
                    errorMessage = null
                    if (role == "Admin") {
                        needsEmailVerification = false
                        pendingVerificationEmail = null
                        infoMessage = "Admin registration submitted! Waiting for Main Admin approval."
                    } else {
                        needsEmailVerification = true
                        pendingVerificationEmail = email.trim()
                        try {
                            triggerCustomVerificationEmail(cleanName)
                            infoMessage = "Verification link sent to ${email.trim()}. Please check your inbox or spam folder."
                        } catch (mailError: Exception) {
                            Log.e(TAG, "Failed to send custom verification email: ${mailError.message}", mailError)
                            infoMessage = "Account created for ${email.trim()}, but sending the email took longer than expected. Tap Resend if needed."
                        }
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
                val displayName = currentDisplayName()
                triggerCustomVerificationEmail(displayName)
                errorMessage = null
                infoMessage = "Verification email resent to ${pendingVerificationEmail ?: repository.currentUser?.email ?: "your inbox"}."
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Could not resend verification email."
            }
        }
    }

    fun checkEmailVerified(onVerified: (isAdmin: Boolean) -> Unit, onNotYet: () -> Unit) {
        status = AuthStatus.LOADING
        viewModelScope.launch {
            try {
                val verified = isCurrentUserEmailVerified()
                val uid = repository.currentUser?.uid ?: ""
                val role = try { repository.getCurrentUserRole() } catch (e: Exception) { "Customer" }
                val isApproved = try { repository.isUserApproved(uid) } catch (e: Exception) { true }

                status = AuthStatus.IDLE

                if (verified || (role == "Admin" && isApproved)) {
                    needsEmailVerification = false
                    pendingVerificationEmail = null
                    errorMessage = null
                    refreshCurrentUserName()
                    onVerified(role == "Admin")
                } else {
                    errorMessage = "Email not verified yet. Tap the link in your email first, then try again."
                    onNotYet()
                }
            } catch (e: Exception) {
                status = AuthStatus.IDLE
                onNotYet()
            }
        }
    }

    fun currentDisplayName(): String {
        if (currentUserName.isNotBlank() && currentUserName != "Customer" && currentUserName != "User") return currentUserName
        val user = repository.currentUser
        val name = user?.displayName?.trim()
        if (!name.isNullOrBlank() && name != "Customer" && name != "User") return name
        val emailPrefix = user?.email?.substringBefore("@")
        if (!emailPrefix.isNullOrBlank() && emailPrefix != "Customer" && emailPrefix != "User") return emailPrefix
        return "Student"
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
        needsEmailVerification = false
        pendingVerificationEmail = null
        currentUserName = ""
        pendingAdminRequests.clear()
    }

    /**
     * Call this from the nav graph logout handler.
     * [cartViewModel] is passed in so we avoid a circular ViewModel dependency.
     *
     * Order matters:
     *   1. clearOnLogout() wipes the cart from prefs BEFORE signOut() fires,
     *      so the authStateListener in CartViewModel sees uid=null with an
     *      already-clean prefs — no stale items survive.
     *   2. repository.logout() calls FirebaseAuth.signOut().
     *   3. clearState() resets auth UI state.
     */
    fun logout(cartViewModel: CartViewModel? = null) {
        cartViewModel?.clearOnLogout()
        viewModelScope.launch {
            try { pendingCartRepository.clear() } catch (_: Exception) {}
        }
        try {
            repository.logout()
        } catch (_: Exception) {}
        clearState()
    }
}