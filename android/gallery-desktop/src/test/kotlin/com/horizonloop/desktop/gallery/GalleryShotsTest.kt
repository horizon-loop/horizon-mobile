package com.horizonloop.desktop.gallery

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Renders every gallery page in light and dark, offscreen (Skia raster surface, no window or display), at 2x into
 * `build/hz-shots/<page>-<theme>.png` for review and `tools/compare.py`.
 */
class GalleryShotsTest {
    private val out = File(System.getProperty("hz.shots") ?: "build/hz-shots").apply { mkdirs() }

    @Test fun rendersEveryPageInBothThemes() {
        for (page in GalleryPage.entries) {
            for (dark in listOf(false, true)) {
                val file = File(out, "${page.id}-${if (dark) "dark" else "light"}.png")
                val scene = ImageComposeScene(GALLERY_WIDTH * SCALE, GALLERY_HEIGHT * SCALE, Density(SCALE.toFloat())) {
                    GalleryApp(initialPage = page, initialDark = dark)
                }
                try {
                    // Two frames: the first composes and lays out, the second draws settled state.
                    scene.render(0)
                    val image = scene.render(1_000_000_000)
                    assertEquals(GALLERY_WIDTH * SCALE, image.width)
                    file.writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
                } finally {
                    scene.close()
                }
                assertTrue("$file was not written", file.length() > 0)
            }
        }
    }

    private companion object {
        const val SCALE = 2
    }
}
