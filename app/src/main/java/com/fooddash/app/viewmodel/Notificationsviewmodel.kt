package com.fooddash.app.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.AppNotification
import com.fooddash.app.model.NotificationType
import com.fooddash.app.repository.NotificationRepository
import kotlinx.coroutines.launch

enum class NotificationTab { ALL, ORDERS, PROMOTIONS, ALERTS }

class NotificationsViewModel(
    private val repository: NotificationRepository = NotificationRepository()
) : ViewModel() {

    var allNotifications by mutableStateOf<List<AppNotification>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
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
        load()
    }

    fun load() {
        isLoading = true
        viewModelScope.launch {
            allNotifications = repository.getNotifications().getOrDefault(emptyList())
            isLoading = false
        }
    }
}