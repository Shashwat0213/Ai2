package com.nexusai.app.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.nexusai.app.native.TaskCategory
import com.nexusai.app.ui.components.FormattedMessageText
import com.nexusai.app.ui.components.copyToClipboard
import com.nexusai.app.ui.theme.Nexus

@Composable
fun ChatScreen(
    state: NexusUiState,
    onPromptChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onRegenerate: () -> Unit,
    onEditUserMessage: (ChatMessage) -> Unit,
    onSpeakMessage: (String) -> Unit,
    onPickFiles: () -> Unit,
    onTakePhoto: () -> Unit,
    onToggleMic: () -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onOpenModelSheet: () -> Unit,
    onQuickPrompt: (String) -> Unit,
    onCopied: (String) -> Unit
) {
    val colors = Nexus.colors
    val haptics = LocalHapticFeedback.current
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
                    isAuto = state.prefs.modelMode == "auto",
                    onQuickPrompt = onQuickPrompt,
                    onPickPhoto = onTakePhoto
                )
            }
        } else {
            val lastAssistantIdx = state.messages.indexOfLast { it.role == "assistant" && it.content != "Thinking…" }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(state.messages) { idx, msg ->
                    MessageRow(
                        msg = msg,
                        userInitial = state.session?.initial ?: "Y",
                        showRegenerate = idx == lastAssistantIdx && !state.sending,
                        onRegenerate = onRegenerate,
                        onEdit = { onEditUserMessage(msg) },
                        onSpeak = { onSpeakMessage(msg.content) },
                        onCopied = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCopied(it)
                        }
                    )
                }
            }
        }

        // Live smart model pill right above composer
        val route = state.liveRoute
        val pillAccent = when (route?.category) {
            TaskCategory.VISION -> Color(0xFF9E7BFF)
            TaskCategory.CODING -> Color(0xFF36D69B)
            TaskCategory.REASONING -> Color(0xFFFFB86C)
            TaskCategory.DOCUMENT -> Color(0xFF60A5FA)
            else -> colors.cyan
        }
        val pillIcon = when (route?.category) {
            TaskCategory.VISION -> Icons.Rounded.Visibility
            TaskCategory.CODING -> Icons.Rounded.Code
            TaskCategory.DOCUMENT -> Icons.Rounded.Description
            else -> Icons.Rounded.Bolt
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(pillAccent.copy(alpha = 0.13f))
                    .border(1.dp, pillAccent.copy(alpha = 0.45f), RoundedCornerShape(99.dp))
                    .clickable { onOpenModelSheet() }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Icon(pillIcon, contentDescription = null, tint = pillAccent, modifier = Modifier.size(13.dp))
                Text(
                    text = state.activeModelBadge,
                    color = pillAccent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Choose model", tint = pillAccent, modifier = Modifier.size(14.dp))
            }

            if (route?.switchedProvider == true) {
                Text(
                    text = "→ ${route.provider.uppercase()}",
                    color = pillAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Composer dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(colors.surface)
                .border(
                    1.dp,
                    if (state.pendingAttachments.any { it.isImage }) Color(0xFF9E7BFF).copy(alpha = 0.7f) else colors.border,
                    RoundedCornerShape(22.dp)
                )
                .padding(horizontal = 8.dp, vertical = 7.dp)
        ) {
            if (state.pendingAttachments.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.pendingAttachments.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.surfaceAlt)
                                .border(1.dp, colors.border, RoundedCornerShape(11.dp))
                                .padding(horizontal = 6.dp, vertical = 5.dp)
                        ) {
                            if (item.isImage && !item.previewUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = Uri.parse(item.previewUri),
                                    contentDescription = item.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp))
                                )
                                Spacer(Modifier.width(6.dp))
                            } else {
                                Icon(Icons.Rounded.Description, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                text = item.name,
                                color = colors.text,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 120.dp)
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
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onPickFiles,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceAlt)
                        .border(1.dp, colors.border, CircleShape)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Attach file", tint = colors.cyan, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onTakePhoto,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceAlt)
                        .border(1.dp, colors.border, CircleShape)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = "Take photo", tint = colors.cyan, modifier = Modifier.size(17.dp))
                }

                OutlinedTextField(
                    value = state.promptDraft,
                    onValueChange = onPromptChange,
                    placeholder = { Text("Ask anything or attach a photo…", color = colors.muted, fontSize = 13.sp) },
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
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleMic()
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (state.isListening) Color(0xFFB0446B) else colors.surfaceAlt)
                        .border(1.dp, if (state.isListening) Color(0xFFFF9AA8) else colors.border, CircleShape)
                ) {
                    Icon(
                        imageVector = if (state.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (state.isListening) "Stop listening" else "Speak message",
                        tint = if (state.isListening) Color.White else colors.cyan,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (state.sending) {
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onStop()
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFB0446B))
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = "Stop generating", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                } else {
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSend()
                        },
                        enabled = state.promptDraft.isNotBlank() || state.pendingAttachments.isNotEmpty(),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(colors.blue, colors.cyan)))
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomePanel(
    firstName: String,
    isAuto: Boolean,
    onQuickPrompt: (String) -> Unit,
    onPickPhoto: () -> Unit
) {
    val colors = Nexus.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(contentAlignment = Alignment.TopEnd) {
            Image(
                painter = painterResource(R.drawable.nexus_logo),
                contentDescription = "NEXUS AI",
                modifier = Modifier
                    .size(82.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, colors.cyan.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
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
        Text(
            text = if (isAuto) "SMART AUTO MODE ON" else "YOUR AI WORKSPACE",
            color = colors.cyan,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(4.dp))
        Text("Hello, $firstName 👋", color = colors.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(4.dp))
        Text(
            "Photo, code ya daily task — model khud choose hoga.",
            color = colors.muted,
            fontSize = 12.5.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickActionCard(Icons.Rounded.CameraAlt, "Scan / Vision", Modifier.weight(1f), onPickPhoto)
            QuickActionCard(Icons.Rounded.Code, "Debug code", Modifier.weight(1f)) {
                onQuickPrompt("Help me write or debug this code: ")
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickActionCard(Icons.Rounded.MailOutline, "Write email", Modifier.weight(1f)) {
                onQuickPrompt("Help me draft an email about ")
            }
            QuickActionCard(Icons.Rounded.TaskAlt, "Plan my day", Modifier.weight(1f)) {
                onQuickPrompt("Help me plan and organize this task: ")
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickActionCard(Icons.Rounded.Description, "Summarize", Modifier.weight(1f)) {
                onQuickPrompt("Summarize this clearly in simple bullet points: ")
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
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 13.dp)
    ) {
        Icon(icon, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(18.dp))
        Text(label, color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MessageRow(
    msg: ChatMessage,
    userInitial: String,
    showRegenerate: Boolean,
    onRegenerate: () -> Unit,
    onEdit: () -> Unit,
    onSpeak: () -> Unit,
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
            Image(
                painter = painterResource(R.drawable.nexus_logo),
                contentDescription = "NEXUS",
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .border(1.dp, colors.cyan.copy(alpha = 0.4f), RoundedCornerShape(9.dp))
            )
            Spacer(Modifier.width(8.dp))
        }

        Column(
            modifier = Modifier
                .widthIn(max = 315.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 18.dp
                    )
                )
                .background(
                    if (isUser) Brush.linearGradient(listOf(colors.userBubbleStart, colors.userBubbleEnd))
                    else Brush.linearGradient(listOf(colors.assistantBubble, colors.assistantBubble))
                )
                .border(
                    1.dp,
                    if (isUser) colors.blue.copy(alpha = 0.55f) else colors.border,
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 18.dp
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
                    Text("Attached: ${att.name}", color = if (isUser) Color(0xFFD0E6FF) else colors.muted, fontSize = 10.sp)
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    msg.meta,
                    color = if (isUser) Color(0xFFD0E6FF) else colors.muted,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isUser) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit and resend",
                        tint = Color(0xFFD0E6FF),
                        modifier = Modifier.size(14.dp).clickable { onEdit() }
                    )
                } else if (msg.content != "Thinking…") {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Read aloud",
                        tint = colors.muted,
                        modifier = Modifier.size(15.dp).clickable { onSpeak() }
                    )
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy reply",
                        tint = colors.muted,
                        modifier = Modifier.size(14.dp).clickable {
                            copyToClipboard(context, msg.content)
                            onCopied("Reply copied")
                        }
                    )
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share reply",
                        tint = colors.muted,
                        modifier = Modifier.size(14.dp).clickable {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, msg.content)
                            }
                            context.startActivity(Intent.createChooser(send, "Share NEXUS reply"))
                        }
                    )
                    if (showRegenerate) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Regenerate reply",
                            tint = colors.cyan,
                            modifier = Modifier.size(15.dp).clickable { onRegenerate() }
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
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xFF25234A))
                    .border(1.dp, Color(0xFF5751A0), RoundedCornerShape(9.dp))
            ) {
                Text(userInitial, color = Color(0xFFDDD5FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
