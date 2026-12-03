package com.horizonloop.mobile

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

internal actual fun geistFont(file: String, weight: FontWeight): Font = GeistAssetFont("$GeistResourceDir/$file", weight)

/**
 * A Geist TTF from the AAR's assets (where Compose resources live on Android), loaded blocking on first use with the
 * context the font resolver passes: the family needs no composition, so [GeistSans] and [HzType] stay plain values.
 */
private class GeistAssetFont(val path: String, override val weight: FontWeight) :
    AndroidFont(FontLoadingStrategy.Blocking, GeistAssetLoader, FontVariation.Settings()) {
    override val style: FontStyle get() = FontStyle.Normal

    override fun equals(other: Any?): Boolean = other is GeistAssetFont && other.path == path && other.weight == weight

    override fun hashCode(): Int = 31 * path.hashCode() + weight.hashCode()

    override fun toString(): String = "GeistAssetFont(path=$path, weight=$weight)"
}

private object GeistAssetLoader : AndroidFont.TypefaceLoader {
    override fun loadBlocking(context: Context, font: AndroidFont): Typeface =
        Typeface.createFromAsset(context.assets, (font as GeistAssetFont).path)

    override suspend fun awaitLoad(context: Context, font: AndroidFont): Typeface = loadBlocking(context, font)
}

internal actual fun hzSelectionHaptic() = Unit

internal actual fun GraphicsLayerScope.hzSheetBackFeedback(progress: Float) {
    val s = 1f - 0.08f * progress
    scaleX = s
    scaleY = s
    transformOrigin = TransformOrigin(0.5f, 1f)
}

internal actual val hzPlatformTextStyle: PlatformTextStyle? = PlatformTextStyle(includeFontPadding = false)

internal actual val hzTextKeepsFontHeight: Boolean = true

internal actual val hzLineBoxPerRun: Boolean = false
