package com.fooddash.app.model

data class CardFormState(
    val cardNumber: String = "",
    val cardNumberError: String? = null,
    val expiry: String = "",
    val expiryError: String? = null,
    val cvv: String = "",
    val cvvError: String? = null,
    val cardholderName: String = "",
    val cardholderNameError: String? = null,
    val mobileNumber: String = "",
    val mobileNumberError: String? = null
) {
    val isValid: Boolean
        get() = cardNumber.isNotBlank() && cardNumberError == null &&
                expiry.isNotBlank() && expiryError == null &&
                cvv.isNotBlank() && cvvError == null &&
                cardholderName.isNotBlank() && cardholderNameError == null &&
                mobileNumber.isNotBlank() && mobileNumberError == null
}