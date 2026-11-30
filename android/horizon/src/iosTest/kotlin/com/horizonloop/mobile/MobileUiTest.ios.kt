package com.horizonloop.mobile

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.test.TestResult

@OptIn(ExperimentalTestApi::class)
actual fun runMobileUiTest(block: ComposeUiTest.() -> Unit): TestResult =
    runSkikoComposeUiTest(size = Size(780f, 1688f), density = Density(2f)) { block() }
