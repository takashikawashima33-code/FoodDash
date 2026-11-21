package com.fooddash.app.screens.admin.users

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.fooddash.app.repository.UserModel
import com.fooddash.app.viewmodel.UserDetailViewModel
import com.fooddash.app.viewmodel.UsersViewModel
import com.fooddash.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserDetailScreen(
    userId: String,
    usersViewModel: UsersViewModel,
    detailViewModel: UserDetailViewModel,
    navController: NavHostController
) {
    // 1. Try to find user from the ViewModel list, or fallback to fetching if empty
    var user by remember { mutableStateOf(usersViewModel.users.find { it.id == userId }) }
    var isLoading by remember { mutableStateOf(user == null) }

    LaunchedEffect(userId) {
        if (user == null) {
            isLoading = true
            user = detailViewModel.fetchUserById(userId)
            isLoading = false
        }
    }

    var showRoleConfirmDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(detailViewModel.actionStatusMessage) {
        detailViewModel.actionStatusMessage?.let {
            snackbarHostState.showSnackbar(it)
            detailViewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("User Detail", fontWeight = FontWeight.Bold, color = Brown90) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Brown90)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Cream10)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Cream10
    ) { padding ->
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Orange60)
            }
        } else if (user == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(text = "User not found", color = Brown50)
            }
        } else {
            val currentUser = user!!
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Profile Info Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Cream20),
                    border = BorderStroke(1.dp, CreamBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text = currentUser.name.ifEmpty { "Unnamed User" }, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Brown90)
                        Text(text = "Student ID: ${currentUser.studentId.ifEmpty { "N/A" }}", fontSize = 13.sp, color = Brown50)
                        Text(text = "Email: ${currentUser.email}", fontSize = 13.sp, color = Brown50)
                        Text(text = "Phone: ${currentUser.phone.ifEmpty { "N/A" }}", fontSize = 13.sp, color = Brown50)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            UserRoleBadge(role = currentUser.role)
                            UserStatusBadge(status = currentUser.status)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        val dateStr = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(currentUser.createdAt.toDate())
                        Text(text = "Registered: $dateStr", fontSize = 12.sp, color = Brown50)
                        Text(text = "Total Orders Placed: ${currentUser.orderCount}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Brown90)
                    }
                }

                // Admin Action Buttons
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val isActive = currentUser.status.equals("active", true)
                    OutlinedButton(
                        onClick = {
                            val newStatus = if (isActive) "disabled" else "active"
                            detailViewModel.updateUserStatus(currentUser.id, newStatus) {
                                usersViewModel.loadUsers()
                                user = currentUser.copy(status = newStatus)
                            }
                        },
                        shape = RoundedCornerShape(50.dp),
                        border = BorderStroke(1.dp, if (isActive) StatusCancelled else StatusCompleted),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(
                            text = if (isActive) "Disable Account" else "Enable Account",
                            color = if (isActive) StatusCancelled else StatusCompleted,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = { showRoleConfirmDialog = true },
                        shape = RoundedCornerShape(50.dp),
                        border = BorderStroke(1.dp, Brown70),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        val targetRole = if (currentUser.role.equals("customer", true)) "Admin" else "Customer"
                        Text(text = "Change Role to $targetRole", color = Brown70, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { detailViewModel.sendPasswordReset(currentUser.email) {} },
                        shape = RoundedCornerShape(50.dp),
                        border = BorderStroke(1.dp, Brown70),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(text = "Reset Password", color = Brown70, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    AdminActionButton(label = "Delete Account", isDestructive = true) {
                        showDeleteConfirmDialog = true
                    }
                }
            }

            // Role Change Confirmation Dialog
            if (showRoleConfirmDialog) {
                AlertDialog(
                    onDismissRequest = { showRoleConfirmDialog = false },
                    title = { Text("Confirm Role Change") },
                    text = { Text("Are you sure you want to change this user's role?") },
                    confirmButton = {
                        TextButton(onClick = {
                            showRoleConfirmDialog = false
                            val newRole = if (currentUser.role.equals("customer", true)) "admin" else "customer"
                            detailViewModel.updateUserRole(currentUser.id, newRole) {
                                usersViewModel.loadUsers()
                                user = currentUser.copy(role = newRole)
                            }
                        }) { Text("Confirm", color = Orange60) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showRoleConfirmDialog = false }) { Text("Cancel", color = Brown50) }
                    }
                )
            }

            // Delete Confirmation Dialog
            if (showDeleteConfirmDialog) {
                AlertDialog(
                    onDismissRequest = { showDeleteConfirmDialog = false },
                    title = { Text("Delete Account") },
                    text = { Text("This will permanently delete the user and all their data. This cannot be undone.") },
                    confirmButton = {
                        TextButton(onClick = {
                            showDeleteConfirmDialog = false
                            detailViewModel.deleteUser(currentUser.id) {
                                usersViewModel.loadUsers()
                                navController.popBackStack()
                            }
                        }) { Text("Delete", color = StatusCancelled, fontWeight = FontWeight.Bold) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteConfirmDialog = false }) { Text("Cancel", color = Brown50) }
                    }
                )
            }
        }
    }
}