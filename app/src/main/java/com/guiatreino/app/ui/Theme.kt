package com.guiatreino.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.guiatreino.app.R

/**
 * Identidade "chão da academia":
 * piso de borracha grafite, cores das anilhas olímpicas e o amarelo de sinalização.
 */
object Plate {
    val Red = Color(0xFFE5383B)     // anilha 25 kg
    val Blue = Color(0xFF2E6BE6)    // anilha 20 kg
    val Yellow = Color(0xFFF5C518)  // anilha 15 kg / faixa de sinalização
    val Green = Color(0xFF2BA55D)   // anilha 10 kg
    val White = Color(0xFFE9ECEF)   // anilha 5 kg
    val Orange = Color(0xFFF2782F)
    val Violet = Color(0xFF8B5CF6)

    val Rubber = Color(0xFF16181B)  // piso
    val Steel = Color(0xFF202328)   // estrutura dos aparelhos
    val SteelHigh = Color(0xFF2A2E34)
    val Chalk = Color(0xFFF1F3F5)   // texto
    val Dust = Color(0xFF9AA1AA)    // texto secundário

    /** Ordem das anilhas para as séries (da mais pesada para a mais leve). */
    val seriesOrder = listOf(Red, Blue, Yellow, Green, White, Orange, Violet)
}

/** Cada grupo muscular tem a cor de uma anilha. */
fun groupColor(group: String): Color = when (group) {
    "Peito" -> Plate.Red
    "Costas" -> Plate.Blue
    "Ombros" -> Plate.Yellow
    "Bíceps" -> Plate.Green
    "Tríceps" -> Color(0xFF5FD08E)
    "Pernas" -> Plate.Orange
    "Posterior de coxa" -> Color(0xFFF59E5B)
    "Glúteos" -> Color(0xFFEC5F8C)
    "Panturrilha" -> Color(0xFFFFB86B)
    "Abdômen" -> Plate.White
    "Cardio" -> Plate.Violet
    else -> Plate.Dust
}

/** Faixa de sinalização (amarelo e grafite) — usada com moderação. */
val HazardBrush: Brush = Brush.linearGradient(listOf(Plate.Yellow, Color(0xFFFFD84D)))

// Mantido para telas que ainda usam o nome antigo
object Brand {
    val YouTube = Color(0xFFFF0033)
    val Gradient: Brush = HazardBrush
}

val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold),
)

val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
    Font(R.font.barlow_condensed_extrabold, FontWeight.ExtraBold),
    Font(R.font.barlow_condensed_black, FontWeight.Black),
)

private val DarkColors = darkColorScheme(
    primary = Plate.Yellow,
    onPrimary = Color(0xFF14130F),
    primaryContainer = Color(0xFF3A3212),
    onPrimaryContainer = Color(0xFFFFE58A),
    secondary = Plate.Blue,
    onSecondary = Color.White,
    tertiary = Plate.Green,
    onTertiary = Color.White,
    background = Plate.Rubber,
    onBackground = Plate.Chalk,
    surface = Plate.Rubber,
    onSurface = Plate.Chalk,
    surfaceVariant = Plate.SteelHigh,
    onSurfaceVariant = Plate.Dust,
    surfaceContainerLowest = Color(0xFF111316),
    surfaceContainerLow = Color(0xFF1A1C20),
    surfaceContainer = Color(0xFF1D2024),
    surfaceContainerHigh = Color(0xFF24272C),
    surfaceContainerHighest = Color(0xFF353A41),
    outline = Color(0xFF4A5059),
    outlineVariant = Color(0xFF26292E),
    error = Plate.Red,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF8A6A00),          // amarelo escurecido para ler bem no claro
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE9A6),
    onPrimaryContainer = Color(0xFF2B2100),
    secondary = Color(0xFF2557C7),
    onSecondary = Color.White,
    tertiary = Color(0xFF1E8A4C),
    onTertiary = Color.White,
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF16181B),
    surface = Color(0xFFF7F8FA),
    onSurface = Color(0xFF16181B),
    surfaceVariant = Color(0xFFE9ECF0),
    onSurfaceVariant = Color(0xFF5E6670),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF1F3F6),
    surfaceContainer = Color(0xFFEDEFF2),
    surfaceContainerHigh = Color(0xFFE6E9ED),
    surfaceContainerHighest = Color(0xFFDDE1E6),
    outline = Color(0xFFA3AAB3),
    outlineVariant = Color(0xFFE1E4E8),
    error = Color(0xFFC62828),
)

// Escala tipográfica: condensada e pesada para títulos e números (como placa/anilha),
// Barlow normal para texto corrido.
private val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Black, fontSize = 64.sp, lineHeight = 60.sp, letterSpacing = (-0.5).sp),
    displayMedium = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Black, fontSize = 48.sp, lineHeight = 46.sp),
    displaySmall = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 40.sp, lineHeight = 40.sp),
    headlineLarge = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 25.sp, lineHeight = 31.sp, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 15.sp),
)

// Raios por hierarquia: pequenos nos controles, maiores só nas fotos.
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

@Composable
fun GuiaTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, typography = AppTypography, shapes = AppShapes, content = content)
}

/** 0 = sistema, 1 = pelo horário, 2 = claro, 3 = escuro. */
object ThemeMode {
    const val SYSTEM = 0
    const val BY_TIME = 1
    const val LIGHT = 2
    const val DARK = 3
    val labels = listOf("Sistema", "Pelo horário", "Claro", "Escuro")
}
