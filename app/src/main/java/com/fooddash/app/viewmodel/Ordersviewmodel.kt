package com.fooddash.app.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.Order
import com.fooddash.app.repository.OrderRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch
import java.io.IOException

class OrdersViewModel(
    private val repository: OrderRepository = OrderRepository()
) : ViewModel() {

    var orders by mutableStateOf<List<Order>>(emptyList())
        private set
    var isLoading by mutableStateOf(true)
        private set
    var isRefreshing by mutableStateOf(false)
        private set

    val recentOrders: List<Order> get() = orders.take(3)

    private var observeJob: Job? = null
    private var observingUid: String? = null
    private val auth = FirebaseAuth.getInstance()

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val uid = firebaseAuth.currentUser?.uid
        when {
            uid == null -> clearOrdersOnLogout()
            uid != observingUid -> loadOrdersForUser(uid, forceServerFirst = true)
        }
    }

    init {
        auth.addAuthStateListener(authStateListener)
        val currentUid = auth.currentUser?.uid
        if (currentUid != null) {
            loadOrdersForUser(currentUid, forceServerFirst = true)
        } else {
            isLoading = false
        }
    }

    // Called from DashboardScreen's LaunchedEffect(currentUid) to force a reload
    // whenever the profile screen is opened with a (possibly new) logged-in user.
    fun loadOrders() {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            clearOrdersOnLogout()
            return
        }
        loadOrdersForUser(uid, forceServerFirst = true)
    }

    /**
     * Forced server fetch to bypass local cache when pulling to refresh
     * or right after placing an order / logging back in.
     */
    fun refreshOrders() {
        val currentUid = auth.currentUser?.uid
        if (currentUid == null) {
            clearOrdersOnLogout()
            return
        }
        viewModelScope.launch {
            isRefreshing = true
            if (orders.isEmpty()) isLoading = true

            repository.getUserOrdersFromServer().fold(
                onSuccess = { serverOrders ->
                    if (auth.currentUser?.uid == currentUid) {
                        orders = serverOrders.toList()
                    }
                    isLoading = false
                },
                onFailure = { isLoading = false }
            )
            isRefreshing = false

            if (observeJob == null || observeJob?.isActive != true || observingUid != currentUid) {
                startListenerForUser(currentUid)
            }
        }
    }

    fun reloadOrders() {
        val currentUid = auth.currentUser?.uid
        if (currentUid == null) {
            clearOrdersOnLogout()
            return
        }
        if (observingUid == currentUid && observeJob?.isActive == true) {
            refreshOrders()
        } else {
            loadOrdersForUser(currentUid, forceServerFirst = true)
        }
    }

    private fun loadOrdersForUser(uid: String, forceServerFirst: Boolean) {
        // Cancel any existing listener for a previous user immediately.
        // This prevents the old stream from emitting stale/empty data
        // into the new user's session while the server fetch is in-flight.
        observeJob?.cancel()
        observeJob = null
        observingUid = uid

        observeJob = viewModelScope.launch {
            isLoading = true

            if (forceServerFirst) {
                // ── Step 1: hit the server first so we always show real data ──
                // The Firestore cache can emit an empty list on the very first
                // snapshot if the local cache is cold, causing orders to flash
                // "No orders found" before the real rows arrive. By fetching
                // from the server before we open the stream we guarantee the
                // first visible state is correct.
                repository.getUserOrdersFromServer()
                    .onSuccess { serverOrders ->
                        if (auth.currentUser?.uid == uid) {
                            orders = serverOrders.toList()
                        }
                        isLoading = false
                    }
                    .onFailure { isLoading = false }
            }

            // ── Step 2: open the real-time stream AFTER server fetch resolves ──
            // Now the stream starts with a warm cache, so its first emission
            // will match (or add to) what we just showed from the server.
            collectOrdersStream(uid)
        }
    }

    private fun startListenerForUser(uid: String) {
        observingUid = uid
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            collectOrdersStream(uid)
        }
    }

    private suspend fun collectOrdersStream(uid: String) {
        repository.observeUserOrders()
            .retryWhen { cause, attempt ->
                if (attempt < 3 && (cause is IOException || auth.currentUser?.uid == uid)) {
                    delay(500L * (attempt + 1))
                    true
                } else {
                    false
                }
            }
            .catch { isLoading = false }
            .collect { updatedOrders ->
                if (auth.currentUser?.uid == uid) {
                    // Only replace with stream data when it has content, OR when we
                    // genuinely have nothing (server fetch also returned empty).
                    // This blocks the transient empty-cache emission from wiping out
                    // orders that the server fetch already populated above.
                    if (updatedOrders.isNotEmpty() || orders.isEmpty()) {
                        orders = updatedOrders.toList()
                    }
                }
                isLoading = false
            }
    }

    private fun clearOrdersOnLogout() {
        observingUid = null
        observeJob?.cancel()
        observeJob = null
        orders = emptyList()
        isLoading = false
        isRefreshing = false
    }

    override fun onCleared() {
        super.onCleared()
        auth.removeAuthStateListener(authStateListener)
    }
}