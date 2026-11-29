package com.horizonloop.desktop.gallery

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.HzButton
import com.horizonloop.desktop.HzButtonVariant
import com.horizonloop.desktop.HzControlState
import com.horizonloop.desktop.HzIcon
import com.horizonloop.desktop.HzIconButton
import com.horizonloop.desktop.HzIcons
import com.horizonloop.desktop.HzKbd
import com.horizonloop.desktop.HzSize

/** `playground/src/sections/actions.tsx`: VARIANTS and their LABELs. */
private val VARIANTS = listOf(
    HzButtonVariant.Primary to "Run tests",
    HzButtonVariant.Accent to "Accept",
    HzButtonVariant.Secondary to "Cancel",
    HzButtonVariant.Soft to "Skip",
    HzButtonVariant.Ghost to "Search",
    HzButtonVariant.Danger to "Delete",
    HzButtonVariant.Ai to "Ask Apollo",
)

private val noop = {}

/** Stories: button-variants, button-sizes, button-states, button-leading-trailing, icon-button. */
val buttonStories: List<Story>
    get() = listOf(
        Story("button-variants", 1216, 100) {
            SpecimenFrame("Variants") {
                Inline(12.dp) {
                    for ((v, label) in VARIANTS) {
                        HzButton(label, noop, variant = v, leading = if (v == HzButtonVariant.Ai) ({ HzIcon(HzIcons.Sparkles) }) else null)
                    }
                }
            }
        },
        Story("button-sizes", 392, 660) {
            SpecimenFrame("Sizes (sm, md, lg)") {
                Stack(12.dp) {
                    for ((v, label) in VARIANTS) {
                        Inline(12.dp) {
                            for (s in HzSize.entries) HzButton(label, noop, variant = v, size = s)
                        }
                    }
                }
            }
        },
        Story("button-states", 392, 660) {
            SpecimenFrame("States (default, hover, pressed, focused, disabled, loading)") {
                Stack(12.dp) { for ((v, _) in VARIANTS) StatesRow(v) }
            }
        },
        Story("button-leading-trailing", 392, 660) {
            SpecimenFrame("Leading and trailing") {
                Inline(12.dp) {
                    HzButton("Run", noop, variant = HzButtonVariant.Primary, leading = { HzIcon(HzIcons.Play) })
                    HzButton("New file", noop, variant = HzButtonVariant.Secondary, leading = { HzIcon(HzIcons.Plus) })
                    HzButton("Search", noop, variant = HzButtonVariant.Ghost, trailing = { HzKbd(listOf("⌘", "K")) })
                    HzButton("Continue", noop, variant = HzButtonVariant.Accent, trailing = { HzIcon(HzIcons.ArrowRight) })
                    HzButton("Full width", noop, Modifier.fillMaxWidth(), variant = HzButtonVariant.Secondary)
                }
            }
        },
        Story("icon-button", 392, 148) {
            SpecimenFrame("IconButton") {
                Stack(12.dp) {
                    Inline(12.dp) {
                        HzIconButton(HzIcons.Settings, "Settings", noop)
                        HzIconButton(HzIcons.Filter, "Filter", noop, selected = true)
                        HzIconButton(HzIcons.Play, "Run", noop, variant = HzButtonVariant.Secondary)
                        HzIconButton(HzIcons.Filter, "Filter", noop, variant = HzButtonVariant.Secondary, selected = true)
                        HzIconButton(HzIcons.Sparkles, "Ask Apollo", noop, variant = HzButtonVariant.Ai)
                        HzIconButton(HzIcons.Settings, "Loading", noop, loading = true)
                    }
                    Inline(12.dp) {
                        HzIconButton(HzIcons.Settings, "Settings", noop, size = HzSize.Sm)
                        HzIconButton(HzIcons.Settings, "Settings", noop, size = HzSize.Md, variant = HzButtonVariant.Secondary)
                        HzIconButton(HzIcons.Settings, "Settings", noop, size = HzSize.Lg, variant = HzButtonVariant.Secondary)
                        HzIconButton(HzIcons.Settings, "Hover", noop, state = HzControlState.Hover, variant = HzButtonVariant.Secondary)
                        HzIconButton(HzIcons.Settings, "Pressed", noop, state = HzControlState.Pressed, variant = HzButtonVariant.Secondary)
                        HzIconButton(HzIcons.Settings, "Focused", noop, state = HzControlState.Focused)
                        HzIconButton(HzIcons.Settings, "Disabled", noop, enabled = false)
                    }
                }
            }
        },
    )

/** One row of the States specimen: default, hover, pressed, focused, disabled, loading ("Deploying"). */
@Composable
private fun StatesRow(v: HzButtonVariant) {
    Inline(12.dp) {
        HzButton("default", noop, variant = v)
        HzButton("hover", noop, variant = v, state = HzControlState.Hover)
        HzButton("pressed", noop, variant = v, state = HzControlState.Pressed)
        HzButton("focused", noop, variant = v, state = HzControlState.Focused)
        HzButton("disabled", noop, variant = v, enabled = false)
        HzButton("Deploying", noop, variant = v, loading = true)
    }
}
