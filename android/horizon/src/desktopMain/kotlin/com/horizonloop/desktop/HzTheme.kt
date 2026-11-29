package com.horizonloop.desktop

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.horizonloop.desktop.tokens.HzDesktopColors
import com.horizonloop.desktop.tokens.HzDesktopGradients
import com.horizonloop.desktop.tokens.HzDesktopShadows
import com.horizonloop.desktop.tokens.HzDesktopTokens

/** Control and row heights for one density (web `--spacing-hz-*`; compact is `[data-hz-density="compact"]`). */
@Immutable
data class HzSizes(
    val controlSm: Dp,
    val controlMd: Dp,
    val controlLg: Dp,
    val field: Dp,
    val fieldLg: Dp,
    val keySm: Dp,
    val key: Dp,
    val row: Dp,
    val listRow: Dp,
    val paletteRow: Dp,
) {
    /** The control height of [size] (web `h-hz-control-{sm,md,lg}`). */
    fun control(size: HzSize): Dp = when (size) {
        HzSize.Sm -> controlSm
        HzSize.Md -> controlMd
        HzSize.Lg -> controlLg
    }

    companion object {
        val Comfortable = with(HzDesktopTokens.Size) {
            HzSizes(controlSm, controlMd, controlLg, field, fieldLg, keySm, key, row, listRow, paletteRow)
        }
        val Compact = with(HzDesktopTokens.SizeCompact) {
            HzSizes(controlSm, controlMd, controlLg, field, fieldLg, keySm, key, row, listRow, paletteRow)
        }
    }
}

/** Web `ControlSize`. */
enum class HzSize { Sm, Md, Lg }

/** Web `ControlState`: renders a hover, pressed or focused look statically (mocks, docs, screenshots). */
enum class HzControlState { Hover, Pressed, Focused }

/** One resolved HorizonUI theme: the token set of [dark] at a density. */
@Immutable
class HzThemeValues(val dark: Boolean, val compact: Boolean, val reducedMotion: Boolean) {
    val colors: HzDesktopColors = if (dark) HzDesktopTokens.Color.dark else HzDesktopTokens.Color.light
    val shadows: HzDesktopShadows = if (dark) HzDesktopTokens.Depth.dark else HzDesktopTokens.Depth.light
    val gradients: HzDesktopGradients = if (dark) HzDesktopTokens.Gradient.dark else HzDesktopTokens.Gradient.light
    val sizes: HzSizes = if (compact) HzSizes.Compact else HzSizes.Comfortable
}

val LocalHzTheme = staticCompositionLocalOf { HzThemeValues(dark = false, compact = false, reducedMotion = false) }

/** The colour text and icons take by default (web `currentColor`). */
val LocalHzContentColor = compositionLocalOf { Color.Unspecified }

/**
 * Root of a HorizonUI desktop tree (web `HorizonProvider`): theme, density and reduced motion for everything inside.
 * Nestable: a block can switch theme. Sets the default content colour to `fg` and the text selection colours, and
 * holds the tooltip provider (delay and skip window) for the tooltips inside, like the web's provider.
 */
@Composable
fun HzTheme(
    dark: Boolean = isSystemInDarkTheme(),
    compact: Boolean = false,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val theme = remember(dark, compact, reducedMotion) { HzThemeValues(dark, compact, reducedMotion) }
    val selection = remember(theme) { TextSelectionColors(theme.colors.focusRing, theme.colors.selectionText) }
    val tooltips = remember { HzTooltipProvider() }
    CompositionLocalProvider(
        LocalHzTheme provides theme,
        LocalHzContentColor provides theme.colors.fg,
        LocalTextSelectionColors provides selection,
        LocalHzTooltipProvider provides tooltips,
        content = content,
    )
}

/** Accessors for the current theme. */
object HzTheme {
    val colors: HzDesktopColors
        @Composable @ReadOnlyComposable get() = LocalHzTheme.current.colors
    val shadows: HzDesktopShadows
        @Composable @ReadOnlyComposable get() = LocalHzTheme.current.shadows
    val gradients: HzDesktopGradients
        @Composable @ReadOnlyComposable get() = LocalHzTheme.current.gradients
    val sizes: HzSizes
        @Composable @ReadOnlyComposable get() = LocalHzTheme.current.sizes
    val dark: Boolean
        @Composable @ReadOnlyComposable get() = LocalHzTheme.current.dark
    val reducedMotion: Boolean
        @Composable @ReadOnlyComposable get() = LocalHzTheme.current.reducedMotion
}
