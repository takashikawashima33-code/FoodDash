package com.fooddash.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.screens.common.RegisterAnimatedBackground
import com.fooddash.app.ui.theme.*
import com.fooddash.app.viewmodel.AuthStatus
import com.fooddash.app.viewmodel.AuthViewModel

private val roleOptions = listOf("Customer", "Admin")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    viewModel: AuthViewModel,
    onRegisterSuccess: () -> Unit,
    onNavigateToLogin: () -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    var role by remember { mutableStateOf(roleOptions.first()) }
    var roleMenuExpanded by remember { mutableStateOf(false) }
    var adminPasscode by remember { mutableStateOf("") }

    // Password mismatch validation flag
    val passwordsMatch = password == confirmPassword

    RegisterAnimatedBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {},
                    navigationIcon = {
                        IconButton(onClick = onNavigateToLogin) {
                            Icon(
                                imageVector = Icons.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Brown90
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .padding(horizontal = 24.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(4.dp))

                // Brand Header Badge
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(OrangeLight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Restaurant,
                        contentDescription = "FoodDash Register Logo",
                        tint = Orange60,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Register Account",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = Brown90
                )

                Text(
                    text = "Join FoodDash!",
                    fontSize = 14.sp,
                    color = Brown50
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Form Card with semi-transparent background to reveal glowing animations behind
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = Cream10.copy(alpha = 0.88f),
                    tonalElevation = 6.dp,
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Orange60.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        // Full Name Input
                        Text(
                            text = "Full name",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Brown90,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = { Text("e.g. Juan Cruz", color = Brown50.copy(alpha = 0.6f)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = Orange60
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Cream10,
                                unfocusedContainerColor = Cream10,
                                focusedBorderColor = Orange60,
                                unfocusedBorderColor = CreamBorder,
                                focusedTextColor = Brown90,
                                unfocusedTextColor = Brown90
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Email Input
                        Text(
                            text = "Email",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Brown90,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it.filterNot { ch -> ch == ' ' } },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = { Text("enter your email", color = Brown50.copy(alpha = 0.6f)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Email,
                                    contentDescription = null,
                                    tint = Orange60
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Cream10,
                                unfocusedContainerColor = Cream10,
                                focusedBorderColor = Orange60,
                                unfocusedBorderColor = CreamBorder,
                                focusedTextColor = Brown90,
                                unfocusedTextColor = Brown90
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Password Input
                        Text(
                            text = "Password",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Brown90,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it.filterNot { ch -> ch == ' ' } },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = { Text("enter your password", color = Brown50.copy(alpha = 0.6f)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = Orange60
                                )
                            },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = "Toggle password visibility",
                                        tint = Brown50
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Cream10,
                                unfocusedContainerColor = Cream10,
                                focusedBorderColor = Orange60,
                                unfocusedBorderColor = CreamBorder,
                                focusedTextColor = Brown90,
                                unfocusedTextColor = Brown90
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Confirm Password Input
                        Text(
                            text = "Confirm Password",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Brown90,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it.filterNot { ch -> ch == ' ' } },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = { Text("re-enter your password", color = Brown50.copy(alpha = 0.6f)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = Orange60
                                )
                            },
                            visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                    Icon(
                                        imageVector = if (confirmPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = "Toggle confirm password visibility",
                                        tint = Brown50
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            isError = confirmPassword.isNotEmpty() && !passwordsMatch,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Cream10,
                                unfocusedContainerColor = Cream10,
                                focusedBorderColor = Orange60,
                                unfocusedBorderColor = CreamBorder,
                                focusedTextColor = Brown90,
                                unfocusedTextColor = Brown90
                            )
                        )

                        if (confirmPassword.isNotEmpty() && !passwordsMatch) {
                            Text(
                                text = "Passwords do not match",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Role Selector Dropdown
                        Text(
                            text = "Role",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Brown90,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                        ExposedDropdownMenuBox(
                            expanded = roleMenuExpanded,
                            onExpandedChange = { roleMenuExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = role,
                                onValueChange = {},
                                readOnly = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Badge,
                                        contentDescription = null,
                                        tint = Orange60
                                    )
                                },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleMenuExpanded)
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Cream10,
                                    unfocusedContainerColor = Cream10,
                                    focusedBorderColor = Orange60,
                                    unfocusedBorderColor = CreamBorder,
                                    focusedTextColor = Brown90,
                                    unfocusedTextColor = Brown90
                                )
                            )
                            ExposedDropdownMenu(
                                expanded = roleMenuExpanded,
                                onDismissRequest = { roleMenuExpanded = false },
                                modifier = Modifier.background(Cream20)
                            ) {
                                roleOptions.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(text = option, color = Brown90) },
                                        onClick = {
                                            role = option
                                            roleMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Admin Security Passcode field (When 'Admin' is selected)
                        if (role == "Admin") {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Admin Security Passcode",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Brown90,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            OutlinedTextField(
                                value = adminPasscode,
                                onValueChange = { adminPasscode = it.trim() },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                placeholder = { Text("Ask Main Admin for Passcode", color = Brown50.copy(alpha = 0.6f)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Security,
                                        contentDescription = null,
                                        tint = Orange60
                                    )
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                visualTransformation = PasswordVisualTransformation(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Cream10,
                                    unfocusedContainerColor = Cream10,
                                    focusedBorderColor = Orange60,
                                    unfocusedBorderColor = CreamBorder,
                                    focusedTextColor = Brown90,
                                    unfocusedTextColor = Brown90
                                )
                            )
                            Text(
                                text = "* Admin accounts require permission or a valid security passcode from the primary admin.",
                                fontSize = 12.sp,
                                color = Orange60,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        viewModel.errorMessage?.let {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = it,
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Register Action Button
                        Button(
                            onClick = {
                                try {
                                    viewModel.clearMessages()
                                    if (password != confirmPassword) {
                                        // Optional safety guard check
                                        return@Button
                                    }
                                    viewModel.register(
                                        fullName = fullName,
                                        email = email,
                                        password = password,
                                        role = role,
                                        adminPasscode = if (role == "Admin") adminPasscode else null,
                                        onSuccess = onRegisterSuccess
                                    )
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Brown70,
                                contentColor = Cream10
                            ),
                            enabled = viewModel.status != AuthStatus.LOADING && passwordsMatch && password.isNotEmpty()
                        ) {
                            if (viewModel.status == AuthStatus.LOADING) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = Cream10
                                )
                            } else {
                                Text(
                                    text = "Register",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Footer Link
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Already have an account? ",
                        fontSize = 14.sp,
                        color = Brown50
                    )
                    Text(
                        text = "Login",
                        fontSize = 14.sp,
                        color = Orange60,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onNavigateToLogin() }
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}