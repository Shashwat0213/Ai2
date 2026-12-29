package com.nexusai.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

@Immutable
data class NexusColors(
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val border: Color,
    val text: Color,
    val muted: Color,
    val cyan: Color,
    val blue: Color,
    val violet: Color,
    val green: Color,
    val danger: Color,
    val warning: Color,
    val codeBg: Color,
    val codeText: Color,
    val userBubbleStart: Color,
    val userBubbleEnd: Color,
    val userBubbleText: Color,
    val assistantBubble: Color,
    val isDark: Boolean
)

// Obsidian Studio — refined, high-contrast, flagship dark aesthetic
val DarkNexusColors = NexusColors(
    bg = Color(0xFF060912),
    surface = Color(0xFF0E1424),
    surfaceAlt = Color(0xFF151E34),
    border = Color(0xFF1F2B47),
    text = Color(0xFFF4F7FC),
    muted = Color(0xFF8D9EBA),
    cyan = Color(0xFF38E1F2),
    blue = Color(0xFF3B82F6),
    violet = Color(0xFF8B6CFF),
    green = Color(0xFF2FD196),
    danger = Color(0xFFFF8FA3),
    warning = Color(0xFFFFCF70),
    codeBg = Color(0xFF090E1B),
    codeText = Color(0xFFA5E8FF),
    userBubbleStart = Color(0xFF2563EB),
    userBubbleEnd = Color(0xFF6D4AFF),
    userBubbleText = Color(0xFFFFFFFF),
    assistantBubble = Color(0xFF0E1424),
    isDark = true
)

// Porcelain Studio — crisp, airy, editorial light aesthetic
val LightNexusColors = NexusColors(
    bg = Color(0xFFF5F7FC),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFEDF2FA),
    border = Color(0xFFE2E8F4),
    text = Color(0xFF101828),
    muted = Color(0xFF5A6B84),
    cyan = Color(0xFF087EA4),
    blue = Color(0xFF2563EB),
    violet = Color(0xFF5E5CE6),
    green = Color(0xFF0F9F6E),
    danger = Color(0xFFDC2626),
    warning = Color(0xFFB45309),
    codeBg = Color(0xFF0F172A),
    codeText = Color(0xFFA5E8FF),
    userBubbleStart = Color(0xFF2563EB),
    userBubbleEnd = Color(0xFF5E5CE6),
    userBubbleText = Color(0xFFFFFFFF),
    assistantBubble = Color(0xFFFFFFFF),
    isDark = false
)

val LocalNexusColors = staticCompositionLocalOf { DarkNexusColors }

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF38E1F2),
    onPrimary = Color(0xFF04131D),
    secondary = Color(0xFF8B6CFF),
    background = Color(0xFF060912),
    surface = Color(0xFF0E1424),
    surfaceVariant = Color(0xFF151E34),
    onBackground = Color(0xFFF4F7FC),
    onSurface = Color(0xFFF4F7FC),
    outline = Color(0xFF1F2B47),
    error = Color(0xFFFF8FA3)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF087EA4),
    onPrimary = Color.White,
    secondary = Color(0xFF5E5CE6),
    background = Color(0xFFF5F7FC),
    surface = Color.White,
    surfaceVariant = Color(0xFFEDF2FA),
    onBackground = Color(0xFF101828),
    onSurface = Color(0xFF101828),
    outline = Color(0xFFE2E8F4),
    error = Color(0xFFDC2626)
)

private val NexusTypography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.7).sp, lineHeight = 33.sp),
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    bodyMedium = TextStyle(fontSize = 14.5.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelSmall = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
)

@Composable
fun NexusTheme(
    themeMode: String = "dark",
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        "light" -> false
        "system" -> isSystemInDarkTheme()
        else -> true
    }
    val colors = if (isDark) DarkNexusColors else LightNexusColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }
    CompositionLocalProvider(LocalNexusColors provides colors) {
        MaterialTheme(
            colorScheme = if (isDark) DarkScheme else LightScheme,
            typography = NexusTypography,
            content = content
        )
    }
}

object Nexus {
    val colors: NexusColors
        @Composable get() = LocalNexusColors.current
}
