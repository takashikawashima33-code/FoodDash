package com.fooddash.app.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.model.CartItem
import com.fooddash.app.model.PaymentMethod
import com.fooddash.app.repository.PaymentRepository
import com.fooddash.app.ui.theme.*
import com.fooddash.app.viewmodel.PaymentViewModel

private val HeaderYellow = Color(0xFFF5CB58)
private val AccentOrangeRed = Color(0xFFE95322)
private val TextDarkBrown = Color(0xFF391713)
private val SheetOffWhite = Color(0xFFF8F8F8)
private val MutedTextGray = Color(0xFF6B6B6B)
private val CardBorderNeutral = Color(0xFFECE6E0)
private val SoftCreamBadge = Color(0xFFFFF3E0)

private fun sanitizeCardSubscriberNumber(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    val withoutPrefix = when {
        digits.startsWith("639") && digits.length >= 12 -> digits.drop(2)
        digits.startsWith("09") -> digits.drop(1)
        else -> digits
    }
    val noLeadingZero = withoutPrefix.dropWhile { it == '0' }
    val startsWithNine = if (noLeadingZero.isNotEmpty() && noLeadingZero.first() != '9') {
        noLeadingZero.dropWhile { it != '9' }
    } else {
        noLeadingZero
    }
    return startsWithNine.take(10)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentCardScreen(
    orderTotal: String = "₱395",
    totalAmountValue: Double = 0.0,
    cartItems: List<CartItem> = emptyList(),
    viewModel: PaymentViewModel,
    onBack: () -> Unit,
    onProceedToOtp: (String, String) -> Unit
) {
    val cardFields by viewModel.cardFields.collectAsState()
    val error by viewModel.error.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showTooltip by remember { mutableStateOf(false) }

    // Local states with TextFieldValue to keep the cursor locked correctly at the end
    var cardNumberInput by remember { mutableStateOf(TextFieldValue(cardFields.cardNumber)) }
    var expiryInput by remember { mutableStateOf(TextFieldValue(cardFields.expiry)) }
    var cvvInput by remember { mutableStateOf(TextFieldValue(cardFields.cvv)) }
    var mobileInput by remember {
        mutableStateOf(TextFieldValue(sanitizeCardSubscriberNumber(cardFields.mobileNumber)))
    }

    val normalizedMobile = sanitizeCardSubscriberNumber(mobileInput.text)
    val isMobileValid = normalizedMobile.length == 10 && normalizedMobile.startsWith("9")
    val isFormReady = cardFields.isValid && isMobileValid

    // Automatically cache totals and cart items so PaymentRepository can decrement inventory correctly
    LaunchedEffect(Unit) {
        if (totalAmountValue > 0.0) {
            PaymentRepository.cachedTotal = totalAmountValue
        }
        if (cartItems.isNotEmpty()) {
            PaymentRepository.cachedItems = cartItems.map {
                mapOf(
                    "id" to it.menuItem.id,
                    "itemId" to it.menuItem.id,
                    "name" to it.menuItem.name,
                    "price" to it.unitPrice,
                    "quantity" to it.quantity,
                    "lineTotal" to it.lineTotal,
                    "specialRequest" to it.specialRequest,
                    "addOnLabel" to it.addOnLabel,
                    "addOnPrice" to it.addOnPrice
                )
            }
        }
    }

    LaunchedEffect(error) {
        error?.let { snackbarHostState.showSnackbar(it) }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = SheetOffWhite,
        unfocusedContainerColor = SheetOffWhite,
        focusedBorderColor = AccentOrangeRed,
        unfocusedBorderColor = CardBorderNeutral,
        focusedLabelColor = AccentOrangeRed,
        unfocusedLabelColor = MutedTextGray,
        focusedTextColor = TextDarkBrown,
        unfocusedTextColor = TextDarkBrown
    )

    Scaffold(
        containerColor = SheetOffWhite,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Surface(
                color = Color.White,
                shadowElevation = 12.dp,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 18.dp)
                ) {
                    Button(
                        onClick = {
                            val fullE164Phone = "+63$normalizedMobile"
                            val last4 = cardFields.cardNumber.filter { it.isDigit() }.takeLast(4)
                            val masked = "•••• •••• •••• $last4"
                            viewModel.selectMethod(PaymentMethod.CARD)
                            viewModel.updateCardField(mobileNumber = normalizedMobile)
                            viewModel.clearOtp()
                            onProceedToOtp(masked, fullE164Phone)
                        },
                        enabled = isFormReady,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(50.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentOrangeRed,
                            disabledContainerColor = AccentOrangeRed.copy(alpha = 0.35f)
                        )
                    ) {
                        Text(
                            text = "Send OTP",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SheetOffWhite)
        ) {
            // ── Warm Yellow Top Header ─────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HeaderYellow)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.55f))
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = AccentOrangeRed,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = "Credit / Debit Card",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDarkBrown
                )
            }

            // ── Curved Off-White Content Sheet ─────────────────────────────
            Surface(
                color = SheetOffWhite,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = paddingValues.calculateBottomPadding())
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OrderSummaryCard(totalAmount = orderTotal)

                    // Header Info Card
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardBorderNeutral),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = SoftCreamBadge,
                                modifier = Modifier.size(50.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.CreditCard,
                                        contentDescription = null,
                                        tint = AccentOrangeRed,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column {
                                Text(
                                    text = "Enter Card Details",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextDarkBrown
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Secured with 3D Secure verification",
                                    fontSize = 12.sp,
                                    color = MutedTextGray
                                )
                            }
                        }
                    }

                    // Card Form Details
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardBorderNeutral),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Cardholder Name
                            Column {
                                OutlinedTextField(
                                    value = cardFields.cardholderName,
                                    onValueChange = { viewModel.updateCardField(cardholderName = it) },
                                    label = { Text("Cardholder Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors
                                )
                                if (cardFields.cardholderNameError != null) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = cardFields.cardholderNameError!!,
                                        color = StatusCancelled,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            // Card Number
                            Column {
                                OutlinedTextField(
                                    value = cardNumberInput,
                                    onValueChange = { newValue ->
                                        val digitsOnly = newValue.text.filter { it.isDigit() }.take(16)
                                        val formatted = buildString {
                                            digitsOnly.indices.forEach { i ->
                                                append(digitsOnly[i])
                                                if (i % 4 == 3 && i < 15) append(" ")
                                            }
                                        }
                                        cardNumberInput = TextFieldValue(
                                            text = formatted,
                                            selection = TextRange(formatted.length)
                                        )
                                        viewModel.updateCardField(cardNumber = digitsOnly)
                                    },
                                    label = { Text("Card Number (16 Digits)") },
                                    placeholder = { Text("4111 2222 3333 4444", color = MutedTextGray) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors
                                )
                                if (cardFields.cardNumberError != null) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = cardFields.cardNumberError!!,
                                        color = StatusCancelled,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            // Expiry & CVV Row
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                // Expiry Date
                                Column(modifier = Modifier.weight(1f)) {
                                    OutlinedTextField(
                                        value = expiryInput,
                                        onValueChange = { newValue ->
                                            val digitsOnly = newValue.text.filter { it.isDigit() }.take(4)
                                            val formatted = buildString {
                                                digitsOnly.indices.forEach { i ->
                                                    append(digitsOnly[i])
                                                    if (i == 1 && digitsOnly.length > 2) append("/")
                                                }
                                            }
                                            expiryInput = TextFieldValue(
                                                text = formatted,
                                                selection = TextRange(formatted.length)
                                            )
                                            viewModel.updateCardField(expiry = digitsOnly)
                                        },
                                        label = { Text("Expiry (MM/YY)") },
                                        placeholder = { Text("MM/YY", color = MutedTextGray) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = fieldColors
                                    )
                                    if (cardFields.expiryError != null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = cardFields.expiryError!!,
                                            color = StatusCancelled,
                                            fontSize = 12.sp
                                        )
                                    }
                                }

                                // CVV
                                Column(modifier = Modifier.weight(1f)) {
                                    OutlinedTextField(
                                        value = cvvInput,
                                        onValueChange = { newValue ->
                                            val digitsOnly = newValue.text.filter { it.isDigit() }.take(4)
                                            cvvInput = TextFieldValue(
                                                text = digitsOnly,
                                                selection = TextRange(digitsOnly.length)
                                            )
                                            viewModel.updateCardField(cvv = digitsOnly)
                                        },
                                        label = { Text("CVV") },
                                        placeholder = { Text("123", color = MutedTextGray) },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        trailingIcon = {
                                            IconButton(
                                                onClick = { showTooltip = !showTooltip },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Info,
                                                    contentDescription = "CVV Info",
                                                    tint = AccentOrangeRed
                                                )
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = fieldColors
                                    )
                                    if (cardFields.cvvError != null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = cardFields.cvvError!!,
                                            color = StatusCancelled,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }

                            if (showTooltip) {
                                Text(
                                    text = "3-digit code on the back of your card",
                                    color = AccentOrangeRed,
                                    fontSize = 12.sp
                                )
                            }

                            // Mobile Number for OTP
                            Column {
                                OutlinedTextField(
                                    value = mobileInput,
                                    onValueChange = { newValue ->
                                        val sanitized = sanitizeCardSubscriberNumber(newValue.text)
                                        mobileInput = TextFieldValue(
                                            text = sanitized,
                                            selection = TextRange(sanitized.length)
                                        )
                                        viewModel.updateCardField(mobileNumber = sanitized)
                                    },
                                    label = { Text("Mobile Number for OTP") },
                                    placeholder = { Text("9XX XXX XXXX", color = MutedTextGray) },
                                    leadingIcon = {
                                        Text(
                                            text = "+63",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AccentOrangeRed,
                                            modifier = Modifier.padding(start = 6.dp)
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (isMobileValid) {
                                        "Will verify: +63$normalizedMobile"
                                    } else {
                                        "Enter 10 digits starting with 9 (no leading 0)"
                                    },
                                    fontSize = 11.sp,
                                    color = if (isMobileValid) AccentOrangeRed else MutedTextGray,
                                    fontWeight = if (isMobileValid) FontWeight.Medium else FontWeight.Normal
                                )
                                if (cardFields.mobileNumberError != null) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = cardFields.mobileNumberError!!,
                                        color = StatusCancelled,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }

                    // Encryption Notice
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = AccentOrangeRed
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "🔒 Your card details are encrypted and never stored on our servers.",
                            fontSize = 12.sp,
                            color = MutedTextGray
                        )
                    }
                }
            }
        }
    }
}