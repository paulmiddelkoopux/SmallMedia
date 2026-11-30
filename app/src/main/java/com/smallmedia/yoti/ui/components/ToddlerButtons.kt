package com.smallmedia.yoti.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.smallmedia.yoti.ui.theme.LocalChildPalette

enum class ToddlerIcon { PLAY, PAUSE, NEXT_TRACK, PREVIOUS_TRACK, NEXT_PHOTO, PREVIOUS_PHOTO }

/**
 * A big round button that never moves. When [enabled] is false it stays in place, greyed
 * out, so the layout is the same every time.
 */
@Composable
fun ToddlerButton(
    icon: ToddlerIcon,
    label: String,
    enabled: Boolean,
    size: Dp,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalChildPalette.current
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (enabled) palette.button else palette.buttonDisabled)
            .semantics { contentDescription = label }
            .toddlerTap(enabled = enabled, onTap = onTap),
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (enabled) palette.buttonIcon else palette.buttonIcon.copy(alpha = 0.5f)
        Canvas(Modifier.fillMaxSize().padding(size * 0.3f)) { drawIcon(icon, tint) }
    }
}

private fun DrawScope.drawIcon(icon: ToddlerIcon, color: Color) {
    val w = size.width
    val h = size.height
    when (icon) {
        ToddlerIcon.PLAY -> drawPath(triangle(w * 0.15f, 0f, w * 0.95f, h / 2, w * 0.15f, h), color)
        ToddlerIcon.PAUSE -> {
            val bar = Size(w * 0.28f, h)
            drawRoundRect(color, Offset(w * 0.12f, 0f), bar, CornerRadius(w * 0.08f))
            drawRoundRect(color, Offset(w * 0.6f, 0f), bar, CornerRadius(w * 0.08f))
        }
        ToddlerIcon.NEXT_TRACK -> {
            drawPath(triangle(w * 0.05f, h * 0.1f, w * 0.72f, h / 2, w * 0.05f, h * 0.9f), color)
            drawRoundRect(color, Offset(w * 0.76f, h * 0.1f), Size(w * 0.16f, h * 0.8f), CornerRadius(w * 0.06f))
        }
        ToddlerIcon.PREVIOUS_TRACK -> {
            drawPath(triangle(w * 0.95f, h * 0.1f, w * 0.28f, h / 2, w * 0.95f, h * 0.9f), color)
            drawRoundRect(color, Offset(w * 0.08f, h * 0.1f), Size(w * 0.16f, h * 0.8f), CornerRadius(w * 0.06f))
        }
        ToddlerIcon.NEXT_PHOTO -> chevron(color, w * 0.3f, w * 0.75f)
        ToddlerIcon.PREVIOUS_PHOTO -> chevron(color, w * 0.7f, w * 0.25f)
    }
}

private fun DrawScope.chevron(color: Color, fromX: Float, tipX: Float) {
    val h = size.height
    val path = Path().apply {
        moveTo(fromX, h * 0.1f)
        lineTo(tipX, h / 2)
        lineTo(fromX, h * 0.9f)
    }
    drawPath(path, color, style = Stroke(width = size.width * 0.16f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
}

private fun triangle(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) = Path().apply {
    moveTo(x1, y1)
    lineTo(x2, y2)
    lineTo(x3, y3)
    close()
}
