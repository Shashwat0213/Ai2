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
            title = { Text("Sign out of NEXUS AI?") },
            confirmButton = {
                TextButton(onClick = { confirmSignOut = false; onSignOut() }) {
                    Text("Sign out", color = colors.danger)
                }
            },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } }
        )
    }

    deleteTargetId?.let { id ->
        AlertDialog(
            onDismissRequest = { deleteTargetId = null },
            title = { Text("Delete conversation?") },
            text = { Text("This will remove the chat from your cloud history.") },
            confirmButton = {
                TextButton(onClick = { deleteTargetId = null; onDeleteChat(id) }) {
                    Text("Delete", color = colors.danger)
                }
            },
            dismissButton = { TextButton(onClick = { deleteTargetId = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("PERSONALIZE YOUR SPACE", color = colors.cyan, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                Text("More", color = colors.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Text("Account, smart AI routing, preferences & history.", color = colors.muted, fontSize = 12.sp)
            }
        }

        // Account Card
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                val photo = state.session?.photoUrl
                if (!photo.isNullOrBlank()) {
                    AsyncImage(
                        model = photo,
                        contentDescription = "Profile photo",
                        modifier = Modifier.size(46.dp).clip(CircleShape)
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(colors.blue, colors.violet)))
                    ) {
                        Text(state.session?.initial ?: "N", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(state.session?.displayName ?: "NEXUS User", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(state.session?.email.orEmpty(), color = colors.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(colors.green))
                        Text("Online", color = colors.green, fontSize = 10.sp)
                    }
                }
                OutlinedButton(onClick = { confirmSignOut = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = colors.danger, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Out", color = colors.danger, fontSize = 11.sp)
                }
            }
        }

        // Smart AI Configuration
        item {
            SettingsCard(Icons.Rounded.AutoAwesome, "Smart AI routing", "Auto switches to Vision, Code, Reasoning & Fast") {
                ChipRow(
                    label = "Mode",
                    options = listOf("auto" to "⚡ Auto (Smart)", "manual" to "Manual"),
                    selected = state.prefs.modelMode,
                    onSelect = onModelModeChange
                )
                Spacer(Modifier.height(10.dp))
                ChipRow(
                    label = "Default provider",
                    options = listOf("groq" to "Groq", "openrouter" to "OpenRouter", "gemini" to "Gemini"),
                    selected = state.prefs.provider,
                    onSelect = onProviderChange
                )
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = colors.border)
                SelectRow(
                    label = "Fallback / manual model",
                    selectedLabel = state.filteredModels.firstOrNull { it.id == state.selectedModelId }?.label
                        ?: if (state.loadingModels) "Loading…" else "Select model",
                    options = state.filteredModels.map { it.id to it.label },
                    onSelect = onModelChange
                )
            }
        }

        // App Preferences
        item {
            SettingsCard(Icons.Rounded.Tune, "App preferences", "Personalize your NEXUS experience") {
                ChipRow(
                    label = "Theme",
                    options = listOf("dark" to "Dark", "light" to "Light", "system" to "System"),
                    selected = state.prefs.themeMode,
                    onSelect = onThemeChange
                )
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = colors.border)
                ToggleRow("Auto Hindi / Hinglish / Indian English", state.prefs.autoLanguage, onAutoLanguageChange)
                HorizontalDivider(color = colors.border)
                ToggleRow("Completion notifications", state.prefs.notifyDone, onNotifyDoneChange)
                HorizontalDivider(color = colors.border)
                ToggleRow("Hey NEXUS (background voice)", state.wakeWordEnabled, onWakeWordChange)
                Text(
                    "Runs as a foreground service with a visible notification and Stop button so you can control your phone from any app.",
                    color = colors.muted,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        // App Updates
        item {
            SettingsCard(Icons.Rounded.SystemUpdate, "App updates", "Get new features directly inside the app") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Installed version", color = colors.muted, fontSize = 11.sp)
                        Text("v${BuildConfig.VERSION_NAME}", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                    OutlinedButton(
                        onClick = onCheckUpdate,
                        enabled = !state.checkingUpdate,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            if (state.checkingUpdate) "Checking…" else "Check for updates",
                            color = if (state.checkingUpdate) colors.muted else colors.cyan,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Chat History Header + Search
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Chat history (${state.history.size})", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = onRefreshHistory) { Text("Refresh", color = colors.cyan, fontSize = 11.sp) }
                }
                if (state.history.isNotEmpty()) {
                    OutlinedTextField(
                        value = state.historySearch,
                        onValueChange = onHistorySearchChange,
                        placeholder = { Text("Search chats…", color = colors.muted, fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (state.historySearch.isNotEmpty()) {
                                IconButton(onClick = { onHistorySearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = colors.muted, modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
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
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) colors.cyan.copy(alpha = 0.14f) else colors.surface)
                        .border(1.dp, if (active) colors.cyan else colors.border, RoundedCornerShape(12.dp))
                        .clickable { onOpenChat(item.id) }
                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, color = colors.text, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${item.provider} · ${item.model.substringAfterLast("/")}", color = colors.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { deleteTargetId = item.id }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Delete chat", tint = colors.danger, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text(
                "NEXUS AI • Native Android v${BuildConfig.VERSION_NAME}",
                color = colors.muted,
                fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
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
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(colors.surfaceAlt)
            ) {
                Icon(icon, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, color = colors.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(subtitle, color = colors.muted, fontSize = 10.sp)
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            options.forEach { (value, text) ->
                val active = value == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) colors.cyan.copy(alpha = 0.2f) else colors.bg)
                        .border(1.dp, if (active) colors.cyan else colors.border, RoundedCornerShape(10.dp))
                        .clickable { onSelect(value) }
                        .padding(vertical = 9.dp, horizontal = 6.dp)
                ) {
                    Text(
                        text,
                        color = if (active) colors.cyan else colors.text,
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
            Text(
                text = selectedLabel,
                color = colors.cyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 12.dp)
            )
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
