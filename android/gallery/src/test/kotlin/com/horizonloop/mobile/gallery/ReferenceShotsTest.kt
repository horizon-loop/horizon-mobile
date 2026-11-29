package com.horizonloop.mobile.gallery

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.horizonloop.mobile.HzTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders every design reference screen in the reference's static state, dark and light, at 390x844pt @2x, and
 * writes `<screen>-<theme>.png` to `android/build/hz-shots/` for `tools/compare.py`. Safe areas match the
 * references (47 top, 34 bottom).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class ReferenceShotsTest {
    @get:Rule val rule = createComposeRule()

    private val safe = PaddingValues(top = 47.dp, bottom = 34.dp)
    private val nav = Navigator(push = {}, pop = {})

    @Test fun agents() = shots("agents") { TabsHost(safe, tab = 0, onTab = {}, inboxBadge = "2", nav = nav) }

    @Test fun runs() = shots("runs") { TabsHost(safe, tab = 1, onTab = {}, inboxBadge = "3", nav = nav) }

    @Test fun settings() = shots("settings") { TabsHost(safe, tab = 3, onTab = {}, inboxBadge = "3", nav = nav) }

    @Test fun session() = shots("session") { SessionScreen(safe, Conversation.Invoice, onBack = {}) }

    @Test fun approve() = shots("approve") { SessionScreen(safe, Conversation.Publish, onBack = {}, approveOnStart = true) }

    @Test fun review() = shots("review") { ReviewScreen(safe, onBack = {}) }

    @Test
    @Config(qualifiers = "w390dp-h1760dp-xhdpi")
    fun components() = shots("components", height = 3520) {
        // The board is taller than the 1760pt shot; lay it out unclipped from the top, like the reference render.
        ComponentsPage(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true))
    }

    private fun shots(screen: String, height: Int = 1688, content: @Composable () -> Unit) {
        var dark by mutableStateOf(true)
        rule.setContent {
            HzTheme(dark = dark) { Box(Modifier.fillMaxSize()) { content() } }
        }
        for (theme in listOf("dark", "light")) {
            dark = theme == "dark"
            rule.waitForIdle()
            val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
            assertEquals("$screen-$theme width", 780, bitmap.width)
            assertEquals("$screen-$theme height", height, bitmap.height)
            save(bitmap, "$screen-$theme.png")
        }
    }

    private fun save(bitmap: Bitmap, name: String) {
        val dir = File(System.getProperty("hz.shots") ?: "build/hz-shots").apply { mkdirs() }
        File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
