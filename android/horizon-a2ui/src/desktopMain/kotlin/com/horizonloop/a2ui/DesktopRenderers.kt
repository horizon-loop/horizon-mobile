package com.horizonloop.a2ui

import com.horizonloop.a2ui.desktop.DesktopBasic

internal actual val platformRenderers: A2uiRenderers
    get() = DesktopBasic.renderers

internal actual val platformSubstitutes: Map<String, String>
    get() = DesktopBasic.substitutes
