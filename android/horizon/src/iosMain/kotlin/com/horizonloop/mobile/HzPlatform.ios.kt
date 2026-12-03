package com.horizonloop.mobile

import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.LoadedFont
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.InternalResourceApi
import org.jetbrains.compose.resources.readResourceBytes
import platform.UIKit.UISelectionFeedbackGenerator

/**
 * The TTF from the app's Compose resources, read on first use through Compose's own resource reader (it finds them
 * in the app bundle or an embedded framework). The read is synchronous on iOS; [runBlocking] only unwraps it.
 */
@OptIn(InternalResourceApi::class)
internal actual fun geistFont(file: String, weight: FontWeight): Font {
    val path = "$GeistResourceDir/$file"
    return LoadedFont(path, { runBlocking { readResourceBytes(path) } }, weight, FontStyle.Normal)
}

internal actual fun hzSelectionHaptic() {
    UISelectionFeedbackGenerator().selectionChanged()
}

internal actual fun GraphicsLayerScope.hzSheetBackFeedback(progress: Float) {
    translationY += progress * size.height
}

internal actual val hzPlatformTextStyle: PlatformTextStyle? = null

internal actual val hzTextKeepsFontHeight: Boolean = false

internal actual val hzLineBoxPerRun: Boolean = true
