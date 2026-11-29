package com.horizonloop.desktop

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import com.horizonloop.core.audit.AuditShape
import com.horizonloop.core.audit.PaddingRule
import org.junit.Test

/** The one [HzTags.Key] row and the [HzTags.Item]s inside it (the sidebar header's button has items too). */
private fun Bounds.rowPadding(name: String, radius: Float, rule: PaddingRule) {
    val row = one(HzTags.Key)
    val items = all(HzTags.Item).filter { row.contains(it.center) }
    com.horizonloop.core.audit.assertPadding(name, AuditShape(row, radius), shapes(items, 0f), rule)
}

/**
 * HorizonUI's padding rules (`horizon-gpui/skills/horizon-gpui/references/padding.md`) on the navigation components:
 * the pill tab well, tab triggers, sidebar rows, tree rows and the counter, in both densities.
 */
class NavPaddingAuditTest {
    private val centred = PaddingRule.Control.copy(boundaryOverGap = false)
    private val densities = listOf(false, true)

    @Test fun pillTabWellPadsEvenly() {
        for (compact in densities) {
            for (size in HzTabsSize.entries) {
                audit(compact, {
                    HzTabs(
                        listOf(HzTabItem("a", "Overview"), HzTabItem("b", "Changes", count = 12), HzTabItem("c", "Checks")),
                        size = size,
                    )
                }) {
                    // A pill well padded 3 around pill triggers 2 apart: concentric (well radius − 3 = trigger radius).
                    assertPadding("HzTabs pill $size", HzTags.Tray, PILL, HzTags.Key, PILL, PaddingRule.Uniform)
                }
            }
        }
    }

    @Test fun tabTriggersCentreTheirContent() {
        for (variant in HzTabsVariant.entries) {
            for (size in HzTabsSize.entries) {
                audit(content = { HzTabs(listOf(HzTabItem("runs", "Runs", HzIcons.Play, count = 4)), variant = variant, size = size) }) {
                    assertPadding("HzTabs trigger $variant $size", HzTags.Key, PILL, HzTags.Item, 0f, centred)
                }
            }
        }
    }

    @Test fun sidebarRowsCentreVertically() {
        for (compact in densities) {
            val rows = listOf(
                HzSidebarItem("search", "Search", HzIcons.Search, shortcut = listOf("⌘", "K")),
                HzSidebarItem("settings", "Settings", HzIcons.Settings, badge = "2"),
                HzSidebarItem("projects", "Projects", HzIcons.Folder, children = listOf(HzSidebarItem("k", "kotlin-service"))),
            )
            for (row in rows) {
                audit(compact, { HzSidebar(listOf(HzSidebarSection("s", null, listOf(row)))) }) {
                    rowPadding("HzSidebar row ${row.id}", 8f, PaddingRule.Row)
                }
            }
            audit(compact, { HzSidebar(listOf(HzSidebarSection("s", null, rows.take(1))), collapsed = true) }) {
                rowPadding("HzSidebar rail row", 8f, centred)
            }
        }
    }

    @Test fun treeRowsCentreVertically() {
        for (compact in densities) {
            val nodes = listOf(
                HzTreeNode("a", "Main.kt", HzFileKind.Kotlin, status = HzTreeStatus.Modified),
                HzTreeNode("b", "src", HzFileKind.Folder, children = listOf(HzTreeNode("c", "x.kt", HzFileKind.Kotlin))),
            )
            for (node in nodes) {
                audit(compact, { HzTree(listOf(node), Modifier.width(240.dp)) }) {
                    assertPadding("HzTree row ${node.label}", HzTags.Key, 6f, HzTags.Item, 0f, PaddingRule.Row)
                }
            }
        }
    }

    @Test fun counterCentresItsCount() {
        // Two and more figures: 4 padding each side of the count.
        for (count in listOf(12, 120)) {
            audit(content = { HzCounter(count, Modifier.testTag("counter")) }) {
                assertPadding("HzCounter $count", "counter", PILL, HzTags.Item, 0f, centred)
            }
        }
        // One figure: the 16 minimum width centres it; an odd leftover splits 1px unevenly on the 1x test grid.
        audit(content = { HzCounter(4, Modifier.testTag("counter")) }) {
            val box = one("counter")
            check(box.width == 16f && box.height == 16f) { "HzCounter 4 is ${box.width} x ${box.height}" }
            assertPadding("HzCounter 4", "counter", PILL, HzTags.Item, 0f, centred.copy(centredX = false))
            val text = all(HzTags.Item).single()
            check(kotlin.math.abs((text.left - box.left) - (box.right - text.right)) <= 1f) { "HzCounter 4 is off centre: $text in $box" }
        }
    }
}
