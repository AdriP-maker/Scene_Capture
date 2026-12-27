package io.scenecapture.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
 * Cápsula táctil grabada para parámetros ópticos del visor (`18 mm`, `f/4.5`, `3.00 m`).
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
        targetValue = when {
            selected -> OpticalPalette.AmberContainer
            else -> OpticalPalette.MachinedElevated
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "capsuleBg",
    )
    val border by animateColorAsState(
        targetValue = when {
            selected -> OpticalPalette.OpticalAmber
            else -> OpticalPalette.HairlineBorder
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "capsuleBorder",
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        color = bg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, border),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) OpticalPalette.OnAmberContainer else OpticalPalette.MutedSilver,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = ltrIsolate(valueText),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = when {
                    !enabled -> OpticalPalette.MutedSilver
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
 * Regla/dial óptico táctil horizontal inspirado en Halide Mark II / AgBr (`21ar/open-ui`):
 * - Manipulación directa 1:1 respetando el punto de agarre (sin saltos bruscos).
 * - Botones finos `-` / `+` en los extremos para pasos precisos con un toque.
 * - `edgeSafeSlider()` para nunca disparar el gesto Back del sistema desde los bordes.
 * - Semántica completa `progressBarRangeInfo` + `setProgress` para TalkBack y pruebas UI.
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
        verticalArrangement = Arrangement.spacedBy(4.dp),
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
                color = OpticalPalette.CarbonBlack,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, OpticalPalette.HairlineBorder),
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

                    // Ticks grabados tipo barril de lente
                    val tickCount = 28
                    for (i in 0..tickCount) {
                        val tf = i / tickCount.toFloat()
                        val tx = pad + usableW * tf
                        val isMajor = i % 7 == 0
                        val distToCursor = abs(tf - fraction)
                        val tickColor = when {
                            distToCursor < 0.04f -> OpticalPalette.OpticalAmber
                            tf <= fraction -> Color(0xCCF2F4F8)
                            isMajor -> OpticalPalette.MutedSilver
                            else -> OpticalPalette.DimEngraving
                        }
                        val tickHalfH = if (isMajor) h * 0.28f else h * 0.16f
                        drawLine(
                            color = tickColor,
                            start = Offset(tx, h * 0.5f - tickHalfH),
                            end = Offset(tx, h * 0.5f + tickHalfH),
                            strokeWidth = if (isMajor) 2.2f else 1.4f,
                        )
                    }

                    // Línea base sutil de progreso
                    drawLine(
                        color = OpticalPalette.AmberContainer,
                        start = Offset(pad, h - 6f),
                        end = Offset(pad + usableW, h - 6f),
                        strokeWidth = 3f,
                    )
                    drawLine(
                        color = OpticalPalette.OpticalAmber,
                        start = Offset(pad, h - 6f),
                        end = Offset(activeX, h - 6f),
                        strokeWidth = 3f,
                    )

                    // Aguja indicadora ámbar de enfoque/focal
                    drawLine(
                        color = OpticalPalette.OpticalAmber,
                        start = Offset(activeX, 5f),
                        end = Offset(activeX, h - 5f),
                        strokeWidth = 4.5f,
                    )
                    drawCircle(
                        color = OpticalPalette.AmberBright,
                        radius = 4.5f,
                        center = Offset(activeX, 7f),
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
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, OpticalPalette.HairlineBorder),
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
 * Selector segmentado uniforme sin tintes morados, con borde fino y resalte ámbar/grafito.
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
        color = OpticalPalette.CarbonBlack,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, OpticalPalette.HairlineBorder),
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
                    label = "segBg",
                )
                Surface(
                    onClick = { onSelect(idx) },
                    color = bg,
                    shape = RoundedCornerShape(9.dp),
                    border = if (active) BorderStroke(1.dp, OpticalPalette.OpticalAmber) else null,
                    modifier = Modifier
                        .weight(1f)
                        .let { base ->
                            val t = tags?.getOrNull(idx)
                            if (t != null) base.testTag(t) else base
                        },
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) OpticalPalette.OpticalAmber else OpticalPalette.MutedSilver,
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
