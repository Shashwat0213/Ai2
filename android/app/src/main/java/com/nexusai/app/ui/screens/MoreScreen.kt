package com.nexusai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.nexusai.app.BuildConfig
import com.nexusai.app.NexusUiState
import com.nexusai.app.ui.theme.Nexus

@Composable
fun MoreScreen(
    state: NexusUiState,
    onSignOut: () -> Unit,
    onProviderChange: (String) -> Unit,
    onModelChange: (String) -> Unit,
    onModelModeChange: (String) -> Unit,
    onThemeChange: (String) -> Unit,
    onAutoLanguageChange: (Boolean) -> Unit,
    onNotifyDoneChange: (Boolean) -> Unit,
    onWakeWordChange: (Boolean) -> Unit,
    onInAppWakeWordChange: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit,
    onHistorySearchChange: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onDeleteChat: (String) -> Unit,
    onRefreshHistory: () -> Unit
) {
    val colors = Nexus.colors
    var confirmSignOut by remember { mutableStateOf(false) }
    var deleteTargetId by remember { mutableStateOf<String?>(null) }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            containerColor = colors.surface,
            title = { Text("Sign out of NEXUS AI?", color = colors.text, fontWeight = FontWeight.Bold) },
            confirmButton = {
                TextButton(onClick = { confirmSignOut = false; onSignOut() }) {
                    Text("Sign out", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel", color = colors.muted) } }
        )
    }

    deleteTargetId?.let { id ->
        AlertDialog(
            onDismissRequest = { deleteTargetId = null },
            containerColor = colors.surface,
            title = { Text("Delete conversation?", color = colors.text, fontWeight = FontWeight.Bold) },
            text = { Text("This will remove the chat from your cloud history.", color = colors.muted) },
            confirmButton = {
                TextButton(onClick = { deleteTargetId = null; onDeleteChat(id) }) {
                    Text("Delete", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { deleteTargetId = null }) { Text("Cancel", color = colors.muted) } }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("SETTINGS & HISTORY", color = colors.cyan, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.8.sp)
                Text("More", color = colors.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
            }
        }

        // Elevated Profile Card
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            if (colors.isDark) listOf(Color(0xFF101C36), colors.surface)
                            else listOf(Color(0xFFEEF4FF), colors.surface)
                        )
                    )
                    .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(colors.cyan, colors.violet)))
                        .padding(2.dp)
                ) {
                    val photo = state.session?.photoUrl
                    if (!photo.isNullOrBlank()) {
                        AsyncImage(
                            model = photo,
                            contentDescription = "Profile photo",
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize().clip(CircleShape).background(colors.surface)
                        ) {
                            Text(state.session?.initial ?: "N", color = colors.cyan, fontWeight = FontWeight.Black, fontSize = 20.sp)
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(state.session?.displayName ?: "NEXUS User", color = colors.text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text(state.session?.email.orEmpty(), color = colors.muted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(colors.green))
                        Text("Synced · Cloud active", color = colors.green, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.danger.copy(alpha = 0.12f))
                        .clickable { confirmSignOut = true }
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out", tint = colors.danger, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Smart AI Engine
        item {
            SettingsCard(Icons.Rounded.AutoAwesome, "Smart AI engine", "Best free model across Groq, Gemini & OpenRouter") {
                ChipRow(
                    label = "Mode",
                    options = listOf("auto" to "⚡ Auto (Smart)", "manual" to "Manual"),
                    selected = state.prefs.modelMode,
                    onSelect = onModelModeChange
                )
                Spacer(Modifier.height(10.dp))
                if (state.prefs.modelMode == "auto") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.cyan.copy(alpha = 0.08f))
                            .border(1.dp, colors.cyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Auto-routing active (Free & Best only)",
                                color = colors.cyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "NEXUS automatically picks the best free model across Groq, Gemini, and OpenRouter (:free) for every photo, code, search, or chat — with automatic fallback if any model fails. Switch to Manual mode to choose a model yourself.",
                                color = colors.muted,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                } else {
                    ChipRow(
                        label = "Provider",
                        options = listOf("groq" to "Groq", "openrouter" to "OpenRouter", "gemini" to "Gemini"),
                        selected = state.prefs.provider,
                        onSelect = onProviderChange
                    )
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = colors.border)
                    SelectRow(
                        label = "Selected model",
                        selectedLabel = state.filteredModels.firstOrNull { it.id == state.selectedModelId }?.label
                            ?: if (state.loadingModels) "Loading…" else "Select model",
                        options = state.filteredModels.map { it.id to it.label },
                        onSelect = onModelChange
                    )
                }
            }
        }

        // Appearance & Behavior
        item {
            SettingsCard(Icons.Rounded.Tune, "Appearance & behavior", "Customize how NEXUS looks and responds") {
                ChipRow(
                    label = "Theme",
                    options = listOf("dark" to "Dark", "light" to "Light", "system" to "System"),
                    selected = state.prefs.themeMode,
                    onSelect = onThemeChange
                )
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = colors.border)
                ToggleRow("Auto Hindi / Hinglish / Indian English", state.prefs.autoLanguage, onAutoLanguageChange)
                HorizontalDivider(color = colors.border)
                ToggleRow("Completion notifications", state.prefs.notifyDone, onNotifyDoneChange)
                HorizontalDivider(color = colors.border)
                ToggleRow("\"Hey Nexus\" wake word (in-app only)", state.prefs.inAppWakeWord, onInAppWakeWordChange)
                HorizontalDivider(color = colors.border)
                ToggleRow("Quick Voice Bar (zero-mic notification)", state.wakeWordEnabled, onWakeWordChange)
            }
        }

        // App Updates
        item {
            SettingsCard(Icons.Rounded.SystemUpdate, "App updates", "Permanent release signing enabled") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Installed version", color = colors.muted, fontSize = 11.sp)
                        Text("v${BuildConfig.VERSION_NAME}", color = colors.text, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                    OutlinedButton(
                        onClick = onCheckUpdate,
                        enabled = !state.checkingUpdate,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            if (state.checkingUpdate) "Checking…" else "Check updates",
                            color = if (state.checkingUpdate) colors.muted else colors.cyan,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Chat History
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Chat history (${state.history.size})", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = onRefreshHistory) { Text("Refresh", color = colors.cyan, fontSize = 11.5.sp) }
                }
                if (state.history.isNotEmpty()) {
                    OutlinedTextField(
                        value = state.historySearch,
                        onValueChange = onHistorySearchChange,
                        placeholder = { Text("Search conversations…", color = colors.muted, fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (state.historySearch.isNotEmpty()) {
                                IconButton(onClick = { onHistorySearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = colors.muted, modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.cyan,
                            unfocusedBorderColor = colors.border,
                            focusedTextColor = colors.text,
                            unfocusedTextColor = colors.text,
                            focusedContainerColor = colors.surface,
                            unfocusedContainerColor = colors.surface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        val list = state.filteredHistory
        if (list.isEmpty()) {
            item {
                Text(
                    when {
                        state.loadingHistory -> "Loading your chats…"
                        state.historySearch.isNotBlank() -> "No chats match \"${state.historySearch}\"."
                        else -> "Your conversations will appear here."
                    },
                    color = colors.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        } else {
            items(list, key = { it.id }) { item ->
                val active = item.id == state.currentChatId
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(if (active) colors.cyan.copy(alpha = 0.12f) else colors.surface)
                        .border(1.dp, if (active) colors.cyan.copy(alpha = 0.65f) else colors.border, RoundedCornerShape(15.dp))
                        .clickable { onOpenChat(item.id) }
                        .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.title, color = colors.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${item.provider.uppercase()} · ${item.model.substringAfterLast("/")}", color = colors.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { deleteTargetId = item.id }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Delete chat", tint = colors.danger, modifier = Modifier.size(17.dp))
                    }
                }
            }
        }

        item {
            Text(
                "NEXUS AI • Native Android v${BuildConfig.VERSION_NAME}",
                color = colors.muted,
                fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp)
            )
        }
    }
}

@Composable
private fun SettingsCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    val colors = Nexus.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(colors.cyan.copy(alpha = 0.12f))
            ) {
                Icon(icon, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, color = colors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(subtitle, color = colors.muted, fontSize = 10.5.sp)
            }
        }
        HorizontalDivider(color = colors.border, modifier = Modifier.padding(bottom = 10.dp))
        content()
    }
}

@Composable
fun ChipRow(
    label: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    val colors = Nexus.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.bg)
                .padding(4.dp)
        ) {
            options.forEach { (value, text) ->
                val active = value == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) colors.surfaceAlt else Color.Transparent)
                        .border(1.dp, if (active) colors.cyan.copy(alpha = 0.55f) else Color.Transparent, RoundedCornerShape(9.dp))
                        .clickable { onSelect(value) }
                        .padding(vertical = 9.dp, horizontal = 6.dp)
                ) {
                    Text(
                        text,
                        color = if (active) colors.cyan else colors.muted,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectRow(
    label: String,
    selectedLabel: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit
) {
    val colors = Nexus.colors
    var expanded by remember { mutableStateOf(false) }

    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = options.isNotEmpty()) { expanded = true }
                .padding(vertical = 10.dp)
        ) {
            Text(label, color = colors.text, fontSize = 12.5.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = selectedLabel,
                    color = colors.cyan,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 12.dp)
                )
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text, fontSize = 13.sp) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    }
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = Nexus.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Text(label, color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
