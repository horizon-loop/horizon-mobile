package com.horizonloop.a2ui.core

import platform.Foundation.NSLocale
import platform.Foundation.NSProcessInfo
import platform.Foundation.currentLocale
import platform.Foundation.localeIdentifier

/** `HORIZON_LOCALE`, else the current `NSLocale` with the user's region settings (`en_US@rg=rozzzz`). */
internal actual fun systemLocaleTag(): String =
    (NSProcessInfo.processInfo.environment["HORIZON_LOCALE"] as? String)?.takeIf { it.isNotBlank() }
        ?: NSLocale.currentLocale.localeIdentifier
