package com.fooddash.app.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.R
import com.fooddash.app.screens.common.RegisterAnimatedBackground
import com.fooddash.app.ui.theme.*
import com.fooddash.app.viewmodel.AuthStatus
import com.fooddash.app.viewmodel.AuthViewModel

// ── Brand colors ──────────────────────────────────────────────────────────────
private val BrandOrange = Color(0xFFF4820A)
private val BrandOrangeLight = Color(0xFFFFB347)
private val CardBg = Color(0xFFFFFBF7)

private val roleOptions = listOf("Customer", "Admin")

// ── Password strength ─────────────────────────────────────────────────────────
private enum class PasswordStrength(
    val label: String,
    val color: Color,
    val fraction: Float
) {
    EMPTY("", Color.Transparent, 0f),
    WEAK("Weak", Color(0xFFE53935), 0.25f),
    FAIR("Fair", Color(0xFFFF9800), 0.50f),
    GOOD("Good", Color(0xFF43A047), 0.75f),
    STRONG("Strong", Color(0xFF1B5E20), 1.00f)
}

private fun evaluatePasswordStrength(password: String): PasswordStrength {
    if (password.isEmpty()) return PasswordStrength.EMPTY
    var score = 0
    if (password.length >= 8)                          score++
    if (password.any { it.isUpperCase() })             score++
    if (password.any { it.isDigit() })                 score++
    return when (score) {
        0    -> PasswordStrength.WEAK
        1    -> PasswordStrength.FAIR
        2    -> PasswordStrength.GOOD
        else -> PasswordStrength.STRONG
    }
}

private fun sanitizeFullName(raw: String): String =
    raw.filter { ch ->
        ch.isLetter() || ch.isWhitespace() || ch == '.' || ch == '-' || ch == '\''
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    viewModel: AuthViewModel,
    onRegisterSuccess: () -> Unit,
    onNavigateToLogin: () -> Unit
) {
    var fullName          by remember { mutableStateOf("") }
    var email             by remember { mutableStateOf("") }
    var password          by remember { mutableStateOf("") }
    var confirmPassword   by remember { mutableStateOf("") }
    var passwordVisible   by remember { mutableStateOf(false) }
    var confirmVisible    by remember { mutableStateOf(false) }
    var role              by remember { mutableStateOf(roleOptions.first()) }
    var roleMenuExpanded  by remember { mutableStateOf(false) }
    var adminPasscode     by remember { mutableStateOf("") }

    val passwordsMatch   = password == confirmPassword
    val strength         = evaluatePasswordStrength(password)

    // Animated bar width fraction
    val barFraction by animateFloatAsState(
        targetValue  = strength.fraction,
        animationSpec = tween(400),
        label        = "strength_bar"
    )
    val barColor by animateColorAsState(
        targetValue  = strength.color,
        animationSpec = tween(400),
        label        = "strength_color"
    )

    // Password rule checks
    val hasMinLength           = password.length >= 8
    val hasUppercase           = password.any { it.isUpperCase() }
    val hasNumber              = password.any { it.isDigit() }
    val isPasswordStrongEnough = hasMinLength && hasUppercase && hasNumber

    RegisterAnimatedBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {},
                    navigationIcon = {
                        IconButton(onClick = onNavigateToLogin) {
                            Icon(Icons.Filled.ArrowBack, "Back", tint = Brown90)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    )
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .padding(horizontal = 22.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // ── Logo ──────────────────────────────────────────────────────
                Box(
                    modifier = Modifier
                        .size(90.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(BrandOrange, BrandOrangeLight)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo1),
                        contentDescription = "FoodDash Logo",
                        modifier = Modifier
                            .size(74.dp)
                            .clip(RoundedCornerShape(18.dp)),
                        contentScale = ContentScale.Fit
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    "Create Account",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Brown90
                )
                Text(
                    "Join FoodDash today!",
                    fontSize = 14.sp,
                    color = Brown50
                )

                Spacer(Modifier.height(20.dp))

                // ── Form card ─────────────────────────────────────────────────
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = CardBg.copy(alpha = 0.93f),
                    tonalElevation = 6.dp,
                    border = androidx.compose.foundation.BorderStroke(
                        1.5.dp, BrandOrange.copy(alpha = 0.20f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {

                        // Full name (letters & spaces only — no numbers)
                        RegisterField(
                            label = "Full Name",
                            value = fullName,
                            onValueChange = { fullName = sanitizeFullName(it) },
                            placeholder = "e.g. Juan dela Cruz",
                            leadingIcon = {
                                Icon(Icons.Filled.Person, null,
                                    tint = BrandOrange, modifier = Modifier.size(20.dp))
                            }
                        )

                        // Email
                        RegisterField(
                            label = "Email",
                            value = email,
                            onValueChange = { email = it.filterNot { c -> c == ' ' } },
                            placeholder = "enter your email",
                            keyboardType = KeyboardType.Email,
                            leadingIcon = {
                                Icon(Icons.Filled.Email, null,
                                    tint = BrandOrange, modifier = Modifier.size(20.dp))
                            }
                        )

                        // Password
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FieldLabel("Password")
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it.filterNot { c -> c == ' ' } },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                isError = password.isNotEmpty() && !isPasswordStrongEnough,
                                placeholder = {
                                    Text("enter your password",
                                        color = Brown50.copy(alpha = 0.5f), fontSize = 13.sp)
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.Lock, null,
                                        tint = BrandOrange, modifier = Modifier.size(20.dp))
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { passwordVisible = !passwordVisible }
                                    ) {
                                        Icon(
                                            if (passwordVisible) Icons.Filled.VisibilityOff
                                            else Icons.Filled.Visibility,
                                            null, tint = Brown50,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible)
                                    VisualTransformation.None
                                else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors()
                            )

                            // ── Strength bar ──────────────────────────────────
                            if (password.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(5.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFE0E0E0))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(barFraction)
                                                .clip(CircleShape)
                                                .background(barColor)
                                        )
                                    }
                                    Text(
                                        text = strength.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = barColor
                                    )
                                }
                            }

                            // ── Rule checklist ────────────────────────────────
                            Column(
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                PasswordRule("At least 8 characters", hasMinLength)
                                PasswordRule("One capital letter",    hasUppercase)
                                PasswordRule("One number",            hasNumber)
                            }

                            if (password.isNotEmpty() && !isPasswordStrongEnough) {
                                Text(
                                    text = "Complete all password requirements above to register.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(start = 2.dp)
                                )
                            }
                        }

                        // Confirm password
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FieldLabel("Confirm Password")
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = {
                                    confirmPassword = it.filterNot { c -> c == ' ' }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                isError = confirmPassword.isNotEmpty() && !passwordsMatch,
                                placeholder = {
                                    Text("re-enter your password",
                                        color = Brown50.copy(alpha = 0.5f), fontSize = 13.sp)
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.Lock, null,
                                        tint = BrandOrange, modifier = Modifier.size(20.dp))
                                },
                                trailingIcon = {
                                    IconButton(onClick = { confirmVisible = !confirmVisible }) {
                                        Icon(
                                            if (confirmVisible) Icons.Filled.VisibilityOff
                                            else Icons.Filled.Visibility,
                                            null, tint = Brown50,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                },
                                visualTransformation = if (confirmVisible)
                                    VisualTransformation.None
                                else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors()
                            )
                            if (confirmPassword.isNotEmpty() && !passwordsMatch) {
                                Text(
                                    "Passwords do not match",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                            if (confirmPassword.isNotEmpty() && passwordsMatch) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(start = 4.dp)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, null,
                                        tint = Color(0xFF43A047),
                                        modifier = Modifier.size(14.dp))
                                    Text("Passwords match", fontSize = 11.sp,
                                        color = Color(0xFF43A047),
                                        fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        // Role selector
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FieldLabel("Role")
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
                                        Icon(Icons.Filled.Badge, null,
                                            tint = BrandOrange, modifier = Modifier.size(20.dp))
                                    },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(
                                            expanded = roleMenuExpanded
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors()
                                )
                                ExposedDropdownMenu(
                                    expanded = roleMenuExpanded,
                                    onDismissRequest = { roleMenuExpanded = false },
                                    modifier = Modifier.background(CardBg)
                                ) {
                                    roleOptions.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option, color = Brown90) },
                                            onClick = {
                                                role = option
                                                roleMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Admin passcode
                        if (role == "Admin") {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FieldLabel("Admin Security Passcode")
                                OutlinedTextField(
                                    value = adminPasscode,
                                    onValueChange = { adminPasscode = it.trim() },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    placeholder = {
                                        Text("Ask Main Admin for passcode",
                                            color = Brown50.copy(alpha = 0.5f), fontSize = 13.sp)
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Security, null,
                                            tint = BrandOrange, modifier = Modifier.size(20.dp))
                                    },
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors()
                                )
                                Text(
                                    "* Admin accounts require a valid passcode from the primary admin.",
                                    fontSize = 11.sp,
                                    color = BrandOrange,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }

                        // Error message
                        viewModel.errorMessage?.let {
                            Text(it, color = MaterialTheme.colorScheme.error,
                                fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }

                        Spacer(Modifier.height(4.dp))

                        // Register button
                        Button(
                            onClick = {
                                viewModel.clearMessages()
                                if (!isPasswordStrongEnough || password != confirmPassword) return@Button
                                viewModel.register(
                                    fullName    = fullName.trim(),
                                    email       = email,
                                    password    = password,
                                    role        = role,
                                    adminPasscode = if (role == "Admin") adminPasscode else null,
                                    onSuccess   = onRegisterSuccess
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandOrange,
                                contentColor   = Color.White
                            ),
                            enabled = viewModel.status != AuthStatus.LOADING &&
                                    isPasswordStrongEnough &&
                                    passwordsMatch &&
                                    fullName.isNotBlank() &&
                                    email.isNotEmpty()
                        ) {
                            if (viewModel.status == AuthStatus.LOADING) {
                                CircularProgressIndicator(
                                    modifier  = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color     = Color.White
                                )
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.HowToReg, null,
                                        modifier = Modifier.size(20.dp))
                                    Text("Create Account", fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Login link
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment     = Alignment.CenterVertically
                ) {
                    Text("Already have an account? ", fontSize = 14.sp, color = Brown50)
                    Text(
                        "Login",
                        fontSize = 14.sp,
                        color = BrandOrange,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onNavigateToLogin() }
                    )
                }

                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

@Composable
private fun FieldLabel(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Brown90)
}

@Composable
private fun RegisterField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    leadingIcon: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FieldLabel(label)
        OutlinedTextField(
            value         = value,
            onValueChange = onValueChange,
            modifier      = Modifier.fillMaxWidth(),
            singleLine    = true,
            placeholder   = {
                Text(placeholder, color = Brown50.copy(alpha = 0.5f), fontSize = 13.sp)
            },
            leadingIcon   = leadingIcon,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape  = RoundedCornerShape(14.dp),
            colors = fieldColors()
        )
    }
}

/** Single password requirement row with animated check/cross */
@Composable
private fun PasswordRule(text: String, satisfied: Boolean) {
    val color by animateColorAsState(
        targetValue  = if (satisfied) Color(0xFF43A047) else Color(0xFF9E9E9E),
        animationSpec = tween(300),
        label        = "rule_color"
    )
    Row(
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = if (satisfied) Icons.Filled.CheckCircle
            else Icons.Filled.RadioButtonUnchecked,
            contentDescription = null,
            tint   = color,
            modifier = Modifier.size(14.dp)
        )
        Text(text, fontSize = 11.sp, color = color)
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor   = Color(0xFFFFFBF7),
    unfocusedContainerColor = Color(0xFFFFFBF7),
    focusedBorderColor      = Color(0xFFF4820A),
    unfocusedBorderColor    = Color(0xFFE8D5C4),
    focusedTextColor        = Brown90,
    unfocusedTextColor      = Brown90
)