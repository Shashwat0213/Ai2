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
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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

@Composable
fun VoiceScreen(
    state: NexusUiState,
    onToggleListening: () -> Unit,
    onLanguageChange: (String) -> Unit,
    onToggleVoiceOutput: () -> Unit
) {
    val colors = Nexus.colors
    val infinite = rememberInfiniteTransition(label = "orb")
    val pulse by infinite.animateFloat(
        initialValue = 1f,
        targetValue = if (state.isListening) 1.12f else 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (state.isListening) 650 else 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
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
            Text("Talk naturally with NEXUS AI.", color = colors.muted, fontSize = 12.sp)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF102447), colors.surface)
                    )
                )
                .border(1.dp, colors.border, RoundedCornerShape(20.dp))
                .padding(horizontal = 20.dp, vertical = 30.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(180.dp)) {
                Box(
                    modifier = Modifier
                        .size(172.dp)
                        .scale(pulse)
                        .clip(CircleShape)
                        .background(colors.cyan.copy(alpha = if (state.isListening) 0.16f else 0.08f))
                        .border(1.dp, colors.cyan.copy(alpha = 0.35f), CircleShape)
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(130.dp)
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
                        modifier = Modifier.size(46.dp)
                    )
                }
            }

            Spacer(Modifier.height(22.dp))
            Text(
                if (state.isListening) "Listening…" else "Tap to speak",
                color = colors.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text("Say “Hey NEXUS” or start a voice message.", color = colors.muted, fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))

            Button(
                onClick = onToggleListening,
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier
                    .height(48.dp)
                    .background(
                        Brush.horizontalGradient(
                            if (state.isListening) listOf(Color(0xFFB0446B), Color(0xFF7C3E9D))
                            else listOf(colors.violet, Color(0xFF178FC8))
                        ),
                        RoundedCornerShape(13.dp)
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

            Spacer(Modifier.height(14.dp))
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
                    if (state.prefs.voiceOutput) "Voice replies on" else "Voice replies off",
                    color = colors.text,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
