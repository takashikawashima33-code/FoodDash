package com.fooddash.app.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.R
import com.fooddash.app.screens.common.AnimatedFoodMapBackground
import com.fooddash.app.viewmodel.AuthStatus
import com.fooddash.app.viewmodel.AuthViewModel
import kotlinx.coroutines.delay

private val HeaderYellow = Color(0xFFF5CB58)
private val AccentOrangeRed = Color(0xFFE95322)
private val TextDarkBrown = Color(0xFF391713)
private val SheetOffWhite = Color(0xFFF8F8F8)
private val MutedTextGray = Color(0xFF6B6B6B)
private val CardBorderNeutral = Color(0xFFECE6E0)
private val SoftCreamBadge = Color(0xFFFFF3E0)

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
    val focusManager = LocalFocusManager.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SheetOffWhite)
    ) {
        // 1. Top Header Area: Animated Food Map + Floating Brand Logo
        if (showHeader) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .align(Alignment.TopCenter)
            ) {
                AnimatedFoodMapBackground(
                    modifier = Modifier.fillMaxSize(),
                    focusY = 0.55f
                )

                // Subtle top gradient scrim so the brand badge pops over the map
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.35f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Floating Food Dash Logo & Brand Badge
                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = Color.White.copy(alpha = 0.96f),
                    border = BorderStroke(1.5.dp, HeaderYellow),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 18.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = SoftCreamBadge,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Image(
                                // Replace R.drawable.fooddash_logo with your actual logo resource if named differently
                                painter = painterResource(id = R.drawable.logo1),
                                contentDescription = "Food Dash Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Food ",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextDarkBrown
                            )
                            Text(
                                text = "Dash",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = AccentOrangeRed
                            )
                        }
                    }
                }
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
                    .wrapContentHeight()
                    .imePadding(),
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = SheetOffWhite,
                tonalElevation = 8.dp,
                shadowElevation = 20.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 24.dp)
                ) {
                    // Decorative warm yellow pill handle
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(HeaderYellow)
                            .align(Alignment.CenterHorizontally)
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = "Welcome Back",
                        fontSize = 25.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextDarkBrown
                    )
                    Text(
                        text = "Log in to order your favorite meals in seconds.",
                        fontSize = 13.sp,
                        color = MutedTextGray,
                        modifier = Modifier.padding(top = 3.dp, bottom = 20.dp)
                    )

                    // Email Field
                    OutlinedTextField(
                        value = email,
                        onValueChange = onEmailChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = {
                            Text(
                                "Email or Phone",
                                fontSize = 14.sp,
                                color = MutedTextGray.copy(alpha = 0.7f)
                            )
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SoftCreamBadge),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Email,
                                    contentDescription = null,
                                    tint = AccentOrangeRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = AccentOrangeRed,
                            unfocusedBorderColor = CardBorderNeutral,
                            focusedTextColor = TextDarkBrown,
                            unfocusedTextColor = TextDarkBrown
                        )
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Password Field
                    OutlinedTextField(
                        value = password,
                        onValueChange = onPasswordChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = {
                            Text(
                                "Password",
                                fontSize = 14.sp,
                                color = MutedTextGray.copy(alpha = 0.7f)
                            )
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SoftCreamBadge),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = AccentOrangeRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                onLoginClick()
                            }
                        ),
                        trailingIcon = {
                            IconButton(onClick = onTogglePasswordVisible) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle password visibility",
                                    tint = MutedTextGray
                                )
                            }
                        },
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

                    Spacer(modifier = Modifier.height(8.dp))

                    // Options Row: Keep Signed In & Forgot Password
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { onKeepSignedInChange(!keepSignedIn) }
                        ) {
                            Checkbox(
                                checked = keepSignedIn,
                                onCheckedChange = onKeepSignedInChange,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = AccentOrangeRed,
                                    uncheckedColor = MutedTextGray
                                )
                            )
                            Text(
                                text = "Keep me signed in",
                                fontSize = 12.sp,
                                color = TextDarkBrown
                            )
                        }

                        Text(
                            text = "Forgot Password?",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentOrangeRed,
                            modifier = Modifier.clickable { onForgotPasswordClick() }
                        )
                    }

                    // Error Message Display
                    errorMessage?.let { msg ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFFEBEE),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = Color(0xFFC62828),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = msg,
                                    color = Color(0xFFC62828),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Login Action Button
                    Button(
                        onClick = onLoginClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = CircleShape,
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentOrangeRed,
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

                    Spacer(modifier = Modifier.height(22.dp))

                    // Register Footer Link
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Don't have an account? ",
                            fontSize = 13.sp,
                            color = MutedTextGray
                        )
                        Text(
                            text = "Register",
                            fontSize = 13.sp,
                            color = AccentOrangeRed,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { onRegisterClick() }
                        )
                    }
                }
            }
        }
    }
}