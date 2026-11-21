package com.fooddash.app.model

data class InventoryItem(
    val id: String = "",
    val name: String = "",          // e.g., "Chicken", "Soy Sauce", "Sugar"
    val stock: Int = 0,             // Current quantity
    val unit: String = "kg"         // e.g., "kg", "L", "pcs"
) {
    val isOut: Boolean get() = stock <= 0
}
