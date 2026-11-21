package com.fooddash.app.model

data class CartItem(
    val menuItem: MenuItem,
    val quantity: Int = 1,
    val specialRequest: String = ""
) {
    val lineTotal: Double get() = menuItem.price * quantity
}