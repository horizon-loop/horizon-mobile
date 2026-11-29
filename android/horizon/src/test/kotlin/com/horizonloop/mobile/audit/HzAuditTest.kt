package com.horizonloop.mobile.audit

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The audit's own cases, as in `horizon-core/src/audit.rs`. */
class HzAuditTest {
    private fun rect(x: Float, y: Float, w: Float, h: Float) = Rect(x, y, x + w, y + h)

    @Test fun aPillToolbarPasses() {
        // Tray 56 tall, padding 8, round keys of 40 with 4 gaps: uniform, 8 ≥ 4, keys r20 = 28 − 8.
        val outer = AuditShape(rect(0f, 0f, 8f + 40f * 3 + 4f * 2 + 8f, 56f), 1000f)
        val keys = (0 until 3).map { AuditShape(rect(8f + it * 44f, 8f, 40f, 40f), 20f) }
        assertEquals(emptyList<Violation>(), audit(outer, keys, PaddingRule.Uniform))
    }

    @Test fun squareKeysInAPillTrayAreNotConcentric() {
        val outer = AuditShape(rect(0f, 0f, 100f, 56f), 1000f)
        val keys = listOf(AuditShape(rect(8f, 8f, 40f, 40f), 12f), AuditShape(rect(52f, 8f, 40f, 40f), 12f))
        val violations = audit(outer, keys, PaddingRule.Uniform)
        assertEquals(listOf(0, 1), violations.map { (it as Violation.NotConcentric).item })
    }

    @Test fun unevenPaddingAndATightEdgeAreReported() {
        // px 12 / py 4 with a 10 gap: not uniform, and the 4 edge is tighter than the gap.
        val outer = AuditShape(rect(0f, 0f, 12f + 30f + 10f + 30f + 12f, 38f), 8f)
        val items = listOf(AuditShape(rect(12f, 4f, 30f, 30f), 4f), AuditShape(rect(52f, 4f, 30f, 30f), 4f))
        val violations = audit(outer, items, PaddingRule.Uniform)
        assertTrue(violations.any { it is Violation.NotUniform })
        assertTrue(violations.any { it is Violation.TighterThanGap })
    }

    @Test fun offCentreRowsAreReportedAndStartAlignedTextIsNot() {
        val outer = AuditShape(rect(0f, 0f, 200f, 32f), 8f)
        val label = listOf(AuditShape(rect(10f, 6f, 120f, 18f), 0f))
        assertEquals(listOf(Violation.Unbalanced("top and bottom insets", 6f, 8f)), audit(outer, label, PaddingRule.Row))
    }

    @Test fun overflowIsReported() {
        val outer = AuditShape(rect(0f, 0f, 100f, 40f), 20f)
        val items = listOf(AuditShape(rect(-4f, 4f, 50f, 32f), 16f))
        assertTrue(audit(outer, items, PaddingRule.Uniform).single() is Violation.Overflow)
    }
}
