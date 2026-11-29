package com.horizonloop.desktop.gallery

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.horizonloop.desktop.HzWindow

/**
 * The desktop gallery in an [HzWindow]: native traffic lights over full-size content on macOS, the drawn title bar
 * elsewhere (`-Dhz.chrome=drawn`, or `./gradlew :gallery-desktop:run -Phz.chrome=drawn`, forces it on a Mac).
 */
fun main() = application {
    HzWindow(
        onCloseRequest = ::exitApplication,
        title = "Horizon Desktop Gallery",
        state = rememberWindowState(width = GALLERY_WIDTH.dp, height = GALLERY_HEIGHT.dp),
    ) {
        GalleryApp(initialDark = isSystemInDarkTheme())
    }
}
