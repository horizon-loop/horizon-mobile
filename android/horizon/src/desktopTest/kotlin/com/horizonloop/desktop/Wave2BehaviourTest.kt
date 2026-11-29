package com.horizonloop.desktop

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.test.assertTextContains
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Keyboard and pointer behaviour of wave 2: data grid, track list, composer, tool runs, approval, model picker, settings. */
@OptIn(ExperimentalTestApi::class)
class Wave2BehaviourTest {
    private fun ComposeUiTest.show(content: @Composable () -> Unit) =
        setContent { HzTheme(dark = false, reducedMotion = true) { content() } }

    private class R(val id: String, val name: String, val ms: Int)

    private val rows = listOf(R("a", "Beta", 30), R("b", "alpha", 10), R("c", "Gamma2", 20))
    private val columns = listOf(
        HzColumn<R>("name", "Name", sortable = true, value = { it.name }),
        HzColumn<R>("ms", "Ms", sortable = true, width = 80.dp, value = { it.ms }),
    )

    @Test fun sortingAndNaturalOrder() {
        assertEquals(listOf("b", "c", "a"), hzSortRows(rows, columns, HzSort("ms")).map { it.id })
        assertEquals(listOf("a", "c", "b"), hzSortRows(rows, columns, HzSort("ms", descending = true)).map { it.id })
        assertEquals(listOf("b", "a", "c"), hzSortRows(rows, columns, HzSort("name")).map { it.id })
        assertTrue(hzCompare("Test2", "Test10") < 0)
        assertEquals(listOf(400f, 300f, 300f), hzTrackWidths(1000f, listOf(400f, null, null), listOf(60f, 60f, 60f)))
        assertEquals(listOf(180f, 150f), hzTrackWidths(200f, listOf(null, null), listOf(180f, 150f)))
    }

    @Test fun dataGridSortsFromItsHeaderAndSelectsWithTheKeyboard() = runComposeUiTest {
        val state = HzDataGridState()
        var activated: String? = null
        show { HzDataGrid(rows, columns, { it.id }, Modifier.width(400.dp), state = state, selectable = true, onRowActivate = { activated = it.id }) }
        onNodeWithContentDescription("Ms").performClick()
        assertEquals(HzSort("ms"), state.sort)
        onNodeWithContentDescription("Ms").performClick()
        assertEquals(HzSort("ms", descending = true), state.sort)
        onNodeWithContentDescription("Ms").performClick()
        assertNull(state.sort)
        val first = onAllNodesWithTag(HzDataGridTags.Row)[0]
        first.requestFocus()
        first.performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        assertEquals("b", state.focusRow)
        onAllNodesWithTag(HzDataGridTags.Row)[1].performKeyInput { pressKey(Key.Spacebar); pressKey(Key.Enter) }
        assertEquals(setOf("b"), state.selected)
        assertEquals("b", activated)
    }

    @Test fun trackListMovesAndActivatesWithTheKeyboard() = runComposeUiTest {
        var value by mutableStateOf("a")
        var activated: String? = null
        show {
            HzTrackList(
                listOf(HzTrackItem("a", "One"), HzTrackItem("b", "Two", disabled = true), HzTrackItem("c", "Three")),
                value = value, onValueChange = { value = it }, onActivate = { activated = it },
            )
        }
        val rows = onAllNodesWithTag(HzTags.Key)
        rows[0].requestFocus()
        rows[0].performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        rows[2].performKeyInput { pressKey(Key.Enter) }
        assertEquals("disabled rows are skipped", "c", value)
        assertEquals("c", activated)
    }

    @Test fun composerCompletesSlashCommandsAndSendsOnEnter() = runComposeUiTest {
        val text = TextFieldState()
        var sent: HzComposerSubmit? = null
        show { HzPromptComposer(Modifier.width(576.dp), text = text, onSubmit = { sent = it }) }
        val input = onNodeWithTag(HzComposerTags.Input)
        input.performTextInput("/te")
        waitForIdle()
        onNodeWithText("/test").assertExists()
        input.performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("/test ", text.text.toString())
        assertNull("choosing a command does not send", sent)
        input.performTextInput("now")
        input.performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Enter) } }
        assertNull("Shift+Enter does not send", sent)
        input.performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("/test now", sent?.text)
        assertEquals("", text.text.toString())
    }

    @Test fun mentionsBecomeAttachments() = runComposeUiTest {
        val text = TextFieldState()
        var atts by mutableStateOf(emptyList<HzAttachment>())
        show { HzPromptComposer(Modifier.width(576.dp), text = text, attachments = atts, onAttachmentsChange = { atts = it }) }
        onNodeWithTag(HzComposerTags.Input).performTextInput("Check @Rate")
        waitForIdle()
        onNodeWithTag(HzComposerTags.Input).performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        assertTrue(text.text.toString().startsWith("Check @RateTable.kt "))
        assertEquals(listOf("RateTable.kt"), atts.map { it.name })
        onNodeWithContentDescription("Remove RateTable.kt").performClick()
        assertTrue(atts.isEmpty())
    }

    @Test fun detectsTriggers() {
        assertEquals(HzComposerTrigger(true, "te", 0, 3), hzDetectTrigger("/te", 3))
        assertEquals(HzComposerTrigger(false, "Inv", 6, 10), hzDetectTrigger("Check @Inv", 10))
        assertNull(hzDetectTrigger("a/te", 4))
        assertEquals("1.9k", hzFormatTokens(1850))
        assertEquals("1.24M", hzFormatTokens(1_240_000))
        assertEquals("920ms", hzFormatDuration(920))
        assertEquals("5.1s", hzFormatDuration(5120))
    }

    @Test fun markdownParsesEveryBlock() {
        val blocks = hzParseMarkdown("Intro **b**\n\n### Head\n\n- one\n- two\n\n```kotlin\nval x = 1\n```\n\n| A | B |\n|---|---|\n| 1 | 2 |\n\n> quote")
        assertEquals(
            listOf(HzMdBlock.Paragraph::class, HzMdBlock.Heading::class, HzMdBlock.BulletList::class, HzMdBlock.Code::class, HzMdBlock.Table::class, HzMdBlock.Quote::class),
            blocks.map { it::class },
        )
        assertEquals("Say ", hzHideDangling("Say **"))
        assertTrue(!hzIsSafeUrl("javascript:alert(1)") && hzIsSafeUrl("https://example.com") && !hzIsSafeUrl("//evil"))
    }

    @Test fun toolRunOpensToItsArguments() = runComposeUiTest {
        show { HzToolRun(HzToolRunData("x", "edit_file", "Edit A.kt", HzToolStatus.Success, 340, args = listOf("path" to "billing/A.kt"))) }
        assertTrue(onAllNodesWithText("billing/A.kt").fetchSemanticsNodes().isEmpty())
        onNodeWithTag(HzToolRunTags.Trigger).performClick()
        waitForIdle()
        onNodeWithText("billing/A.kt").assertExists()
    }

    @Test fun permissionPromptOwnsItsKeys() = runComposeUiTest {
        var decision: Pair<HzPermissionDecision, String?>? = null
        show { HzPermissionPrompt(HzPermissionAction("bash", "Run tests", "./build test"), onDecision = { d, n -> decision = d to n }) }
        val root = onNodeWithTag(HzPermissionTags.Root)
        root.requestFocus()
        root.performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        val note = onNodeWithContentDescription("Tell Apollo what to do instead")
        note.performTextInput("unit tests only")
        note.performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(HzPermissionDecision.Deny to "unit tests only", decision)
        onNodeWithText("Denied").assertExists()
    }

    @Test fun permissionPromptAlwaysAllowsWithCmdEnter() = runComposeUiTest {
        var decision: HzPermissionDecision? = null
        show { HzPermissionPrompt(HzPermissionAction("bash", "Run tests", "./build test"), onDecision = { d, _ -> decision = d }) }
        val root = onNodeWithTag(HzPermissionTags.Root)
        root.requestFocus()
        root.performKeyInput { withKeyDown(Key.MetaLeft) { pressKey(Key.Enter) } }
        assertEquals(HzPermissionDecision.AllowAlways, decision)
    }

    @Test fun modelPickerChoosesFromItsList() = runComposeUiTest {
        var model by mutableStateOf("apollo-deep")
        show { HzModelPicker(value = model, onValueChange = { model = it }) }
        onNodeWithText("Apollo Deep").performClick()
        waitForIdle()
        onNodeWithText("Apollo Fast").performClick()
        waitForIdle()
        assertEquals("apollo-fast", model)
        onNodeWithText("Apollo Fast").performClick()
        waitForIdle()
        onNodeWithTag(HzModelPickerTags.List).performKeyInput { pressKey(Key.DirectionUp); pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("apollo-balanced", model)
    }

    @Test fun thoughtTraceCollapses() = runComposeUiTest {
        show { HzThoughtTrace(HzThought(steps = listOf(HzThoughtStep("a", "Reading A.kt", HzStepStatus.Done)), elapsedMs = 8000)) }
        onNodeWithText("Reading A.kt").assertExists()
        onNodeWithText("Thought for 8s").performClick()
        waitForIdle()
        assertTrue(onAllNodesWithText("Reading A.kt").fetchSemanticsNodes().isEmpty())
    }

    @Test fun settingsSearchFiltersThePages() = runComposeUiTest {
        var selected by mutableStateOf("models")
        show {
            HzSettingsLayout(
                listOf(
                    HzSettingsNode("editor", "Editor", listOf(HzSettingsNode("font", "Font"))),
                    HzSettingsNode("apollo", "Apollo", listOf(HzSettingsNode("models", "Models"))),
                ),
                Modifier.width(800.dp).height(400.dp),
                selected = selected, onSelectedChange = { selected = it },
            ) { HzText("page") }
        }
        onNodeWithContentDescription("Search settings").performTextInput("fnt")
        waitForIdle()
        onNodeWithText("Font").assertExists()
        assertTrue(onAllNodesWithText("Models").fetchSemanticsNodes().isEmpty())
        onNodeWithText("Font").performClick()
        assertEquals("font", selected)
    }

    @Test fun fuzzyMatchesWordStartsAndRanksRuns() {
        assertEquals(listOf(0..3), hzFuzzyMatch("rate", "RateTable")?.ranges)
        assertNull("a match only enters a new word at its start", hzFuzzyMatch("rate", "Reformat Code"))
        assertEquals(listOf(0..0, 2..3), hzFuzzyMatch("fnt", "Font")?.ranges)
        val sections = hzPaletteSections(HzDefaultCommandItems, HzDefaultCommandTabs, "All", "rate")
        assertEquals(listOf("f2", "f7"), sections.first { it.first == "Files" }.second.map { it.item.id })
        assertTrue(hzPaletteSections(HzDefaultCommandItems, HzDefaultCommandTabs, "Actions", "").all { it.first == "Actions" })
    }

    @Test fun commandPaletteFiltersCyclesTabsAndSelects() = runComposeUiTest {
        var open by mutableStateOf(true)
        var picked: String? = null
        val items = HzDefaultCommandItems.map { item -> item.copy(onSelect = { picked = item.id }) }
        show { HzCommandPalette(open, { open = it }, items = items, hotkey = false) }
        waitForIdle()
        val input = onNodeWithTag(HzCommandPaletteTags.Input)
        input.performTextInput("rate")
        waitForIdle()
        onAllNodesWithTag(HzCommandPaletteTags.Row)[0].assertTextContains("RateTable.kt")
        onAllNodesWithTag(HzCommandPaletteTags.Row)[0].assertIsSelected()
        input.performKeyInput { pressKey(Key.DirectionDown); pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("Down then Enter picks the second match", "f7", picked)
        assertTrue("selecting closes", !open)
        open = true
        waitForIdle()
        onNodeWithTag(HzCommandPaletteTags.Input).performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        onAllNodesWithTag(HzCommandPaletteTags.Tab)[1].assertIsSelected()
        onNodeWithTag(HzCommandPaletteTags.Input).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertTrue("Escape closes", !open)
    }

    @Test fun sessionListSelects() = runComposeUiTest {
        show { HzSessionList(listOf(HzSessionItem("s1", "One", HzAgentState.Acting, "now"), HzSessionItem("s2", "Two", HzAgentState.Waiting, "2m")), defaultValue = "s1") }
        onAllNodesWithTag(HzSessionListTags.Row)[1].performClick()
        onAllNodesWithTag(HzSessionListTags.Row)[1].assertIsSelected()
    }
}
