package com.fooddash.app.viewmodel

import android.app.Activity
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.CardFormState
import com.fooddash.app.model.PaymentMethod
import com.fooddash.app.repository.PaymentRepository
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Calendar

private const val TAG = "PaymentDebug"

class PaymentViewModel(
    private val repository: PaymentRepository = PaymentRepository()
) : ViewModel() {

    private val _selectedMethod = MutableStateFlow<PaymentMethod?>(null)
    val selectedMethod: StateFlow<PaymentMethod?> = _selectedMethod.asStateFlow()

    private val _gcashNumber = MutableStateFlow("")
    val gcashNumber: StateFlow<String> = _gcashNumber.asStateFlow()

    private val _gcashError = MutableStateFlow<String?>(null)
    val gcashError: StateFlow<String?> = _gcashError.asStateFlow()

    private val _cardFields = MutableStateFlow(CardFormState())
    val cardFields: StateFlow<CardFormState> = _cardFields.asStateFlow()

    private val _otpDigits = MutableStateFlow(listOf("", "", "", "", "", ""))
    val otpDigits: StateFlow<List<String>> = _otpDigits.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _countdown = MutableStateFlow(60)
    val countdown: StateFlow<Int> = _countdown.asStateFlow()

    private val _verificationId = MutableStateFlow<String?>(null)
    val verificationId: StateFlow<String?> = _verificationId.asStateFlow()

    private var timerJob: Job? = null

    fun selectMethod(method: PaymentMethod) {
        _selectedMethod.value = method
    }

    fun updateGcashNumber(number: String) {
        val cleaned = number.filter { it.isDigit() }.take(10)
        _gcashNumber.value = cleaned
        _gcashError.value = if (isValidPhilippineNumber(cleaned)) null else "Please enter a valid GCash number"
    }

    fun updateCardField(
        cardNumber: String? = null,
        expiry: String? = null,
        cvv: String? = null,
        cardholderName: String? = null,
        mobileNumber: String? = null
    ) {
        _cardFields.update { current ->
            var newCardNumber = current.cardNumber
            var cardNumErr = current.cardNumberError
            if (cardNumber != null) {
                val cleaned = cardNumber.filter { it.isDigit() }.take(16)
                newCardNumber = formatCardNumber(cleaned)
                cardNumErr = if (cleaned.length == 16 && isValidLuhn(cleaned)) null else "Invalid card number"
            }

            var newExpiry = current.expiry
            var expiryErr = current.expiryError
            if (expiry != null) {
                val cleaned = expiry.filter { it.isDigit() }.take(4)
                newExpiry = formatExpiry(cleaned)
                expiryErr = validateExpiry(newExpiry)
            }

            var newCvv = current.cvv
            var cvvErr = current.cvvError
            if (cvv != null) {
                newCvv = cvv.filter { it.isDigit() }.take(4)
                cvvErr = if (newCvv.length in 3..4) null else "Invalid CVV"
            }

            var newName = current.cardholderName
            var nameErr = current.cardholderNameError
            if (cardholderName != null) {
                newName = cardholderName.uppercase()
                nameErr = if (newName.isNotBlank() && newName.all { it.isLetter() || it.isWhitespace() }) null else "Please enter the cardholder name"
            }

            var newMobile = current.mobileNumber
            var mobileErr = current.mobileNumberError
            if (mobileNumber != null) {
                val cleaned = mobileNumber.filter { it.isDigit() }.take(10)
                newMobile = cleaned
                mobileErr = if (isValidPhilippineNumber(cleaned)) null else "Please enter a valid mobile number"
            }

            current.copy(
                cardNumber = newCardNumber,
                cardNumberError = cardNumErr,
                expiry = newExpiry,
                expiryError = expiryErr,
                cvv = newCvv,
                cvvError = cvvErr,
                cardholderName = newName,
                cardholderNameError = nameErr,
                mobileNumber = newMobile,
                mobileNumberError = mobileErr
            )
        }
    }

    fun updateOtpDigit(index: Int, digit: String) {
        val current = _otpDigits.value.toMutableList()
        if (index in current.indices) {
            current[index] = digit.take(1)
            _otpDigits.value = current
        }
    }

    fun clearOtp() {
        _otpDigits.value = listOf("", "", "", "", "", "")
    }

    fun startCountdown() {
        timerJob?.cancel()
        _countdown.value = 60
        timerJob = viewModelScope.launch {
            while (isActive && _countdown.value > 0) {
                delay(1000L)
                _countdown.update { it - 1 }
            }
        }
    }

    fun sendOtp(
        activity: Activity,
        onCodeSent: (String) -> Unit,
        onAutoVerified: () -> Unit,
        onError: (String) -> Unit
    ) {
        _isLoading.value = true
        _error.value = null
        val rawNumber = if (_selectedMethod.value == PaymentMethod.GCASH) {
            _gcashNumber.value
        } else {
            _cardFields.value.mobileNumber
        }
        val phone = toE164(rawNumber)

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                _isLoading.value = false
                onAutoVerified()
            }

            override fun onVerificationFailed(e: FirebaseException) {
                _isLoading.value = false
                val msg = "Auth Failed: ${e.localizedMessage ?: "Unknown error"}"
                _error.value = msg
                onError(msg)
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                _isLoading.value = false
                _verificationId.value = verificationId
                startCountdown()
                onCodeSent(verificationId)
            }
        }

        repository.startPhoneVerification(activity, phone, callbacks)
    }

    fun verifyOtpAndCompletePayment(
        orderId: String,
        methodName: String,
        last4: String?,
        totalAmount: Double = 0.0,
        items: List<Any>? = null,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        val verificationId = _verificationId.value
        val code = _otpDigits.value.joinToString("")
        if (verificationId.isNullOrBlank() || code.length != 6) {
            onFailure("Please enter a valid 6-digit OTP.")
            return
        }

        _isLoading.value = true
        viewModelScope.launch {
            try {
                // Verify credential with Firebase Auth (supports Test Numbers and Real SMS)
                val credential = PhoneAuthProvider.getCredential(verificationId, code)
                val authResult = FirebaseAuth.getInstance().signInWithCredential(credential).await()

                if (authResult.user != null) {
                    // Update backend order payment status after successful verification
                    repository.verifyPaymentOtpBackend(orderId, methodName, last4, totalAmount, items)

                    // Immediately deduct inventory stock in Firestore upon order placement
                    deductInventoryOnOrderPlacement(items)

                    _isLoading.value = false
                    onSuccess()
                } else {
                    _isLoading.value = false
                    onFailure("Incorrect OTP. Please try again.")
                    clearOtp()
                }
            } catch (e: Exception) {
                _isLoading.value = false
                onFailure("Incorrect OTP. Please try again.")
                clearOtp()
            }
        }
    }

    /**
     * Deducts ordered item quantities from Firestore menu catalog immediately upon order placement.
     */
    private suspend fun deductInventoryOnOrderPlacement(items: List<Any>?) {
        if (items.isNullOrEmpty()) return
        val db = FirebaseFirestore.getInstance()

        try {
            val allMenuSnap = db.collection("menuItems").get().await()
            val menuDocs = allMenuSnap.documents

            for (rawItem in items) {
                var itemId = ""
                var itemName = ""
                var qtyOrdered = 1

                // Parse item properties safely based on data type (Map or CartItem object)
                when (rawItem) {
                    is Map<*, *> -> {
                        itemId = (rawItem["id"] as? String)?.trim() ?: (rawItem["itemId"] as? String)?.trim() ?: ""
                        itemName = (rawItem["name"] as? String)?.trim() ?: ""
                        qtyOrdered = (rawItem["quantity"] as? Number)?.toInt() ?: 1
                    }
                    else -> {
                        try {
                            val idProp = rawItem::class.java.getDeclaredField("id").apply { isAccessible = true }
                            itemId = (idProp.get(rawItem) as? String)?.trim() ?: ""
                        } catch (_: Exception) {}

                        try {
                            val nameProp = rawItem::class.java.getDeclaredField("name").apply { isAccessible = true }
                            itemName = (nameProp.get(rawItem) as? String)?.trim() ?: ""
                        } catch (_: Exception) {}

                        try {
                            val qtyProp = rawItem::class.java.getDeclaredField("quantity").apply { isAccessible = true }
                            qtyOrdered = (qtyProp.get(rawItem) as? Number)?.toInt() ?: 1
                        } catch (_: Exception) {}
                    }
                }

                Log.d(TAG, "Processing deduction for item: name='$itemName', id='$itemId', qty=$qtyOrdered")

                // Find matching document reference
                var matchedRef = emailMatchDocRef(itemId, itemName, menuDocs)

                if (matchedRef != null) {
                    db.runTransaction { transaction ->
                        val snap = transaction.get(matchedRef)
                        if (!snap.exists()) return@runTransaction

                        // Check all possible stock / serving field variations
                        val rawStock = snap.get("servingsAvailable") ?: snap.get("stock") ?: snap.get("servings")
                        val currentStock: Long = when (rawStock) {
                            is Long   -> rawStock
                            is Int    -> rawStock.toLong()
                            is Double -> rawStock.toLong()
                            is String -> rawStock.toLongOrNull() ?: 0L
                            else      -> 0L
                        }

                        val newStock = (currentStock - qtyOrdered).coerceAtLeast(0L)
                        val isSoldOut = newStock == 0L

                        Log.d(TAG, "Deducting stock for '$itemName': $currentStock -> $newStock (soldOut=$isSoldOut)")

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

                        transaction.update(matchedRef, updateMap)
                    }.await()
                } else {
                    Log.w(TAG, "Could not find menu item document for '$itemName' (id='$itemId')")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error deducting inventory: ${e.message}", e)
        }
    }

    private fun emailMatchDocRef(itemId: String, itemName: String, menuDocs: List<com.google.firebase.firestore.DocumentSnapshot>): com.google.firebase.firestore.DocumentReference? {
        if (itemId.isNotBlank()) {
            val match = menuDocs.firstOrNull { it.id == itemId }
            if (match != null) return match.reference
        }
        if (itemName.isNotBlank()) {
            val match = menuDocs.firstOrNull { doc ->
                val docName = doc.getString("name")?.trim() ?: ""
                docName.equals(itemName, ignoreCase = true)
            }
            if (match != null) return match.reference
        }
        return null
    }

    private fun isValidPhilippineNumber(rawDigits: String): Boolean {
        val digits = rawDigits.filter { it.isDigit() }
        val clean = when {
            digits.startsWith("639") && digits.length == 12 -> digits.drop(2)
            digits.startsWith("09") && digits.length == 11 -> digits.drop(1)
            else -> digits
        }
        return clean.length == 10 && clean.startsWith("9")
    }

    private fun toE164(number: String): String {
        val digits = number.filter { it.isDigit() }
        val clean = when {
            digits.startsWith("639") && digits.length == 12 -> digits.drop(2)
            digits.startsWith("09") && digits.length == 11 -> digits.drop(1)
            else -> digits
        }
        return "+63$clean"
    }

    private fun formatCardNumber(digits: String): String {
        return digits.chunked(4).joinToString(" ")
    }

    private fun isValidLuhn(number: String): Boolean {
        var sum = 0
        var alternate = false
        for (i in number.length - 1 downTo 0) {
            var n = number[i].digitToInt()
            if (alternate) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            alternate = !alternate
        }
        return sum % 10 == 0
    }

    private fun formatExpiry(digits: String): String {
        return if (digits.length >= 3) "${digits.take(2)}/${digits.drop(2)}" else digits
    }

    private fun validateExpiry(expiry: String): String? {
        if (expiry.length < 5) return "Invalid expiration date"
        val parts = expiry.split("/")
        val month = parts[0].toIntOrNull() ?: return "Invalid expiration date"
        val year = ("20" + parts[1]).toIntOrNull() ?: return "Invalid expiration date"
        if (month !in 1..12) return "Invalid expiration date"
        val cal = Calendar.getInstance()
        val currentYear = cal.get(Calendar.YEAR)
        val currentMonth = cal.get(Calendar.MONTH) + 1
        if (year < currentYear || (year == currentYear && month < currentMonth)) {
            return "Card has expired"
        }
        return null
    }
}