package com.horizonloop.a2ui

import android.graphics.Bitmap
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
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithTag
import com.horizonloop.a2ui.core.RendererMessage
import com.horizonloop.mobile.HzTheme
import com.horizonloop.mobile.tokens.HzTokens
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.File

/**
 * An [A2uiSession] driven from a test: messages are applied on the test (main) thread, outbound messages are
 * recorded, and the surfaces are drawn with [HorizonA2uiSurface] in `HzTheme` on the screen background. The test
 * clock does not auto-advance (spinners turn forever); [settle] moves it on.
 */
internal class A2uiHarness(private val rule: ComposeContentTestRule) {
    val outbound = mutableListOf<A2uiOutbound>()
    val session = A2uiSession(onSend = { outbound += it })
    private var dark by mutableStateOf(true)

    /** The `error` messages sent, as JSON text. */
    val errors: List<String> get() = outbound.filter { it.message is RendererMessage.Error }.map { it.text }

    /** The `action` payloads sent. */
    val events: List<JsonObject>
        get() = outbound.filter { it.message is RendererMessage.Action }.map { it.json["action"]!!.jsonObject }

    init {
        rule.mainClock.autoAdvance = false
        rule.setContent {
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
    }

    /** Applies an A2UI 1.0 payload and lets the UI catch up. */
    fun process(json: String) {
        rule.runOnIdle { session.process(json) }
        settle()
    }

    fun settle() {
        repeat(4) {
            rule.mainClock.advanceTimeBy(500)
            rule.waitForIdle()
        }
    }

    /** Captures the surfaces dark and light to `<name>-dark.png` / `<name>-light.png`. */
    fun shots(name: String): List<File> = listOf("dark", "light").map { theme ->
        dark = theme == "dark"
        settle()
        val bitmap = rule.onNodeWithTag(SURFACE).captureToImage().asAndroidBitmap()
        val dir = File(System.getProperty("hz.a2ui.shots") ?: "build/a2ui-shots").apply { mkdirs() }
        File(dir, "$name-$theme.png").also { file ->
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    companion object {
        const val SURFACE = "a2ui-surface"

        val fixtures: File = File(System.getProperty("hz.a2ui.fixtures") ?: error("hz.a2ui.fixtures is not set"))

        fun fixture(name: String): String = File(fixtures, "$name.json").readText()
    }
}
