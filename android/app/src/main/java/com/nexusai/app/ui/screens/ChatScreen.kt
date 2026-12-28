package com.nexusai.app.ui.screens

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.nexusai.app.NexusUiState
import com.nexusai.app.R
import com.nexusai.app.data.ChatMessage
import com.nexusai.app.ui.components.FormattedMessageText
import com.nexusai.app.ui.components.copyToClipboard
import com.nexusai.app.ui.theme.Nexus

@Composable
fun ChatScreen(
    state: NexusUiState,
    onPromptChange: (String) -> Unit,
    onSend: () -> Unit,
    onPickFiles: () -> Unit,
    onTakePhoto: () -> Unit,
    onToggleMic: () -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onQuickPrompt: (String) -> Unit,
    onCopied: (String) -> Unit
) {
    val colors = Nexus.colors
    val listState = rememberLazyListState()

    LaunchedEffect(state.messages.size, state.messages.lastOrNull()?.content?.length) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (state.messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                WelcomePanel(
                    firstName = state.session?.firstName ?: "there",
                    onQuickPrompt = onQuickPrompt
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.messages) { msg ->
                    MessageRow(
                        msg = msg,
                        userInitial = state.session?.initial ?: "Y",
                        onCopied = onCopied
                    )
                }
            }
        }

        // Composer dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            if (state.pendingAttachments.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 6.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.pendingAttachments.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(colors.surfaceAlt)
                                .border(1.dp, colors.border, RoundedCornerShape(9.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = item.name,
                                color = colors.text,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 150.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove ${item.name}",
                                tint = colors.danger,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { onRemoveAttachment(item.id) }
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onPickFiles,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceAlt)
                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Attach file", tint = colors.cyan, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onTakePhoto,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceAlt)
                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = "Take photo", tint = colors.cyan, modifier = Modifier.size(17.dp))
                }

                OutlinedTextField(
                    value = state.promptDraft,
                    onValueChange = onPromptChange,
                    placeholder = { Text("Ask NEXUS anything…", color = colors.muted, fontSize = 13.sp) },
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedTextColor = colors.text,
                        unfocusedTextColor = colors.text,
                        cursorColor = colors.cyan
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                )

                IconButton(
                    onClick = onToggleMic,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (state.isListening) Color(0xFFB0446B) else colors.surfaceAlt)
                        .border(1.dp, if (state.isListening) Color(0xFFFF9AA8) else colors.border, RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = if (state.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (state.isListening) "Stop listening" else "Speak message",
                        tint = if (state.isListening) Color.White else colors.cyan,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onSend,
                    enabled = !state.sending && (state.promptDraft.isNotBlank() || state.pendingAttachments.isNotEmpty()),
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(colors.blue, colors.cyan)))
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("AI can make mistakes. Check important info.", color = colors.muted, fontSize = 9.5.sp)
                Text(state.prefs.provider.uppercase(), color = colors.cyan, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun WelcomePanel(
    firstName: String,
    onQuickPrompt: (String) -> Unit
) {
    val colors = Nexus.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(contentAlignment = Alignment.TopEnd) {
            Image(
                painter = painterResource(R.drawable.nexus_logo),
                contentDescription = "NEXUS AI",
                modifier = Modifier
                    .size(78.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, colors.cyan.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
            )
            Box(
                modifier = Modifier
                    .padding(6.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(colors.cyan)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text("YOUR AI WORKSPACE", color = colors.cyan, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
        Spacer(Modifier.height(4.dp))
        Text("Hello, $firstName 👋", color = colors.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(4.dp))
        Text("What would you like to explore today?", color = colors.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickActionCard(Icons.Rounded.Search, "Search web", Modifier.weight(1f)) {
                onQuickPrompt("Search the web and summarize the latest information about ")
            }
            QuickActionCard(Icons.Rounded.MailOutline, "Write email", Modifier.weight(1f)) {
                onQuickPrompt("Help me draft an email about ")
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickActionCard(Icons.Rounded.TaskAlt, "Plan a task", Modifier.weight(1f)) {
                onQuickPrompt("Help me plan and organize this task: ")
            }
            QuickActionCard(Icons.Rounded.AutoAwesome, "Explain topic", Modifier.weight(1f)) {
                onQuickPrompt("Explain this topic in simple steps: ")
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = Nexus.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceAlt)
            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(18.dp))
        Text(label, color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MessageRow(
    msg: ChatMessage,
    userInitial: String,
    onCopied: (String) -> Unit
) {
    val colors = Nexus.colors
    val context = LocalContext.current
    val isUser = msg.role == "user"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isUser) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF0B4863), Color(0xFF18214A))))
                    .border(1.dp, colors.cyan.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            ) {
                Text("✦", color = Color(0xFFAAF4FF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
        }

        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isUser) 16.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 16.dp
                    )
                )
                .background(
                    if (isUser) Brush.linearGradient(listOf(colors.userBubbleStart, colors.userBubbleEnd))
                    else Brush.linearGradient(listOf(colors.assistantBubble, colors.assistantBubble))
                )
                .border(
                    1.dp,
                    if (isUser) colors.blue.copy(alpha = 0.6f) else colors.border,
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isUser) 16.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 16.dp
                    )
                )
                .padding(horizontal = 13.dp, vertical = 10.dp)
        ) {
            FormattedMessageText(
                text = msg.content,
                textColor = if (isUser) colors.userBubbleText else colors.text,
                isUserBubble = isUser,
                onCopied = onCopied
            )

            msg.attachments.forEach { att ->
                Spacer(Modifier.height(6.dp))
                if (att.isImage && !att.previewUri.isNullOrBlank()) {
                    AsyncImage(
                        model = Uri.parse(att.previewUri),
                        contentDescription = att.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    Text("Attached: ${att.name}", color = colors.muted, fontSize = 10.sp)
                }
            }

            if (msg.meta.isNotBlank() || (!isUser && msg.content != "Thinking…")) {
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(msg.meta, color = if (isUser) Color(0xFFD0E6FF) else colors.muted, fontSize = 9.5.sp, modifier = Modifier.weight(1f))
                    if (!isUser && msg.content != "Thinking…") {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy reply",
                            tint = colors.muted,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable {
                                    copyToClipboard(context, msg.content)
                                    onCopied("Reply copied")
                                }
                        )
                    }
                }
            }
        }

        if (isUser) {
            Spacer(Modifier.width(8.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF25234A))
                    .border(1.dp, Color(0xFF5751A0), RoundedCornerShape(10.dp))
            ) {
                Text(userInitial, color = Color(0xFFDDD5FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
