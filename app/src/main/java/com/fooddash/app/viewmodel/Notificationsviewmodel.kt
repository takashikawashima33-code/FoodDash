package com.fooddash.app.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.AppNotification
import com.fooddash.app.model.NotificationType
import com.fooddash.app.repository.NotificationRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

enum class NotificationTab { ALL, ORDERS, PROMOTIONS, ALERTS }

class NotificationsViewModel(
    private val repository: NotificationRepository = NotificationRepository()
) : ViewModel() {

    var allNotifications by mutableStateOf<List<AppNotification>>(emptyList())
        private set
    var isLoading by mutableStateOf(true)
        private set
    var selectedTab by mutableStateOf(NotificationTab.ALL)

    val filteredNotifications: List<AppNotification>
        get() = when (selectedTab) {
            NotificationTab.ALL -> allNotifications
            NotificationTab.ORDERS -> allNotifications.filter { it.type == NotificationType.ORDERS }
            NotificationTab.PROMOTIONS -> allNotifications.filter { it.type == NotificationType.PROMOTIONS }
            NotificationTab.ALERTS -> allNotifications.filter { it.type == NotificationType.ALERTS }
        }

    init {
        loadRealtime()
    }

    private fun loadRealtime() {
        isLoading = true
        viewModelScope.launch {
            try {
                val user = FirebaseAuth.getInstance().currentUser
                val uid = user?.uid ?: ""
                val userDoc = if (uid.isNotBlank()) {
                    FirebaseFirestore.getInstance().collection("users").document(uid).get().await()
                } else null
                val role = userDoc?.getString("role") ?: "Customer"

                if (role == "Admin") {
                    repository.observeAdminNotifications().collect { list ->
                        allNotifications = list
                        isLoading = false
                    }
                } else {
                    repository.observeUserNotifications(uid).collect { list ->
                        allNotifications = list
                        isLoading = false
                    }
                }
            } catch (e: Exception) {
                isLoading = false
            }
        }
    }
}