package com.horizonloop.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.horizonloop.core.audit.PaddingRule
import org.junit.Test
import kotlin.math.abs

/**
 * HorizonUI's padding rules (P2–P6) on the field family: text field and select wells, the open select list, the
 * popover panel and the dialog's header, body and footer, in both densities where heights depend on it.
 */
class FieldsPaddingAuditTest {
    private val options = listOf(
        HzSelectOption("a", "Runtime 21", HzIcons.Cpu, "LTS"),
        HzSelectOption("b", "Runtime 17", HzIcons.Cpu, "LTS"),
        HzSelectOption("c", "Native image", HzIcons.Zap, group = "Native"),
    )

    private fun near(a: Float, b: Float) = abs(a - b) <= 0.5f

    /** Content centred both ways; the vertical inset comes from the well height (P5), not padding. */
    private val centred = PaddingRule.Control.copy(boundaryOverGap = false)

    @Test fun textFieldsPadTheirContentEvenly() {
        for (compact in listOf(false, true)) {
            for (size in HzSize.entries) {
                audit(compact, {
                    HzTextField(TextFieldState("feature/rate-table"), Modifier.width(300.dp).testTag("field"), size = size, clearable = true,
                        leading = { HzIcon(HzIcons.Search) })
                }) {
                    // 12 at both ends (≥ the 8 gap), one-line content centred by height (P5).
                    assertPadding("HzTextField $size", "field", 8f, HzTags.Item, 0f, centred)
                    val f = one("field")
                    val items = all(HzTags.Item)
                    check(near(items.minOf { it.left } - f.left, 12f)) { "HzTextField $size leading inset" }
                    check(near(f.right - items.maxOf { it.right }, 12f)) { "HzTextField $size trailing inset" }
                }
            }
        }
    }

    @Test fun selectTriggersPadTheirContentEvenly() {
        for (compact in listOf(false, true)) {
            for (size in HzSize.entries) {
                audit(compact, {
                    HzSelect(options, "a", {}, Modifier.width(300.dp).testTag("select"), size = size)
                }) {
                    assertPadding("HzSelect $size", "select", 8f, HzTags.Item, 0f, centred)
                    check(near(all(HzTags.Item).minOf { it.left } - one("select").left, 12f)) { "HzSelect $size leading inset" }
                }
            }
        }
    }

    @Test fun openSelectListIsAnEvenTray() {
        audit(content = {
            Box(Modifier.size(400.dp)) { HzSelect(options, "b", {}, Modifier.width(300.dp), open = true, onOpenChange = {}) }
        }) {
            // Rows (radius 8) sit 8 inside the tray (radius 16) on every side: 16 − 8 = 8 (P2, P3).
            assertPadding("HzSelect list", HzTags.Tray, 16f, HzTags.Key, 8f, PaddingRule.Uniform.copy(boundaryOverGap = false))
            for ((i, row) in all(HzTags.Key).withIndex()) check(near(row.height, 36f)) { "row $i is ${row.height} high" }
        }
    }

    @Test fun popoverPadsEvenly() {
        audit(content = {
            Box(Modifier.size(600.dp, 300.dp)) {
                HzPopover(true, {}, { HzButton("Filter", it) }) {
                    Box(Modifier.fillMaxWidth().height(40.dp).testTag(HzTags.Key))
                }
            }
        }) {
            assertPadding("HzPopover", HzTags.Tray, 12f, HzTags.Key, 0f, PaddingRule.Uniform)
            check(near(one(HzTags.Tray).width, 280f)) { "HzPopover is ${one(HzTags.Tray).width} wide" }
        }
    }

    @Test fun dialogPartsPadAsTheWeb() {
        audit(content = {
            HzDialogStage(Modifier.size(900.dp, 500.dp)) {
                HzDialog(
                    true, {}, title = "Rename file", description = "Update references in 4 files.",
                    footer = {
                        HzButton("Cancel", {}, Modifier.testTag(HzTags.Key), variant = HzButtonVariant.Ghost)
                        HzButton("Rename", {}, Modifier.testTag(HzTags.Key), variant = HzButtonVariant.Primary)
                    },
                ) {
                    Box(Modifier.fillMaxWidth().height(60.dp).testTag("body-item"))
                }
            }
        }) {
            val panel = one(HzDialogTags.Panel)
            check(near(panel.width, 520f)) { "md dialog is ${panel.width} wide" }
            // Footer: buttons centred by height with the 16 padding, right-aligned 16 in.
            val footer = one(HzDialogTags.Footer)
            assertPadding("HzDialog footer", HzDialogTags.Footer, 0f, HzTags.Key, PILL, PaddingRule.Row)
            val keys = all(HzTags.Key)
            check(near(footer.right - keys.maxOf { it.right }, 16f) && near(keys.minOf { it.top } - footer.top, 16f)) {
                "footer insets: right ${footer.right - keys.maxOf { it.right }}, top ${keys.minOf { it.top } - footer.top}"
            }
            // Body: 20 at both sides and below.
            val body = one(HzDialogTags.Body)
            val item = one("body-item")
            check(near(item.left - body.left, 20f) && near(body.right - item.right, 20f) && near(body.bottom - item.bottom, 20f)) {
                "body insets: ${item.left - body.left}, ${body.right - item.right}, ${body.bottom - item.bottom}"
            }
            // Header: 20 at the sides and top (P10: the title block, then 12 to the body).
            val header = one(HzDialogTags.Header)
            check(near(header.top, panel.top) && near(header.bottom, body.top)) { "header must sit between panel top and body" }
        }
    }
}
