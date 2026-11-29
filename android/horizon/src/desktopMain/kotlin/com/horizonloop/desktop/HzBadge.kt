package com.horizonloop.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.tokens.HzDesktopColors

/** Web `Badge` sizes: `Sm` 16 high, 8 padding, 10px icons; `Md` 22 high, 10 padding, 12px icons. */
enum class HzBadgeSize { Sm, Md }

/** Web `Badge` variants: a soft tint (default), a solid fill, or a 1px outline. */
enum class HzBadgeVariant { Soft, Solid, Outline }

/** The soft tint of [tone] (web `TONE_TINT`): neutral `hover-2`, ai `ai-2` at 10%. */
fun HzTone.softTint(c: HzDesktopColors): Color = if (this == HzTone.Ai) c.ai2.copy(alpha = 0.1f) else tint(c)

/**
 * Small status label (web `data/Badge.tsx`): a pill, `text-xs` medium, the [tone]'s soft tint by default (solid fill
 * with on-fill text, or an outline in the tone's colour), 4 between [icon] and text. The `ai` tone is reserved for AI
 * UI: its icon takes `ai-2`, its text stays ink.
 */
@Composable
fun HzBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: HzTone = HzTone.Accent,
    variant: HzBadgeVariant = HzBadgeVariant.Soft,
    size: HzBadgeSize = HzBadgeSize.Md,
    icon: HzIcon? = null,
) {
    val c = HzTheme.colors
    val fill: Color? = when (variant) {
        HzBadgeVariant.Soft -> tone.softTint(c)
        HzBadgeVariant.Solid -> tone.fill(c)
        HzBadgeVariant.Outline -> null
    }
    val fg = when (variant) {
        HzBadgeVariant.Soft -> if (tone == HzTone.Ai) c.fg else tone.fg(c)
        HzBadgeVariant.Solid -> if (tone == HzTone.Neutral) c.onInk else c.onFill
        HzBadgeVariant.Outline -> tone.fg(c)
    }
    val border = when (tone) {
        HzTone.Neutral -> c.lineStrong
        else -> tone.hue(c)
    }
    Row(
        modifier
            .testTag(HzTags.Key)
            .height(if (size == HzBadgeSize.Sm) 16.dp else 22.dp)
            .then(if (fill != null) Modifier.background(fill, CircleShape) else Modifier.border(1.dp, border, CircleShape))
            .padding(horizontal = if (size == HzBadgeSize.Sm) 8.dp else 10.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            val iconColor = if (tone == HzTone.Ai && variant != HzBadgeVariant.Solid) c.ai2 else fg
            CompositionLocalProvider(LocalHzContentColor provides iconColor) {
                HzIcon(icon, Modifier.testTag(HzTags.Item), size = if (size == HzBadgeSize.Sm) 10.dp else 12.dp)
            }
        }
        HzText(text, Modifier.testTag(HzTags.Item), HzType.xs, fg, HzType.medium, maxLines = 1)
    }
}
