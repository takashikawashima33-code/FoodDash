package com.fooddash.app.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.screens.common.AnimatedFoodMapBackground
import com.fooddash.app.ui.theme.*
import com.fooddash.app.viewmodel.AuthStatus
import com.fooddash.app.viewmodel.AuthViewModel
import kotlinx.coroutines.delay

// ─────────────────────────────────────────────────────────────────────────────
// STATEFUL CONTAINER: Manages state, animations, and ViewModel
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onLoginSuccess: (isAdmin: Boolean) -> Unit,
    onNavigateToRegister: () -> Unit,
    onNavigateToForgotPassword: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var keepSignedIn by remember { mutableStateOf(true) }

    var showHeader by remember { mutableStateOf(false) }
    var isSheetVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        showHeader = true
        delay(150)
        isSheetVisible = true
    }

    LoginContent(
        email = email,
        password = password,
        passwordVisible = passwordVisible,
        keepSignedIn = keepSignedIn,
        showHeader = showHeader,
        isSheetVisible = isSheetVisible,
        isLoading = viewModel.status == AuthStatus.LOADING,
        errorMessage = viewModel.errorMessage,
        onEmailChange = { email = it.filterNot { ch -> ch == ' ' } },
        onPasswordChange = { password = it.filterNot { ch -> ch == ' ' } },
        onTogglePasswordVisible = { passwordVisible = !passwordVisible },
        onKeepSignedInChange = { keepSignedIn = it },
        onLoginClick = {
            try {
                viewModel.clearMessages()
                viewModel.loginWithRole(email, password) { isAdmin ->
                    onLoginSuccess(isAdmin)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        },
        onForgotPasswordClick = onNavigateToForgotPassword,
        onRegisterClick = onNavigateToRegister
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// STATELESS UI CONTENT: Pure presentation layout
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun LoginContent(
    email: String,
    password: String,
    passwordVisible: Boolean,
    keepSignedIn: Boolean,
    showHeader: Boolean,
    isSheetVisible: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisible: () -> Unit,
    onKeepSignedInChange: (Boolean) -> Unit,
    onLoginClick: () -> Unit,
    onForgotPasswordClick: () -> Unit,
    onRegisterClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Cream10)
    ) {
        // 1. Top Header Area: Animated Food Map
        if (showHeader) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .align(Alignment.TopCenter)
            ) {
                AnimatedFoodMapBackground(
                    modifier = Modifier.fillMaxSize(),
                    focusY = 0.5f
                )
            }
        }

        // 2. Bottom Form Sheet
        AnimatedVisibility(
            visible = isSheetVisible,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(durationMillis = 550)
            ) + fadeIn(animationSpec = tween(550)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = Cream10,
                tonalElevation = 8.dp,
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp)
                ) {
                    Text(
                        text = "Welcome Back",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Brown90
                    )
                    Text(
                        text = "Log in to order your favorite meals in seconds.",
                        fontSize = 13.sp,
                        color = Brown50,
                        modifier = Modifier.padding(top = 2.dp, bottom = 20.dp)
                    )

                    // Email Field
                    OutlinedTextField(
                        value = email,
                        onValueChange = onEmailChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Email or Phone", color = Brown50.copy(alpha = 0.6f)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Email,
                                contentDescription = null,
                                tint = Orange60
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Cream20,
                            unfocusedContainerColor = Cream20,
                            focusedBorderColor = Orange60,
                            unfocusedBorderColor = CreamBorder,
                            focusedTextColor = Brown90,
                            unfocusedTextColor = Brown90
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Password Field
                    OutlinedTextField(
                        value = password,
                        onValueChange = onPasswordChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Password", color = Brown50.copy(alpha = 0.6f)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = Orange60
                            )
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = onTogglePasswordVisible) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle password visibility",
                                    tint = Brown50
                                )
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Cream20,
                            unfocusedContainerColor = Cream20,
                            focusedBorderColor = Orange60,
                            unfocusedBorderColor = CreamBorder,
                            focusedTextColor = Brown90,
                            unfocusedTextColor = Brown90
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Options Row: Keep Signed In & Forgot Password
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = keepSignedIn,
                                onCheckedChange = onKeepSignedInChange,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = Orange60,
                                    uncheckedColor = Brown50
                                )
                            )
                            Text(
                                text = "Keep me signed in",
                                fontSize = 12.sp,
                                color = Brown90
                            )
                        }

                        Text(
                            text = "Forgot Password?",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Brown90,
                            modifier = Modifier.clickable { onForgotPasswordClick() }
                        )
                    }

                    // Error Message Display
                    errorMessage?.let { msg ->
                        Text(
                            text = msg,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Login Action Button
                    Button(
                        onClick = onLoginClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Orange60,
                            contentColor = Color.White
                        ),
                        enabled = !isLoading
                    ) {
                        AnimatedContent(
                            targetState = isLoading,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "loginLoading"
                        ) { loading ->
                            if (loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Text(
                                    text = "Log In",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Register Footer Link
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Don't have an account? ",
                            fontSize = 13.sp,
                            color = Brown50
                        )
                        Text(
                            text = "Register",
                            fontSize = 13.sp,
                            color = Orange60,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { onRegisterClick() }
                        )
                    }
                }
            }
        }
    }
}