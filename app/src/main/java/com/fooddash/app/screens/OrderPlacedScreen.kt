package com.fooddash.app.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun OrderPlacedScreen(orderId: String, onBackToHome: () -> Unit, onTrackOrder: () -> Unit) {
    Scaffold { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = Color(0xFF2E7D32),
                modifier = Modifier.size(72.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text("Order Placed!", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Order #${orderId.take(6).uppercase()}", color = Color.Gray)
            Spacer(Modifier.height(8.dp))
            Text(
                "We'll notify you once it's being prepared.",
                color = Color.Gray
            )
            Spacer(Modifier.height(32.dp))
            Button(onClick = onTrackOrder, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Text("Track Order")
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onBackToHome, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Text("Back to Home")
            }
        }
    }
}