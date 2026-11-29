package com.horizonloop.desktop

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.horizonloop.desktop.tokens.HzDesktopTokens

/** One button of a [HzButtonGroup]. */
@Immutable
class HzGroupButton(
    val text: String,
    val onClick: () -> Unit,
    val variant: HzButtonVariant = HzButtonVariant.Secondary,
    val enabled: Boolean = true,
    val leading: HzIcon? = null,
)

/**
 * Groups related buttons (web `ButtonGroup`): 8 apart, or [attached] into one segmented bar where the inner corners
 * are square and each button overlaps its predecessor by its 1px ring (the shared hairline). Every attached button
 * but the last moves 1px of padding from its start to its end, so its label stays centred between its hairlines.
 * The hovered or focused button draws above its neighbours.
 */
@Composable
fun HzButtonGroup(
    buttons: List<HzGroupButton>,
    modifier: Modifier = Modifier,
    attached: Boolean = false,
    size: HzSize = HzSize.Md,
) {
    val m = hzButtonMetrics(size)
    Row(
        modifier.testTag(HzTags.Tray),
        horizontalArrangement = if (attached) Arrangement.spacedBy((-1).dp) else Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for ((i, b) in buttons.withIndex()) {
            val first = i == 0
            val last = i == buttons.lastIndex
            val source = remember { MutableInteractionSource() }
            val hovered by source.collectIsHoveredAsState()
            val focused by source.collectIsFocusedAsState()
            val r = m.height / 2
            val shape = if (attached) {
                RoundedCornerShape(
                    topStart = if (first) r else 0.dp, bottomStart = if (first) r else 0.dp,
                    topEnd = if (last) r else 0.dp, bottomEnd = if (last) r else 0.dp,
                )
            } else {
                null
            }
            // web: ps-[pad-1] pe-[pad+1] on every attached labelled button but the last.
            val padding = if (attached && !last) PaddingValues(start = m.pad - 1.dp, end = m.pad + 1.dp) else null
            HzButton(
                b.text, b.onClick,
                Modifier.testTag(HzTags.Key).zIndex(if (hovered || focused) 1f else 0f),
                variant = b.variant, size = size, enabled = b.enabled,
                leading = b.leading?.let { icon -> { HzIcon(icon) } },
                shape = shape, padding = padding, interactionSource = source,
            )
        }
    }
}

/** A button that stays on (web `ToggleButton`, Radix Toggle): a ghost button, sunken while [pressed]. */
@Composable
fun HzToggleButton(
    text: String,
    pressed: Boolean,
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    size: HzSize = HzSize.Md,
    enabled: Boolean = true,
    state: HzControlState? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    HzButton(
        text, { onPressedChange(!pressed) }, modifier,
        variant = HzButtonVariant.Ghost, size = size, enabled = enabled, state = state, selected = pressed, leading = leading,
    )
}

/** One option of a [HzSegmentedControl]. */
@Immutable
class HzSegmentedOption(val value: String, val label: String, val icon: HzIcon? = null, val enabled: Boolean = true)

/**
 * Exclusive choice in a pill well (web `SegmentedControl`, Radix ToggleGroup): the well pads 3 on every side and a
 * raised keycap slides to the selection. Items are 20 / 24 / 30 high with 10 / 12 / 16 padding (sm / md / lg), medium
 * weight, muted until selected or hovered. One Tab stop; arrow keys move focus, Enter or Space selects.
 * [state] renders the thumb hovered or pressed, or the selected item focused.
 */
@Composable
fun HzSegmentedControl(
    options: List<HzSegmentedOption>,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    size: HzSize = HzSize.Md,
    enabled: Boolean = true,
    state: HzControlState? = null,
) {
    val c = HzTheme.colors
    val (itemHeight, pad, step, icon) = when (size) {
        HzSize.Sm -> Quad(20.dp, 10.dp, HzType.xs, 12.dp)
        HzSize.Md -> Quad(24.dp, 12.dp, HzType.sm, 14.dp)
        HzSize.Lg -> Quad(30.dp, 16.dp, HzType.base, 16.dp) // web: h-[30px]
    }
    val roving = remember { HzRovingFocus() }
    val density = LocalDensity.current
    var thumb by remember { mutableStateOf<Pair<Dp, Dp>?>(null) }
    var placed by remember { mutableStateOf(false) }
    val snap = HzTheme.reducedMotion || !placed
    val spec = if (snap) tween<Dp>(0) else tween(HzDesktopTokens.Motion.d3Ms, easing = HzDesktopTokens.Motion.out)
    val thumbX by animateDpAsState(thumb?.first ?: 0.dp, spec, label = "thumb-x")
    val thumbW by animateDpAsState(thumb?.second ?: 0.dp, spec, label = "thumb-w")
    Box(
        modifier
            .testTag(HzTags.Tray)
            .hzWell(CircleShape)
            .padding(3.dp), // web: p-[3px]
    ) {
        if (thumb != null) {
            val thumbShadow = if (state == HzControlState.Pressed) HzTheme.shadows.keyDown else HzTheme.shadows.key
            val thumbFill = if (state == HzControlState.Pressed) SolidColor(c.keyDown) else HzTheme.gradients.key.brush()
            Box(
                Modifier
                    .offset(x = thumbX)
                    .size(thumbW, itemHeight)
                    .hzOpacity(if (enabled) 1f else 0.45f)
                    .hzDepth(thumbShadow, CircleShape, thumbFill, if (state == HzControlState.Hover) c.hover else null),
            )
            SideEffect { placed = true }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            for (o in options) {
                val selected = o.value == value
                val itemEnabled = enabled && o.enabled
                val source = remember { MutableInteractionSource() }
                val look = hzLook(source, if (state == HzControlState.Focused && selected) state else null, itemEnabled)
                val fg = if (selected || look.hovered) c.fg else c.fgMuted
                Row(
                    Modifier
                        .testTag(HzTags.Key)
                        .then(
                            if (selected) {
                                Modifier.onGloballyPositioned {
                                    with(density) { thumb = it.positionInParent().x.toDp() to it.size.width.toDp() }
                                }
                            } else {
                                Modifier
                            },
                        )
                        .hzOpacity(if (itemEnabled) 1f else 0.45f)
                        .hzFocusRing(look.focused, CircleShape, c.focusRing)
                        .height(itemHeight)
                        .hzCursor(if (itemEnabled) HzCursor.Default else HzCursor.NotAllowed)
                        .hzRovingItem(roving, itemEnabled)
                        .clickable(source, indication = null, enabled = itemEnabled, role = Role.RadioButton) { onValueChange(o.value) }
                        .semantics { this.selected = selected }
                        .padding(horizontal = pad),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompositionLocalProvider(LocalHzContentColor provides fg, LocalHzIconSize provides icon) {
                        if (o.icon != null) HzIcon(o.icon, Modifier.testTag(HzTags.Item))
                        HzText(o.label, Modifier.testTag(HzTags.Item), step, fg, HzType.medium, maxLines = 1)
                    }
                }
            }
        }
    }
}

private data class Quad(val a: Dp, val b: Dp, val c: com.horizonloop.desktop.tokens.HzTextStep, val d: Dp)

/** One action of a [HzSplitButton]'s menu (web `SplitMenuItem`). */
@Immutable
class HzSplitMenuItem(val label: String, val shortcut: String? = null, val onSelect: () -> Unit = {})

/**
 * A main action plus a chevron that opens related actions (web `SplitButton`): the main half and a square chevron
 * half (the control height) with their inner corners squared, a 1px divider between them (`on-ink` at 30% on primary,
 * the groove otherwise). The chevron opens a [HzDropdownMenu] aligned to its end. [state] applies to the main half.
 */
@Composable
fun HzSplitButton(
    text: String,
    onClick: () -> Unit,
    menu: List<HzSplitMenuItem>,
    modifier: Modifier = Modifier,
    variant: HzButtonVariant = HzButtonVariant.Primary,
    size: HzSize = HzSize.Md,
    enabled: Boolean = true,
    state: HzControlState? = null,
) {
    val m = hzButtonMetrics(size)
    val r = m.height / 2
    val divider = if (variant == HzButtonVariant.Primary) {
        SolidColor(HzTheme.colors.onInk.copy(alpha = HzTheme.colors.onInk.alpha * 0.3f))
    } else {
        HzTheme.gradients.groove.brush()
    }
    Row(modifier.testTag(HzTags.Tray).height(m.height), verticalAlignment = Alignment.CenterVertically) {
        HzButton(
            text, onClick, Modifier.testTag(HzTags.Key), variant = variant, size = size, enabled = enabled, state = state,
            shape = RoundedCornerShape(topStart = r, bottomStart = r),
        )
        Box(Modifier.width(1.dp).fillMaxHeight().background(divider))
        HzDropdownMenu(
            menu.mapIndexed { i, item -> HzMenuItem.Item("item-$i", item.label, shortcut = item.shortcut, onSelect = item.onSelect) },
            align = HzAlign.End,
            trigger = { toggle ->
                HzButton(
                    null, toggle, Modifier.testTag(HzTags.Key), variant = variant, size = size, enabled = enabled,
                    leading = { HzIcon(HzIcons.ChevronDown) }, square = true,
                    shape = RoundedCornerShape(topEnd = r, bottomEnd = r), contentDescription = "More options",
                )
            },
        )
    }
}
