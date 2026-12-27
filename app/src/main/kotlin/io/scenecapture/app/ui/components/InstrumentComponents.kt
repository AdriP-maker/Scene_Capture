package io.scenecapture.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.scenecapture.app.R
import io.scenecapture.app.ui.edgeSafeSlider
import io.scenecapture.app.ui.ltrIsolate
import io.scenecapture.app.ui.theme.OpticalPalette
import kotlin.math.abs
import kotlin.math.roundToInt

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
    uncheckedTrackColor = OpticalPalette.SwitchOffTrack,
    uncheckedBorderColor = Color.Transparent,
)

/**
 * Colores de Slider neutros de alta precisión sin puntos naranjas gruesos en la barra.
 */
@Composable
fun appleSliderColors(): SliderColors = SliderDefaults.colors(
    thumbColor = Color.White,
    activeTrackColor = OpticalPalette.BoneWhite,
    inactiveTrackColor = OpticalPalette.SwitchOffTrack,
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
)

/**
 * Chip píldora sin borde grueso (`CircleShape`) para selectores y herramientas del visor.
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
            borderColor = OpticalPalette.CardRim,
            selectedBorderColor = Color.Transparent,
        ),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = OpticalPalette.LensChipBg,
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
 * Botón secundario tonal estilo píldora con borde especular sutil.
 */
@Composable
fun AppleSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
        colors = ButtonDefaults.buttonColors(
            containerColor = OpticalPalette.MachinedElevated,
            contentColor = OpticalPalette.BoneWhite,
            disabledContainerColor = OpticalPalette.AnodizedSurface,
            disabledContentColor = OpticalPalette.DimEngraving,
        ),
        elevation = null,
        modifier = modifier,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.padding(end = 6.dp).size(15.dp),
            )
        }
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
 * Campo de formulario estilo Apple (`#2C2C2E`, sin contorno Material 3, error inline en `#FF453A`).
 */
@Composable
fun AppleFormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    fieldTag: String? = null,
    errorText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    singleLine: Boolean = true,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = singleLine,
            isError = errorText != null,
            keyboardOptions = keyboardOptions,
            shape = RoundedCornerShape(14.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = OpticalPalette.MachinedElevated,
                unfocusedContainerColor = OpticalPalette.MachinedElevated,
                errorContainerColor = OpticalPalette.AlertRedContainer,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                errorIndicatorColor = Color.Transparent,
                focusedTextColor = OpticalPalette.BoneWhite,
                unfocusedTextColor = OpticalPalette.BoneWhite,
                errorTextColor = OpticalPalette.BoneWhite,
                focusedLabelColor = OpticalPalette.OpticalAmber,
                unfocusedLabelColor = OpticalPalette.MutedSilver,
                errorLabelColor = OpticalPalette.AlertRed,
                cursorColor = OpticalPalette.OpticalAmber,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .let { base -> if (fieldTag != null) base.testTag(fieldTag) else base },
        )
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.labelSmall,
                color = OpticalPalette.AlertRed,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

/**
 * Diálogo de confirmación para acciones destructivas (evita borrados permanentes en 1 toque).
 */
@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OpticalPalette.AnodizedSurface,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = OpticalPalette.BoneWhite,
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = OpticalPalette.MutedSilver,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = OpticalPalette.AlertRed,
                    contentColor = Color.White,
                ),
                modifier = Modifier.testTag("confirm_delete_btn"),
            ) {
                Text(
                    stringResource(R.string.action_confirm_delete),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            AppleSecondaryButton(
                text = stringResource(R.string.action_cancel),
                onClick = onDismiss,
            )
        },
    )
}

/**
 * Cápsula táctil estilo Stitch (`stitch_v060_visor.png`) para parámetros ópticos:
 * - Activa: relleno amarillo cámara `#FFD60A` con tinta oscura `#111113`.
 * - Inactiva: `#1F1F23` con borde especular de `0.5.dp`.
 * - Siempre en 2 líneas limpias (`title` arriba, `valueText` abajo sin corte de unidad).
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
            !enabled -> Color(0xFF18181A)
            selected -> OpticalPalette.OpticalAmber
            else -> Color(0xFF1F1F23)
        },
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
        border = if (selected) null else BorderStroke(0.5.dp, OpticalPalette.CardRim),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = when {
                    !enabled -> OpticalPalette.DimEngraving
                    selected -> OpticalPalette.InkOnIvory.copy(alpha = 0.78f)
                    else -> OpticalPalette.MutedSilver
                },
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
                    selected -> OpticalPalette.InkOnIvory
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
 * Regla/dial óptico táctil horizontal sin caja gruesa (fiel a `stitch_v060_visor.png`):
 * - Ticks finos flotando directamente sobre la consola de vidrio con aguja `#FFD60A`.
 * - Botones circulares `−` / `+` de vidrio sutil con borde especular `0.5.dp`.
 * - Protección contra rangos invertidos o no finitos (`safeStart <= safeEnd`).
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
    val rawStart = if (valueRange.start.isFinite()) valueRange.start else 0f
    val rawEnd = if (valueRange.endInclusive.isFinite()) valueRange.endInclusive else rawStart + 1f
    val safeStart = minOf(rawStart, rawEnd)
    val safeEnd = maxOf(rawStart, rawEnd)
    val safeRange = safeStart..safeEnd
    val span = (safeEnd - safeStart).coerceAtLeast(0.001f)
    val safeValue = if (value.isFinite()) value else safeStart
    val clamped = safeValue.coerceIn(safeStart, safeEnd)
    val fraction = ((clamped - safeStart) / span).coerceIn(0f, 1f)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val currentVal by rememberUpdatedState(clamped)
    val currentOnChange by rememberUpdatedState(onValueChange)

    val isDark = OpticalPalette.IsDark
    val boneColor = OpticalPalette.BoneWhite
    val mutedColor = OpticalPalette.MutedSilver
    val amberColor = OpticalPalette.OpticalAmber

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
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text(
                text = ltrIsolate(valueText),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = amberColor,
                maxLines = 1,
                softWrap = false,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .edgeSafeSlider(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StepBumpButton(
                symbol = "−",
                onClick = {
                    currentOnChange((currentVal - fineStep).coerceIn(safeStart, safeEnd))
                },
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .let { base -> if (dialTag != null) base.testTag(dialTag) else base }
                    .semantics(mergeDescendants = false) {
                        progressBarRangeInfo = ProgressBarRangeInfo(clamped, safeRange)
                        setProgress { target ->
                            val next = if (target.isFinite()) target.coerceIn(safeStart, safeEnd) else clamped
                            currentOnChange(next)
                            true
                        }
                    }
                    .pointerInput(safeStart, safeEnd, isRtl) {
                        var dragValue = currentVal
                        detectHorizontalDragGestures(
                            onDragStart = { dragValue = currentVal },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val trackW = size.width.toFloat().coerceAtLeast(1f)
                                val signedDelta = if (isRtl) -dragAmount else dragAmount
                                dragValue = (dragValue + (signedDelta / trackW) * span)
                                    .coerceIn(safeStart, safeEnd)
                                currentOnChange(dragValue)
                            },
                        )
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val pad = 10.dp.toPx()
                    val usableW = (w - pad * 2f).coerceAtLeast(1f)
                    val activeX = pad + usableW * fraction

                    val tickCount = 24
                    for (i in 0..tickCount) {
                        val tf = i / tickCount.toFloat()
                        val tx = pad + usableW * tf
                        val isMajor = i % 6 == 0
                        val distToCursor = abs(tf - fraction)
                        val tickColor = when {
                            distToCursor < 0.04f -> amberColor
                            tf <= fraction -> boneColor.copy(alpha = if (isDark) 0.6f else 0.7f)
                            isMajor -> mutedColor
                            else -> mutedColor.copy(alpha = 0.45f)
                        }
                        val tickHalfH = if (isMajor) h * 0.25f else h * 0.13f
                        drawLine(
                            color = tickColor,
                            start = Offset(tx, h * 0.5f - tickHalfH),
                            end = Offset(tx, h * 0.5f + tickHalfH),
                            strokeWidth = if (isMajor) 2.0f else 1.3f,
                        )
                    }

                    // Aguja flotante amarilla de cámara (#FFD60A)
                    drawLine(
                        color = amberColor,
                        start = Offset(activeX, h * 0.12f),
                        end = Offset(activeX, h * 0.88f),
                        strokeWidth = 4.2f,
                    )
                }
            }

            StepBumpButton(
                symbol = "+",
                onClick = {
                    currentOnChange((currentVal + fineStep).coerceIn(safeStart, safeEnd))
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
        color = OpticalPalette.MachinedElevated.copy(alpha = 0.85f),
        shape = CircleShape,
        border = BorderStroke(0.5.dp, OpticalPalette.SpecularRim),
        modifier = Modifier.size(36.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = symbol,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = OpticalPalette.BoneWhite,
            )
        }
    }
}

/**
 * Escala analógica calibrada EV (`-2 · -1 · 0 · +1 · +2`) bajo la lectura Sekonic (`stitch_v060_meter.png`).
 */
@Composable
fun AnalogEvScaleBar(
    evOffset: Double,
    modifier: Modifier = Modifier,
) {
    val safeEv = if (evOffset.isFinite()) evOffset.coerceIn(-2.0, 2.0) else 0.0
    val activeFraction = ((safeEv + 2.0) / 4.0).toFloat().coerceIn(0f, 1f)

    val zeroColor = OpticalPalette.BoneWhite.copy(alpha = 0.45f)
    val majorColor = OpticalPalette.MutedSilver
    val minorColor = OpticalPalette.MutedSilver.copy(alpha = 0.40f)
    val needleColor = OpticalPalette.OpticalAmber

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(22.dp).padding(horizontal = 4.dp)) {
            val w = size.width
            val h = size.height
            val tickCount = 24
            for (i in 0..tickCount) {
                val f = i / tickCount.toFloat()
                val tx = f * w
                val isMajor = i % 6 == 0
                val isZero = i == tickCount / 2
                drawLine(
                    color = when {
                        isZero -> zeroColor
                        isMajor -> majorColor
                        else -> minorColor
                    },
                    start = Offset(tx, if (isMajor) 2f else h * 0.28f),
                    end = Offset(tx, h - 2f),
                    strokeWidth = if (isMajor) 1.8f else 1.1f,
                )
            }
            // Aguja amarilla de compensación EV actual
            val activeX = activeFraction * w
            drawLine(
                color = needleColor,
                start = Offset(activeX, 0f),
                end = Offset(activeX, h),
                strokeWidth = 4.0f,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("-2", "-1", "0", "+1", "+2").forEach { lbl ->
                val isZero = lbl == "0"
                Text(
                    text = lbl,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = if (isZero) OpticalPalette.OpticalAmber else OpticalPalette.DimEngraving,
                    fontWeight = if (isZero) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

/**
 * Dial hairline de compensación EV (`-3.0 .. +3.0`, paso `0.5 EV`) estilo `stitch_v060_meter.png`.
 * Reemplaza el `Slider` grueso de Material 3 manteniendo `ProgressBarRangeInfo` y `setProgress`.
 */
@Composable
fun HairlineEvCompensationDial(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeStart = -3f
    val safeEnd = 3f
    val safeVal = if (value.isFinite()) value.coerceIn(safeStart, safeEnd) else 0f
    val fraction = ((safeVal - safeStart) / (safeEnd - safeStart)).coerceIn(0f, 1f)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentOnChange by rememberUpdatedState(onValueChange)

    fun snapEv(raw: Float): Float = ((raw * 2f).roundToInt() / 2f).coerceIn(safeStart, safeEnd)

    val majorTick = OpticalPalette.MutedSilver
    val minorTick = OpticalPalette.MutedSilver.copy(alpha = 0.45f)
    val needleColor = OpticalPalette.BoneWhite

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .edgeSafeSlider()
            .semantics(mergeDescendants = false) {
                progressBarRangeInfo = ProgressBarRangeInfo(safeVal, safeStart..safeEnd)
                setProgress { target ->
                    if (target.isFinite()) {
                        currentOnChange(snapEv(target))
                        true
                    } else {
                        false
                    }
                }
            }
            .pointerInput(isRtl) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val norm = (offset.x / w).coerceIn(0f, 1f)
                    val mapped = if (isRtl) 1f - norm else norm
                    currentOnChange(snapEv(safeStart + mapped * (safeEnd - safeStart)))
                }
            }
            .pointerInput(isRtl) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val norm = (change.position.x / w).coerceIn(0f, 1f)
                    val mapped = if (isRtl) 1f - norm else norm
                    currentOnChange(snapEv(safeStart + mapped * (safeEnd - safeStart)))
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val pad = 8.dp.toPx()
            val usableW = (w - pad * 2f).coerceAtLeast(1f)
            val activeX = pad + usableW * fraction

            val ticks = 18
            for (i in 0..ticks) {
                val tf = i / ticks.toFloat()
                val tx = pad + usableW * tf
                val isMajor = i % 3 == 0
                val halfH = if (isMajor) h * 0.28f else h * 0.14f
                drawLine(
                    color = if (isMajor) majorTick else minorTick,
                    start = Offset(tx, h * 0.5f - halfH),
                    end = Offset(tx, h * 0.5f + halfH),
                    strokeWidth = if (isMajor) 2.0f else 1.2f,
                )
            }

            // Aguja de alta precisión adaptativa (blanca en oscuro, grafito en claro)
            drawLine(
                color = needleColor,
                start = Offset(activeX, h * 0.08f),
                end = Offset(activeX, h * 0.92f),
                strokeWidth = 4.2f,
            )
        }
    }
}

/**
 * Control segmentado estilo iOS (`UISegmentedControl` en modo oscuro):
 * - Modo por defecto: pulgar gris `#3A3A3C` y texto blanco.
 * - `accentThumb = true`: pulgar amarillo `#FFD60A` y texto oscuro (`P / Av / Tv`).
 */
@Composable
fun InstrumentSegmentedRow(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tags: List<String>? = null,
    accentThumb: Boolean = false,
) {
    val isDark = OpticalPalette.IsDark
    val trackColor = if (isDark) OpticalPalette.AnodizedSurface else OpticalPalette.MachinedElevated
    val activeAccent = if (isDark) OpticalPalette.OpticalAmber else Color(0xFFFFD60A)
    Surface(
        color = trackColor,
        shape = CircleShape,
        border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            options.forEachIndexed { idx, label ->
                val active = idx == selectedIndex
                val bg by animateColorAsState(
                    targetValue = when {
                        active && accentThumb -> activeAccent
                        active -> OpticalPalette.MachinedHigh
                        else -> Color.Transparent
                    },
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
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                active && accentThumb -> Color(0xFF111113)
                                active -> OpticalPalette.BoneWhite
                                else -> OpticalPalette.MutedSilver
                            },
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

data class BottomNavDestination(
    val icon: ImageVector,
    val label: String,
)

/**
 * Barra inferior ultradelgada de vidrio oscuro (`58.dp` + `navigationBarsPadding()`) fiel a Stitch:
 * sin óvalo Material 3, borde superior especular `0.5.dp`, acento `#FFD60A` en la pestaña activa.
 */
@Composable
fun SceneCaptureBottomBar(
    items: List<BottomNavDestination>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(OpticalPalette.BottomBarGlass)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = OpticalPalette.CardRim)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { idx, item ->
                val isSelected = idx == selectedIndex
                val tint = if (isSelected) OpticalPalette.OpticalAmber else OpticalPalette.DimEngraving
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .semantics {
                            selected = isSelected
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(idx) },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(21.dp),
                    )
                    Text(
                        text = item.label,
                        color = tint,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
        }
    }
}
