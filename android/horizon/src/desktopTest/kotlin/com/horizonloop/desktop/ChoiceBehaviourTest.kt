package com.horizonloop.desktop

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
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
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pointer and keyboard behaviour of the choice controls (web Radix Checkbox, Switch, Slider). */
@OptIn(ExperimentalTestApi::class)
class ChoiceBehaviourTest {
    private fun toggleState(s: ToggleableState) = SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, s)

    @Test fun checkboxTogglesByBoxLabelAndSpaceButNotEnter() = runComposeUiTest {
        var checked by mutableStateOf(false)
        setContent { HzTheme(dark = false, reducedMotion = true) { HzCheckbox(checked, { checked = it }, label = "Format on save") } }
        onNodeWithContentDescription("Format on save").performClick()
        assertEquals(true, checked)
        onNodeWithText("Format on save").performClick()
        assertEquals(false, checked)
        val box = onNodeWithContentDescription("Format on save")
        box.requestFocus()
        box.performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(true, checked)
        box.performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("Enter must not toggle a checkbox (Radix)", true, checked)
        box.assert(toggleState(ToggleableState.On))
    }

    @Test fun indeterminateCheckboxChecks() = runComposeUiTest {
        var checked by mutableStateOf(false)
        var mixed by mutableStateOf(true)
        setContent {
            HzTheme(dark = false, reducedMotion = true) {
                HzCheckbox(checked, { checked = it; mixed = false }, label = "Select all", indeterminate = mixed)
            }
        }
        onNodeWithContentDescription("Select all").assert(toggleState(ToggleableState.Indeterminate)).performClick()
        assertEquals(true, checked)
        onNodeWithContentDescription("Select all").assert(toggleState(ToggleableState.On))
    }

    @Test fun disabledCheckboxIgnoresInput() = runComposeUiTest {
        var changes = 0
        setContent { HzTheme(dark = false, reducedMotion = true) { HzCheckbox(false, { changes++ }, label = "Off", enabled = false) } }
        onNodeWithContentDescription("Off").performClick()
        onNodeWithText("Off").performClick()
        assertEquals(0, changes)
    }

    @Test fun switchTogglesByTrackLabelSpaceAndEnter() = runComposeUiTest {
        var on by mutableStateOf(false)
        setContent { HzTheme(dark = false, reducedMotion = true) { HzSwitch(on, { on = it }, label = "Auto-save") } }
        onNodeWithContentDescription("Auto-save").performClick()
        assertEquals(true, on)
        onNodeWithText("Auto-save").performClick()
        assertEquals(false, on)
        val track = onNodeWithContentDescription("Auto-save")
        track.requestFocus()
        track.performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(true, on)
        track.performKeyInput { pressKey(Key.Enter) }
        assertEquals(false, on)
    }

    @Test fun disabledSwitchIgnoresInput() = runComposeUiTest {
        var changes = 0
        setContent { HzTheme(dark = false, reducedMotion = true) { HzSwitch(false, { changes++ }, label = "Off", enabled = false) } }
        onNodeWithContentDescription("Off").performClick()
        onNodeWithText("Off").performClick()
        assertEquals(0, changes)
    }

    @Test fun sliderKeysStepPageAndJump() = runComposeUiTest {
        var value by mutableStateOf(listOf(0.7f))
        var commits = 0
        setContent {
            HzTheme(dark = false, reducedMotion = true) {
                HzSlider(value, { value = it }, contentDescription = "Temperature", onValueCommit = { commits++ })
            }
        }
        val thumb = onNodeWithContentDescription("Temperature")
        thumb.requestFocus()
        thumb.performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(listOf(0.8f), value)
        thumb.performKeyInput { pressKey(Key.DirectionDown) }
        assertEquals(listOf(0.7f), value)
        thumb.performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionUp) } }
        assertEquals(listOf(1.7f), value)
        thumb.performKeyInput { pressKey(Key.PageUp) }
        assertEquals("clamped to max", listOf(2f), value)
        thumb.performKeyInput { pressKey(Key.MoveHome) }
        assertEquals(listOf(0f), value)
        thumb.performKeyInput { pressKey(Key.MoveEnd) }
        assertEquals(listOf(2f), value)
        thumb.performKeyInput { pressKey(Key.PageDown) }
        assertEquals(listOf(1f), value)
        assertEquals(7, commits)
    }

    @Test fun sliderPressMovesTheNearestThumbAndDrags() = runComposeUiTest {
        var value by mutableStateOf(listOf(20f, 80f))
        var committed: List<Float>? = null
        setContent {
            HzTheme(dark = false, reducedMotion = true) {
                HzSlider(
                    value, { value = it }, Modifier.width(400.dp), min = 0f, max = 100f, step = 1f,
                    showValue = false, contentDescription = "Range", onValueCommit = { committed = it },
                )
            }
        }
        val root = onNodeWithTag(HzTags.Tray, useUnmergedTree = true)
        // A press at 90% moves the end thumb (nearest) there.
        root.performMouseInput { click(percentOffset(0.9f, 0.5f)) }
        assertEquals(listOf(20f, 90f), value)
        assertEquals(listOf(20f, 90f), committed)
        // A drag from 10% to 50% moves the start thumb along.
        root.performMouseInput {
            moveTo(percentOffset(0.1f, 0.5f))
            press()
            moveTo(percentOffset(0.3f, 0.5f))
            moveTo(percentOffset(0.5f, 0.5f))
            release()
        }
        assertEquals(listOf(50f, 90f), value)
        // Dragged past its neighbour, the thumb swaps places with it (Radix sorts the values).
        root.performMouseInput {
            moveTo(percentOffset(0.5f, 0.5f))
            press()
            moveTo(percentOffset(0.95f, 0.5f))
            release()
        }
        assertEquals(listOf(90f, 95f), value)
    }

    @Test fun rangeThumbKeysSortTheValues() = runComposeUiTest {
        var value by mutableStateOf(listOf(40f, 41f))
        setContent {
            HzTheme(dark = false, reducedMotion = true) {
                HzSlider(value, { value = it }, min = 0f, max = 100f, step = 1f, contentDescription = "Range")
            }
        }
        val start = onNodeWithContentDescription("Range start")
        start.requestFocus()
        start.performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(listOf(41f, 41f), value)
        start.performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(listOf(41f, 42f), value)
    }

    @Test fun disabledSliderIgnoresInput() = runComposeUiTest {
        var changes = 0
        setContent {
            HzTheme(dark = false, reducedMotion = true) {
                HzSlider(listOf(0.7f), { changes++ }, Modifier.width(300.dp), contentDescription = "Off", enabled = false)
            }
        }
        onNodeWithTag(HzTags.Tray, useUnmergedTree = true).performMouseInput { click(percentOffset(0.9f, 0.5f)) }
        assertEquals(0, changes)
    }
}
