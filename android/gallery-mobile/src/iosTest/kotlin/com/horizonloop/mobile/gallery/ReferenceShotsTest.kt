package com.horizonloop.mobile.gallery

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.horizonloop.mobile.HzTheme
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.Foundation.NSFileManager
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fwrite
import platform.posix.getenv
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Renders every design reference screen with Compose on iOS, in the reference's static state, dark and light, at
 * 390x844pt @2x (Compose's offscreen Skia host, as the app draws it), and writes `<screen>-<theme>.png` to
 * `$HZ_SHOTS` (`android/build/hz-shots-ios`) for `tools/compare.py`. Safe areas match the references (47 top, 34
 * bottom). The Android twin is `:gallery`'s ReferenceShotsTest.
 */
@OptIn(ExperimentalTestApi::class)
class ReferenceShotsTest {
    private val safe = PaddingValues(top = 47.dp, bottom = 34.dp)
    private val nav = Navigator(push = {}, pop = {})

    @Test fun agents() = shots("agents") { TabsHost(safe, tab = 0, onTab = {}, inboxBadge = "2", nav = nav) }

    @Test fun runs() = shots("runs") { TabsHost(safe, tab = 1, onTab = {}, inboxBadge = "3", nav = nav) }

    @Test fun settings() = shots("settings") { TabsHost(safe, tab = 3, onTab = {}, inboxBadge = "3", nav = nav) }

    @Test fun session() = shots("session") { SessionScreen(safe, Conversation.Invoice, onBack = {}) }

    @Test fun approve() = shots("approve") { SessionScreen(safe, Conversation.Publish, onBack = {}, approveOnStart = true) }

    @Test fun review() = shots("review") { ReviewScreen(safe, onBack = {}) }

    // The board is taller than the 1760pt shot; lay it out unclipped from the top, like the reference render.
    @Test fun components() = shots("components", height = 3520) {
        ComponentsPage(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true))
    }

    private fun shots(screen: String, height: Int = 1688, content: @Composable () -> Unit) =
        runSkikoComposeUiTest(size = Size(780f, height.toFloat()), density = Density(2f)) {
            var dark by mutableStateOf(true)
            setContent { HzTheme(dark = dark) { Box(Modifier.fillMaxSize()) { content() } } }
            for (theme in listOf("dark", "light")) {
                dark = theme == "dark"
                waitForIdle()
                val image = captureToImage()
                assertEquals(780, image.width, "$screen-$theme width")
                assertEquals(height, image.height, "$screen-$theme height")
                save(image, "$screen-$theme.png")
            }
        }

    @OptIn(ExperimentalForeignApi::class)
    private fun save(image: ImageBitmap, name: String) {
        val dir = getenv("HZ_SHOTS")?.toKString() ?: error("HZ_SHOTS is not set (the Gradle test task sets it)")
        NSFileManager.defaultManager.createDirectoryAtPath(dir, withIntermediateDirectories = true, attributes = null, error = null)
        val png = Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes
        val file = fopen("$dir/$name", "wb") ?: error("cannot write $dir/$name")
        try {
            png.usePinned { fwrite(it.addressOf(0), 1u, png.size.toULong(), file) }
        } finally {
            fclose(file)
        }
    }
}
