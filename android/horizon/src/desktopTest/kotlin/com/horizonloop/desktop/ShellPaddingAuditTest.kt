package com.horizonloop.desktop

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.horizonloop.core.audit.AuditShape
import com.horizonloop.core.audit.PaddingRule
import org.junit.Test

/**
 * HorizonUI's padding rules (P2–P6, `horizon-gpui/skills/horizon-gpui/references/padding.md`) on the shell's
 * containers: title bar and its chips, dock bar buttons, dock panel header, editor tabs, status bar and its items.
 */
class ShellPaddingAuditTest {
    /** Content centred both ways; the vertical inset comes from the control height (P5), not padding. */
    private val centred = PaddingRule.Control.copy(boundaryOverGap = false)

    /** Each [container] rect against the [items] rects inside it. */
    private fun Bounds.each(name: String, containerTag: String, radius: Float, itemTag: String, rule: PaddingRule) {
        val containers = all(containerTag)
        check(containers.isNotEmpty()) { "no $containerTag" }
        val items = all(itemTag)
        for ((i, box) in containers.withIndex()) {
            val inside = items.filter { box.contains(it.center) && it.width > 0f }
            com.horizonloop.core.audit.assertPadding("$name #$i", AuditShape(box, radius), shapes(inside, 0f), rule)
        }
    }

    @Test fun titleBarCentresItsRowAndChipsPadEvenly() {
        for (compact in listOf(false, true)) {
            audit(compact, {
                HzTitleBar(
                    Modifier.width(1144.dp), project = "kotlin-service", branch = "feature/rate-table", aiActive = true, onStop = {},
                    runWidget = { HzRunControl(status = HzRunStatus.Running, configurations = listOf("InvoiceServiceTest")) },
                )
            }) {
                // Keys (30) and chips (28) centred in the 44 bar, 12 from its ends.
                val bar = one(HzTitleBarTags.Bar)
                val keys = all(HzTags.Key)
                com.horizonloop.core.audit.assertPadding("HzTitleBar", AuditShape(bar, 0f), shapes(keys, 0f), PaddingRule.Row)
                // Chips: 12 each side of their content, centred.
                each("HzTitleBar chip", HzTags.Key, PILL, HzTags.Item, centred)
            }
        }
    }

    @Test fun dockBarButtonsCentreTheirIcon() {
        audit(content = {
            HzDockBar(listOf(HzStripeItem("files", "Files", HzIcons.FolderTree), HzStripeItem("git", "History", HzIcons.GitCommit)), Modifier.height(200.dp), defaultActive = "files")
        }) {
            each("HzDockBar button", HzDockTags.Button, 8f, HzTags.Item, centred)
            // The 32 buttons sit 6 in from the 44 bar's sides.
            val bar = one(HzDockTags.Bar)
            for (b in all(HzDockTags.Button)) {
                check(b.left - bar.left == bar.right - b.right) { "HzDockBar button off centre: $b in $bar" }
            }
        }
    }

    @Test fun dockPanelHeaderCentresItsRow() {
        for (compact in listOf(false, true)) {
            audit(compact, {
                HzDockPanel(
                    "Files", Modifier.size(256.dp, 200.dp),
                    tools = { HzIconButton(HzIcons.Locate, "Reveal", {}, size = HzSize.Sm) },
                ) { HzText("body") }
            }) {
                each("HzDockPanel header", HzDockTags.Header, 0f, HzTags.Item, PaddingRule.Row)
            }
        }
    }

    @Test fun editorTabsCentreTheirContentVertically() {
        audit(content = {
            HzEditorTabs(listOf(HzEditorTab("a", "InvoiceService.kt", dirty = true), HzEditorTab("b", "README.md", pinned = true)))
        }) {
            each("HzEditorTabs tab", HzEditorTabsTags.Tab, 8f, HzTags.Item, PaddingRule.Row)
            val strip = one(HzEditorTabsTags.Strip)
            for (t in all(HzEditorTabsTags.Tab)) {
                check(t.top - strip.top == strip.bottom - t.bottom) { "HzEditorTabs tab off centre: $t in $strip" }
            }
        }
    }

    @Test fun statusBarItemsPadEvenlyAndTheBarCentresThem() {
        audit(content = {
            HzStatusBar(
                Modifier.width(900.dp),
                progress = HzStatusProgress("Indexing 62%", 62f),
                left = { HzStatusBarItem("2 warnings", icon = HzIcons.Warning, tone = HzTone.Warning) },
                right = {
                    HzStatusBarItem("42:18", mono = true)
                    HzStatusBarItem("feature/rate-table", icon = HzIcons.GitBranch)
                    HzStatusBarItem("Apollo · idle", leading = { HzStatusDot(HzStatus.Idle, pulse = false) })
                },
            )
        }) {
            each("HzStatusBarItem", HzStatusBarTags.Item, PILL, HzTags.Item, centred)
            val bar = one(HzStatusBarTags.Bar)
            val cells = all(HzStatusBarTags.Item) + all(HzStatusBarTags.Progress)
            com.horizonloop.core.audit.assertPadding("HzStatusBar", AuditShape(bar, 0f), shapes(cells, 0f), PaddingRule.Row)
        }
    }
}
