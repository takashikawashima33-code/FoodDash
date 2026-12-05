package com.fooddash.app.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.fooddash.app.navigation.Routes
import com.fooddash.app.screens.admin.components.PrimaryOrange
import com.fooddash.app.screens.admin.components.TextDark
import com.fooddash.app.screens.admin.components.TextMuted
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ActivityLogEntry(
    val id: String = "",
    val title: String = "",
    val details: String = "",
    val type: String = "", // "ADD_MENU", "RESTOCK", "UPDATE_MENU"
    val performedBy: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

class AdminActivityLogViewModel : ViewModel() {
    private val db = FirebaseFirestore.getInstance()

    private val _logs = MutableStateFlow<List<ActivityLogEntry>>(emptyList())
    val logs: StateFlow<List<ActivityLogEntry>> = _logs.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    var selectedTab by mutableStateOf(0)

    init {
        observeLogs()
    }

    private fun observeLogs() {
        db.collection("activity_logs")
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    _isLoading.value = false
                    return@addSnapshotListener
                }

                val list = snapshot.documents.mapNotNull { doc ->
                    val id = doc.id
                    val title = doc.getString("title") ?: "Activity Log"
                    val details = doc.getString("details") ?: ""
                    val type = doc.getString("type") ?: "GENERAL"
                    val performedBy = doc.getString("performedBy") ?: "Admin"
                    val createdAtMillis = doc.getLong("createdAtMillis") ?: System.currentTimeMillis()

                    ActivityLogEntry(
                        id = id,
                        title = title,
                        details = details,
                        type = type,
                        performedBy = performedBy,
                        createdAtMillis = createdAtMillis
                    )
                }

                _logs.value = list
                _isLoading.value = false
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminActivityLogScreen(
    viewModel: AdminActivityLogViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    navController: NavHostController,
    onTabSelected: (AdminTab) -> Unit
) {
    val logs by viewModel.logs.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    val filteredLogs = remember(logs, viewModel.selectedTab) {
        when (viewModel.selectedTab) {
            1 -> logs.filter { it.type == "ADD_MENU" }
            2 -> logs.filter { it.type == "RESTOCK" || it.type == "UPDATE_MENU" }
            else -> logs
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Menu & Stock History", fontWeight = FontWeight.Bold, color = TextDark) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextDark)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = {
            AdminBottomBar(
                current = AdminTab.DASHBOARD,
                onTabSelected = onTabSelected
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            TabRow(
                selectedTabIndex = viewModel.selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = PrimaryOrange
            ) {
                Tab(
                    selected = viewModel.selectedTab == 0,
                    onClick = { viewModel.selectedTab = 0 },
                    text = { Text("All Logs", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = viewModel.selectedTab == 1,
                    onClick = { viewModel.selectedTab = 1 },
                    text = { Text("New Dishes 🍲", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = viewModel.selectedTab == 2,
                    onClick = { viewModel.selectedTab = 2 },
                    text = { Text("Restock 📦", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                )
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrimaryOrange)
                }
            } else if (filteredLogs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No history logs recorded yet.", color = TextMuted, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredLogs, key = { it.id }) { log ->
                        val iconEmoji = when (log.type) {
                            "ADD_MENU" -> "🍲"
                            "RESTOCK" -> "📦"
                            else -> "📋"
                        }
                        val iconBg = when (log.type) {
                            "ADD_MENU" -> PrimaryOrange.copy(alpha = 0.15f)
                            "RESTOCK" -> Color(0xFF2E7D32).copy(alpha = 0.15f)
                            else -> Color(0xFF1565C0).copy(alpha = 0.15f)
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                            shadowElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = iconBg,
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(text = iconEmoji, fontSize = 20.sp)
                                    }
                                }

                                Spacer(Modifier.width(14.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = log.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = TextDark
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = log.details,
                                        fontSize = 13.sp,
                                        color = TextDark.copy(alpha = 0.85f)
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "By: ${log.performedBy}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TextMuted
                                        )
                                        Text(
                                            text = SimpleDateFormat("MMM d, yyyy - h:mm a", Locale.getDefault()).format(Date(log.createdAtMillis)),
                                            fontSize = 11.sp,
                                            color = TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}