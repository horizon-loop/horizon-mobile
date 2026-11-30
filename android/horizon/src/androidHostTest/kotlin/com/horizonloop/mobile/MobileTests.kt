package com.horizonloop.mobile

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// The shared phone tests (mobileTest) under Robolectric.

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class ComponentBehaviourTest : ComponentBehaviourTests()

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class PaddingAuditTest : PaddingAuditTests()

// Real text measurement (native graphics), so the font that loaded is the one measured.
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class GeistFontTest : GeistFontTests()
