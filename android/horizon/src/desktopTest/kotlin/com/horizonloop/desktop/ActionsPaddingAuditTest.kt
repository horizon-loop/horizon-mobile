package com.horizonloop.desktop

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.horizonloop.core.audit.PaddingRule
import org.junit.Test

/**
 * HorizonUI's padding rules (P2–P6, `horizon-gpui/skills/horizon-gpui/references/padding.md`) on the desktop action
 * controls and tactile containers, in both densities.
 */
class ActionsPaddingAuditTest {
    /** Content centred both ways; the vertical inset comes from the control height (P5), not padding. */
    private val centred = PaddingRule.Control.copy(boundaryOverGap = false)

    @Test fun buttonsCentreTheirContent() {
        for (compact in listOf(false, true)) {
            for (variant in HzButtonVariant.entries) {
                for (size in HzSize.entries) {
                    audit(compact, { HzButton("Run tests", {}, Modifier.testTag("button"), variant, size) }) {
                        assertPadding("HzButton $variant $size", "button", PILL, HzTags.Item, 0f, PaddingRule.Control)
                    }
                    audit(compact, {
                        HzButton("Run", {}, Modifier.testTag("button"), variant, size, leading = { HzIcon(HzIcons.Play) })
                    }) {
                        assertPadding("HzButton $variant $size with icon", "button", PILL, HzTags.Item, 0f, centred)
                    }
                }
            }
        }
    }

    @Test fun iconButtonsAreSquareAndCentred() {
        for (size in HzSize.entries) {
            audit(content = { HzIconButton(HzIcons.Settings, "Settings", {}, Modifier.testTag("button"), size = size) }) {
                val b = one("button")
                check(b.width == b.height) { "HzIconButton $size is ${b.width} x ${b.height}" }
                assertPadding("HzIconButton $size", "button", 8f, HzTags.Item, 0f, centred)
            }
        }
    }

    @Test fun traysPadEvenly() {
        // md trays pad 8 with the default 8 gap; sm trays (6) hold toolbars, whose keys sit 4 apart.
        for ((padding, gap) in listOf(HzTrayPadding.Md to 8, HzTrayPadding.Sm to 4)) {
            audit(content = {
                HzTray(padding = padding, radius = HzTrayRadius.Full, gap = gap.dp) {
                    repeat(3) { HzIconButton(HzIcons.Play, "Run", {}, Modifier.testTag(HzTags.Key), variant = HzButtonVariant.Secondary) }
                }
            }) {
                // Square keys (radius 8) in a pill tray: a pill has no corner region for them to follow.
                assertPadding("HzTray $padding", HzTags.Tray, PILL, HzTags.Key, 8f, PaddingRule.Uniform.copy(concentric = false))
            }
        }
    }

    @Test fun toolbarsPadEvenlyAndKeysFollowThePill() {
        for (compact in listOf(false, true)) {
            for (size in HzKeySize.entries) {
                audit(compact, {
                    HzToolbar(size = size) {
                        HzKey(HzIcons.Pointer, "Select")
                        HzKey(HzIcons.Type, "Text", pressed = true)
                        HzKey(HzIcons.PenLine, "Draw")
                        HzToolbarSeparator()
                        HzKey(HzIcons.ZoomIn, "Zoom in")
                    }
                }) {
                    assertPadding("HzToolbar $size compact=$compact", HzTags.Tray, PILL, HzTags.Key, PILL, PaddingRule.Uniform)
                }
            }
        }
    }

    @Test fun segmentedTracksPadEvenlyAndCentreLabels() {
        val options = listOf(HzSegmentedOption("code", "Code"), HzSegmentedOption("split", "Split", HzIcons.PanelRight))
        for (size in HzSize.entries) {
            audit(content = { HzSegmentedControl(options, "code", {}, size = size) }) {
                // web: the track pads 3 (p-[3px]); segments sit flush, so there is no gap to out-pad.
                assertPadding("HzSegmentedControl $size", HzTags.Tray, PILL, HzTags.Key, PILL, PaddingRule.Uniform)
                val keys = all(HzTags.Key)
                val items = all(HzTags.Item)
                val label = items.first { it.left >= keys[0].left && it.right <= keys[0].right }
                com.horizonloop.core.audit.assertPadding(
                    "HzSegmentedControl $size segment", com.horizonloop.core.audit.AuditShape(keys[0], PILL),
                    listOf(com.horizonloop.core.audit.AuditShape(label, 0f)), PaddingRule.Control,
                )
            }
        }
    }

    @Test fun attachedButtonGroupIsOnePill() {
        for (size in HzSize.entries) {
            audit(content = {
                HzButtonGroup(listOf(HzGroupButton("Day", {}), HzGroupButton("Week", {}), HzGroupButton("Month", {})), attached = true, size = size)
            }) {
                // No inset and buttons overlapping by their 1px ring: the end buttons carry the pill's ends.
                val group = one(HzTags.Tray)
                val keys = all(HzTags.Key)
                check(keys.first().left == group.left && keys.last().right == group.right) { "HzButtonGroup $size is not flush" }
                keys.zipWithNext { a, b -> check(b.left == a.right - 1f) { "HzButtonGroup $size: buttons must share their 1px hairline" } }
            }
        }
    }

    @Test fun cardsPadEvenly() {
        for (padding in HzCardPadding.entries.filter { it != HzCardPadding.None }) {
            audit(content = {
                HzCard(Modifier.testTag("card").width(320.dp), padding = padding, title = "Build #1284", description = "main · 2m 14s") {
                    HzText("All 42 checks passed.", Modifier.fillMaxWidth().testTag(HzTags.Item))
                }
            }) {
                // P7: text keeps the card padding (≥ 12, 16 by default) from every edge; the 12 gap stays inside it.
                assertPadding("HzCard $padding", "card", 12f, HzTags.Item, 0f, PaddingRule.Uniform.copy(concentric = false))
            }
        }
    }
}
