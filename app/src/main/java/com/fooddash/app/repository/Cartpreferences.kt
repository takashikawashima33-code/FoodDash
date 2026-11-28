package com.fooddash.app.repository

import android.content.Context
import com.fooddash.app.model.CartItem
import com.fooddash.app.model.MenuItem

/**
 * Persists cart items to SharedPreferences keyed per authenticated user ID.
 * Format: "itemId|name|price|category|desc|imageUrl|rating|ratingCount|servingsAvailable|featured|quantity|specialRequest"
 *
 * Fix: clearCartOnUserChange() must be called whenever the authenticated user
 * changes (logout, or login with a different account) so stale items from the
 * previous session never bleed into the new one.
 */
class CartPreferences(context: Context) {

    private val prefs = context.getSharedPreferences("fooddash_cart", Context.MODE_PRIVATE)

    fun saveCartForUser(userId: String, items: List<CartItem>) {
        if (userId.isBlank() || userId == "guest_user" || userId == "default_user") return
        if (items.isEmpty()) {
            clearCartForUser(userId)
            return
        }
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
        if (userId.isBlank() || userId == "guest_user" || userId == "default_user") {
            // Clean up any junk keys that may have been written before this guard existed
            clearCartForUser("guest_user")
            clearCartForUser("default_user")
            return emptyList()
        }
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

    /**
     * Clears temporary guest/default cart keys on logout or user switch,
     * while preserving authenticated user carts.
     */
    fun clearCartOnUserChange(previousUserId: String?) {
        prefs.edit().apply {
            remove("cart_items_guest_user")
            remove("cart_items_default_user")
            remove("cart_items_")          // empty-uid key that can appear on first launch
        }.apply()
    }

    fun clearAllCarts() {
        prefs.edit().clear().apply()
    }
}