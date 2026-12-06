package com.smartattendance.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.smartattendance.app.domain.model.ThemeMode

@Immutable
data class AppSemanticColors(
    val isDark: Boolean,
    val primaryTint: Color,
    val primaryText: Color,
    val mutedSurface: Color,
    val borderSubtle: Color,
    val present: Color,
    val presentBg: Color,
    val absent: Color,
    val absentBg: Color,
    val leave: Color,
    val leaveBg: Color
)

private val LightSemanticColors = AppSemanticColors(
    isDark = false,
    primaryTint = BlueLight,
    primaryText = BluePrimary,
    mutedSurface = MutedSurfaceLight,
    borderSubtle = BorderLight,
    present = StatusPresent,
    presentBg = StatusPresentBg,
    absent = StatusAbsent,
    absentBg = StatusAbsentBg,
    leave = StatusLeave,
    leaveBg = StatusLeaveBg
)

private val DarkSemanticColors = AppSemanticColors(
    isDark = true,
    primaryTint = Color(0xFF172554),
    primaryText = Color(0xFF60A5FA),
    mutedSurface = DarkBlueCard,
    borderSubtle = Color(0xFF283548),
    present = StatusPresentDark,
    presentBg = StatusPresentBgDark,
    absent = StatusAbsentDark,
    absentBg = StatusAbsentBgDark,
    leave = StatusLeaveDark,
    leaveBg = StatusLeaveBgDark
)

val LocalAppColors = staticCompositionLocalOf { LightSemanticColors }

object AppTheme {
    val colors: AppSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAppColors.current
}

private val LightColorScheme = lightColorScheme(
    primary = BluePrimary,
    onPrimary = Color.White,
    primaryContainer = BlueLight,
    onPrimaryContainer = BlueDark,
    secondary = BlueAccent,
    onSecondary = Color.White,
    secondaryContainer = BlueLight,
    onSecondaryContainer = BlueDark,
    background = SoftSurface,
    onBackground = TextPrimaryLight,
    surface = CardWhite,
    onSurface = TextPrimaryLight,
    surfaceVariant = MutedSurfaceLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = BorderLight,
    outlineVariant = BorderLight,
    error = StatusAbsent,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF3B82F6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF172554),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF60A5FA),
    onSecondary = Color(0xFF041C3D),
    secondaryContainer = DarkBlueCard,
    onSecondaryContainer = TextPrimaryDark,
    background = DarkBlueBackground,
    onBackground = TextPrimaryDark,
    surface = DarkBlueSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = DarkBlueCard,
    onSurfaceVariant = TextSecondaryDark,
    outline = DarkBlueBorder,
    outlineVariant = Color(0xFF283548),
    error = StatusAbsentDark,
    onError = Color(0xFF450A0A)
)

@Composable
fun SmartAttendanceTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalAppColors provides semanticColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = SmartAttendanceTypography,
            content = content
        )
    }
}
