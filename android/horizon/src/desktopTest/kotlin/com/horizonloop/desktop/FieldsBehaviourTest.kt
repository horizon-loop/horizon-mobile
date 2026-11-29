package com.horizonloop.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Keyboard and pointer behaviour of the field family: text field, select, popover, dialog. */
@OptIn(ExperimentalTestApi::class)
class FieldsBehaviourTest {
    private val options = listOf(
        HzSelectOption("r21", "Runtime 21"),
        HzSelectOption("r17", "Runtime 17"),
        HzSelectOption("ni", "Native image", group = "Native"),
        HzSelectOption("np", "Native preview", disabled = true, group = "Native"),
    )

    private fun ui(test: ComposeUiTest.() -> Unit, content: @Composable () -> Unit) = runComposeUiTest {
        setContent { HzTheme(dark = false, reducedMotion = true) { content() } }
        test()
    }

    private fun SemanticsNodeInteraction.key(k: Key) = performKeyInput { pressKey(k) }

    @Test fun textFieldTypesAndClears() {
        val text = TextFieldState()
        var cleared = false
        ui({
            onNodeWithContentDescription("Name").performTextInput("abc")
            waitForIdle()
            assertEquals("abc", text.text.toString())
            onNodeWithContentDescription("Clear").performClick()
            waitForIdle()
            assertEquals("", text.text.toString())
            assertTrue(cleared)
            onNodeWithContentDescription("Name").assertIsFocused()
        }) {
            HzTextField(text, Modifier.width(300.dp), clearable = true, onClear = { cleared = true }, contentDescription = "Name")
        }
    }

    @Test fun disabledTextFieldIsNotEditable() {
        ui({
            onNodeWithContentDescription("Name").assertIsNotEnabled()
        }) {
            HzTextField(TextFieldState("x"), Modifier.width(300.dp), enabled = false, contentDescription = "Name")
        }
    }

    @Test fun selectOpensWithThePointerAndChoosesWithAClick() {
        var value = "r17"
        ui({
            onNodeWithText("Runtime 17").performClick()
            waitForIdle()
            onNodeWithText("Runtime 21").performClick()
            waitForIdle()
            assertEquals("r21", value)
            onNodeWithContentDescription("SDK").assertIsFocused()
        }) { SelectUnderTest("r17") { value = it } }
    }

    @Test fun selectKeyboard() {
        var value = "r17"
        ui({
            val trigger = onNodeWithContentDescription("SDK")
            trigger.requestFocus()
            trigger.key(Key.Enter) // opens with the chosen option highlighted
            waitForIdle()
            onNodeWithTag(HzTags.Tray).key(Key.DirectionDown) // r17 → Native image
            onNodeWithTag(HzTags.Tray).key(Key.DirectionDown) // Native preview is disabled: stays
            onNodeWithTag(HzTags.Tray).key(Key.Enter)
            waitForIdle()
            assertEquals("ni", value)
            trigger.assertIsFocused()

            trigger.key(Key.DirectionDown)
            waitForIdle()
            onNodeWithTag(HzTags.Tray).key(Key.R) // typeahead: first "R…" after Native image
            onNodeWithTag(HzTags.Tray).key(Key.Spacebar)
            waitForIdle()
            assertEquals("r21", value)

            trigger.key(Key.Spacebar)
            waitForIdle()
            onNodeWithTag(HzTags.Tray).key(Key.Escape)
            waitForIdle()
            assertEquals(0, onAllNodes(androidx.compose.ui.test.hasTestTag(HzTags.Tray)).fetchSemanticsNodes().size)
            assertEquals("r21", value)
            trigger.assertIsFocused()
        }) { SelectUnderTest("r17") { value = it } }
    }

    @Composable
    private fun SelectUnderTest(initial: String, onChange: (String) -> Unit) {
        var v by remember { mutableStateOf(initial) }
        Box(Modifier.size(400.dp)) {
            HzSelect(options, v, { v = it; onChange(it) }, Modifier.width(300.dp), contentDescription = "SDK")
        }
    }

    @Test fun disabledSelectDoesNotOpen() {
        ui({
            onNodeWithText("Runtime 17").performClick()
            waitForIdle()
            assertEquals(0, onAllNodes(androidx.compose.ui.test.hasTestTag(HzTags.Tray)).fetchSemanticsNodes().size)
        }) {
            Box(Modifier.size(400.dp)) { HzSelect(options, "r17", {}, Modifier.width(300.dp), enabled = false) }
        }
    }

    @Test fun popoverTogglesAndClosesOnEscape() {
        var open = false
        ui({
            onNodeWithText("Filter").performClick()
            waitForIdle()
            assertTrue(open)
            onNodeWithText("Inside").assertExists()
            onNodeWithTag(HzTags.Tray).key(Key.Escape)
            waitForIdle()
            assertFalse(open)
            onNodeWithText("Inside").assertDoesNotExist()
        }) {
            var o by remember { mutableStateOf(false) }
            Box(Modifier.size(600.dp, 300.dp)) {
                HzPopover(o, { o = it; open = it }, { HzButton("Filter", it) }) {
                    HzButton("Inside", {})
                }
            }
        }
    }

    @Composable
    private fun DialogUnderTest(dismissible: Boolean, onOpenChange: (Boolean) -> Unit) {
        var o by remember { mutableStateOf(false) }
        HzDialogStage(Modifier.size(900.dp, 500.dp)) {
            Column {
                HzButton("Open", { o = true; onOpenChange(true) })
                HzButton("Behind", {})
            }
            HzDialog(
                o, { o = it; onOpenChange(it) }, title = "Rename file", dismissible = dismissible,
                footer = { HzButton("Cancel", { o = false; onOpenChange(false) }) },
            ) {
                HzTextField(rememberTextFieldState("a.ts"), contentDescription = "New name")
            }
        }
    }

    @Test fun dismissibleDialogClosesOnEscapeScrimAndCloseButton() {
        var open = false
        ui({
            onNodeWithText("Open").performClick()
            waitForIdle()
            assertTrue(open)
            onNodeWithContentDescription("New name").assertIsFocused() // the first field takes focus
            onNodeWithContentDescription("New name").key(Key.Escape)
            waitForIdle()
            assertFalse(open)

            onNodeWithText("Open").performClick()
            waitForIdle()
            onNodeWithText("Rename file").performClick() // panel presses are not scrim presses
            waitForIdle()
            assertTrue(open)
            onNodeWithContentDescription("Close").performClick()
            waitForIdle()
            assertFalse(open)

            onNodeWithText("Open").performClick()
            waitForIdle()
            onNodeWithTag(HzDialogTags.Panel).performTouchInput { click(androidx.compose.ui.geometry.Offset(-20f, -20f)) }
            waitForIdle()
            assertFalse(open)
        }) { DialogUnderTest(dismissible = true) { open = it } }
    }

    @Test fun nonDismissibleDialogIgnoresEscapeAndScrim() {
        var open = false
        ui({
            onNodeWithText("Open").performClick()
            waitForIdle()
            onNodeWithContentDescription("Close").assertDoesNotExist()
            onNodeWithContentDescription("New name").key(Key.Escape)
            onNodeWithTag(HzDialogTags.Panel).performTouchInput { click(androidx.compose.ui.geometry.Offset(-20f, -20f)) }
            waitForIdle()
            assertTrue(open)
            onNodeWithText("Cancel").performClick()
            waitForIdle()
            assertFalse(open)
        }) { DialogUnderTest(dismissible = false) { open = it } }
    }

    @Test fun dialogTrapsTab() {
        ui({
            onNodeWithText("Open").performClick()
            waitForIdle()
            val name = onNodeWithContentDescription("New name")
            name.assertIsFocused()
            // name → Cancel → (wraps) close button → name …: focus never reaches "Behind".
            repeat(5) {
                onNode(isFocused()).performKeyInput { pressKey(Key.Tab) }
                waitForIdle()
                onNodeWithText("Behind").assertIsNotFocused()
                onNodeWithText("Open").assertIsNotFocused()
            }
            onNode(isFocused()).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
            waitForIdle()
            onNodeWithText("Behind").assertIsNotFocused()
        }) { DialogUnderTest(dismissible = true) {} }
    }
}
