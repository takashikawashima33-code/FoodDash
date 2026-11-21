package com.fooddash.app.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.repository.*
import kotlinx.coroutines.launch
import java.util.Calendar

class UsersViewModel : ViewModel() {
    private val repository = UsersRepository()

    var users by mutableStateOf<List<UserModel>>(emptyList())
        private set

    var totalUsersCount by mutableStateOf(0)
        private set

    var customersCount by mutableStateOf(0)
        private set

    var adminsCount by mutableStateOf(0)
        private set

    var newUsersCount by mutableStateOf(0)
        private set

    var isLoading by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    fun loadUsers(period: String = "This Week") {
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            try {
                val fetched = repository.fetchAllUsers()
                users = fetched
                totalUsersCount = fetched.size
                customersCount = fetched.count { it.role.equals("customer", true) }
                adminsCount = fetched.count { it.role.equals("admin", true) }

                // Calculate new users for period client-side
                val cal = Calendar.getInstance()
                when (period) {
                    "Today" -> cal.add(Calendar.DAY_OF_YEAR, -1)
                    "This Week" -> cal.add(Calendar.WEEK_OF_YEAR, -1)
                    "This Month" -> cal.add(Calendar.MONTH, -1)
                    else -> cal.add(Calendar.YEAR, -10) // All time
                }
                val threshold = cal.time
                newUsersCount = fetched.count { it.createdAt.toDate().after(threshold) }

            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Failed to load users"
            } finally {
                isLoading = false
            }
        }
    }
}