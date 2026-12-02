package com.horizonloop.a2ui

import android.graphics.Bitmap
import androidx.a2ui.model.processor.A2uiMessageProcessor
import androidx.a2ui.model.processor.A2uiSurfaceModel
import androidx.a2ui.model.protocol.A2uiClientErrorMessage
import androidx.a2ui.model.protocol.A2uiClientEventMessage
import androidx.a2ui.model.protocol.A2uiClientToServerMessage
import androidx.a2ui.model.protocol.A2uiException
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.collectAsState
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
import androidx.test.core.app.ApplicationProvider
import com.horizonloop.mobile.HzTheme
import com.horizonloop.mobile.tokens.HzTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

/**
 * A HorizonA2ui processor driven from a test: messages are processed on an unconfined scope (synchronously, on the
 * test thread), outbound events and render errors are recorded, and the surfaces are drawn with
 * [HorizonA2uiSurface] in `HzTheme` on the screen background. The test clock does not auto-advance (spinners turn
 * forever); [settle] moves it on.
 */
internal class A2uiHarness(private val rule: ComposeContentTestRule) {
    val processor: A2uiMessageProcessor = HorizonA2ui.messageProcessor(ApplicationProvider.getApplicationContext())
    val outbound = mutableListOf<A2uiClientToServerMessage>()
    val renderErrors = mutableListOf<A2uiException>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private var dark by mutableStateOf(true)

    val errors: List<String>
        get() = outbound.filterIsInstance<A2uiClientErrorMessage>().map { "${it.code}: ${it.message} ${it.context}" } +
            renderErrors.map { "render: ${it.message}" }

    val events: List<A2uiClientEventMessage> get() = outbound.filterIsInstance<A2uiClientEventMessage>()

    init {
        scope.launch { processor.collectMessages() }
        scope.launch { processor.outboundEvents.collect { outbound += it } }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val surfaces by processor.activeSurfaces.collectAsState()
            HzTheme(dark = dark) {
                Box(Modifier.fillMaxSize().background(HzTokens.let { if (dark) it.darkColors.bg else it.lightColors.bg })) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .wrapContentHeight(Alignment.Top, unbounded = true)
                            .testTag(SURFACE)
                            .background(if (dark) HzTokens.darkColors.bg else HzTokens.lightColors.bg)
                            .padding(HzTokens.Space.screenMargin),
                    ) {
                        surfaces.forEach { surface: A2uiSurfaceModel ->
                            HorizonA2uiSurface(surface, onError = { e, _ -> renderErrors += e })
                        }
                    }
                }
            }
        }
    }

    /** Feeds an A2UI 1.0 payload and lets the UI catch up. */
    fun process(json: String) {
        A2uiV10.process(processor, json)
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

    fun close() = scope.cancel()

    companion object {
        const val SURFACE = "a2ui-surface"

        val fixtures: File = File(System.getProperty("hz.a2ui.fixtures") ?: error("hz.a2ui.fixtures is not set"))

        fun fixture(name: String): String = File(fixtures, "$name.json").readText()
    }
}
