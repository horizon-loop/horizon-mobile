package com.horizonloop.desktop

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp

/** Web `Spinner` tones: `current` inherits the content colour. */
enum class HzSpinnerTone { Current, Accent, Ai }

/**
 * Indeterminate spinner (web `Spinner`): on a 16-unit grid, a ring of radius 6 at 20% and a quarter arc from 12
 * o'clock, both stroked 2 with round caps, turning once per 0.8 s (at rest under reduced motion). Decorative.
 */
@Composable
fun HzSpinner(
    modifier: Modifier = Modifier,
    size: Dp = LocalHzIconSize.current,
    tone: HzSpinnerTone = HzSpinnerTone.Current,
    color: Color = when (tone) {
        HzSpinnerTone.Current -> LocalHzContentColor.current
        HzSpinnerTone.Accent -> HzTheme.colors.accent
        HzSpinnerTone.Ai -> HzTheme.colors.ai2
    },
) {
    val angle = if (HzTheme.reducedMotion) {
        0f
    } else {
        val t = rememberInfiniteTransition("hz-spin")
        t.animateFloat(0f, 360f, infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Restart), "angle").value
    }
    Canvas(modifier.size(size)) {
        val unit = this.size.minDimension / 16f
        val stroke = Stroke(2f * unit, cap = StrokeCap.Round)
        val r = 6f * unit
        val topLeft = Offset(center.x - r, center.y - r)
        rotate(angle) {
            drawCircle(color.copy(alpha = color.alpha * 0.2f), r, style = Stroke(2f * unit))
            drawArc(color, -90f, 90f, useCenter = false, topLeft = topLeft, size = Size(2 * r, 2 * r), style = stroke)
        }
    }
}
