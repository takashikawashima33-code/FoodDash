package com.fooddash.app.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.fooddash.app.model.MenuItem
import com.fooddash.app.viewmodel.CartViewModel
import com.fooddash.app.viewmodel.FavoritesViewModel
import java.util.Locale

private val HeaderYellow = Color(0xFFF5CB58)
private val AccentOrangeRed = Color(0xFFE95322)
private val TextDarkBrown = Color(0xFF391713)
private val SheetOffWhite = Color(0xFFF8F8F8)
private val MutedTextGray = Color(0xFF6B6B6B)
private val DividerWarm = Color(0xFFF2D8C8)
private val SoftCreamBadge = Color(0xFFFFF3E0)

private enum class RiceOption(val label: String, val extraPrice: Double) {
    NONE("No Extra Rice", 0.0),
    RICE("Rice", 15.0),
    FRIED_RICE("Fried Rice", 20.0)
}

@Composable
fun FoodDetailsScreen(
    item: MenuItem,
    cartViewModel: CartViewModel,
    favoritesViewModel: FavoritesViewModel,
    onBack: () -> Unit,
    onAddedToCart: () -> Unit
) {
    val context = LocalContext.current
    val isFavorite = favoritesViewModel.isFavorite(item.id)
    val maxStock = item.servingsAvailable ?: item.stock ?: 0
    val isAvailable = item.inStock && maxStock > 0

    val supportsRiceAddon = remember(item.category) {
        item.category.equals("Meals", ignoreCase = true) ||
                item.category.equals("Vegan", ignoreCase = true)
    }

    var quantity by remember { mutableIntStateOf(1) }
    var selectedRice by remember { mutableStateOf(RiceOption.NONE) }
    var specialRequest by remember { mutableStateOf("") }

    LaunchedEffect(maxStock) {
        if (maxStock > 0 && quantity > maxStock) {
            quantity = maxStock
        }
    }

    LaunchedEffect(supportsRiceAddon) {
        if (!supportsRiceAddon) {
            selectedRice = RiceOption.NONE
        }
    }

    val activeRiceAddon = if (supportsRiceAddon) selectedRice else RiceOption.NONE
    val unitPrice = item.price + activeRiceAddon.extraPrice
    val totalPrice = unitPrice * quantity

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
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Button(
                        onClick = {
                            val trimmedNote = specialRequest.trim()
                            val combinedNote = if (activeRiceAddon != RiceOption.NONE) {
                                val addonTag = "Add-on: ${activeRiceAddon.label}"
                                if (trimmedNote.isBlank()) addonTag else "$addonTag | $trimmedNote"
                            } else {
                                trimmedNote
                            }
                            val pricedItem = item.copy(price = unitPrice)
                            cartViewModel.addToCart(pricedItem, quantity, combinedNote)
                            onAddedToCart()
                        },
                        enabled = isAvailable,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentOrangeRed,
                            disabledContainerColor = Color.Gray
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ShoppingBag,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isAvailable) "Add to Cart - ₱${totalPrice.toInt()}" else "Sold Out",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(HeaderYellow)
                .padding(bottom = padding.calculateBottomPadding())
        ) {
            // ── Warm Yellow Top Header ─────────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Back",
                            tint = AccentOrangeRed,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable { onBack() }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = item.name,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDarkBrown,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .background(AccentOrangeRed, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(AccentOrangeRed)
                                .clickable { favoritesViewModel.toggleFavorite(item.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 32.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = AccentOrangeRed,
                        shape = RoundedCornerShape(50.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.1f", item.rating),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = HeaderYellow,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }

                    Text(
                        text = if (isAvailable) "$maxStock servings left" else "Sold Out",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isAvailable) TextDarkBrown else Color(0xFFC62828)
                    )
                }
            }

            // ── Curved Off-White Content Sheet ─────────────────────────────
            Surface(
                color = SheetOffWhite,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 22.dp)
                ) {
                    // Hero Food Image
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(215.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0xFFEDEDED))
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(item.imageUrl.ifBlank { "https://via.placeholder.com/400" })
                                .crossfade(false)
                                .allowHardware(false)
                                .build(),
                            contentDescription = item.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )

                        if (!isAvailable) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.5f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = AccentOrangeRed
                                ) {
                                    Text(
                                        text = "SOLD OUT",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Price & Quantity Stepper Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "₱${totalPrice.toInt()}",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AccentOrangeRed
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val canDecrease = isAvailable && quantity > 1
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (canDecrease) AccentOrangeRed else AccentOrangeRed.copy(alpha = 0.4f)
                                    )
                                    .clickable(enabled = canDecrease) { quantity-- },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Remove,
                                    contentDescription = "Decrease",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Text(
                                text = quantity.toString(),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDarkBrown,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )

                            val canIncrease = isAvailable && quantity < maxStock
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (canIncrease) AccentOrangeRed else Color.Gray.copy(alpha = 0.5f)
                                    )
                                    .clickable(enabled = canIncrease) { quantity++ },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Increase",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = DividerWarm, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(16.dp))

                    // Item Title & Description
                    Text(
                        text = item.name,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDarkBrown
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.description.ifBlank { "No description available." },
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = MutedTextGray
                    )

                    // Additional Rice / Fried Rice (Meals & Vegan only)
                    if (supportsRiceAddon) {
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "Additional Rice",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDarkBrown,
                            modifier = Modifier.padding(start = 2.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            RiceOption.entries.forEach { option ->
                                val isSelected = selectedRice == option
                                val priceLabel = if (option.extraPrice <= 0.0) {
                                    "Free"
                                } else {
                                    "+₱${option.extraPrice.toInt()}"
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) SoftCreamBadge else Color.White,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) AccentOrangeRed else DividerWarm
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(enabled = isAvailable) {
                                            selectedRice = option
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            RadioButton(
                                                selected = isSelected,
                                                onClick = if (isAvailable) {
                                                    { selectedRice = option }
                                                } else null,
                                                enabled = isAvailable,
                                                colors = RadioButtonDefaults.colors(
                                                    selectedColor = AccentOrangeRed,
                                                    unselectedColor = MutedTextGray
                                                )
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = option.label,
                                                fontSize = 14.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = TextDarkBrown
                                            )
                                        }

                                        Text(
                                            text = priceLabel,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) AccentOrangeRed else MutedTextGray
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Special Request Field
                    Text(
                        text = "Special Request",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDarkBrown,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = specialRequest,
                        onValueChange = { specialRequest = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp),
                        textStyle = TextStyle(color = TextDarkBrown, fontSize = 13.sp),
                        placeholder = {
                            Text(
                                text = "e.g. No onions, extra rice",
                                fontSize = 13.sp,
                                color = MutedTextGray
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = AccentOrangeRed,
                            unfocusedBorderColor = DividerWarm
                        )
                    )

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}