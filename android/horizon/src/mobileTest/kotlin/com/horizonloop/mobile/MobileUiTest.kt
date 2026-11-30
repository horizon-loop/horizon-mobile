package com.horizonloop.mobile

import androidx.compose.ui.test.ComposeUiTest
import kotlinx.coroutines.test.TestResult

/**
 * Runs a Compose UI test on a 390x844pt phone at 2x: Robolectric on Android (the subclass's `@Config`), Compose's
 * offscreen Skia host on iOS.
 */
expect fun runMobileUiTest(block: ComposeUiTest.() -> Unit): TestResult
