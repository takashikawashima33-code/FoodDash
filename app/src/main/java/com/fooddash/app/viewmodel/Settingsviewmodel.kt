package com.fooddash.app.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.repository.SettingsRepository
import com.fooddash.app.util.SettingsDataStore
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SettingsRepository()
    private val dataStore = SettingsDataStore(application)
    private val themePrefs = application.getSharedPreferences("fooddash_theme_prefs", Context.MODE_PRIVATE)

    var isLoading by mutableStateOf(false)
    var errorMessage by mutableStateOf<String?>(null)
    var successMessage by mutableStateOf<String?>(null)

    var fullName by mutableStateOf("")
    var phone by mutableStateOf("")
    var profilePhotoUrl by mutableStateOf<String?>(null)

    var selectedTheme by mutableStateOf("System Default")
        private set
    var darkModeEnabled by mutableStateOf(false)
        private set

    var notificationsEnabled by mutableStateOf(true)
    var orderRemindersEnabled by mutableStateOf(true)
    var soundVibrationEnabled by mutableStateOf(true)

    var isChangingPassword by mutableStateOf(false)
    var passwordMessage by mutableStateOf<String?>(null)

    init {
        loadUserProfile()
        loadPreferences()
    }

    private fun loadPreferences() {
        val savedTheme = themePrefs.getString("theme_preference", "System Default") ?: "System Default"
        selectedTheme = savedTheme

        val mode = when (savedTheme) {
            "Light" -> AppCompatDelegate.MODE_NIGHT_NO
            "Dark" -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        darkModeEnabled = (mode == AppCompatDelegate.MODE_NIGHT_YES)
        AppCompatDelegate.setDefaultNightMode(mode)

        viewModelScope.launch {
            notificationsEnabled = dataStore.notifMenuFlow.first()
            orderRemindersEnabled = dataStore.notifOrderFlow.first()
            soundVibrationEnabled = dataStore.notifSoundFlow.first()
        }
    }

    fun setTheme(theme: String) {
        selectedTheme = theme
        themePrefs.edit().putString("theme_preference", theme).apply()

        val mode = when (theme) {
            "Light" -> AppCompatDelegate.MODE_NIGHT_NO
            "Dark" -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        darkModeEnabled = (mode == AppCompatDelegate.MODE_NIGHT_YES)
        AppCompatDelegate.setDefaultNightMode(mode)

        viewModelScope.launch {
            dataStore.saveDarkMode(mode)
        }
    }

    fun setDarkMode(mode: Int) {
        val theme = when (mode) {
            AppCompatDelegate.MODE_NIGHT_NO -> "Light"
            AppCompatDelegate.MODE_NIGHT_YES -> "Dark"
            else -> "System Default"
        }
        setTheme(theme)
    }

    fun toggleDarkMode() {
        val nextTheme = if (selectedTheme == "Dark") "Light" else "Dark"
        setTheme(nextTheme)
    }

    fun clearProfileState() {
        fullName = ""
        phone = ""
        profilePhotoUrl = null
        errorMessage = null
        successMessage = null
    }

    fun loadUserProfile() {
        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser == null) {
            clearProfileState()
            return
        }

        // Seed immediately from FirebaseAuth displayName while Firestore loads
        if (!currentUser.displayName.isNullOrBlank()) {
            fullName = currentUser.displayName!!.trim()
        }

        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            try {
                val data = repository.getUserProfile()
                val firestoreName = (data["fullName"] as? String)?.trim()
                fullName = if (!firestoreName.isNullOrBlank()) {
                    firestoreName
                } else {
                    FirebaseAuth.getInstance().currentUser?.displayName?.trim().orEmpty()
                }
                phone = (data["phone"] as? String).orEmpty()
                profilePhotoUrl = (data["profilePhotoUrl"] as? String)
                    ?: FirebaseAuth.getInstance().currentUser?.photoUrl?.toString()
            } catch (e: Exception) {
                val user = FirebaseAuth.getInstance().currentUser
                fullName = user?.displayName?.trim().orEmpty()
                profilePhotoUrl = user?.photoUrl?.toString()
                if (!e.localizedMessage.orEmpty().contains("Object does not exist")) {
                    errorMessage = e.localizedMessage
                }
            } finally {
                isLoading = false
            }
        }
    }

    fun updateProfile(newUri: Uri?, onSuccess: () -> Unit) {
        val cleanName = fullName.trim()
        fullName = cleanName

        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            successMessage = null
            try {
                val user = FirebaseAuth.getInstance().currentUser
                if (user != null) {
                    val profileUpdates = UserProfileChangeRequest.Builder()
                        .setDisplayName(cleanName)
                        .apply {
                            if (newUri != null) {
                                setPhotoUri(newUri)
                            }
                        }
                        .build()
                    user.updateProfile(profileUpdates).await()
                }

                val result = repository.updateProfile(cleanName, phone.trim(), newUri)
                isLoading = false
                result.onSuccess {
                    successMessage = "Profile updated successfully!"
                    onSuccess()
                }.onFailure {
                    errorMessage = it.localizedMessage ?: "Failed to update profile."
                }
            } catch (e: Exception) {
                isLoading = false
                errorMessage = e.localizedMessage ?: "Failed to update profile."
            }
        }
    }

    fun changePassword(currentPass: String, newPass: String, confirmPass: String, onSuccess: () -> Unit) {
        if (currentPass.isBlank() || newPass.isBlank() || confirmPass.isBlank()) {
            errorMessage = "Please fill in all fields."
            return
        }
        if (newPass.length < 6) {
            errorMessage = "Password must be at least 6 characters."
            return
        }
        if (newPass != confirmPass) {
            errorMessage = "New passwords do not match."
            return
        }

        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            successMessage = null
            val result = repository.changePassword(currentPass, newPass)
            isLoading = false
            result.onSuccess {
                successMessage = "Password updated successfully!"
                onSuccess()
            }.onFailure {
                errorMessage = it.localizedMessage ?: "Failed to update password. Check current password."
            }
        }
    }

    fun sendPasswordReset() {
        viewModelScope.launch {
            isChangingPassword = true
            passwordMessage = null
            try {
                val email = FirebaseAuth.getInstance().currentUser?.email
                if (email != null) {
                    FirebaseAuth.getInstance().sendPasswordResetEmail(email).await()
                    passwordMessage = "Password reset email sent!"
                } else {
                    passwordMessage = "No email found for current user."
                }
            } catch (e: Exception) {
                passwordMessage = e.localizedMessage ?: "Failed to send reset email."
            } finally {
                isChangingPassword = false
            }
        }
    }

    fun toggleNotifications() {
        notificationsEnabled = !notificationsEnabled
        viewModelScope.launch {
            dataStore.saveNotifMenu(notificationsEnabled)
            repository.syncNotificationSetting("menuUpdates", notificationsEnabled)
        }
    }

    fun toggleOrderReminders() {
        orderRemindersEnabled = !orderRemindersEnabled
        viewModelScope.launch {
            dataStore.saveNotifOrder(orderRemindersEnabled)
            repository.syncNotificationSetting("orderUpdates", orderRemindersEnabled)
        }
    }

    fun toggleSoundVibration() {
        soundVibrationEnabled = !soundVibrationEnabled
        viewModelScope.launch {
            dataStore.saveNotifSound(soundVibrationEnabled)
            repository.syncNotificationSetting("soundVibration", soundVibrationEnabled)
        }
    }

    fun deleteAccount(password: String?, onSuccess: () -> Unit) {
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            val result = repository.deleteAccount(password)
            isLoading = false
            result.onSuccess {
                onSuccess()
            }.onFailure {
                errorMessage = it.localizedMessage ?: "Failed to delete account. Please re-login and try again."
            }
        }
    }
}