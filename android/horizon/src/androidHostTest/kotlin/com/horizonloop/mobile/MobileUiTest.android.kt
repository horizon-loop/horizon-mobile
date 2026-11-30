package com.horizonloop.mobile

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlinx.coroutines.test.TestResult

@OptIn(ExperimentalTestApi::class)
actual fun runMobileUiTest(block: ComposeUiTest.() -> Unit): TestResult = runComposeUiTest { block() }
