package io.scenecapture.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.scenecapture.app.R
import io.scenecapture.app.ui.components.AppleSecondaryButton
import io.scenecapture.app.ui.theme.OpticalPalette

/**
 * Guía visual de 3 pasos inspirada en Halide Mark II (`21ar/open-ui` ref 2819076396):
 * explica en segundos cómo funciona el asistente de campo y permite saltar en 1 toque.
 */
@Composable
fun WelcomeOnboardingOverlay(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var step by remember { mutableIntStateOf(0) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(OpticalPalette.CarbonBlack.copy(alpha = 0.86f))
            // Consume toques en el scrim para no activar pestañas ni controles detrás de la guía
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {}
            .padding(20.dp)
            .testTag("welcome_onboarding_overlay"),
    ) {
        Surface(
            color = OpticalPalette.AnodizedSurface,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(0.5.dp, OpticalPalette.SpecularRim),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp),
        ) {
            // unslop-anything-ignore unvirtualized-list -- fixed 3-step onboarding card with 3 indicator dots
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(3) { idx ->
                            Surface(
                                color = if (idx == step) OpticalPalette.BoneWhite else OpticalPalette.MachinedHigh,
                                shape = CircleShape,
                                modifier = Modifier.size(width = if (idx == step) 22.dp else 8.dp, height = 8.dp),
                            ) {}
                        }
                    }
                    TextButton(
                        onClick = onFinish,
                        modifier = Modifier.testTag("onboard_skip_btn"),
                    ) {
                        Text(
                            stringResource(R.string.onboard_skip),
                            color = OpticalPalette.MutedSilver,
                            maxLines = 1,
                        )
                    }
                }

                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val forward = targetState >= initialState
                        val enterOffset: (Int) -> Int = { full -> if (forward) full / 4 else -full / 4 }
                        val exitOffset: (Int) -> Int = { full -> if (forward) -full / 4 else full / 4 }
                        (slideInHorizontally(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                            initialOffsetX = enterOffset,
                        ) + fadeIn()).togetherWith(
                            slideOutHorizontally(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                                targetOffsetX = exitOffset,
                            ) + fadeOut()
                        )
                    },
                    label = "onboardStep",
                ) { activeStep ->
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        OnboardingDiagramCanvas(
                            step = activeStep,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp),
                        )

                        val titleRes = when (activeStep) {
                            0 -> R.string.onboard_step1_title
                            1 -> R.string.onboard_step2_title
                            else -> R.string.onboard_step3_title
                        }
                        val bodyRes = when (activeStep) {
                            0 -> R.string.onboard_step1_body
                            1 -> R.string.onboard_step2_body
                            else -> R.string.onboard_step3_body
                        }

                        Text(
                            text = stringResource(titleRes),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = OpticalPalette.BoneWhite,
                        )
                        Text(
                            text = stringResource(bodyRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = OpticalPalette.MutedSilver,
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (step > 0) {
                        AppleSecondaryButton(
                            text = stringResource(R.string.onboard_back),
                            onClick = { step -= 1 },
                            modifier = Modifier.weight(1f).testTag("onboard_back_btn"),
                        )
                    }
                    Button(
                        onClick = {
                            if (step < 2) {
                                step += 1
                            } else {
                                onFinish()
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1.4f).testTag("onboard_next_btn"),
                    ) {
                        Text(
                            text = stringResource(if (step < 2) R.string.onboard_next else R.string.onboard_start),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingDiagramCanvas(
    step: Int,
    modifier: Modifier = Modifier,
) {
    val bodyFill = OpticalPalette.MachinedHigh
    val hairlineColor = OpticalPalette.HairlineBorder
    val amberColor = OpticalPalette.OpticalAmber
    val amberContainerColor = OpticalPalette.AmberContainer.copy(alpha = 0.55f)
    val cyanColor = OpticalPalette.PrecisionCyan
    val greenColor = OpticalPalette.LevelGreen
    val mutedColor = OpticalPalette.MutedSilver
    Surface(
        color = if (OpticalPalette.IsDark) Color(0xFF111113) else OpticalPalette.LensChipBg,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            val w = size.width
            val h = size.height
            when (step) {
                0 -> {
                    // Diagrama geométrico: cuerpo APS-C / Full-Frame + anillos de montura
                    val bodyW = w * 0.48f
                    val bodyH = h * 0.66f
                    val bx = (w - bodyW) / 2f
                    val by = (h - bodyH) / 2f
                    drawRoundRect(
                        color = bodyFill,
                        topLeft = Offset(bx, by),
                        size = Size(bodyW, bodyH),
                        cornerRadius = CornerRadius(14f, 14f),
                    )
                    drawRoundRect(
                        color = hairlineColor,
                        topLeft = Offset(bx, by),
                        size = Size(bodyW, bodyH),
                        cornerRadius = CornerRadius(14f, 14f),
                        style = Stroke(width = 2.5f),
                    )
                    val cx = w / 2f
                    val cy = h / 2f
                    drawCircle(
                        color = amberColor,
                        radius = minOf(bodyW, bodyH) * 0.34f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 3f),
                    )
                    drawRect(
                        color = cyanColor,
                        topLeft = Offset(cx - bodyW * 0.14f, cy - bodyH * 0.14f),
                        size = Size(bodyW * 0.28f, bodyH * 0.28f),
                        style = Stroke(width = 2f),
                    )
                }

                1 -> {
                    // Diagrama geométrico: campo amplio del teléfono vs marco ámbar exacto de la cámara
                    drawRoundRect(
                        color = hairlineColor,
                        topLeft = Offset(w * 0.08f, h * 0.08f),
                        size = Size(w * 0.84f, h * 0.84f),
                        cornerRadius = CornerRadius(12f, 12f),
                        style = Stroke(
                            width = 2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                        ),
                    )
                    val fw = w * 0.54f
                    val fh = h * 0.56f
                    val fl = (w - fw) / 2f
                    val ft = (h - fh) / 2f
                    drawRect(
                        color = amberContainerColor,
                        topLeft = Offset(fl, ft),
                        size = Size(fw, fh),
                    )
                    drawRect(
                        color = amberColor,
                        topLeft = Offset(fl, ft),
                        size = Size(fw, fh),
                        style = Stroke(width = 3.5f),
                    )
                    // Tercios internos
                    drawLine(amberColor.copy(alpha = 0.45f), Offset(fl + fw / 3f, ft), Offset(fl + fw / 3f, ft + fh), 1.5f)
                    drawLine(amberColor.copy(alpha = 0.45f), Offset(fl + fw * 2f / 3f, ft), Offset(fl + fw * 2f / 3f, ft + fh), 1.5f)
                }

                else -> {
                    // Diagrama geométrico: escala táctil grabada + barra de zona nítida
                    val midY = h * 0.62f
                    val leftX = w * 0.10f
                    val rightX = w * 0.90f
                    val span = rightX - leftX
                    drawLine(
                        color = hairlineColor,
                        start = Offset(leftX, h * 0.28f),
                        end = Offset(rightX, h * 0.28f),
                        strokeWidth = 6f,
                    )
                    drawLine(
                        color = greenColor,
                        start = Offset(leftX + span * 0.22f, h * 0.28f),
                        end = Offset(leftX + span * 0.68f, h * 0.28f),
                        strokeWidth = 8f,
                    )
                    for (i in 0..16) {
                        val tx = leftX + span * (i / 16f)
                        val major = i % 4 == 0
                        val th = if (major) 18f else 10f
                        drawLine(
                            color = if (i == 7) amberColor else mutedColor,
                            start = Offset(tx, midY - th),
                            end = Offset(tx, midY + th),
                            strokeWidth = if (i == 7) 4f else 2f,
                        )
                    }
                }
            }
        }
    }
}
