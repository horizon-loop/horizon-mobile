package com.horizonloop.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.horizonloop.desktop.tokens.HzTextStep

/** Web `Counter` tones: `Neutral` is the soft tint, `Accent` and `Danger` solid fills. */
enum class HzCounterTone { Neutral, Accent, Danger }

/** The counter's text: `text-[10px] leading-none font-semibold hz-tabular`. */
internal val HzCounterText = HzTextStep(10.sp, 10.sp)

/**
 * Compact count bubble for tabs, lists and notifications (web `data/Counter.tsx`): a 16 high pill at least 16 wide,
 * 4 padding, 10px semibold tabular figures. Counts above [max] read `<max>+`.
 */
@Composable
fun HzCounter(
    count: Int,
    modifier: Modifier = Modifier,
    max: Int = 99,
    tone: HzCounterTone = HzCounterTone.Neutral,
) = HzCounterBubble(count, modifier, max, tone, 16.dp, 4.dp)

/** [HzCounter] at [edge] high and at least [edge] wide with [pad] padding (the dock bar badge: 14 and 2). */
@Composable
internal fun HzCounterBubble(
    count: Int,
    modifier: Modifier,
    max: Int,
    tone: HzCounterTone,
    edge: androidx.compose.ui.unit.Dp,
    pad: androidx.compose.ui.unit.Dp,
) {
    val c = HzTheme.colors
    val (bg: Color, fg: Color) = when (tone) {
        HzCounterTone.Neutral -> c.hover2 to c.fgMuted
        HzCounterTone.Accent -> c.accent to c.onFill
        HzCounterTone.Danger -> c.danger to c.onFill
    }
    Box(
        modifier
            .height(edge)
            .defaultMinSize(minWidth = edge)
            .background(bg, CircleShape)
            .padding(horizontal = pad),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            if (count > max) "$max+" else count.toString(),
            Modifier.testTag(HzTags.Item),
            style = hzTextStyle(HzCounterText, HzType.semibold, fg).copy(fontFeatureSettings = "tnum"),
            maxLines = 1,
            softWrap = false,
        )
    }
}
