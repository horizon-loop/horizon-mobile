package com.horizonloop.mobile.gallery

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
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
 * Renders the agent components as the web repo's phone shots frame them (`screenshots/agent-components/<name>-phone-
 * <theme>.png`, copied to `docs/design/reference`): 390pt wide at 2x, the component 16 from the sides and 14 from the
 * top, dark and light, into `android/build/hz-shots/` for `tools/compare.py`. The Compose-on-iOS twin is
 * `:gallery-mobile`'s AgentShotsTest.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AgentShotsTest {
    @get:Rule val rule = createComposeRule()

    @Test @Config(sdk = [36], qualifiers = "w390dp-h624dp-xhdpi")
    fun blueprint() = shots(AgentShot.Blueprint)

    @Test @Config(sdk = [36], qualifiers = "w390dp-h624dp-xhdpi")
    fun blueprintOverview() = shots(AgentShot.BlueprintOverview)

    @Test @Config(sdk = [36], qualifiers = "w390dp-h856dp-xhdpi")
    fun question() = shots(AgentShot.Question)

    @Test @Config(sdk = [36], qualifiers = "w390dp-h1031dp-xhdpi")
    fun finding() = shots(AgentShot.Finding)

    @Test @Config(sdk = [36], qualifiers = "w390dp-h482dp-xhdpi")
    fun decisionRecommended() = shots(AgentShot.DecisionRecommended)

    @Test @Config(sdk = [36], qualifiers = "w390dp-h482dp-xhdpi")
    fun decisionOther() = shots(AgentShot.DecisionOther)

    private fun shots(shot: AgentShot) {
        var dark by mutableStateOf(true)
        rule.setContent { HzTheme(dark = dark) { Box(Modifier.fillMaxSize()) { AgentShotContent(shot) } } }
        for (theme in listOf("dark", "light")) {
            dark = theme == "dark"
            rule.waitForIdle()
            val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
            assertEquals("${shot.id}-$theme width", 780, bitmap.width)
            assertEquals("${shot.id}-$theme height", shot.height * 2, bitmap.height)
            val dir = File(System.getProperty("hz.shots") ?: "build/hz-shots").apply { mkdirs() }
            File(dir, "${shot.id}-$theme.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
