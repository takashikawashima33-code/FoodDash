package com.fooddash.app.model

import com.google.firebase.Timestamp

data class InventoryLog(
    val id: String = "",
    val ingredientId: String = "",
    val ingredientName: String = "",
    val type: String = "",        // "restock" | "usage" | "adjustment" | "edit"
    val changeAmount: Double = 0.0,
    val quantityBefore: Double = 0.0,
    val quantityAfter: Double = 0.0,
    val reason: String = "",
    val performedBy: String = "",
    val timestamp: Timestamp? = null
)