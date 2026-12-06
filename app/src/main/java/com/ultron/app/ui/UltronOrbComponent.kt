package com.ultron.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ultron.app.model.OrbState

@Composable
fun UltronOrb(
    orbState: OrbState,
    onClick: () -> Unit,
    size: Dp = 200.dp,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb_rings")
    val outerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_ring_angle"
    )
    val innerAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_ring_angle"
    )
    val speakPulse by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "speak_pulse"
    )
    val thinkPulse by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "think_pulse"
    )

    val targetScale = when (orbState) {
        OrbState.IDLE -> 1.0f
        OrbState.LISTENING -> 1.25f
        OrbState.THINKING -> thinkPulse
        OrbState.SPEAKING -> speakPulse
    }
    val coreScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = 200),
        label = "core_scale"
    )

    val glowAlpha = when (orbState) {
        OrbState.LISTENING -> 0.85f
        OrbState.SPEAKING -> 0.78f
        OrbState.THINKING -> 0.65f
        OrbState.IDLE -> 0.55f
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerRadius = this.size.minDimension * 0.46f
            val dashedRadius = this.size.minDimension * 0.34f
            val baseCoreRadius = this.size.minDimension * 0.21f
            val coreRadius = baseCoreRadius * coreScale

            // Outer ambient red halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFE0102A).copy(alpha = glowAlpha),
                        Color(0xFF5A0010).copy(alpha = glowAlpha * 0.35f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = coreRadius * 2.4f
                ),
                radius = coreRadius * 2.4f,
                center = center
            )

            // Outer spinning ring (8s)
            rotate(outerAngle, pivot = center) {
                drawCircle(
                    color = Color(0xCCFF4650),
                    radius = outerRadius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = Color(0xFFFF7A82),
                    radius = 4.dp.toPx(),
                    center = Offset(center.x + outerRadius, center.y)
                )
            }

            // Inner counter-spinning dashed ring (5s)
            rotate(innerAngle, pivot = center) {
                drawCircle(
                    color = Color(0x99FF4650),
                    radius = dashedRadius,
                    center = center,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
                    )
                )
            }

            // Red core sphere matching PDF gradient
            val highlightCenter = Offset(
                center.x - coreRadius * 0.2f,
                center.y - coreRadius * 0.2f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color.White,
                        0.22f to UltronColors.RedHighlight,
                        0.55f to UltronColors.RedCore,
                        1.0f to UltronColors.RedDeep
                    ),
                    center = highlightCenter,
                    radius = coreRadius * 1.35f
                ),
                radius = coreRadius,
                center = center
            )
        }
    }
}
