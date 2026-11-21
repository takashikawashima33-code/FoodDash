package com.fooddash.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.MenuItem
import com.fooddash.app.repository.MenuRepository
import com.fooddash.app.repository.PendingCartRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LandingItemDetailViewModel(application: Application) : AndroidViewModel(application) {

    private val menuRepository = MenuRepository()
    private val pendingCartRepository = PendingCartRepository(application)

    private val _itemState = MutableStateFlow<MenuItem?>(null)
    val itemState: StateFlow<MenuItem?> = _itemState.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun loadItem(itemId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            val item = menuRepository.getLandingItemById(itemId)
            _itemState.value = item
            _isLoading.value = false
        }
    }

    fun savePendingIntentAndProceed(itemId: String) {
        viewModelScope.launch {
            pendingCartRepository.save(itemId, quantity = 1)
        }
    }
}