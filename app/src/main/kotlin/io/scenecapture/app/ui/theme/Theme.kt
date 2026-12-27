package io.scenecapture.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Paleta de instrumento óptico de cine (inspirada en Leica / Halide Mark II / Blackmagic):
 * negro carbón mate, grafito anodizado sin tintes morados residuales de Material 3,
 * acento ámbar óptico para escalas activas y cian técnico para referencias secundarias.
 */
object OpticalPalette {
    val CarbonBlack = Color(0xFF0A0C0F)
    val AnodizedSurface = Color(0xFF13161C)
    val MachinedElevated = Color(0xFF1B2028)
    val MachinedHigh = Color(0xFF232934)
    val HairlineBorder = Color(0xFF2C3340)
    val SubtleBorder = Color(0xFF1E242E)
    val GlassHud = Color(0xDB0D1015)
    val GlassPill = Color(0xCC12161D)

    val OpticalAmber = Color(0xFFF5A623)
    val AmberBright = Color(0xFFFFBE4F)
    val AmberContainer = Color(0xFF2D200A)
    val OnAmberContainer = Color(0xFFFFD896)

    val PrecisionCyan = Color(0xFF56B4E9)
    val CyanContainer = Color(0xFF0F2535)
    val OnCyanContainer = Color(0xFFBFE6FF)

    val BoneWhite = Color(0xFFF2F4F8)
    val MutedSilver = Color(0xFF9EA7B6)
    val DimEngraving = Color(0xFF6C7585)
    val AlertRed = Color(0xFFFF6B6B)
    val AlertRedContainer = Color(0xFF3A1416)
    val LevelGreen = Color(0xFF6FCF97)
}

private val OpticalInstrumentColorScheme = darkColorScheme(
    primary = OpticalPalette.OpticalAmber,
    onPrimary = Color(0xFF191104),
    primaryContainer = OpticalPalette.AmberContainer,
    onPrimaryContainer = OpticalPalette.OnAmberContainer,
    secondary = OpticalPalette.PrecisionCyan,
    onSecondary = Color(0xFF071722),
    secondaryContainer = OpticalPalette.AmberContainer,
    onSecondaryContainer = OpticalPalette.OnAmberContainer,
    tertiary = OpticalPalette.LevelGreen,
    onTertiary = Color(0xFF062011),
    tertiaryContainer = Color(0xFF102E1D),
    onTertiaryContainer = Color(0xFFB7F0CE),
    background = OpticalPalette.CarbonBlack,
    onBackground = OpticalPalette.BoneWhite,
    surface = OpticalPalette.AnodizedSurface,
    onSurface = OpticalPalette.BoneWhite,
    surfaceVariant = OpticalPalette.MachinedElevated,
    onSurfaceVariant = OpticalPalette.MutedSilver,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = OpticalPalette.CarbonBlack,
    surfaceContainerLow = OpticalPalette.AnodizedSurface,
    surfaceContainer = OpticalPalette.MachinedElevated,
    surfaceContainerHigh = OpticalPalette.MachinedHigh,
    surfaceContainerHighest = Color(0xFF2A313E),
    outline = OpticalPalette.HairlineBorder,
    outlineVariant = OpticalPalette.SubtleBorder,
    error = OpticalPalette.AlertRed,
    onError = Color(0xFF290808),
    errorContainer = OpticalPalette.AlertRedContainer,
    onErrorContainer = Color(0xFFFFC4C4),
)

private val OpticalTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp,
        fontFeatureSettings = "tnum",
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.15.sp,
        fontFeatureSettings = "tnum",
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum",
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.25.sp,
        fontFeatureSettings = "tnum",
    ),
)

@Composable
fun SceneCaptureTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OpticalInstrumentColorScheme,
        typography = OpticalTypography,
        content = content,
    )
}
