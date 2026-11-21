package com.fooddash.app.screens.admin.users

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.fooddash.app.viewmodel.UsersViewModel
import com.fooddash.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsersScreen(
    viewModel: UsersViewModel,
    navController: NavHostController,
    periodFilter: String
) {
    var searchQuery by remember { mutableStateOf("") }
    var roleFilter by remember { mutableStateOf("All") }

    LaunchedEffect(periodFilter) {
        viewModel.loadUsers(periodFilter)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Users", fontWeight = FontWeight.Bold, color = Brown90) },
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
            // Summary Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Cream20),
                    border = BorderStroke(1.dp, CreamBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(text = "Total Registered Users", fontSize = 12.sp, color = Brown50)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = "${viewModel.totalUsersCount}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Brown90)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(shape = RoundedCornerShape(16.dp), color = CreamBorder.copy(alpha = 0.4f)) {
                                Text(
                                    text = "${viewModel.customersCount} Customers · ${viewModel.adminsCount} Admins",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Brown70,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            Surface(shape = RoundedCornerShape(16.dp), color = Orange60.copy(alpha = 0.15f)) {
                                Text(
                                    text = "${viewModel.newUsersCount} new ($periodFilter)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Orange60,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Search Bar & Filters
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search by name or email", color = Brown50) },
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
                        listOf("All", "Customers", "Admins").forEach { role ->
                            FilterChip(
                                selected = roleFilter == role,
                                onClick = { roleFilter = role },
                                label = { Text(role, fontSize = 11.sp) },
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

            // Filtered Users List
            val filteredUsers = viewModel.users.filter { user ->
                val matchesSearch = user.name.contains(searchQuery, true) || user.email.contains(searchQuery, true)
                val matchesRole = when (roleFilter) {
                    "Customers" -> user.role.equals("customer", true)
                    "Admins" -> user.role.equals("admin", true)
                    else -> true
                }
                matchesSearch && matchesRole
            }

            if (filteredUsers.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(text = "No users found.", color = Brown50, fontSize = 14.sp)
                    }
                }
            } else {
                items(filteredUsers, key = { it.id }) { user ->
                    Card(
                        onClick = { navController.navigate("user_detail/${user.id}") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Cream20),
                        border = BorderStroke(1.dp, CreamBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = user.name.ifEmpty { "Unnamed User" }, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Brown90)
                                Text(text = user.email, fontSize = 12.sp, color = Brown50)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    UserRoleBadge(role = user.role)
                                    UserStatusBadge(status = user.status)
                                }
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = "View Profile", tint = Brown50)
                        }
                    }
                }
            }
        }
    }
}