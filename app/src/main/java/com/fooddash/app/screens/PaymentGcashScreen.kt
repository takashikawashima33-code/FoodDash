package com.fooddash.app.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.viewmodel.PaymentViewModel

private val HeaderYellow      = Color(0xFFF5CB58)
private val AccentOrangeRed   = Color(0xFFE95322)
private val TextDarkBrown     = Color(0xFF391713)
private val SheetOffWhite     = Color(0xFFF8F8F8)
private val MutedTextGray     = Color(0xFF6B6B6B)
private val CardBorderNeutral = Color(0xFFECE6E0)
private val SoftCreamBadge    = Color(0xFFFFF3E0)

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
    var phoneInput by remember { mutableStateOf("") }

    val digitsOnly = phoneInput
    val isValidPhone = digitsOnly.length == 10 && digitsOnly.startsWith("9")
    val fullPhoneNumber = "+63$digitsOnly"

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
                            viewModel.updateGcashNumber(digitsOnly)
                            onProceedToOtp(fullPhoneNumber)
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
                        .padding(horizontal = 22.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OrderSummaryCard(totalAmount = orderTotal)

                    // GCash QR Code Card
                    GcashQrCodeCard(totalAmount = orderTotal)

                    // GCash info card
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardBorderNeutral),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = SoftCreamBadge,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.PhoneAndroid,
                                        contentDescription = "GCash",
                                        tint = AccentOrangeRed,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "GCash Wallet",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextDarkBrown
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Enter your GCash-registered mobile number to receive a verification code.",
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = MutedTextGray
                                )
                            }
                        }
                    }

                    // Phone number input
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
                                text = "GCash Mobile Number",
                                fontSize = 14.sp,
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
                                    fontSize = 11.sp,
                                    color = AccentOrangeRed,
                                    fontWeight = FontWeight.Medium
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
                }
            }
        }
    }
}

@Composable
private fun GcashQrCodeCard(totalAmount: String) {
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
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF007DFE),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("G", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
                Text(
                    text = "Scan to Pay via GCash",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDarkBrown
                )
            }

            Spacer(Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFF8F9FA),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.size(180.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val canvasWidth = size.width
                        val cellSize = canvasWidth / 21

                        fun drawFinderPattern(startX: Int, startY: Int) {
                            val x = startX * cellSize
                            val y = startY * cellSize
                            val sizeBox = 7 * cellSize
                            drawRect(
                                color = Color(0xFF1A202C),
                                topLeft = Offset(x, y),
                                size = Size(sizeBox, sizeBox)
                            )
                            drawRect(
                                color = Color(0xFFF8F9FA),
                                topLeft = Offset(x + cellSize, y + cellSize),
                                size = Size(sizeBox - 2 * cellSize, sizeBox - 2 * cellSize)
                            )
                            drawRect(
                                color = Color(0xFF007DFE),
                                topLeft = Offset(x + 2 * cellSize, y + 2 * cellSize),
                                size = Size(sizeBox - 4 * cellSize, sizeBox - 4 * cellSize)
                            )
                        }

                        drawFinderPattern(0, 0)
                        drawFinderPattern(14, 0)
                        drawFinderPattern(0, 14)

                        val paintColor = Color(0xFF2D3748)
                        for (i in 0 until 21) {
                            for (j in 0 until 21) {
                                val inTopLeft = i < 8 && j < 8
                                val inTopRight = i > 12 && j < 8
                                val inBottomLeft = i < 8 && j > 12
                                if (!inTopLeft && !inTopRight && !inBottomLeft) {
                                    if ((i + j) % 3 == 0 || (i * j) % 5 == 1) {
                                        drawRect(
                                            color = if ((i + j) % 7 == 0) Color(0xFF007DFE) else paintColor,
                                            topLeft = Offset(i * cellSize + 2f, j * cellSize + 2f),
                                            size = Size(cellSize - 3f, cellSize - 3f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF007DFE),
                        modifier = Modifier.size(36.dp),
                        shadowElevation = 4.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "GC",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = "FoodDash Campus Kitchen",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = TextDarkBrown
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Account: 0917-123-4567  •  Amount: $totalAmount",
                fontSize = 12.sp,
                color = MutedTextGray,
                textAlign = TextAlign.Center
            )
        }
    }
}