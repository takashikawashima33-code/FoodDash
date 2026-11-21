package com.fooddash.app.model

import com.google.firebase.Timestamp
import java.util.Locale

data class MenuItem(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val price: Double = 0.0,
    val category: String = "",
    val imageUrl: String = "",
    val available: Boolean = true,
    val soldOut: Boolean = false,

    // Ingredients/recipe map (key = ingredient name, value = quantity used per serving)
    val ingredients: Map<String, Double> = emptyMap(),

    val servingsAvailable: Int? = null, // legacy field (null = unlimited)
    val stock: Int? = null,             // primary stock field

    val prepTimeMinutes: Int = 5,
    val featured: Boolean = false,
    val sortOrder: Int = 0,
    val rating: Double = 0.0,
    val ratingCount: Int = 0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,

    // ── Transient UI-only field (never written to Firestore) ──────────────────
    // Populated at runtime by FavoritesViewModel after fetching the user's
    // favorites list — not a Firestore document field.
    @field:com.google.firebase.firestore.Exclude
    @get:com.google.firebase.firestore.Exclude
    val isFavorite: Boolean = false
) {
    // ── Stock helpers ─────────────────────────────────────────────────────────

    /** Returns the best available stock value: prefers `stock`, falls back to `servingsAvailable`. */
    val effectiveStock: Int?
        get() = stock ?: servingsAvailable

    /** True when the item is sold out either by flag or by stock reaching zero. */
    val isItemSoldOut: Boolean
        get() {
            val s = effectiveStock
            return soldOut || (s != null && s <= 0)
        }

    /** True when the item can actually be ordered right now. */
    val inStock: Boolean
        get() = available && !isItemSoldOut

    /** True when stock is tracked and running low (1–5 remaining). */
    val isLowStock: Boolean
        get() {
            val s = effectiveStock
            return s != null && s in 1..5
        }

    // ── Display helpers ───────────────────────────────────────────────────────

    /** Formatted price string ready for UI, e.g. "₱50" or "₱123.50". */
    val displayPrice: String
        get() = if (price % 1.0 == 0.0) {
            "₱${price.toInt()}"
        } else {
            "₱${String.format(Locale.US, "%.2f", price)}"
        }

    /** Short stock label shown on admin/inventory screens. */
    val stockLabel: String
        get() = when {
            !available      -> "Unavailable"
            isItemSoldOut   -> "Sold Out"
            isLowStock      -> "Low (${effectiveStock})"
            effectiveStock != null -> "In Stock (${effectiveStock})"
            else            -> "In Stock"
        }

    /** Star rating rounded to one decimal, e.g. "4.5" or "" when unrated. */
    val displayRating: String
        get() = if (ratingCount > 0)
            String.format(Locale.US, "%.1f", rating)
        else ""
}