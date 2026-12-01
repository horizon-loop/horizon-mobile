package com.horizonloop.core

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** oklch(23% 0.01 264 / 0.28): the knob is light in both themes, so the ridges never take the theme fg. */
private val GripRidge = Color(0x471A1D22)

/**
 * The switch knob's grip (web `Switch` GRIP, E2 "grip key, oval"), drawn over the knob: two 1-wide ridges centred on
 * it (left edges at centre − 2 and centre + 1) spanning its middle 40%.
 */
internal fun Modifier.hzSwitchGrip(): Modifier = drawWithContent {
    drawContent()
    val width = 1.dp.toPx()
    val centre = size.width / 2f
    val ridge = Size(width, size.height * 0.4f)
    for (left in floatArrayOf(centre - 2.dp.toPx(), centre + 1.dp.toPx())) {
        drawRoundRect(GripRidge, Offset(left, size.height * 0.3f), ridge, CornerRadius(width / 2f))
    }
}
