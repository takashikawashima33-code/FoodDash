package com.fooddash.app.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.ui.theme.*
import com.fooddash.app.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangePasswordScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    var currentPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }

    Scaffold(
        containerColor = Cream10,
        topBar = {
            TopAppBar(
                title = { Text("Change Password", color = Brown90) },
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
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OutlinedTextField(
                value = currentPass, onValueChange = { currentPass = it },
                label = { Text("Current Password") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Cream20, unfocusedContainerColor = Cream20,
                    focusedBorderColor = Orange60, unfocusedBorderColor = CreamBorder,
                    focusedTextColor = Brown90, unfocusedTextColor = Brown90
                )
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = newPass, onValueChange = { newPass = it },
                label = { Text("New Password (min 6 chars)") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Cream20, unfocusedContainerColor = Cream20,
                    focusedBorderColor = Orange60, unfocusedBorderColor = CreamBorder,
                    focusedTextColor = Brown90, unfocusedTextColor = Brown90
                )
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = confirmPass, onValueChange = { confirmPass = it },
                label = { Text("Confirm New Password") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Cream20, unfocusedContainerColor = Cream20,
                    focusedBorderColor = Orange60, unfocusedBorderColor = CreamBorder,
                    focusedTextColor = Brown90, unfocusedTextColor = Brown90
                )
            )

            viewModel.errorMessage?.let { Spacer(modifier = Modifier.height(8.dp)); Text(it, color = StatusCancelled) }
            viewModel.successMessage?.let { Spacer(modifier = Modifier.height(8.dp)); Text(it, color = StatusCompleted) }

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = { viewModel.changePassword(currentPass, newPass, confirmPass) { onBack() } },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Brown70)
            ) {
                if (viewModel.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White)
                } else {
                    Text("Update Password", color = Color.White, fontSize = 16.sp)
                }
            }
        }
    }
}