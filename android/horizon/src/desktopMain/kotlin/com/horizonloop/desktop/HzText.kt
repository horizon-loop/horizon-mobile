package com.horizonloop.desktop

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.FontHinting
import androidx.compose.ui.text.FontRasterizationSettings
import androidx.compose.ui.text.FontSmoothing
import androidx.compose.ui.text.PlatformParagraphStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import com.horizonloop.desktop.tokens.HzDesktopTokens
import com.horizonloop.desktop.tokens.HzTextStep

/** Shorthands for the type tokens. */
object HzType {
    val xs: HzTextStep get() = HzDesktopTokens.Type.xs
    val sm: HzTextStep get() = HzDesktopTokens.Type.sm
    val base: HzTextStep get() = HzDesktopTokens.Type.base
    val md: HzTextStep get() = HzDesktopTokens.Type.md
    val lg: HzTextStep get() = HzDesktopTokens.Type.lg
    val xl: HzTextStep get() = HzDesktopTokens.Type.xl
    val xxl: HzTextStep get() = HzDesktopTokens.Type.xxl
    val regular: FontWeight get() = HzDesktopTokens.Type.Weight.regular
    val medium: FontWeight get() = HzDesktopTokens.Type.Weight.medium
    val semibold: FontWeight get() = HzDesktopTokens.Type.Weight.semibold
}

/**
 * The text style of a type step: Inter (or JetBrains Mono), the step's size and line height with CSS half-leading
 * (the line box is centred, never trimmed). No font features: the root asks for `cv11` and `ss01`, but the web's
 * bundled Inter Variable subset does not carry them, so the web renders Inter's default glyphs.
 */
@Stable
fun hzTextStyle(
    step: HzTextStep,
    weight: FontWeight = HzType.regular,
    color: Color = Color.Unspecified,
    mono: Boolean = false,
    tracking: TextUnit = TextUnit.Unspecified,
    align: TextAlign = TextAlign.Unspecified,
): TextStyle = TextStyle(
    color = color,
    fontSize = step.size,
    lineHeight = step.lineHeight,
    fontWeight = weight,
    fontFamily = if (mono) HzDesktopFonts.jetBrainsMono else HzDesktopFonts.inter,
    letterSpacing = tracking,
    textAlign = align,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    platformStyle = HzRasterization,
)

/**
 * Chrome's text on macOS with the web root's `-webkit-font-smoothing: antialiased`: grayscale anti-aliasing, no
 * hinting, subpixel glyph positions.
 */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private val HzRasterization = PlatformTextStyle(
    null,
    PlatformParagraphStyle(FontRasterizationSettings(FontSmoothing.AntiAlias, FontHinting.None, true, false)),
)

/**
 * Text on a desktop type step, in the current content colour unless [color] is given. [tabular] sets tabular figures
 * (web `hz-tabular`).
 */
@Composable
fun HzText(
    text: String,
    modifier: Modifier = Modifier,
    step: HzTextStep = HzType.base,
    color: Color = LocalHzContentColor.current,
    weight: FontWeight = HzType.regular,
    mono: Boolean = false,
    tracking: TextUnit = TextUnit.Unspecified,
    align: TextAlign = TextAlign.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    tabular: Boolean = false,
) {
    val line = remember { FloatArray(1) }
    val style = hzTextStyle(step, weight, color, mono, tracking, align)
    BasicText(
        text,
        if (maxLines == 1) modifier.hzNearestWidth(line) else modifier,
        style = if (tabular) style.copy(fontFeatureSettings = "tnum") else style,
        maxLines = maxLines,
        softWrap = maxLines != 1,
        overflow = overflow,
        onTextLayout = { if (it.lineCount == 1) line[0] = it.getLineRight(0) - it.getLineLeft(0) },
    )
}

/**
 * A one-line text box as wide as its line rounded to the nearest pixel, not up: Compose sizes text to the next whole
 * pixel, which pushes every following element right, where the browser lays text out at its fractional width. Only
 * applies while the box is free to size itself (no fixed width) and nothing is cut.
 */
private fun Modifier.hzNearestWidth(line: FloatArray): Modifier = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val exact = line[0]
    val nearest = kotlin.math.round(exact).toInt()
    val w = if (exact > 0f && nearest < p.width && p.width - exact < 1f) nearest.coerceAtLeast(constraints.minWidth) else p.width
    layout(w, p.height) { p.place(0, 0) }
}

/** [HzText] for styled runs. */
@Composable
fun HzText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    step: HzTextStep = HzType.base,
    color: Color = LocalHzContentColor.current,
    weight: FontWeight = HzType.regular,
    mono: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(
        text, modifier,
        style = hzTextStyle(step, weight, color, mono),
        maxLines = maxLines,
        softWrap = maxLines != 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** `hz-caps`: xs JetBrains Mono, uppercase, 0.12em tracking, medium, subtle unless [color] is given. */
@Composable
fun HzCaps(text: String, modifier: Modifier = Modifier, color: Color = HzTheme.colors.fgSubtle) {
    HzText(
        text.uppercase(), modifier, HzType.xs, color,
        weight = HzDesktopTokens.Type.Weight.caps,
        mono = true,
        tracking = HzDesktopTokens.Type.Tracking.caps,
        maxLines = 1,
    )
}
