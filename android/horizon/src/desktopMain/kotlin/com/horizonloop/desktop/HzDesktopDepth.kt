package com.horizonloop.desktop

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.ShadowScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import com.horizonloop.core.cssBlurToRadius
import com.horizonloop.core.shapePath
import com.horizonloop.desktop.tokens.HzGradient
import com.horizonloop.desktop.tokens.HzShadowLayer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Paints a web shadow token on [shape] over a [fill] gradient, in CSS box-shadow order: outer layers, the fill, then
 * inset layers. The first layer of [shadow] paints on top, as in CSS. Content drawn by later modifiers and children
 * sits on top.
 */
fun Modifier.hzDepth(shadow: List<HzShadowLayer>, shape: Shape, fill: HzGradient): Modifier =
    hzDepth(shadow, shape) { fill.brush(it) }

/** [hzDepth] over a solid [fill]. */
fun Modifier.hzDepth(shadow: List<HzShadowLayer>, shape: Shape, fill: Color): Modifier =
    hzDepth(shadow, shape) { SolidColor(fill) }

private fun Modifier.hzDepth(shadow: List<HzShadowLayer>, shape: Shape, fill: (Size) -> Brush): Modifier {
    var m = this
    for (s in shadow.asReversed()) if (!s.inset) m = m.dropShadow(shape) { apply(s) }
    m = m.drawWithCache {
        val path = shapePath(shape, 0f)
        val brush = fill(size)
        onDrawBehind { drawPath(path, brush) }
    }
    for (s in shadow.asReversed()) if (s.inset) m = m.innerShadow(shape) { apply(s) }
    return m
}

private fun ShadowScope.apply(s: HzShadowLayer) {
    radius = cssBlurToRadius(s.blur.toPx())
    spread = s.spread.toPx()
    offset = Offset(s.x.toPx(), s.y.toPx())
    color = s.color
}

/**
 * The CSS `linear-gradient(<angle>deg, …)` brush for a box of [size]: 0° points up, 90° right, 180° down; the
 * gradient line runs through the centre and is long enough that the corners take the end colours.
 */
fun HzGradient.brush(size: Size): Brush {
    val rad = Math.toRadians(angle.toDouble())
    val dx = sin(rad).toFloat()
    val dy = -cos(rad).toFloat()
    val half = (abs(size.width * dx) + abs(size.height * dy)) / 2f
    val c = Offset(size.width / 2f, size.height / 2f)
    return Brush.linearGradient(
        *stops.map { it.position to it.color }.toTypedArray(),
        start = Offset(c.x - dx * half, c.y - dy * half),
        end = Offset(c.x + dx * half, c.y + dy * half),
    )
}
