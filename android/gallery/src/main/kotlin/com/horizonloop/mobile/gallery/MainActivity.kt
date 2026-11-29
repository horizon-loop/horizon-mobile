package com.horizonloop.mobile.gallery

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.horizonloop.mobile.HzTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // The tab bar floats over content; no system scrim behind the gesture handle.
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            var themeMode by rememberSaveable { mutableIntStateOf(ThemeMode.System) }
            val dark = when (themeMode) {
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
                else -> isSystemInDarkTheme()
            }
            // The app can override the system theme, so keep the system bar icons legible for the chosen one.
            DisposableEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            HzTheme(dark = dark) {
                GalleryApp(themeMode = themeMode, onThemeMode = { themeMode = it })
            }
        }
    }
}

/** Settings › Appearance: Light, Dark, System (segment order). */
object ThemeMode {
    const val Light = 0
    const val Dark = 1
    const val System = 2
}
