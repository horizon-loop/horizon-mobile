package com.horizonloop.desktop

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.runComposeUiTest
import com.horizonloop.core.audit.AuditShape
import com.horizonloop.core.audit.PaddingRule
import com.horizonloop.core.audit.assertPadding

/**
 * Lays [content] out in a light [HzTheme] (comfortable density) and hands the test a [Bounds] reader. Bounds come from
 * the unmerged semantics tree (`boundsInRoot`), converted to dp: components tag their containers [HzTags.Tray], their
 * keys and segments [HzTags.Key] and a control's content parts [HzTags.Item].
 */
@OptIn(ExperimentalTestApi::class)
fun audit(compact: Boolean = false, content: @Composable () -> Unit, check: Bounds.() -> Unit) = runComposeUiTest {
    setContent { HzTheme(dark = false, compact = compact, reducedMotion = true) { content() } }
    waitForIdle()
    Bounds(this).check()
}

@OptIn(ExperimentalTestApi::class)
class Bounds(private val test: ComposeUiTest) {
    /** Every node tagged [tag], in dp, in composition order. */
    fun all(tag: String): List<Rect> = test.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().map {
        val d = test.density.density
        val r = it.boundsInRoot
        Rect(r.left / d, r.top / d, r.right / d, r.bottom / d)
    }

    /** The one node tagged [tag]. */
    fun one(tag: String): Rect = all(tag).also { check(it.size == 1) { "${it.size} nodes tagged $tag" } }.single()

    /** [rects] as audit shapes of corner [radius] (a pill passes anything ≥ half its height). */
    fun shapes(rects: List<Rect>, radius: Float) = rects.map { AuditShape(it, radius) }
}

/** [assertPadding] on the [outer] container tag and its [items] tag. */
fun Bounds.assertPadding(name: String, outer: String, outerRadius: Float, items: String, itemRadius: Float, rule: PaddingRule) =
    assertPadding(name, AuditShape(one(outer), outerRadius), shapes(all(items), itemRadius), rule)

/** Pill radius: clamped to half the box's shorter side by the audit. */
const val PILL = 999f
