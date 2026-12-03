package com.horizonloop.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.horizonloop.desktop.tokens.HzDesktopColors
import com.horizonloop.desktop.tokens.HzTextStep

/** Web `TerminalTone`. */
enum class HzTerminalTone {
    Default, Muted, Success, Warning, Danger, Info, Accent;

    internal fun color(c: HzDesktopColors): Color = when (this) {
        Default -> c.fg
        Muted -> c.fgMuted
        Success -> c.successFg
        Warning -> c.warningFg
        Danger -> c.dangerFg
        Info -> c.infoFg
        Accent -> c.accentFg
    }
}

/** One line of terminal output (web `TerminalLine`): [prompt] shows the prompt glyph and working directory first. */
data class HzTerminalLine(val text: String, val tone: HzTerminalTone = HzTerminalTone.Default, val prompt: Boolean = false)

/**
 * A terminal pane (web `shell/Terminal.tsx`): `inset` background, JetBrains Mono `sm` on 20px lines, 12 side and 8
 * vertical padding, output wrapping at word boundaries (long words break). Each line takes its tone's colour; prompt
 * lines start with [prompt] (`fg-muted`) and the [cwd] (`accent-fg`), 8 apart. Scrolls vertically.
 */
@Composable
fun HzTerminal(
    lines: List<HzTerminalLine>,
    modifier: Modifier = Modifier,
    prompt: String = "❯",
    cwd: String? = null,
) {
    val c = HzTheme.colors
    val step = HzTextStep(12.sp, 20.sp)
    Column(
        modifier.background(c.inset).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { contentDescription = "Terminal output" },
    ) {
        for (line in lines) {
            Row(Modifier.fillMaxWidth().heightIn(min = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (line.prompt) {
                    val promptStyle = hzTextStyle(step, color = c.fgMuted, mono = true)
                    BasicText(prompt, Modifier.hzWebBaseline(promptStyle), style = promptStyle, maxLines = 1)
                    if (cwd != null) {
                        val cwdStyle = hzTextStyle(step, color = c.accentFg, mono = true)
                        BasicText(cwd, Modifier.hzWebBaseline(cwdStyle), style = cwdStyle, maxLines = 1)
                    }
                }
                if (line.text.isNotEmpty()) {
                    val style = hzTextStyle(step, color = line.tone.color(c), mono = true)
                    BasicText(line.text, Modifier.weight(1f, fill = false).hzWebBaseline(style), style = style)
                }
            }
        }
    }
}

/** One segment of an [HzPathBar] (web `PathBarSegment`): a file [kind] icon (14px) or an [icon]. */
data class HzPathSegment(val label: String, val kind: HzFileKind? = null, val icon: HzIcon? = null)

/**
 * The code location above the editor (web `shell/PathBar.tsx`): 28 high between `line-soft` hairlines, 16 side
 * padding, `sm` `fg-muted` segments 6 apart split by 12px `fg-subtle` chevrons; the last segment, the current
 * location, is `fg`. Not interactive.
 */
@Composable
fun HzPathBar(segments: List<HzPathSegment>, modifier: Modifier = Modifier) {
    val c = HzTheme.colors
    val hairline = c.lineSoft
    Row(
        modifier.fillMaxWidth().height(28.dp)
            .drawBehind {
                val w = 1.dp.toPx()
                drawRect(hairline, Offset.Zero, Size(size.width, w))
                drawRect(hairline, Offset(0f, size.height - w), Size(size.width, w))
            }
            .padding(horizontal = 16.dp)
            .semantics { contentDescription = "Code path" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        segments.forEachIndexed { i, s ->
            val last = i == segments.lastIndex
            val fg = if (last) c.fg else c.fgMuted
            if (i > 0) HzIcon(HzIcons.ChevronRight, size = 12.dp, color = c.fgSubtle)
            when {
                s.icon != null -> HzIcon(s.icon, size = 14.dp, color = fg)
                s.kind != null -> HzFileIcon(s.kind, size = 14.dp)
            }
            HzText(s.label, step = HzType.sm, color = fg, maxLines = 1)
        }
    }
}
