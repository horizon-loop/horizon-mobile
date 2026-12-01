package com.horizonloop.desktop

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.horizonloop.core.hzSwitchGrip
import com.horizonloop.desktop.tokens.HzDesktopTokens

/** Web `Switch` sizes: `Sm` a 28 x 16 track with a 16 x 12 key, `Md` 36 x 20 with a 20 x 16 key ([thumb] is its height). */
enum class HzSwitchSize(internal val width: Dp, internal val height: Dp, internal val thumb: Dp) {
    Sm(28.dp, 16.dp, 12.dp),
    Md(36.dp, 20.dp, 16.dp),
    ;

    /** The pill key is 4 wider than tall. */
    internal val thumbWidth: Dp get() = thumb + 4.dp
}

/**
 * An on/off switch (web `inputs/Switch.tsx`, E2 "grip key, oval"): a pill track padded 2 around a pill key 4 wider
 * than tall (`bg-hz-thumb`, `shadow-hz-thumb`) with two grip ridges, that slides to the end on the 260ms spring, beside
 * an optional [label] (md, `fg`), 8 apart and centred.
 *
 * Off, the track is the well with a `line-strong` hairline; on it is the raised accent fill of the accent button
 * (`bg-hz-accent-fill`, `shadow-hz-fill`). Hover (track or label) darkens the off well 12% toward `fg` and brightens
 * the on track 10%; press scales the track to 90%.
 * Keyboard focus rings the track; [state] renders hover, pressed or focused statically.
 *
 * Clicking the track or the label, Space or Enter while focused, calls [onCheckedChange] with the opposite value.
 * Disabled fades the row to 45% with the not-allowed cursor. [contentDescription] names a switch without a label
 * (web `aria-label`).
 */
@Composable
fun HzSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    label: String? = null,
    size: HzSwitchSize = HzSwitchSize.Md,
    enabled: Boolean = true,
    state: HzControlState? = null,
    contentDescription: String? = null,
) {
    val source = remember { MutableInteractionSource() }
    val look = hzLook(source, state, enabled)
    val c = HzTheme.colors
    val snap = HzTheme.reducedMotion || state != null
    val toggle = rememberUpdatedState { onCheckedChange?.invoke(!checked) }
    val interactive = enabled && onCheckedChange != null

    val offFill by animateColorAsState(
        if (look.hovered && !checked) hzChoiceHoverWell() else c.well, hzChoiceSpec(snap), label = "hz-switch-fill",
    )
    val scale by animateFloatAsState(if (look.pressed) HzChoice.PRESSED else 1f, hzChoiceSpec(snap), label = "hz-switch-scale")
    val brightness by animateFloatAsState(if (look.hovered && checked) HzChoice.BRIGHTER else 1f, hzChoiceSpec(snap), label = "hz-switch-lift")
    val travel = size.width - 4.dp - size.thumbWidth // web: translate-x-3 (md), translate-x-2 (sm)
    val slide by animateDpAsState(
        if (checked) travel else 0.dp,
        if (HzTheme.reducedMotion) tween(0) else tween(HzDesktopTokens.Motion.d3Ms, easing = HzDesktopTokens.Motion.spring),
        label = "hz-switch-thumb",
    )

    Row(
        modifier
            .hzOpacity(if (enabled) 1f else HzChoice.DISABLED)
            .then(if (enabled) Modifier else Modifier.hzCursor(HzCursor.NotAllowed)),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(size.width, size.height)
                .hzScale(scale)
                .hzBrightness(brightness)
                .hzFocusRing(look.focused, CircleShape, c.focusRing)
                .then(
                    if (checked) {
                        Modifier.hzDepth(HzTheme.shadows.fill, CircleShape, HzTheme.gradients.accent)
                    } else {
                        Modifier.hzDepth(hzChoiceOffShadow(), CircleShape, offFill)
                    },
                )
                .toggleable(
                    value = checked,
                    interactionSource = source,
                    indication = null,
                    enabled = interactive,
                    role = Role.Switch,
                    onValueChange = { toggle.value() },
                )
                .semantics { (label ?: contentDescription)?.let { this.contentDescription = it } }
                .testTag(HzTags.Tray)
                .padding(2.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .offset(x = slide)
                    .size(size.thumbWidth, size.thumb)
                    .hzDepth(HzTheme.shadows.thumb, CircleShape, HzTheme.gradients.thumb)
                    .hzSwitchGrip()
                    .testTag(HzTags.Key),
            )
        }
        if (label != null) {
            HzText(
                label,
                Modifier
                    .then(if (enabled) Modifier.hzCursor(HzCursor.Pointer) else Modifier)
                    .hzChoiceLabel(source, interactive) { toggle.value() },
                HzType.md, c.fg,
            )
        }
    }
}
