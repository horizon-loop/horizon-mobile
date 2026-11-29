package com.horizonloop.mobile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.horizonloop.mobile.tokens.HzDepth
import com.horizonloop.mobile.tokens.HzTokens

enum class HzButtonVariant { Primary, Secondary, Ghost, Danger, Accent, Ai }

/** Button heights: 52 regular, 36 small (Compose widens the touch target of the small one to 48). */
enum class HzButtonSize(val height: Dp, val padding: Dp, val gap: Dp) {
    Regular(HzTokens.Size.button, HzTokens.Space.xxl, HzTokens.Space.sm),
    Small(HzTokens.Size.buttonSmall, HzTokens.Space.lg, 6.dp),
}

/** Test tags shared by the components, used by the padding audits: a container is `hz-tray`, its items `hz-key`. */
object HzTags {
    const val Tray = "hz-tray"
    const val Key = "hz-key"
    const val Label = "hz-label"
}

@Composable
internal fun HzButtonVariant.depth(): HzDepth? = with(HzTheme.depths) {
    when (this@depth) {
        HzButtonVariant.Primary -> ink
        HzButtonVariant.Secondary -> raised
        HzButtonVariant.Ghost -> null
        HzButtonVariant.Danger -> danger
        HzButtonVariant.Accent -> accent
        HzButtonVariant.Ai -> ai
    }
}

@Composable
internal fun HzButtonVariant.contentColor(): Color = with(HzTheme.colors) {
    when (this@contentColor) {
        HzButtonVariant.Primary -> onInk
        HzButtonVariant.Secondary, HzButtonVariant.Ghost -> fg
        HzButtonVariant.Danger, HzButtonVariant.Accent, HzButtonVariant.Ai -> accentFg
    }
}

/**
 * A pill button. Width hugs its label unless [modifier] sizes it (`fillMaxWidth()`, `weight(1f)`); the label stays
 * centred with [contentPadding] on both sides.
 */
@Composable
fun HzButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: HzButtonVariant = HzButtonVariant.Primary,
    size: HzButtonSize = HzButtonSize.Regular,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    contentPadding: Dp = size.padding,
) {
    val depth = variant.depth()
    val textStyle: TextStyle = if (size == HzButtonSize.Regular) HzType.headline else HzType.buttonSmall
    Row(
        modifier = modifier
            .height(size.height)
            .hzClickable(CircleShape, enabled = enabled, onClick = onClick)
            .then(if (depth != null) Modifier.hzDepth(depth, CircleShape) else Modifier)
            .padding(horizontal = contentPadding),
        horizontalArrangement = Arrangement.spacedBy(size.gap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalHzContentColor provides variant.contentColor()) {
            if (leadingIcon != null) HzIcon(leadingIcon, Modifier.testTag(HzTags.Label), size = HzTokens.Size.iconSmall)
            HzText(text, Modifier.testTag(HzTags.Label), style = textStyle, maxLines = 1)
        }
    }
}

/** A 44pt round icon button: ghost, or raised when [on]. */
@Composable
fun HzIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    on: Boolean = false,
    enabled: Boolean = true,
    iconSize: Dp = HzTokens.Size.icon,
    tint: Color = HzTheme.colors.fg,
) {
    Box(
        modifier = modifier
            .size(HzTokens.Size.iconButton)
            .semantics { this.contentDescription = contentDescription }
            .hzClickable(CircleShape, enabled = enabled, role = Role.Button, onClick = onClick)
            .then(if (on) Modifier.hzDepth(HzTheme.depths.raised, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        HzIcon(icon, size = iconSize, tint = tint)
    }
}
