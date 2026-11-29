package com.horizonloop.desktop

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.horizonloop.core.shapePath
import java.awt.BasicStroke
import java.awt.Cursor
import java.awt.GraphicsEnvironment
import java.awt.Point
import java.awt.RenderingHints
import java.awt.Toolkit
import java.awt.image.BufferedImage

/** What a control shows: live pointer and keyboard state, or a static [HzControlState] (mocks, screenshots). */
@Immutable
data class HzLook(val hovered: Boolean, val pressed: Boolean, val focused: Boolean)

/**
 * Collects hover, press and keyboard focus from [source]; a static [state] wins (web `state` prop). Disabled controls
 * show none of them.
 */
@Composable
fun hzLook(source: InteractionSource, state: HzControlState? = null, enabled: Boolean = true): HzLook {
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    if (!enabled) return HzLook(hovered = false, pressed = false, focused = state == HzControlState.Focused)
    return HzLook(
        hovered = state == HzControlState.Hover || (state == null && hovered),
        pressed = state == HzControlState.Pressed || (state == null && pressed),
        focused = state == HzControlState.Focused || focused,
    )
}

/**
 * The web `hz-focus-ring`: a 2px outline 1px outside [shape] (its corners grow with the offset, as Chrome draws an
 * outline around a rounded box), in `focus-ring`, drawn over the content while [visible].
 */
fun Modifier.hzFocusRing(visible: Boolean, shape: Shape, color: Color, width: Dp = 2.dp, offset: Dp = 1.dp): Modifier =
    if (!visible) this else drawWithCache {
        val w = width.toPx()
        val path = shapePath(shape, -(offset.toPx() + w / 2f))
        val stroke = Stroke(w)
        onDrawWithContent {
            drawContent()
            drawPath(path, color, style = stroke)
        }
    }

/**
 * CSS `opacity` on the whole element as one layer (shadows included, overlaps not double-blended): the content is
 * drawn into a layer [outset] larger than the box on every side, then composited at [alpha].
 */
fun Modifier.hzOpacity(alpha: Float, outset: Dp = 24.dp): Modifier =
    if (alpha >= 1f) this else drawWithContent {
        val o = outset.toPx()
        val paint = Paint().apply { this.alpha = alpha }
        drawIntoCanvas { it.saveLayer(Rect(-o, -o, size.width + o, size.height + o), paint) }
        drawContent()
        drawIntoCanvas { it.restore() }
    }

/** CSS `transform: scale(s)` about the centre, drawing only (layout and hit testing keep the box). */
fun Modifier.hzScale(scale: Float): Modifier =
    if (scale == 1f) this else drawWithContent { scale(scale) { this@drawWithContent.drawContent() } }

/** CSS `transform: translateY(dy)`, drawing only. */
fun Modifier.hzTranslate(dy: Dp): Modifier =
    if (dy == 0.dp) this else drawWithContent { translate(0f, dy.toPx()) { this@drawWithContent.drawContent() } }

/** Pointer cursors of the web components. */
object HzCursor {
    val Default: PointerIcon = PointerIcon.Default
    val Pointer: PointerIcon = PointerIcon.Hand
    val Text: PointerIcon = PointerIcon.Text

    /** CSS `cursor: progress` (loading buttons): the platform's busy cursor. */
    val Progress: PointerIcon by lazy { PointerIcon(Cursor(Cursor.WAIT_CURSOR)) }

    /** CSS `cursor: not-allowed` (disabled controls). AWT has none built in, so it is drawn: a slashed circle. */
    val NotAllowed: PointerIcon by lazy {
        if (GraphicsEnvironment.isHeadless()) PointerIcon.Default else PointerIcon(notAllowedCursor())
    }

    private fun notAllowedCursor(): Cursor {
        val toolkit = Toolkit.getDefaultToolkit()
        val best = toolkit.getBestCursorSize(32, 32)
        val n = if (best.width > 0) best.width else 32
        val image = BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB)
        with(image.createGraphics()) {
            setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            val d = n * 0.6f
            val x = (n - d) / 2f
            fun ring(width: Float, c: java.awt.Color) {
                color = c
                stroke = BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
                drawOval(x.toInt(), x.toInt(), d.toInt(), d.toInt())
                val k = d * 0.3535f
                val m = n / 2f
                drawLine((m - k).toInt(), (m - k).toInt(), (m + k).toInt(), (m + k).toInt())
            }
            ring(n / 8f, java.awt.Color.WHITE)
            ring(n / 16f, java.awt.Color(0xD0, 0x20, 0x20))
            dispose()
        }
        return toolkit.createCustomCursor(image, Point(n / 2, n / 2), "not-allowed")
    }
}

/** Sets the pointer cursor while hovering (web `cursor-*`). */
fun Modifier.hzCursor(icon: PointerIcon): Modifier = pointerHoverIcon(icon)
