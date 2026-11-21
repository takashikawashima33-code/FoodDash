package com.fooddash.app.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fooddash.app.model.MenuItem
import com.fooddash.app.screens.common.BottomTab
import com.fooddash.app.screens.common.FoodDashBottomBar
import com.fooddash.app.viewmodel.CartViewModel
import com.fooddash.app.viewmodel.MenuViewModel
import kotlinx.coroutines.delay
import java.util.Locale

private val HeaderYellow = Color(0xFFF5CB58)
private val AccentOrangeRed = Color(0xFFE95322)
private val TextDarkBrown = Color(0xFF391713)
private val SheetOffWhite = Color(0xFFF8F8F8)
private val MutedTextGray = Color(0xFF6B6B6B)
private val CardBorderNeutral = Color(0xFFECE6E0)
private val SoftCreamBadge = Color(0xFFFFF3E0)

enum class SortOption(val label: String) {
    NONE("Default"),
    PRICE_LOW_HIGH("Price: Low to High"),
    PRICE_HIGH_LOW("Price: High to Low"),
    RATING("Rating")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuListScreen(
    menuViewModel: MenuViewModel,
    cartViewModel: CartViewModel,
    onBack: () -> Unit,
    onItemClick: (MenuItem) -> Unit,
    onTabSelected: (BottomTab) -> Unit
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var sortOption by remember { mutableStateOf(SortOption.NONE) }
    var isRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            menuViewModel.refresh()
            delay(600)
            isRefreshing = false
        }
    }

    val displayedItems = remember(menuViewModel.filteredItems, sortOption) {
        when (sortOption) {
            SortOption.PRICE_LOW_HIGH -> menuViewModel.filteredItems.sortedBy { it.price }
            SortOption.PRICE_HIGH_LOW -> menuViewModel.filteredItems.sortedByDescending { it.price }
            SortOption.RATING -> menuViewModel.filteredItems.sortedByDescending { it.rating }
            SortOption.NONE -> menuViewModel.filteredItems
        }
    }

    Scaffold(
        containerColor = SheetOffWhite,
        bottomBar = {
            FoodDashBottomBar(
                current = BottomTab.HOME,
                cartBadgeCount = cartViewModel.itemCount,
                onTabSelected = onTabSelected
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SheetOffWhite)
                .padding(bottom = padding.calculateBottomPadding())
        ) {
            // ── Warm Yellow Top Header ─────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HeaderYellow)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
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

                Column {
                    Text(
                        text = "All Items",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = TextDarkBrown
                    )
                    Text(
                        text = "${displayedItems.size} items available",
                        fontSize = 11.sp,
                        color = TextDarkBrown.copy(alpha = 0.75f)
                    )
                }
            }

            // ── Curved Off-White Content Sheet ─────────────────────────────
            Surface(
                color = SheetOffWhite,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = { isRefreshing = true },
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .animateContentSize()
                    ) {
                        Spacer(Modifier.height(16.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        ) {
                            OutlinedTextField(
                                value = menuViewModel.searchQuery,
                                onValueChange = { menuViewModel.searchQuery = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(
                                        4.dp,
                                        RoundedCornerShape(16.dp),
                                        spotColor = Color.Black.copy(alpha = 0.05f)
                                    ),
                                placeholder = {
                                    Text(
                                        "Search for food, drinks, etc.",
                                        fontSize = 13.sp,
                                        color = MutedTextGray
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Search,
                                        contentDescription = null,
                                        tint = AccentOrangeRed
                                    )
                                },
                                trailingIcon = {
                                    if (menuViewModel.searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { menuViewModel.searchQuery = "" }) {
                                            Icon(
                                                Icons.Filled.Close,
                                                contentDescription = "Clear search",
                                                tint = MutedTextGray
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White,
                                    focusedBorderColor = AccentOrangeRed,
                                    unfocusedBorderColor = CardBorderNeutral,
                                    focusedTextColor = TextDarkBrown,
                                    unfocusedTextColor = TextDarkBrown
                                )
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box {
                                OutlinedButton(
                                    onClick = { sortMenuExpanded = true },
                                    shape = RoundedCornerShape(50.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color.White,
                                        contentColor = TextDarkBrown
                                    ),
                                    border = BorderStroke(1.dp, CardBorderNeutral)
                                ) {
                                    Icon(
                                        Icons.Filled.SwapVert,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = AccentOrangeRed
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (sortOption != SortOption.NONE) sortOption.label else "Sort",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                DropdownMenu(
                                    expanded = sortMenuExpanded,
                                    onDismissRequest = { sortMenuExpanded = false }
                                ) {
                                    SortOption.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option.label, fontWeight = FontWeight.Medium) },
                                            onClick = {
                                                sortOption = option
                                                sortMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        if (menuViewModel.isLoading && !isRefreshing) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = AccentOrangeRed)
                            }
                        } else if (displayedItems.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No items found.",
                                    color = MutedTextGray,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(displayedItems, key = { it.id }) { item ->
                                    val cartItem = cartViewModel.items.find { it.menuItem.id == item.id }
                                    val cartQuantity = cartItem?.quantity ?: 0

                                    StyledMenuItemCard(
                                        item = item,
                                        quantity = cartQuantity,
                                        onAddClick = { cartViewModel.addToCart(item, 1, "") },
                                        onIncrement = {
                                            if (cartItem != null) cartViewModel.incrementQuantity(cartItem)
                                            else cartViewModel.addToCart(item, 1, "")
                                        },
                                        onDecrement = {
                                            if (cartItem != null) cartViewModel.decrementQuantity(cartItem)
                                        },
                                        onClick = { onItemClick(item) }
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
private fun StyledMenuItemCard(
    item: MenuItem,
    quantity: Int,
    onAddClick: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onClick: () -> Unit
) {
    val isAvailable = item.available && !item.soldOut

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorderNeutral),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = isAvailable, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SoftCreamBadge),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = item.imageUrl.ifBlank { "https://via.placeholder.com/150" },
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
                        Text(
                            text = if (item.soldOut) "SOLD OUT" else "UNAVAILABLE",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isAvailable) TextDarkBrown else MutedTextGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "₱${String.format(Locale.US, "%.2f", item.price)}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isAvailable) AccentOrangeRed else MutedTextGray
                    )

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isAvailable) Color(0xFFE8F5E9) else Color(0xFFFFEBEE)
                    ) {
                        Text(
                            text = if (isAvailable) "In Stock" else "Sold Out",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isAvailable) Color(0xFF2E7D32) else Color(0xFFC62828),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (isAvailable) {
                if (quantity == 0) {
                    Button(
                        onClick = onAddClick,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentOrangeRed),
                        shape = RoundedCornerShape(50.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
                    ) {
                        Text(
                            "Add",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = SoftCreamBadge,
                        border = BorderStroke(1.dp, AccentOrangeRed.copy(alpha = 0.35f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            IconButton(onClick = onDecrement, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    Icons.Filled.Remove,
                                    contentDescription = "Decrease",
                                    tint = AccentOrangeRed,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = "$quantity",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = TextDarkBrown,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(onClick = onIncrement, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = "Increase",
                                    tint = AccentOrangeRed,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}