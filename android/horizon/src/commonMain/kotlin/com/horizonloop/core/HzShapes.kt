package com.horizonloop.core

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * CSS blur radius → Compose shadow radius. CSS blurs with sigma = blur / 2; Compose hands its radius to
 * BlurMaskFilter, which uses sigma = 0.57735 × radius + 0.5.
 */
internal fun cssBlurToRadius(blurPx: Float): Float =
    if (blurPx <= 0f) 0f else ((blurPx / 2f - 0.5f) / 0.57735f).coerceAtLeast(0.01f)

/**
 * The outline of [shape] grown (negative [inset]) or shrunk (positive) by [inset] px on every side. Rounded shapes
 * keep CSS semantics: corner radii grow or shrink with the box.
 */
internal fun CacheDrawScope.shapePath(shape: Shape, inset: Float): Path =
    shapePath(shape, size, layoutDirection, this, inset)

internal fun shapePath(shape: Shape, size: Size, layoutDirection: LayoutDirection, density: Density, inset: Float): Path {
    val path = Path()
    if (shape is CornerBasedShape) {
        val min = size.minDimension
        fun r(c: CornerSize) =
            CornerRadius((c.toPx(size, density).coerceAtMost(min / 2f) - inset).coerceAtLeast(0f))
        val rtl = layoutDirection == LayoutDirection.Rtl
        val ts = r(shape.topStart)
        val te = r(shape.topEnd)
        val bs = r(shape.bottomStart)
        val be = r(shape.bottomEnd)
        path.addRoundRect(
            RoundRect(
                left = inset, top = inset, right = size.width - inset, bottom = size.height - inset,
                topLeftCornerRadius = if (rtl) te else ts,
                topRightCornerRadius = if (rtl) ts else te,
                bottomRightCornerRadius = if (rtl) bs else be,
                bottomLeftCornerRadius = if (rtl) be else bs,
            ),
        )
    } else {
        val inner = Size(size.width - 2 * inset, size.height - 2 * inset)
        val outline = shape.createOutline(inner, layoutDirection, density)
        path.addOutline(outline)
        path.translate(Offset(inset, inset))
    }
    return path
}
