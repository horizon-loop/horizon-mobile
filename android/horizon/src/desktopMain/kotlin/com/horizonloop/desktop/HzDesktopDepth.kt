package com.horizonloop.desktop

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asSkiaPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import com.horizonloop.core.shapePath
import com.horizonloop.desktop.tokens.HzGradient
import com.horizonloop.desktop.tokens.HzShadowLayer
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.MaskFilter
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Paints a web shadow token on [shape] over a [fill] gradient, in CSS box-shadow order: outer layers, the fill, an
 * optional [overlay] tint (hover), then inset layers. The first layer of [shadow] paints on top, as in CSS. Content
 * drawn by later modifiers and children sits on top.
 *
 * As in CSS, outer shadows exist only outside the shape (they are clipped out under it, so a translucent fill shows
 * what is behind the box, not its shadow) and inset shadows only inside it.
 */
fun Modifier.hzDepth(shadow: List<HzShadowLayer>, shape: Shape, fill: HzGradient, overlay: Color? = null): Modifier =
    hzDepth(shadow, shape, overlay) { fill.brush(it) }

/** [hzDepth] over a solid [fill]. */
fun Modifier.hzDepth(shadow: List<HzShadowLayer>, shape: Shape, fill: Color, overlay: Color? = null): Modifier =
    hzDepth(shadow, shape, overlay) { SolidColor(fill) }

/** [hzDepth] over any [fill] brush. */
fun Modifier.hzDepth(shadow: List<HzShadowLayer>, shape: Shape, fill: Brush?, overlay: Color? = null): Modifier =
    hzDepth(shadow, shape, overlay) { fill }

/** Only the shadow layers of a token (outer and inset), no fill. */
fun Modifier.hzShadow(shadow: List<HzShadowLayer>, shape: Shape): Modifier = hzDepth(shadow, shape, null) { null }

private fun Modifier.hzDepth(
    shadow: List<HzShadowLayer>,
    shape: Shape,
    overlay: Color?,
    fill: (Size) -> Brush?,
): Modifier = drawWithCache {
    val outline = shapePath(shape, 0f)
    val brush = fill(size)
    val outer = shadow.asReversed().filter { !it.inset }.map { layerPainter(shape, it) }
    val inner = shadow.asReversed().filter { it.inset }.map { layerPainter(shape, it) }
    onDrawBehind {
        if (outer.isNotEmpty()) clipPath(outline, ClipOp.Difference) { outer.forEach { it() } }
        if (brush != null) drawPath(outline, brush)
        if (overlay != null && overlay.alpha > 0f) drawPath(outline, overlay)
        if (inner.isNotEmpty()) clipPath(outline) { inner.forEach { it() } }
    }
}

/** One CSS shadow layer as a draw call: the shape grown by spread (shrunk, inset), offset, blurred with sigma blur/2. */
private fun CacheDrawScope.layerPainter(shape: Shape, s: HzShadowLayer): DrawScope.() -> Unit {
    val spread = s.spread.toPx()
    val blur = s.blur.toPx()
    val offset = Offset(s.x.toPx(), s.y.toPx())
    val paint = org.jetbrains.skia.Paint().apply {
        color = s.color.toArgb()
        isAntiAlias = true
        if (blur > 0f) maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, blur / 2f)
    }
    val path = if (s.inset) {
        // Everything outside the shape shrunk by spread: its blurred edge falls inside the box.
        val margin = blur * 2f + abs(spread) + abs(offset.x) + abs(offset.y) + 2f
        Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(-margin, -margin, size.width + margin, size.height + margin))
            addPath(shapePath(shape, spread))
        }
    } else {
        shapePath(shape, -spread)
    }
    val native = path.asSkiaPath()
    return { translate(offset.x, offset.y) { drawIntoCanvas { it.nativeCanvas.drawPath(native, paint) } } }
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

/** A CSS `linear-gradient(<angle>deg, stops)` from colours and positions (0..1). */
fun hzLinearGradient(angle: Float, vararg stops: Pair<Float, Color>): HzGradient =
    HzGradient(angle, stops.map { com.horizonloop.desktop.tokens.HzGradientStop(it.second, it.first) })

/** [gradient] as a brush that fits whatever box it paints (the size is known only at draw time). */
class HzGradientBrush(val gradient: HzGradient) : ShaderBrush() {
    override fun createShader(size: Size): Shader = (gradient.brush(size) as ShaderBrush).createShader(size)

    override fun equals(other: Any?) = other is HzGradientBrush && other.gradient == gradient

    override fun hashCode() = gradient.hashCode()
}

/** This gradient as a [HzGradientBrush]. */
fun HzGradient.brush(): Brush = HzGradientBrush(this)