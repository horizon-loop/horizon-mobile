package com.horizonloop.desktop

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.horizonloop.core.shapePath
import com.horizonloop.desktop.tokens.HzTextStep

/**
 * Web `hz-ai-ring`: a 1px border in the AI gradient (110°, ai-1, ai-2 at 55%, ai-3) at 80% just inside the edge of
 * [shape], over the content (the CSS `::before` is positioned, so it paints above in-flow children).
 */
fun Modifier.hzAiRing(shape: Shape): Modifier = composed {
    val c = HzTheme.colors
    val gradient = hzLinearGradient(110f, 0f to c.ai1, 0.55f to c.ai2, 1f to c.ai3)
    drawWithCache {
        val w = 1.dp.toPx()
        val path = shapePath(shape, w / 2f)
        val brush = gradient.brush(size)
        onDrawWithContent {
            drawContent()
            drawPath(path, brush, alpha = 0.8f, style = Stroke(w))
        }
    }
}

/**
 * Web `hz-ai-shimmer` text: transparent glyphs over a 300%-wide gradient (fg-muted, ai-text-1 at 35%, ai-text-2 at
 * 50%, ai-text-3 at 65%, fg-muted), clipped to the text and sweeping across it every 2.4 s. Under reduced motion the
 * 1ms CSS animation ends at rest: the gradient's first third, fg-muted on the left warming towards ai-text-1.
 * [mono] and [tracking] as [HzText]; one line unless [maxLines] allows more.
 */
@Composable
fun HzAiShimmerText(
    text: String,
    modifier: Modifier = Modifier,
    step: HzTextStep = HzType.base,
    weight: FontWeight = HzType.regular,
    mono: Boolean = false,
    tracking: TextUnit = TextUnit.Unspecified,
    maxLines: Int = 1,
) {
    val c = HzTheme.colors
    val stops = listOf(0f to c.fgMuted, 0.35f to c.aiText1, 0.5f to c.aiText2, 0.65f to c.aiText3, 1f to c.fgMuted)
    val shift = if (HzTheme.reducedMotion) {
        0f
    } else {
        val t = rememberInfiniteTransition("hz-ai-shimmer")
        val p by t.animateFloat(2f, -2f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), "p")
        p
    }
    val brush = HzShimmerBrush(stops, shift)
    val style = hzTextStyle(step, weight, mono = mono, tracking = tracking).merge(TextStyle(brush = brush))
    BasicText(
        text, modifier.hzWebBaseline(style),
        style = style,
        maxLines = maxLines,
        softWrap = maxLines != 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** CSS `background-size: 300% 100%` at `background-position: <shift × 100>% 0`, repeating, for a box of the text's size. */
private class HzShimmerBrush(val stops: List<Pair<Float, Color>>, val shift: Float) : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val tile = size.width * 3f
        val x0 = (size.width - tile) * shift
        return LinearGradientShader(
            Offset(x0, 0f), Offset(x0 + tile, 0f),
            stops.map { it.second }, stops.map { it.first }, TileMode.Repeated,
        )
    }

    override fun equals(other: Any?) = other is HzShimmerBrush && other.stops == stops && other.shift == shift

    override fun hashCode() = stops.hashCode() * 31 + shift.hashCode()
}

/**
 * Web `Caret`: the 2px streaming caret (`w-0.5 h-4 bg-hz-ai-2`, 2 after the text and 2 below its centre). Solid
 * while text arrives; [idle] blinks (at rest under reduced motion).
 */
@Composable
fun HzCaret(modifier: Modifier = Modifier, idle: Boolean = false) {
    val c = HzTheme.colors
    val alpha = if (!idle || HzTheme.reducedMotion) {
        1f
    } else {
        val t = rememberInfiniteTransition("hz-caret")
        val a by t.animateFloat(1f, 0f, infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Reverse), "a")
        a
    }
    Box(modifier.padding(start = 2.dp).offset(y = 2.dp).width(2.dp).height(16.dp).background(c.ai2.copy(alpha = alpha)))
}

/** The AI gradient (`bg-hz-ai`) as a brush. */
@Composable
fun hzAiBrush(): Brush = hzAiGradient().brush()
