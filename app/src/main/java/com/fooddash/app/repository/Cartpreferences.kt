package com.fooddash.app.repository

import android.content.Context
import com.fooddash.app.model.CartItem
import com.fooddash.app.model.MenuItem

/**
 * Persists cart items to SharedPreferences so they survive app close/reopen and user sessions.
 * Keyed per user ID to maintain items across logins.
 * Format: "itemId|name|price|category|desc|imageUrl|rating|ratingCount|servingsAvailable|featured|quantity|specialRequest"
 */
class CartPreferences(context: Context) {

    private val prefs = context.getSharedPreferences("fooddash_cart", Context.MODE_PRIVATE)

    fun saveCartForUser(userId: String, items: List<CartItem>) {
        val encoded = items.joinToString(";;") { item ->
            listOf(
                item.menuItem.id,
                item.menuItem.name,
                item.menuItem.price.toString(),
                item.menuItem.category,
                item.menuItem.description.replace("|", "").replace(";;", ""),
                item.menuItem.imageUrl,
                item.menuItem.rating.toString(),
                item.menuItem.ratingCount.toString(),
                (item.menuItem.servingsAvailable ?: 0).toString(),
                item.menuItem.featured.toString(),
                item.quantity.toString(),
                item.specialRequest.replace("|", "").replace(";;", "")
            ).joinToString("|")
        }
        prefs.edit().putString("cart_items_$userId", encoded).apply()
    }

    fun loadCartForUser(userId: String): List<CartItem> {
        val encoded = prefs.getString("cart_items_$userId", "") ?: return emptyList()
        if (encoded.isBlank()) return emptyList()
        return try {
            encoded.split(";;").mapNotNull { entry ->
                val parts = entry.split("|")
                if (parts.size < 12) return@mapNotNull null
                val menuItem = MenuItem(
                    id = parts[0],
                    name = parts[1],
                    price = parts[2].toDoubleOrNull() ?: 0.0,
                    category = parts[3],
                    description = parts[4],
                    imageUrl = parts[5],
                    rating = parts[6].toDoubleOrNull() ?: 0.0,
                    ratingCount = parts[7].toIntOrNull() ?: 0,
                    servingsAvailable = parts[8].toIntOrNull(),
                    featured = parts[9].toBoolean()
                )
                CartItem(
                    menuItem = menuItem,
                    quantity = parts[10].toIntOrNull() ?: 1,
                    specialRequest = parts[11]
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun clearCartForUser(userId: String) {
        prefs.edit().remove("cart_items_$userId").apply()
    }

    // Overloads for backwards compatibility if needed without userId
    fun saveCart(items: List<CartItem>) = saveCartForUser("default_user", items)
    fun loadCart(): List<CartItem> = loadCartForUser("default_user")
    fun clearCart() = clearCartForUser("default_user")
}