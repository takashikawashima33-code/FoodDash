package com.fooddash.app.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.MenuItem
import com.fooddash.app.repository.AdminRepository
import com.fooddash.app.repository.MenuRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MenuAvailabilityViewModel(
    private val adminRepo: AdminRepository = AdminRepository(),
    private val menuRepo: MenuRepository = MenuRepository()
) : ViewModel() {

    var items by mutableStateOf<List<MenuItem>>(emptyList())
        private set
    var isLoading by mutableStateOf(true)
        private set
    var errorMessage by mutableStateOf<String?>(null)

    val groupedByCategory: Map<String, List<MenuItem>>
        get() = items.groupBy { it.category.ifBlank { "Other" } }

    val availableCount: Int get() = items.count { it.available }

    private var observeJob: Job? = null
    private val auth = FirebaseAuth.getInstance()

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        if (firebaseAuth.currentUser != null) {
            observeMenu()
        }
    }

    init {
        auth.addAuthStateListener(authStateListener)
    }

    private fun observeMenu() {
        isLoading = true
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            menuRepo.observeAllItems().collect { fetched ->
                items = fetched
                isLoading = false
            }
        }
    }

    fun load() {
        observeMenu()
    }

    fun toggleAvailability(item: MenuItem) {
        val newValue = !item.available
        items = items.map { if (it.id == item.id) it.copy(available = newValue) else it }
        viewModelScope.launch {
            adminRepo.updateAvailability(item.id, newValue).onFailure {
                items = items.map { if (it.id == item.id) it.copy(available = !newValue) else it }
                errorMessage = "Couldn't update ${item.name}. Check your connection."
            }
        }
    }

    fun markAllAvailable() = setAllTo(true)
    fun markAllUnavailable() = setAllTo(false)

    private fun setAllTo(value: Boolean) {
        val previousItems = items
        val itemIds = items.map { it.id }

        items = items.map { it.copy(available = value) }

        viewModelScope.launch {
            adminRepo.updateAllAvailability(itemIds, value).onFailure {
                items = previousItems
                errorMessage = "Failed to update items. Check your connection."
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        auth.removeAuthStateListener(authStateListener)
    }
}