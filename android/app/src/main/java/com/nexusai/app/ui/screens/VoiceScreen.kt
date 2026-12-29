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
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexusai.app.NexusUiState
import com.nexusai.app.ui.theme.Nexus

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceScreen(
    state: NexusUiState,
    onToggleListening: () -> Unit,
    onLanguageChange: (String) -> Unit,
    onToggleVoiceOutput: () -> Unit,
    onReadLastReply: () -> Unit,
    onStopSpeaking: () -> Unit,
    onWakeWordChange: (Boolean) -> Unit,
    onQuickPhoneCommand: (String) -> Unit
) {
    val colors = Nexus.colors
    val infinite = rememberInfiniteTransition(label = "orb")
    val pulse by infinite.animateFloat(
        initialValue = 1f,
        targetValue = if (state.isListening) 1.16f else 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (state.isListening) 620 else 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val outerPulse by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = if (state.isListening) 1.24f else 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (state.isListening) 950 else 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "outerPulse"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text("HANDS-FREE ASSISTANT", color = colors.cyan, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
            Text("Voice Assistant", color = colors.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Text("Speak naturally in Hindi, Hinglish, or English.", color = colors.muted, fontSize = 12.sp)
        }

        // Background "Hey NEXUS" Wake-Word Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(if (state.wakeWordEnabled) colors.cyan.copy(alpha = 0.1f) else colors.surface)
                .border(1.dp, if (state.wakeWordEnabled) colors.cyan else colors.border, RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (state.wakeWordEnabled) colors.cyan.copy(alpha = 0.22f) else colors.surfaceAlt)
                ) {
                    Icon(
                        Icons.Rounded.Hearing,
                        contentDescription = null,
                        tint = if (state.wakeWordEnabled) colors.cyan else colors.muted,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Background \"Hey NEXUS\"",
                        color = colors.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                    Text(
                        if (state.wakeWordEnabled) "Active in background · persistent notification shown" else "Control your phone hands-free from any app",
                        color = if (state.wakeWordEnabled) colors.cyan else colors.muted,
                        fontSize = 10.5.sp
                    )
                }
                Switch(
                    checked = state.wakeWordEnabled,
                    onCheckedChange = onWakeWordChange
                )
            }
            Text(
                "Android requires a visible notification with a Stop button while the microphone runs in the background. If your phone stops it automatically, set NEXUS AI battery usage to Unrestricted.",
                color = colors.muted,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF102447), colors.surface)))
                .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                .padding(horizontal = 20.dp, vertical = 28.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(196.dp)) {
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .scale(outerPulse)
                        .clip(CircleShape)
                        .background(
                            (if (state.isListening) colors.danger else colors.violet).copy(alpha = if (state.isListening) 0.11f else 0.05f)
                        )
                        .border(1.dp, (if (state.isListening) colors.danger else colors.cyan).copy(alpha = 0.22f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(152.dp)
                        .scale(pulse)
                        .clip(CircleShape)
                        .background(colors.cyan.copy(alpha = if (state.isListening) 0.16f else 0.08f))
                        .border(1.dp, colors.cyan.copy(alpha = 0.4f), CircleShape)
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(124.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                if (state.isListening) listOf(Color(0xFFB0446B), Color(0xFF3A1A48))
                                else listOf(Color(0xFF1D5791), Color(0xFF111A48))
                            )
                        )
                        .border(2.dp, if (state.isListening) colors.danger else colors.cyan, CircleShape)
                        .clickable { onToggleListening() }
                ) {
                    Icon(
                        imageVector = if (state.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = "Voice Assistant",
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                if (state.isListening) "Listening…" else "Tap to speak",
                color = colors.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text("Say “Hey NEXUS” or run a phone command directly.", color = colors.muted, fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))

            Button(
                onClick = onToggleListening,
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .background(
                        Brush.horizontalGradient(
                            if (state.isListening) listOf(Color(0xFFB0446B), Color(0xFF7C3E9D))
                            else listOf(colors.violet, Color(0xFF178FC8))
                        ),
                        RoundedCornerShape(14.dp)
                    )
            ) {
                Icon(
                    imageVector = if (state.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (state.isListening) "Stop listening" else "Start listening",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(state.voiceStatus, color = colors.cyan, fontSize = 12.sp, textAlign = TextAlign.Center)

            HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 18.dp))

            Text("Voice language", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("hi-IN" to "हिन्दी", "en-IN" to "English (IN)", "en-US" to "English (US)").forEach { (code, label) ->
                    val selected = state.prefs.voiceLanguage == code
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.cyan.copy(alpha = 0.2f) else colors.bg)
                            .border(1.dp, if (selected) colors.cyan else colors.border, RoundedCornerShape(10.dp))
                            .clickable { onLanguageChange(code) }
                            .padding(vertical = 10.dp)
                    ) {
                        Text(label, color = if (selected) colors.cyan else colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            OutlinedButton(
                onClick = onToggleVoiceOutput,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (state.prefs.voiceOutput) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = null,
                    tint = colors.cyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (state.prefs.voiceOutput) "Auto voice replies on" else "Auto voice replies off",
                    color = colors.text,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onReadLastReply, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Read last", color = colors.text, fontSize = 12.sp)
                }
                OutlinedButton(onClick = onStopSpeaking, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, tint = colors.danger, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Stop audio", color = colors.text, fontSize = 12.sp)
                }
            }
        }

        // Quick Phone Commands Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(18.dp))
                Text("Quick phone commands", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
            }
            Text(
                "Tap to run instantly or speak them in English / Hinglish.",
                color = colors.muted,
                fontSize = 11.sp
            )
            val quickCommands = listOf(
                "🔦 Torch on" to "turn on torch",
                "Torch off" to "turn off torch",
                "🔋 Battery %" to "battery percentage",
                "🕒 Time" to "what time is it",
                "⏱️ 5 min timer" to "set a 5 minute timer",
                "▶ YouTube" to "open YouTube",
                "📶 Wi-Fi" to "open wifi settings",
                "📷 Camera" to "open camera"
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                quickCommands.forEach { (label, cmd) ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(colors.surfaceAlt)
                            .border(1.dp, colors.border, RoundedCornerShape(99.dp))
                            .clickable { onQuickPhoneCommand(cmd) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(label, color = colors.text, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
