package com.fooddash.app.model

data class CartItem(
    val menuItem: MenuItem,
    val quantity: Int = 1,
    val specialRequest: String = "",
    val addOnLabel: String = "",
    val addOnPrice: Double = 0.0
) {
    val unitPrice: Double get() = menuItem.price + addOnPrice
    val lineTotal: Double get() = unitPrice * quantity
}