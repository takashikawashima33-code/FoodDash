package com.fooddash.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fooddash.app.viewmodel.OrderTrackingViewModel
import com.fooddash.app.viewmodel.RatingViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RatingScreen(
    orderId: String,
    orderTrackingViewModel: OrderTrackingViewModel,
    ratingViewModel: RatingViewModel,
    onBack: () -> Unit,
    onSubmitted: () -> Unit
) {
    androidx.compose.runtime.LaunchedEffect(orderId) { orderTrackingViewModel.track(orderId) }
    val itemName = orderTrackingViewModel.order?.items?.firstOrNull()?.name ?: "Your Order"
    val viewModel = ratingViewModel
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Rate Your Order") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(horizontal = 20.dp).fillMaxSize()) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFE0E0E0)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.BrokenImage, contentDescription = null, tint = Color.Gray) }
                Spacer(Modifier.width(12.dp))
                Text(itemName, fontWeight = FontWeight.Medium)
            }

            Spacer(Modifier.height(24.dp))
            Text("How was your food?", fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            StarRow(rating = viewModel.foodRating, onRate = { viewModel.foodRating = it })

            Spacer(Modifier.height(20.dp))
            Text("How was the vendor?", fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            StarRow(rating = viewModel.vendorRating, onRate = { viewModel.vendorRating = it })

            Spacer(Modifier.height(20.dp))
            Text("Your Feedback (optional)", fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = viewModel.comment,
                onValueChange = { viewModel.comment = it },
                modifier = Modifier.fillMaxWidth().height(100.dp),
                placeholder = { Text("Write your comments...") }
            )

            viewModel.errorMessage?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            Spacer(Modifier.height(24.dp))
            if (viewModel.submitted) {
                Text("Thanks for your feedback!", color = Color(0xFF2E7D32), fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onSubmitted, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Text("Done")
                }
            } else {
                Button(
                    onClick = { viewModel.submit(orderId, itemName) },
                    enabled = !viewModel.isSubmitting,
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    if (viewModel.isSubmitting) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Submit Feedback")
                    }
                }
            }
        }
    }
}

@Composable
private fun StarRow(rating: Int, onRate: (Int) -> Unit) {
    Row {
        for (i in 1..5) {
            IconButton(onClick = { onRate(i) }) {
                Icon(
                    if (i <= rating) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = "$i star${if (i > 1) "s" else ""}",
                    tint = if (i <= rating) Color(0xFFFFC107) else Color.Gray
                )
            }
        }
    }
}