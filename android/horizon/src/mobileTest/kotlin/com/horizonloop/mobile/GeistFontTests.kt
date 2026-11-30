package com.horizonloop.mobile

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * Geist loads from the library's Compose resources and is what text uses, never the platform's fallback: a family
 * that failed to load would measure like the default face, and Geist Mono would stop being monospaced.
 */
abstract class GeistFontTests {
    @Test fun geistIsUsedNotTheFallback() = runMobileUiTest {
        val widths = mutableMapOf<String, Int>()
        setContent {
            val measurer = rememberTextMeasurer()
            fun width(text: String, family: FontFamily, weight: FontWeight = FontWeight.Normal) =
                measurer.measure(text, TextStyle(fontFamily = family, fontWeight = weight, fontSize = 40.sp)).size.width
            widths["sans"] = width("Horizon Mobile", GeistSans)
            widths["sansBold"] = width("Horizon Mobile", GeistSans, FontWeight.Bold)
            widths["default"] = width("Horizon Mobile", FontFamily.Default)
            widths["monoNarrow"] = width("iiiiiiii", GeistMono)
            widths["monoWide"] = width("MMMMMMMM", GeistMono)
            widths["monoMedium"] = width("MMMMMMMM", GeistMono, FontWeight.Medium)
        }
        waitForIdle()
        assertNotEquals(widths["default"], widths["sans"], "GeistSans measures like the platform default: $widths")
        assertNotEquals(widths["sans"], widths["sansBold"], "Geist Bold measures like Regular: $widths")
        assertEquals(widths["monoWide"], widths["monoNarrow"], "GeistMono is not monospaced: $widths")
        assertEquals(widths["monoWide"], widths["monoMedium"], "Geist Mono Medium advances differ: $widths")
    }
}
