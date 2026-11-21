package com.fooddash.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.ChatMessage
import com.fooddash.app.model.SenderRole
import com.fooddash.app.repository.ChatbotRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// Represents a past session shown in the history list
data class ChatSession(
    val sessionId: String,
    val preview: String,       // last message text truncated
    val timestamp: Long,       // last message time
    val messageCount: Int
)

class ChatbotViewModel : ViewModel() {
    private val repository = ChatbotRepository()

    // ── Active chat ──────────────────────────────────────────────────────────
    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _suggestionChips = MutableStateFlow(
        listOf("Where's my order?", "How do I place an order?", "May gout ako, ano pwede kainin?")
    )
    val suggestionChips: StateFlow<List<String>> = _suggestionChips.asStateFlow()

    // ── Session history ──────────────────────────────────────────────────────
    private val _sessions = MutableStateFlow<List<ChatSession>>(emptyList())
    val sessions: StateFlow<List<ChatSession>> = _sessions.asStateFlow()

    private val _showHistory = MutableStateFlow(false)
    val showHistory: StateFlow<Boolean> = _showHistory.asStateFlow()

    private val _isLoadingSessions = MutableStateFlow(false)
    val isLoadingSessions: StateFlow<Boolean> = _isLoadingSessions.asStateFlow()

    // Current session ID — restored from Firestore on init
    private var currentSessionId = "default_session"
    private var lastFailedMessage: String? = null

    init {
        // FIX: restore the last active session so "New Chat" persists across app restarts
        viewModelScope.launch {
            val lastSessionId = repository.loadActiveSessionId()
            loadChatHistory(lastSessionId)
        }
    }

    // ── Active chat methods ──────────────────────────────────────────────────

    private fun loadChatHistory(sessionId: String = "default_session") {
        currentSessionId = sessionId
        viewModelScope.launch {
            _isLoading.value = true

            // FIX: persist the active session ID so it survives app restart
            repository.saveActiveSessionId(sessionId)

            val history = repository.loadHistory(sessionId)
            if (history.isEmpty()) {
                val welcomeMessage = ChatMessage(
                    role = SenderRole.BOT,
                    text = "Hi! ^_^ How can I help you today?\n\nYou can ask me about:\n• Order Status\n• Menu & Nutrition\n• Order Tracking\n• Payment Methods"
                )
                _messages.value = listOf(welcomeMessage)
                repository.saveMessage(welcomeMessage, sessionId)
            } else {
                _messages.value = history
            }
            _isLoading.value = false
        }
    }

    fun sendMessage(text: String) {
        if (text.isBlank()) return
        lastFailedMessage = text
        _error.value = null

        val userMessage = ChatMessage(role = SenderRole.USER, text = text)
        _messages.value = _messages.value + userMessage

        viewModelScope.launch {
            repository.saveMessage(userMessage, currentSessionId)
            _isLoading.value = true
            try {
                val botReplyText = repository.sendMessage(_messages.value, text)
                val botMessage = ChatMessage(role = SenderRole.BOT, text = botReplyText)
                _messages.value = _messages.value + botMessage
                repository.saveMessage(botMessage, currentSessionId)
                updateSuggestions(text)
                lastFailedMessage = null
            } catch (e: Exception) {
                _error.value = e.localizedMessage
                    ?: "Failed to connect to FoodDash AI. Please check your connection."
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun retryLastMessage() {
        lastFailedMessage?.let { sendMessage(it) }
    }

    fun clearChat() {
        viewModelScope.launch {
            repository.clearHistory(currentSessionId)
            val welcomeMessage = ChatMessage(
                role = SenderRole.BOT,
                text = "Chat cleared! How else can I assist you with FoodDash today?"
            )
            _messages.value = listOf(welcomeMessage)
            repository.saveMessage(welcomeMessage, currentSessionId)
            _error.value = null
            _suggestionChips.value = listOf(
                "Where's my order?",
                "How do I place an order?",
                "May gout ako, ano pwede kainin?"
            )
        }
    }

    // ── Session history methods ──────────────────────────────────────────────

    fun openHistory() {
        _showHistory.value = true
        loadSessions()
    }

    fun closeHistory() {
        _showHistory.value = false
    }

    fun openSession(sessionId: String) {
        _showHistory.value = false
        loadChatHistory(sessionId)
    }

    fun startNewChat() {
        val newSessionId = "session_${System.currentTimeMillis()}"
        _showHistory.value = false
        currentSessionId = newSessionId
        _messages.value = emptyList()
        // FIX: loadChatHistory now saves the new session ID to Firestore,
        // so it persists across app restarts instead of reverting to default_session
        loadChatHistory(newSessionId)
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.clearHistory(sessionId)
            // If we deleted the current session, start a new one
            if (sessionId == currentSessionId) {
                startNewChat()
            }
            loadSessions()
        }
    }

    private fun loadSessions() {
        viewModelScope.launch {
            _isLoadingSessions.value = true
            val sessionList = repository.loadAllSessions()
            _sessions.value = sessionList
            _isLoadingSessions.value = false
        }
    }

    private fun updateSuggestions(userText: String) {
        val lower = userText.lowercase()
        _suggestionChips.value = when {
            lower.contains("order") || lower.contains("track") ->
                listOf("How do I pay?", "View Menu", "Contact Support")
            lower.contains("gout") || lower.contains("nutrients") || lower.contains("food") ->
                listOf("What are the best seller meals?", "Are drinks available?", "How do I place an order?")
            else ->
                listOf("Where's my order?", "How do I place an order?", "Ano ang nutrients ng Sinigang?")
        }
    }
}

// Helper to format timestamps in session list
fun formatSessionTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    return when {
        diff < 60_000 -> "Just now"
        diff < 3_600_000 -> "${diff / 60_000}m ago"
        diff < 86_400_000 -> "${diff / 3_600_000}h ago"
        diff < 604_800_000 -> "${diff / 86_400_000}d ago"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestamp))
    }
}