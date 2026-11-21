package com.fooddash.app.model

/** Firestore: /suggestions/{id} */
data class Suggestion(
    val id: String = "",
    val userId: String = "",
    val text: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)