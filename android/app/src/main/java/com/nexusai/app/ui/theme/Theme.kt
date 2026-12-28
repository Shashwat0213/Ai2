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
    val assistantBubble: Color
)

val DarkNexusColors = NexusColors(
    bg = Color(0xFF070B18),
    surface = Color(0xFF0D1528),
    surfaceAlt = Color(0xFF111D34),
    border = Color(0xFF243554),
    text = Color(0xFFF1F5FF),
    muted = Color(0xFF93A4C2),
    cyan = Color(0xFF42DFF1),
    blue = Color(0xFF277CF4),
    violet = Color(0xFF916BFF),
    green = Color(0xFF36D69B),
    danger = Color(0xFFFF9AA8),
    warning = Color(0xFFFFD58B),
    codeBg = Color(0xFF070D18),
    codeText = Color(0xFF9EE5FF),
    userBubbleStart = Color(0xFF174B83),
    userBubbleEnd = Color(0xFF26366C),
    userBubbleText = Color(0xFFF4F8FF),
    assistantBubble = Color(0xFF111D32)
)

val LightNexusColors = NexusColors(
    bg = Color(0xFFF3F6FC),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFEEF3FB),
    border = Color(0xFFD8E1EF),
    text = Color(0xFF17243B),
    muted = Color(0xFF5C6C85),
    cyan = Color(0xFF087DA5),
    blue = Color(0xFF2067B2),
    violet = Color(0xFF6259E8),
    green = Color(0xFF129968),
    danger = Color(0xFFC9354B),
    warning = Color(0xFF9A6A16),
    codeBg = Color(0xFF0F192B),
    codeText = Color(0xFF9EE5FF),
    userBubbleStart = Color(0xFF2067B2),
    userBubbleEnd = Color(0xFF354C95),
    userBubbleText = Color(0xFFFFFFFF),
    assistantBubble = Color(0xFFEDF3FB)
)

val LocalNexusColors = staticCompositionLocalOf { DarkNexusColors }

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF42DFF1),
    onPrimary = Color(0xFF061522),
    secondary = Color(0xFF916BFF),
    background = Color(0xFF070B18),
    surface = Color(0xFF0D1528),
    onBackground = Color(0xFFF1F5FF),
    onSurface = Color(0xFFF1F5FF),
    outline = Color(0xFF243554),
    error = Color(0xFFFF9AA8)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF087DA5),
    onPrimary = Color.White,
    secondary = Color(0xFF6259E8),
    background = Color(0xFFF3F6FC),
    surface = Color.White,
    onBackground = Color(0xFF17243B),
    onSurface = Color(0xFF17243B),
    outline = Color(0xFFD8E1EF),
    error = Color(0xFFC9354B)
)

private val NexusTypography = Typography(
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelSmall = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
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
