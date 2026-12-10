package com.guiatreino.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Cores inspiradas nas luzes azuis da academia. */
object Brand {
    val Indigo = Color(0xFF3D2BFF)
    val Violet = Color(0xFF6E5BFF)
    val Cyan = Color(0xFF22D3EE)
    val YouTube = Color(0xFFFF0033)
    val Gradient: Brush = Brush.linearGradient(listOf(Indigo, Violet, Cyan))
    val Soft: Brush = Brush.linearGradient(listOf(Color(0x333D2BFF), Color(0x2222D3EE)))
}

private val Colors = darkColorScheme(
    primary = Color(0xFF8B7DFF),
    onPrimary = Color(0xFF0E0A3A),
    primaryContainer = Color(0xFF2A2170),
    onPrimaryContainer = Color(0xFFDCD7FF),
    secondary = Color(0xFF22D3EE),
    onSecondary = Color(0xFF00252C),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF00281A),
    background = Color(0xFF0B0B12),
    onBackground = Color(0xFFEEEDF5),
    surface = Color(0xFF0B0B12),
    onSurface = Color(0xFFEEEDF5),
    surfaceVariant = Color(0xFF25243A),
    onSurfaceVariant = Color(0xFFADABC2),
    surfaceContainerLowest = Color(0xFF07070C),
    surfaceContainerLow = Color(0xFF11111B),
    surfaceContainer = Color(0xFF171724),
    surfaceContainerHigh = Color(0xFF1F1F2E),
    surfaceContainerHighest = Color(0xFF292939),
    outline = Color(0xFF4A4860),
    outlineVariant = Color(0xFF2D2C40),
)

private val AppTypography: Typography = Typography().let { t ->
    t.copy(
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.Bold),
        titleSmall = t.titleSmall.copy(fontWeight = FontWeight.Bold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.Bold),
        labelSmall = t.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun GuiaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = AppTypography, shapes = AppShapes, content = content)
}
