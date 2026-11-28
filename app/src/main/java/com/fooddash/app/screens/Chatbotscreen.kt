package com.fooddash.app.screens.admin.chatbot

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.fooddash.app.R
import com.fooddash.app.model.ChatMessage
import com.fooddash.app.model.SenderRole
import com.fooddash.app.ui.theme.*
import com.fooddash.app.viewmodel.ChatbotViewModel
import com.fooddash.app.viewmodel.ChatSession
import com.fooddash.app.viewmodel.formatSessionTime

// ── Brand colors ──────────────────────────────────────────────────────────────
private val ChatOrange      = Color(0xFFF4820A)
private val ChatOrangeLight = Color(0xFFFFB347)
private val ChatBg          = Color(0xFFF6F7FB)
private val UserBubble      = Color(0xFFF4820A)
private val AiBubble        = Color.White
private val AiText          = Color(0xFF1A1A2E)
private val SubText         = Color(0xFF9E9E9E)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatbotScreen(
    viewModel: ChatbotViewModel,
    navController: NavHostController
) {
    val messages          by viewModel.messages.collectAsState()
    val isLoading         by viewModel.isLoading.collectAsState()
    val error             by viewModel.error.collectAsState()
    val suggestionChips   by viewModel.suggestionChips.collectAsState()
    val showHistory       by viewModel.showHistory.collectAsState()
    val sessions          by viewModel.sessions.collectAsState()
    val isLoadingSessions by viewModel.isLoadingSessions.collectAsState()

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    var showClearDialog by remember { mutableStateOf(false) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    if (showHistory) {
        ChatHistoryPanel(
            sessions          = sessions,
            isLoading         = isLoadingSessions,
            onClose           = { viewModel.closeHistory() },
            onOpenSession     = { viewModel.openSession(it) },
            onDeleteSession   = { viewModel.deleteSession(it) },
            onNewChat         = { viewModel.startNewChat() }
        )
        return
    }

    Scaffold(
        containerColor = ChatBg,
        topBar = {
            // ── Gradient header ───────────────────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(listOf(ChatOrange, ChatOrangeLight))
                    )
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Back
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, null, tint = Color.White)
                    }

                    // Logo circle
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.logo1),
                            contentDescription = null,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Spacer(Modifier.width(10.dp))

                    // Title
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "FoodDash AI",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = Color.White
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF69F0AE))
                            )
                            Text(
                                "Online · SPCBA Canteen",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }

                    // Action buttons
                    IconButton(onClick = { viewModel.openHistory() }) {
                        Icon(Icons.Filled.History, null, tint = Color.White)
                    }
                    IconButton(onClick = { viewModel.startNewChat() }) {
                        Icon(Icons.Filled.Add, null, tint = Color.White)
                    }
                    IconButton(onClick = { showClearDialog = true }) {
                        Icon(Icons.Filled.Delete, null,
                            tint = Color.White.copy(alpha = 0.7f))
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // ── Message list ──────────────────────────────────────────────────
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                if (messages.isEmpty()) {
                    item { WelcomeBanner() }
                }

                items(messages, key = { it.id }) { message ->
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(200)) +
                                slideInVertically(tween(250)) { it / 3 }
                    ) {
                        ChatMessageBubble(message = message)
                    }
                }

                if (isLoading) {
                    item { TypingIndicatorBubble() }
                }

                error?.let { err ->
                    item {
                        ErrorBubble(
                            errorMessage = err,
                            onRetry      = { viewModel.retryLastMessage() }
                        )
                    }
                }
            }

            // ── Suggestion chips ──────────────────────────────────────────────
            if (suggestionChips.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestionChips.forEach { chipText ->
                        SuggestionChip(
                            onClick = { viewModel.sendMessage(chipText) },
                            label = {
                                Text(
                                    chipText,
                                    fontSize = 12.sp,
                                    color = ChatOrange,
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            shape = RoundedCornerShape(20.dp),
                            colors = SuggestionChipDefaults.suggestionChipColors(
                                containerColor = ChatOrange.copy(alpha = 0.08f)
                            ),
                            border = BorderStroke(1.dp, ChatOrange.copy(alpha = 0.35f)),
                            modifier = Modifier.height(36.dp)
                        )
                    }
                }
            }

            // ── Input bar ─────────────────────────────────────────────────────
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color.White,
                shadowElevation = 12.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Text field
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                "Ask me anything about food...",
                                color = SubText,
                                fontSize = 13.sp
                            )
                        },
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor   = Color(0xFFF6F7FB),
                            unfocusedContainerColor = Color(0xFFF6F7FB),
                            focusedBorderColor      = ChatOrange,
                            unfocusedBorderColor    = Color(0xFFE8E8E8),
                            focusedTextColor        = AiText,
                            unfocusedTextColor      = AiText
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        maxLines = 4
                    )

                    // Send button
                    val canSend = inputText.isNotBlank()
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend)
                                    Brush.linearGradient(listOf(ChatOrange, ChatOrangeLight))
                                else
                                    Brush.linearGradient(
                                        listOf(Color(0xFFD0D0D0), Color(0xFFD0D0D0))
                                    )
                            )
                            .shadow(if (canSend) 4.dp else 0.dp, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        IconButton(
                            onClick = {
                                if (canSend) {
                                    viewModel.sendMessage(inputText)
                                    inputText = ""
                                }
                            },
                            modifier = Modifier.size(50.dp)
                        ) {
                            Icon(
                                Icons.Default.Send, null,
                                tint     = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Clear dialog
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = {
                Text("Clear conversation?",
                    color = AiText, fontWeight = FontWeight.Bold)
            },
            text = {
                Text("This will permanently delete this conversation.",
                    color = SubText, fontSize = 14.sp)
            },
            confirmButton = {
                Button(
                    onClick = { showClearDialog = false; viewModel.clearChat() },
                    colors = ButtonDefaults.buttonColors(containerColor = ChatOrange),
                    shape  = RoundedCornerShape(12.dp)
                ) { Text("Clear", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = SubText)
                }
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
        containerColor = ChatBg,
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(listOf(ChatOrange, ChatOrangeLight))
                    )
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.ArrowBack, null, tint = Color.White)
                    }
                    Text(
                        "Chat History",
                        fontWeight = FontWeight.Bold,
                        fontSize   = 18.sp,
                        color      = Color.White,
                        modifier   = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onNewChat,
                        colors  = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.22f)
                        ),
                        shape   = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 8.dp).height(36.dp)
                    ) {
                        Icon(Icons.Filled.Add, null,
                            modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(Modifier.width(4.dp))
                        Text("New Chat", color = Color.White, fontSize = 13.sp,
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    ) { padding ->
        if (isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator(color = ChatOrange)
            }
        } else if (sessions.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(ChatOrange.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("💬", fontSize = 36.sp)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("No past conversations", fontWeight = FontWeight.Bold,
                        color = AiText, fontSize = 16.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Start a new chat to get help", color = SubText, fontSize = 13.sp)
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = onNewChat,
                        colors = ButtonDefaults.buttonColors(containerColor = ChatOrange),
                        shape  = RoundedCornerShape(14.dp)
                    ) {
                        Text("Start Chat", color = Color.White,
                            fontWeight = FontWeight.Bold)
                    }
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
                        fontSize = 12.sp, color = SubText,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                items(sessions, key = { it.sessionId }) { session ->
                    SessionCard(
                        session   = session,
                        onOpen    = { onOpenSession(session.sessionId) },
                        onDelete  = { onDeleteSession(session.sessionId) }
                    )
                }
            }
        }
    }
}

@Composable
fun SessionCard(session: ChatSession, onOpen: () -> Unit, onDelete: () -> Unit) {
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Surface(
        onClick       = onOpen,
        shape         = RoundedCornerShape(18.dp),
        color         = Color.White,
        shadowElevation = 3.dp,
        modifier      = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(ChatOrange.copy(alpha = 0.15f),
                            ChatOrangeLight.copy(alpha = 0.15f)))
                    ),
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
                        fontSize = 12.sp, color = SubText,
                        fontWeight = FontWeight.Medium
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ChatOrange.copy(alpha = 0.1f)
                    ) {
                        Text(
                            "${session.messageCount} msg${if (session.messageCount != 1) "s" else ""}",
                            fontSize = 10.sp, color = ChatOrange,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    session.preview,
                    fontSize = 13.sp, color = AiText,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )
            }

            IconButton(
                onClick  = { showDeleteConfirm = true },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(Icons.Filled.Delete, null,
                    tint = SubText, modifier = Modifier.size(18.dp))
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = {
                Text("Delete conversation?", color = AiText, fontWeight = FontWeight.Bold)
            },
            text = {
                Text("This conversation will be permanently deleted.",
                    color = SubText, fontSize = 14.sp)
            },
            confirmButton = {
                Button(
                    onClick = { showDeleteConfirm = false; onDelete() },
                    colors  = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE53935)
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Delete", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = SubText)
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp)
        )
    }
}

// ── Chat bubble composables ───────────────────────────────────────────────────

@Composable
fun WelcomeBanner() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Logo with glow ring
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .clip(CircleShape)
                    .background(ChatOrange.copy(alpha = 0.12f))
            )
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(ChatOrange, ChatOrangeLight))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo1),
                    contentDescription = null,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            "FoodDash AI",
            fontWeight = FontWeight.ExtraBold,
            fontSize   = 22.sp,
            color      = AiText
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Your SPCBA canteen assistant.\nAsk me about menus, orders, and payments.",
            fontSize    = 13.sp,
            color       = SubText,
            textAlign   = TextAlign.Center,
            lineHeight  = 19.sp
        )

        Spacer(Modifier.height(24.dp))

        // Quick prompt cards
        listOf(
            "🍟" to "What food is available today?",
            "📦" to "Where's my order?",
            "💳" to "How do I pay?"
        ).forEach { (emoji, text) ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape         = RoundedCornerShape(14.dp),
                color         = Color.White,
                border        = BorderStroke(1.dp, ChatOrange.copy(alpha = 0.18f)),
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(emoji, fontSize = 18.sp)
                    Text(text, fontSize = 13.sp, color = AiText,
                        fontWeight = FontWeight.Medium)
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Filled.ChevronRight, null,
                        tint = ChatOrange.copy(alpha = 0.5f),
                        modifier = Modifier.size(16.dp))
                }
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
        verticalAlignment     = Alignment.Bottom
    ) {
        // AI avatar
        if (!isUser) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(ChatOrange, ChatOrangeLight))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo1),
                    contentDescription = null,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(Modifier.width(8.dp))
        }

        // Bubble
        Surface(
            shape = RoundedCornerShape(
                topStart    = 20.dp,
                topEnd      = 20.dp,
                bottomStart = if (isUser) 20.dp else 4.dp,
                bottomEnd   = if (isUser) 4.dp  else 20.dp
            ),
            color           = if (isUser) UserBubble else AiBubble,
            shadowElevation = if (isUser) 2.dp else 3.dp,
            border          = if (isUser) null
            else BorderStroke(1.dp, Color(0xFFF0F0F0)),
            modifier        = Modifier.widthIn(max = 268.dp)
        ) {
            Text(
                text     = message.text,
                color    = if (isUser) Color.White else AiText,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
            )
        }

        if (isUser) Spacer(Modifier.width(4.dp))
    }
}

@Composable
fun TypingIndicatorBubble() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment     = Alignment.Bottom
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(ChatOrange, ChatOrangeLight))
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo1),
                contentDescription = null,
                modifier = Modifier.size(24.dp).clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(
                topStart = 20.dp, topEnd = 20.dp,
                bottomStart = 4.dp, bottomEnd = 20.dp
            ),
            color           = AiBubble,
            shadowElevation = 3.dp,
            border          = BorderStroke(1.dp, Color(0xFFF0F0F0))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment     = Alignment.CenterVertically
            ) {
                val infiniteTransition = rememberInfiniteTransition(label = "typing")
                listOf(0, 160, 320).forEach { delay ->
                    val scale by infiniteTransition.animateFloat(
                        initialValue = 0.6f,
                        targetValue  = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(500, easing = EaseInOut),
                            repeatMode = RepeatMode.Reverse,
                            initialStartOffset = StartOffset(delay)
                        ),
                        label = "dot_$delay"
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp * scale)
                            .clip(CircleShape)
                            .background(ChatOrange.copy(alpha = scale))
                    )
                }
            }
        }
    }
}

@Composable
fun ErrorBubble(errorMessage: String, onRetry: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFFFFF0F0),
            border = BorderStroke(1.dp, Color(0xFFFFCCCC))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Warning, null,
                        tint = Color(0xFFE53935), modifier = Modifier.size(16.dp))
                    Text(errorMessage, color = Color(0xFFE53935),
                        fontSize = 12.sp, fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onRetry,
                    colors  = ButtonDefaults.textButtonColors(contentColor = ChatOrange)
                ) {
                    Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Try again", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}