package com.horizonloop.a2ui.core

import java.util.Locale

/** `HORIZON_LOCALE`, else the default format locale (with the user's regional preferences as `-u-` extensions). */
internal actual fun systemLocaleTag(): String =
    System.getenv("HORIZON_LOCALE")?.takeIf { it.isNotBlank() }
        ?: Locale.getDefault(Locale.Category.FORMAT).toLanguageTag()
