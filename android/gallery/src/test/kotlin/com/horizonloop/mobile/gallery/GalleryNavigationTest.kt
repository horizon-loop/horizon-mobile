package com.horizonloop.mobile.gallery

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.horizonloop.mobile.HzTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The gallery's interactions: tabs, pushed screens, the Approve sheet and system back, switches, segmented. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class GalleryNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private var themeMode by mutableIntStateOf(ThemeMode.System)

    private fun launch() {
        rule.setContent { HzTheme(dark = true) { GalleryApp(themeMode, { themeMode = it }) } }
    }

    private fun back() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    @Test fun tabsSwitch() {
        launch()
        rule.onNodeWithText("3 running · 1 needs you").assertExists()
        rule.onNodeWithText("Runs").performClick()
        rule.onNodeWithText("Deploy #4821 rolled back").assertExists()
        rule.onNodeWithText("Settings").performClick()
        rule.onNodeWithText("ada@example.com").assertExists()
    }

    @Test fun approveSheetOpensOverSessionAndBackClosesItThenPops() {
        launch()
        rule.onNodeWithText("Review").performClick()
        rule.onNodeWithTag("hz-sheet").assertExists()
        rule.onNodeWithText("Run npm publish?").assertExists()
        back()
        rule.onNodeWithTag("hz-sheet").assertDoesNotExist()
        rule.onNodeWithText("Version bumped to 2.4.1-next.0. Publishing needs your OK.").assertExists()
        back()
        rule.onNodeWithText("3 running · 1 needs you").assertExists()
    }

    @Test fun sheetActionsDismiss() {
        launch()
        rule.onNodeWithText("Review").performClick()
        rule.onNodeWithTag("run-once").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("hz-sheet").assertDoesNotExist()
    }

    @Test fun pushedReviewPopsWithItsBackButton() {
        launch()
        rule.onNodeWithText("Retry webhooks with backoff").performClick()
        rule.onNodeWithText("Review changes").assertExists()
        rule.onNodeWithText("Files").performClick()
        rule.onNodeWithText("Files").assertIsSelected()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("3 running · 1 needs you").assertExists()
    }

    @Test fun settingsSwitchesToggleAndThemeSelects() {
        launch()
        rule.onNodeWithText("Settings").performClick()
        rule.onNodeWithText("Approvals").assertIsOn().performClick().assertIsOff()
        rule.onNodeWithText("Auto-approve read-only tools").assertIsOff().performClick().assertIsOn()
        rule.onNodeWithText("Dark").performClick()
        assertEquals(ThemeMode.Dark, themeMode)
    }
}
