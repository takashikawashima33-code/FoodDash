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

sealed interface LandingFeedState {
    object Loading : LandingFeedState
    data class Success(val items: List<MenuItem>) : LandingFeedState
    object Empty : LandingFeedState
    object Error : LandingFeedState
}

class LandingViewModel(application: Application) : AndroidViewModel(application) {

    private val menuRepository = MenuRepository()
    private val pendingCartRepository = PendingCartRepository(application)

    private val _feedState = MutableStateFlow<LandingFeedState>(LandingFeedState.Loading)
    val feedState: StateFlow<LandingFeedState> = _feedState.asStateFlow()

    init {
        fetchFeed()
    }

    fun fetchFeed() {
        viewModelScope.launch {
            _feedState.value = LandingFeedState.Loading
            try {
                // Fetch items using standard repository function
                val allItems = menuRepository.getLandingFeedItems(limit = 20)

                if (allItems.isNotEmpty()) {
                    _feedState.value = LandingFeedState.Success(allItems)
                } else {
                    _feedState.value = LandingFeedState.Empty
                }
            } catch (e: Exception) {
                _feedState.value = LandingFeedState.Error
            }
        }
    }

    fun setPendingCartIntent(itemId: String) {
        viewModelScope.launch {
            pendingCartRepository.save(itemId, quantity = 1)
        }
    }
}