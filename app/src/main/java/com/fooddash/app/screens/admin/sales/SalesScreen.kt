package com.fooddash.app.screens.admin.sales

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.fooddash.app.viewmodel.SalesViewModel
import com.fooddash.app.ui.theme.*
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(
    viewModel: SalesViewModel,
    navController: NavHostController,
    initialPeriod: String
) {
    val periods = listOf("Today", "This Week", "This Month", "All Time")
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("All") }
    var showAllTopItems by remember { mutableStateOf(false) }

    // Dropdown state for Month & Year picker
    val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    val currentCalendar = Calendar.getInstance()
    val currentYear = currentCalendar.get(Calendar.YEAR)
    val years = (currentYear - 3..currentYear).map { it.toString() }

    var selectedMonth by remember { mutableStateOf(months[currentCalendar.get(Calendar.MONTH)]) }
    var selectedYear by remember { mutableStateOf(currentYear.toString()) }
    var isMonthExpanded by remember { mutableStateOf(false) }
    var isYearExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(initialPeriod) {
        viewModel.loadSalesData(initialPeriod)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sales", fontWeight = FontWeight.Bold, color = Brown90) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Brown90)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Cream10)
            )
        },
        containerColor = Cream10
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Period Filter Chips
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    periods.forEach { period ->
                        val isSelected = viewModel.selectedPeriod == period
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.loadSalesData(period) },
                            label = { Text(period, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Cream20,
                                labelColor = Brown70,
                                selectedContainerColor = Orange60,
                                selectedLabelColor = Cream10
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = CreamBorder,
                                selectedBorderColor = Orange60
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        )
                    }
                }
            }

            // Custom Month & Year Dropdown Filter Row
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Cream20),
                    border = BorderStroke(1.dp, CreamBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(text = "Filter by Specific Month", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Brown90)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Month Dropdown
                            ExposedDropdownMenuBox(
                                expanded = isMonthExpanded,
                                onExpandedChange = { isMonthExpanded = !isMonthExpanded },
                                modifier = Modifier.weight(1.5f)
                            ) {
                                OutlinedTextField(
                                    value = selectedMonth,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Month", fontSize = 11.sp) },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isMonthExpanded) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Cream10,
                                        unfocusedContainerColor = Cream10,
                                        focusedBorderColor = CreamBorder,
                                        unfocusedBorderColor = CreamBorder,
                                        focusedTextColor = Brown90,
                                        unfocusedTextColor = Brown90
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.menuAnchor()
                                )
                                ExposedDropdownMenu(
                                    expanded = isMonthExpanded,
                                    onDismissRequest = { isMonthExpanded = false }
                                ) {
                                    months.forEach { month ->
                                        DropdownMenuItem(
                                            text = { Text(month) },
                                            onClick = {
                                                selectedMonth = month
                                                isMonthExpanded = false
                                                val monthIndex = months.indexOf(month)
                                                viewModel.loadSalesForMonthYear(selectedYear.toInt(), monthIndex, "$month $selectedYear")
                                            }
                                        )
                                    }
                                }
                            }

                            // Year Dropdown
                            ExposedDropdownMenuBox(
                                expanded = isYearExpanded,
                                onExpandedChange = { isYearExpanded = !isYearExpanded },
                                modifier = Modifier.weight(1f)
                            ) {
                                OutlinedTextField(
                                    value = selectedYear,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Year", fontSize = 11.sp) },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isYearExpanded) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Cream10,
                                        unfocusedContainerColor = Cream10,
                                        focusedBorderColor = CreamBorder,
                                        unfocusedBorderColor = CreamBorder,
                                        focusedTextColor = Brown90,
                                        unfocusedTextColor = Brown90
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.menuAnchor()
                                )
                                ExposedDropdownMenu(
                                    expanded = isYearExpanded,
                                    onDismissRequest = { isYearExpanded = false }
                                ) {
                                    years.forEach { year ->
                                        DropdownMenuItem(
                                            text = { Text(year) },
                                            onClick = {
                                                selectedYear = year
                                                isYearExpanded = false
                                                val monthIndex = months.indexOf(selectedMonth)
                                                viewModel.loadSalesForMonthYear(year.toInt(), monthIndex, "$selectedMonth $year")
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Summary Card
            item {
                SalesSummaryCard(
                    totalRevenue = viewModel.summary.totalRevenue,
                    completedOrdersCount = viewModel.summary.completedOrdersCount,
                    averageOrderValue = viewModel.summary.averageOrderValue,
                    percentageChange = viewModel.summary.percentageChange,
                    selectedPeriod = viewModel.selectedPeriod
                )
            }

            // Breakdowns Section: Top-selling items
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Cream20),
                    border = BorderStroke(1.dp, CreamBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Top-Selling Items", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Brown90)
                            if (viewModel.topItems.size > 5) {
                                TextButton(onClick = { showAllTopItems = !showAllTopItems }) {
                                    Text(text = if (showAllTopItems) "Show less" else "View all", color = Orange60, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val displayedItems = if (showAllTopItems) viewModel.topItems else viewModel.topItems.take(5)
                        if (displayedItems.isEmpty()) {
                            Text(text = "No sales data for items.", fontSize = 12.sp, color = Brown50)
                        } else {
                            displayedItems.forEach { item ->
                                BreakdownRow(
                                    title = item.name,
                                    subtitleOrQty = "${item.quantitySold} sold",
                                    amountOrRevenue = "₱${item.revenue.toInt()}"
                                )
                            }
                        }
                    }
                }
            }

            // Sales by Category
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Cream20),
                    border = BorderStroke(1.dp, CreamBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(text = "Sales by Category", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Brown90)
                        Spacer(modifier = Modifier.height(8.dp))
                        if (viewModel.categorySales.isEmpty()) {
                            Text(text = "No category breakdown available.", fontSize = 12.sp, color = Brown50)
                        } else {
                            viewModel.categorySales.forEach { cat ->
                                BreakdownRow(
                                    title = cat.category,
                                    subtitleOrQty = "${String.format("%.1f", cat.percentage)}% of total",
                                    amountOrRevenue = "₱${cat.revenue.toInt()}"
                                )
                            }
                        }
                    }
                }
            }

            // Transactions Section Header & Search
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "Transactions", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Brown90)
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search by Order ID or Student Name", color = Brown50) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = Brown70) },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Cream20,
                            unfocusedContainerColor = Cream20,
                            focusedBorderColor = CreamBorder,
                            unfocusedBorderColor = CreamBorder,
                            focusedTextColor = Brown90,
                            unfocusedTextColor = Brown90
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("All", "Completed", "Cancelled").forEach { status ->
                            FilterChip(
                                selected = statusFilter == status,
                                onClick = { statusFilter = status },
                                label = { Text(status, fontSize = 11.sp) },
                                shape = RoundedCornerShape(8.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Cream20,
                                    selectedContainerColor = Orange60,
                                    selectedLabelColor = Cream10,
                                    labelColor = Brown70
                                )
                            )
                        }
                    }
                }
            }

            // Filtered Transactions List
            val filteredOrders = viewModel.orders.filter { order ->
                val matchesSearch = order.id.contains(searchQuery, true) || order.studentName.contains(searchQuery, true)
                val matchesStatus = if (statusFilter == "All") true else order.status.equals(statusFilter, true)
                matchesSearch && matchesStatus
            }

            if (filteredOrders.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Assessment, contentDescription = null, tint = Brown50, modifier = Modifier.size(48.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = "No sales for this period yet.", color = Brown50, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            } else {
                items(filteredOrders, key = { it.id }) { order ->
                    TransactionRow(order = order) {
                        navController.navigate("sales_order_detail/${order.id}")
                    }
                }
            }
        }
    }
}