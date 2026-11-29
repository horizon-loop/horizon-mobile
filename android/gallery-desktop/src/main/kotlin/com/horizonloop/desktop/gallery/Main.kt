package com.horizonloop.desktop.gallery

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Horizon Desktop Gallery",
        state = rememberWindowState(width = GALLERY_WIDTH.dp, height = GALLERY_HEIGHT.dp),
    ) {
        GalleryApp(initialDark = isSystemInDarkTheme())
    }
}
