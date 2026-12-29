package com.nexusai.app.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexusai.app.NexusUiState
import com.nexusai.app.data.McpServerItem
import com.nexusai.app.ui.theme.Nexus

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
    onToggleAdvancedMcp: () -> Unit
) {
    val colors = Nexus.colors
    val context = LocalContext.current
    val status = state.workspaceStatus
    val connected = status?.connected == true

    var activeToolTab by remember { mutableStateOf("gmail") }
    var gmailQuery by remember { mutableStateOf("") }
    var driveQuery by remember { mutableStateOf("") }
    var mcpName by remember { mutableStateOf("") }
    var mcpUrl by remember { mutableStateOf("") }
    var mcpToken by remember { mutableStateOf("") }
    var confirmDisconnectGoogle by remember { mutableStateOf(false) }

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
            title = { Text("Disconnect Google?") },
            text = { Text("NEXUS AI will revoke and remove your stored Google Workspace tokens.") },
            confirmButton = {
                TextButton(onClick = { confirmDisconnectGoogle = false; onDisconnectGoogle() }) {
                    Text("Disconnect", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisconnectGoogle = false }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("YOUR DIGITAL WORKSPACE", color = colors.cyan, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                Text("Connections", color = colors.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Text("Connect your apps and choose what NEXUS can access.", color = colors.muted, fontSize = 12.sp)
            }
        }

        // Google Account Card
        item {
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF7F9FF))
                    ) {
                        Text("G", color = Color(0xFF4285F4), fontWeight = FontWeight.Black, fontSize = 22.sp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Google account", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            text = when {
                                status == null -> "Checking Google connection…"
                                !connected -> "Your Google account is not connected."
                                status.healthyCount == 3 -> "Gmail, Calendar and Drive APIs are responding."
                                else -> "Connected, ${3 - status.healthyCount} service(s) need attention."
                            },
                            color = colors.muted,
                            fontSize = 11.sp
                        )
                    }
                    val badgeOk = connected && (status?.healthyCount == 3)
                    Text(
                        text = if (!connected) "Off" else "${status?.healthyCount ?: 0}/3",
                        color = if (badgeOk) colors.green else colors.warning,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (badgeOk) colors.green.copy(alpha = 0.14f) else colors.warning.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!connected) {
                        Button(onClick = { onConnectGoogle(context) }) {
                            Text("Connect Google account")
                        }
                    } else {
                        OutlinedButton(onClick = { confirmDisconnectGoogle = true }) {
                            Text("Disconnect", color = colors.danger)
                        }
                    }
                    OutlinedButton(onClick = onRefreshAll) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Refresh")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Read-only access. NEXUS cannot send emails or modify your files and events.", color = colors.muted, fontSize = 10.sp)
            }
        }

        // Google Services switches
        item {
            CardBox {
                Text("Google services", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                ServiceRow("M", Color(0xFFFF8C83), "Gmail", status?.gmail?.message ?: "Not connected", status?.gmail?.ok == true, state.workspacePerms.gmail, connected && status?.gmail?.ok == true && !state.permSaving) {
                    onTogglePermission("gmail", it)
                }
                HorizontalDivider(color = colors.border)
                ServiceRow("31", Color(0xFF83B7FF), "Google Calendar", status?.calendar?.message ?: "Not connected", status?.calendar?.ok == true, state.workspacePerms.calendar, connected && status?.calendar?.ok == true && !state.permSaving) {
                    onTogglePermission("calendar", it)
                }
                HorizontalDivider(color = colors.border)
                ServiceRow("▲", Color(0xFF83E2B1), "Google Drive", status?.drive?.message ?: "Not connected", status?.drive?.ok == true, state.workspacePerms.drive, connected && status?.drive?.ok == true && !state.permSaving) {
                    onTogglePermission("drive", it)
                }
            }
        }

        // Workspace Tools
        item {
            CardBox {
                Text("Workspace tools", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(10.dp))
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
                Spacer(Modifier.height(10.dp))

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
                            Button(onClick = { onSearchGmail(gmailQuery) }, enabled = connected && !state.toolBusy) {
                                Text("Go")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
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
                            Button(onClick = onLoadCalendar, enabled = connected && !state.toolBusy) {
                                Text("Load")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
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
                            Button(onClick = { onSearchDrive(driveQuery) }, enabled = connected && !state.toolBusy) {
                                Text("Go")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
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
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = colors.muted, fontSize = 11.sp)
                }
            }
        }

        // Developer / Advanced: External MCP Servers (collapsed by default to keep UI clean)
        item {
            CardBox {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleAdvancedMcp() }
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Advanced · External MCP", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            if (state.mcpServers.isEmpty()) "Optional developer tool servers (tap to expand)"
                            else "${state.mcpServers.size} server(s) connected",
                            color = colors.muted,
                            fontSize = 11.sp
                        )
                    }
                    Text(
                        if (state.showAdvancedMcp) "Hide" else "Open",
                        color = colors.cyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (state.showAdvancedMcp) {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = colors.border)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = mcpName,
                        onValueChange = { mcpName = it },
                        label = { Text("Connection name") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = mcpUrl,
                        onValueChange = { mcpUrl = it },
                        label = { Text("HTTPS endpoint (https://…/mcp)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = mcpToken,
                        onValueChange = { mcpToken = it },
                        label = { Text("Bearer token (optional)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            onConnectMcp(mcpName, mcpUrl, mcpToken) {
                                mcpName = ""
                                mcpUrl = ""
                                mcpToken = ""
                            }
                        },
                        enabled = !state.mcpConnecting && mcpName.isNotBlank() && mcpUrl.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (state.mcpConnecting) "Connecting…" else "Connect & discover tools")
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Security: HTTPS only; private IPs blocked. New tools are disabled by default. Only read-only approved tools can be used by AI.",
                        color = colors.muted,
                        fontSize = 10.sp
                    )

                    Spacer(Modifier.height(12.dp))
                    if (state.mcpServers.isEmpty()) {
                        Text("No external MCP servers connected yet.", color = colors.muted, fontSize = 12.sp)
                    } else {
                        state.mcpServers.forEach { server ->
                            McpServerCard(
                                server = server,
                                outputs = state.mcpCallOutputs,
                                onRefresh = { onRefreshMcp(server.id) },
                                onDelete = { onDeleteMcp(server.id) },
                                onSaveTool = { name, ro, ai -> onUpdateMcpTool(server.id, name, ro, ai) },
                                onCallTool = { name, args -> onCallMcpTool(server.id, name, args) }
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CardBox(content: @Composable () -> Unit) {
    val colors = Nexus.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(17.dp))
            .padding(14.dp)
    ) { content() }
}

@Composable
private fun ServiceRow(
    badge: String,
    badgeColor: Color,
    title: String,
    healthText: String,
    healthOk: Boolean,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = Nexus.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(colors.surfaceAlt)
        ) {
            Text(badge, color = badgeColor, fontWeight = FontWeight.Black, fontSize = 14.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(healthText, color = if (healthOk) colors.green else colors.muted, fontSize = 10.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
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
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(colors.bg)
            .border(1.dp, colors.border, RoundedCornerShape(11.dp))
            .padding(11.dp)
    ) {
        Text(title, color = colors.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        lines.filter { it.isNotBlank() }.forEach { line ->
            Text(line, color = colors.muted, fontSize = 11.sp, maxLines = 3)
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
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
            .clip(RoundedCornerShape(11.dp))
            .background(colors.bg)
            .border(1.dp, colors.cyan.copy(alpha = 0.5f), RoundedCornerShape(11.dp))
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
    var confirmRemove by remember { mutableStateOf(false) }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove ${server.name}?") },
            text = { Text("This will delete the MCP connection and encrypted token from your account.") },
            confirmButton = {
                TextButton(onClick = { confirmRemove = false; onDelete() }) { Text("Remove", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemove = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(colors.bg)
            .border(1.dp, colors.border, RoundedCornerShape(13.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(server.name, color = colors.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(server.url, color = colors.muted, fontSize = 10.sp)
            }
            Text(
                if (server.connected) "Connected" else "Unavailable",
                color = if (server.connected) colors.green else colors.danger,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
        server.tools.forEach { tool ->
            var readOnly by remember(tool.name, tool.readOnly) { mutableStateOf(tool.readOnly) }
            var aiEnabled by remember(tool.name, tool.aiEnabled) { mutableStateOf(tool.aiEnabled) }
            var showRun by remember { mutableStateOf(false) }
            var argsText by remember { mutableStateOf("{}") }
            var confirmCall by remember { mutableStateOf(false) }

            if (confirmCall) {
                AlertDialog(
                    onDismissRequest = { confirmCall = false },
                    title = { Text("Run ${tool.name}?") },
                    text = { Text("This external MCP server may perform actions beyond NEXUS control. Continue only if you trust it.") },
                    confirmButton = {
                        TextButton(onClick = { confirmCall = false; onCallTool(tool.name, argsText) }) {
                            Text("Run", color = colors.cyan)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmCall = false }) { Text("Cancel") }
                    }
                )
            }

            HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
            Text(tool.name, color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text(tool.description, color = colors.muted, fontSize = 10.sp)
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
                Text(if (showRun) "Hide manual runner" else "Run tool manually", color = colors.cyan, fontSize = 11.sp)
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
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onRefresh) { Text("Refresh tools", color = colors.cyan, fontSize = 11.sp) }
            TextButton(onClick = { confirmRemove = true }) {
                Icon(Icons.Rounded.Delete, contentDescription = null, tint = colors.danger, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Disconnect", color = colors.danger, fontSize = 11.sp)
            }
        }
    }
}
