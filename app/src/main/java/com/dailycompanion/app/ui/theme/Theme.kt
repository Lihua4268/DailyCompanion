package com.dailycompanion.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Apple HIG / Cupertino-inspired Daylight Color Scheme
private val CupertinoLightColors = lightColorScheme(
    primary = Color(0xFF007AFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5F1FF),
    onPrimaryContainer = Color(0xFF003A80),
    secondary = Color(0xFF34C759),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3F8E9),
    onSecondaryContainer = Color(0xFF0A4D1C),
    tertiary = Color(0xFFFF9500),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFF1DB),
    onTertiaryContainer = Color(0xFF663C00),
    error = Color(0xFFFF3B30),
    background = Color(0xFFF2F2F7), // iOS systemGroupedBackground
    onBackground = Color(0xFF1C1C1E),
    surface = Color(0xFFFFFFFF),    // iOS secondarySystemGroupedBackground (inset cards)
    onSurface = Color(0xFF1C1C1E),
    surfaceVariant = Color(0xFFEFEFF4), // iOS capsule / pill background
    onSurfaceVariant = Color(0xFF6E6E73),
    outline = Color(0xFFAEAEB2),
    outlineVariant = Color(0x14000000) // 0.5dp Cupertino hairline border
)

// Apple HIG / Cupertino-inspired Midnight Dark Color Scheme
private val CupertinoDarkColors = darkColorScheme(
    primary = Color(0xFF0A84FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0F2D52),
    onPrimaryContainer = Color(0xFFD6E9FF),
    secondary = Color(0xFF30D158),
    onSecondary = Color(0xFF003910),
    secondaryContainer = Color(0xFF103D1D),
    onSecondaryContainer = Color(0xFFC8F7D4),
    tertiary = Color(0xFFFF9F0A),
    onTertiary = Color(0xFF3F2200),
    tertiaryContainer = Color(0xFF4A2E05),
    onTertiaryContainer = Color(0xFFFFE3BA),
    error = Color(0xFFFF453A),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF2F2F7),
    surface = Color(0xFF1C1C1E),
    onSurface = Color(0xFFF2F2F7),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFF98989D),
    outline = Color(0xFF636366),
    outlineVariant = Color(0x24FFFFFF)
)

private val CupertinoTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.15).sp
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Normal
    )
)

@Composable
fun DailyCompanionTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CupertinoDarkColors else CupertinoLightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CupertinoTypography,
        content = content
    )
}
