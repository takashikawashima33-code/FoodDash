package com.fooddash.app.model

enum class SenderRole {
    USER,
    BOT
}

data class ChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val role: SenderRole = SenderRole.USER,
    val text: String = "",
    val timestamp: Long = System.currentTimeMillis()
) {
    // Convenience helper so both `message.isFromUser` and `message.role == SenderRole.USER` work seamlessly
    val isFromUser: Boolean
        get() = role == SenderRole.USER
}