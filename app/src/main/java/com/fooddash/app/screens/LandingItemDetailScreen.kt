package com.fooddash.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fooddash.app.ui.theme.Brown50
import com.fooddash.app.ui.theme.Brown90
import com.fooddash.app.ui.theme.Cream10
import com.fooddash.app.ui.theme.Orange60
import com.fooddash.app.viewmodel.LandingItemDetailViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LandingItemDetailScreen(
    itemId: String,
    viewModel: LandingItemDetailViewModel,
    onBack: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToRegister: () -> Unit
) {
    val item by viewModel.itemState.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    var isDescriptionExpanded by rememberSaveable { mutableStateOf(false) }
    var showAuthBottomSheet by rememberSaveable { mutableStateOf(false) }
    var showHowItWorksBottomSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(itemId) {
        viewModel.loadItem(itemId)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Cream10)
    ) {
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Orange60)
            }
        } else if (item == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Item not found or unavailable.", color = Brown50, fontSize = 16.sp)
            }
        } else {
            val currentItem = item!!
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 90.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = currentItem.imageUrl,
                        contentDescription = currentItem.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .background(Cream10)
                    )
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .padding(16.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    ) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = Brown90)
                    }
                }

                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentItem.name,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = Brown90,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "P${currentItem.price.toInt()}",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Orange60
                        )
                    }

                    if (currentItem.category.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .background(Orange60.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(text = currentItem.category, fontSize = 12.sp, color = Orange60, fontWeight = FontWeight.Medium)
                        }
                    }

                    if (currentItem.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = currentItem.description,
                            fontSize = 15.sp,
                            color = Brown50,
                            maxLines = if (isDescriptionExpanded) Int.MAX_VALUE else 3
                        )
                        if (currentItem.description.length > 120) {
                            Text(
                                text = if (isDescriptionExpanded) "Show less" else "Read more",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Orange60,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .clickable { isDescriptionExpanded = !isDescriptionExpanded }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(text = "Details", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Brown90)
                            Spacer(modifier = Modifier.height(12.dp))

                            DetailRow(icon = Icons.Default.Schedule, title = "Available today")
                            Divider(color = Cream10, modifier = Modifier.padding(vertical = 8.dp))
                            DetailRow(icon = Icons.Default.Storefront, title = "Pickup only, no delivery")
                            Divider(color = Cream10, modifier = Modifier.padding(vertical = 8.dp))
                            DetailRow(icon = Icons.Default.CreditCard, title = "Pay online with GCash or card")
                            Divider(color = Cream10, modifier = Modifier.padding(vertical = 8.dp))
                            DetailRowWithTrailing(icon = Icons.Default.Person, title = "Ensure you're logged in", trailingIcon = Icons.Default.Close, trailingTint = Color.Red)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showHowItWorksBottomSheet = true },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "How it works", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Brown90)
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = Brown50)
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Button(
                    onClick = {
                        runCatching {
                            viewModel.savePendingIntentAndProceed(currentItem.id)
                        }
                        showAuthBottomSheet = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Orange60),
                    shape = RoundedCornerShape(26.dp)
                ) {
                    Text("Login / Register", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showAuthBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAuthBottomSheet = false },
            containerColor = Cream10
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = "Log in or create an account", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Brown90)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "Sign in to add this item directly to your cart.", fontSize = 14.sp, color = Brown50)
                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        showAuthBottomSheet = false
                        onNavigateToLogin()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Orange60),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Log in", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        showAuthBottomSheet = false
                        onNavigateToRegister()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Create account", fontSize = 16.sp, color = Brown90, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showHowItWorksBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showHowItWorksBottomSheet = false },
            containerColor = Cream10
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(text = "How Ordering Works", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Brown90)
                Spacer(modifier = Modifier.height(16.dp))

                StepRow(number = "1", title = "Log in or create an account.")
                Spacer(modifier = Modifier.height(12.dp))
                StepRow(number = "2", title = "We add this item to your cart automatically.")
                Spacer(modifier = Modifier.height(12.dp))
                StepRow(number = "3", title = "Choose your pickup time and pay online securely.")
                Spacer(modifier = Modifier.height(12.dp))
                StepRow(number = "4", title = "Pick up your fresh order when it's ready at the canteen.")
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun DetailRow(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = null, tint = Orange60, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = title, fontSize = 14.sp, color = Brown90, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun DetailRowWithTrailing(icon: ImageVector, title: String, trailingIcon: ImageVector, trailingTint: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = null, tint = Orange60, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(text = title, fontSize = 14.sp, color = Brown90, fontWeight = FontWeight.Medium)
        }
        Icon(imageVector = trailingIcon, contentDescription = null, tint = trailingTint, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun StepRow(number: String, title: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Orange60),
            contentAlignment = Alignment.Center
        ) {
            Text(text = number, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = title, fontSize = 14.sp, color = Brown90, modifier = Modifier.weight(1f))
    }
}