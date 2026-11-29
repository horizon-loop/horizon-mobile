package com.horizonloop.desktop

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Keyboard and pointer behaviour of the menus and the tooltip (web Radix DropdownMenu, ContextMenu, Tooltip). */
@OptIn(ExperimentalTestApi::class)
class MenusBehaviourTest {
    private val log = mutableListOf<String>()

    private fun items() = listOf(
        HzMenuItem.Item("copy-path", "Copy path", HzIcons.Copy, shortcut = "⌘⇧C") { log += "copy-path" },
        HzMenuItem.Item("copy-link", "Copy link", HzIcons.Link) { log += "copy-link" },
        HzMenuItem.Item("open", "Open in new window", HzIcons.ExternalLink, enabled = false) { log += "open" },
        HzMenuItem.Submenu(
            "edit", "Edit", HzIcons.Edit,
            listOf(
                HzMenuItem.Item("rename", "Rename", shortcut = "F2") { log += "rename" },
                HzMenuItem.Item("duplicate", "Duplicate", shortcut = "⌘D") { log += "duplicate" },
            ),
        ),
        HzMenuItem.Separator("s1"),
        HzMenuItem.Checkbox("wrap", "Wrap lines", checked = true) { log += "wrap=$it" },
        HzMenuItem.Separator("s2"),
        HzMenuItem.Item("delete", "Delete", HzIcons.Trash, danger = true) { log += "delete" },
    )

    private fun ComposeUiTest.show(content: @Composable () -> Unit) {
        setContent { HzTheme(dark = false, reducedMotion = true) { Box(Modifier.size(800.dp, 600.dp)) { content() } } }
        waitForIdle()
    }

    private fun ComposeUiTest.menuOpen() = onAllNodesWithTag(HzTags.Tray, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /** The open menu's tray: key input goes to the focused panel of its popup. */
    private fun ComposeUiTest.menu(): SemanticsNodeInteraction = onAllNodesWithTag(HzTags.Tray, useUnmergedTree = true).let {
        it[0]
    }

    private fun ComposeUiTest.keys(vararg keys: Long) {
        for (k in keys) {
            menu().performKeyInput { pressKey(Key(k)) }
            waitForIdle()
        }
    }

    private fun ComposeUiTest.openDropdown() {
        show { HzDropdownMenu(items()) }
        onNodeWithContentDescription("More actions").performClick()
        waitForIdle()
        assertTrue("menu opens on click", menuOpen())
    }

    @Test fun arrowsSkipDisabledRowsAndEnterSelects() = runComposeUiTest {
        openDropdown()
        // Copy path, Copy link, (Open in new window is disabled), Edit, Wrap lines.
        keys(Key.DirectionDown.keyCode, Key.DirectionDown.keyCode, Key.DirectionDown.keyCode, Key.DirectionDown.keyCode, Key.Enter.keyCode)
        assertEquals(listOf("wrap=false"), log)
        assertTrue("selecting closes the menu", !menuOpen())
    }

    @Test fun arrowsDoNotWrap() = runComposeUiTest {
        openDropdown()
        keys(Key.DirectionUp.keyCode, Key.DirectionDown.keyCode, Key.Enter.keyCode)
        // Up from nothing lands on the last row; Down there stays (Radix loop={false}).
        assertEquals(listOf("delete"), log)
    }

    @Test fun homeAndEndJump() = runComposeUiTest {
        openDropdown()
        keys(Key.MoveEnd.keyCode, Key.MoveHome.keyCode, Key.Spacebar.keyCode)
        assertEquals(listOf("copy-path"), log)
    }

    @Test fun rightOpensSubmenuAtItsFirstRowAndLeftClosesIt() = runComposeUiTest {
        openDropdown()
        keys(Key.DirectionDown.keyCode, Key.DirectionDown.keyCode, Key.DirectionDown.keyCode, Key.DirectionRight.keyCode)
        assertEquals("submenu opens beside the menu", 2, onAllNodesWithTag(HzTags.Tray, useUnmergedTree = true).fetchSemanticsNodes().size)
        keys(Key.DirectionDown.keyCode, Key.Enter.keyCode)
        assertEquals(listOf("duplicate"), log)
        assertTrue(!menuOpen())

        log.clear()
        onNodeWithContentDescription("More actions").performClick()
        waitForIdle()
        keys(Key.DirectionDown.keyCode, Key.DirectionDown.keyCode, Key.DirectionDown.keyCode, Key.DirectionRight.keyCode, Key.DirectionLeft.keyCode)
        assertEquals("Left closes the submenu", 1, onAllNodesWithTag(HzTags.Tray, useUnmergedTree = true).fetchSemanticsNodes().size)
        keys(Key.DirectionUp.keyCode, Key.Enter.keyCode)
        assertEquals(listOf("copy-link"), log)
    }

    @Test fun submenuAlignsItsFirstRowWithItsTrigger() = runComposeUiTest {
        openDropdown()
        keys(Key.DirectionDown.keyCode, Key.DirectionDown.keyCode, Key.DirectionDown.keyCode, Key.DirectionRight.keyCode)
        val trigger = onNodeWithText("Edit").fetchSemanticsNode().boundsInWindow
        val first = onNodeWithText("Rename").fetchSemanticsNode().boundsInWindow
        assertEquals(trigger.top, first.top, 1f)
        // 4 right of the trigger row, then the submenu's own 8 padding.
        assertEquals(trigger.right + 12 * density.density, first.left, 1f)
    }

    @Test fun hoveringASubmenuRowOpensItAndItsRowsTakeClicks() = runComposeUiTest {
        openDropdown()
        onNodeWithText("Edit").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(150)
        waitForIdle()
        assertEquals("submenu opens on hover", 2, onAllNodesWithTag(HzTags.Tray, useUnmergedTree = true).fetchSemanticsNodes().size)
        onNodeWithText("Rename").performMouseInput { moveTo(center); click(center) }
        waitForIdle()
        assertEquals(listOf("rename"), log)
        assertTrue(!menuOpen())
    }

    @Test fun hoveringASiblingClosesTheSubmenu() = runComposeUiTest {
        openDropdown()
        onNodeWithText("Edit").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(150)
        waitForIdle()
        onNodeWithText("Copy link").performMouseInput { moveTo(center) }
        waitForIdle()
        assertEquals(1, onAllNodesWithTag(HzTags.Tray, useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test fun typeaheadJumpsToMatchingRow() = runComposeUiTest {
        openDropdown()
        keys(Key.D.keyCode, Key.Enter.keyCode)
        assertEquals(listOf("delete"), log)
    }

    @Test fun escapeClosesTheWholeMenu() = runComposeUiTest {
        openDropdown()
        keys(Key.DirectionDown.keyCode, Key.DirectionDown.keyCode, Key.DirectionDown.keyCode, Key.DirectionRight.keyCode, Key.Escape.keyCode)
        assertTrue(!menuOpen())
        assertTrue(log.isEmpty())
    }

    @Test fun keyboardOpensFromTheTriggerWithFirstRowHighlighted() = runComposeUiTest {
        show { HzDropdownMenu(items()) }
        onNodeWithContentDescription("More actions").requestFocus()
        onNodeWithContentDescription("More actions").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertTrue(menuOpen())
        keys(Key.Enter.keyCode)
        assertEquals(listOf("copy-path"), log)
    }

    @Test fun clickingRowsSelectsButNotDisabledOnes() = runComposeUiTest {
        openDropdown()
        onNodeWithText("Open in new window").performClick()
        waitForIdle()
        assertTrue("disabled rows do nothing", menuOpen() && log.isEmpty())
        onNodeWithText("Copy link").performClick()
        waitForIdle()
        assertEquals(listOf("copy-link"), log)
        assertTrue(!menuOpen())
    }

    @Test fun contextMenuOpensAtThePointerOnSecondaryClick() = runComposeUiTest {
        var opened = 0
        show {
            HzContextMenu(items(), Modifier.padding(start = 40.dp, top = 30.dp), onOpenChange = { if (it) opened++ }) {
                Box(Modifier.size(288.dp, 96.dp).testTag("target"))
            }
        }
        assertTrue(!menuOpen())
        val d = density.density
        onNodeWithTag("target").performMouseInput { rightClick(androidx.compose.ui.geometry.Offset(40f * d, 30f * d)) }
        waitForIdle()
        assertTrue(menuOpen())
        assertEquals(1, opened)
        // Radix: side right of the pointer, 2 away, aligned to its top.
        val tray = menu().fetchSemanticsNode().boundsInWindow
        assertEquals((40f + 40f + 2f) * density.density, tray.left, 1f)
        assertEquals((30f + 30f) * density.density, tray.top, 1f)
        keys(Key.DirectionDown.keyCode, Key.Enter.keyCode)
        assertEquals(listOf("copy-path"), log)
        assertTrue(!menuOpen())
    }

    @Test fun clickingTheTriggerAgainCloses() = runComposeUiTest {
        openDropdown()
        onNodeWithContentDescription("More actions").performMouseInput { click(center) }
        waitForIdle()
        assertTrue(!menuOpen())
    }

    @Test fun contextMenuOpensFromTheKeyboard() = runComposeUiTest {
        show {
            HzContextMenu(items()) {
                Box(Modifier.size(288.dp, 96.dp).testTag("target").focusable())
            }
        }
        onNodeWithTag("target").requestFocus()
        onNodeWithTag("target").performKeyInput {
            keyDown(Key.ShiftLeft)
            pressKey(Key.F10)
            keyUp(Key.ShiftLeft)
        }
        waitForIdle()
        assertTrue(menuOpen())
        // Opened from the keyboard: the first row is highlighted.
        keys(Key.Enter.keyCode)
        assertEquals(listOf("copy-path"), log)
    }

    @Test fun tooltipOpensAfterTheProviderDelayAndClosesOnLeave() = runComposeUiTest {
        show {
            Box(Modifier.padding(100.dp)) {
                HzTooltip("Run tests", shortcut = listOf("⌘", "R")) { HzIconButton(HzIcons.Play, "Run", {}, Modifier.testTag("trigger"), tooltip = false) }
            }
        }
        fun tip() = onAllNodesWithTag(HzTooltipTag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        mainClock.autoAdvance = false
        onNodeWithTag("trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(300)
        assertTrue("not before 400 ms", !tip())
        mainClock.advanceTimeBy(200)
        assertTrue("open after 400 ms", tip())
        onNodeWithTag("trigger").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(-200f, -200f)) }
        mainClock.advanceTimeBy(50)
        assertTrue("closes on leave", !tip())
        // Within the provider's 200 ms skip window the next hover opens at once.
        onNodeWithTag("trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(50)
        assertTrue("skip delay", tip())
    }

    @Test fun tooltipOpensOnKeyboardFocusAndEscapeClosesIt() = runComposeUiTest {
        show { HzTooltip("Run tests") { HzIconButton(HzIcons.Play, "Run", {}, Modifier.testTag("trigger"), tooltip = false) } }
        fun tip() = onAllNodesWithTag(HzTooltipTag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        onNodeWithTag("trigger").requestFocus()
        waitForIdle()
        assertTrue("focus opens at once", tip())
        onNodeWithTag("trigger").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertTrue("Escape closes", !tip())
    }
}
