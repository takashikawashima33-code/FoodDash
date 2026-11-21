package com.fooddash.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.ui.theme.*
import com.fooddash.app.viewmodel.CartViewModel
import com.fooddash.app.viewmodel.CheckoutStatus
import com.fooddash.app.viewmodel.CheckoutViewModel
import com.fooddash.app.viewmodel.PaymentMethod

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutScreen(
    cartViewModel: CartViewModel,
    checkoutViewModel: CheckoutViewModel,
    onBack: () -> Unit,
    onProceedToPayment: () -> Unit
) {
    var pickupMenuExpanded by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    Scaffold(
        containerColor = Cream10,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Checkout",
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
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Cream10)
            )
        },
        bottomBar = {
            Surface(
                color = Color.White,
                shadowElevation = 12.dp,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    checkoutViewModel.errorMessage?.let { error ->
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    Button(
                        onClick = {
                            checkoutViewModel.prepareOrderDetails(
                                cartItems = cartViewModel.items,
                                subtotal = cartViewModel.subtotal,
                                total = cartViewModel.total
                            )
                            onProceedToPayment()
                        },
                        enabled = checkoutViewModel.status != CheckoutStatus.PLACING_ORDER && cartViewModel.items.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Orange60,
                            disabledContainerColor = CreamBorder
                        )
                    ) {
                        if (checkoutViewModel.status == CheckoutStatus.PLACING_ORDER) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = Color.White
                            )
                        } else {
                            Text(
                                text = "Proceed to Payment \u2014 \u20b1${cartViewModel.total.toInt()}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Order Summary Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Order Summary",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Brown90
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    cartViewModel.items.forEach { cartItem ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${cartItem.menuItem.name} x${cartItem.quantity}",
                                fontSize = 14.sp,
                                color = Brown90
                            )
                            Text(
                                text = "\u20b1${cartItem.lineTotal.toInt()}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Brown90
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = Cream20
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Total",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Brown90
                        )
                        Text(
                            text = "\u20b1${cartViewModel.total.toInt()}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Orange60
                        )
                    }
                }
            }

            // Pickup Time Selection Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Pickup Time",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Brown90
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    ExposedDropdownMenuBox(
                        expanded = pickupMenuExpanded,
                        onExpandedChange = { pickupMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = checkoutViewModel.selectedPickupTime,
                            onValueChange = {},
                            readOnly = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = Orange60
                                )
                            },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = pickupMenuExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Cream10,
                                unfocusedContainerColor = Cream10,
                                focusedBorderColor = Orange60,
                                unfocusedBorderColor = CreamBorder
                            )
                        )

                        ExposedDropdownMenu(
                            expanded = pickupMenuExpanded,
                            onDismissRequest = { pickupMenuExpanded = false }
                        ) {
                            checkoutViewModel.pickupTimeOptions.forEach { slot ->
                                DropdownMenuItem(
                                    text = { Text(slot, color = Brown90) },
                                    onClick = {
                                        checkoutViewModel.selectedPickupTime = slot
                                        pickupMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Payment Method Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Payment Method",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Brown90
                    )
                    Text(
                        text = "Online payment only \u2014 pickup only, no delivery.",
                        fontSize = 12.sp,
                        color = Brown50
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    PaymentOptionRow(
                        label = "GCash",
                        icon = Icons.Filled.AccountBalanceWallet,
                        selected = checkoutViewModel.selectedPaymentMethod == PaymentMethod.GCASH,
                        onSelect = { checkoutViewModel.onPaymentMethodSelected(PaymentMethod.GCASH) }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    PaymentOptionRow(
                        label = "Credit Card",
                        icon = Icons.Filled.CreditCard,
                        selected = checkoutViewModel.selectedPaymentMethod == PaymentMethod.CREDIT_CARD,
                        onSelect = { checkoutViewModel.onPaymentMethodSelected(PaymentMethod.CREDIT_CARD) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PaymentOptionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val borderColor = if (selected) Orange60 else CreamBorder
    val backgroundColor = if (selected) Orange60.copy(alpha = 0.08f) else Cream10

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.5.dp, borderColor, RoundedCornerShape(16.dp))
            .selectable(selected = selected, onClick = onSelect),
        color = backgroundColor
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = onSelect,
                colors = RadioButtonDefaults.colors(selectedColor = Orange60)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Orange60 else Brown50,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Brown90
            )
        }
    }
}