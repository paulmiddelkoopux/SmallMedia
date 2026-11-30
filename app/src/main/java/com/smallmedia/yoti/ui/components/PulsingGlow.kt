package com.smallmedia.yoti.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.sin

/**
 * The Ready screen's sign of life: a soft glow that breathes in and out, and drifts slowly
 * around the centre so no pixel stays lit in the same place for hours.
 */
@Composable
fun PulsingGlow(
    color: Color,
    modifier: Modifier = Modifier,
    breathMillis: Int = 3_000,
) {
    val transition = rememberInfiniteTransition(label = "glow")
    val breath by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(breathMillis / 2, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath",
    )
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(60_000, easing = LinearEasing)),
        label = "drift",
    )
    Canvas(modifier) {
        val base = minOf(size.width, size.height) * 0.32f
        val radius = base * (0.85f + 0.2f * breath)
        val wander = base * 0.12f
        val center = Offset(size.width / 2 + wander * cos(drift), size.height / 2 + wander * sin(drift))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = 0.55f + 0.35f * breath), color.copy(alpha = 0f)),
                center = center,
                radius = radius * 1.6f,
            ),
            radius = radius * 1.6f,
            center = center,
        )
        drawCircle(color = color.copy(alpha = 0.6f + 0.3f * breath), radius = radius * 0.35f, center = center)
    }
}
