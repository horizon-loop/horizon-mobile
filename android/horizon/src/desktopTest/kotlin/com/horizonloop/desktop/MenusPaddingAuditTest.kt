package com.horizonloop.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.horizonloop.core.audit.PaddingRule
import org.junit.Test

/**
 * HorizonUI's padding rules (P2–P6, `horizon-gpui/skills/horizon-gpui/references/padding.md`) on the menu tray, its
 * rows and the tooltip bubble, in both densities.
 */
class MenusPaddingAuditTest {
    private val items = listOf(
        HzMenuItem.Item("cut", "Cut", HzIcons.Cut, shortcut = "⌘X"),
        HzMenuItem.Item("paste", "Paste", HzIcons.Clipboard, shortcut = "⌘V", enabled = false),
        HzMenuItem.Separator("s1"),
        HzMenuItem.Label("model", "Model"),
        HzMenuItem.Radio("tier", "b", listOf(HzMenuOption("a", "Apollo Fast"), HzMenuOption("b", "Apollo Balanced"))),
        HzMenuItem.Checkbox("wrap", "Wrap lines", checked = true),
        HzMenuItem.Submenu("edit", "Edit", HzIcons.Edit, listOf(HzMenuItem.Item("rename", "Rename"))),
        HzMenuItem.Separator("s2"),
        HzMenuItem.Item("delete", "Delete", HzIcons.Trash, danger = true),
    )

    @Test fun menuTrayPadsEvenlyAndRowsAreConcentric() {
        for (compact in listOf(false, true)) {
            audit(compact, { HzMenu(items) }) {
                // p-2 around full-width rows of radius 8 in a 16 tray: 16 − 8 = 8 (P3).
                assertPadding("HzMenu compact=$compact", HzTags.Tray, 16f, HzTags.Key, 8f, PaddingRule.Uniform)
            }
        }
    }

    @Test fun menuRowsCentreTheirContent() {
        val rows = listOf(
            HzMenuItem.Item("cut", "Cut", HzIcons.Cut, shortcut = "⌘X"),
            HzMenuItem.Item("plain", "Plain"),
            HzMenuItem.Checkbox("wrap", "Wrap lines", checked = true, shortcut = "⌥Z"),
            HzMenuItem.Submenu("edit", "Edit", HzIcons.Edit, listOf(HzMenuItem.Item("rename", "Rename"))),
        )
        for (compact in listOf(false, true)) {
            for (row in rows) {
                audit(compact, { HzMenu(listOf(row)) }) {
                    assertPadding("HzMenu row ${row.id} compact=$compact", HzTags.Key, 8f, HzTags.Item, 0f, PaddingRule.Row)
                }
            }
        }
    }

    @Test fun tooltipBubbleCentresItsText() {
        // The vertical inset comes from py-1.5 around the line box, tighter than the 8 gap to the keys (P5, not P4).
        val centred = PaddingRule.Control.copy(boundaryOverGap = false)
        for (keys in listOf(emptyList(), listOf("⌘", "R"))) {
            audit(content = {
                // A plain trigger: an icon button would add its own tagged parts.
                HzTooltip("Run tests", shortcut = keys, initiallyOpen = true) { Box(Modifier.size(30.dp)) }
            }) {
                assertPadding("HzTooltip keys=$keys", HzTooltipTag, 8f, HzTags.Item, 0f, centred)
            }
        }
    }
}
