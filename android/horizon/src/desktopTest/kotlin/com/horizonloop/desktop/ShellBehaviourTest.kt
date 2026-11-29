package com.horizonloop.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Keyboard and pointer behaviour of the shell: split pane, editor tabs, dock bar and panel, app frame, run control, editor. */
@OptIn(ExperimentalTestApi::class)
class ShellBehaviourTest {
    private fun ComposeUiTest.show(content: @Composable () -> Unit) =
        setContent { HzTheme(dark = false, reducedMotion = true) { content() } }

    private fun ComposeUiTest.divider() = onNodeWithTag(HzSplitTags.Divider, useUnmergedTree = true)

    @Test fun splitPaneResizesWithTheKeyboardWithinItsBounds() = runComposeUiTest {
        var size by mutableStateOf(130.dp)
        show {
            Box(Modifier.size(600.dp, 200.dp)) {
                HzSplitPane({}, {}, size = size, onSizeChange = { size = it }, min = 80.dp, max = 240.dp, label = "Resize sidebar")
            }
        }
        divider().requestFocus()
        divider().performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(146.dp, size)
        divider().performKeyInput { pressKey(Key.DirectionLeft); pressKey(Key.DirectionUp) }
        assertEquals(114.dp, size)
        divider().performKeyInput { pressKey(Key.MoveEnd) }
        assertEquals(240.dp, size)
        divider().performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals("clamped at max", 240.dp, size)
        divider().performKeyInput { pressKey(Key.MoveHome) }
        assertEquals(80.dp, size)
        waitForIdle()
        assertEquals(80.dp.value, onNodeWithTag(HzSplitTags.First, useUnmergedTree = true).fetchSemanticsNode().size.width / density.density, 0.5f)
    }

    @Test fun splitPaneWithASecondFixedPaneMovesTheDividerWithTheArrow() = runComposeUiTest {
        var size by mutableStateOf(220.dp)
        show {
            Box(Modifier.size(600.dp, 200.dp)) {
                HzSplitPane({}, {}, size = size, onSizeChange = { size = it }, fixed = HzSplitFixed.Second, min = 120.dp, max = 480.dp, bare = true)
            }
        }
        divider().requestFocus()
        divider().performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals("the divider moves right, so the second pane shrinks", 204.dp, size)
    }

    @Test fun splitPaneDragsAndCollapses() = runComposeUiTest {
        var size by mutableStateOf(200.dp)
        var collapsed by mutableStateOf(false)
        show {
            Box(Modifier.size(600.dp, 200.dp)) {
                HzSplitPane({}, {}, size = size, onSizeChange = { size = it }, collapsed = collapsed, bare = true)
            }
        }
        val d = density.density
        divider().performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(30f * d, 0f))
            moveBy(Offset(30f * d, 0f))
            release()
        }
        waitForIdle()
        assertTrue("dragged right by up to 60 (less the slop): $size", size > 200.dp && size <= 260.dp)
        collapsed = true
        waitForIdle()
        divider().assertDoesNotExist()
        assertEquals(0f, onNodeWithTag(HzSplitTags.First, useUnmergedTree = true).fetchSemanticsNode().size.width.toFloat())
    }

    private val tabs = listOf(
        HzEditorTab("invoice", "InvoiceService.kt", dirty = true),
        HzEditorTab("rates", "RateTable.kt"),
        HzEditorTab("json", "rates.json", preview = true),
        HzEditorTab("readme", "README.md", pinned = true),
    )

    @Test fun editorTabsMoveFocusWithArrowsAndActivateOnEnter() = runComposeUiTest {
        var active by mutableStateOf("invoice")
        show { HzEditorTabs(tabs, active = active, onActiveChange = { active = it }) }
        onNodeWithText("InvoiceService.kt").requestFocus()
        onNodeWithText("InvoiceService.kt").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        onNodeWithText("RateTable.kt").assertIsFocused()
        assertEquals("arrows move focus, not the selection", "invoice", active)
        onNodeWithText("RateTable.kt").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("rates", active)
        onNodeWithText("RateTable.kt").performKeyInput { pressKey(Key.DirectionLeft); pressKey(Key.DirectionLeft) }
        waitForIdle()
        onNodeWithText("README.md").assertIsFocused()
        onNodeWithText("README.md").performKeyInput { pressKey(Key.MoveHome) }
        waitForIdle()
        onNodeWithText("InvoiceService.kt").assertIsFocused()
        onNodeWithText("RateTable.kt").performClick()
        waitForIdle()
        onNodeWithText("RateTable.kt").assertIsSelected()
        onNodeWithText("InvoiceService.kt").assertIsNotSelected()
    }

    @Test fun editorTabsCloseFromTheKeyboardAndKeepFocusInTheStrip() = runComposeUiTest {
        var open by mutableStateOf(tabs)
        show { HzEditorTabs(open, onClose = { id -> open = open.filter { it.id != id } }) }
        // A click makes a tab the strip's tab stop (arrows reach the others).
        onNodeWithText("RateTable.kt").performClick()
        onNodeWithText("RateTable.kt").requestFocus()
        onNodeWithText("RateTable.kt").performKeyInput { pressKey(Key.Delete) }
        waitForIdle()
        assertEquals(listOf("invoice", "json", "readme"), open.map { it.id })
        onNodeWithText("rates.json").assertIsFocused()
        onNodeWithText("rates.json").performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.W) } }
        waitForIdle()
        assertEquals("Ctrl+W closes the focused tab", listOf("invoice", "readme"), open.map { it.id })
        onNodeWithText("README.md").assertIsFocused()
        onNodeWithText("README.md").performKeyInput { withKeyDown(Key.MetaLeft) { pressKey(Key.W) } }
        waitForIdle()
        assertEquals("pinned tabs stay", listOf("invoice", "readme"), open.map { it.id })
        onNodeWithContentDescription("Close InvoiceService.kt").performClick()
        waitForIdle()
        assertEquals(listOf("readme"), open.map { it.id })
        onNodeWithContentDescription("Close README.md").assertDoesNotExist()
    }

    private val stripe = listOf(
        HzStripeItem("files", "Files", HzIcons.FolderTree),
        HzStripeItem("history", "History", HzIcons.GitCommit),
        HzStripeItem("issues", "Issues", HzIcons.Warning, badge = 3),
    )

    @Test fun dockBarOpensOneToolWindowAndClosesItOnASecondClick() = runComposeUiTest {
        val changes = mutableListOf<String?>()
        show { HzDockBar(stripe, defaultActive = "files", onActiveChange = { changes += it }) }
        onNodeWithContentDescription("Files").assertIsSelected()
        onNodeWithContentDescription("History").performClick()
        waitForIdle()
        onNodeWithContentDescription("History").assertIsSelected()
        onNodeWithContentDescription("Files").assertIsNotSelected()
        onNodeWithContentDescription("History").performClick()
        waitForIdle()
        onNodeWithContentDescription("History").assertIsNotSelected()
        assertEquals(listOf("history", null), changes)
        onNodeWithContentDescription("Issues, 3").assertExists()
    }

    @Test fun dockBarIsOneTabStopWithArrowKeysAndReportsPresses() = runComposeUiTest {
        var pressed by mutableStateOf(setOf("files", "issues"))
        show { HzDockBar(stripe, pressed = pressed, onPress = { id, next -> pressed = if (next) pressed + id else pressed - id }) }
        onNodeWithContentDescription("Files").requestFocus()
        onNodeWithContentDescription("Files").performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        onNodeWithContentDescription("History").assertIsFocused()
        onNodeWithContentDescription("History").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(setOf("files", "issues", "history"), pressed)
        onNodeWithContentDescription("Issues, 3").performClick()
        waitForIdle()
        assertEquals(setOf("files", "history"), pressed)
    }

    @Test fun dockPanelHidesAndSwitchesTabs() = runComposeUiTest {
        var hidden = 0
        var tab = ""
        show {
            HzDockPanel(
                "Issues", Modifier.width(288.dp).height(300.dp),
                tabs = listOf(HzDockPanelTab("file", "This file", 3), HzDockPanelTab("project", "All files")),
                onActiveTabChange = { tab = it }, onHide = { hidden++ },
            ) { HzText("3 warnings in InvoiceService.kt") }
        }
        onNodeWithText("This file").assertIsSelected()
        onNodeWithText("All files").performClick()
        waitForIdle()
        assertEquals("project", tab)
        onNodeWithText("3 warnings in InvoiceService.kt").assertExists()
        onNodeWithContentDescription("Hide").performClick()
        assertEquals(1, hidden)
    }

    @Composable
    private fun Frame(state: HzAppFrameState, presses: MutableList<String>) {
        HzAppFrame(
            Modifier.size(1100.dp, 640.dp), state = state,
            left = { HzDockPanel("Project") { HzText("tree") } },
            right = { HzDockPanel("Chat") { HzText("chat") } },
            bottom = { HzDockPanel("Output") { HzText("output") } },
            onToolWindowPress = { side, id, next -> presses += "$side:$id:$next" },
        ) { HzText("editor") }
    }

    @Test fun appFrameDockBarsOpenAndCloseThePanels() = runComposeUiTest {
        val state = HzAppFrameState()
        val presses = mutableListOf<String>()
        show { Frame(state, presses) }
        onNodeWithContentDescription("Files").assertIsSelected()
        onNodeWithContentDescription("Console").assertIsSelected()
        onNodeWithContentDescription("Apollo").assertIsSelected()
        onNodeWithContentDescription("Files").performClick()
        waitForIdle()
        assertFalse(state.leftOpen)
        onNodeWithTag(HzAppFrameTags.Left, useUnmergedTree = true).assertDoesNotExist()
        onNodeWithContentDescription("Issues").performClick()
        waitForIdle()
        assertEquals("pressing the other bottom tool switches it and keeps the panel", HzBottomTool.Issues, state.bottomTool)
        assertTrue(state.bottomOpen)
        onNodeWithContentDescription("Issues").assertIsSelected()
        onNodeWithContentDescription("Console").assertIsNotSelected()
        onNodeWithContentDescription("Apollo").performClick()
        waitForIdle()
        assertFalse(state.rightOpen)
        onNodeWithContentDescription("Database").performClick()
        assertEquals(listOf("Left:files:false", "Left:issues:true", "Right:apollo:false", "Right:database:true"), presses)
    }

    /** The panels' Hide buttons in composition order: left, bottom, right. */
    private fun ComposeUiTest.hideButtons() = onAllNodes(hasContentDescription("Hide"))

    @Test fun appFramePanelHideCollapsesItsSlot() = runComposeUiTest {
        val state = HzAppFrameState()
        show { Frame(state, mutableListOf()) }
        onNodeWithText("output").assertExists()
        assertEquals(3, hideButtons().fetchSemanticsNodes().size)
        hideButtons()[1].performClick()
        waitForIdle()
        assertFalse("the bottom panel's Hide closed its slot", state.bottomOpen)
        onNodeWithText("output").assertDoesNotExist()
        onNodeWithTag(HzAppFrameTags.Bottom, useUnmergedTree = true).assertDoesNotExist()
        onNodeWithContentDescription("Console").assertIsNotSelected()
        onNodeWithContentDescription("Console").performClick()
        waitForIdle()
        onNodeWithText("output").assertExists()
    }

    @Test fun appFrameF6CyclesTheRegions() = runComposeUiTest {
        val state = HzAppFrameState()
        show { Frame(state, mutableListOf()) }
        onNodeWithContentDescription("Files").requestFocus()
        onNode(isFocused()).performKeyInput { pressKey(Key.F6) }
        waitForIdle()
        // Left stripe → left panel: its first focusable control, the Hide button.
        hideButtons()[0].assertIsFocused()
        onNode(isFocused()).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.F6) } }
        waitForIdle()
        onNodeWithContentDescription("Files").assertIsFocused()
    }

    @Test fun runControlSwitchesConfigurations() = runComposeUiTest {
        var config by mutableStateOf("InvoiceServiceTest")
        var runs = 0
        show {
            HzRunControl(
                configuration = config, configurations = listOf("InvoiceServiceTest", "RateTableTest"),
                onConfigurationChange = { config = it }, onRun = { runs++ },
            )
        }
        onNodeWithContentDescription("InvoiceServiceTest, configuration").performClick()
        waitForIdle()
        onNodeWithText("RateTableTest").performClick()
        waitForIdle()
        assertEquals("RateTableTest", config)
        onNodeWithContentDescription("Run").performClick()
        assertEquals(1, runs)
    }

    @Test fun codeEditorTogglesBreakpointsByPointerAndKeyboard() = runComposeUiTest {
        val toggled = mutableListOf<Int>()
        show {
            HzCodeEditor(
                hzHighlight("val a = 1\nval b = 2\nval c = 3", HzCodeLanguage.Kotlin), Modifier.size(400.dp, 200.dp),
                caretLine = 2, defaultBreakpoints = setOf(1), onToggleBreakpoint = { toggled += it },
            )
        }
        onNodeWithContentDescription("Toggle breakpoint on line 1").assertIsSelected()
        onNodeWithContentDescription("Toggle breakpoint on line 3").performClick()
        waitForIdle()
        onNodeWithContentDescription("Toggle breakpoint on line 3").assertIsSelected()
        onNodeWithContentDescription("Toggle breakpoint on line 2").requestFocus()
        onNode(isFocused()).performKeyInput { pressKey(Key.DirectionUp) }
        waitForIdle()
        onNodeWithContentDescription("Toggle breakpoint on line 1").assertIsFocused()
        onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNodeWithContentDescription("Toggle breakpoint on line 1").assertIsNotSelected()
        assertEquals(listOf(3, 1), toggled)
    }

    @Test fun highlighterRoundTripsAndClassifies() {
        val samples = mapOf(
            HzCodeLanguage.Kotlin to "@Service\nclass A(val rates: RateTable) {\n    /** doc */\n    fun post(x: Int) = rates.lookup(\"EUR\") // c\n    val f = rate.factor\n    const val MAX = 0x1F\n}",
            HzCodeLanguage.TypeScript to "export const a = `t` + 'q' // x\nfunction f() { return null }",
            HzCodeLanguage.Json to "{\n  \"currency\": \"EUR\", \"factor\": 1.08, \"open\": \"unterminated\n}",
            HzCodeLanguage.Python to "def f(self):\n    return \"\"\"doc\"\"\"  # c",
            HzCodeLanguage.Bash to "echo \$HOME \${PATH} # comment\nx=a#b",
            HzCodeLanguage.Rust to "#[derive(Debug)]\nfn main() { let s = \"x\"; }",
            HzCodeLanguage.Go to "func main() { s := `raw`; c := 'x' }",
            HzCodeLanguage.Diff to "@@ -1 +1 @@\n-old\n+new",
            HzCodeLanguage.Plain to "plain\n\ntext",
        )
        for ((lang, code) in samples) {
            assertEquals("$lang round trip", code, hzHighlight(code, lang).joinToString("\n") { it.text })
        }
        val kotlin = hzHighlight(samples.getValue(HzCodeLanguage.Kotlin), HzCodeLanguage.Kotlin).flatMap { it.tokens }
        fun kind(text: String) = kotlin.first { it.text == text }.kind
        assertEquals(HzSyntax.Annotation, kind("@Service"))
        assertEquals(HzSyntax.Keyword, kind("class"))
        assertEquals(HzSyntax.Type, kind("RateTable"))
        assertEquals(HzSyntax.Doc, kind("/** doc */"))
        assertEquals(HzSyntax.Function, kind("post"))
        assertEquals("a call wins over a member, as on the web", HzSyntax.Function, kind("lookup"))
        assertEquals(HzSyntax.Field, kind("factor"))
        assertEquals(HzSyntax.String, kind("\"EUR\""))
        assertEquals(HzSyntax.Comment, kind("// c"))
        assertEquals(HzSyntax.Constant, kind("MAX"))
        assertEquals(HzSyntax.Number, kind("0x1F"))
        val json = hzHighlight(samples.getValue(HzCodeLanguage.Json), HzCodeLanguage.Json).flatMap { it.tokens }
        assertEquals(HzSyntax.Field, json.first { it.text == "\"currency\"" }.kind)
        assertEquals(HzSyntax.String, json.first { it.text == "\"EUR\"" }.kind)
        val diff = hzHighlight(samples.getValue(HzCodeLanguage.Diff), HzCodeLanguage.Diff)
        assertEquals(listOf(null, HzDiff.Remove, HzDiff.Add), diff.map { it.diff })
    }

    @Test fun statusBarItemsClickAndShowTheirTooltipOnFocus() = runComposeUiTest {
        var clicks = 0
        show {
            HzStatusBar(
                left = { HzStatusBarItem("2 warnings", icon = HzIcons.Warning, tone = HzTone.Warning, tooltip = "Open problems") },
                right = { HzStatusBarItem("accent", tone = HzTone.Accent, onClick = { clicks++ }) },
            )
        }
        onNodeWithText("accent").performClick()
        assertEquals(1, clicks)
        onAllNodesWithTag(HzStatusBarTags.Item, useUnmergedTree = true)[0].requestFocus()
        waitForIdle()
        onNodeWithText("Open problems").assertExists()
    }
}
