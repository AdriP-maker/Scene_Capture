package io.scenecapture.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.scenecapture.app.ui.edgeSafeSlider
import io.scenecapture.app.ui.ltrIsolate
import io.scenecapture.app.ui.theme.OpticalPalette
import kotlin.math.abs

/**
 * Colores de Switch estilo Apple Dark Mode: verde iOS `#30D158` activo, gris `#39393D` inactivo,
 * pulgar blanco limpio sin borde.
 */
@Composable
fun appleSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = OpticalPalette.LevelGreen,
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = Color.White,
    uncheckedTrackColor = Color(0xFF39393D),
    uncheckedBorderColor = Color.Transparent,
)

/**
 * Colores de Slider neutros de alta precisión sin puntos naranjas gruesos en la barra.
 */
@Composable
fun appleSliderColors(): SliderColors = SliderDefaults.colors(
    thumbColor = Color.White,
    activeTrackColor = OpticalPalette.BoneWhite,
    inactiveTrackColor = OpticalPalette.MachinedHigh,
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
)

/**
 * Chip píldora sin borde (`CircleShape`) para selectores y herramientas del visor.
 */
@Composable
fun ApplePillChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = CircleShape,
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = Color.Transparent,
            selectedBorderColor = Color.Transparent,
        ),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = OpticalPalette.MachinedElevated,
            labelColor = OpticalPalette.MutedSilver,
            selectedContainerColor = OpticalPalette.MachinedHigh,
            selectedLabelColor = OpticalPalette.OpticalAmber,
        ),
        modifier = modifier,
        label = {
            Text(
                text = label,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

/**
 * Botón secundario tonal sin borde en forma de píldora (reemplaza `OutlinedButton`).
 */
@Composable
fun AppleSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = OpticalPalette.MachinedElevated,
            contentColor = OpticalPalette.BoneWhite,
        ),
        elevation = null,
        modifier = modifier,
    ) {
        Text(
            text = text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Separador fino (`0.5.dp`) estilo lista agrupada de iOS, usado únicamente entre filas internas. */
@Composable
fun InsetDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.5.dp,
        color = OpticalPalette.HairlineBorder,
    )
}

/**
 * Cápsula táctil sin borde para parámetros ópticos del visor (`18 mm`, `f/4.5`, `3.00 m`).
 */
@Composable
fun LensParameterCapsule(
    title: String,
    valueText: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) OpticalPalette.MachinedHigh else OpticalPalette.MachinedElevated,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "capsuleBg",
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        color = bg,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) OpticalPalette.BoneWhite else OpticalPalette.MutedSilver,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = ltrIsolate(valueText),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = when {
                    !enabled -> OpticalPalette.DimEngraving
                    selected -> OpticalPalette.OpticalAmber
                    else -> OpticalPalette.BoneWhite
                },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Regla/dial óptico táctil horizontal sin bordes:
 * - Ticks grabados flotando sobre negro suave `#111113` con aguja `#FFD60A`.
 * - Botones circulares `-` / `+` tonales sin contorno.
 * - `edgeSafeSlider()` y semántica completa para TalkBack y pruebas UI.
 */
@Composable
fun TactileLensDial(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    fineStep: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    dialTag: String? = null,
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
    val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val fraction = ((clamped - valueRange.start) / span).coerceIn(0f, 1f)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val currentVal by rememberUpdatedState(clamped)
    val currentOnChange by rememberUpdatedState(onValueChange)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = OpticalPalette.MutedSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text(
                text = ltrIsolate(valueText),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = OpticalPalette.OpticalAmber,
                maxLines = 1,
                softWrap = false,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .edgeSafeSlider(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StepBumpButton(
                symbol = "−",
                onClick = {
                    currentOnChange((currentVal - fineStep).coerceIn(valueRange.start, valueRange.endInclusive))
                },
            )

            Surface(
                color = Color(0xFF111113),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .let { base -> if (dialTag != null) base.testTag(dialTag) else base }
                    .semantics(mergeDescendants = false) {
                        progressBarRangeInfo = ProgressBarRangeInfo(clamped, valueRange)
                        setProgress { target ->
                            val next = target.coerceIn(valueRange.start, valueRange.endInclusive)
                            currentOnChange(next)
                            true
                        }
                    }
                    .pointerInput(valueRange.start, valueRange.endInclusive, isRtl) {
                        var dragValue = currentVal
                        detectHorizontalDragGestures(
                            onDragStart = { dragValue = currentVal },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val trackW = size.width.toFloat().coerceAtLeast(1f)
                                val signedDelta = if (isRtl) -dragAmount else dragAmount
                                dragValue = (dragValue + (signedDelta / trackW) * span)
                                    .coerceIn(valueRange.start, valueRange.endInclusive)
                                currentOnChange(dragValue)
                            },
                        )
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val pad = 16.dp.toPx()
                    val usableW = (w - pad * 2f).coerceAtLeast(1f)
                    val activeX = pad + usableW * fraction

                    val tickCount = 28
                    for (i in 0..tickCount) {
                        val tf = i / tickCount.toFloat()
                        val tx = pad + usableW * tf
                        val isMajor = i % 7 == 0
                        val distToCursor = abs(tf - fraction)
                        val tickColor = when {
                            distToCursor < 0.04f -> OpticalPalette.OpticalAmber
                            tf <= fraction -> Color(0xCCF5F5F7)
                            isMajor -> OpticalPalette.MutedSilver
                            else -> OpticalPalette.DimEngraving
                        }
                        val tickHalfH = if (isMajor) h * 0.26f else h * 0.14f
                        drawLine(
                            color = tickColor,
                            start = Offset(tx, h * 0.5f - tickHalfH),
                            end = Offset(tx, h * 0.5f + tickHalfH),
                            strokeWidth = if (isMajor) 2.2f else 1.4f,
                        )
                    }

                    // Aguja flotante amarilla de cámara (#FFD60A)
                    drawLine(
                        color = OpticalPalette.OpticalAmber,
                        start = Offset(activeX, 6f),
                        end = Offset(activeX, h - 6f),
                        strokeWidth = 4.5f,
                    )
                    drawCircle(
                        color = OpticalPalette.AmberBright,
                        radius = 4.2f,
                        center = Offset(activeX, 8f),
                    )
                }
            }

            StepBumpButton(
                symbol = "+",
                onClick = {
                    currentOnChange((currentVal + fineStep).coerceIn(valueRange.start, valueRange.endInclusive))
                },
            )
        }
    }
}

@Composable
private fun StepBumpButton(
    symbol: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = OpticalPalette.MachinedElevated,
        shape = CircleShape,
        modifier = Modifier.size(38.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = symbol,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = OpticalPalette.BoneWhite,
            )
        }
    }
}

/**
 * Control segmentado estilo iOS (`UISegmentedControl` en modo oscuro):
 * pista `#1C1C1E` redondeada en píldora sin contorno y pulgar activo `#3A3A3C`.
 */
@Composable
fun InstrumentSegmentedRow(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tags: List<String>? = null,
) {
    Surface(
        color = OpticalPalette.AnodizedSurface,
        shape = CircleShape,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            options.forEachIndexed { idx, label ->
                val active = idx == selectedIndex
                val bg by animateColorAsState(
                    targetValue = if (active) OpticalPalette.MachinedHigh else Color.Transparent,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "segBg",
                )
                Surface(
                    onClick = { onSelect(idx) },
                    color = bg,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .let { base ->
                            val t = tags?.getOrNull(idx)
                            if (t != null) base.testTag(t) else base
                        },
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (active) OpticalPalette.BoneWhite else OpticalPalette.MutedSilver,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
