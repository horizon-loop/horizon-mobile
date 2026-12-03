package com.horizonloop.a2ui.core

import java.util.Locale

/** `HORIZON_LOCALE`, else the JVM's default format locale (the system's region format on macOS and Windows). */
internal actual fun systemLocaleTag(): String =
    System.getenv("HORIZON_LOCALE")?.takeIf { it.isNotBlank() }
        ?: Locale.getDefault(Locale.Category.FORMAT).toLanguageTag()
