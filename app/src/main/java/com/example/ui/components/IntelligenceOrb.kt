package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.OrbPhase
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.KrishnaSaffron
import com.example.ui.theme.RoyalViolet
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun IntelligenceOrb(
    phase: OrbPhase,
    rmsAmplitude: Float,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    orbSize: Dp = if (expanded) 210.dp else 164.dp
) {
    val transition = rememberInfiniteTransition(label = "orb_transition")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (phase) {
                    OrbPhase.THINKING -> 2600
                    OrbPhase.EXECUTING -> 1900
                    OrbPhase.LISTENING -> 4200
                    else -> 8000
                },
                easing = LinearEasing
            )
        ),
        label = "orb_rotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    val primaryGlow = when (phase) {
        OrbPhase.FOCUS_SHIELD -> KrishnaSaffron
        OrbPhase.LISTENING -> CyanTelemetry
        OrbPhase.THINKING -> RoyalViolet
        else -> ElectricCobalt
    }
    val secondaryGlow = when (phase) {
        OrbPhase.FOCUS_SHIELD -> ElectricCobalt
        OrbPhase.LISTENING -> ElectricCobalt
        else -> RoyalViolet
    }

    val audioBoost = (rmsAmplitude * 0.22f).coerceIn(0f, 0.24f)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(orbSize)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = primaryGlow),
                    onClick = onClick
                )
                .semantics {
                    contentDescription = "Chanakya Intelligence Orb, state ${phase.label}. Tap to talk or stop."
                }
                .testTag("intelligence_orb"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = (size.minDimension / 2f) * 0.72f * (pulse + audioBoost)

                // Outer AMOLED atmospheric halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = 0.42f),
                            secondaryGlow.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = baseRadius * 1.38f
                    ),
                    radius = baseRadius * 1.38f,
                    center = center
                )

                // Deep black-blue core sphere
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryGlow.copy(alpha = 0.55f),
                            primaryGlow.copy(alpha = 0.28f),
                            AmoledBlack
                        ),
                        center = Offset(center.x - baseRadius * 0.18f, center.y - baseRadius * 0.18f),
                        radius = baseRadius
                    ),
                    radius = baseRadius * 0.88f,
                    center = center
                )

                // Rotating orbital plasma arcs
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(primaryGlow, secondaryGlow, CyanTelemetry, primaryGlow),
                        center = center
                    ),
                    startAngle = rotation,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseRadius * 0.96f, center.y - baseRadius * 0.96f),
                    size = Size(baseRadius * 1.92f, baseRadius * 1.92f),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )

                drawArc(
                    color = secondaryGlow.copy(alpha = 0.8f),
                    startAngle = -rotation * 1.3f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseRadius * 0.76f, center.y - baseRadius * 0.76f),
                    size = Size(baseRadius * 1.52f, baseRadius * 1.52f),
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )

                // Orbiting neural node dot
                val rad = Math.toRadians(rotation.toDouble())
                val nodeX = center.x + (cos(rad) * baseRadius * 0.96f).toFloat()
                val nodeY = center.y + (sin(rad) * baseRadius * 0.96f).toFloat()
                drawCircle(
                    color = Color.White,
                    radius = 4.dp.toPx(),
                    center = Offset(nodeX, nodeY)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        VoiceWaveformStrip(
            active = phase == OrbPhase.LISTENING || phase == OrbPhase.SPEAKING,
            amplitude = rmsAmplitude,
            accentColor = primaryGlow
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = phase.label,
            style = MaterialTheme.typography.labelLarge,
            color = primaryGlow
        )
    }
}

@Composable
fun VoiceWaveformStrip(
    active: Boolean,
    amplitude: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "wave")
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "wave_phase"
    )

    Row(
        modifier = modifier.height(22.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.width(120.dp).height(20.dp)) {
            val bars = 13
            val spacing = size.width / bars
            for (i in 0 until bars) {
                val factor = if (active) {
                    val wave = (sin(wavePhase + i * 0.65f) + 1f) / 2f
                    (0.25f + wave * 0.55f + amplitude * 0.45f).coerceIn(0.18f, 1f)
                } else {
                    0.18f
                }
                val barHeight = size.height * factor
                val x = i * spacing + spacing * 0.25f
                val y = (size.height - barHeight) / 2f
                drawRoundRect(
                    color = if (active) accentColor else accentColor.copy(alpha = 0.35f),
                    topLeft = Offset(x, y),
                    size = Size(spacing * 0.48f, barHeight),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
    }
}
