package com.horizonloop.mobile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt
import com.horizonloop.mobile.tokens.HzTokens

/** Text in a Horizon type style; colour defaults to the current content colour. */
@Composable
fun HzText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalHzTextStyle.current,
    color: Color = Color.Unspecified,
    textAlign: TextAlign = TextAlign.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    HzText(AnnotatedString(text), modifier, style, color, textAlign, maxLines, overflow)
}

@Composable
fun HzText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalHzTextStyle.current,
    color: Color = Color.Unspecified,
    textAlign: TextAlign = TextAlign.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    val resolved = when {
        color.isSpecified -> color
        style.color.isSpecified -> style.color
        else -> LocalHzContentColor.current
    }
    // Android keeps the first line's ascent and the last line's descent at the font's own height (Geist: 1.3 em)
    // when the line height is smaller (32/38, 14/16, 11/13, 17/22 …). CSS lets the glyphs overflow the line box
    // instead, so trim the excess evenly from top and bottom: the box is n × line height, glyphs centred in it.
    // iOS (Skia) lays the box out that way already.
    val excess = with(LocalDensity.current) {
        val sized = style.fontSize.isSp && style.lineHeight.isSp
        if (hzTextKeepsFontHeight && sized) style.fontSize.toPx() * GeistLineHeightEm - style.lineHeight.toPx() else 0f
    }
    val trim = if (excess > 0.5f) {
        Modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val cut = excess.roundToInt()
            layout(placeable.width, (placeable.height - cut).coerceAtLeast(0)) { placeable.place(0, -(cut / 2)) }
        }
    } else {
        Modifier
    }
    BasicText(
        text = text,
        modifier = modifier.then(trim),
        style = style.merge(color = resolved, textAlign = textAlign),
        overflow = overflow,
        softWrap = maxLines != 1,
        maxLines = maxLines,
    )
}

/** Geist and Geist Mono content height (hhea / typo ascent 1005 + descent 295 per 1000 units). */
private const val GeistLineHeightEm = 1.3f

/** Mono caps label above a group: 24 above, 8 below, 4 in from the group's edge. */
@Composable
fun HzSectionLabel(text: String, modifier: Modifier = Modifier, top: Dp = HzTokens.Space.labelTop) {
    HzText(
        text = text.uppercase(),
        modifier = modifier
            .padding(start = HzTokens.Space.xs, end = HzTokens.Space.xs, top = top, bottom = HzTokens.Space.labelBottom)
            .semantics { heading() },
        style = HzType.sectionLabel,
        color = HzTheme.colors.muted,
        maxLines = 1,
    )
}

/** The large title header of a tab screen, with an optional muted summary line. */
@Composable
fun HzLargeTitle(title: String, modifier: Modifier = Modifier, subtitle: String? = null, top: Dp = HzTokens.Space.xs) {
    Column(modifier) {
        HzText(
            text = title,
            modifier = Modifier.padding(top = top, bottom = 4.dp).semantics { heading() },
            style = HzType.largeTitle,
            maxLines = 1,
        )
        if (subtitle != null) {
            HzText(
                text = subtitle,
                modifier = Modifier.padding(bottom = HzTokens.Space.lg),
                style = HzType.subhead,
                color = HzTheme.colors.muted,
            )
        }
    }
}
