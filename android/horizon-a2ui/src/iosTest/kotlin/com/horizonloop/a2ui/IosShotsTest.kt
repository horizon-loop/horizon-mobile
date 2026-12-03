package com.horizonloop.a2ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import com.horizonloop.a2ui.core.DateLocale
import com.horizonloop.a2ui.core.RendererMessage
import com.horizonloop.a2ui.core.systemLocaleTag
import com.horizonloop.mobile.HzTheme
import com.horizonloop.mobile.tokens.HzTokens
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfFile
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fwrite
import platform.posix.getenv
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every fixture shared with the Swift tests drawn by the Horizon Mobile views with Compose on the iOS simulator,
 * framed as the Android twin (`androidHostTest`'s A2uiHarness): 390pt wide, the screen background, the 16pt screen
 * margin, the content height unbounded, at 2x, dark and light, to `$HZ_A2UI_SHOTS/<fixture>-<theme>.png`
 * (`android/build/a2ui-shots-ios`, `scripts/a2ui-parity.py` runtime `ios-compose`). The scene is the Android
 * shots' 390x2400pt; a fixture taller than that fails rather than being clipped. No `error` may reach the agent.
 */
@OptIn(ExperimentalTestApi::class)
class IosShotsTest {
    @Test fun approvalCard() = renders("approval-card")

    @Test fun basicCatalogAll() = renders("basic-catalog-all")

    @Test fun blueprint() = renders("blueprint")

    @Test fun diffReview() = renders("diff-review")

    @Test fun question() = renders("question")

    @Test fun reviewFinding() = renders("review-finding")

    @Test fun runSummary() = renders("run-summary")

    @Test fun settingsForm() = renders("settings-form")

    /** A parity run pins the date locale with `HORIZON_LOCALE` (the Gradle task hands it to the simulator). */
    @OptIn(ExperimentalForeignApi::class)
    @Test
    fun horizonLocaleReachesTheProcess() {
        val pinned = getenv("HORIZON_LOCALE")?.toKString()?.takeIf { it.isNotBlank() } ?: return
        assertEquals(pinned, systemLocaleTag())
        assertEquals(DateLocale.forTag(pinned), DateLocale.system())
    }

    private fun renders(fixture: String) = runSkikoComposeUiTest(
        size = Size(WIDTH * SCALE, HEIGHT * SCALE),
        density = Density(SCALE),
    ) {
        val sent = mutableListOf<A2uiOutbound>()
        val session = A2uiSession(onSend = { sent += it })
        var dark by mutableStateOf(true)
        mainClock.autoAdvance = false
        setContent {
            HzTheme(dark = dark) {
                val bg = if (dark) HzTokens.darkColors.bg else HzTokens.lightColors.bg
                Box(Modifier.fillMaxSize().background(bg)) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .wrapContentHeight(Alignment.Top, unbounded = true)
                            .testTag(SURFACE)
                            .background(bg)
                            .padding(HzTokens.Space.screenMargin),
                    ) {
                        session.surfaceIds.forEach { HorizonA2uiSurface(session, it) }
                    }
                }
            }
        }
        runOnIdle { session.process(read("$fixture.json")) }
        settle()
        for (theme in listOf("dark", "light")) {
            dark = theme == "dark"
            settle()
            val image = onNodeWithTag(SURFACE).captureToImage()
            assertEquals((WIDTH * SCALE).toInt(), image.width, "$fixture-$theme width")
            assertTrue(image.height < (HEIGHT * SCALE).toInt(), "$fixture-$theme is taller than the scene")
            save(image, "$fixture-$theme.png")
        }
        val errors = sent.filter { it.message is RendererMessage.Error }.map { it.text }
        assertEquals(emptyList(), errors, "$fixture error messages")
    }

    /** The test clock does not auto-advance (spinners turn forever); this moves it on, as the Android harness does. */
    private fun ComposeUiTest.settle() = repeat(4) {
        mainClock.advanceTimeBy(500)
        waitForIdle()
    }

    @OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
    private fun read(name: String): String {
        val dir = env("HZ_A2UI_FIXTURES")
        return NSString.stringWithContentsOfFile("$dir/$name", NSUTF8StringEncoding, null)
            ?: error("cannot read $dir/$name")
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun save(image: ImageBitmap, name: String) {
        val dir = env("HZ_A2UI_SHOTS")
        NSFileManager.defaultManager.createDirectoryAtPath(dir, withIntermediateDirectories = true, attributes = null, error = null)
        val png = Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes
        val file = fopen("$dir/$name", "wb") ?: error("cannot write $dir/$name")
        try {
            png.usePinned { fwrite(it.addressOf(0), 1u, png.size.toULong(), file) }
        } finally {
            fclose(file)
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun env(name: String): String =
        getenv(name)?.toKString() ?: error("$name is not set (the Gradle test task sets it)")

    private companion object {
        const val SURFACE = "a2ui-surface"
        const val WIDTH = 390f
        const val HEIGHT = 2400f
        const val SCALE = 2f
    }
}
