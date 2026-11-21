package com.fooddash.app.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.repository.SuggestionRepository
import kotlinx.coroutines.launch

class SuggestionViewModel(
    private val repository: SuggestionRepository = SuggestionRepository()
) : ViewModel() {

    var text by mutableStateOf("")
    var isSubmitting by mutableStateOf(false)
        private set
    var submitted by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)

    val charLimit = 300

    fun submit() {
        if (text.isBlank()) {
            errorMessage = "Please write a suggestion before submitting."
            return
        }
        isSubmitting = true
        viewModelScope.launch {
            val result = repository.submitSuggestion(text.trim())
            isSubmitting = false
            result.onSuccess {
                submitted = true
                errorMessage = null
                text = ""
            }.onFailure {
                errorMessage = it.localizedMessage ?: "Couldn't submit suggestion. Please try again."
            }
        }
    }
}