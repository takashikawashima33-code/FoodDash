package com.fooddash.app.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.CartItem
import com.fooddash.app.model.MenuItem
import com.fooddash.app.repository.CartPreferences
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class CartViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = CartPreferences(application)
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    private var loadedUserId: String? = null
    private var cartClearedExplicitly: Boolean = false

    val items = mutableStateListOf<CartItem>()

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val uid = firebaseAuth.currentUser?.uid
        when {
            uid == null -> {
                // Logged out — wipe everything in memory; prefs were already
                // cleared by clearOnLogout() which must be called before signOut().
                items.clear()
                pendingQuantity = 1
                pendingSpecialRequest = ""
                loadedUserId = null
                cartClearedExplicitly = false
            }
            uid != loadedUserId -> {
                // A different user just signed in — clear the previous user's
                // persisted cart before loading the new user's cart so stale
                // items never bleed across accounts.
                prefs.clearCartOnUserChange(previousUserId = loadedUserId)
                loadUserCart(uid)
            }
        }
    }

    init {
        auth.addAuthStateListener(authStateListener)
        val uid = auth.currentUser?.uid
        if (uid != null) {
            loadUserCart(uid)
        } else {
            items.clear()
        }
    }

    val subtotal: Double get() = items.sumOf { it.lineTotal }

    /** Pickup only — no delivery fee, so total is just the subtotal. */
    val total: Double get() = subtotal

    val itemCount: Int get() = items.sumOf { it.quantity }

    var pendingQuantity by mutableStateOf(1)
    var pendingSpecialRequest by mutableStateOf("")

    /**
     * Loads the cart for [explicitUid].
     * Always call [clearCartOnUserChange] before this when switching users —
     * the authStateListener above does that automatically.
     */
    fun loadUserCart(explicitUid: String? = auth.currentUser?.uid) {
        if (explicitUid == null) {
            loadedUserId = null
            items.clear()
            return
        }
        // If the app explicitly cleared the cart for this user (e.g. after checkout),
        // honour that — don't reload from prefs.
        if (cartClearedExplicitly && explicitUid == loadedUserId) {
            prefs.clearCartForUser(explicitUid)
            items.clear()
            return
        }
        loadedUserId = explicitUid
        val savedItems = prefs.loadCartForUser(explicitUid)
        items.clear()
        items.addAll(savedItems)
    }

    fun addToCart(
        menuItem: MenuItem,
        quantity: Int,
        specialRequest: String,
        addOnLabel: String = "",
        addOnPrice: Double = 0.0
    ) {
        cartClearedExplicitly = false
        val existingIndex = items.indexOfFirst {
            it.menuItem.id == menuItem.id &&
                    it.specialRequest == specialRequest &&
                    it.addOnLabel == addOnLabel &&
                    it.addOnPrice == addOnPrice
        }
        if (existingIndex >= 0) {
            val existing = items[existingIndex]
            items[existingIndex] = existing.copy(quantity = existing.quantity + quantity)
        } else {
            items.add(
                CartItem(
                    menuItem = menuItem,
                    quantity = quantity,
                    specialRequest = specialRequest,
                    addOnLabel = addOnLabel,
                    addOnPrice = addOnPrice
                )
            )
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

    private fun clearFirestoreCart(uid: String?) {
        if (uid.isNullOrBlank()) return
        viewModelScope.launch {
            try {
                val snapshot = firestore.collection("users")
                    .document(uid)
                    .collection("cart")
                    .get()
                    .await()
                for (doc in snapshot.documents) {
                    doc.reference.delete().await()
                }
            } catch (_: Exception) { }
        }
    }

    fun clearCart() {
        val uid = auth.currentUser?.uid ?: loadedUserId
        cartClearedExplicitly = true
        items.clear()
        pendingQuantity = 1
        pendingSpecialRequest = ""
        if (uid != null) {
            prefs.clearCartForUser(uid)
            clearFirestoreCart(uid)
        }
        prefs.clearCartForUser("guest_user")
    }

    /**
     * Call this during logout to reset in-memory cart state for the outgoing session.
     * Preserves the user's saved cart so it reloads when they sign back in.
     */
    fun clearOnLogout() {
        val previousUid = loadedUserId ?: auth.currentUser?.uid
        cartClearedExplicitly = false
        items.clear()
        pendingQuantity = 1
        pendingSpecialRequest = ""
        prefs.clearCartOnUserChange(previousUserId = previousUid)
        loadedUserId = null
    }

    private fun persist() {
        if (cartClearedExplicitly && items.isEmpty()) return
        val uid = auth.currentUser?.uid ?: loadedUserId ?: return
        prefs.saveCartForUser(uid, items.toList())
    }

    override fun onCleared() {
        super.onCleared()
        auth.removeAuthStateListener(authStateListener)
    }
}