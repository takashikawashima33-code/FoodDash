package com.fooddash.app.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fooddash.app.viewmodel.OrderTrackingViewModel
import com.fooddash.app.viewmodel.RatingViewModel
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RatingScreen(
    orderId: String,
    orderTrackingViewModel: OrderTrackingViewModel,
    ratingViewModel: RatingViewModel,
    onBack: () -> Unit,
    onSubmitted: () -> Unit
) {
    LaunchedEffect(orderId) { orderTrackingViewModel.track(orderId) }
    val firstItem = orderTrackingViewModel.order?.displayItems?.firstOrNull()
    val itemName = firstItem?.name ?: "Your Order"
    val viewModel = ratingViewModel

    var itemImageUrl by remember { mutableStateOf("") }
    LaunchedEffect(orderTrackingViewModel.order) {
        val item = orderTrackingViewModel.order?.displayItems?.firstOrNull()
        if (item != null) {
            try {
                val db = FirebaseFirestore.getInstance()
                if (item.itemId.isNotBlank()) {
                    val doc = db.collection("menuItems").document(item.itemId).get().await()
                    if (doc.exists()) {
                        itemImageUrl = doc.getString("imageUrl").orEmpty()
                    }
                }
                if (itemImageUrl.isBlank() && item.name.isNotBlank()) {
                    val snap = db.collection("menuItems").get().await()
                    val match = snap.documents.firstOrNull { it.getString("name").orEmpty().equals(item.name, true) }
                    if (match != null) {
                        itemImageUrl = match.getString("imageUrl").orEmpty()
                    }
                }
            } catch (_: Exception) {}
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Rate Your Order") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .padding(horizontal = 20.dp)
                    .fillMaxSize()
            ) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFE0E0E0)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (itemImageUrl.isNotBlank()) {
                            AsyncImage(
                                model = itemImageUrl,
                                contentDescription = itemName,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(Icons.Filled.BrokenImage, contentDescription = null, tint = Color.Gray)
                        }
                    }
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    placeholder = { Text("Write your comments...") }
                )

                viewModel.errorMessage?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }

                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = { viewModel.submit(orderId, itemName) },
                    enabled = !viewModel.isSubmitting && !viewModel.submitted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    if (viewModel.isSubmitting) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Submit Feedback")
                    }
                }
            }
        }

        FeedbackConfirmationOverlay(
            visible = viewModel.submitted,
            itemName = itemName,
            foodRating = viewModel.foodRating,
            vendorRating = viewModel.vendorRating,
            feedbackText = viewModel.comment,
            onDoneClick = onSubmitted
        )
    }
}

@Composable
private fun FeedbackConfirmationOverlay(
    visible: Boolean,
    itemName: String,
    foodRating: Int,
    vendorRating: Int,
    feedbackText: String,
    onDoneClick: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.52f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(Color(0xFFE8F5E9), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Feedback Submitted",
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Thanks for your feedback!",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF391713),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Your review for $itemName has been recorded.",
                        fontSize = 13.sp,
                        color = Color(0xFF6B6B6B),
                        textAlign = TextAlign.Center
                    )

                    if (foodRating > 0 || vendorRating > 0 || feedbackText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFFFF8EE),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (foodRating > 0) {
                                    Text(
                                        text = "Food Rating: $foodRating / 5 ★",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF391713)
                                    )
                                }
                                if (vendorRating > 0) {
                                    Text(
                                        text = "Vendor Rating: $vendorRating / 5 ★",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF391713)
                                    )
                                }
                                if (feedbackText.isNotBlank()) {
                                    Text(
                                        text = "\"${feedbackText.trim()}\"",
                                        fontSize = 12.sp,
                                        color = Color(0xFF6B6B6B)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    Button(
                        onClick = onDoneClick,
                        shape = RoundedCornerShape(50.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFE95322)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(
                            text = "Done",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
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