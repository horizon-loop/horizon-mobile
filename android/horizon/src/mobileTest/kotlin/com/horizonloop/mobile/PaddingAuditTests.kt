package com.horizonloop.mobile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.horizonloop.core.audit.AuditShape
import com.horizonloop.core.audit.PaddingRule
import com.horizonloop.core.audit.assertPadding
import com.horizonloop.mobile.tokens.HzTokens
import kotlin.test.Test

/**
 * HorizonUI's padding audit (P2–P6) on every container component, laid out at 2x (390x844) with bounds read from
 * Compose semantics (`fetchSemanticsNode().boundsInRoot`, in dp), on Android and iOS. Containers tag themselves
 * `hz-tray`, their items `hz-key`.
 */
abstract class PaddingAuditTests {
    private val pill = 999f

    @Test fun tabBar() = audit {
        show {
            HzTabBar(
                listOf(HzTabItem("Agents", HzIcons.Bot), HzTabItem("Runs", HzIcons.Activity), HzTabItem("Inbox", HzIcons.Inbox, "2"), HzTabItem("Settings", HzIcons.Settings)),
                selectedIndex = 0,
                onSelect = {},
                modifier = Modifier.width(358.dp),
            )
        }
        assertPadding("HzTabBar", tray(pill), keys(pill), PaddingRule.Uniform)
    }

    @Test fun segmented() = audit {
        show { HzSegmented(listOf("Changes", "Files", "Tests"), 0, {}, Modifier.width(358.dp)) }
        assertPadding("HzSegmented", tray(pill), keys(pill), PaddingRule.Uniform)
    }

    @Test fun composer() = audit {
        show { HzComposer(rememberTextFieldState(), "Ask Apollo…", {}, {}, Modifier.width(366.dp)) }
        assertPadding("HzComposer", tray(pill), keys(pill), PaddingRule.Uniform)
    }

    @Test fun actionBar() = audit {
        show {
            HzActionBar(Modifier.width(358.dp)) {
                HzButton("Request changes", {}, Modifier.weight(1f).testTag(HzTags.Key), HzButtonVariant.Secondary, contentPadding = 12.dp)
                HzButton("Approve", {}, Modifier.weight(1f).testTag(HzTags.Key), leadingIcon = HzIcons.Check, contentPadding = 12.dp)
            }
        }
        assertPadding("HzActionBar", tray(pill), keys(pill), PaddingRule.Uniform)
    }

    @Test fun buttons() = audit {
        for (size in HzButtonSize.entries) {
            for (icon in listOf(null, HzIcons.Sparkle)) {
                show { HzButton("Approve changes", {}, Modifier.testTag("button"), size = size, leadingIcon = icon) }
                assertPadding("HzButton $size icon=${icon != null}", shape("button", pill), labels(), PaddingRule.Control)
            }
        }
    }

    @Test fun chips() = audit {
        for (selected in listOf(true, false)) {
            show { HzChip("Failed", selected, {}, Modifier.testTag("chip")) }
            assertPadding("HzChip selected=$selected", shape("chip", pill), labels(), PaddingRule.Control)
        }
    }

    @Test fun tags() = audit {
        show { HzTag("2 failing", Modifier.testTag("tag"), HzTone.Risk) }
        assertPadding("HzTag", shape("tag", pill), labels(), PaddingRule.Control)
    }

    @Test fun rows() = audit {
        show {
            HzRow(
                "Fix flaky invoice test",
                Modifier.width(358.dp),
                subtitle = "billing-service · step 3 of 7",
                lead = { HzRowLead(HzIcons.Bot, tint = HzLeadTint.Ai) },
                trailing = { HzTag("4m", tone = HzTone.Accent, dot = true) },
                chevron = true,
            )
        }
        assertPadding("HzRow", tray(0f), keys(0f), PaddingRule.Row)
        show { HzRow("Version", Modifier.width(358.dp), lead = { HzRowLead(HzIcons.Info) }) }
        assertPadding("HzRow one line", tray(0f), keys(0f), PaddingRule.Row)
        show { HzSwitchRow("Approvals", true, {}, Modifier.width(358.dp)) }
        assertPadding("HzSwitchRow", rule.onAllNodesWithTag(HzTags.Tray, useUnmergedTree = true)[0].shape(0f), keys(0f).take(2), PaddingRule.Row)
    }

    @Test fun switch() = audit {
        for (checked in listOf(true, false)) {
            show { HzSwitch(checked, {}) }
            // A pill key in a round track: centred vertically and concentric (11 − 3 = 8); the key sits at one end.
            val keycap = PaddingRule(uniform = false, centredY = true, centredX = false, boundaryOverGap = false, concentric = true)
            assertPadding(
                "HzSwitch checked=$checked",
                tray(HzTokens.Radius.switchTrack.value),
                keys(HzTokens.Radius.switchKnob.value),
                keycap,
            )
        }
    }
}

private fun audit(block: Auditor.() -> Unit) = runMobileUiTest { Auditor(this).block() }

/** One test's composition: [show] swaps what it shows; the finders return bounds in dp. */
private class Auditor(val rule: ComposeUiTest) {
    private var content: (@Composable () -> Unit)? by mutableStateOf(null)
    private var started = false

    fun show(block: @Composable () -> Unit) {
        content = block
        if (!started) {
            started = true
            rule.setContent { HzTheme(dark = true) { Box { content?.invoke() } } }
        }
        rule.waitForIdle()
    }

    fun SemanticsNodeInteraction.shape(radius: Float): AuditShape {
        val node = fetchSemanticsNode()
        val d = node.layoutInfo.density.density
        val b = node.boundsInRoot
        return AuditShape(Rect(b.left / d, b.top / d, b.right / d, b.bottom / d), radius)
    }

    fun shape(tag: String, radius: Float) = rule.onNodeWithTag(tag, useUnmergedTree = true).shape(radius)

    fun tray(radius: Float) = rule.onNodeWithTag(HzTags.Tray, useUnmergedTree = true).shape(radius)

    fun keys(radius: Float): List<AuditShape> {
        val nodes = rule.onAllNodesWithTag(HzTags.Key, useUnmergedTree = true)
        return nodes.fetchSemanticsNodes().indices.map { nodes[it].shape(radius) }.also { check(it.isNotEmpty()) { "no hz-key items" } }
    }

    fun labels(): List<AuditShape> {
        val nodes = rule.onAllNodesWithTag(HzTags.Label, useUnmergedTree = true)
        return nodes.fetchSemanticsNodes().indices.map { nodes[it].shape(0f) }.also { check(it.isNotEmpty()) { "no hz-label items" } }
    }
}
