package com.horizonloop.desktop.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.HzIcons
import com.horizonloop.desktop.HzTabItem
import com.horizonloop.desktop.HzTabPanel
import com.horizonloop.desktop.HzTabs
import com.horizonloop.desktop.HzTabsSize
import com.horizonloop.desktop.HzTabsVariant

/** Web `Tabs` `DEFAULT_ITEMS` (the playground's `TAB_ITEMS`). */
private val TAB_ITEMS = listOf(
    HzTabItem("overview", "Overview"),
    HzTabItem("changes", "Changes", count = 12),
    HzTabItem("checks", "Checks"),
    HzTabItem("files", "Files"),
)

@Composable
private fun Panels() {
    HzTabPanel("overview", "Overview of the current run.")
    HzTabPanel("changes", "12 files changed across 3 modules.")
    HzTabPanel("checks", "All checks passed.")
    HzTabPanel("files", "48 files in the working tree.")
}

/** `grid grid-cols-2 gap-8`. */
@Composable
private fun Grid2(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(32.dp), content = content)
}

/** Stories: tabs (`playground/src/sections/nav.tsx`, `TabsDemo`). */
val tabsStories: List<Story>
    get() = listOf(
        Story("tabs", 1176, 252) {
            ThemeBlockFrame {
                Stack(24.dp) {
                    Grid2 {
                        Box(Modifier.weight(1f)) {
                            HzTabs(TAB_ITEMS, defaultValue = "changes", label = "Pill tabs") { Panels() }
                        }
                        Box(Modifier.weight(1f)) {
                            var tab by remember { mutableStateOf("changes") }
                            HzTabs(
                                TAB_ITEMS, value = tab, onValueChange = { tab = it }, variant = HzTabsVariant.Underline,
                                label = "Underline tabs",
                            ) { Panels() }
                        }
                    }
                    Grid2 {
                        Box(Modifier.weight(1f)) {
                            HzTabs(TAB_ITEMS, size = HzTabsSize.Sm, defaultValue = "overview", label = "Small pill tabs")
                        }
                        Box(Modifier.weight(1f)) {
                            HzTabs(
                                TAB_ITEMS, size = HzTabsSize.Sm, variant = HzTabsVariant.Underline, defaultValue = "checks",
                                label = "Small underline tabs",
                            )
                        }
                    }
                    Grid2 {
                        Box(Modifier.weight(1f)) {
                            HzTabs(
                                listOf(
                                    HzTabItem("invoice", "InvoiceService.kt", HzIcons.FileCode, closable = true),
                                    HzTabItem("rates", "RateTable.kt", HzIcons.FileCode, closable = true),
                                    HzTabItem("build", "build.config", HzIcons.File, disabled = true),
                                ),
                                variant = HzTabsVariant.Underline, defaultValue = "invoice", label = "Editor tabs",
                            )
                        }
                        Box(Modifier.weight(1f)) {
                            HzTabs(
                                listOf(
                                    HzTabItem("agents", "Agents", HzIcons.Bot),
                                    HzTabItem("runs", "Runs", HzIcons.Play, count = 4),
                                    HzTabItem("evals", "Evals", HzIcons.Test),
                                ),
                                defaultValue = "runs", label = "Icon tabs",
                            )
                        }
                    }
                }
            }
        },
    )
