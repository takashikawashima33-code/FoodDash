package com.fooddash.app.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.fooddash.app.model.CartItem
import com.fooddash.app.model.MenuItem
import com.fooddash.app.repository.CartPreferences
import com.google.firebase.auth.FirebaseAuth

class CartViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = CartPreferences(application)
    private val auth = FirebaseAuth.getInstance()

    // Retrieve active user ID dynamically
    private val currentUserId: String
        get() = auth.currentUser?.uid ?: "guest_user"

    val items = mutableStateListOf<CartItem>()

    init {
        loadUserCart()
    }

    val subtotal: Double get() = items.sumOf { it.lineTotal }

    /** Pickup only — no delivery fee, so total is just the subtotal. */
    val total: Double get() = subtotal

    val itemCount: Int get() = items.sumOf { it.quantity }

    var pendingQuantity by mutableStateOf(1)
    var pendingSpecialRequest by mutableStateOf("")

    /**
     * Call this when a user logs in or when the CartScreen launches to refresh the cart.
     */
    fun loadUserCart() {
        val userId = currentUserId
        items.clear()
        items.addAll(prefs.loadCartForUser(userId))
    }

    fun addToCart(menuItem: MenuItem, quantity: Int, specialRequest: String) {
        val existingIndex = items.indexOfFirst {
            it.menuItem.id == menuItem.id && it.specialRequest == specialRequest
        }
        if (existingIndex >= 0) {
            val existing = items[existingIndex]
            items[existingIndex] = existing.copy(quantity = existing.quantity + quantity)
        } else {
            items.add(CartItem(menuItem, quantity, specialRequest))
        }
        pendingQuantity = 1
        pendingSpecialRequest = ""
        persist()
    }

    fun incrementQuantity(cartItem: CartItem) {
        val index = items.indexOf(cartItem)
        if (index >= 0) {
            items[index] = cartItem.copy(quantity = cartItem.quantity + 1)
            persist()
        }
    }

    fun decrementQuantity(cartItem: CartItem) {
        val index = items.indexOf(cartItem)
        if (index < 0) return
        if (cartItem.quantity <= 1) {
            items.removeAt(index)
        } else {
            items[index] = cartItem.copy(quantity = cartItem.quantity - 1)
        }
        persist()
    }

    fun removeItem(cartItem: CartItem) {
        items.remove(cartItem)
        persist()
    }

    fun clearCart() {
        items.clear()
        prefs.clearCartForUser(currentUserId)
    }

    /**
     * Call this during user logout so in-memory cart items are cleared from UI.
     */
    fun clearOnLogout() {
        items.clear()
    }

    private fun persist() {
        prefs.saveCartForUser(currentUserId, items.toList())
    }
}