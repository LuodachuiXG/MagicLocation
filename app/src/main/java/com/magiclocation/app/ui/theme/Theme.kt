package com.magiclocation.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF55427B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE9DFFF),
    onPrimaryContainer = Color(0xFF3D2B60),
    secondary = Color(0xFF006A6A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF9CF1F3),
    onSecondaryContainer = Color(0xFF004F4F),
    tertiary = Color(0xFF795369),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8EC),
    onTertiaryContainer = Color(0xFF603C51),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    background = Color(0xFFFCF8FD),
    onBackground = Color(0xFF1B1921),
    surface = Color(0xFFFCF8FD),
    onSurface = Color(0xFF1B1921),
    surfaceVariant = Color(0xFFE8E1EC),
    onSurfaceVariant = Color(0xFF4A4552),
    outline = Color(0xFF7B7482),
    outlineVariant = Color(0xFFCCC4D2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F1F8),
    surfaceContainer = Color(0xFFF0EBF3),
    surfaceContainerHigh = Color(0xFFEBE5EE),
    surfaceContainerHighest = Color(0xFFE5DFE8)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFD2BCFF),
    onPrimary = Color(0xFF392660),
    primaryContainer = Color(0xFF504178),
    onPrimaryContainer = Color(0xFFE9DFFF),
    secondary = Color(0xFF80D5D7),
    onSecondary = Color(0xFF003737),
    secondaryContainer = Color(0xFF004F4F),
    onSecondaryContainer = Color(0xFF9CF1F3),
    tertiary = Color(0xFFE9B9D3),
    onTertiary = Color(0xFF48263B),
    tertiaryContainer = Color(0xFF603C51),
    onTertiaryContainer = Color(0xFFFFD8EC),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF141218),
    onBackground = Color(0xFFE5DFE8),
    surface = Color(0xFF141218),
    onSurface = Color(0xFFE5DFE8),
    surfaceVariant = Color(0xFF4A4552),
    onSurfaceVariant = Color(0xFFCCC4D2),
    outline = Color(0xFF968F9C),
    outlineVariant = Color(0xFF4A4552),
    surfaceContainerLowest = Color(0xFF0E0D12),
    surfaceContainerLow = Color(0xFF1C1A20),
    surfaceContainer = Color(0xFF201E24),
    surfaceContainerHigh = Color(0xFF2B282F),
    surfaceContainerHighest = Color(0xFF36333A)
)

private val MagicTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 25.sp,
        lineHeight = 32.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.25.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.2.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    )
)

val CoordinateTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Medium,
    fontSize = 16.sp,
    lineHeight = 24.sp,
    letterSpacing = 0.sp
)

@Composable
fun MagicLocationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = MagicTypography,
        content = content
    )
}
