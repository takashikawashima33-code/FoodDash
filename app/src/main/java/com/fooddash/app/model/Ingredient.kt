package com.fooddash.app.model

import com.google.firebase.Timestamp

data class Ingredient(
    val id: String = "",
    val name: String = "",
    val category: String = "",
    val unit: String = "",
    val stockQuantity: Double = 0.0,
    val lowStockThreshold: Double = 0.0,
    val expiryDate: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val lowStock: Boolean
        get() = stockQuantity <= lowStockThreshold && stockQuantity > 0.0

    val outOfStock: Boolean
        get() = stockQuantity <= 0.0

    val expired: Boolean
        get() {
            val expiry = expiryDate ?: return false
            return expiry.seconds * 1000 < System.currentTimeMillis()
        }

    val expiringSoon: Boolean
        get() {
            val expiry = expiryDate ?: return false
            val currentTime = System.currentTimeMillis()
            val expiryTime = expiry.seconds * 1000
            val sevenDaysInMillis = 7 * 24 * 60 * 60 * 1000L
            return expiryTime >= currentTime && expiryTime <= (currentTime + sevenDaysInMillis)
        }
}