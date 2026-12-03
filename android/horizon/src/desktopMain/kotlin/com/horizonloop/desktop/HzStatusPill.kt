package com.horizonloop.desktop

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.horizonloop.desktop.tokens.HzDesktopTokens
import com.horizonloop.desktop.tokens.HzTextStep

/** Web `StatusPill` `status`. */
enum class HzStatusPillStatus { Ok, Syncing, Warning, Error, Ai, Idle }

/**
 * Keycap status readout (web `data/StatusPill.tsx`): a 34 high `hz-key` pill (12 / 16 padding, 10 gap) holding the
 * status glyph (16, stroke 1.8: ok `Success`, syncing `Synced` turning every 2.4 s (at rest under reduced motion) and
 * warning `Warning` in `warning`, error `Error` in `danger`, ai `Sparkles` in `ai-2`, idle `Circle` in `fg-subtle`)
 * and "[label] · [detail]" in `hz-caps` at 12.5 with 0.14em tracking, muted (`Ai`: shimmering).
 */
@Composable
fun HzStatusPill(status: HzStatusPillStatus, modifier: Modifier = Modifier, label: String? = null, detail: String? = null) {
    val c = HzTheme.colors
    val (icon, color) = when (status) {
        HzStatusPillStatus.Ok -> HzIcons.Success to c.success
        HzStatusPillStatus.Syncing -> HzIcons.Synced to c.warning
        HzStatusPillStatus.Warning -> HzIcons.Warning to c.warning
        HzStatusPillStatus.Error -> HzIcons.Error to c.danger
        HzStatusPillStatus.Ai -> HzIcons.Sparkles to c.ai2
        HzStatusPillStatus.Idle -> HzIcons.Circle to c.fgSubtle
    }
    val angle = if (status != HzStatusPillStatus.Syncing || HzTheme.reducedMotion) {
        0f
    } else {
        val t = rememberInfiniteTransition("hz-status-pill")
        t.animateFloat(0f, 360f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), "angle").value
    }
    val text = (label.orEmpty() + (detail?.let { " · $it" } ?: "")).uppercase()
    Row(
        modifier.height(34.dp).hzDepth(HzTheme.shadows.key, CircleShape, HzTheme.gradients.key)
            .semantics(mergeDescendants = true) { contentDescription = text }
            .padding(start = 12.dp, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HzIcon(icon, Modifier.rotate(angle), 16.dp, color, strokeWidth = 1.8f)
        val step = HzTextStep(12.5.sp, 16.sp)
        // Skia spaces letters half before and half after each glyph, Chrome all after: shift the run back by half.
        val shift = Modifier.offset(x = (-12.5 * 0.14 / 2).dp)
        if (status == HzStatusPillStatus.Ai) {
            HzAiShimmerText(text, shift, step, HzDesktopTokens.Type.Weight.caps, mono = true, tracking = 0.14.em)
        } else {
            HzText(text, shift, step, c.fgMuted, HzDesktopTokens.Type.Weight.caps, mono = true, tracking = 0.14.em, maxLines = 1)
        }
    }
}
