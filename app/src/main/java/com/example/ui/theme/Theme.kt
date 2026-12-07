package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode {
    SYSTEM, LIGHT, DARK, AMOLED
}

@Immutable
data class AirMouseExtendedColors(
    val card: Color,
    val surfaceRecessed: Color,
    val border: Color,
    val borderStrong: Color,
    val textMuted: Color,
    val accentSoft: Color,
    val connected: Color,
    val danger: Color,
    val warning: Color
)

val LocalExtendedColors = staticCompositionLocalOf {
    AirMouseExtendedColors(
        card = LightCard,
        surfaceRecessed = LightSurface,
        border = LightBorder,
        borderStrong = LightBorderStrong,
        textMuted = LightTextMuted,
        accentSoft = CobaltSoftLight,
        connected = StatusConnectedLight,
        danger = StatusDangerLight,
        warning = StatusWarningLight
    )
}

private val LightColorScheme = lightColorScheme(
    primary = CobaltAccentLight,
    onPrimary = Color.White,
    primaryContainer = CobaltSoftLight,
    onPrimaryContainer = CobaltAccentLight,
    secondary = LightTextSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSurface,
    onSecondaryContainer = LightTextPrimary,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightCard,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurface,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    outlineVariant = LightBorderStrong,
    error = StatusDangerLight,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = CobaltAccentDark,
    onPrimary = Color(0xFF0B1220),
    primaryContainer = CobaltSoftDark,
    onPrimaryContainer = CobaltAccentDark,
    secondary = DarkTextSecondary,
    onSecondary = Color(0xFF121315),
    secondaryContainer = DarkSurface,
    onSecondaryContainer = DarkTextPrimary,
    background = DarkBg,
    onBackground = DarkTextPrimary,
    surface = DarkCard,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurface,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    outlineVariant = DarkBorderStrong,
    error = StatusDangerDark,
    onError = Color(0xFF1F0909)
)

private val AmoledColorScheme = darkColorScheme(
    primary = CobaltAccentDark,
    onPrimary = Color(0xFF0B1220),
    primaryContainer = CobaltSoftDark,
    onPrimaryContainer = CobaltAccentDark,
    secondary = DarkTextSecondary,
    onSecondary = Color.Black,
    secondaryContainer = AmoledSurface,
    onSecondaryContainer = DarkTextPrimary,
    background = AmoledBg,
    onBackground = DarkTextPrimary,
    surface = AmoledCard,
    onSurface = DarkTextPrimary,
    surfaceVariant = AmoledSurface,
    onSurfaceVariant = DarkTextSecondary,
    outline = AmoledBorder,
    outlineVariant = DarkBorderStrong,
    error = StatusDangerDark,
    onError = Color(0xFF1F0909)
)

// Concentric shapes on the 4dp grid (no excessive pill shapes)
val AirMouseShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun AirMouseTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }

    val colorScheme = when {
        themeMode == ThemeMode.AMOLED -> AmoledColorScheme
        useDark -> DarkColorScheme
        else -> LightColorScheme
    }

    val extended = when {
        themeMode == ThemeMode.AMOLED -> AirMouseExtendedColors(
            card = AmoledCard,
            surfaceRecessed = AmoledSurface,
            border = AmoledBorder,
            borderStrong = DarkBorderStrong,
            textMuted = DarkTextMuted,
            accentSoft = CobaltSoftDark,
            connected = StatusConnectedDark,
            danger = StatusDangerDark,
            warning = StatusWarningDark
        )
        useDark -> AirMouseExtendedColors(
            card = DarkCard,
            surfaceRecessed = DarkSurface,
            border = DarkBorder,
            borderStrong = DarkBorderStrong,
            textMuted = DarkTextMuted,
            accentSoft = CobaltSoftDark,
            connected = StatusConnectedDark,
            danger = StatusDangerDark,
            warning = StatusWarningDark
        )
        else -> AirMouseExtendedColors(
            card = LightCard,
            surfaceRecessed = LightSurface,
            border = LightBorder,
            borderStrong = LightBorderStrong,
            textMuted = LightTextMuted,
            accentSoft = CobaltSoftLight,
            connected = StatusConnectedLight,
            danger = StatusDangerLight,
            warning = StatusWarningLight
        )
    }

    CompositionLocalProvider(LocalExtendedColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AirMouseTypography,
            shapes = AirMouseShapes,
            content = content
        )
    }
}
