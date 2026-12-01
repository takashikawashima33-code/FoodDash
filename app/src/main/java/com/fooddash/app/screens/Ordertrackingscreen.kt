package com.fooddash.app.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.ui.theme.*
import com.fooddash.app.viewmodel.OrderTrackingViewModel
import java.util.Locale

private val statusSteps = listOf("Order Placed", "Preparing", "Ready For Pickup", "Completed")

@Composable
private fun WavingDotsIndicator(
    modifier: Modifier = Modifier,
    dotSize: Dp = 6.dp,
    dotColor: Color = Color.White,
    dotCount: Int = 3
) {
    val infiniteTransition = rememberInfiniteTransition(label = "waving_dots")

    val offsets = List(dotCount) { index ->
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = -7f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 380,
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(index * 130)
            ),
            label = "dot_offset_$index"
        )
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        offsets.forEach { offset ->
            Box(
                modifier = Modifier
                    .offset(y = offset.value.dp)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}

private fun getEstimatedPickupTime(status: String, defaultLabel: String): String {
    val norm = status.trim().lowercase(Locale.ROOT).replace("_", " ")
    return when {
        norm.contains("ready") -> "Pickup your Order"
        norm.contains("preparing") || norm.contains("in progress") -> "10 mins"
        norm.contains("placed") || norm.contains("pending") -> "15 mins"
        norm.contains("completed") || norm.contains("delivered") -> "Completed"
        else -> defaultLabel.ifBlank { "15 mins" }
            .replace("ASAP (15-20 mins)", "15 mins")
            .replace("15-20 mins", "15 mins")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderTrackingScreen(
    orderId: String,
    viewModel: OrderTrackingViewModel,
    onBack: () -> Unit,
    onRateOrder: () -> Unit,
    onShowPickupQr: (String) -> Unit = {}
) {
    LaunchedEffect(orderId) { viewModel.track(orderId) }
    val order = viewModel.order

    // FIXED: Consistent ID formatting matching admin and payment success screens (#ORD-XXXXXX or full uppercase ID)
    val displayId = if (orderId.startsWith("ORD-", ignoreCase = true)) {
        "#${orderId.uppercase()}"
    } else if (orderId.length >= 6) {
        "#ORD-${orderId.takeLast(6).uppercase()}"
    } else {
        "#${orderId.uppercase()}"
    }

    Scaffold(
        containerColor = Cream10,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Order $displayId",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = Brown90
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Brown90
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Cream10
                )
            )
        }
    ) { padding ->
        if (viewModel.isLoading || order == null) {
            Box(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (viewModel.isLoading) {
                    CircularProgressIndicator(color = Orange60)
                } else {
                    Text("Couldn't find this order.", color = Brown50, fontSize = 14.sp)
                }
            }
            return@Scaffold
        }

        val currentStatus = order.displayStatus
        val pickupTimeDisplay = getEstimatedPickupTime(currentStatus, order.pickupTimeLabel)

        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Estimated Pickup Banner
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Orange60,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Timer,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(
                            text = if (pickupTimeDisplay == "Pickup your Order" || pickupTimeDisplay == "Completed") "Order Status" else "Estimated Pickup Time",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = pickupTimeDisplay,
                                fontSize = if (pickupTimeDisplay.length > 15) 18.sp else 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            if (pickupTimeDisplay != "Pickup your Order" && pickupTimeDisplay != "Completed") {
                                WavingDotsIndicator()
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Vendor Info Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Cream20),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Restaurant,
                            contentDescription = null,
                            tint = Orange60,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "FoodDash Campus Kitchen",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Brown90
                        )
                        Text(
                            text = "Main Student Center",
                            fontSize = 12.sp,
                            color = Brown50
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = Cream20,
                        modifier = Modifier.size(38.dp)
                    ) {
                        IconButton(onClick = { /* Contact Vendor */ }) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = "Call vendor",
                                tint = Orange60,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // Order Status Timeline
            Text(
                text = "Order Status",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Brown90
            )

            Spacer(Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    val currentStepIndex = statusSteps.indexOf(order.status).let { if (it < 0) 0 else it }

                    statusSteps.forEachIndexed { index, step ->
                        val isDone = index <= currentStepIndex
                        val isCurrent = index == currentStepIndex

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = when {
                                    isDone -> Orange60
                                    else -> Cream20
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isDone) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.width(14.dp))

                            Text(
                                text = step,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 14.sp,
                                color = if (isDone) Brown90 else Brown50,
                                modifier = Modifier.weight(1f)
                            )

                            if (isCurrent) {
                                val infinitePulse = rememberInfiniteTransition(label = "current_step_pulse")
                                val stepScale by infinitePulse.animateFloat(
                                    initialValue = 0.95f,
                                    targetValue = 1.05f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(800, easing = FastOutSlowInEasing),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "step_scale"
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFFFF3E0),
                                    modifier = Modifier.scale(stepScale)
                                ) {
                                    Text(
                                        text = "In Progress",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFE65100),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        if (index != statusSteps.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .padding(start = 11.dp)
                                    .width(2.dp)
                                    .height(26.dp)
                                    .background(if (index < currentStepIndex) Orange60 else CreamBorder)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Show Pickup Pass QR Code Button (Step 11 Consumer Algorithm)
            Button(
                onClick = { onShowPickupQr(order.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Orange60)
            ) {
                Icon(
                    imageVector = Icons.Filled.QrCode2,
                    contentDescription = "Pickup QR Code",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Show Pickup QR Code 📱",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(Modifier.height(16.dp))

            // Action Button for Completed Orders
            if (order.status.equals("Completed", ignoreCase = true)) {
                Button(
                    onClick = onRateOrder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Orange60)
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Rate Your Order",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}