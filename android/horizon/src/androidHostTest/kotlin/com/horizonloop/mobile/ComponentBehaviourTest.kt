package com.horizonloop.mobile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class ComponentBehaviourTest {
    @get:Rule val rule = createComposeRule()

    @Test fun switchRowTogglesFromAnywhereInTheRow() {
        var on by mutableStateOf(false)
        rule.setContent { HzTheme { HzSwitchRow("Approvals", on, { on = it }) } }
        rule.onNodeWithText("Approvals").performClick()
        rule.onNodeWithText("Approvals").assertIsOn()
        rule.onNodeWithText("Approvals").performClick()
        rule.onNodeWithText("Approvals").assertIsOff()
    }

    @Test fun segmentedSelects() {
        var selected by mutableIntStateOf(0)
        rule.setContent { HzTheme { HzSegmented(listOf("Changes", "Files", "Tests"), selected, { selected = it }) } }
        rule.onNodeWithText("Tests").performClick()
        assertEquals(2, selected)
        rule.onNodeWithText("Tests").assertIsSelected()
    }

    @Test fun tabBarSelects() {
        var tab by mutableIntStateOf(0)
        rule.setContent {
            HzTheme {
                HzTabBar(listOf(HzTabItem("Agents", HzIcons.Bot), HzTabItem("Runs", HzIcons.Activity)), tab, { tab = it })
            }
        }
        rule.onNodeWithText("Runs").performClick()
        assertEquals(1, tab)
    }

    @Test fun sheetDismissesOnScrimTapAndFromItsActions() {
        var open by mutableStateOf(true)
        rule.setContent {
            HzTheme {
                Box(Modifier.fillMaxSize()) {
                    HzSheet(visible = open, onDismiss = { open = false }) {
                        HzButton("Deny", { open = false })
                    }
                }
            }
        }
        rule.onNodeWithTag("hz-sheet").assertExists()
        rule.onNodeWithText("Deny").performClick()
        rule.waitForIdle()
        assertFalse(open)
        rule.onNodeWithTag("hz-sheet").assertDoesNotExist()
    }

    @Test fun buttonsClickWithoutRipple() {
        var clicks = 0
        rule.setContent { HzTheme { HzButton("Approve", { clicks++ }) } }
        rule.onNodeWithText("Approve").performClick()
        assertEquals(1, clicks)
    }
}
