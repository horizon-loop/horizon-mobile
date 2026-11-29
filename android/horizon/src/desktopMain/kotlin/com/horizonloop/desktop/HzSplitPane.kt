package com.horizonloop.desktop

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.horizonloop.desktop.tokens.HzDesktopTokens
import java.awt.Cursor

/** Which pane of an [HzSplitPane] its size belongs to; the other fills the rest (web `fixed`). */
enum class HzSplitFixed { First, Second }

/** Test tags of the split pane's divider and panes. */
object HzSplitTags {
    const val Divider = "hz-split-divider"
    const val First = "hz-split-first"
    const val Second = "hz-split-second"
}

/** Web `SplitPane` keyboard step. */
private val STEP = 16.dp

/**
 * Two resizable panes (web `foundations/SplitPane.tsx`). [orientation] `Horizontal` puts them side by side (the
 * divider is vertical), `Vertical` stacks them. [size] belongs to the [fixed] pane (controlled when not null, else it
 * starts at [defaultSize]) and is clamped to [min]..[max]; the other pane takes the rest.
 *
 * Plain: a 1px `line` divider (accent on hover, focus and drag) with a 6px hit area, panes padded 12 with `sm`
 * `fg-muted` text. [bare] is the floating-panel layout: unpadded panes and a 6px transparent divider that shows a 2px
 * accent line on hover, keyboard focus and drag (focus also draws the ring). [collapsed] hides the fixed pane and its
 * divider while keeping both subtrees; [animated] slides size changes (collapse, keyboard steps) over dur-2, never a
 * drag, and never under reduced motion.
 *
 * Pointer: drag the divider (resize cursor). Keys on the focused divider: Right/Down grow the first pane by 16 (the
 * second with `fixed = Second`, so the divider always moves with the arrow), Left/Up shrink it, Home and End jump to
 * [min] and [max]. The divider reports its value as a range for assistive tech, named [label].
 */
@Composable
fun HzSplitPane(
    first: @Composable BoxScope.() -> Unit,
    second: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    orientation: HzOrientation = HzOrientation.Horizontal,
    size: Dp? = null,
    defaultSize: Dp = 280.dp,
    onSizeChange: (Dp) -> Unit = {},
    min: Dp = 160.dp,
    max: Dp = 640.dp,
    fixed: HzSplitFixed = HzSplitFixed.First,
    bare: Boolean = false,
    collapsed: Boolean = false,
    animated: Boolean = false,
    label: String? = null,
) {
    var own by remember { mutableStateOf(defaultSize) }
    val value = size ?: own
    val current = value.coerceIn(min, max)
    val set = { v: Dp ->
        val c = v.coerceIn(min, max)
        if (size == null) own = c
        if (c != current) onSizeChange(c)
    }
    val horizontal = orientation == HzOrientation.Horizontal
    val sign = if (fixed == HzSplitFixed.Second) -1 else 1
    var dragging by remember { mutableStateOf(false) }
    val target = if (collapsed) 0.dp else current
    val motion = animated && !dragging && !HzTheme.reducedMotion
    val shown by animateDpAsState(
        target,
        if (motion) tween(HzDesktopTokens.Motion.d2Ms, easing = HzDesktopTokens.Motion.out) else snap(),
        label = "split",
    )
    val c = HzTheme.colors

    @Composable
    fun Pane(which: HzSplitFixed, content: @Composable BoxScope.() -> Unit) {
        val isFixed = which == fixed
        val tag = if (which == HzSplitFixed.First) HzSplitTags.First else HzSplitTags.Second
        val sizing = if (isFixed) {
            if (horizontal) Modifier.width(shown).fillMaxHeight() else Modifier.height(shown).fillMaxWidth()
        } else {
            Modifier.fillMaxSize()
        }
        Box(
            sizing.testTag(tag).clipToBounds().then(if (bare) Modifier else Modifier.padding(12.dp)),
        ) {
            if (bare) {
                content()
            } else {
                CompositionLocalProvider(LocalHzContentColor provides c.fgMuted) { content() }
            }
        }
    }

    val divider: @Composable () -> Unit = {
        if (!collapsed) {
            HzSplitDivider(
                horizontal = horizontal, bare = bare, current = current, min = min, max = max, sign = sign, label = label,
                onDrag = set, onDragging = { dragging = it },
            )
        }
    }
    val weightFill = Modifier
    if (horizontal) {
        Row(modifier.fillMaxSize()) {
            if (fixed == HzSplitFixed.First) {
                Pane(HzSplitFixed.First, first)
                divider()
                Box(weightFill.weight(1f).fillMaxHeight()) { Pane(HzSplitFixed.Second, second) }
            } else {
                Box(weightFill.weight(1f).fillMaxHeight()) { Pane(HzSplitFixed.First, first) }
                divider()
                Pane(HzSplitFixed.Second, second)
            }
        }
    } else {
        Column(modifier.fillMaxSize()) {
            if (fixed == HzSplitFixed.First) {
                Pane(HzSplitFixed.First, first)
                divider()
                Box(weightFill.weight(1f).fillMaxWidth()) { Pane(HzSplitFixed.Second, second) }
            } else {
                Box(weightFill.weight(1f).fillMaxWidth()) { Pane(HzSplitFixed.First, first) }
                divider()
                Pane(HzSplitFixed.Second, second)
            }
        }
    }
}

@Composable
private fun HzSplitDivider(
    horizontal: Boolean,
    bare: Boolean,
    current: Dp,
    min: Dp,
    max: Dp,
    sign: Int,
    label: String?,
    onDrag: (Dp) -> Unit,
    onDragging: (Boolean) -> Unit,
) {
    val c = HzTheme.colors
    val density = LocalDensity.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    var dragging by remember { mutableStateOf(false) }
    val latest by rememberUpdatedState(current)
    val drag = remember { object { var start = 0.dp; var delta = 0f } }
    val accent = hovered || focused || dragging
    val state = rememberDraggableState { px ->
        drag.delta += px
        onDrag(drag.start + with(density) { drag.delta.toDp() } * sign)
    }
    val cursor = remember(horizontal) { PointerIcon(Cursor(if (horizontal) Cursor.E_RESIZE_CURSOR else Cursor.N_RESIZE_CURSOR)) }
    val handle = Modifier
        .testTag(HzSplitTags.Divider)
        .hzCursor(cursor)
        .hoverable(source)
        .draggable(
            state,
            if (horizontal) Orientation.Horizontal else Orientation.Vertical,
            interactionSource = source,
            onDragStarted = {
                drag.start = latest
                drag.delta = 0f
                dragging = true
                onDragging(true)
            },
            onDragStopped = {
                dragging = false
                onDragging(false)
            },
        )
        .onPreviewKeyEvent { e ->
            if (!e.plainDown()) return@onPreviewKeyEvent false
            val next = when (e.key) {
                Key.DirectionRight, Key.DirectionDown -> current + STEP * sign
                Key.DirectionLeft, Key.DirectionUp -> current - STEP * sign
                Key.MoveHome -> min
                Key.MoveEnd -> max
                else -> return@onPreviewKeyEvent false
            }
            onDrag(next)
            true
        }
        .semantics {
            if (label != null) contentDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo(current.value, min.value..max.value)
            setProgress { v -> onDrag(v.dp); true }
        }
        .focusable(interactionSource = source)
    if (bare) {
        val line by animateFloatAsState(
            if (accent) 1f else 0f,
            if (HzTheme.reducedMotion) snap() else tween(HzDesktopTokens.Motion.d1Ms, easing = HzDesktopTokens.Motion.out),
            label = "divider",
        )
        val accentColor = c.accent
        Box(
            (if (horizontal) Modifier.width(6.dp).fillMaxHeight() else Modifier.height(6.dp).fillMaxWidth())
                .hzFocusRing(focused, CircleShape, c.focusRing)
                .then(handle)
                .drawBehind {
                    if (line <= 0f) return@drawBehind
                    val w = 2.dp.toPx()
                    val col = accentColor.copy(alpha = accentColor.alpha * line)
                    if (horizontal) {
                        drawRoundRect(col, Offset((size.width - w) / 2f, 0f), Size(w, size.height), androidx.compose.ui.geometry.CornerRadius(w / 2f))
                    } else {
                        drawRoundRect(col, Offset(0f, (size.height - w) / 2f), Size(size.width, w), androidx.compose.ui.geometry.CornerRadius(w / 2f))
                    }
                },
        )
    } else {
        // A 1px line in the layout; its 6px hit area overhangs both panes (drawn above them).
        Box(
            (if (horizontal) Modifier.width(1.dp).fillMaxHeight() else Modifier.height(1.dp).fillMaxWidth())
                .zIndex(1f)
                .background(if (accent) c.accent else c.line),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                (if (horizontal) Modifier.requiredWidth(6.dp).fillMaxHeight() else Modifier.requiredHeight(6.dp).fillMaxWidth())
                    .then(handle),
            )
        }
    }
}
