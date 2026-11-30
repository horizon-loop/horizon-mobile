package com.horizonloop.sample.kmp

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/** The shared UI as a UIKit view controller, for the iOS app (Swift: `MainViewControllerKt.MainViewController()`). */
fun MainViewController(): UIViewController = ComposeUIViewController { App() }
