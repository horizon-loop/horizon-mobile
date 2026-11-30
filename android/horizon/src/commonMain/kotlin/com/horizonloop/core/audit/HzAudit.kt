package com.horizonloop.core.audit

import androidx.compose.ui.geometry.Rect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Padding audit: the measurable half of HorizonUI's padding rules (P2–P6), ported from
 * `horizon-gpui/crates/horizon-core/src/audit.rs`. Geometry only: tests read a container's and its items' bounds
 * (`fetchSemanticsNode().boundsInRoot`, converted to dp) and call [audit] or [assertPadding].
 *
 * - Uniform (P2): trays, wells and tracks pad every side the same.
 * - Centred (P5, P6): one-line content sits at equal top and bottom insets; centred controls also at equal leading
 *   and trailing insets.
 * - Boundary ≥ gap (P4): the inset is at least the typical gap between neighbouring items.
 * - Concentric (P3): an item in a corner region (inset smaller than the container's radius) has radius
 *   `outer − inset`, both clamped to half their box's shorter side.
 */
object HzAudit {
    /** Rendered tolerance in dp: layout snaps to device pixels at 2x, so half a dp is the finest real difference. */
    const val TOLERANCE = 0.5f
}

/** Distances from the container's edges to the union of its items. */
data class Insets(val top: Float, val right: Float, val bottom: Float, val left: Float)

/** What a container promises about its padding. */
data class PaddingRule(
    val uniform: Boolean,
    val centredY: Boolean,
    val centredX: Boolean,
    val boundaryOverGap: Boolean,
    val concentric: Boolean,
) {
    companion object {
        /** Trays, toolbars, wells and segmented tracks: every rule. */
        val Uniform = PaddingRule(uniform = true, centredY = true, centredX = true, boundaryOverGap = true, concentric = true)

        /** Buttons, chips, tags: content centred both ways. */
        val Control = PaddingRule(uniform = false, centredY = true, centredX = true, boundaryOverGap = true, concentric = false)

        /** List rows and bars of leading content: centred vertically, start-aligned. */
        val Row = PaddingRule(uniform = false, centredY = true, centredX = false, boundaryOverGap = false, concentric = false)
    }
}

/** A box and its corner radius (a pill passes its half height, or anything larger: it is clamped). */
data class AuditShape(val bounds: Rect, val radius: Float) {
    /** The radius actually painted: at most half the shorter side. */
    val paintedRadius: Float get() = min(radius, min(bounds.width, bounds.height) / 2f)
}

sealed interface Violation {
    data class Unbalanced(val what: String, val a: Float, val b: Float) : Violation {
        override fun toString() = "$what differ: ${a.f()} vs ${b.f()}"
    }

    data class NotUniform(val insets: Insets) : Violation {
        override fun toString() = with(insets) {
            "insets are not uniform: top ${top.f()}, right ${right.f()}, bottom ${bottom.f()}, left ${left.f()} (pad every side the same)"
        }
    }

    data class TighterThanGap(val inset: Float, val gap: Float) : Violation {
        override fun toString() = "edge inset ${inset.f()} is tighter than the ${gap.f()} typical gap between items"
    }

    data class NotConcentric(val item: Int, val outer: Float, val inset: Float, val expected: Float, val actual: Float) : Violation {
        override fun toString() = "item $item: radius ${actual.f()}, expected ${expected.f()} (outer ${outer.f()} − inset ${inset.f()})"
    }

    data class Overflow(val insets: Insets) : Violation {
        override fun toString() = with(insets) {
            "items overflow the container: top ${top.f()}, right ${right.f()}, bottom ${bottom.f()}, left ${left.f()}"
        }
    }
}

/** One decimal, like `%.1f` (which is JVM-only). */
private fun Float.f(): String {
    val tenths = abs((this * 10).roundToLong())
    return "${if (this < -0.05f) "-" else ""}${tenths / 10}.${tenths % 10}"
}

/** The insets of [items] inside [outer], or null without items. */
fun insets(outer: Rect, items: List<Rect>): Insets? {
    if (items.isEmpty()) return null
    val union = items.drop(1).fold(items.first()) { acc, r ->
        Rect(min(acc.left, r.left), min(acc.top, r.top), max(acc.right, r.right), max(acc.bottom, r.bottom))
    }
    return Insets(
        top = union.top - outer.top,
        right = outer.right - union.right,
        bottom = outer.bottom - union.bottom,
        left = union.left - outer.left,
    )
}

/**
 * The typical (median) space between neighbouring items along the row (or column) they form. The median, not the
 * largest: separators and group breaks are deliberately wider than the gap inside a group.
 */
internal fun typicalGap(items: List<Rect>): Float {
    val row = items.zipWithNext().all { (a, b) -> abs(a.center.y - b.center.y) <= HzAudit.TOLERANCE }
    val gaps = if (row) {
        items.sortedBy { it.left }.zipWithNext { a, b -> b.left - a.right }
    } else {
        items.sortedBy { it.top }.zipWithNext { a, b -> b.top - a.bottom }
    }.sorted()
    return gaps.getOrNull(gaps.size / 2) ?: 0f
}

/** Every violation of [rule] by [items] inside [outer]. */
fun audit(outer: AuditShape, items: List<AuditShape>, rule: PaddingRule): List<Violation> {
    val bounds = items.map { it.bounds }
    val i = insets(outer.bounds, bounds) ?: return emptyList()
    if (listOf(i.top, i.right, i.bottom, i.left).any { it < -HzAudit.TOLERANCE }) return listOf(Violation.Overflow(i))
    val out = mutableListOf<Violation>()
    fun differ(a: Float, b: Float) = abs(a - b) > HzAudit.TOLERANCE
    if (rule.uniform && (differ(i.top, i.bottom) || differ(i.left, i.right) || differ(i.top, i.left))) {
        out += Violation.NotUniform(i)
    } else {
        if (rule.centredY && differ(i.top, i.bottom)) out += Violation.Unbalanced("top and bottom insets", i.top, i.bottom)
        if (rule.centredX && differ(i.left, i.right)) out += Violation.Unbalanced("leading and trailing insets", i.left, i.right)
    }
    if (rule.boundaryOverGap) {
        val gap = typicalGap(bounds)
        val inset = minOf(i.top, i.right, i.bottom, i.left)
        if (gap - inset > HzAudit.TOLERANCE) out += Violation.TighterThanGap(inset, gap)
    }
    if (rule.concentric) {
        val outerR = outer.paintedRadius
        items.forEachIndexed { ix, item ->
            // Only items that reach into a corner region: within the radius of two adjacent edges.
            val horizontal = min(item.bounds.left - outer.bounds.left, outer.bounds.right - item.bounds.right)
            val vertical = min(item.bounds.top - outer.bounds.top, outer.bounds.bottom - item.bounds.bottom)
            if (horizontal >= outerR || vertical >= outerR) return@forEachIndexed
            val inset = max(horizontal, vertical)
            val expected = max(outerR - inset, 0f).coerceAtMost(min(item.bounds.width, item.bounds.height) / 2f)
            val actual = item.paintedRadius
            if (abs(expected - actual) > HzAudit.TOLERANCE) out += Violation.NotConcentric(ix, outerR, inset, expected, actual)
        }
    }
    return out
}

/** [audit], failing with every violation and the container's [name]. */
fun assertPadding(name: String, outer: AuditShape, items: List<AuditShape>, rule: PaddingRule) {
    val violations = audit(outer, items, rule)
    if (violations.isNotEmpty()) {
        throw AssertionError(
            "padding rules broken in `$name` (horizon-gpui/skills/horizon-gpui/references/padding.md):\n" +
                violations.joinToString("\n") { "  - $it" },
        )
    }
}
