package com.fooddash.app.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.fooddash.app.viewmodel.PaymentViewModel

private val HeaderYellow      = Color(0xFFF5CB58)
private val AccentOrangeRed   = Color(0xFFE95322)
private val TextDarkBrown     = Color(0xFF391713)
private val SheetOffWhite     = Color(0xFFF8F8F8)
private val MutedTextGray     = Color(0xFF6B6B6B)
private val CardBorderNeutral = Color(0xFFECE6E0)

private fun sanitizePlusSixThreeSubscriber(raw: String): String {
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

@Composable
fun PaymentGcashScreen(
    orderTotal: String,
    viewModel: PaymentViewModel,
    onBack: () -> Unit,
    onProceedToOtp: (String) -> Unit
) {
    val context = LocalContext.current
    var phoneInput by remember { mutableStateOf("") }

    val digitsOnly = phoneInput
    val isValidPhone = digitsOnly.length == 10 && digitsOnly.startsWith("9")
    val fullPhoneNumber = "+63$digitsOnly"

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.updateGcashNumber(digitsOnly)
        onProceedToOtp(fullPhoneNumber)
    }

    Scaffold(
        containerColor = SheetOffWhite,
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
                            val hasPermission = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.SEND_SMS
                            ) == PackageManager.PERMISSION_GRANTED

                            if (!hasPermission) {
                                smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                            } else {
                                viewModel.updateGcashNumber(digitsOnly)
                                onProceedToOtp(fullPhoneNumber)
                            }
                        },
                        enabled = isValidPhone,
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
                            text = "Send OTP Code",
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
            // ── Header ────────────────────────────────────────────────────────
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
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "GCash Payment",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDarkBrown
                )
            }

            // ── Content ───────────────────────────────────────────────────────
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
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OrderSummaryCard(totalAmount = orderTotal)

                    // GCash Express Checkout Hero Banner (Clean Warm Styling)
                    GcashExpressHeroCard()

                    // Payment Steps Explanation
                    GcashPaymentStepsCard()

                    // Phone number input
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardBorderNeutral),
                        shadowElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp)
                        ) {
                            Text(
                                text = "GCash Mobile Number",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDarkBrown
                            )
                            Spacer(Modifier.height(8.dp))

                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = { raw ->
                                    val sanitized = sanitizePlusSixThreeSubscriber(raw)
                                    phoneInput = sanitized
                                    viewModel.updateGcashNumber(sanitized)
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = TextStyle(
                                    color = TextDarkBrown,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                placeholder = {
                                    Text(
                                        text = "9XX XXX XXXX",
                                        fontSize = 14.sp,
                                        color = MutedTextGray.copy(alpha = 0.7f)
                                    )
                                },
                                leadingIcon = {
                                    Text(
                                        text = "+63",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AccentOrangeRed,
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Phone
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = SheetOffWhite,
                                    unfocusedContainerColor = SheetOffWhite,
                                    focusedBorderColor = AccentOrangeRed,
                                    unfocusedBorderColor = CardBorderNeutral
                                )
                            )

                            Spacer(Modifier.height(8.dp))

                            if (isValidPhone) {
                                Text(
                                    text = "Will verify: $fullPhoneNumber",
                                    fontSize = 12.sp,
                                    color = AccentOrangeRed,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = AccentOrangeRed,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Enter 10 digits starting with 9 (no leading 0)",
                                        fontSize = 11.sp,
                                        color = MutedTextGray
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun GcashExpressHeroCard() {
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFE3F2FD),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "G",
                            color = Color(0xFF1565C0),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp
                        )
                    }
                }

                Column {
                    Text(
                        text = "GCash Express Checkout ⚡",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDarkBrown
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Pay seamlessly directly from your GCash wallet.",
                        fontSize = 12.sp,
                        color = MutedTextGray
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = CardBorderNeutral, thickness = 1.dp)
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = AccentOrangeRed,
                        modifier = Modifier.size(13.dp)
                    )
                    Text("Encrypted", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextDarkBrown)
                }
                Text("•", fontSize = 11.sp, color = MutedTextGray)
                Text("⚡ Instant OTP", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextDarkBrown)
                Text("•", fontSize = 11.sp, color = MutedTextGray)
                Text("🛡️ ₱0 Convenience Fee", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextDarkBrown)
            }
        }
    }
}

@Composable
private fun GcashPaymentStepsCard() {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorderNeutral),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "How to Pay via GCash:",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = TextDarkBrown
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFFFF3E0),
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("1", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = AccentOrangeRed)
                    }
                }
                Text("Enter your 10-digit GCash mobile number below.", fontSize = 12.sp, color = MutedTextGray)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFFFF3E0),
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("2", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = AccentOrangeRed)
                    }
                }
                Text("Enter the 6-digit verification code sent to your SMS.", fontSize = 12.sp, color = MutedTextGray)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFFFF3E0),
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("3", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = AccentOrangeRed)
                    }
                }
                Text("Payment approved & order confirmed immediately!", fontSize = 12.sp, color = MutedTextGray)
            }
        }
    }
}