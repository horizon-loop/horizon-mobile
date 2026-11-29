package com.horizonloop.desktop

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font

/**
 * The web's type for desktop: Inter (400–700) and JetBrains Mono (400, 500), static faces, SIL OFL 1.1. The TTFs
 * live once in the Swift package's `ios/Sources/HorizonDesktop/Fonts`; the build copies them (and their licences)
 * onto the classpath under [DIR].
 */
object HzDesktopFonts {
    /** Classpath directory of the bundled faces and their OFL texts. */
    const val DIR = "com/horizonloop/desktop/fonts"

    /** Inter Regular, Medium, SemiBold, Bold. */
    val inter: FontFamily by lazy {
        FontFamily(
            face("Inter-Regular", FontWeight.Normal),
            face("Inter-Medium", FontWeight.Medium),
            face("Inter-SemiBold", FontWeight.SemiBold),
            face("Inter-Bold", FontWeight.Bold),
        )
    }

    /** JetBrains Mono Regular, Medium. */
    val jetBrainsMono: FontFamily by lazy {
        FontFamily(
            face("JetBrainsMono-Regular", FontWeight.Normal),
            face("JetBrainsMono-Medium", FontWeight.Medium),
        )
    }

    private fun face(name: String, weight: FontWeight): Font {
        val path = "$DIR/$name.ttf"
        val bytes = HzDesktopFonts::class.java.classLoader.getResourceAsStream(path)?.use { it.readBytes() }
            ?: error("Missing font resource $path")
        return Font(identity = name, data = bytes, weight = weight)
    }
}
