package com.madash.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.madash.practice.Sockets.MessageType
import com.madash.practice.Sockets.SocketMessage

import com.madash.practice.ui.theme.PracticeTheme
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    messages: List<SocketMessage>,
    deviceName: String,
    onSendMessage: (String) -> Unit,
    onBackPressed: () -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // Auto-scroll to bottom when new messages arrive
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            scope.launch {
                listState.animateScrollToItem(messages.size - 1)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Chat - $deviceName") },
                navigationIcon = {
                    IconButton(onClick = onBackPressed) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        bottomBar = {
            BottomMessageBar(onSendMessage = onSendMessage)
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(messages) { message ->
                MessageBubble(
                    message = message,
                    isOwnMessage = message.senderId == "self",
                    deviceName = deviceName
                )
            }
        }
    }
}

@Composable
fun MessageBubble(
    message: SocketMessage,
    isOwnMessage: Boolean,
    deviceName: String
) {
    val timeFormatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    val timeString = timeFormatter.format(Date(message.timestamp))

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isOwnMessage) Alignment.End else Alignment.Start
    ) {
        when (message.type) {
            MessageType.SYSTEM, MessageType.USER_JOIN, MessageType.USER_LEAVE -> {
                // System messages - centered
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .background(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(8.dp)
                    )
                }
            }

            MessageType.FILE_TRANSFER -> {
                // File transfer messages
                Row(
                    modifier = Modifier
                        .background(
                            color = if (isOwnMessage) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(
                                topStart = 16.dp,
                                topEnd = 16.dp,
                                bottomStart = if (isOwnMessage) 16.dp else 4.dp,
                                bottomEnd = if (isOwnMessage) 4.dp else 16.dp
                            )
                        )
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Send, // You can use a file icon here
                        contentDescription = "File",
                        tint = if (isOwnMessage) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = message.fileName ?: "File",
                            fontWeight = FontWeight.Medium,
                            color = if (isOwnMessage) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = formatFileSize(message.fileSize ?: 0),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isOwnMessage) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            MessageType.CHAT, MessageType.CUSTOM -> {
                // Regular chat messages
                Column {
                    if (!isOwnMessage && message.senderName.isNotEmpty()) {
                        Text(
                            text = message.senderName,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isOwnMessage) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .background(
                                color = if (isOwnMessage) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(
                                    topStart = 16.dp,
                                    topEnd = 16.dp,
                                    bottomStart = if (isOwnMessage) 16.dp else 4.dp,
                                    bottomEnd = if (isOwnMessage) 4.dp else 16.dp
                                )
                            )
                            .padding(12.dp)
                    )
                }
            }

            MessageType.HEARTBEAT -> {
                // Skip heartbeat messages in UI
            }
        }

        // Timestamp for non-system messages
        if (message.type != MessageType.SYSTEM &&
            message.type != MessageType.USER_JOIN &&
            message.type != MessageType.USER_LEAVE &&
            message.type != MessageType.HEARTBEAT) {
            Text(
                text = timeString,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
fun BottomMessageBar(onSendMessage: (String) -> Unit) {
    var messageText by remember { mutableStateOf("") }

    Surface(
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            OutlinedTextField(
                value = messageText,
                onValueChange = { messageText = it },
                label = { Text("Enter your message") },
                modifier = Modifier
                    .weight(1f),
                shape = RoundedCornerShape(20.dp),
                maxLines = 3
            )

            FloatingActionButton(
                onClick = {
                    if (messageText.trim().isNotEmpty()) {
                        onSendMessage(messageText.trim())
                        messageText = ""
                    }
                },
                modifier = Modifier.size(56.dp),
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(
                    Icons.Filled.Send,
                    contentDescription = "Send Message",
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

private fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        bytes < 1024 * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
        else -> "${bytes / (1024 * 1024 * 1024)} GB"
    }
}

@Preview
@Composable
fun ChatScreenPreview() {
    val sampleMessages = listOf(
        SocketMessage.createSystemMessage("Chat started"),
        SocketMessage.createChatMessage("Hello everyone!", "Alice").copy(senderId = "other"),
        SocketMessage.createChatMessage("Hi there!", "Bob").copy(senderId = "self"),
        SocketMessage.createFileTransferMessage("document.pdf", 1024000, "Alice").copy(senderId = "other"),
        SocketMessage.createUserJoinMessage("Charlie")
    )

    PracticeTheme {
        ChatScreen(
            messages = sampleMessages,
            deviceName = "My Device",
            onSendMessage = {},
            onBackPressed = {}
        )
    }
}