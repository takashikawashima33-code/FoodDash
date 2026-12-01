package com.fooddash.app.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

// ── FoodDash Warm Theme Colors ───────────────────────────────────────────────
private val BrandOrange = Color(0xFFF4820A)
private val AccentOrangeRed = Color(0xFFE95322)
private val HeaderYellow = Color(0xFFF5CB58)
private val TextDarkBrown = Color(0xFF391713)
private val SheetOffWhite = Color(0xFFFAF6F2)
private val MutedTextGray = Color(0xFF6B6B6B)
private val CardBorderNeutral = Color(0xFFECE6E0)
private val SoftCreamBadge = Color(0xFFFFF3E0)

/**
 * Generates a pure ZXing QR Code Bitmap from an order ID / pickup string.
 */
fun generatePickupQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
    if (content.isBlank()) return null
    return try {
        val writer = QRCodeWriter()
        val bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val width = bitMatrix.width
        val height = bitMatrix.height
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (x in 0 until width) {
            for (y in 0 until height) {
                bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE)
            }
        }
        bitmap
    } catch (_: Exception) {
        null
    }
}

/**
 * Consumer Algorithm - Step 11: Present the QR Code and pick up the order.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderPickupQrScreen(
    orderId: String = "ORD-871D134F",
    orderStatus: String = "Ready for Pickup",
    canteenLocation: String = "Main Student Center Canteen (Counter 2)",
    onBack: () -> Unit = {}
) {
    val formattedOrderId = if (orderId.startsWith("ORD-", ignoreCase = true)) {
        "#${orderId.uppercase()}"
    } else {
        "#ORD-${orderId.uppercase()}"
    }

    // Generate QR Code bitmap from the order ID / pickup code string
    val qrBitmap = remember(orderId) { generatePickupQrBitmap(orderId) }

    val isReady = orderStatus.contains("Ready", ignoreCase = true)
    val statusBgColor = if (isReady) Color(0xFFE8F5E9) else SoftCreamBadge
    val statusTextColor = if (isReady) Color(0xFF2E7D32) else AccentOrangeRed

    Scaffold(
        containerColor = HeaderYellow,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Claim Order",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = TextDarkBrown
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextDarkBrown
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = HeaderYellow
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(HeaderYellow)
                .padding(paddingValues)
        ) {
            Surface(
                color = SheetOffWhite,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // ── Header Order Info ──
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Order Pickup Pass",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextDarkBrown
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formattedOrderId,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentOrangeRed
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        // Status Chip
                        Surface(
                            shape = RoundedCornerShape(50.dp),
                            color = statusBgColor,
                            border = BorderStroke(1.dp, statusTextColor.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(statusTextColor)
                                )
                                Text(
                                    text = orderStatus,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = statusTextColor
                                )
                            }
                        }
                    }

                    // ── QR Code Card ──
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardBorderNeutral),
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (qrBitmap != null) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, CardBorderNeutral),
                                    modifier = Modifier.size(220.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            bitmap = qrBitmap.asImageBitmap(),
                                            contentDescription = "Order Pickup QR Code",
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(220.dp)
                                        .background(SoftCreamBadge, RoundedCornerShape(16.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QrCode2,
                                        contentDescription = null,
                                        tint = AccentOrangeRed,
                                        modifier = Modifier.size(80.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = "Scan Code at Counter",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDarkBrown
                            )
                        }
                    }

                    // ── Canteen Pickup Location Card ──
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
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Storefront,
                                        contentDescription = "Canteen Location",
                                        tint = AccentOrangeRed,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "FoodDash Campus Kitchen",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextDarkBrown
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = canteenLocation,
                                    fontSize = 12.sp,
                                    color = MutedTextGray
                                )
                            }
                        }
                    }

                    // ── Reminder Banner ──
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SoftCreamBadge,
                        border = BorderStroke(1.dp, BrandOrange.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = AccentOrangeRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Please present this QR code to the campus canteen staff at the pickup counter to claim your order.",
                                fontSize = 12.sp,
                                color = TextDarkBrown,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}