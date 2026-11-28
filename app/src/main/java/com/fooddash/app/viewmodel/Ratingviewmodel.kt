package com.fooddash.app.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.Rating
import com.fooddash.app.repository.RatingRepository
import kotlinx.coroutines.launch

class RatingViewModel(
    private val repository: RatingRepository = RatingRepository()
) : ViewModel() {

    var foodRating by mutableStateOf(0)
    var vendorRating by mutableStateOf(0)
    var comment by mutableStateOf("")
    var isSubmitting by mutableStateOf(false)
        private set
    var submitted by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)

    fun submit(orderId: String, itemName: String) {
        if (isSubmitting || submitted) return

        if (foodRating == 0 || vendorRating == 0) {
            errorMessage = "Please rate both the food and the vendor."
            return
        }

        errorMessage = null
        isSubmitting = true

        viewModelScope.launch {
            val result = repository.submitRating(
                Rating(
                    orderId = orderId,
                    itemName = itemName,
                    foodRating = foodRating,
                    vendorRating = vendorRating,
                    comment = comment.trim()
                )
            )
            isSubmitting = false
            result.onSuccess {
                submitted = true
                errorMessage = null
            }.onFailure {
                errorMessage = it.localizedMessage ?: "Couldn't submit feedback. Please try again."
            }
        }
    }

    fun resetState() {
        foodRating = 0
        vendorRating = 0
        comment = ""
        isSubmitting = false
        submitted = false
        errorMessage = null
    }
}