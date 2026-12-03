package com.horizonloop.core

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified

/** The padding of an inline code chip: a no-break space each side (about the web's 4px at 12–13px). */
private const val CHIP_PAD = '\u00A0'

/**
 * Text with `inline code` spans (web `InlineText`): code runs in [code]; with [chip] they sit on a [chip]-coloured
 * rounded chip ([radius]) with a little room each side (web `rounded-hz-chip bg-hz-hover-2 px-1`), [chipHeight] high
 * and centred on their line (its line box by default); without it they are mono only (footnotes). [glyphs] applies
 * inside the chips, to the text alone.
 */
@Composable
internal fun HzInlineText(
    text: String,
    style: TextStyle,
    code: SpanStyle,
    modifier: Modifier = Modifier,
    chip: Color? = null,
    radius: Dp = 6.dp,
    chipHeight: Dp = Dp.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    glyphs: Modifier = Modifier,
) {
    val runs = remember(text) { hzInlineCode(text) }
    val ranges = ArrayList<IntRange>()
    val annotated: AnnotatedString = buildAnnotatedString {
        for ((run, isCode) in runs) {
            if (!isCode) {
                append(run)
                continue
            }
            val start = length
            if (chip != null) append(CHIP_PAD)
            pushStyle(code)
            append(run)
            pop()
            if (chip != null) append(CHIP_PAD)
            ranges += start until length
        }
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val chips = if (chip == null || ranges.isEmpty()) Modifier else Modifier.drawBehind {
        val l = layout ?: return@drawBehind
        val r = radius.toPx()
        for (range in ranges) {
            if (range.last >= l.layoutInput.text.length) continue
            val first = l.getLineForOffset(range.first)
            val last = l.getLineForOffset(range.last)
            for (line in first..last) {
                val from = if (line == first) range.first else l.getLineStart(line)
                val to = if (line == last) range.last else l.getLineEnd(line, visibleEnd = true) - 1
                if (to < from) continue
                val left = l.getBoundingBox(from).left
                val right = l.getBoundingBox(to).right
                val top = l.getLineTop(line)
                val bottom = l.getLineBottom(line)
                val h = if (chipHeight.isSpecified) chipHeight.toPx() else bottom - top
                val y = (top + bottom - h) / 2
                drawRoundRect(chip, Offset(left, y), Size(right - left, h), CornerRadius(r))
            }
        }
    }
    BasicText(
        annotated,
        modifier.then(chips).then(glyphs),
        style = style,
        maxLines = maxLines,
        softWrap = maxLines != 1,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout = it },
    )
}
