package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ApexRed
import com.example.ui.theme.CarbonBg
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HudMuted
import com.example.ui.theme.HudWhite
import com.example.ui.theme.NitroBlue
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalGreen
import kotlin.math.cos
import kotlin.math.sin

/**
 * Multi-touch zero-latency hold button for steering, gas, brake, and nitro.
 * Guarantees release on up/cancel/dispose so controls never get stuck.
 */
@Composable
fun HoldControlButton(
    icon: ImageVector,
    label: String,
    contentDesc: String,
    testTag: String,
    accentColor: Color,
    isActiveHighlight: Boolean = false,
    enabled: Boolean = true,
    sizeWidth: Dp = 74.dp,
    sizeHeight: Dp = 74.dp,
    onHoldChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pressed by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    DisposableEffect(Unit) {
        onDispose {
            if (pressed) {
                pressed = false
                onHoldChange(false)
            }
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 900f),
        label = "ctrl_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            !enabled -> CarbonSurface.copy(alpha = 0.35f)
            pressed || isActiveHighlight -> accentColor.copy(alpha = 0.36f)
            else -> CarbonSurface.copy(alpha = 0.70f)
        },
        animationSpec = tween(70),
        label = "ctrl_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            !enabled -> CarbonBorder.copy(alpha = 0.35f)
            pressed || isActiveHighlight -> accentColor
            else -> HudWhite.copy(alpha = 0.28f)
        },
        animationSpec = tween(70),
        label = "ctrl_border"
    )

    Box(
        modifier = modifier
            .testTag(testTag)
            .scale(scale)
            .width(sizeWidth)
            .height(sizeHeight)
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .border(width = if (pressed || isActiveHighlight) 2.2.dp else 1.2.dp, color = borderColor, shape = RoundedCornerShape(18.dp))
            .semantics {
                role = Role.Button
                contentDescription = contentDesc
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onHoldChange(true)
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        pressed = false
                        onHoldChange(false)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = when {
                    !enabled -> HudMuted.copy(alpha = 0.4f)
                    pressed || isActiveHighlight -> accentColor
                    else -> HudWhite
                },
                modifier = Modifier.size(32.dp),
            )
            if (label.isNotEmpty()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        !enabled -> HudMuted.copy(alpha = 0.4f)
                        pressed || isActiveHighlight -> accentColor
                        else -> HudMuted
                    },
                    fontSize = 9.sp,
                )
            }
        }
    }
}

/**
 * Compact digital speedometer with animated radial RPM sweep arc and gear indicator.
 */
@Composable
fun SpeedometerCluster(
    speedKmh: Int,
    rpmRatio: Float,
    gear: Int,
    nitro: Float,
    nitroActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val animatedRpm by animateFloatAsState(
        targetValue = rpmRatio.coerceIn(0f, 1f),
        animationSpec = tween(80),
        label = "rpm_sweep"
    )
    val animatedNitro by animateFloatAsState(
        targetValue = nitro.coerceIn(0f, 1f),
        animationSpec = tween(80),
        label = "nitro_fill"
    )
    val activeAccent = if (nitroActive) NitroCyan else if (animatedRpm > 0.85f) ApexRed else HudWhite

    Column(
        modifier = modifier
            .testTag("speedometer_cluster")
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    listOf(CarbonBg.copy(alpha = 0.52f), CarbonSurface.copy(alpha = 0.82f))
                )
            )
            .border(
                width = 1.dp,
                color = if (nitroActive) NitroCyan.copy(alpha = 0.75f) else CarbonBorder.copy(alpha = 0.85f),
                shape = RoundedCornerShape(18.dp),
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(width = 104.dp, height = 66.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 6.dp.toPx()
                val arcSize = Size(size.width - stroke * 2, (size.width - stroke * 2))
                val topLeft = Offset(stroke, 4.dp.toPx())
                // Track arc
                drawArc(
                    color = HudWhite.copy(alpha = 0.14f),
                    startAngle = 155f,
                    sweepAngle = 230f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                // Active RPM sweep
                val sweepColor = if (nitroActive) NitroCyan else if (animatedRpm > 0.82f) ApexRed else SignalAmber
                drawArc(
                    color = sweepColor,
                    startAngle = 155f,
                    sweepAngle = 230f * animatedRpm,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 12.dp),
            ) {
                Text(
                    text = speedKmh.toString(),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = activeAccent,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.label_kmh),
                        style = MaterialTheme.typography.labelSmall,
                        color = HudMuted,
                        fontSize = 9.sp,
                    )
                    Text(
                        text = "${stringResource(R.string.gear_label)}$gear",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (nitroActive) NitroCyan else SignalGreen,
                        fontSize = 9.sp,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Glowing Nitro Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(CarbonBg.copy(alpha = 0.8f))
                .border(0.8.dp, NitroCyan.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedNitro)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.horizontalGradient(
                            if (nitroActive) listOf(NitroBlue, NitroCyan, HudWhite)
                            else listOf(NitroBlue, NitroCyan)
                        )
                    )
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "${stringResource(R.string.label_nitro)} ${(animatedNitro * 100).toInt()}%",
            style = MaterialTheme.typography.labelSmall,
            color = if (nitroActive) NitroCyan else HudMuted,
            fontSize = 9.sp,
        )
    }
}

/**
 * Hull integrity / collision shield indicator (3 slanted motorsport pips).
 */
@Composable
fun HealthPips(
    health: Int,
    maxHealth: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.testTag("health_pips"),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until maxHealth) {
            val alive = i < health
            val color = when {
                !alive -> HudWhite.copy(alpha = 0.14f)
                health == 1 -> ApexRed
                health == 2 -> SignalAmber
                else -> SignalGreen
            }
            Canvas(modifier = Modifier.size(width = 22.dp, height = 10.dp)) {
                val skew = 5.dp.toPx()
                val path = Path().apply {
                    moveTo(skew, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width - skew, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(path, color = color)
            }
        }
    }
}

/**
 * Radial wind speed-lines during high-speed/nitro boost and crimson impact vignette on collision.
 */
@Composable
fun SpeedAndImpactFxOverlay(
    speedRatio: Float,
    nitroActive: Boolean,
    crashFlashAlpha: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        // Dynamic edge speed streaks at high speed / nitro
        val lineStrength = when {
            nitroActive -> 0.55f
            speedRatio > 0.62f -> (speedRatio - 0.62f) * 0.9f
            else -> 0f
        }
        if (lineStrength > 0.02f) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.42f
            val maxR = size.maxDimension * 0.72f
            val color = if (nitroActive) NitroCyan else HudWhite
            for (i in 0 until 18) {
                val angle = (i * 20.0) * (Math.PI / 180.0)
                val cosA = cos(angle).toFloat()
                val sinA = sin(angle).toFloat()
                val rStart = maxR * (if (i % 2 == 0) 0.56f else 0.64f)
                drawLine(
                    color = color.copy(alpha = lineStrength * (if (i % 2 == 0) 0.45f else 0.25f)),
                    start = Offset(cx + cosA * rStart, cy + sinA * rStart),
                    end = Offset(cx + cosA * maxR, cy + sinA * maxR),
                    strokeWidth = if (nitroActive) 3.5f else 2f,
                    cap = StrokeCap.Round,
                )
            }
        }

        // Crimson screen-edge vignette on collision
        if (crashFlashAlpha > 0.02f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, ApexRed.copy(alpha = crashFlashAlpha * 0.78f)),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = size.maxDimension * 0.62f,
                )
            )
        }
    }
}
