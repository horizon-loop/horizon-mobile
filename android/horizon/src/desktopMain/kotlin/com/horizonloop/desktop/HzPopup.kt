package com.horizonloop.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.platform.LocalDensity

/** Which side of its anchor a floating panel sits on (web Radix `side`). */
enum class HzSide { Top, Right, Bottom, Left }

/** Alignment along the anchor edge (web Radix `align`). */
enum class HzAlign { Start, Center, End }

/**
 * Radix-style anchored placement: the panel goes on [side] of the anchor, [sideOffset] away, aligned [align] along it
 * and shifted by [alignOffset]; it flips to the opposite side when it does not fit and is clamped into the window
 * ([collisionPadding] from its edges), like the web's popper content.
 */
class HzAnchoredPosition(
    private val side: HzSide,
    private val align: HzAlign,
    private val sideOffset: Int,
    private val alignOffset: Int,
    private val collisionPadding: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val w = popupContentSize.width
        val h = popupContentSize.height
        val pad = collisionPadding
        fun fits(s: HzSide) = when (s) {
            HzSide.Bottom -> anchorBounds.bottom + sideOffset + h <= windowSize.height - pad
            HzSide.Top -> anchorBounds.top - sideOffset - h >= pad
            HzSide.Right -> anchorBounds.right + sideOffset + w <= windowSize.width - pad
            HzSide.Left -> anchorBounds.left - sideOffset - w >= pad
        }
        val opposite = when (side) {
            HzSide.Top -> HzSide.Bottom
            HzSide.Bottom -> HzSide.Top
            HzSide.Left -> HzSide.Right
            HzSide.Right -> HzSide.Left
        }
        val s = if (!fits(side) && fits(opposite)) opposite else side
        val vertical = s == HzSide.Top || s == HzSide.Bottom
        val main = when (s) {
            HzSide.Bottom -> anchorBounds.bottom + sideOffset
            HzSide.Top -> anchorBounds.top - sideOffset - h
            HzSide.Right -> anchorBounds.right + sideOffset
            HzSide.Left -> anchorBounds.left - sideOffset - w
        }
        val cross = if (vertical) {
            when (align) {
                HzAlign.Start -> anchorBounds.left
                HzAlign.Center -> anchorBounds.left + (anchorBounds.width - w) / 2
                HzAlign.End -> anchorBounds.right - w
            } + alignOffset
        } else {
            when (align) {
                HzAlign.Start -> anchorBounds.top
                HzAlign.Center -> anchorBounds.top + (anchorBounds.height - h) / 2
                HzAlign.End -> anchorBounds.bottom - h
            } + alignOffset
        }
        val x = if (vertical) cross else main
        val y = if (vertical) main else cross
        return IntOffset(
            x.coerceIn(pad, (windowSize.width - pad - w).coerceAtLeast(pad)),
            y.coerceIn(pad, (windowSize.height - pad - h).coerceAtLeast(pad)),
        )
    }
}

/**
 * A floating panel anchored to the layout it is placed in (its parent's bounds): menus, select lists, popovers,
 * tooltips. A layer of the window (in-window, so the HorizonUI look is drawn, not system chrome). [focusable] panels
 * take keyboard focus, close on Escape and on a click outside ([onDismiss]); tooltips are not focusable.
 */
@Composable
fun HzAnchoredPopup(
    onDismiss: () -> Unit,
    side: HzSide = HzSide.Bottom,
    align: HzAlign = HzAlign.Start,
    sideOffset: Dp = 4.dp,
    alignOffset: Dp = 0.dp,
    collisionPadding: Dp = 8.dp,
    focusable: Boolean = true,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val provider = remember(side, align, sideOffset, alignOffset, collisionPadding, density) {
        with(density) {
            HzAnchoredPosition(side, align, sideOffset.roundToPx(), alignOffset.roundToPx(), collisionPadding.roundToPx())
        }
    }
    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = focusable, dismissOnClickOutside = focusable),
        onKeyEvent = { e ->
            if (focusable && e.type == KeyEventType.KeyDown && e.key == Key.Escape) {
                onDismiss()
                true
            } else {
                false
            }
        },
        content = content,
    )
}
