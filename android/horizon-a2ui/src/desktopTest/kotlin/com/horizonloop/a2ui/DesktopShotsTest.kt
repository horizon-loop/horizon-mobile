package com.horizonloop.a2ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.horizonloop.a2ui.core.A2uiJson
import com.horizonloop.a2ui.core.asArray
import com.horizonloop.a2ui.core.asObject
import com.horizonloop.a2ui.core.asString
import com.horizonloop.desktop.HzDialogStage
import com.horizonloop.desktop.HzTheme
import kotlinx.serialization.json.JsonElement
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The desktop renderer's screenshots: every fixture shared with the Swift tests (760 wide, 24 padding: the web
 * parity frame, `scripts/a2ui-parity.py` runtime `compose-desktop`) and the A2UI spec's contact form (560 wide, 16
 * padding), dark and light, at 2x, to `<hz.a2ui.shots>/<name>-<theme>.png`. The scene is taller than any fixture;
 * the parity run trims it to the content. No `error` may reach the agent.
 */
class DesktopShotsTest {
    private val fixtures = File(System.getProperty("hz.a2ui.fixtures") ?: error("hz.a2ui.fixtures not set"))
    private val shots = File(System.getProperty("hz.a2ui.shots") ?: error("hz.a2ui.shots not set")).apply { mkdirs() }

    @Test fun approvalCard() = fixture("approval-card")

    @Test fun basicCatalogAll() = fixture("basic-catalog-all")

    @Test fun blueprint() = fixture("blueprint")

    @Test fun diffReview() = fixture("diff-review")

    @Test fun question() = fixture("question")

    @Test fun reviewFinding() = fixture("review-finding")

    @Test fun runSummary() = fixture("run-summary")

    @Test fun settingsForm() = fixture("settings-form")

    @Test fun contactForm() {
        val file = File("src/commonTest/a2ui-spec/specification/v1_0/test/cases/contact_form_example.jsonl")
        val lines = file.readLines().filter { it.isNotBlank() }
        // The last line deletes the surface.
        val messages = lines.dropLast(1).map(A2uiJson::parse)
        shoot("contact-form", messages, width = 560, padding = 16)
    }

    private fun fixture(name: String) {
        val messages = A2uiJson.parse(fixtures.resolve("$name.json").readText()).asArray!!.toList()
        shoot(name, messages, width = 760, padding = 24)
    }

    private fun shoot(name: String, messages: List<JsonElement>, width: Int, padding: Int, height: Int = 1400) {
        val sent = mutableListOf<A2uiOutbound>()
        val session = A2uiSession(onSend = { sent += it })
        messages.forEach { session.process(it) }
        val surfaceId = messages.firstNotNullOf { it.asObject?.get("createSurface").asObject?.get("surfaceId").asString }
        for (dark in listOf(true, false)) {
            val scene = ImageComposeScene(width * SCALE, height * SCALE, Density(SCALE.toFloat())) {
                HzTheme(dark = dark, reducedMotion = true) {
                    HzDialogStage(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().background(HzTheme.colors.canvas).padding(padding.dp)) {
                            HorizonA2uiSurface(session, surfaceId)
                        }
                    }
                }
            }
            try {
                var image = scene.render(0)
                for (t in listOf(100L, 1_000L)) image = scene.render(t * 1_000_000)
                val file = shots.resolve("$name-${if (dark) "dark" else "light"}.png")
                file.writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            } finally {
                scene.close()
            }
        }
        val errors = sent.filter { "error" in it.json }
        assertTrue("errors sent: ${errors.joinToString { it.text }}", errors.isEmpty())
    }

    private companion object {
        const val SCALE = 2
    }
}
