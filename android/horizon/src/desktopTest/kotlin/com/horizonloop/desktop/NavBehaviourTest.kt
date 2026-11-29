package com.horizonloop.desktop

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Keyboard and pointer behaviour of tabs, sidebar and tree (web Radix tabs, `useRoving`, Tree key handling). */
@OptIn(ExperimentalTestApi::class)
class NavBehaviourTest {
    private fun ComposeUiTest.show(content: @Composable () -> Unit) =
        setContent { HzTheme(dark = false, reducedMotion = true) { content() } }

    private fun ComposeUiTest.key(text: String, k: Key) {
        onNodeWithText(text).performKeyInput { pressKey(k) }
        waitForIdle()
    }

    private val items = listOf(
        HzTabItem("overview", "Overview"),
        HzTabItem("changes", "Changes", count = 12),
        HzTabItem("build", "build.config", disabled = true),
        HzTabItem("files", "Files", closable = true),
    )

    @Test fun tabsMoveWithArrowsSkippingDisabledAndWrapping() = runComposeUiTest {
        var value by mutableStateOf("overview")
        val closed = mutableListOf<String>()
        show { HzTabs(items, value = value, onValueChange = { value = it }, onClose = { closed += it }) }
        onNodeWithText("Overview").requestFocus()
        onNodeWithText("Overview").assertIsFocused()
        key("Overview", Key.DirectionRight)
        assertEquals("changes", value)
        onNodeWithText("Changes").assertIsFocused().assertIsSelected()
        key("Changes", Key.DirectionRight)
        assertEquals("disabled tab skipped", "files", value)
        key("Files", Key.DirectionRight)
        assertEquals("wraps to the first", "overview", value)
        key("Overview", Key.DirectionLeft)
        assertEquals("wraps to the last", "files", value)
        key("Files", Key.MoveHome)
        assertEquals("overview", value)
        key("Overview", Key.MoveEnd)
        assertEquals("files", value)
        key("Files", Key.Delete)
        assertEquals(listOf("files"), closed)
    }

    @Test fun tabsSelectOnClickAndShowOnlyTheActivePanel() = runComposeUiTest {
        show {
            HzTabs(items.take(2)) {
                HzTabPanel("overview", "Overview of the current run.")
                HzTabPanel("changes", "12 files changed across 3 modules.")
            }
        }
        onNodeWithText("Overview of the current run.").assertExists()
        onNodeWithText("12 files changed across 3 modules.").assertDoesNotExist()
        onNodeWithText("Changes").performClick()
        waitForIdle()
        onNodeWithText("12 files changed across 3 modules.").assertExists()
        onNodeWithText("Overview of the current run.").assertDoesNotExist()
    }

    private val tree = listOf(
        HzTreeNode(
            "app", "app", HzFileKind.Module,
            children = listOf(
                HzTreeNode(
                    "src", "src", HzFileKind.Folder,
                    children = listOf(
                        HzTreeNode("main", "Main.kt", HzFileKind.Kotlin),
                        HzTreeNode("locked", "locked.kt", HzFileKind.Kotlin, disabled = true),
                        HzTreeNode("router", "Router.kt", HzFileKind.Kotlin),
                    ),
                ),
                HzTreeNode("readme", "README.md", HzFileKind.Md),
            ),
        ),
    )

    @Test fun treeKeysMoveExpandCollapseAndActivate() = runComposeUiTest {
        var selected by mutableStateOf("app")
        var expanded by mutableStateOf(setOf("app"))
        val activated = mutableListOf<String>()
        show {
            HzTree(
                tree, Modifier.width(300.dp), expanded = expanded, onExpandedChange = { expanded = it },
                selected = selected, onSelectedChange = { selected = it }, onActivate = { activated += it.id },
            )
        }
        onNodeWithText("app").requestFocus()
        key("app", Key.DirectionDown)
        assertEquals("selection follows focus", "src", selected)
        onNodeWithText("src").assertIsFocused()
        key("src", Key.DirectionRight)
        assertEquals("Right expands", setOf("app", "src"), expanded)
        key("src", Key.DirectionRight)
        assertEquals("Right on an open parent moves to its first child", "main", selected)
        key("Main.kt", Key.DirectionDown)
        assertEquals("disabled rows are skipped", "router", selected)
        key("Router.kt", Key.DirectionLeft)
        assertEquals("Left on a leaf moves to the parent", "src", selected)
        key("src", Key.DirectionLeft)
        assertEquals("Left collapses", setOf("app"), expanded)
        onNodeWithText("Main.kt").assertDoesNotExist()
        key("src", Key.MoveEnd)
        assertEquals("readme", selected)
        key("README.md", Key.MoveHome)
        assertEquals("app", selected)
        key("app", Key.Enter)
        assertEquals(listOf("app"), activated)
        key("app", Key.R)
        assertEquals("typeahead", "readme", selected)
    }

    @Test fun treeClickSelectsAndDoubleClickToggles() = runComposeUiTest {
        var selected by mutableStateOf<String?>(null)
        show { HzTree(tree, Modifier.width(300.dp), defaultExpanded = setOf("app"), onSelectedChange = { selected = it }) }
        onNodeWithText("README.md").performClick()
        assertEquals("readme", selected)
        onNodeWithText("src").performClick()
        onNodeWithText("src").performClick()
        waitForIdle()
        onNodeWithText("Main.kt").assertExists()
    }

    private val sections = listOf(
        HzSidebarSection("top", null, listOf(HzSidebarItem("new", "New chat", HzIcons.Plus))),
        HzSidebarSection(
            "p", "Projects",
            listOf(
                HzSidebarItem("projects", "Projects", HzIcons.Folder, children = listOf(HzSidebarItem("k", "kotlin-service"))),
                HzSidebarItem("settings", "Settings", HzIcons.Settings, badge = "2"),
            ),
        ),
    )

    @Test fun sidebarKeysMoveAndActivate() = runComposeUiTest {
        var value by mutableStateOf<String?>(null)
        show { HzSidebar(sections, onValueChange = { value = it }) }
        onNodeWithText("New chat").requestFocus()
        key("New chat", Key.DirectionDown)
        onNodeWithText("Projects", substring = false).assertIsFocused()
        key("Projects", Key.Enter)
        onNodeWithText("kotlin-service").assertExists()
        key("Projects", Key.DirectionDown)
        onNodeWithText("kotlin-service").assertIsFocused()
        key("kotlin-service", Key.Spacebar)
        assertEquals("kotlin-service is the k row", "k", value)
        key("kotlin-service", Key.MoveEnd)
        key("Settings", Key.Enter)
        assertEquals("settings", value)
        key("Settings", Key.MoveHome)
        onNodeWithText("New chat").assertIsFocused()
    }

    @Test fun sidebarRailHidesLabelsAndToggles() = runComposeUiTest {
        var collapsed by mutableStateOf(true)
        show { HzSidebar(sections, collapsed = collapsed, onCollapsedChange = { collapsed = it }) }
        onNodeWithText("Settings").assertDoesNotExist()
        val expand = SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Expand sidebar"))
        onNode(expand).performClick()
        waitForIdle()
        assertTrue(!collapsed)
        onNodeWithText("Settings").assertExists()
        assertTrue(onAllNodes(hasText("PROJECTS")).fetchSemanticsNodes().isNotEmpty())
    }
}
