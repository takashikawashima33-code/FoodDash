package com.fooddash.app.screens

import android.app.Activity
import android.widget.Toast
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fooddash.app.ui.theme.*
import com.fooddash.app.viewmodel.CartViewModel
import com.fooddash.app.viewmodel.OrdersViewModel
import com.fooddash.app.viewmodel.PaymentViewModel
import kotlinx.coroutines.launch

private val HeaderYellow = Color(0xFFF5CB58)
private val AccentOrangeRed = Color(0xFFE95322)
private val TextDarkBrown = Color(0xFF391713)
private val SheetOffWhite = Color(0xFFF8F8F8)
private val MutedTextGray = Color(0xFF6B6B6B)
private val CardBorderNeutral = Color(0xFFECE6E0)
private val SoftCreamBadge = Color(0xFFFFF3E0)

private fun toE164PhNumber(raw: String): String {
    val trimmed = raw.trim()
    val digits = trimmed.filter { it.isDigit() }
    return when {
        trimmed.startsWith("+63") && digits.length == 12 -> "+$digits"
        digits.startsWith("639") && digits.length == 12 -> "+$digits"
        digits.startsWith("09") && digits.length == 11 -> "+63${digits.substring(1)}"
        digits.startsWith("9") && digits.length == 10 -> "+63$digits"
        trimmed.startsWith("+") -> trimmed
        else -> "+63$digits"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentOtpScreen(
    phoneNumber: String,
    orderId: String,
    paymentMethodName: String,
    maskedCard: String? = null,
    totalAmount: Double = 0.0,
    cartViewModel: CartViewModel = viewModel(),
    ordersViewModel: OrdersViewModel = viewModel(),
    viewModel: PaymentViewModel,
    onBack: () -> Unit,
    onPaymentSuccess: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val otpDigits by viewModel.otpDigits.collectAsState()
    val countdown by viewModel.countdown.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val viewModelError by viewModel.error.collectAsState()

    val formattedPhone = remember(phoneNumber) { toE164PhNumber(phoneNumber) }
    val items = cartViewModel.items

    val coroutineScope = rememberCoroutineScope()
    var verificationError by remember { mutableStateOf<String?>(null) }
    val last4Digits = maskedCard?.takeLast(4)

    val focusRequesters = remember { List(6) { FocusRequester() } }

    LaunchedEffect(formattedPhone) {
        verificationError = null
        viewModel.clearOtp()
        focusRequesters.first().requestFocus()

        if (activity != null) {
            viewModel.sendOtp(
                activity = activity,
                phoneNumber = formattedPhone,
                onCodeSent = { verificationError = null },
                onAutoVerified = { verificationError = null },
                onError = { err -> verificationError = err }
            )
        }
    }

    val isComplete = otpDigits.all { it.length == 1 }
    val displayError = verificationError ?: viewModelError

    Scaffold(
        containerColor = HeaderYellow,
        bottomBar = {
            Surface(
                color = SheetOffWhite,
                shadowElevation = 0.dp,
                shape = RoundedCornerShape(0.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 18.dp)
                ) {
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                val mappedItems = items.map {
                                    mapOf(
                                        "id"             to it.menuItem.id,
                                        "itemId"         to it.menuItem.id,
                                        "name"           to it.menuItem.name,
                                        "price"          to it.unitPrice,
                                        "quantity"       to it.quantity,
                                        "lineTotal"      to it.lineTotal,
                                        "specialRequest" to it.specialRequest,
                                        "addOnLabel"     to it.addOnLabel,
                                        "addOnPrice"     to it.addOnPrice
                                    )
                                }

                                viewModel.verifyOtpAndCompletePayment(
                                    orderId = orderId,
                                    methodName = paymentMethodName,
                                    last4 = last4Digits,
                                    totalAmount = totalAmount,
                                    items = mappedItems,
                                    onSuccess = {
                                        cartViewModel.clearCart()
                                        ordersViewModel.reloadOrders()
                                        onPaymentSuccess(orderId)
                                    },
                                    onFailure = { errorMsg ->
                                        verificationError = errorMsg
                                        viewModel.clearOtp()
                                        focusRequesters.first().requestFocus()
                                    }
                                )
                            }
                        },
                        enabled = isComplete && !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(50.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentOrangeRed,
                            disabledContainerColor = AccentOrangeRed.copy(alpha = 0.35f)
                        )
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Verifying...",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        } else {
                            Text(
                                text = "Verify & Pay",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(HeaderYellow)
                .padding(bottom = paddingValues.calculateBottomPadding())
        ) {
            // ── Top Header ─────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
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
                    text = "Verify OTP",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDarkBrown
                )
            }

            // ── Content Sheet ───────────────────────────────────────────────
            Surface(
                color = SheetOffWhite,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Verification Info Card
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardBorderNeutral),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = SoftCreamBadge,
                                modifier = Modifier.size(50.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = AccentOrangeRed,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Security Verification",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextDarkBrown
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "A 6-digit code was sent to $formattedPhone",
                                fontSize = 13.sp,
                                color = MutedTextGray,
                                textAlign = TextAlign.Center
                            )

                            if (last4Digits != null) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "To confirm payment with card ending in $last4Digits",
                                    fontSize = 12.sp,
                                    color = MutedTextGray,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // 6-Box OTP Input Card
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardBorderNeutral),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "Enter 6-Digit Code",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDarkBrown
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                otpDigits.forEachIndexed { index, digit ->
                                    val isBoxFilled = digit.isNotEmpty()
                                    OutlinedTextField(
                                        value = digit,
                                        onValueChange = { newValue ->
                                            verificationError = null
                                            val digitsOnly = newValue.filter { it.isDigit() }
                                            if (digitsOnly.isNotEmpty()) {
                                                val char = digitsOnly.takeLast(1)
                                                viewModel.updateOtpDigit(index, char)
                                                if (index < 5) {
                                                    focusRequesters[index + 1].requestFocus()
                                                }
                                            } else if (newValue.isEmpty()) {
                                                viewModel.updateOtpDigit(index, "")
                                                if (index > 0) {
                                                    focusRequesters[index - 1].requestFocus()
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .size(width = 46.dp, height = 56.dp)
                                            .focusRequester(focusRequesters[index]),
                                        textStyle = LocalTextStyle.current.copy(
                                            textAlign = TextAlign.Center,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextDarkBrown
                                        ),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = AccentOrangeRed,
                                            unfocusedBorderColor = if (isBoxFilled) AccentOrangeRed.copy(alpha = 0.5f) else CardBorderNeutral,
                                            focusedContainerColor = SheetOffWhite,
                                            unfocusedContainerColor = SheetOffWhite
                                        )
                                    )
                                }
                            }

                            if (displayError != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = displayError,
                                    color = if (displayError.contains("Notice", ignoreCase = true) || displayError.contains("Verification", ignoreCase = true) || displayError.contains("Code", ignoreCase = true)) AccentOrangeRed else StatusCancelled,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = CardBorderNeutral, thickness = 1.dp)
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (countdown > 0) {
                                        "Resend available in 0:${countdown.toString().padStart(2, '0')}"
                                    } else {
                                        "Didn't receive code?"
                                    },
                                    fontSize = 12.sp,
                                    color = MutedTextGray
                                )

                                TextButton(
                                    onClick = {
                                        if (countdown == 0 && activity != null) {
                                            verificationError = null
                                            viewModel.sendOtp(
                                                activity = activity,
                                                phoneNumber = formattedPhone,
                                                onCodeSent = {
                                                    verificationError = null
                                                    Toast.makeText(context, "New OTP sent!", Toast.LENGTH_SHORT).show()
                                                },
                                                onAutoVerified = { verificationError = null },
                                                onError = { err -> verificationError = err }
                                            )
                                        }
                                    },
                                    enabled = countdown == 0
                                ) {
                                    Text(
                                        text = "Resend Code",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (countdown == 0) AccentOrangeRed else MutedTextGray
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}