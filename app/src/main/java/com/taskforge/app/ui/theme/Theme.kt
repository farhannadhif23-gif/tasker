package com.taskforge.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object TaskForgeColors {
    val Canvas = Color(0xFF0F1419)
    val Surface = Color(0xFF182028)
    val SurfaceElevated = Color(0xFF222C37)
    val Border = Color(0xFF2D3947)
    val Amber = Color(0xFFF59E0B)
    val AmberDark = Color(0xFF78350F)
    val Teal = Color(0xFF14B8A6)
    val TealDark = Color(0xFF134E4A)
    val Coral = Color(0xFFEF4444)
    val CoralDark = Color(0xFF7F1D1D)
    val Green = Color(0xFF22C55E)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
}

private val TaskForgeDarkScheme = darkColorScheme(
    primary = TaskForgeColors.Amber,
    onPrimary = Color(0xFF0F1419),
    primaryContainer = TaskForgeColors.AmberDark,
    onPrimaryContainer = Color(0xFFFEF3C7),
    secondary = TaskForgeColors.Teal,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = TaskForgeColors.TealDark,
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFF60A5FA),
    background = TaskForgeColors.Canvas,
    onBackground = TaskForgeColors.TextPrimary,
    surface = TaskForgeColors.Surface,
    onSurface = TaskForgeColors.TextPrimary,
    surfaceVariant = TaskForgeColors.SurfaceElevated,
    onSurfaceVariant = TaskForgeColors.TextSecondary,
    outline = TaskForgeColors.Border,
    error = TaskForgeColors.Coral,
    onError = Color.White,
    errorContainer = TaskForgeColors.CoralDark,
    onErrorContainer = Color(0xFFFEE2E2)
)

private val TaskForgeTypography = Typography(
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp),
    bodySmall = TextStyle(fontSize = 12.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontFamily = FontFamily.Monospace)
)

@Composable
fun TaskForgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TaskForgeDarkScheme,
        typography = TaskForgeTypography,
        content = content
    )
}
