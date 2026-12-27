package io.scenecapture.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Tokens cromáticos duales (Apple Dark Mode Pro & Apple Light Mode HIG).
 * El Visor de cámara siempre mantiene `DarkOpticalColors` para preservar la lectura de exposición.
 */
@Immutable
data class OpticalColors(
    val isDark: Boolean,
    val carbonBlack: Color,
    val anodizedSurface: Color,
    val machinedElevated: Color,
    val machinedHigh: Color,
    val hairlineBorder: Color,
    val subtleBorder: Color,
    val glassHud: Color,
    val glassPill: Color,
    val glassConsole: Color,
    val bottomBarGlass: Color,
    val specularRim: Color,
    val cardRim: Color,
    val lensChipBg: Color,
    val activeGreenPillBg: Color,
    val warmIvory: Color,
    val inkOnIvory: Color,
    val opticalAmber: Color,
    val amberBright: Color,
    val amberContainer: Color,
    val onAmberContainer: Color,
    val precisionCyan: Color,
    val cyanContainer: Color,
    val onCyanContainer: Color,
    val boneWhite: Color,
    val mutedSilver: Color,
    val dimEngraving: Color,
    val alertRed: Color,
    val alertRedContainer: Color,
    val levelGreen: Color,
    val switchOffTrack: Color,
)

val DarkOpticalColors = OpticalColors(
    isDark = true,
    carbonBlack = Color(0xFF000000),
    anodizedSurface = Color(0xFF1C1C1E),
    machinedElevated = Color(0xFF2C2C2E),
    machinedHigh = Color(0xFF3A3A3C),
    hairlineBorder = Color(0x8C38383A),
    subtleBorder = Color(0x4D38383A),
    glassHud = Color(0xEB161618),
    glassPill = Color(0xBF1C1C1E),
    glassConsole = Color(0xDE141416),
    bottomBarGlass = Color(0xF00B0B0D),
    specularRim = Color(0x1CFFFFFF),
    cardRim = Color(0x14FFFFFF),
    lensChipBg = Color(0xFF242428),
    activeGreenPillBg = Color(0x2E30D158),
    warmIvory = Color(0xFFF5F3EE),
    inkOnIvory = Color(0xFF111113),
    opticalAmber = Color(0xFFFFD60A),
    amberBright = Color(0xFFFFE047),
    amberContainer = Color(0xFF3A3A3C),
    onAmberContainer = Color(0xFFF5F5F7),
    precisionCyan = Color(0xFF64D2FF),
    cyanContainer = Color(0xFF162936),
    onCyanContainer = Color(0xFFD0F0FF),
    boneWhite = Color(0xFFF5F5F7),
    mutedSilver = Color(0xFF98989F),
    dimEngraving = Color(0xFF636366),
    alertRed = Color(0xFFFF453A),
    alertRedContainer = Color(0xFF3A1514),
    levelGreen = Color(0xFF30D158),
    switchOffTrack = Color(0xFF39393D),
)

val LightOpticalColors = OpticalColors(
    isDark = false,
    carbonBlack = Color(0xFFF2F2F7),
    anodizedSurface = Color(0xFFFFFFFF),
    machinedElevated = Color(0xFFE5E5EA),
    machinedHigh = Color(0xFFFFFFFF),
    hairlineBorder = Color(0x26000000),
    subtleBorder = Color(0x14000000),
    glassHud = Color(0xF0FFFFFF),
    glassPill = Color(0xE8FFFFFF),
    glassConsole = Color(0xEBFFFFFF),
    bottomBarGlass = Color(0xF5F9F9FB),
    specularRim = Color(0x18000000),
    cardRim = Color(0x16000000),
    lensChipBg = Color(0xFFEFEFF4),
    activeGreenPillBg = Color(0x22248A3D),
    warmIvory = Color(0xFF111113),
    inkOnIvory = Color(0xFFFFFFFF),
    opticalAmber = Color(0xFFB8860B),
    amberBright = Color(0xFFD4A017),
    amberContainer = Color(0xFFFFF4CC),
    onAmberContainer = Color(0xFF3D2C00),
    precisionCyan = Color(0xFF007AFF),
    cyanContainer = Color(0xFFDCEEFF),
    onCyanContainer = Color(0xFF003875),
    boneWhite = Color(0xFF111113),
    mutedSilver = Color(0xFF636366),
    dimEngraving = Color(0xFF8E8E93),
    alertRed = Color(0xFFD70015),
    alertRedContainer = Color(0xFFFFE5E7),
    levelGreen = Color(0xFF248A3D),
    switchOffTrack = Color(0xFFD1D1D6),
)

val LocalOpticalColors = staticCompositionLocalOf { DarkOpticalColors }

object OpticalPalette {
    val IsDark: Boolean
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.isDark
    val CarbonBlack: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.carbonBlack
    val AnodizedSurface: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.anodizedSurface
    val MachinedElevated: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.machinedElevated
    val MachinedHigh: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.machinedHigh
    val HairlineBorder: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.hairlineBorder
    val SubtleBorder: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.subtleBorder
    val GlassHud: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.glassHud
    val GlassPill: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.glassPill
    val GlassConsole: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.glassConsole
    val BottomBarGlass: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.bottomBarGlass
    val SpecularRim: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.specularRim
    val CardRim: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.cardRim
    val LensChipBg: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.lensChipBg
    val ActiveGreenPillBg: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.activeGreenPillBg
    val WarmIvory: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.warmIvory
    val InkOnIvory: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.inkOnIvory
    val OpticalAmber: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.opticalAmber
    val AmberBright: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.amberBright
    val AmberContainer: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.amberContainer
    val OnAmberContainer: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.onAmberContainer
    val PrecisionCyan: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.precisionCyan
    val CyanContainer: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.cyanContainer
    val OnCyanContainer: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.onCyanContainer
    val BoneWhite: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.boneWhite
    val MutedSilver: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.mutedSilver
    val DimEngraving: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.dimEngraving
    val AlertRed: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.alertRed
    val AlertRedContainer: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.alertRedContainer
    val LevelGreen: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.levelGreen
    val SwitchOffTrack: Color
        @Composable @ReadOnlyComposable get() = LocalOpticalColors.current.switchOffTrack
}

private val OpticalDarkColorScheme = darkColorScheme(
    primary = DarkOpticalColors.warmIvory,
    onPrimary = DarkOpticalColors.inkOnIvory,
    primaryContainer = DarkOpticalColors.machinedHigh,
    onPrimaryContainer = DarkOpticalColors.boneWhite,
    secondary = DarkOpticalColors.opticalAmber,
    onSecondary = Color(0xFF141100),
    secondaryContainer = DarkOpticalColors.machinedHigh,
    onSecondaryContainer = DarkOpticalColors.boneWhite,
    tertiary = DarkOpticalColors.levelGreen,
    onTertiary = Color(0xFF062011),
    tertiaryContainer = Color(0xFF102E1D),
    onTertiaryContainer = Color(0xFFB7F0CE),
    background = DarkOpticalColors.carbonBlack,
    onBackground = DarkOpticalColors.boneWhite,
    surface = DarkOpticalColors.anodizedSurface,
    onSurface = DarkOpticalColors.boneWhite,
    surfaceVariant = DarkOpticalColors.machinedElevated,
    onSurfaceVariant = DarkOpticalColors.mutedSilver,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = DarkOpticalColors.carbonBlack,
    surfaceContainerLow = DarkOpticalColors.anodizedSurface,
    surfaceContainer = DarkOpticalColors.machinedElevated,
    surfaceContainerHigh = DarkOpticalColors.machinedHigh,
    surfaceContainerHighest = Color(0xFF48484A),
    outline = DarkOpticalColors.hairlineBorder,
    outlineVariant = DarkOpticalColors.subtleBorder,
    error = DarkOpticalColors.alertRed,
    onError = Color(0xFF290808),
    errorContainer = DarkOpticalColors.alertRedContainer,
    onErrorContainer = Color(0xFFFFC4C4),
)

private val OpticalLightColorScheme = lightColorScheme(
    primary = LightOpticalColors.warmIvory,
    onPrimary = LightOpticalColors.inkOnIvory,
    primaryContainer = LightOpticalColors.machinedElevated,
    onPrimaryContainer = LightOpticalColors.boneWhite,
    secondary = LightOpticalColors.opticalAmber,
    onSecondary = Color.White,
    secondaryContainer = LightOpticalColors.amberContainer,
    onSecondaryContainer = LightOpticalColors.onAmberContainer,
    tertiary = LightOpticalColors.levelGreen,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD8F5DF),
    onTertiaryContainer = Color(0xFF0D4019),
    background = LightOpticalColors.carbonBlack,
    onBackground = LightOpticalColors.boneWhite,
    surface = LightOpticalColors.anodizedSurface,
    onSurface = LightOpticalColors.boneWhite,
    surfaceVariant = LightOpticalColors.machinedElevated,
    onSurfaceVariant = LightOpticalColors.mutedSilver,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = LightOpticalColors.anodizedSurface,
    surfaceContainerLow = LightOpticalColors.carbonBlack,
    surfaceContainer = LightOpticalColors.machinedElevated,
    surfaceContainerHigh = Color(0xFFD8D8DF),
    surfaceContainerHighest = Color(0xFFCCCED6),
    outline = LightOpticalColors.hairlineBorder,
    outlineVariant = LightOpticalColors.subtleBorder,
    error = LightOpticalColors.alertRed,
    onError = Color.White,
    errorContainer = LightOpticalColors.alertRedContainer,
    onErrorContainer = Color(0xFF690005),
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
fun SceneCaptureTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val opticalColors = if (darkTheme) DarkOpticalColors else LightOpticalColors
    val colorScheme = if (darkTheme) OpticalDarkColorScheme else OpticalLightColorScheme
    CompositionLocalProvider(LocalOpticalColors provides opticalColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OpticalTypography,
            content = content,
        )
    }
}
