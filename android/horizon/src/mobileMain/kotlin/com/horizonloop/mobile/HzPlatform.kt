package com.horizonloop.mobile

import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight

/**
 * Where the `geistFonts` task puts Geist among the library's Compose resources (`composeResources/` + the resource
 * package + `font/`): Android assets, the iOS app's `compose-resources`.
 */
internal const val GeistResourceDir = "composeResources/com.horizonloop.mobile.resources/font"

/** A Geist face from the library's Compose resources ([GeistResourceDir]), loaded on first use, never a fallback. */
internal expect fun geistFont(file: String, weight: FontWeight): Font

/**
 * The selection tick SwiftUI's HorizonMobile plays when a tab, segment or switch changes (`HzHaptics.selection()`):
 * on iOS. Android controls stay silent, as they always have.
 */
internal expect fun hzSelectionHaptic()

/**
 * The sheet's feedback while a back gesture is in progress ([progress] 0…1): Android's predictive back shrinks it
 * toward its bottom edge; iOS's edge swipe slides it down with the finger. Applied after the sheet's own translation.
 */
internal expect fun GraphicsLayerScope.hzSheetBackFeedback(progress: Float)

/** The type tokens' platform style: Android turns font padding off (CSS-like line boxes); iOS has none to turn off. */
internal expect val hzPlatformTextStyle: PlatformTextStyle?

/**
 * Whether a text's first and last lines keep the font's own height (Geist: 1.3 em) when the line height is smaller:
 * Android does (HzText trims the excess); Skia's paragraphs on iOS already make the box n × line height.
 */
internal expect val hzTextKeepsFontHeight: Boolean

/**
 * Whether each run of a paragraph gets its own line-height box and a line is as tall as their union (Skia on iOS),
 * rather than every line being forced to the line height (Android). See [hzMixedSizes].
 */
internal expect val hzLineBoxPerRun: Boolean
