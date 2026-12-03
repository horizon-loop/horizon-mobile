package com.horizonloop.desktop

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.tokens.HzDesktopTokens

/** One choice of an [HzRadioGroup] (web `RadioOption`; [state] is the web `Radio` `state` prop, for specimens). */
@Immutable
data class HzRadioOption(
    val value: String,
    val label: String,
    val description: String? = null,
    val enabled: Boolean = true,
    val state: HzControlState? = null,
)

/**
 * Exclusive choice (web `inputs/RadioGroup.tsx`): one radio row per option, stacked 12 apart ([HzOrientation.Vertical])
 * or wrapping 24 across and 12 down ([HzOrientation.Horizontal]).
 *
 * A radio is a 16px circle 1 below the row's top beside its label (md, `fg`) and optional description (sm, `fg-subtle`,
 * 2 under the label), 8 apart. Off it is the well with a `line-strong` hairline, on the ink fill with a 6px `on-ink`
 * dot that springs in over 180ms; hover (circle or label) darkens the off well 12% toward `fg` and brightens the ink
 * fill 10%, press scales the circle to 90%, keyboard focus rings it, as [HzCheckbox].
 *
 * The group is one Tab stop; the arrow keys move between the enabled radios and select the one they land on (Radix),
 * Space selects the focused one. [enabled] false (or an option's own `enabled`) fades it to 45% with the
 * not-allowed cursor.
 */
@Composable
fun HzRadioGroup(
    options: List<HzRadioOption>,
    value: String?,
    onValueChange: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    orientation: HzOrientation = HzOrientation.Vertical,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val roving = remember { HzRovingFocus() }
    val arrows = remember { ArrowMove() }
    val select by rememberUpdatedState(onValueChange)
    val group = modifier.semantics { if (contentDescription != null) this.contentDescription = contentDescription }
    val rows: @Composable () -> Unit = {
        options.forEach { o ->
            HzRadio(
                o, selected = o.value == value, enabled = enabled && o.enabled, roving = roving, arrows = arrows,
                onSelect = select?.let { { it(o.value) } },
            )
        }
    }
    if (orientation == HzOrientation.Horizontal) {
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            group,
            horizontalArrangement = Arrangement.spacedBy(HzDesktopTokens.Space.s24),
            verticalArrangement = Arrangement.spacedBy(HzDesktopTokens.Space.s12),
        ) { rows() }
    } else {
        Column(group, verticalArrangement = Arrangement.spacedBy(HzDesktopTokens.Space.s12)) { rows() }
    }
}

/** Set by an arrow key press inside the group, taken by the radio that gets focus next (Radix selects on arrows). */
private class ArrowMove {
    var pending = false
}

private val ARROWS = setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight, Key.MoveHome, Key.MoveEnd)

@Composable
private fun HzRadio(
    option: HzRadioOption,
    selected: Boolean,
    enabled: Boolean,
    roving: HzRovingFocus,
    arrows: ArrowMove,
    onSelect: (() -> Unit)?,
) {
    val source = remember { MutableInteractionSource() }
    val look = hzLook(source, option.state, enabled)
    val c = HzTheme.colors
    val snap = HzTheme.reducedMotion || option.state != null
    val interactive = enabled && onSelect != null
    val choose = rememberUpdatedState { if (!selected) onSelect?.invoke() }

    val offFill by animateColorAsState(
        if (look.hovered && !selected) hzChoiceHoverWell() else c.well, hzChoiceSpec(snap), label = "hz-radio-fill",
    )
    val scale by animateFloatAsState(if (look.pressed) HzChoice.PRESSED else 1f, hzChoiceSpec(snap), label = "hz-radio-scale")
    val brightness by animateFloatAsState(if (look.hovered && selected) HzChoice.BRIGHTER else 1f, hzChoiceSpec(snap), label = "hz-radio-lift")
    // Web: the indicator's `scale-0` → `scale-100`, 180ms on the spring ease.
    val dot by animateFloatAsState(
        if (selected) 1f else 0f,
        if (snap) tween(0) else tween(HzDesktopTokens.Motion.d2Ms, easing = HzDesktopTokens.Motion.spring),
        label = "hz-radio-dot",
    )

    Row(
        Modifier
            .hzOpacity(if (enabled) 1f else HzChoice.DISABLED)
            .then(if (enabled) Modifier else Modifier.hzCursor(HzCursor.NotAllowed)),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .padding(top = 1.dp) // web: mt-px
                .size(HzChoice.BOX)
                .hzScale(scale)
                .hzBrightness(brightness)
                .hzFocusRing(look.focused, CircleShape, c.focusRing)
                .then(
                    if (selected) Modifier.hzDepth(HzTheme.shadows.fill, CircleShape, HzTheme.gradients.ink)
                    else Modifier.hzDepth(hzChoiceOffShadow(), CircleShape, offFill),
                )
                .onPreviewKeyEvent { e ->
                    if (e.type == KeyEventType.KeyDown && e.key in ARROWS) arrows.pending = true
                    false
                }
                .hzRovingItem(roving, enabled)
                .onFocusChanged { if (it.isFocused && arrows.pending) { arrows.pending = false; choose.value() } }
                .selectable(selected, source, null, enabled = interactive, role = Role.RadioButton) { choose.value() }
                .semantics { contentDescription = option.label }
                .testTag(HzTags.Key),
            contentAlignment = Alignment.Center,
        ) {
            if (dot > 0f) Box(Modifier.size(6.dp).hzScale(dot).background(c.onInk, CircleShape))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            HzText(
                option.label,
                Modifier
                    .then(if (enabled) Modifier.hzCursor(HzCursor.Pointer) else Modifier)
                    .hzChoiceLabel(source, interactive) { choose.value() }
                    .testTag(HzTags.Item),
                HzType.md, c.fg,
            )
            if (!option.description.isNullOrEmpty()) {
                HzText(option.description, Modifier.testTag(HzTags.Item), HzType.sm, c.fgSubtle)
            }
        }
    }
}
