package com.fooddash.app.viewmodel

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.CartItem
import com.fooddash.app.repository.PaymentRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

private const val TAG = "CheckoutDebug"

enum class CheckoutStatus { IDLE, PLACING_ORDER, SUCCESS, ERROR }
enum class PaymentMethod  { GCASH, CREDIT_CARD }

class CheckoutViewModel : ViewModel() {

    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // --- General Checkout State ---
    var status by mutableStateOf(CheckoutStatus.IDLE)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    var selectedPaymentMethod by mutableStateOf(PaymentMethod.GCASH)
    var selectedPickupTime by mutableStateOf("ASAP (15-20 mins)")

    val pickupTimeOptions = listOf(
        "ASAP (15-20 mins)",
        "In 30 minutes",
        "In 45 minutes",
        "In 1 hour"
    )

    // Temporary storage for cart data staged from CheckoutScreen
    private var pendingCartItems: List<CartItem> = emptyList()
    private var pendingSubtotal: Double = 0.0
    private var pendingTotal: Double = 0.0

    // --- GCash State ---
    var gcashNumber by mutableStateOf("")
        private set
    var gcashError by mutableStateOf<String?>(null)
        private set

    // --- Credit Card State ---
    var cardHolderName by mutableStateOf("")
        private set
    var cardNumber by mutableStateOf("")
        private set
    var cardExpiry by mutableStateOf("")
        private set
    var cardCvv by mutableStateOf("")
        private set
    var cardError by mutableStateOf<String?>(null)
        private set

    // --- OTP & Demo State ---
    var generatedOtp by mutableStateOf("")
        private set
    var otpInput by mutableStateOf("")
        private set
    var otpError by mutableStateOf<String?>(null)
        private set
    var otpDestinationLabel by mutableStateOf("")
        private set
    var isProcessingPayment by mutableStateOf(false)
        private set
    var timerSeconds by mutableIntStateOf(60)
        private set
    var isResendAvailable by mutableStateOf(false)
        private set

    private var timerJob: Job? = null

    // Called from CheckoutScreen to stage order details before payment & caches them in PaymentRepository
    fun prepareOrderDetails(
        cartItems: List<CartItem>,
        subtotal: Double,
        total: Double
    ) {
        pendingCartItems = cartItems
        pendingSubtotal = subtotal
        pendingTotal = total

        // Share values with PaymentRepository so PaymentViewModel can access them
        PaymentRepository.cachedTotal = total
        PaymentRepository.cachedItems = cartItems.map {
            mapOf(
                "id"             to it.menuItem.id,
                "itemId"         to it.menuItem.id,
                "name"           to it.menuItem.name,
                "price"          to it.menuItem.price,
                "quantity"       to it.quantity,
                "lineTotal"      to it.lineTotal,
                "specialRequest" to (it.specialRequest ?: "")
            )
        }
    }

    fun onPaymentMethodSelected(method: PaymentMethod) {
        selectedPaymentMethod = method
    }

    // --- GCash Handlers ---
    fun onGcashNumberChanged(input: String) {
        val digits = input.filter { it.isDigit() }
        if (digits.length <= 11) {
            gcashNumber = digits
            gcashError = null
        }
    }

    fun requestGcashOtp(onSuccess: () -> Unit) {
        if (!gcashNumber.startsWith("09") || gcashNumber.length != 11) {
            gcashError = "Enter a valid 11-digit PH mobile number starting with 09."
            return
        }
        gcashError = null
        otpDestinationLabel = gcashNumber
        generateNewOtp()
        startResendTimer()
        onSuccess()
    }

    // --- Credit Card Handlers ---
    fun onCardHolderNameChanged(input: String) {
        cardHolderName = input
        cardError = null
    }

    fun onCardNumberChanged(input: String) {
        val digits = input.filter { it.isDigit() }
        if (digits.length <= 16) {
            cardNumber = digits
            cardError = null
        }
    }

    fun onCardExpiryChanged(input: String) {
        val digits = input.filter { it.isDigit() }
        if (digits.length <= 4) {
            cardExpiry = if (digits.length >= 3) {
                "${digits.substring(0, 2)}/${digits.substring(2)}"
            } else {
                digits
            }
            cardError = null
        }
    }

    fun onCardCvvChanged(input: String) {
        val digits = input.filter { it.isDigit() }
        if (digits.length <= 3) {
            cardCvv = digits
            cardError = null
        }
    }

    fun requestCardOtp(onSuccess: () -> Unit) {
        if (cardHolderName.isBlank()) {
            cardError = "Please enter cardholder name."
            return
        }
        if (cardNumber.length != 16 || !isValidLuhn(cardNumber)) {
            cardError = "Invalid card number."
            return
        }
        if (cardExpiry.length != 5) {
            cardError = "Invalid expiry date (MM/YY)."
            return
        }
        if (cardCvv.length != 3) {
            cardError = "Invalid CVV."
            return
        }
        cardError = null
        val last4 = cardNumber.takeLast(4)
        otpDestinationLabel = "card ending in $last4"
        generateNewOtp()
        startResendTimer()
        onSuccess()
    }

    // --- OTP Handlers & Final Order Creation ---
    fun onOtpInputChanged(input: String) {
        val digits = input.filter { it.isDigit() }
        if (digits.length <= 6) {
            otpInput = digits
            otpError = null
        }
    }

    fun resendOtp() {
        if (!isResendAvailable) return
        generateNewOtp()
        startResendTimer()
    }

    fun verifyOtpAndCompletePayment(onSuccess: (String) -> Unit) {
        if (otpInput != generatedOtp) {
            otpError = "Incorrect code. Please try again."
            return
        }

        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrEmpty()) {
            otpError = "You must be signed in to complete this order."
            return
        }

        if (pendingCartItems.isEmpty()) {
            otpError = "Cart session expired. Please try again."
            return
        }

        viewModelScope.launch {
            isProcessingPayment = true
            try {
                delay(1200)

                val orderId = "ORD-" + UUID.randomUUID().toString().take(8).uppercase()
                val paymentMethodString = if (selectedPaymentMethod == PaymentMethod.CREDIT_CARD) "Credit Card" else "GCash"
                val firstItem = pendingCartItems.first()
                val now = System.currentTimeMillis()

                val orderData = hashMapOf<String, Any>(
                    "id"              to orderId,
                    "orderId"         to orderId,
                    "userId"          to currentUid,
                    "name"            to firstItem.menuItem.name,
                    "price"           to firstItem.menuItem.price,
                    "quantity"        to firstItem.quantity,
                    "lineTotal"       to firstItem.lineTotal,
                    "items"           to pendingCartItems.map {
                        mapOf(
                            "id"             to it.menuItem.id,
                            "itemId"         to it.menuItem.id,
                            "name"           to it.menuItem.name,
                            "price"          to it.menuItem.price,
                            "quantity"       to it.quantity,
                            "lineTotal"      to it.lineTotal,
                            "specialRequest" to (it.specialRequest ?: "")
                        )
                    },
                    "subtotal"        to pendingSubtotal,
                    "total"           to pendingTotal,
                    "totalAmount"     to pendingTotal,
                    "paymentMethod"   to paymentMethodString,
                    "paymentStatus"   to "Paid",
                    "status"          to "Order Placed",
                    "orderStatus"     to "Order Placed",
                    "pickupTimeLabel" to selectedPickupTime,
                    "pickupTime"      to selectedPickupTime,
                    "createdAtMillis" to now,
                    "timestamp"       to now
                )

                // ── Step 1: Resolve each cart item to its menuItems document reference ──
                Log.d(TAG, "Resolving ${pendingCartItems.size} cart item(s)...")

                data class ResolvedItem(val ref: DocumentReference, val name: String, val qty: Int)
                val resolved = mutableListOf<ResolvedItem>()

                val allMenuSnap = db.collection("menuItems").get().await()
                val menuDocs = allMenuSnap.documents

                for (cartItem in pendingCartItems) {
                    val itemId   = cartItem.menuItem.id.trim()
                    val itemName = cartItem.menuItem.name.trim()
                    var foundRef: DocumentReference? = null

                    Log.d(TAG, "  Looking up: name='$itemName' id='$itemId'")

                    if (itemId.isNotBlank()) {
                        val match = menuDocs.firstOrNull { it.id == itemId }
                        if (match != null) {
                            foundRef = match.reference
                            Log.d(TAG, "  Matched by document ID: $itemId")
                        }
                    }

                    if (foundRef == null && itemName.isNotBlank()) {
                        val match = menuDocs.firstOrNull { doc ->
                            val docName = doc.getString("name")?.trim() ?: ""
                            docName.equals(itemName, ignoreCase = true)
                        }
                        if (match != null) {
                            foundRef = match.reference
                            Log.d(TAG, "  Matched by item name query: '$itemName' (Doc ID: ${match.id})")
                        }
                    }

                    if (foundRef != null) {
                        resolved.add(ResolvedItem(foundRef, itemName, cartItem.quantity))
                    } else {
                        Log.w(TAG, "  WARNING: could not find menuItems doc for '$itemName' — skipping")
                    }
                }

                Log.d(TAG, "Resolved ${resolved.size} item(s) for atomic stock deduction.")

                // ── Step 2: Perform Atomic Transaction (Stock Deduction + Order Creation) ──
                db.runTransaction { transaction ->
                    for (item in resolved) {
                        val snap = transaction.get(item.ref)
                        if (!snap.exists()) continue

                        val rawStock = snap.get("servingsAvailable") ?: snap.get("stock") ?: snap.get("servings")
                        val currentStock: Long = when (rawStock) {
                            is Long   -> rawStock
                            is Int    -> rawStock.toLong()
                            is Double -> rawStock.toLong()
                            is String -> rawStock.toLongOrNull() ?: continue
                            else      -> continue
                        }

                        val newStock  = (currentStock - item.qty).coerceAtLeast(0L)
                        val isSoldOut = newStock == 0L

                        val updateMap = mapOf<String, Any>(
                            "stock"             to newStock,
                            "servingsAvailable" to newStock,
                            "servings"          to newStock,
                            "soldOut"           to isSoldOut,
                            "isSoldOut"         to isSoldOut,
                            "inStock"           to !isSoldOut,
                            "available"         to !isSoldOut,
                            "updatedAt"         to FieldValue.serverTimestamp()
                        )

                        transaction.update(item.ref, updateMap)
                    }

                    // Save the order atomically within the same transaction
                    val orderRef = db.collection("orders").document(orderId)
                    transaction.set(orderRef, orderData)
                }.await()

                Log.d(TAG, "Transaction successful. Order=$orderId placed, stock deducted.")

                isProcessingPayment = false
                status = CheckoutStatus.SUCCESS
                onSuccess(orderId)

            } catch (e: Exception) {
                Log.e(TAG, "verifyOtpAndCompletePayment FAILED: ${e.message}", e)
                isProcessingPayment = false
                otpError = e.localizedMessage ?: "Failed to process payment and update stock. Please try again."
            }
        }
    }

    // --- Helpers ---
    private fun generateNewOtp() {
        generatedOtp = (100000..999999).random().toString()
        otpInput = ""
        otpError = null
    }

    private fun startResendTimer() {
        timerJob?.cancel()
        timerSeconds = 60
        isResendAvailable = false
        timerJob = viewModelScope.launch {
            while (timerSeconds > 0) {
                delay(1000)
                timerSeconds--
            }
            isResendAvailable = true
        }
    }

    private fun isValidLuhn(number: String): Boolean {
        var sum = 0
        var alternate = false
        for (i in number.length - 1 downTo 0) {
            var n = number[i].toString().toInt()
            if (alternate) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            alternate = !alternate
        }
        return sum % 10 == 0
    }
}