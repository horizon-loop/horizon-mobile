package com.horizonloop.desktop

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.horizonloop.core.audit.AuditShape
import com.horizonloop.core.audit.PaddingRule
import org.junit.Test

/**
 * HorizonUI's padding rules on wave 2's containers: badges, attachment chips, tool-run keys and the tool group chip
 * (content centred in the control), track-list rows and code-block headers (rows centred by height).
 */
class Wave2PaddingAuditTest {
    private val centred = PaddingRule.Control.copy(boundaryOverGap = false)

    /** Each [containerTag] rect against the [itemTag] rects inside it. */
    private fun Bounds.each(name: String, containerTag: String, radius: Float, itemTag: String, rule: PaddingRule) {
        val containers = all(containerTag)
        check(containers.isNotEmpty()) { "no $containerTag" }
        val items = all(itemTag)
        for ((i, box) in containers.withIndex()) {
            val inside = items.filter { box.contains(it.center) && it.width > 0f }
            com.horizonloop.core.audit.assertPadding("$name #$i", AuditShape(box, radius), shapes(inside, 0f), rule)
        }
    }

    @Test fun badgesPadEvenly() {
        audit(content = {
            androidx.compose.foundation.layout.Column {
                HzBadge("passing", tone = HzTone.Success)
                HzBadge("1 in progress", tone = HzTone.Ai, size = HzBadgeSize.Sm, icon = HzIcons.Sparkles)
            }
        }) { each("HzBadge", HzTags.Key, PILL, HzTags.Item, centred) }
    }

    @Test fun attachmentChipsCentreTheirContent() {
        audit(content = {
            HzAttachmentChip(HzAttachment("a", "InvoiceService.kt", HzFileKind.Kotlin, tokens = 1850))
        }) { each("HzAttachmentChip", HzChatTags.Chip, 8f, HzTags.Item, centred) }
    }

    @Test fun toolRunsAndTheGroupChipCentreTheirRow() {
        audit(content = {
            androidx.compose.foundation.layout.Column(Modifier.width(576.dp)) {
                HzToolRun(HzToolRunData("s", "read_file", "Read RateTable.kt", HzToolStatus.Success, 90))
                HzToolRunGroup(listOf(HzToolRunData("t", "bash", "./build test", HzToolStatus.Running)), defaultOpen = false)
            }
        }) {
            each("HzToolRun", HzToolRunTags.Trigger, 8f, HzTags.Item, PaddingRule.Row)
            // The chip is `pl-2.5 pr-2` on the web: start-aligned, centred by height.
            each("HzToolRunGroup", HzToolRunTags.Group, PILL, HzTags.Item, PaddingRule.Row)
        }
    }

    @Test fun trackListRowsCentreTheirContent() {
        for (compact in listOf(false, true)) {
            audit(compact, {
                HzTrackList(listOf(HzTrackItem("a", "kotlin-service", "~/work/kotlin-service"), HzTrackItem("b", "Open project", trailing = "Cmd O")), Modifier.width(560.dp))
            }) { each("HzTrackList row", HzTags.Key, 8f, HzTags.Item, PaddingRule.Row) }
        }
    }

    @Test fun commandPaletteRowsCentreTheirContent() {
        audit(content = { HzCommandPalette(true, {}, hotkey = false) }) {
            each("HzCommandPalette row", HzCommandPaletteTags.Row, 8f, HzTags.Item, PaddingRule.Row)
        }
    }

    @Test fun codeBlockHeaderCentresItsRow() {
        audit(content = { HzCodeBlock("val rate = 1", Modifier.width(400.dp), language = HzCodeLanguage.Kotlin, filename = "RateTable.kt") }) {
            val header = one(HzCodeBlockTags.Header)
            val items = all(HzTags.Item).filter { header.contains(it.center) }
            com.horizonloop.core.audit.assertPadding("HzCodeBlock header", AuditShape(header, 0f), shapes(items, 0f), PaddingRule.Row)
        }
    }
}
