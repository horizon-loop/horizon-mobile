package com.horizonloop.desktop.gallery

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.HzControlState
import com.horizonloop.desktop.HzIcons
import com.horizonloop.desktop.HzKey
import com.horizonloop.desktop.HzKeySize
import com.horizonloop.desktop.HzKeyTone
import com.horizonloop.desktop.HzLive
import com.horizonloop.desktop.HzToolbar
import com.horizonloop.desktop.HzToolbarSearch
import com.horizonloop.desktop.HzToolbarSeparator

/** Stories: key, key-states, toolbar (`playground/src/sections/actions.tsx` ToolbarSection). */
val toolbarStories: List<Story>
    get() = listOf(
        Story("key", 210, 72) {
            PickFrame { AiTray(Modifier.target()) }
        },
        Story("key-states", 405, 58) {
            PickFrame { CompactToolbar(Modifier.target()) }
        },
        Story("toolbar", 1216, 256) {
            SpecimenFrame("Tactile toolbar") {
                Stack(16.dp) {
                    CanvasTools()
                    AiTray()
                    Inline(16.dp) { CompactToolbar() }
                }
            }
        },
    )

/** A toggle key starting [initial] (web `defaultPressed`). */
@Composable
private fun rememberToggle(initial: Boolean) = remember { mutableStateOf(initial) }

/** The web `Toolbar` demo (aria-label "Canvas tools"). */
@Composable
fun CanvasTools(modifier: Modifier = Modifier) {
    var note by rememberToggle(true)
    HzToolbar(modifier) {
        HzKey(HzIcons.Pointer, "Select")
        HzKey(HzIcons.Type, "Text")
        HzKey(HzIcons.StickyNote, "Note", pressed = note, onPressedChange = { note = it }, live = HzLive.Default)
        HzKey(HzIcons.Image, "Image")
        HzKey(HzIcons.Link, "Link")
        HzKey(HzIcons.PenLine, "Draw")
        HzToolbarSeparator()
        HzKey(HzIcons.Grid, "Grid")
        HzKey(HzIcons.Layout, "Layout")
        HzToolbarSeparator()
        HzToolbarSearch(shortcut = listOf("⌘", "K"))
        HzToolbarSeparator()
        HzKey(HzIcons.ZoomOut, "Zoom out")
        HzKey(HzIcons.Scan, "Fit")
        HzKey(HzIcons.ZoomIn, "Zoom in")
    }
}

/** "Run controls": the AI key toggled on with its live dot, then run, debug, stop; keys 6 apart (web `gap-1.5`). */
@Composable
private fun AiTray(modifier: Modifier = Modifier) {
    var ask by rememberToggle(true)
    HzToolbar(modifier, gap = 6.dp) {
        HzKey(HzIcons.Sparkles, "Ask Apollo", pressed = ask, onPressedChange = { ask = it }, tone = HzKeyTone.Ai, live = HzLive.Ai)
        HzKey(HzIcons.Play, "Run")
        HzKey(HzIcons.Debug, "Debug")
        HzKey(HzIcons.Stop, "Stop", tone = HzKeyTone.Danger)
    }
}

/**
 * "Compact": a small toolbar with every key state. [searchOnly] hides everything but the search well (the `well`
 * story picks it out of this toolbar; the reference hides its neighbours but keeps the tray).
 */
@Composable
fun CompactToolbar(modifier: Modifier = Modifier, searchModifier: Modifier = Modifier, searchOnly: Boolean = false) {
    val other = if (searchOnly) Modifier.alpha(0f) else Modifier
    HzToolbar(modifier, size = HzKeySize.Sm) {
        HzKey(HzIcons.Pointer, "Select", other)
        HzKey(HzIcons.Type, "Text", other)
        HzToolbarSeparator(other)
        HzKey(HzIcons.ZoomIn, "Zoom in", other, state = HzControlState.Hover)
        HzKey(HzIcons.ZoomOut, "Zoom out", other, state = HzControlState.Pressed)
        HzKey(HzIcons.Scan, "Focused", other, state = HzControlState.Focused)
        HzKey(HzIcons.Grid, "Disabled", other, enabled = false)
        HzToolbarSearch(searchModifier, shortcut = listOf("⌘", "K"), width = 160.dp)
    }
}
