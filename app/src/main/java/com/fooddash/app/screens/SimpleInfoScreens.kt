package com.fooddash.app.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.ui.theme.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimpleInfoScreen(title: String, contentText: String, onBack: () -> Unit) {
    Scaffold(
        containerColor = Cream10,
        topBar = {
            TopAppBar(
                title = { Text(title, color = Brown90) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Brown90) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Cream10)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp).verticalScroll(rememberScrollState())
        ) {
            Text(contentText, fontSize = 15.sp, color = Brown90)
        }
    }
}

@Composable
fun FaqScreen(onBack: () -> Unit) = SimpleInfoScreen("FAQ", "Q: How do I order food?\nA: Browse items in Home or Categories, add to cart, and checkout!\n\nQ: How do I pick up my order?\nA: Show your order confirmation QR code at the campus canteen counter.", onBack)

@Composable
fun ContactSupportScreen(onBack: () -> Unit) = SimpleInfoScreen("Contact Support", "Need help with an order? Contact our campus canteen support team at support@fooddash.app or visit the main administrative office.", onBack)

@Composable
fun TermsAndPrivacyScreen(onBack: () -> Unit) = SimpleInfoScreen("Terms & Privacy", "FoodDash respects your privacy. All campus data is securely stored and handled according to university data privacy policies.", onBack)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSuggestionsScreen(onBack: () -> Unit) {
    var suggestionText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(successMessage, errorMessage) {
        successMessage?.let {
            snackbarHostState.showSnackbar(it)
            successMessage = null
        }
        errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            errorMessage = null
        }
    }

    Scaffold(
        containerColor = Cream10,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Share Suggestions", color = Brown90, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Brown90)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Cream10)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.ChatBubbleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "We value your feedback!",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Brown90
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Let us know how we can improve FoodDash",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = suggestionText,
                        onValueChange = { if (it.length <= 300) suggestionText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                        placeholder = {
                            Text(
                                text = "Write your suggestions...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "${suggestionText.length}/300",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = {
                    if (suggestionText.isBlank()) {
                        errorMessage = "Please enter a suggestion before submitting."
                        return@Button
                    }

                    isLoading = true
                    scope.launch {
                        try {
                            val db = FirebaseFirestore.getInstance()
                            val user = FirebaseAuth.getInstance().currentUser

                            val suggestionData = hashMapOf(
                                "userId" to (user?.uid ?: "Anonymous"),
                                "userEmail" to (user?.email ?: "student@spcba.edu.ph"),
                                "userName" to (user?.displayName ?: "Student User"),
                                "suggestion" to suggestionText.trim(),
                                "createdAt" to FieldValue.serverTimestamp()
                            )

                            db.collection("suggestions").add(suggestionData).addOnSuccessListener {
                                isLoading = false
                                suggestionText = ""
                                successMessage = "Thank you! Your suggestion has been sent to admin."
                            }.addOnFailureListener { e ->
                                isLoading = false
                                errorMessage = "Failed to send: ${e.localizedMessage}"
                            }
                        } catch (e: Exception) {
                            isLoading = false
                            errorMessage = "Error: ${e.localizedMessage}"
                        }
                    }
                },
                enabled = !isLoading && suggestionText.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    disabledContainerColor = Color.Gray.copy(alpha = 0.4f)
                )
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Submit",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}