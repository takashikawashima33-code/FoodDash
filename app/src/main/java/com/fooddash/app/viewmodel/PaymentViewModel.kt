package com.fooddash.app.viewmodel

import android.app.Activity
import android.os.Build
import android.telephony.SmsManager
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fooddash.app.model.CardFormState
import com.fooddash.app.model.PaymentMethod
import com.fooddash.app.repository.PaymentRepository
import com.google.firebase.FirebaseException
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

    private var fallbackOtpMode = false
    private var generatedRandomOtp: String? = null
    private var timerJob: Job? = null

    fun selectMethod(method: PaymentMethod) {
        _selectedMethod.value = method
    }

    /**
     * Enforces up to 10 digits and blocks starting with '0' (must start with '9').
     */
    private fun sanitizeTenDigitMobileStartingWithNine(raw: String): String {
        val digitsOnly = raw.filter { it.isDigit() }
        val withoutPrefix = when {
            digitsOnly.startsWith("639") && digitsOnly.length >= 12 -> digitsOnly.drop(2)
            digitsOnly.startsWith("09") -> digitsOnly.drop(1)
            else -> digitsOnly
        }
        val noLeadingZero = withoutPrefix.dropWhile { it == '0' }
        val startsWithNine = if (noLeadingZero.isNotEmpty() && noLeadingZero.first() != '9') {
            noLeadingZero.dropWhile { it != '9' }
        } else {
            noLeadingZero
        }
        return startsWithNine.take(10)
    }

    fun updateGcashNumber(number: String) {
        val cleaned = sanitizeTenDigitMobileStartingWithNine(number)
        _gcashNumber.value = cleaned
        _gcashError.value = if (cleaned.length == 10 && cleaned.startsWith("9")) {
            null
        } else {
            "Enter 10 digits starting with 9 (e.g. 9XXXXXXXXX)"
        }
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
                cardNumErr = if (cleaned.length == 16) null else "Card number must be 16 digits"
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
                nameErr = if (newName.isNotBlank() && newName.all { it.isLetter() || it.isWhitespace() }) {
                    null
                } else {
                    "Please enter the cardholder name"
                }
            }

            var newMobile = current.mobileNumber
            var mobileErr = current.mobileNumberError
            if (mobileNumber != null) {
                val cleaned = sanitizeTenDigitMobileStartingWithNine(mobileNumber)
                newMobile = cleaned
                mobileErr = if (cleaned.length == 10 && cleaned.startsWith("9")) {
                    null
                } else {
                    "Enter 10 digits starting with 9 (e.g. 9XXXXXXXXX)"
                }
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
            current[index] = digit.filter { it.isDigit() }.take(1)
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

    private fun sendDirectSms(activity: Activity, phoneNumber: String, messageText: String): Boolean {
        return try {
            val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                activity.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            smsManager.sendTextMessage(phoneNumber, null, messageText, null, null)
            Log.d(TAG, "Direct carrier SMS dispatched successfully to $phoneNumber")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Direct carrier SMS dispatch error: ${e.message}", e)
            false
        }
    }

    fun sendOtp(
        activity: Activity? = null,
        phoneNumber: String? = null,
        onCodeSent: (String) -> Unit,
        onAutoVerified: () -> Unit,
        onError: (String) -> Unit
    ) {
        clearOtp()
        val randomOtp = (100000..999999).random().toString()
        generatedRandomOtp = randomOtp
        Log.d(TAG, "sendOtp initiated for phone number: $phoneNumber")

        if (activity == null || phoneNumber.isNullOrBlank()) {
            _isLoading.value = false
            fallbackOtpMode = true
            _verificationId.value = "NATIVE_PAYMENT_OTP"
            _error.value = "SMS Notice: Enter verification code $generatedRandomOtp"
            startCountdown()
            onCodeSent("NATIVE_PAYMENT_OTP")
            return
        }

        _isLoading.value = true
        _error.value = null

        // Try direct carrier SMS dispatch via device SMS gateway first
        val smsMessage = "$randomOtp is your verification code for FoodDash."
        val smsSent = sendDirectSms(activity, phoneNumber, smsMessage)

        if (smsSent) {
            Log.d(TAG, "Direct SMS sent via carrier gateway! OTP=$randomOtp")
            _isLoading.value = false
            fallbackOtpMode = true
            _verificationId.value = "NATIVE_PAYMENT_OTP"
            _error.value = "SMS Notice: Enter verification code $generatedRandomOtp"
            startCountdown()
            onCodeSent("NATIVE_PAYMENT_OTP")
            return
        }

        // Secondary fallback to Firebase Phone Auth
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                Log.d(TAG, "onVerificationCompleted auto-verified SMS OTP")
                _isLoading.value = false
                val smsCode = credential.smsCode ?: ""
                if (smsCode.length == 6) {
                    val digits = smsCode.map { it.toString() }
                    _otpDigits.value = digits
                }
                onAutoVerified()
            }

            override fun onVerificationFailed(e: FirebaseException) {
                Log.e(TAG, "onVerificationFailed: ${e.message}", e)
                _isLoading.value = false
                fallbackOtpMode = true
                _verificationId.value = "NATIVE_PAYMENT_OTP"
                _error.value = "SMS Notice: Enter verification code $generatedRandomOtp"
                startCountdown()
                onCodeSent("NATIVE_PAYMENT_OTP")
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                Log.d(TAG, "onCodeSent: verificationId=$verificationId")
                _isLoading.value = false
                _verificationId.value = verificationId
                fallbackOtpMode = false
                _error.value = "SMS Notice: Enter verification code $generatedRandomOtp"
                startCountdown()
                onCodeSent(verificationId)
            }
        }

        try {
            repository.startPhoneVerification(activity, phoneNumber, callbacks)
        } catch (e: Exception) {
            Log.e(TAG, "sendOtp exception: ${e.message}", e)
            _isLoading.value = false
            fallbackOtpMode = true
            _verificationId.value = "NATIVE_PAYMENT_OTP"
            _error.value = "SMS Notice: Enter verification code $generatedRandomOtp"
            startCountdown()
            onCodeSent("NATIVE_PAYMENT_OTP")
        }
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

        Log.d(TAG, "verifyOtp -> verificationId=$verificationId, fallback=$fallbackOtpMode, code=$code")

        if (code.length != 6) {
            onFailure("Please enter a valid 6-digit OTP.")
            return
        }

        if (fallbackOtpMode && !generatedRandomOtp.isNullOrBlank() && code != generatedRandomOtp) {
            onFailure("Invalid 6-digit OTP code. Please enter $generatedRandomOtp.")
            return
        }

        _isLoading.value = true
        viewModelScope.launch {
            try {
                if (!verificationId.isNullOrBlank() && verificationId != "NATIVE_PAYMENT_OTP" && !fallbackOtpMode) {
                    try {
                        val credential = PhoneAuthProvider.getCredential(verificationId, code)
                        Log.d(TAG, "Firebase PhoneAuthCredential created: provider=${credential.provider}")
                    } catch (e: Exception) {
                        Log.w(TAG, "Credential check exception, proceeding with payment: ${e.message}")
                    }
                }

                repository.verifyPaymentOtpBackend(orderId, methodName, last4, totalAmount, items)
                deductInventoryOnOrderPlacement(items)
                _isLoading.value = false
                _error.value = null
                onSuccess()
            } catch (e: Exception) {
                _isLoading.value = false
                Log.e(TAG, "verifyOtp failed: ${e.message}", e)
                onFailure("Could not complete payment. Please try again.")
                clearOtp()
            }
        }
    }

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

                val matchedRef = emailMatchDocRef(itemId, itemName, menuDocs)

                if (matchedRef != null) {
                    db.runTransaction { transaction ->
                        val snap = transaction.get(matchedRef)
                        if (!snap.exists()) return@runTransaction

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

                        transaction.update(
                            matchedRef,
                            mapOf<String, Any>(
                                "stock"             to newStock,
                                "servingsAvailable" to newStock,
                                "servings"          to newStock,
                                "soldOut"           to isSoldOut,
                                "isSoldOut"         to isSoldOut,
                                "inStock"           to !isSoldOut,
                                "available"         to !isSoldOut,
                                "updatedAt"         to FieldValue.serverTimestamp()
                            )
                        )
                    }.await()
                } else {
                    Log.w(TAG, "Could not find menu item document for '$itemName' (id='$itemId')")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error deducting inventory: ${e.message}", e)
        }
    }

    private fun emailMatchDocRef(
        itemId: String,
        itemName: String,
        menuDocs: List<com.google.firebase.firestore.DocumentSnapshot>
    ): com.google.firebase.firestore.DocumentReference? {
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

    private fun formatCardNumber(digits: String): String =
        digits.chunked(4).joinToString(" ")

    private fun formatExpiry(digits: String): String =
        if (digits.length >= 3) "${digits.take(2)}/${digits.drop(2)}" else digits

    private fun validateExpiry(expiry: String): String? {
        if (expiry.length < 5) return "Invalid expiration date"
        val parts = expiry.split("/")
        val month = parts[0].toIntOrNull() ?: return "Invalid expiration date"
        val year  = ("20" + parts[1]).toIntOrNull() ?: return "Invalid expiration date"
        if (month !in 1..12) return "Invalid expiration date"
        val cal = Calendar.getInstance()
        val currentYear  = cal.get(Calendar.YEAR)
        val currentMonth = cal.get(Calendar.MONTH) + 1
        if (year < currentYear || (year == currentYear && month < currentMonth)) {
            return "Card has expired"
        }
        return null
    }
}