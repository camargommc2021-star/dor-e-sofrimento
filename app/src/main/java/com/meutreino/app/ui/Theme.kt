package com.meutreino.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meutreino.app.data.Prefs

/** Cores da marca "Dor e Sofrimento": brasa (vermelho → laranja → âmbar). */
object Brand {
    val Red = Color(0xFFE5172F)
    val Ember = Color(0xFFFF5A3C)
    val Orange = Color(0xFFFF7A1A)
    val Amber = Color(0xFFFFA62B)
    val Gold = Color(0xFFFFC53D)
    val Success = Color(0xFF34D399)

    val Gradient: Brush = Brush.linearGradient(listOf(Red, Orange, Amber))
    val SoftGradient: Brush = Brush.linearGradient(listOf(Color(0x33E5172F), Color(0x22FFA62B)))
}

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF5A3C),
    onPrimary = Color(0xFF1F0500),
    primaryContainer = Color(0xFF4A1508),
    onPrimaryContainer = Color(0xFFFFB4A1),
    secondary = Color(0xFFFFB347),
    onSecondary = Color(0xFF2B1700),
    secondaryContainer = Color(0xFF3D2800),
    onSecondaryContainer = Color(0xFFFFDDB3),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF00281A),
    tertiaryContainer = Color(0xFF0E3A2A),
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = Color(0xFF0B0B0E),
    onBackground = Color(0xFFF2EFEE),
    surface = Color(0xFF0B0B0E),
    onSurface = Color(0xFFF2EFEE),
    surfaceVariant = Color(0xFF26262D),
    onSurfaceVariant = Color(0xFFB4AFAD),
    surfaceContainerLowest = Color(0xFF070709),
    surfaceContainerLow = Color(0xFF111115),
    surfaceContainer = Color(0xFF16161B),
    surfaceContainerHigh = Color(0xFF1E1E24),
    surfaceContainerHighest = Color(0xFF28282F),
    outline = Color(0xFF4A464A),
    outlineVariant = Color(0xFF2C2A30),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFFD93A1E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBD1),
    onPrimaryContainer = Color(0xFF3B0900),
    secondary = Color(0xFFB36B00),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDDB3),
    onSecondaryContainer = Color(0xFF2B1700),
    tertiary = Color(0xFF0E8F62),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFB7F2D8),
    onTertiaryContainer = Color(0xFF00281A),
    background = Color(0xFFFAF7F5),
    onBackground = Color(0xFF1C1B1D),
    surface = Color(0xFFFAF7F5),
    onSurface = Color(0xFF1C1B1D),
    surfaceVariant = Color(0xFFEFE8E5),
    onSurfaceVariant = Color(0xFF5B5552),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F2EF),
    surfaceContainer = Color(0xFFF2ECE9),
    surfaceContainerHigh = Color(0xFFEDE6E3),
    surfaceContainerHighest = Color(0xFFE7E0DD),
    outline = Color(0xFF8E8682),
    outlineVariant = Color(0xFFDDD5D1),
)

private val AppTypography: Typography = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.copy(fontWeight = FontWeight.Black, letterSpacing = (-1).sp),
        displayMedium = t.displayMedium.copy(fontWeight = FontWeight.Black, letterSpacing = (-1).sp),
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.25).sp),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.Bold),
        titleSmall = t.titleSmall.copy(fontWeight = FontWeight.Bold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.Bold),
        labelMedium = t.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        labelSmall = t.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun MeuTreinoTheme(themeMode: Int = Prefs.THEME_DARK, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        Prefs.THEME_LIGHT -> false
        Prefs.THEME_SYSTEM -> isSystemInDarkTheme()
        else -> true
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
