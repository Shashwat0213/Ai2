package com.nexusai.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.nexusai.app.data.ExportedFile
import com.nexusai.app.native.TaskCategory
import com.nexusai.app.ui.components.FormattedMessageText
import com.nexusai.app.ui.components.copyToClipboard
import com.nexusai.app.ui.theme.Nexus
import java.io.File
import java.util.Calendar

@Composable
fun ChatScreen(
    state: NexusUiState,
    onPromptChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onRegenerate: () -> Unit,
    onEditUserMessage: (ChatMessage) -> Unit,
    onSpeakMessage: (String) -> Unit,
    onExportPdf: (ChatMessage) -> Unit,
    onExportExcel: (ChatMessage) -> Unit,
    onOpenExported: (ExportedFile) -> Unit,
    onShareExported: (ExportedFile) -> Unit,
    onSaveImage: (String) -> Unit,
    onShareImage: (String) -> Unit,
    onRegenerateImage: (String) -> Unit,
    onPickFiles: () -> Unit,
    onTakePhoto: () -> Unit,
    onToggleMic: () -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onOpenModelSheet: () -> Unit,
    onOpenPlugins: () -> Unit,
    onToggleLiveWeb: () -> Unit,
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

    val connectedPluginsCount = remember(state.workspaceStatus, state.mcpServers) {
        (if (state.workspaceStatus?.connected == true) 1 else 0) + state.mcpServers.count { it.connected }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (state.messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                WelcomePanel(
                    firstName = state.session?.firstName ?: "there",
                    isAuto = state.prefs.modelMode == "auto",
                    connectedPluginsCount = connectedPluginsCount,
                    onQuickPrompt = onQuickPrompt,
                    onPickPhoto = onTakePhoto,
                    onOpenPlugins = onOpenPlugins
                )
            }
        } else {
            val lastAssistantIdx = state.messages.indexOfLast {
                it.role == "assistant" &&
                    it.content != "Thinking…" &&
                    !it.content.startsWith("Searching the live web") &&
                    it.content != "Generating image…" &&
                    it.generatedImagePath == null
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                itemsIndexed(state.messages) { idx, msg ->
                    if (msg.role == "user") {
                        UserMessageBubble(
                            msg = msg,
                            onEdit = { onEditUserMessage(msg) }
                        )
                    } else {
                        AssistantEditorialMessage(
                            msg = msg,
                            showRegenerate = idx == lastAssistantIdx && !state.sending,
                            onRegenerate = onRegenerate,
                            onSpeak = { onSpeakMessage(msg.content) },
                            onExportPdf = { onExportPdf(msg) },
                            onExportExcel = { onExportExcel(msg) },
                            onOpenExported = onOpenExported,
                            onShareExported = onShareExported,
                            onSaveImage = onSaveImage,
                            onShareImage = onShareImage,
                            onRegenerateImage = onRegenerateImage,
                            onCopied = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onCopied(it)
                            }
                        )
                    }
                }
            }
        }

        // Smart Model + Live Web + Plugins status strip above floating composer
        val route = state.liveRoute
        val pillAccent = when (route?.category) {
            TaskCategory.VISION -> Color(0xFFA78BFA)
            TaskCategory.CODING -> Color(0xFF2FD196)
            TaskCategory.REASONING -> Color(0xFFFFB86C)
            TaskCategory.DOCUMENT -> Color(0xFF60A5FA)
            TaskCategory.SEARCH -> colors.cyan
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
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(pillAccent.copy(alpha = 0.12f))
                    .border(1.dp, pillAccent.copy(alpha = 0.38f), RoundedCornerShape(99.dp))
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
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 175.dp)
                )
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Choose model", tint = pillAccent, modifier = Modifier.size(14.dp))
            }

            // Live Web Search Toggle Pill
            val webOn = state.prefs.liveWebEnabled
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (webOn) colors.cyan.copy(alpha = 0.14f) else colors.surface)
                    .border(1.dp, if (webOn) colors.cyan.copy(alpha = 0.5f) else colors.border, RoundedCornerShape(99.dp))
                    .clickable { onToggleLiveWeb() }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (webOn) colors.cyan else colors.muted)
                )
                Text(
                    text = if (webOn) "Live Web" else "Web off",
                    color = if (webOn) colors.cyan else colors.muted,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(colors.surface)
                    .border(1.dp, if (connectedPluginsCount > 0) colors.green.copy(alpha = 0.45f) else colors.border, RoundedCornerShape(99.dp))
                    .clickable { onOpenPlugins() }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (connectedPluginsCount > 0) colors.green else colors.muted)
                )
                Text(
                    text = if (connectedPluginsCount > 0) "$connectedPluginsCount plugin${if (connectedPluginsCount > 1) "s" else ""}" else "Plugins",
                    color = if (connectedPluginsCount > 0) colors.text else colors.muted,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Elevated Floating Composer Capsule
        val hasImage = state.pendingAttachments.any { it.isImage }
        val canSend = state.promptDraft.isNotBlank() || state.pendingAttachments.isNotEmpty()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(colors.surface)
                .border(
                    1.dp,
                    when {
                        state.isListening -> Color(0xFFE11D48).copy(alpha = 0.75f)
                        hasImage -> Color(0xFFA78BFA).copy(alpha = 0.65f)
                        else -> colors.border
                    },
                    RoundedCornerShape(26.dp)
                )
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            if (state.isListening) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 6.dp, bottom = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFE11D48).copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFE11D48)))
                    Text(
                        text = state.voiceStatus,
                        color = colors.text,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Stop",
                        color = Color(0xFFE11D48),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onToggleMic() }
                    )
                }
            }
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
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceAlt)
                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                .padding(horizontal = 6.dp, vertical = 5.dp)
                        ) {
                            if (item.isImage && !item.previewUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = Uri.parse(item.previewUri),
                                    contentDescription = item.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(30.dp).clip(RoundedCornerShape(7.dp))
                                )
                                Spacer(Modifier.width(6.dp))
                            } else {
                                Icon(Icons.Rounded.Description, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                            }
                            Text(
                                text = item.name,
                                color = colors.text,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 120.dp)
                            )
                            Spacer(Modifier.width(5.dp))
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
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onPickFiles,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceAlt)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Attach file", tint = colors.text, modifier = Modifier.size(19.dp))
                }
                IconButton(
                    onClick = onTakePhoto,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceAlt)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = "Take photo", tint = colors.cyan, modifier = Modifier.size(18.dp))
                }

                OutlinedTextField(
                    value = state.promptDraft,
                    onValueChange = onPromptChange,
                    placeholder = { Text("Ask anything…", color = colors.muted, fontSize = 14.sp) },
                    maxLines = 5,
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
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (state.isListening) Color(0xFFB0446B) else colors.surfaceAlt)
                ) {
                    Icon(
                        imageVector = if (state.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (state.isListening) "Stop listening" else "Speak message",
                        tint = if (state.isListening) Color.White else colors.text,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (state.sending) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFB0446B))
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStop()
                            }
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = "Stop generating", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) Brush.linearGradient(listOf(colors.blue, colors.cyan))
                                else Brush.linearGradient(listOf(colors.surfaceAlt, colors.surfaceAlt))
                            )
                            .clickable(enabled = canSend) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSend()
                            }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send",
                            tint = if (canSend) Color.White else colors.muted,
                            modifier = Modifier.size(18.dp)
                        )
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
    connectedPluginsCount: Int,
    onQuickPrompt: (String) -> Unit,
    onPickPhoto: () -> Unit,
    onOpenPlugins: () -> Unit
) {
    val colors = Nexus.colors
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(78.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(colors.cyan.copy(alpha = 0.2f), colors.violet.copy(alpha = 0.25f))))
                .border(1.dp, colors.cyan.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                .padding(5.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.nexus_logo),
                contentDescription = "NEXUS AI",
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(19.dp))
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "$greeting, $firstName",
            color = colors.text,
            fontSize = 27.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.6).sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = if (isAuto) "Smart Auto picks the right model for every task." else "How can I help you today?",
            color = colors.muted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )

        Spacer(Modifier.height(24.dp))

        // Clean 2x2 Capability Grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                CapabilityTile(
                    icon = Icons.Rounded.CameraAlt,
                    tint = Color(0xFFA78BFA),
                    title = "Vision",
                    subtitle = "Scan & analyze photos",
                    modifier = Modifier.weight(1f),
                    onClick = onPickPhoto
                )
                CapabilityTile(
                    icon = Icons.Rounded.Code,
                    tint = Color(0xFF2FD196),
                    title = "Code",
                    subtitle = "Write, fix & explain",
                    modifier = Modifier.weight(1f),
                    onClick = { onQuickPrompt("Help me write or debug this code: ") }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                CapabilityTile(
                    icon = Icons.Rounded.Extension,
                    tint = Color(0xFF38E1F2),
                    title = "Plugins",
                    subtitle = if (connectedPluginsCount > 0) "$connectedPluginsCount active" else "Gmail, GitHub, Zapier",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPlugins
                )
                CapabilityTile(
                    icon = Icons.Rounded.TaskAlt,
                    tint = Color(0xFFFFB86C),
                    title = "Plan",
                    subtitle = "Organize tasks & day",
                    modifier = Modifier.weight(1f),
                    onClick = { onQuickPrompt("Help me plan and organize my day: ") }
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Scrollable quick prompt pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Icons.Rounded.Image to ("Generate image" to "Generate an image of "),
                Icons.Rounded.MailOutline to ("Draft an email" to "Help me draft a clear, professional email about "),
                Icons.Rounded.Description to ("Summarize PDF" to "Summarize this clearly in simple bullet points: "),
                Icons.Rounded.AutoAwesome to ("Explain simply" to "Explain this topic in simple Hinglish steps: ")
            ).forEach { (icon, pair) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(99.dp))
                        .clickable { onQuickPrompt(pair.second) }
                        .padding(horizontal = 13.dp, vertical = 9.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(14.dp))
                    Text(pair.first, color = colors.text, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun CapabilityTile(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = Nexus.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(tint.copy(alpha = 0.14f))
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = colors.text, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = colors.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun UserMessageBubble(
    msg: ChatMessage,
    onEdit: () -> Unit
) {
    val colors = Nexus.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp))
                .background(Brush.linearGradient(listOf(colors.userBubbleStart, colors.userBubbleEnd)))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            FormattedMessageText(
                text = msg.content,
                textColor = colors.userBubbleText,
                isUserBubble = true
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
                    Text("📎 ${att.name}", color = Color(0xFFDCEBFF), fontSize = 10.5.sp)
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(top = 4.dp, end = 4.dp)
        ) {
            Text(msg.meta, color = colors.muted, fontSize = 9.5.sp)
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "Edit and resend",
                tint = colors.muted,
                modifier = Modifier.size(13.dp).clickable { onEdit() }
            )
        }
    }
}

@Composable
private fun AssistantEditorialMessage(
    msg: ChatMessage,
    showRegenerate: Boolean,
    onRegenerate: () -> Unit,
    onSpeak: () -> Unit,
    onExportPdf: () -> Unit,
    onExportExcel: () -> Unit,
    onOpenExported: (ExportedFile) -> Unit,
    onShareExported: (ExportedFile) -> Unit,
    onSaveImage: (String) -> Unit,
    onShareImage: (String) -> Unit,
    onRegenerateImage: (String) -> Unit,
    onCopied: (String) -> Unit
) {
    val colors = Nexus.colors
    val context = LocalContext.current
    val isThinking = msg.content == "Thinking…" ||
        msg.content.startsWith("Searching the live web") ||
        msg.content == "Generating image…"

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Minimal editorial header with model badge
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.nexus_logo),
                contentDescription = "NEXUS",
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, colors.cyan.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            )
            Text("NEXUS", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
            if (msg.meta.isNotBlank() && !isThinking) {
                Text(
                    text = msg.meta,
                    color = colors.muted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (isThinking) {
            ThinkingDots(label = msg.content)
        } else {
            Box(modifier = Modifier.fillMaxWidth().padding(start = 2.dp)) {
                FormattedMessageText(
                    text = msg.content,
                    textColor = colors.text,
                    isUserBubble = false,
                    onCopied = onCopied
                )
            }

            // Generated AI image card
            msg.generatedImagePath?.let { path ->
                val imgFile = remember(path) { File(path) }
                if (imgFile.exists()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                            .padding(8.dp)
                    ) {
                        AsyncImage(
                            model = imgFile,
                            contentDescription = msg.imagePrompt ?: "Generated image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 200.dp, max = 360.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            MessageAction(Icons.Rounded.Download, "Save", colors.cyan) { onSaveImage(path) }
                            MessageAction(Icons.Rounded.Share, "Share", colors.text) { onShareImage(path) }
                            if (!msg.imagePrompt.isNullOrBlank()) {
                                MessageAction(Icons.Rounded.Refresh, "New image", colors.violet) {
                                    onRegenerateImage(msg.imagePrompt)
                                }
                            }
                        }
                    }
                }
            }

            // Exported PDF / Excel chips
            if (msg.exportedFiles.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 2.dp)
                ) {
                    msg.exportedFiles.forEach { file ->
                        val isPdf = file.label.equals("PDF", ignoreCase = true)
                        val accent = if (isPdf) Color(0xFFF87171) else colors.green
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = 0.12f))
                                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                if (isPdf) Icons.Rounded.PictureAsPdf else Icons.Rounded.TableChart,
                                contentDescription = file.label,
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "Open ${file.label}",
                                color = colors.text,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { onOpenExported(file) }
                            )
                            Text("·", color = colors.muted, fontSize = 11.sp)
                            Text(
                                "Share",
                                color = accent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { onShareExported(file) }
                            )
                        }
                    }
                }
            }

            val canExport = msg.generatedImagePath == null &&
                msg.exportedFiles.isEmpty() &&
                !msg.content.startsWith("Request failed:") &&
                !msg.content.startsWith("Image generation failed:") &&
                msg.content.length >= 12
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 2.dp, start = 2.dp)
            ) {
                MessageAction(Icons.AutoMirrored.Rounded.VolumeUp, "Listen", colors.muted) { onSpeak() }
                MessageAction(Icons.Rounded.ContentCopy, "Copy", colors.muted) {
                    copyToClipboard(context, msg.content)
                    onCopied("Reply copied")
                }
                MessageAction(Icons.Rounded.Share, "Share", colors.muted) {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, msg.content)
                    }
                    context.startActivity(Intent.createChooser(send, "Share NEXUS reply"))
                }
                if (canExport) {
                    MessageAction(Icons.Rounded.PictureAsPdf, "PDF", Color(0xFFF87171)) { onExportPdf() }
                    MessageAction(Icons.Rounded.TableChart, "Excel", colors.green) { onExportExcel() }
                }
                if (showRegenerate) {
                    MessageAction(Icons.Rounded.Refresh, "Retry", colors.cyan) { onRegenerate() }
                }
            }
        }
    }
}

@Composable
private fun MessageAction(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp, horizontal = 2.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(14.dp))
        Text(label, color = tint, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ThinkingDots(label: String = "Thinking…") {
    val colors = Nexus.colors
    val infinite = rememberInfiniteTransition(label = "thinking")
    val a1 by infinite.animateFloat(0.25f, 1f, infiniteRepeatable(tween(550, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "a1")
    val a2 by infinite.animateFloat(0.25f, 1f, infiniteRepeatable(tween(550, 180, FastOutSlowInEasing), RepeatMode.Reverse), label = "a2")
    val a3 by infinite.animateFloat(0.25f, 1f, infiniteRepeatable(tween(550, 360, FastOutSlowInEasing), RepeatMode.Reverse), label = "a3")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(99.dp))
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        listOf(a1, a2, a3).forEach { alpha ->
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(colors.cyan)
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(label, color = colors.muted, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    }
}
