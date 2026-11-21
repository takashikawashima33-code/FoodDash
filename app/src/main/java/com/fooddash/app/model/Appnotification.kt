package com.fooddash.app.model

enum class NotificationType { ORDERS, PROMOTIONS, ALERTS }

/** Firestore: /users/{uid}/notifications/{id} */
data class AppNotification(
    val id: String = "",
    val title: String = "",
    val type: NotificationType = NotificationType.ALERTS,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val relatedOrderId: String = ""
)