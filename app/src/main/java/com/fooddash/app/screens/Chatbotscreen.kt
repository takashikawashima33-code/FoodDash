package com.fooddash.app.screens.admin.chatbot

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.fooddash.app.model.ChatMessage
import com.fooddash.app.model.SenderRole
import com.fooddash.app.ui.theme.*
import com.fooddash.app.viewmodel.ChatbotViewModel
import com.fooddash.app.viewmodel.ChatSession
import com.fooddash.app.viewmodel.formatSessionTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatbotScreen(
    viewModel: ChatbotViewModel,
    navController: NavHostController
) {
    val messages        by viewModel.messages.collectAsState()
    val isLoading       by viewModel.isLoading.collectAsState()
    val error           by viewModel.error.collectAsState()
    val suggestionChips by viewModel.suggestionChips.collectAsState()
    val showHistory     by viewModel.showHistory.collectAsState()
    val sessions        by viewModel.sessions.collectAsState()
    val isLoadingSessions by viewModel.isLoadingSessions.collectAsState()

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    var showClearDialog by remember { mutableStateOf(false) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    // History panel slides over the chat
    if (showHistory) {
        ChatHistoryPanel(
            sessions = sessions,
            isLoading = isLoadingSessions,
            onClose = { viewModel.closeHistory() },
            onOpenSession = { viewModel.openSession(it) },
            onDeleteSession = { viewModel.deleteSession(it) },
            onNewChat = { viewModel.startNewChat() }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Brush.radialGradient(colors = listOf(Orange60, Brown70))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("AI", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("FoodDash AI", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Brown90)
                            Text("SPCBA Campus Canteen Assistant", fontSize = 11.sp, color = Brown50)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Brown90)
                    }
                },
                actions = {
                    // History button
                    IconButton(onClick = { viewModel.openHistory() }) {
                        Icon(Icons.Filled.History, contentDescription = "Chat history", tint = Brown70)
                    }
                    // New chat button
                    IconButton(onClick = { viewModel.startNewChat() }) {
                        Icon(Icons.Filled.Add, contentDescription = "New chat", tint = Orange60)
                    }
                    // Clear current chat
                    IconButton(onClick = { showClearDialog = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Clear chat", tint = Brown50)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = Color(0xFFF5F5F5)
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                if (messages.isEmpty()) {
                    item { WelcomeBanner() }
                }

                items(messages, key = { it.id }) { message ->
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 })
                    ) {
                        ChatMessageBubble(message = message)
                    }
                }

                if (isLoading) {
                    item { TypingIndicatorBubble() }
                }

                error?.let { err ->
                    item { ErrorBubble(errorMessage = err, onRetry = { viewModel.retryLastMessage() }) }
                }
            }

            if (suggestionChips.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestionChips.forEach { chipText ->
                        SuggestionChip(
                            onClick = { viewModel.sendMessage(chipText) },
                            label = { Text(chipText, fontSize = 12.sp, color = Brown70, fontWeight = FontWeight.Medium) },
                            shape = RoundedCornerShape(20.dp),
                            colors = SuggestionChipDefaults.suggestionChipColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, Orange60.copy(alpha = 0.4f)),
                            modifier = Modifier.height(36.dp)
                        )
                    }
                }
            }

            // Input bar
            Surface(modifier = Modifier.fillMaxWidth(), color = Color.White, shadowElevation = 8.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Ask me anything about food...", color = Brown50, fontSize = 14.sp) },
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFFF8F8F8),
                            unfocusedContainerColor = Color(0xFFF8F8F8),
                            focusedBorderColor = Orange60,
                            unfocusedBorderColor = Color(0xFFE0E0E0),
                            focusedTextColor = Brown90,
                            unfocusedTextColor = Brown90
                        ),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        maxLines = 4
                    )

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (inputText.isNotBlank())
                                    Brush.linearGradient(colors = listOf(Orange60, Brown70))
                                else
                                    Brush.linearGradient(colors = listOf(Color(0xFFCCCCCC), Color(0xFFCCCCCC)))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        IconButton(
                            onClick = {
                                if (inputText.isNotBlank()) {
                                    viewModel.sendMessage(inputText)
                                    inputText = ""
                                }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear conversation?", color = Brown90, fontWeight = FontWeight.Bold) },
            text = { Text("This will permanently delete this conversation.", color = Brown70, fontSize = 14.sp) },
            confirmButton = {
                Button(
                    onClick = { showClearDialog = false; viewModel.clearChat() },
                    colors = ButtonDefaults.buttonColors(containerColor = Orange60),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Clear", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel", color = Brown50) }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp)
        )
    }
}

// ── History Panel ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatHistoryPanel(
    sessions: List<ChatSession>,
    isLoading: Boolean,
    onClose: () -> Unit,
    onOpenSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onNewChat: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Chat History", fontWeight = FontWeight.Bold, color = Brown90) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Brown90)
                    }
                },
                actions = {
                    Button(
                        onClick = onNewChat,
                        colors = ButtonDefaults.buttonColors(containerColor = Orange60),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.padding(end = 8.dp).height(36.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Chat", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = Color(0xFFF5F5F5)
    ) { padding ->
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Orange60)
            }
        } else if (sessions.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("💬", fontSize = 48.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("No past conversations", fontWeight = FontWeight.Bold, color = Brown90, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Start a new chat to get help", color = Brown50, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onNewChat,
                        colors = ButtonDefaults.buttonColors(containerColor = Orange60),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Start Chat", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        "${sessions.size} conversation${if (sessions.size != 1) "s" else ""}",
                        fontSize = 12.sp,
                        color = Brown50,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                items(sessions, key = { it.sessionId }) { session ->
                    SessionCard(
                        session = session,
                        onOpen = { onOpenSession(session.sessionId) },
                        onDelete = { onDeleteSession(session.sessionId) }
                    )
                }
            }
        }
    }
}

@Composable
fun SessionCard(
    session: ChatSession,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Chat icon
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Orange60.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Text("💬", fontSize = 20.sp)
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        formatSessionTime(session.timestamp),
                        fontSize = 12.sp,
                        color = Brown50,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "${session.messageCount} msg${if (session.messageCount != 1) "s" else ""}",
                        fontSize = 11.sp,
                        color = Brown50
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    session.preview,
                    fontSize = 13.sp,
                    color = Brown70,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )
            }

            IconButton(
                onClick = { showDeleteConfirm = true },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Brown50, modifier = Modifier.size(18.dp))
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete conversation?", color = Brown90, fontWeight = FontWeight.Bold) },
            text = { Text("This conversation will be permanently deleted.", color = Brown70, fontSize = 14.sp) },
            confirmButton = {
                Button(
                    onClick = { showDeleteConfirm = false; onDelete() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFCC3333)),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Delete", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel", color = Brown50) }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp)
        )
    }
}

// ── Chat bubble composables (same as before) ─────────────────────────────────

@Composable
fun WelcomeBanner() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(72.dp).clip(CircleShape)
                .background(Brush.radialGradient(colors = listOf(Orange60, Brown70))),
            contentAlignment = Alignment.Center
        ) { Text("🍽️", fontSize = 32.sp) }
        Spacer(modifier = Modifier.height(12.dp))
        Text("FoodDash AI", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = Brown90)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "Your SPCBA canteen assistant.\nAsk me about menus, orders, and payments.",
            fontSize = 13.sp, color = Brown50, textAlign = TextAlign.Center, lineHeight = 18.sp
        )
        Spacer(modifier = Modifier.height(20.dp))
        listOf("🍟  What food is available?", "📦  Where's my order?", "💳  How do I pay?").forEach { hint ->
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp), color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFEEEEEE)), shadowElevation = 1.dp
            ) {
                Text(hint, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), fontSize = 13.sp, color = Brown70)
            }
        }
    }
}

@Composable
fun ChatMessageBubble(message: ChatMessage) {
    val isUser = message.role == SenderRole.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isUser) {
            Box(
                modifier = Modifier.size(28.dp).clip(CircleShape)
                    .background(Brush.radialGradient(colors = listOf(Orange60, Brown70))),
                contentAlignment = Alignment.Center
            ) { Text("AI", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = Color.White) }
            Spacer(modifier = Modifier.width(6.dp))
        }
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp, topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) Orange60 else Color.White,
            shadowElevation = if (isUser) 0.dp else 2.dp,
            border = if (isUser) null else BorderStroke(1.dp, Color(0xFFF0F0F0)),
            modifier = Modifier.widthIn(max = 272.dp)
        ) {
            Text(
                text = message.text,
                color = if (isUser) Color.White else Brown90,
                fontSize = 14.sp, lineHeight = 20.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
fun TypingIndicatorBubble() {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start, verticalAlignment = Alignment.Bottom) {
        Box(
            modifier = Modifier.size(28.dp).clip(CircleShape)
                .background(Brush.radialGradient(colors = listOf(Orange60, Brown70))),
            contentAlignment = Alignment.Center
        ) { Text("AI", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = Color.White) }
        Spacer(modifier = Modifier.width(6.dp))
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp),
            color = Color.White, shadowElevation = 2.dp, border = BorderStroke(1.dp, Color(0xFFF0F0F0))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val infiniteTransition = rememberInfiniteTransition(label = "typing")
                listOf(0, 150, 300).forEach { delay ->
                    val alpha by infiniteTransition.animateFloat(
                        initialValue = 0.3f, targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(600, easing = EaseInOut),
                            repeatMode = RepeatMode.Reverse,
                            initialStartOffset = StartOffset(delay)
                        ), label = "dot_$delay"
                    )
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(Orange60.copy(alpha = alpha)))
                }
            }
        }
    }
}

@Composable
fun ErrorBubble(errorMessage: String, onRetry: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFFFF0F0),
            border = BorderStroke(1.dp, Color(0xFFFFCCCC))
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("⚠️ $errorMessage", color = Color(0xFFCC3333), fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = onRetry, colors = ButtonDefaults.textButtonColors(contentColor = Orange60)) {
                    Text("Try again", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}