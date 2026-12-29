package com.nexusai.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexusai.app.NexusUiState
import com.nexusai.app.ui.theme.Nexus

@Composable
fun VoiceScreen(
    state: NexusUiState,
    onToggleListening: () -> Unit,
    onLanguageChange: (String) -> Unit,
    onToggleVoiceOutput: () -> Unit,
    onReadLastReply: () -> Unit,
    onStopSpeaking: () -> Unit,
    onWakeWordChange: (Boolean) -> Unit,
    onInAppWakeWordChange: (Boolean) -> Unit,
    onQuickPhoneCommand: (String) -> Unit
) {
    val colors = Nexus.colors
    val infinite = rememberInfiniteTransition(label = "orb")
    val pulse by infinite.animateFloat(
        initialValue = 1f,
        targetValue = if (state.isListening) 1.16f else 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (state.isListening) 580 else 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val outerPulse by infinite.animateFloat(
        initialValue = 0.95f,
        targetValue = if (state.isListening) 1.25f else 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (state.isListening) 880 else 2500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "outerPulse"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column {
            Text("HANDS-FREE ASSISTANT", color = colors.cyan, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.8.sp)
            Text("Voice", color = colors.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
        }

        // Opt-in In-App "Hey Nexus" Wake Word Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(if (state.prefs.inAppWakeWord) colors.violet.copy(alpha = 0.12f) else colors.surface)
                .border(1.dp, if (state.prefs.inAppWakeWord) colors.violet else colors.border, RoundedCornerShape(20.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (state.prefs.inAppWakeWord) colors.violet.copy(alpha = 0.25f) else colors.surfaceAlt)
                ) {
                    Icon(
                        Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = if (state.prefs.inAppWakeWord) colors.cyan else colors.muted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("\"Hey Nexus\" Wake Word", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    Text(
                        if (state.prefs.inAppWakeWord) "Active while app is open · auto-pauses in background"
                        else "OFF by default · opt-in hands-free while app is open",
                        color = if (state.prefs.inAppWakeWord) colors.green else colors.muted,
                        fontSize = 11.sp
                    )
                }
                Switch(checked = state.prefs.inAppWakeWord, onCheckedChange = onInAppWakeWordChange)
            }
            Text(
                "Say \"Hey Nexus\" or \"Hey Nexus torch on\" / \"Hey Nexus play song on YouTube\" while NEXUS is on screen. Mic automatically stops when you minimize the app.",
                color = colors.muted,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }

        // Zero-Mic Quick Voice Bar Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(if (state.wakeWordEnabled) colors.cyan.copy(alpha = 0.1f) else colors.surface)
                .border(1.dp, if (state.wakeWordEnabled) colors.cyan else colors.border, RoundedCornerShape(20.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (state.wakeWordEnabled) colors.cyan.copy(alpha = 0.2f) else colors.surfaceAlt)
                ) {
                    Icon(
                        Icons.Rounded.Hearing,
                        contentDescription = null,
                        tint = if (state.wakeWordEnabled) colors.cyan else colors.muted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Quick Voice Bar (Zero-Mic)", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    Text(
                        if (state.wakeWordEnabled) "Ready · 0% mic used while idle" else "Silent notification tap-to-speak bar",
                        color = if (state.wakeWordEnabled) colors.green else colors.muted,
                        fontSize = 11.sp
                    )
                }
                Switch(checked = state.wakeWordEnabled, onCheckedChange = onWakeWordChange)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.bg)
                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Why screen-off \"Hey Google\" differs:",
                        color = colors.cyan,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Screen-off wake words use a special hardware DSP chip restricted to Google/OEM apps. Normal apps can't access it without keeping Android's green mic dot ON 24/7. Use \"Hey Nexus\" above when app is open, or these zero-mic triggers anywhere:",
                        color = colors.muted,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                    Text(
                        "• Quick Settings Tile: Pull down shade → Edit → add \"NEXUS Voice\"\n• Notification Bar: Toggle above → tap \"Speak\" or \"Scan\" anytime\n• App Icon: Long-press icon → Speak / Scan / New Chat / Plugins\n• Share Sheet: Share any photo or text from WhatsApp/Gallery to NEXUS",
                        color = colors.text,
                        fontSize = 10.sp,
                        lineHeight = 15.sp
                    )
                }
            }
        }

        // Hero Orb Stage
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.verticalGradient(
                        if (colors.isDark) listOf(Color(0xFF102042), colors.surface)
                        else listOf(Color(0xFFEEF4FF), colors.surface)
                    )
                )
                .border(1.dp, colors.border, RoundedCornerShape(26.dp))
                .padding(horizontal = 20.dp, vertical = 26.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(196.dp)) {
                Box(
                    modifier = Modifier
                        .size(182.dp)
                        .scale(outerPulse)
                        .clip(CircleShape)
                        .background((if (state.isListening) Color(0xFFE11D48) else colors.violet).copy(alpha = if (state.isListening) 0.14f else 0.08f))
                        .border(1.dp, (if (state.isListening) Color(0xFFFF8FA3) else colors.cyan).copy(alpha = 0.25f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(148.dp)
                        .scale(pulse)
                        .clip(CircleShape)
                        .background(colors.cyan.copy(alpha = if (state.isListening) 0.18f else 0.1f))
                        .border(1.dp, colors.cyan.copy(alpha = 0.45f), CircleShape)
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(116.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                if (state.isListening) listOf(Color(0xFFE11D48), Color(0xFF6D28D9))
                                else listOf(colors.blue, colors.violet)
                            )
                        )
                        .border(2.dp, if (state.isListening) Color(0xFFFF8FA3) else colors.cyan, CircleShape)
                        .clickable { onToggleListening() }
                ) {
                    Icon(
                        imageVector = if (state.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = "Voice Assistant",
                        tint = Color.White,
                        modifier = Modifier.size(42.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                if (state.isListening) "Listening…" else "Tap the orb to speak",
                color = colors.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                state.voiceStatus,
                color = colors.cyan,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )

            HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 18.dp))

            // Language selector pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.bg)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("hi-IN" to "हिन्दी", "en-IN" to "English (IN)", "en-US" to "English (US)").forEach { (code, label) ->
                    val selected = state.prefs.voiceLanguage == code
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) colors.surfaceAlt else Color.Transparent)
                            .border(1.dp, if (selected) colors.cyan.copy(alpha = 0.5f) else Color.Transparent, RoundedCornerShape(9.dp))
                            .clickable { onLanguageChange(code) }
                            .padding(vertical = 9.dp)
                    ) {
                        Text(label, color = if (selected) colors.cyan else colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Tip: Use English (IN) for mixed Hinglish commands like \"Play MrBeast latest video on YouTube\".",
                color = colors.muted,
                fontSize = 10.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onToggleVoiceOutput, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1.2f)) {
                    Icon(
                        if (state.prefs.voiceOutput) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = null,
                        tint = if (state.prefs.voiceOutput) colors.cyan else colors.muted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(if (state.prefs.voiceOutput) "Auto speak ON" else "Auto speak Off", color = colors.text, fontSize = 11.5.sp)
                }
                OutlinedButton(onClick = onReadLastReply, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(0.9f)) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(16.dp))
                    Text("Replay", color = colors.text, fontSize = 11.5.sp)
                }
                OutlinedButton(onClick = onStopSpeaking, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(0.8f)) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, tint = colors.danger, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Polished 2-Column Quick Phone Actions Grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(20.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(18.dp))
                Text("Quick device controls", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            val rows = listOf(
                listOf(
                    Triple(Icons.Rounded.FlashlightOn, Color(0xFFFFCF70), "Torch on" to "turn on torch"),
                    Triple(Icons.Rounded.FlashlightOff, Color(0xFF94A3B8), "Torch off" to "turn off torch")
                ),
                listOf(
                    Triple(Icons.Rounded.BatteryStd, Color(0xFF2FD196), "Battery %" to "battery percentage"),
                    Triple(Icons.Rounded.Schedule, Color(0xFF60A5FA), "Time" to "what time is it")
                ),
                listOf(
                    Triple(Icons.Rounded.Timer, Color(0xFFA78BFA), "5m timer" to "set a 5 minute timer"),
                    Triple(Icons.Rounded.PlayArrow, Color(0xFFFF5E7E), "YouTube" to "open YouTube")
                ),
                listOf(
                    Triple(Icons.Rounded.Wifi, Color(0xFF38E1F2), "Wi-Fi" to "open wifi settings"),
                    Triple(Icons.Rounded.CameraAlt, Color(0xFF34D399), "Camera" to "open camera")
                )
            )
            rows.forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { (icon, tint, labelCmd) ->
                        QuickControlButton(
                            icon = icon,
                            tint = tint,
                            label = labelCmd.first,
                            modifier = Modifier.weight(1f),
                            onClick = { onQuickPhoneCommand(labelCmd.second) }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun QuickControlButton(
    icon: ImageVector,
    tint: Color,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = Nexus.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bg)
            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(tint.copy(alpha = 0.14f))
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        }
        Text(label, color = colors.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    }
}
