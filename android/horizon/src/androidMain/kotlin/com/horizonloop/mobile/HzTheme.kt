package com.horizonloop.mobile

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.text.style.LineHeightStyle
import com.horizonloop.mobile.tokens.HzColors
import com.horizonloop.mobile.tokens.HzDepths
import com.horizonloop.mobile.tokens.HzFontFamily
import com.horizonloop.mobile.tokens.HzTokens
import com.horizonloop.mobile.tokens.HzTypeStyle

/**
 * Geist, bundled from `ios/Sources/HorizonMobile/Fonts` (see the `geistFonts` task). No system fallback: a missing
 * file fails the build.
 */
val GeistSans = FontFamily(
    Font(R.font.geist_regular, FontWeight.Normal),
    Font(R.font.geist_medium, FontWeight.Medium),
    Font(R.font.geist_semibold, FontWeight.SemiBold),
    Font(R.font.geist_bold, FontWeight.Bold),
)

val GeistMono = FontFamily(
    Font(R.font.geist_mono_regular, FontWeight.Normal),
    Font(R.font.geist_mono_medium, FontWeight.Medium),
)

/**
 * A type token as a Compose [TextStyle]. Line height is distributed evenly above and below the glyphs (CSS half
 * leading), font padding is off, sizes are `sp` so they follow the user's font scale. Uppercase tokens are applied
 * by [HzText].
 */
fun HzTypeStyle.toTextStyle(): TextStyle = TextStyle(
    fontFamily = if (family == HzFontFamily.Mono) GeistMono else GeistSans,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeight,
    letterSpacing = tracking,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    // Linear, sub-pixel positioned glyphs: fractional advances like the design's browser rendering, so lines wrap
    // where the references wrap.
    textMotion = TextMotion.Animated,
    // Greedy breaking at normal strictness, as browsers do (Compose's default balances paragraphs and will not
    // break after the hyphen of "30-day").
    lineBreak = LineBreak.Simple,
)

/** The Horizon type scale as Compose text styles (one per type token). */
object HzType {
    val largeTitle = HzTokens.Type.largeTitle.toTextStyle()
    val title = HzTokens.Type.title.toTextStyle()
    val navTitle = HzTokens.Type.navTitle.toTextStyle()
    val navTitleStacked = HzTokens.Type.navTitleStacked.toTextStyle()
    val navSubtitle = HzTokens.Type.navSubtitle.toTextStyle()
    val headline = HzTokens.Type.headline.toTextStyle()
    val body = HzTokens.Type.body.toTextStyle()
    val bodyStrong = HzTokens.Type.bodyStrong.toTextStyle()
    val subhead = HzTokens.Type.subhead.toTextStyle()
    val subheadStrong = HzTokens.Type.subheadStrong.toTextStyle()
    val footnote = HzTokens.Type.footnote.toTextStyle()
    val chip = HzTokens.Type.chip.toTextStyle()
    val buttonSmall = HzTokens.Type.buttonSmall.toTextStyle()
    val caption = HzTokens.Type.caption.toTextStyle()
    val tab = HzTokens.Type.tab.toTextStyle()
    val badge = HzTokens.Type.badge.toTextStyle()
    val sectionLabel = HzTokens.Type.sectionLabel.toTextStyle()
    val code = HzTokens.Type.code.toTextStyle()
    val codeLarge = HzTokens.Type.codeLarge.toTextStyle()
}

val LocalHzColors = staticCompositionLocalOf { HzTokens.darkColors }
val LocalHzDepths = staticCompositionLocalOf { HzTokens.darkDepths }
val LocalHzDark = staticCompositionLocalOf { true }

/** Colour for text and icons that do not set one: components set it for their content (muted, on-ink, …). */
val LocalHzContentColor = compositionLocalOf { Color.Unspecified }

/** Text style for [HzText] calls that do not set one. */
val LocalHzTextStyle = compositionLocalOf { HzType.body }

/** Read the current Horizon theme. */
object HzTheme {
    val colors: HzColors
        @Composable @ReadOnlyComposable get() = LocalHzColors.current
    val depths: HzDepths
        @Composable @ReadOnlyComposable get() = LocalHzDepths.current
    val isDark: Boolean
        @Composable @ReadOnlyComposable get() = LocalHzDark.current
    val type: HzType get() = HzType
}

/**
 * Horizon theme: dark or light palette and depth recipes, Geist body text in `fg`, and Horizon press feedback
 * (scale 0.97, no ripple) as the default [LocalIndication].
 */
@Composable
fun HzTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (dark) HzTokens.darkColors else HzTokens.lightColors
    CompositionLocalProvider(
        LocalHzDark provides dark,
        LocalHzColors provides colors,
        LocalHzDepths provides if (dark) HzTokens.darkDepths else HzTokens.lightDepths,
        LocalHzContentColor provides colors.fg,
        LocalHzTextStyle provides HzType.body,
        LocalIndication provides HzPress(),
        content = content,
    )
}
