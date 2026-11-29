package com.horizonloop.desktop.gallery

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.HzButtonGroup
import com.horizonloop.desktop.HzButtonVariant
import com.horizonloop.desktop.HzControlState
import com.horizonloop.desktop.HzGroupButton
import com.horizonloop.desktop.HzIcons
import com.horizonloop.desktop.HzSegmentedControl
import com.horizonloop.desktop.HzSegmentedOption
import com.horizonloop.desktop.HzSize
import com.horizonloop.desktop.HzSplitButton
import com.horizonloop.desktop.HzSplitMenuItem
import com.horizonloop.desktop.HzToggleButton

/** Stories: split-button, button-group, toggle-button, segmented-control (`actions.tsx` SplitRow, SegmentedRow). */
val groupStories: List<Story>
    get() = listOf(
        Story("split-button", 654, 98) {
            PickFrame {
                Stack(16.dp, Modifier.target()) {
                    Inline(12.dp) {
                        HzSplitButton("Run tests", {}, SPLIT_MENU)
                        HzSplitButton("Run tests", {}, SPLIT_MENU, variant = HzButtonVariant.Secondary)
                        HzSplitButton("Run tests", {}, SPLIT_MENU, size = HzSize.Sm)
                        HzSplitButton("Run tests", {}, SPLIT_MENU, size = HzSize.Lg, variant = HzButtonVariant.Secondary)
                        HzSplitButton("Run tests", {}, SPLIT_MENU, enabled = false)
                    }
                    Inline(12.dp) {
                        HzSplitButton("Run tests", {}, SPLIT_MENU, state = HzControlState.Hover)
                        HzSplitButton("Run tests", {}, SPLIT_MENU, variant = HzButtonVariant.Secondary, state = HzControlState.Pressed)
                    }
                }
            }
        },
        Story("button-group", 351, 46) {
            PickFrame {
                Inline(16.dp, Modifier.target()) {
                    HzButtonGroup(listOf(HzGroupButton("Day", {}), HzGroupButton("Week", {}), HzGroupButton("Month", {})), attached = true)
                    HzButtonGroup(listOf(HzGroupButton("Cancel", {}, HzButtonVariant.Ghost), HzGroupButton("Save", {}, HzButtonVariant.Primary)))
                }
            }
        },
        Story("toggle-button", 194, 46) {
            PickFrame {
                Inline(16.dp, Modifier.target()) {
                    var wrap by remember { mutableStateOf(false) }
                    var match by remember { mutableStateOf(true) }
                    HzToggleButton("Wrap", wrap, { wrap = it })
                    HzToggleButton("Match case", match, { match = it })
                }
            }
        },
        Story("segmented-control", 1216, 190) {
            SpecimenFrame("SegmentedControl (sm, md, lg, icons, disabled)") {
                Stack(12.dp) {
                    Inline(16.dp) {
                        Segmented(SEG_OPTIONS, "split")
                        Segmented(SEG_OPTIONS, "code", size = HzSize.Sm)
                        Segmented(SEG_OPTIONS, "preview", size = HzSize.Lg)
                    }
                    Inline(16.dp) {
                        Segmented(SEG_ICONS, "code")
                        Segmented(SEG_OPTIONS, "code", enabled = false)
                    }
                    Inline(16.dp) {
                        Segmented(SEG_OPTIONS, "code", state = HzControlState.Hover)
                        Segmented(SEG_OPTIONS, "code", state = HzControlState.Pressed)
                        Segmented(SEG_OPTIONS, "code", state = HzControlState.Focused)
                    }
                }
            }
        },
    )

private val SEG_OPTIONS = listOf(HzSegmentedOption("code", "Code"), HzSegmentedOption("split", "Split"), HzSegmentedOption("preview", "Preview"))

private val SEG_ICONS = listOf(
    HzSegmentedOption("code", "Code", HzIcons.FileCode),
    HzSegmentedOption("split", "Split", HzIcons.PanelRight),
    HzSegmentedOption("preview", "Preview", HzIcons.Image),
)

/** SplitButton's default menu (web `DEFAULT_MENU`). */
private val SPLIT_MENU = listOf(
    HzSplitMenuItem("Run tests", "⌘R"),
    HzSplitMenuItem("Run in watch mode"),
    HzSplitMenuItem("Debug", "⌘⇧D"),
    HzSplitMenuItem("Profile build"),
)

/** An uncontrolled segmented control starting at [initial] (web `defaultValue`). */
@Composable
private fun Segmented(
    options: List<HzSegmentedOption>,
    initial: String,
    size: HzSize = HzSize.Md,
    enabled: Boolean = true,
    state: HzControlState? = null,
) {
    var value by remember { mutableStateOf(initial) }
    HzSegmentedControl(options, value, { value = it }, size = size, enabled = enabled, state = state)
}
