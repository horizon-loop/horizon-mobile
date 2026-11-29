package com.horizonloop.desktop

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.tokens.HzDesktopColors
import com.horizonloop.desktop.tokens.HzDesktopTokens
import kotlin.math.roundToInt

/**
 * Web `Tone` (`lib/tone.ts`): one status vocabulary. [fg] is the tone's text on a plain surface (`TONE_FG`; `Ai`
 * keeps body ink), [hue] the saturated colour (`TONE_TEXT`: glyphs, rings), [fill] the solid fill (`TONE_FILL`;
 * neutral is `ink`), [tint] the soft surface (`TONE_TINT`).
 */
enum class HzTone {
    Neutral, Accent, Success, Warning, Danger, Info, Ai;

    fun fg(c: HzDesktopColors): Color = when (this) {
        Neutral -> c.fgMuted
        Accent -> c.accentFg
        Success -> c.successFg
        Warning -> c.warningFg
        Danger -> c.dangerFg
        Info -> c.infoFg
        Ai -> c.fg
    }

    fun hue(c: HzDesktopColors): Color = when (this) {
        Neutral -> c.fgSubtle
        Accent -> c.accent
        Success -> c.success
        Warning -> c.warning
        Danger -> c.danger
        Info -> c.info
        Ai -> c.ai2
    }

    fun fill(c: HzDesktopColors): Color = when (this) {
        Neutral -> c.ink
        Ai -> c.ai2
        else -> hue(c)
    }

    fun tint(c: HzDesktopColors): Color = when (this) {
        Neutral -> c.hover2
        Accent -> c.accentTint
        Success -> c.successTint
        Warning -> c.warningTint
        Danger -> c.dangerTint
        Info -> c.infoTint
        Ai -> c.ai2.copy(alpha = c.ai2.alpha * 0.10f)
    }

    /** The text on [tint] (`TONE_TINT`'s text colour). */
    fun onTint(c: HzDesktopColors): Color = if (this == Neutral) c.fgMuted else fg(c)
}

/** Web `ProgressBar` `size`: the track height. */
enum class HzProgressSize(val height: Dp) { Xs(2.dp), Sm(4.dp), Md(6.dp) }

/** Web `ProgressBar` `tone`: `Ink` is the quiet default for determinate bars, `Accent` for indeterminate ones. */
enum class HzProgressTone { Ink, Accent, Success, Warning, Danger, Ai }

private fun HzProgressTone.tone() = when (this) {
    HzProgressTone.Ink -> HzTone.Neutral
    HzProgressTone.Accent -> HzTone.Accent
    HzProgressTone.Success -> HzTone.Success
    HzProgressTone.Warning -> HzTone.Warning
    HzProgressTone.Danger -> HzTone.Danger
    HzProgressTone.Ai -> HzTone.Ai
}

/**
 * Determinate or indeterminate bar (web `feedback/Progress.tsx` `ProgressBar`): a `hover-2` pill track of [size]
 * with a [tone] fill. [value] null is indeterminate: a 40% pill sweeping across (1.3 s, at rest at the start under
 * reduced motion). Otherwise the fill is [value] / [max] wide and eases to new values over dur-3. [label] and the
 * percentage ([showValue], determinate only) sit on a `sm` row 6 above the track.
 */
@Composable
fun HzProgressBar(
    value: Float?,
    modifier: Modifier = Modifier,
    max: Float = 100f,
    tone: HzProgressTone? = null,
    size: HzProgressSize = HzProgressSize.Sm,
    label: String? = null,
    showValue: Boolean = true,
    contentDescription: String? = null,
) {
    val c = HzTheme.colors
    val indeterminate = value == null
    val fill = (tone ?: if (indeterminate) HzProgressTone.Accent else HzProgressTone.Ink).tone().fill(c)
    val v = (value ?: 0f).coerceIn(0f, max)
    val fraction = if (max > 0f) v / max else 0f
    val reduced = HzTheme.reducedMotion
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label != null || (showValue && !indeterminate)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (label != null) HzText(label, step = HzType.sm, color = c.fgMuted, maxLines = 1)
                Spacer(Modifier.weight(1f))
                if (showValue && !indeterminate) HzText("${(fraction * 100).roundToInt()}%", step = HzType.sm, color = c.fgSubtle)
            }
        }
        val shown by animateFloatAsState(
            fraction,
            if (reduced) snap() else tween(HzDesktopTokens.Motion.d3Ms, easing = HzDesktopTokens.Motion.out),
            label = "progress",
        )
        val sweep = if (indeterminate && !reduced) {
            val t = rememberInfiniteTransition(label = "indeterminate")
            t.animateFloat(
                0f, 1f,
                infiniteRepeatable(tween(1300, easing = HzDesktopTokens.Motion.inOut), RepeatMode.Restart),
                label = "sweep",
            ).value
        } else {
            null
        }
        val track = c.hover2
        Box(
            Modifier.fillMaxWidth().height(size.height).clip(CircleShape)
                .semantics {
                    if (contentDescription != null) this.contentDescription = contentDescription
                    progressBarRangeInfo = if (indeterminate) ProgressBarRangeInfo.Indeterminate else ProgressBarRangeInfo(v, 0f..max)
                }
                .drawBehind {
                    val r = CornerRadius(this.size.height / 2f)
                    drawRoundRect(track, cornerRadius = r)
                    if (indeterminate) {
                        // web: `w-2/5` translated from -100% to 250% of its own width.
                        val w = this.size.width * 0.4f
                        val x = if (sweep == null) 0f else w * (-1f + 3.5f * sweep)
                        drawRoundRect(fill, Offset(x, 0f), Size(w, this.size.height), r)
                    } else if (shown > 0f) {
                        drawRoundRect(fill, Offset.Zero, Size(this.size.width * shown, this.size.height), r)
                    }
                },
        )
    }
}

/** Web `StatusDot` `status`. */
enum class HzStatus { Idle, Running, Success, Warning, Error, Ai, Syncing }

/**
 * 8px status indicator (web `data/StatusDot.tsx`): idle a quiet `fg-subtle` grey, otherwise the tone's fill. Live
 * statuses (running, ai, syncing) pulse a ring while [pulse]. [label] adds `sm` muted text 6 after it; without one the
 * dot names itself.
 */
@Composable
fun HzStatusDot(status: HzStatus, modifier: Modifier = Modifier, pulse: Boolean = true, label: String? = null) {
    val c = HzTheme.colors
    val tone = when (status) {
        HzStatus.Idle -> HzTone.Neutral
        HzStatus.Running -> HzTone.Accent
        HzStatus.Success -> HzTone.Success
        HzStatus.Warning, HzStatus.Syncing -> HzTone.Warning
        HzStatus.Error -> HzTone.Danger
        HzStatus.Ai -> HzTone.Ai
    }
    val color = if (status == HzStatus.Idle) c.fgSubtle else tone.fill(c)
    val live = pulse && status in setOf(HzStatus.Running, HzStatus.Ai, HzStatus.Syncing)
    Row(
        modifier.semantics { if (label == null) contentDescription = status.name.lowercase() },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.testTag(HzTags.Item).size(8.dp)
                .then(if (live) Modifier.hzRingPulse(if (status == HzStatus.Idle) c.fgSubtle else tone.hue(c), CircleShape) else Modifier)
                .background(color, CircleShape),
        )
        if (label != null) HzText(label, step = HzType.sm, color = c.fgMuted, maxLines = 1)
    }
}

/**
 * Web `hz-animate-ring-pulse`: a ring growing from the edge of [shape] to 6px out while it fades from 45% of
 * [color] (1.6 s, ease-out, forever). At rest (reduced motion) there is no ring, as the 1ms CSS animation ends bare.
 */
fun Modifier.hzRingPulse(color: Color, shape: androidx.compose.ui.graphics.Shape): Modifier = composed {
    if (HzTheme.reducedMotion) return@composed this
    val t = rememberInfiniteTransition(label = "ring")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = HzDesktopTokens.Motion.out), RepeatMode.Restart), label = "ring")
    hzShadow(
        listOf(HzShadowLayerOf(spread = (6f * p).dp, color = color.copy(alpha = color.alpha * 0.45f * (1f - p)))),
        shape,
    )
}

/** An outer, unblurred CSS box-shadow ring of [spread]. */
@Suppress("FunctionName")
internal fun HzShadowLayerOf(spread: Dp, color: Color) =
    com.horizonloop.desktop.tokens.HzShadowLayer(0.dp, 0.dp, 0.dp, spread, color, false)

