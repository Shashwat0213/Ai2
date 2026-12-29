package com.nexusai.app.ui.screens

import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexusai.app.NexusUiState
import com.nexusai.app.data.McpServerItem
import com.nexusai.app.data.PluginCatalog
import com.nexusai.app.data.PluginCategory
import com.nexusai.app.data.PluginConnectType
import com.nexusai.app.data.PluginDefinition
import com.nexusai.app.ui.theme.Nexus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionsScreen(
    state: NexusUiState,
    onConnectGoogle: (android.content.Context) -> Unit,
    onDisconnectGoogle: () -> Unit,
    onTogglePermission: (String, Boolean) -> Unit,
    onRefreshAll: () -> Unit,
    onSearchGmail: (String) -> Unit,
    onReadGmail: (String) -> Unit,
    onClearGmailPreview: () -> Unit,
    onCalendarDaysChange: (Int) -> Unit,
    onLoadCalendar: () -> Unit,
    onSearchDrive: (String) -> Unit,
    onPreviewDrive: (String) -> Unit,
    onClearDrivePreview: () -> Unit,
    onConnectMcp: (String, String, String, () -> Unit) -> Unit,
    onRefreshMcp: (String) -> Unit,
    onUpdateMcpTool: (String, String, Boolean, Boolean) -> Unit,
    onCallMcpTool: (String, String, String) -> Unit,
    onDeleteMcp: (String) -> Unit,
    onQuickPhoneCommand: (String) -> Unit
) {
    val colors = Nexus.colors
    val context = LocalContext.current
    val status = state.workspaceStatus
    val googleConnected = status?.connected == true

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(PluginCategory.ALL) }
    var activeToolTab by remember { mutableStateOf("gmail") }
    var gmailQuery by remember { mutableStateOf("") }
    var driveQuery by remember { mutableStateOf("") }
    var showWorkspaceExplorer by remember { mutableStateOf(false) }
    var confirmDisconnectGoogle by remember { mutableStateOf(false) }
    var selectedPluginSheet by remember { mutableStateOf<PluginDefinition?>(null) }

    val totalMcpTools = remember(state.mcpServers) { state.mcpServers.sumOf { it.tools.size } }
    val activeConnectionsCount = (if (googleConnected) status?.healthyCount ?: 1 else 0) +
        state.mcpServers.count { it.connected } + 1 // +1 built-in Phone Control

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.cyan,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text,
        focusedLabelColor = colors.cyan,
        unfocusedLabelColor = colors.muted,
        cursorColor = colors.cyan,
        focusedContainerColor = colors.bg,
        unfocusedContainerColor = colors.bg
    )

    if (confirmDisconnectGoogle) {
        AlertDialog(
            onDismissRequest = { confirmDisconnectGoogle = false },
            containerColor = colors.surface,
            title = { Text("Disconnect Google Workspace?", color = colors.text, fontWeight = FontWeight.Bold) },
            text = { Text("NEXUS AI will revoke and remove your stored Gmail, Calendar & Drive tokens.", color = colors.muted) },
            confirmButton = {
                TextButton(onClick = { confirmDisconnectGoogle = false; onDisconnectGoogle() }) {
                    Text("Disconnect", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisconnectGoogle = false }) { Text("Cancel", color = colors.muted) }
            }
        )
    }

    // Plugin Connect Bottom Sheet (Modal)
    selectedPluginSheet?.let { plugin ->
        var connName by remember(plugin.id) { mutableStateOf(if (plugin.id == "custom_mcp") "" else plugin.name) }
        var connUrl by remember(plugin.id) { mutableStateOf(plugin.defaultUrl) }
        var connToken by remember(plugin.id) { mutableStateOf("") }
        var showToken by remember(plugin.id) { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { selectedPluginSheet = null },
            containerColor = colors.surface,
            contentColor = colors.text
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PluginIconBadge(plugin, size = 48)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(plugin.name, color = colors.text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                        Text(plugin.badgeTag, color = colors.cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (plugin.setupSteps.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surfaceAlt)
                            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(plugin.setupSteps, color = colors.muted, fontSize = 12.sp, lineHeight = 17.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (plugin.setupUrl.isNotBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(colors.cyan.copy(alpha = 0.14f))
                                            .clickable {
                                                runCatching {
                                                    CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(plugin.setupUrl))
                                                }
                                            }
                                            .padding(horizontal = 11.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(13.dp))
                                        Text("Open setup page", color = colors.cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                plugin.quickLaunchCommand?.let { cmd ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(colors.bg)
                                            .border(1.dp, colors.border, RoundedCornerShape(99.dp))
                                            .clickable { onQuickPhoneCommand(cmd) }
                                            .padding(horizontal = 11.dp, vertical = 6.dp)
                                    ) {
                                        Text("Launch app", color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = connName,
                    onValueChange = { connName = it },
                    label = { Text("Connection label") },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = connUrl,
                    onValueChange = { connUrl = it },
                    label = { Text("HTTPS MCP endpoint") },
                    placeholder = { Text("https://.../mcp", color = colors.muted) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = connToken,
                    onValueChange = { connToken = it },
                    label = { Text(plugin.tokenLabel) },
                    placeholder = { Text(plugin.tokenHint, color = colors.muted) },
                    singleLine = true,
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showToken = !showToken }) {
                            Icon(
                                if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle token visibility",
                                tint = colors.muted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                    Text(
                        "HTTPS only · Token encrypted in cloud · New tools stay disabled until approved.",
                        color = colors.muted,
                        fontSize = 10.5.sp
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (!state.mcpConnecting && connName.isNotBlank() && connUrl.isNotBlank())
                                Brush.horizontalGradient(listOf(colors.blue, colors.cyan))
                            else Brush.linearGradient(listOf(colors.surfaceAlt, colors.surfaceAlt))
                        )
                        .clickable(enabled = !state.mcpConnecting && connName.isNotBlank() && connUrl.isNotBlank()) {
                            onConnectMcp(connName, connUrl, connToken) {
                                selectedPluginSheet = null
                            }
                        }
                ) {
                    Text(
                        if (state.mcpConnecting) "Connecting & discovering tools…" else "Connect & discover tools",
                        color = if (!state.mcpConnecting && connName.isNotBlank() && connUrl.isNotBlank()) Color.White else colors.muted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }

    val isPluginConnected: (PluginDefinition) -> Boolean = { p ->
        when (p.connectType) {
            PluginConnectType.DEVICE_BUILTIN -> true
            PluginConnectType.GOOGLE_OAUTH -> when (p.serviceKey) {
                "gmail" -> googleConnected && status?.gmail?.ok == true
                "calendar" -> googleConnected && status?.calendar?.ok == true
                "drive" -> googleConnected && status?.drive?.ok == true
                else -> googleConnected
            }
            PluginConnectType.REMOTE_MCP -> state.mcpServers.any { srv ->
                srv.connected && (srv.name.contains(p.name.substringBefore(" "), ignoreCase = true) ||
                    (p.defaultUrl.isNotBlank() && srv.url.equals(p.defaultUrl, ignoreCase = true) && p.id == "zapier"))
            }
        }
    }

    val filteredCatalog = remember(searchQuery, selectedCategory, state.mcpServers, googleConnected, status) {
        val q = searchQuery.trim()
        PluginCatalog.all.filter { p ->
            val matchesQuery = q.isBlank() ||
                p.name.contains(q, ignoreCase = true) ||
                p.tagline.contains(q, ignoreCase = true) ||
                p.badgeTag.contains(q, ignoreCase = true)
            val matchesCat = when (selectedCategory) {
                PluginCategory.ALL -> true
                PluginCategory.CONNECTED -> isPluginConnected(p)
                else -> p.category == selectedCategory
            }
            matchesQuery && matchesCat
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Stats Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("PLUGINS & MCP HUB", color = colors.cyan, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.8.sp)
                        Text("Connections", color = colors.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.surface)
                            .border(1.dp, colors.border, CircleShape)
                            .clickable { onRefreshAll() }
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh connections", tint = colors.cyan, modifier = Modifier.size(19.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StatChip("$activeConnectionsCount active", colors.green, Modifier.weight(1f))
                    StatChip("$totalMcpTools MCP tools", colors.cyan, Modifier.weight(1f))
                    StatChip(if (googleConnected) "Google ON" else "Google Off", if (googleConnected) colors.blue else colors.muted, Modifier.weight(1f))
                }
            }
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search Instagram, YouTube, GitHub, Gmail…", color = colors.muted, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.muted, modifier = Modifier.size(19.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = colors.muted, modifier = Modifier.size(17.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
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

        // Category Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PluginCategory.entries.forEach { cat ->
                    val active = selectedCategory == cat
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (active) colors.cyan.copy(alpha = 0.16f) else colors.surface)
                            .border(1.dp, if (active) colors.cyan else colors.border, RoundedCornerShape(99.dp))
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            cat.label,
                            color = if (active) colors.cyan else colors.muted,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Hero Google Workspace 1-Tap Banner
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            if (colors.isDark) listOf(Color(0xFF102247), Color(0xFF141838))
                            else listOf(Color(0xFFEEF4FF), Color(0xFFF5F2FF))
                        )
                    )
                    .border(1.dp, if (googleConnected) colors.green.copy(alpha = 0.45f) else colors.blue.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color.White)
                    ) {
                        Text("G", color = Color(0xFF4285F4), fontWeight = FontWeight.Black, fontSize = 22.sp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Google Workspace", color = colors.text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        Text(
                            when {
                                status == null -> "Checking connection…"
                                !googleConnected -> "1-tap OAuth for Gmail, Calendar & Drive"
                                else -> "${status.healthyCount}/3 services healthy · Read-only"
                            },
                            color = if (googleConnected) colors.green else colors.muted,
                            fontSize = 11.5.sp
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!googleConnected) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.horizontalGradient(listOf(colors.blue, colors.violet)))
                                .clickable { onConnectGoogle(context) }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text("Connect Google", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    } else {
                        OutlinedButton(onClick = { showWorkspaceExplorer = !showWorkspaceExplorer }) {
                            Text(if (showWorkspaceExplorer) "Hide explorer" else "Browse data", fontSize = 12.sp)
                        }
                        OutlinedButton(onClick = { confirmDisconnectGoogle = true }) {
                            Text("Disconnect", color = colors.danger, fontSize = 12.sp)
                        }
                    }
                }

                // Expandable Google Workspace Interactive Explorer
                if (googleConnected && showWorkspaceExplorer) {
                    HorizontalDivider(color = colors.border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.bg)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("gmail" to "Gmail", "calendar" to "Calendar", "drive" to "Drive").forEach { (key, label) ->
                            val active = activeToolTab == key
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) colors.surfaceAlt else Color.Transparent)
                                    .clickable { activeToolTab = key }
                                    .padding(vertical = 8.dp)
                            ) {
                                Text(label, color = if (active) colors.cyan else colors.muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                    when (activeToolTab) {
                        "gmail" -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = gmailQuery,
                                    onValueChange = { gmailQuery = it },
                                    placeholder = { Text("Search Gmail") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = { onSearchGmail(gmailQuery) }, enabled = !state.toolBusy) { Text("Go") }
                            }
                            state.gmailPreview?.let { p ->
                                PreviewBox(p.title, p.meta, p.body, onClose = onClearGmailPreview)
                            } ?: state.gmailResults.forEach { m ->
                                ToolResultCard(m.subject, listOf("From: ${m.from}", m.date, m.snippet), "Read message") {
                                    onReadGmail(m.id)
                                }
                            }
                        }
                        "calendar" -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                listOf(7, 14, 30).forEach { d ->
                                    val selected = state.calendarDays == d
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selected) colors.cyan.copy(alpha = 0.2f) else colors.bg)
                                            .border(1.dp, if (selected) colors.cyan else colors.border, RoundedCornerShape(8.dp))
                                            .clickable { onCalendarDaysChange(d) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Text("${d}d", color = if (selected) colors.cyan else colors.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                Button(onClick = onLoadCalendar, enabled = !state.toolBusy) { Text("Load") }
                            }
                            state.calendarResults.forEach { e ->
                                ToolResultCard(e.summary, listOf(e.start, e.end, e.location, e.description), null, null)
                            }
                        }
                        "drive" -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = driveQuery,
                                    onValueChange = { driveQuery = it },
                                    placeholder = { Text("Search Drive files") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = { onSearchDrive(driveQuery) }, enabled = !state.toolBusy) { Text("Go") }
                            }
                            state.drivePreview?.let { p ->
                                PreviewBox(p.title, p.meta, p.body, onClose = onClearDrivePreview)
                            } ?: state.driveResults.forEach { f ->
                                val canPreview = f.mimeType == "application/vnd.google-apps.document" || f.mimeType == "text/plain"
                                ToolResultCard(
                                    f.name,
                                    listOf(f.mimeType, f.modifiedTime),
                                    if (canPreview) "Preview text" else null,
                                    if (canPreview) ({ onPreviewDrive(f.id) }) else null
                                )
                            }
                        }
                    }
                    state.workspaceToolMessage?.let {
                        Text(it, color = colors.muted, fontSize = 11.sp)
                    }
                }
            }
        }

        // Connected Remote MCP Servers section
        if (state.mcpServers.isNotEmpty()) {
            item {
                Text("Connected MCP servers (${state.mcpServers.size})", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
            }
            items(state.mcpServers, key = { it.id }) { server ->
                McpServerCard(
                    server = server,
                    outputs = state.mcpCallOutputs,
                    onRefresh = { onRefreshMcp(server.id) },
                    onDelete = { onDeleteMcp(server.id) },
                    onSaveTool = { name, ro, ai -> onUpdateMcpTool(server.id, name, ro, ai) },
                    onCallTool = { name, args -> onCallMcpTool(server.id, name, args) }
                )
            }
        }

        // Marketplace Directory Header
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text("Marketplace", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text("${filteredCatalog.size} plugins", color = colors.muted, fontSize = 11.sp)
            }
        }

        // Plugin Cards
        items(filteredCatalog, key = { it.id }) { plugin ->
            val connected = isPluginConnected(plugin)
            val permChecked = when (plugin.serviceKey) {
                "gmail" -> state.workspacePerms.gmail
                "calendar" -> state.workspacePerms.calendar
                "drive" -> state.workspacePerms.drive
                else -> true
            }
            PluginMarketplaceCard(
                plugin = plugin,
                connected = connected,
                permChecked = permChecked,
                googleConnected = googleConnected,
                permBusy = state.permSaving,
                onToggleGooglePerm = { enabled ->
                    plugin.serviceKey?.let { onTogglePermission(it, enabled) }
                },
                onAction = {
                    when (plugin.connectType) {
                        PluginConnectType.GOOGLE_OAUTH -> {
                            if (!googleConnected) {
                                onConnectGoogle(context)
                            } else {
                                activeToolTab = plugin.serviceKey ?: "gmail"
                                showWorkspaceExplorer = true
                            }
                        }
                        PluginConnectType.DEVICE_BUILTIN -> onQuickPhoneCommand("battery percentage")
                        PluginConnectType.REMOTE_MCP -> selectedPluginSheet = plugin
                    }
                },
                onQuickLaunch = plugin.quickLaunchCommand?.let { cmd -> { onQuickPhoneCommand(cmd) } }
            )
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun StatChip(text: String, color: Color, modifier: Modifier = Modifier) {
    val colors = Nexus.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 8.dp)
    ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PluginIconBadge(plugin: PluginDefinition, size: Int = 44) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size * 0.3f).dp))
            .background(Brush.linearGradient(listOf(plugin.accentStart, plugin.accentEnd)))
    ) {
        Text(
            text = plugin.shortBadge,
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = (size * 0.36f).sp
        )
    }
}

@Composable
private fun PluginMarketplaceCard(
    plugin: PluginDefinition,
    connected: Boolean,
    permChecked: Boolean,
    googleConnected: Boolean,
    permBusy: Boolean,
    onToggleGooglePerm: (Boolean) -> Unit,
    onAction: () -> Unit,
    onQuickLaunch: (() -> Unit)?
) {
    val colors = Nexus.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, if (connected) colors.green.copy(alpha = 0.38f) else colors.border, RoundedCornerShape(18.dp))
            .clickable { onAction() }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PluginIconBadge(plugin)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(plugin.name, color = colors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (connected) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Connected", tint = colors.green, modifier = Modifier.size(14.dp))
                    }
                }
                Text(plugin.tagline, color = colors.muted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (plugin.connectType == PluginConnectType.GOOGLE_OAUTH && googleConnected && connected) {
                Switch(checked = permChecked, enabled = !permBusy, onCheckedChange = onToggleGooglePerm)
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(
                            if (connected) colors.green.copy(alpha = 0.14f)
                            else colors.cyan.copy(alpha = 0.14f)
                        )
                        .border(
                            1.dp,
                            if (connected) colors.green.copy(alpha = 0.45f)
                            else colors.cyan.copy(alpha = 0.45f),
                            RoundedCornerShape(99.dp)
                        )
                        .clickable { onAction() }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = when {
                            plugin.connectType == PluginConnectType.DEVICE_BUILTIN -> "Active"
                            connected -> "Open"
                            else -> "Connect"
                        },
                        color = if (connected) colors.green else colors.cyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = plugin.badgeTag,
                color = colors.muted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.surfaceAlt)
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            )
            Text(plugin.category.label, color = colors.muted.copy(alpha = 0.8f), fontSize = 10.sp)
            if (onQuickLaunch != null) {
                Spacer(Modifier.weight(1f))
                Text(
                    "Launch app →",
                    color = colors.cyan,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onQuickLaunch() }
                )
            }
        }
    }
}

@Composable
private fun ToolResultCard(
    title: String,
    lines: List<String>,
    actionLabel: String?,
    onAction: (() -> Unit)?
) {
    val colors = Nexus.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.bg)
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .padding(11.dp)
    ) {
        Text(title, color = colors.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        lines.filter { it.isNotBlank() }.forEach { line ->
            Text(line, color = colors.muted, fontSize = 11.sp, maxLines = 3)
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) {
                Text(actionLabel, color = colors.cyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun PreviewBox(title: String, meta: String, body: String, onClose: () -> Unit) {
    val colors = Nexus.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.bg)
            .border(1.dp, colors.cyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = colors.text, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("Back", color = colors.cyan, fontSize = 11.sp) }
        }
        if (meta.isNotBlank()) Text(meta, color = colors.muted, fontSize = 10.sp)
        Spacer(Modifier.height(6.dp))
        Text(body, color = colors.text, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun McpServerCard(
    server: McpServerItem,
    outputs: Map<String, String>,
    onRefresh: () -> Unit,
    onDelete: () -> Unit,
    onSaveTool: (String, Boolean, Boolean) -> Unit,
    onCallTool: (String, String) -> Unit
) {
    val colors = Nexus.colors
    var expanded by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            containerColor = colors.surface,
            title = { Text("Remove ${server.name}?", color = colors.text) },
            text = { Text("This will delete the MCP connection and encrypted token from your account.", color = colors.muted) },
            confirmButton = {
                TextButton(onClick = { confirmRemove = false; onDelete() }) { Text("Remove", color = colors.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemove = false }) { Text("Cancel", color = colors.muted) }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, if (server.connected) colors.cyan.copy(alpha = 0.4f) else colors.danger.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (server.connected) colors.green else colors.danger)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(server.name, color = colors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("${server.tools.size} tools · ${server.url}", color = colors.muted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(
                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = "Expand",
                tint = colors.muted
            )
        }
        if (expanded) {
            server.tools.forEach { tool ->
                var readOnly by remember(tool.name, tool.readOnly) { mutableStateOf(tool.readOnly) }
                var aiEnabled by remember(tool.name, tool.aiEnabled) { mutableStateOf(tool.aiEnabled) }
                var showRun by remember { mutableStateOf(false) }
                var argsText by remember { mutableStateOf("{}") }
                var confirmCall by remember { mutableStateOf(false) }

                if (confirmCall) {
                    AlertDialog(
                        onDismissRequest = { confirmCall = false },
                        containerColor = colors.surface,
                        title = { Text("Run ${tool.name}?", color = colors.text) },
                        text = { Text("This external MCP server may perform actions beyond NEXUS control. Continue only if you trust it.", color = colors.muted) },
                        confirmButton = {
                            TextButton(onClick = { confirmCall = false; onCallTool(tool.name, argsText) }) {
                                Text("Run", color = colors.cyan, fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { confirmCall = false }) { Text("Cancel", color = colors.muted) }
                        }
                    )
                }

                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                Text(tool.name, color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                if (tool.description.isNotBlank()) Text(tool.description, color = colors.muted, fontSize = 10.5.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Read-only", color = colors.muted, fontSize = 10.sp)
                    Switch(checked = readOnly, onCheckedChange = {
                        readOnly = it
                        if (!it) aiEnabled = false
                    })
                    Text("AI", color = colors.muted, fontSize = 10.sp)
                    Switch(checked = aiEnabled, enabled = readOnly, onCheckedChange = { aiEnabled = it })
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { onSaveTool(tool.name, readOnly, aiEnabled) }) {
                        Text("Save", color = colors.cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                TextButton(onClick = { showRun = !showRun }, contentPadding = PaddingValues(0.dp)) {
                    Text(if (showRun) "Hide runner" else "Test tool", color = colors.cyan, fontSize = 11.sp)
                }
                if (showRun) {
                    OutlinedTextField(
                        value = argsText,
                        onValueChange = { argsText = it },
                        label = { Text("Arguments (JSON)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = { confirmCall = true }, modifier = Modifier.padding(top = 6.dp)) {
                        Text("Review & run", fontSize = 12.sp)
                    }
                    outputs["${server.id}::${tool.name}"]?.let { out ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.codeBg)
                                .horizontalScroll(rememberScrollState())
                                .padding(8.dp)
                        ) {
                            Text(out, color = colors.codeText, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onRefresh) { Text("Refresh tools", color = colors.cyan, fontSize = 11.5.sp) }
                TextButton(onClick = { confirmRemove = true }) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = colors.danger, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Disconnect", color = colors.danger, fontSize = 11.5.sp)
                }
            }
        }
    }
}
