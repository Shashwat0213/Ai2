package com.nexusai.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexusai.app.R
import com.nexusai.app.ui.theme.Nexus
import kotlinx.coroutines.delay

@Composable
fun SplashLoadingScreen(onFinished: () -> Unit) {
    val colors = Nexus.colors
    val emblemScale = remember { Animatable(0.76f) }
    val contentAlpha = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "splash")
    val glowPulse by infinite.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glowPulse"
    )
    val sweepFraction by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1050, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep"
    )

    LaunchedEffect(Unit) {
        emblemScale.animateTo(1f, animationSpec = tween(520, easing = FastOutSlowInEasing))
        contentAlpha.animateTo(1f, animationSpec = tween(380))
        delay(650L)
        onFinished()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060A15))
    ) {
        // Soft ambient radial aura behind emblem
        Box(
            modifier = Modifier
                .size(260.dp)
                .scale(glowPulse)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            Color(0xFF38E1F2).copy(alpha = 0.22f),
                            Color(0xFF8B6CFF).copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(116.dp)
                    .scale(emblemScale.value)
                    .clip(RoundedCornerShape(32.dp))
                    .background(Color(0xFF060A15))
                    .border(
                        1.dp,
                        Brush.linearGradient(listOf(colors.cyan.copy(alpha = 0.65f), colors.violet.copy(alpha = 0.65f))),
                        RoundedCornerShape(32.dp)
                    )
                    .padding(6.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.nexus_logo),
                    contentDescription = "NEXUS AI",
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(26.dp))
                )
            }

            Spacer(Modifier.height(22.dp))
            Text(
                "NEXUS AI",
                color = Color(0xFFF4F7FC),
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.6.sp,
                modifier = Modifier.alpha(contentAlpha.value)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Smart AI · Plugins · Instant Voice",
                color = Color(0xFF8D9EBA),
                fontSize = 12.sp,
                letterSpacing = 0.5.sp,
                modifier = Modifier.alpha(contentAlpha.value)
            )

            Spacer(Modifier.height(32.dp))

            // Sleek animated loading track
            Box(
                modifier = Modifier
                    .width(156.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color(0xFF1F2B47))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = 0.35f + 0.65f * sweepFraction)
                        .height(3.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF38E1F2), Color(0xFF8B6CFF))))
                )
            }
        }

        Text(
            "Initializing workspace…",
            color = Color(0xFF6B7B99),
            fontSize = 10.5.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 42.dp)
                .alpha(contentAlpha.value)
        )
    }
}
