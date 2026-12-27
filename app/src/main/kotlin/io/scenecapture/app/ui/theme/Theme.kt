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
 * Paleta Apple Dark Mode (iOS HIG) con acento de cámara y botones píldora blanco marfil:
 * - Negro OLED `#000000` como lienzo real (`systemBackground`)
 * - Superficies neutras `#1C1C1E` / `#2C2C2E` / `#3A3A3C` sin bordes ni fondos café
 * - Botón primario píldora marfil cálido (`#F5F3EE` + texto oscuro)
 * - Amarillo cámara (`#FFD60A`) reservado estrictamente al encuadre, aguja del dial y valor activo
 */
object OpticalPalette {
    val CarbonBlack = Color(0xFF000000)
    val AnodizedSurface = Color(0xFF1C1C1E)
    val MachinedElevated = Color(0xFF2C2C2E)
    val MachinedHigh = Color(0xFF3A3A3C)
    val HairlineBorder = Color(0x8C38383A)
    val SubtleBorder = Color(0x4D38383A)
    val GlassHud = Color(0xEB161618)
    val GlassPill = Color(0xBF1C1C1E)
    val GlassConsole = Color(0xDE141416)
    val BottomBarGlass = Color(0xF00B0B0D)
    val SpecularRim = Color(0x1CFFFFFF)
    val CardRim = Color(0x14FFFFFF)
    val LensChipBg = Color(0xFF242428)
    val ActiveGreenPillBg = Color(0x2E30D158)

    val WarmIvory = Color(0xFFF5F3EE)
    val InkOnIvory = Color(0xFF111113)

    val OpticalAmber = Color(0xFFFFD60A)
    val AmberBright = Color(0xFFFFE047)
    val AmberContainer = Color(0xFF3A3A3C)
    val OnAmberContainer = Color(0xFFF5F5F7)

    val PrecisionCyan = Color(0xFF64D2FF)
    val CyanContainer = Color(0xFF162936)
    val OnCyanContainer = Color(0xFFD0F0FF)

    val BoneWhite = Color(0xFFF5F5F7)
    val MutedSilver = Color(0xFF98989F)
    val DimEngraving = Color(0xFF636366)
    val AlertRed = Color(0xFFFF453A)
    val AlertRedContainer = Color(0xFF3A1514)
    val LevelGreen = Color(0xFF30D158)
}

private val OpticalInstrumentColorScheme = darkColorScheme(
    primary = OpticalPalette.WarmIvory,
    onPrimary = OpticalPalette.InkOnIvory,
    primaryContainer = OpticalPalette.MachinedHigh,
    onPrimaryContainer = OpticalPalette.BoneWhite,
    secondary = OpticalPalette.OpticalAmber,
    onSecondary = Color(0xFF141100),
    secondaryContainer = OpticalPalette.MachinedHigh,
    onSecondaryContainer = OpticalPalette.BoneWhite,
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
    surfaceContainerHighest = Color(0xFF48484A),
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
