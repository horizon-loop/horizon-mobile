package com.horizonloop.mobile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.ShadowScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.horizonloop.core.cssBlurToRadius
import com.horizonloop.core.shapePath
import com.horizonloop.mobile.tokens.HzDepth
import com.horizonloop.mobile.tokens.HzShadow

/**
 * Paints an [HzDepth] recipe on [shape], in CSS box-shadow order: outer drops, the 1px ring outside the shape, the
 * fill (vertical stops, or horizontal), inset shadows, then the 1px inner ring and the 1px lit top edge. Content
 * drawn by later modifiers and children sits on top.
 */
fun Modifier.hzDepth(depth: HzDepth, shape: Shape): Modifier {
    var m = this
    // CSS paints the first listed shadow on top, so draw them last-to-first.
    for (s in depth.drops.asReversed()) m = m.dropShadow(shape) { apply(s) }
    m = m.drawWithCache {
        val base = shapePath(shape, 0f)
        val ring = depth.ring?.let { Path.combine(PathOperation.Difference, shapePath(shape, -1.dp.toPx()), base) }
        val fill = fillBrush(depth, size)
        onDrawBehind {
            if (ring != null) drawPath(ring, depth.ring)
            drawPath(base, fill)
        }
    }
    for (s in depth.inner.asReversed()) m = m.innerShadow(shape) { apply(s) }
    if (depth.innerRing != null || depth.litEdge != null) {
        m = m.drawWithCache {
            val base = shapePath(shape, 0f)
            val px = 1.dp.toPx()
            val innerRing = depth.innerRing?.let { Path.combine(PathOperation.Difference, base, shapePath(shape, px)) }
            val lit = depth.litEdge?.let {
                val shifted = Path().apply { addPath(base, Offset(0f, px)) }
                Path.combine(PathOperation.Difference, base, shifted)
            }
            onDrawBehind {
                if (innerRing != null) drawPath(innerRing, depth.innerRing)
                if (lit != null) drawPath(lit, depth.litEdge)
            }
        }
    }
    return m
}

/** A box painted with [depth] on [shape]; its content is clipped by nothing (depth never clips). */
@Composable
fun HzSurface(
    depth: HzDepth,
    shape: Shape,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(modifier.hzDepth(depth, shape), contentAlignment = contentAlignment, content = content)
}

private fun ShadowScope.apply(s: HzShadow) {
    radius = cssBlurToRadius(s.blur.toPx())
    spread = s.spread.toPx()
    offset = Offset(s.x.toPx(), s.y.toPx())
    color = s.color
}

private fun fillBrush(depth: HzDepth, size: Size): Brush {
    if (depth.fill.size == 1) return SolidColor(depth.fill[0])
    val stops = depth.stops.zip(depth.fill).toTypedArray()
    return if (depth.horizontal) {
        Brush.horizontalGradient(*stops, startX = 0f, endX = size.width)
    } else {
        Brush.verticalGradient(*stops, startY = 0f, endY = size.height)
    }
}
