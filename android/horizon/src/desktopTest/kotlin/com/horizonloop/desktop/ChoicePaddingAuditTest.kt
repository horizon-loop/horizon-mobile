package com.horizonloop.desktop

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.horizonloop.core.audit.PaddingRule
import org.junit.Test
import kotlin.math.abs

/**
 * HorizonUI's padding rules (P2–P5, `horizon-gpui/skills/horizon-gpui/references/padding.md`) on the choice controls:
 * the switch track around its thumb, the slider root around its thumbs, the checkbox row's spacing.
 */
class ChoicePaddingAuditTest {
    /** A track holding one thumb at either end: centred vertically, concentric, no gap rule (one item). */
    private val track = PaddingRule(uniform = false, centredY = true, centredX = false, boundaryOverGap = false, concentric = true)

    private fun near(a: Float, b: Float) = abs(a - b) <= 0.5f

    @Test fun switchTrackPadsItsThumbEvenly() {
        for (compact in listOf(false, true)) {
            for (size in HzSwitchSize.entries) {
                for (on in listOf(false, true)) {
                    audit(compact, { HzSwitch(on, {}, label = "Auto-save", size = size) }) {
                        val name = "HzSwitch $size ${if (on) "on" else "off"}"
                        assertPadding(name, HzTags.Tray, PILL, HzTags.Key, PILL, track)
                        // Track 2 around the thumb (web p-0.5): the thumb's end side matches top and bottom (P2).
                        val t = one(HzTags.Tray)
                        val k = one(HzTags.Key)
                        val end = if (on) t.right - k.right else k.left - t.left
                        check(near(end, 2f) && near(k.top - t.top, 2f)) { "$name: thumb insets end $end, top ${k.top - t.top}" }
                    }
                }
            }
        }
    }

    @Test fun sliderThumbsStayInTheRoot() {
        for ((value, label) in listOf(listOf(0f) to "min", listOf(2f) to "max", listOf(0f, 2f) to "range", listOf(0.7f) to "mid")) {
            audit(content = { HzSlider(value, {}, Modifier.width(240.dp)) }) {
                val name = "HzSlider $label"
                // Thumbs (14) centred in the 16 root (P5); Radix keeps them in bounds: no overflow at the ends.
                assertPadding(name, HzTags.Tray, 0f, HzTags.Key, PILL, PaddingRule.Row)
                val root = one(HzTags.Tray)
                val thumbs = all(HzTags.Key)
                if (label == "min" || label == "range") check(near(thumbs.first().left, root.left)) { "$name: first thumb not at the start" }
                if (label == "max" || label == "range") check(near(thumbs.last().right, root.right)) { "$name: last thumb not at the end" }
            }
        }
    }

    @Test fun checkboxRowSpacing() {
        for (compact in listOf(false, true)) {
            audit(compact, { HzCheckbox(true, {}, label = "Format on save", description = "Runs the formatter") }) {
                val box = one(HzTags.Key)
                val (label, description) = all(HzTags.Item)
                check(near(box.width, 16f) && near(box.height, 16f)) { "box is ${box.width} x ${box.height}" }
                check(near(label.left - box.right, 8f)) { "box to label ${label.left - box.right}, expected 8" }
                check(near(box.top - label.top, 1f)) { "box sits ${box.top - label.top} below the row top, expected 1 (mt-px)" }
                check(near(description.top - label.bottom, 2f)) { "label to description ${description.top - label.bottom}, expected 2" }
            }
        }
    }
}
