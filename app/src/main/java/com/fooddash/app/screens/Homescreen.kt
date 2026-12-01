package com.fooddash.app.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fooddash.app.R
import com.fooddash.app.model.MenuItem
import com.fooddash.app.screens.common.BottomTab
import com.fooddash.app.screens.common.FoodDashBottomBar
import com.fooddash.app.viewmodel.CartViewModel
import com.fooddash.app.viewmodel.MenuViewModel
import com.fooddash.app.viewmodel.SortOption
import kotlinx.coroutines.delay
import java.util.Locale

private val BrandOrange      = Color(0xFFF4820A)
private val BrandOrangeLight = Color(0xFFFFB347)

private data class CategoryChip(val label: String, val icon: ImageVector)

private val categories = listOf(
    CategoryChip("Snacks",  Icons.Filled.Fastfood),
    CategoryChip("Meals",   Icons.Filled.Restaurant),
    CategoryChip("Vegan",   Icons.Filled.Eco),
    CategoryChip("Dessert", Icons.Filled.Icecream),
    CategoryChip("Drinks",  Icons.Filled.LocalCafe)
)

private fun greeting(): Pair<String, String> {
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> "Good Morning"   to "Rise And Shine! It's Breakfast Time"
        hour < 17 -> "Good Afternoon" to "What would you like for lunch?"
        else      -> "Good Evening"   to "Time for a delicious dinner!"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    menuViewModel: MenuViewModel,
    cartViewModel: CartViewModel,
    // ── FIX 1: onCategorySelected now carries the category string so "View All"
    //           can tell the caller to pre-select "Snacks".
    onCategorySelected: (String?) -> Unit,
    onItemClick: (MenuItem) -> Unit,
    onTabSelected: (BottomTab) -> Unit,
    onNotificationsClick: () -> Unit,
    onChatbotClick: () -> Unit
) {
    var isRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            menuViewModel.refresh()
            delay(600)
            isRefreshing = false
        }
    }

    val (greetTitle, greetSub) = remember { greeting() }
    var isViewAllBrowsing by remember { mutableStateOf(false) }

    val isBrowsing = isViewAllBrowsing ||
            menuViewModel.selectedCategoryFilter != null ||
            menuViewModel.searchQuery.isNotBlank()

    var headerExpanded by remember { mutableStateOf(true) }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -24f && headerExpanded) {
                    headerExpanded = false
                } else if (available.y > 24f && !headerExpanded) {
                    headerExpanded = true
                }
                return Offset.Zero
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onChatbotClick,
                containerColor = BrandOrange,
                contentColor = Color.White,
                shape = CircleShape,
                elevation = FloatingActionButtonDefaults.elevation(6.dp)
            ) {
                Icon(Icons.Default.Chat, contentDescription = "FoodDash AI")
            }
        },
        bottomBar = {
            FoodDashBottomBar(
                current = BottomTab.HOME,
                cartBadgeCount = cartViewModel.itemCount,
                onTabSelected = onTabSelected
            )
        }
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { isRefreshing = true },
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(nestedScrollConnection)
            ) {

                // ── STICKY HEADER ─────────────────────────────────────────────
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(BrandOrange, BrandOrangeLight)
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 18.dp)
                        .padding(top = 10.dp, bottom = 14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {

                        AnimatedVisibility(
                            visible = headerExpanded,
                            enter = fadeIn(tween(200)) + expandVertically(
                                animationSpec = tween(280, easing = FastOutSlowInEasing),
                                expandFrom = Alignment.Top
                            ),
                            exit = fadeOut(tween(180)) + shrinkVertically(
                                animationSpec = tween(280, easing = FastOutSlowInEasing),
                                shrinkTowards = Alignment.Top
                            )
                        ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color.White.copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.logo1),
                                            contentDescription = "FoodDash Logo",
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                            contentScale = ContentScale.Fit
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "FoodDash",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        letterSpacing = 0.5.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        HeaderIconButton(
                                            icon = Icons.Filled.ShoppingCart,
                                            badge = cartViewModel.itemCount,
                                            onClick = { onTabSelected(BottomTab.CART) }
                                        )
                                        HeaderIconButton(
                                            icon = Icons.Filled.Notifications,
                                            onClick = onNotificationsClick
                                        )
                                        HeaderIconButton(
                                            icon = Icons.Filled.Person,
                                            onClick = { onTabSelected(BottomTab.PROFILE) }
                                        )
                                    }
                                }

                                Spacer(Modifier.height(12.dp))

                                AnimatedContent(
                                    targetState = (menuViewModel.selectedCategoryFilter
                                            to menuViewModel.searchQuery.isNotBlank()) to isViewAllBrowsing,
                                    transitionSpec = {
                                        fadeIn(tween(220)) togetherWith fadeOut(tween(150))
                                    },
                                    label = "header_title"
                                ) { (filterState, viewAllActive) ->
                                    val (activeCategory, isSearching) = filterState
                                    if (activeCategory == null && !isSearching && !viewAllActive) {
                                        Column {
                                            Text(
                                                text = greetTitle,
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
                                            Text(
                                                text = greetSub,
                                                fontSize = 13.sp,
                                                color = Color.White.copy(alpha = 0.88f)
                                            )
                                        }
                                    } else {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    menuViewModel.clearFilters()
                                                    isViewAllBrowsing = false
                                                    onCategorySelected(null)
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.ArrowBack, null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = activeCategory
                                                    ?: if (menuViewModel.searchQuery.isNotBlank()) "Results for \"${menuViewModel.searchQuery}\"" else "Top Selling Menu",
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(12.dp))
                            }
                        }

                        // ── Search bar — ALWAYS visible ───────────────────────
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = 12.dp, vertical = 10.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Search, null,
                                    tint = Color.Gray,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                androidx.compose.foundation.text.BasicTextField(
                                    value = menuViewModel.searchQuery,
                                    onValueChange = { menuViewModel.onSearchQueryChange(it) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    textStyle = androidx.compose.ui.text.TextStyle(
                                        fontSize = 13.sp,
                                        color = Color.Black
                                    ),
                                    decorationBox = { inner ->
                                        if (menuViewModel.searchQuery.isEmpty()) {
                                            Text(
                                                "Search for food, drinks, etc.",
                                                fontSize = 13.sp,
                                                color = Color.Gray
                                            )
                                        }
                                        inner()
                                    }
                                )
                                if (menuViewModel.searchQuery.isNotEmpty()) {
                                    Icon(
                                        Icons.Filled.Close, null,
                                        tint = Color.Gray,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable {
                                                menuViewModel.onSearchQueryChange("")
                                            }
                                    )
                                }
                            }
                        }
                    }
                }

                // ── CATEGORY CHIPS ────────────────────────────────────────────
                AnimatedVisibility(
                    visible = headerExpanded,
                    enter = fadeIn(tween(200)) + expandVertically(
                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                        expandFrom = Alignment.Top
                    ),
                    exit = fadeOut(tween(180)) + shrinkVertically(
                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                        shrinkTowards = Alignment.Top
                    )
                ) {
                    Column {
                        Spacer(Modifier.height(16.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(categories) { cat ->
                                val isSelected =
                                    menuViewModel.selectedCategoryFilter == cat.label
                                val circleColor by animateColorAsState(
                                    targetValue = if (isSelected) BrandOrange
                                    else Color(0xFFF5F5F5),
                                    animationSpec = tween(200),
                                    label = "cat_bg_${cat.label}"
                                )
                                val iconTint by animateColorAsState(
                                    targetValue = if (isSelected) Color.White else BrandOrange,
                                    animationSpec = tween(200),
                                    label = "cat_icon_${cat.label}"
                                )
                                val labelColor by animateColorAsState(
                                    targetValue = if (isSelected) BrandOrange
                                    else MaterialTheme.colorScheme.onBackground,
                                    label = "cat_label_${cat.label}"
                                )
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable(
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() }
                                    ) {
                                        isViewAllBrowsing = false
                                        if (menuViewModel.selectedCategoryFilter == cat.label) {
                                            menuViewModel.clearFilters()
                                            onCategorySelected(null)
                                        } else {
                                            menuViewModel.selectCategory(cat.label)
                                            onCategorySelected(cat.label)
                                        }
                                    }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(circleColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            cat.icon, cat.label,
                                            tint = iconTint,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        cat.label, fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold
                                        else FontWeight.Normal,
                                        color = labelColor
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                }

                // ── CONTENT ───────────────────────────────────────────────────
                AnimatedContent(
                    targetState = isBrowsing,
                    transitionSpec = {
                        if (targetState) {
                            (slideInHorizontally { it } + fadeIn(tween(250))) togetherWith
                                    (slideOutHorizontally { -it } + fadeOut(tween(200)))
                        } else {
                            (slideInHorizontally { -it } + fadeIn(tween(250))) togetherWith
                                    (slideOutHorizontally { it } + fadeOut(tween(200)))
                        }
                    },
                    label = "content_switch",
                    modifier = Modifier.fillMaxSize()
                ) { browsing ->
                    if (browsing) {
                        BrowseContent(
                            menuViewModel = menuViewModel,
                            onItemClick = onItemClick
                        )
                    } else {
                        HomeFeedContent(
                            menuViewModel = menuViewModel,
                            onItemClick = onItemClick,
                            onViewAllBestSellers = {
                                menuViewModel.onSortSelected(SortOption.POPULAR)
                                isViewAllBrowsing = true
                            },
                            onViewAllRecommended = {
                                menuViewModel.onSortSelected(SortOption.RATING)
                                isViewAllBrowsing = true
                            }
                        )
                    }
                }
            }
        }
    }
}

// ── BROWSE CONTENT ────────────────────────────────────────────────────────────
@Composable
private fun BrowseContent(
    menuViewModel: MenuViewModel,
    onItemClick: (MenuItem) -> Unit
) {
    var showSortSheet by remember { mutableStateOf(false) }
    val items = menuViewModel.filteredItems

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Sort By", fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(20.dp), color = BrandOrange,
                modifier = Modifier.clickable { showSortSheet = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(menuViewModel.selectedSort.label, fontSize = 12.sp,
                        fontWeight = FontWeight.Bold, color = Color.White)
                    Icon(Icons.Filled.KeyboardArrowDown, null, tint = Color.White,
                        modifier = Modifier.size(16.dp))
                }
            }
        }
        Text(
            "${items.size} item${if (items.size != 1) "s" else ""} found",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp)
        )
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(vertical = 60.dp),
                contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.SearchOff, null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(64.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("No items found", fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Try a different filter or check back later.", fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = items,
                    key = { it.id },
                    contentType = { "browse_card" }
                ) { item ->
                    BrowseItemCard(item = item, onClick = { onItemClick(item) })
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
    if (showSortSheet) {
        SortBottomSheet(
            current = menuViewModel.selectedSort,
            onSelect = { menuViewModel.onSortSelected(it); showSortSheet = false },
            onDismiss = { showSortSheet = false }
        )
    }
}

// ── HOME FEED ─────────────────────────────────────────────────────────────────
@Composable
private fun HomeFeedContent(
    menuViewModel: MenuViewModel,
    onItemClick: (MenuItem) -> Unit,
    onViewAllBestSellers: () -> Unit,
    onViewAllRecommended: () -> Unit
) {
    val bestSellers = remember(menuViewModel.featuredItems, menuViewModel.visibleItems) {
        menuViewModel.featuredItems.ifEmpty { menuViewModel.visibleItems.take(5) }
    }
    val recommendedRows = remember(menuViewModel.visibleItems) {
        menuViewModel.visibleItems
            .sortedByDescending { it.rating }
            .chunked(2)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item(contentType = "header_bestseller") {
            Spacer(Modifier.height(4.dp))
            SectionHeader("Best Seller", onViewAll = onViewAllBestSellers)
            Spacer(Modifier.height(12.dp))
        }

        item(contentType = "bestseller_row") {
            if (bestSellers.isEmpty()) {
                Text(
                    "No items available.", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(
                        items = bestSellers,
                        key = { it.id },
                        contentType = { "bestseller_card" }
                    ) { item ->
                        BestSellerCard(item = item, onClick = { onItemClick(item) })
                    }
                }
            }
        }

        item(contentType = "header_recommend") {
            Spacer(Modifier.height(20.dp))
            SectionHeader("Recommend", onViewAll = onViewAllRecommended)
            Spacer(Modifier.height(12.dp))
        }

        if (recommendedRows.isEmpty()) {
            item(contentType = "empty_recommend") {
                Text(
                    "No recommendations yet.", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
            }
        } else {
            items(
                items = recommendedRows,
                key = { rowItems -> rowItems.firstOrNull()?.id ?: "" },
                contentType = { "recommended_row" }
            ) { rowItems ->
                Row(
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    rowItems.forEach { item ->
                        RecommendCard(
                            item = item,
                            onClick = { onItemClick(item) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        item { Spacer(Modifier.height(28.dp)) }
    }
}

// ── Sub-composables ───────────────────────────────────────────────────────────
@Composable
private fun BrowseItemCard(item: MenuItem, onClick: () -> Unit) {
    val isAvailable = item.available && !item.soldOut
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().clickable(enabled = isAvailable, onClick = onClick)) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().height(190.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)) {
                AsyncImage(model = item.imageUrl.ifBlank { null }, contentDescription = item.name,
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                if (item.ratingCount > 0) {
                    Surface(shape = RoundedCornerShape(10.dp), color = BrandOrange,
                        modifier = Modifier.align(Alignment.TopStart).padding(10.dp)) {
                        Row(modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Star, null, tint = Color.White,
                                modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(String.format(Locale.US, "%.1f", item.rating),
                                fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
                if (!isAvailable) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center) {
                        Surface(color = if (item.soldOut) MaterialTheme.colorScheme.error
                        else Color.Gray, shape = RoundedCornerShape(8.dp)) {
                            Text(if (item.soldOut) "SOLD OUT" else "UNAVAILABLE",
                                color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.name, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        color = if (isAvailable) MaterialTheme.colorScheme.onSurface else Color.Gray,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (item.description.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(item.description, fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(item.displayPrice, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold,
                    color = if (isAvailable) BrandOrange else Color.Gray)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortBottomSheet(current: SortOption, onSelect: (SortOption) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text("Sort By", fontWeight = FontWeight.Bold, fontSize = 16.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        SortOption.entries.forEach { option ->
            val isSelected = option == current
            Row(modifier = Modifier.fillMaxWidth().clickable { onSelect(option) }
                .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(option.label, fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) BrandOrange else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f))
                if (isSelected) Icon(Icons.Filled.Check, null, tint = BrandOrange,
                    modifier = Modifier.size(18.dp))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun HeaderIconButton(icon: ImageVector, badge: Int = 0, onClick: () -> Unit) {
    Box(modifier = Modifier.size(38.dp).clip(CircleShape)
        .background(Color.White.copy(alpha = 0.22f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        BadgedBox(badge = {
            if (badge > 0) Badge(containerColor = Color.Red) {
                Text(if (badge > 9) "9+" else badge.toString(), fontSize = 9.sp)
            }
        }) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SectionHeader(title: String, onViewAll: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp,
            color = MaterialTheme.colorScheme.onBackground)
        Row(verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable(onClick = onViewAll)) {
            Text("View All", color = BrandOrange, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Icon(Icons.Filled.ChevronRight, null, tint = BrandOrange,
                modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun BestSellerCard(item: MenuItem, onClick: () -> Unit) {
    val isAvailable = item.available && !item.soldOut
    var isPressed by remember { mutableStateOf(false) }
    val cardScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "bestseller_scale",
        finishedListener = { isPressed = false }
    )

    Box(modifier = Modifier
        .width(150.dp)
        .height(160.dp)
        .scale(cardScale)
        .clip(RoundedCornerShape(18.dp))
        .shadow(2.dp, RoundedCornerShape(18.dp))
        .clickable(
            enabled = isAvailable,
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) {
            isPressed = true
            onClick()
        }
    ) {
        AsyncImage(model = item.imageUrl.ifBlank { null }, contentDescription = item.name,
            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(modifier = Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                startY = 60f)))
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            Text(item.name, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Surface(shape = RoundedCornerShape(8.dp), color = BrandOrange) {
                Text(item.displayPrice, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
            }
        }
        if (item.ratingCount > 0) {
            Surface(shape = RoundedCornerShape(10.dp), color = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                Row(modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Star, null, tint = Color(0xFFFFB300),
                        modifier = Modifier.size(11.dp))
                    Spacer(Modifier.width(2.dp))
                    Text(item.displayRating, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                        color = Color.Black)
                }
            }
        }
        if (!isAvailable) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center) {
                Surface(color = if (item.soldOut) MaterialTheme.colorScheme.error else Color.Gray,
                    shape = RoundedCornerShape(6.dp)) {
                    Text(if (item.soldOut) "SOLD OUT" else "UNAVAILABLE",
                        color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun RecommendCard(item: MenuItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val isAvailable = item.available && !item.soldOut
    var isPressed by remember { mutableStateOf(false) }
    val cardScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "recommend_scale",
        finishedListener = { isPressed = false }
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = modifier
            .scale(cardScale)
            .clickable(
                enabled = isAvailable,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                isPressed = true
                onClick()
            }
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().height(120.dp)
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)) {
                AsyncImage(model = item.imageUrl.ifBlank { null }, contentDescription = item.name,
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                if (item.ratingCount > 0) {
                    Surface(shape = RoundedCornerShape(10.dp), color = Color.White.copy(alpha = 0.93f),
                        modifier = Modifier.align(Alignment.TopStart).padding(7.dp)) {
                        Row(modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Star, null, tint = Color(0xFFFFB300),
                                modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(2.dp))
                            Text(item.displayRating, fontSize = 10.sp,
                                fontWeight = FontWeight.Bold, color = Color.Black)
                        }
                    }
                }
                if (!isAvailable) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center) {
                        Surface(color = if (item.soldOut) MaterialTheme.colorScheme.error
                        else Color.Gray, shape = RoundedCornerShape(6.dp)) {
                            Text(if (item.soldOut) "SOLD OUT" else "UNAVAILABLE",
                                color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                        }
                    }
                }
            }
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                Text(item.name, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    color = if (isAvailable) MaterialTheme.colorScheme.onSurface else Color.Gray,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(item.displayPrice, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold,
                        color = if (isAvailable) BrandOrange else Color.Gray)
                    Box(modifier = Modifier.size(26.dp).clip(CircleShape)
                        .background(if (isAvailable) BrandOrange else Color.Gray),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Add, null, tint = Color.White,
                            modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}