package com.horizonloop.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runComposeUiTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Keyboard and pointer behaviour of the desktop action controls. */
@OptIn(ExperimentalTestApi::class)
class ActionsBehaviourTest {
    @Test fun buttonClicksOnPointerEnterAndSpace() = runComposeUiTest {
        var clicks = 0
        setContent { HzTheme(dark = false) { HzButton("Run", { clicks++ }) } }
        onNodeWithText("Run", useUnmergedTree = true).performClick()
        onNodeWithText("Run").requestFocus()
        onNodeWithText("Run").performKeyInput { pressKey(Key.Enter) }
        onNodeWithText("Run").performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(3, clicks)
    }

    @Test fun disabledAndLoadingButtonsIgnoreClicks() = runComposeUiTest {
        var clicks = 0
        setContent {
            HzTheme(dark = false) {
                androidx.compose.foundation.layout.Row {
                    HzButton("Off", { clicks++ }, enabled = false)
                    HzButton("Busy", { clicks++ }, loading = true)
                }
            }
        }
        onNodeWithText("Off").performClick()
        onNodeWithText("Busy").performClick()
        assertEquals(0, clicks)
    }

    @Test fun toolbarArrowsMoveFocusAndLoop() = runComposeUiTest {
        setContent {
            HzTheme(dark = false) {
                HzToolbar {
                    HzKey(HzIcons.Pointer, "Select")
                    HzKey(HzIcons.Type, "Text")
                    HzKey(HzIcons.Grid, "Grid", enabled = false)
                    HzKey(HzIcons.ZoomIn, "Zoom in")
                }
            }
        }
        onNodeWithContentDescription("Select").requestFocus()
        onNodeWithContentDescription("Select").assertIsFocused()
        onNodeWithContentDescription("Select").performKeyInput { pressKey(Key.DirectionRight) }
        onNodeWithContentDescription("Text").assertIsFocused()
        // The disabled key is skipped.
        onNodeWithContentDescription("Text").performKeyInput { pressKey(Key.DirectionRight) }
        onNodeWithContentDescription("Zoom in").assertIsFocused()
        onNodeWithContentDescription("Zoom in").performKeyInput { pressKey(Key.DirectionRight) }
        onNodeWithContentDescription("Select").assertIsFocused()
        onNodeWithContentDescription("Select").performKeyInput { pressKey(Key.MoveEnd) }
        onNodeWithContentDescription("Zoom in").assertIsFocused()
        onNodeWithContentDescription("Select").assertIsNotFocused()
    }

    @Test fun toggleKeyFlipsOnClickAndSpace() = runComposeUiTest {
        var on by mutableStateOf(false)
        setContent { HzTheme(dark = false) { HzKey(HzIcons.Build, "Build", pressed = on, onPressedChange = { on = it }) } }
        onNodeWithContentDescription("Build").performClick()
        assertEquals(true, on)
        onNodeWithContentDescription("Build").requestFocus()
        onNodeWithContentDescription("Build").performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(false, on)
    }

    @Test fun segmentedArrowsMoveFocusAndEnterSelects() = runComposeUiTest {
        var value by mutableStateOf("code")
        setContent {
            HzTheme(dark = false) {
                HzSegmentedControl(
                    listOf(HzSegmentedOption("code", "Code"), HzSegmentedOption("split", "Split"), HzSegmentedOption("preview", "Preview")),
                    value, { value = it },
                )
            }
        }
        onNodeWithText("Code").requestFocus()
        onNodeWithText("Code").performKeyInput { pressKey(Key.DirectionRight) }
        onNodeWithText("Split").assertIsFocused()
        assertEquals("code", value)
        onNodeWithText("Split").performKeyInput { pressKey(Key.Enter) }
        assertEquals("split", value)
        onNodeWithText("Preview").performClick()
        assertEquals("preview", value)
    }

    @Test fun toggleButtonFlips() = runComposeUiTest {
        var on by mutableStateOf(false)
        setContent { HzTheme(dark = false) { HzToggleButton("Wrap", on, { on = it }) } }
        onNodeWithText("Wrap").performClick()
        assertEquals(true, on)
    }
}
