package com.horizonloop.a2ui

import com.horizonloop.a2ui.desktop.DesktopBasic
import com.horizonloop.a2ui.desktop.DesktopData
import com.horizonloop.a2ui.desktop.DesktopInputs
import com.horizonloop.a2ui.desktop.agent.DesktopAgent

// The desktop registration list: the Basic Catalog, then one block per file of HorizonUI views.

internal actual val platformRenderers: A2uiRenderers =
    DesktopBasic.renderers +
        // DesktopInputs.kt: layout and actions, inputs, labels and people
        DesktopInputs.views +
        // DesktopData.kt: metrics, data, feedback, steps and disclosure
        DesktopData.views +
        // agent/DesktopAgent.kt: AI and agent work
        DesktopAgent.views

internal actual val platformSubstitutes: Map<String, String> =
    DesktopBasic.substitutes +
        // DesktopInputs.kt
        DesktopInputs.substitutes +
        // DesktopData.kt
        DesktopData.substitutes +
        // agent/DesktopAgent.kt
        DesktopAgent.substitutes
