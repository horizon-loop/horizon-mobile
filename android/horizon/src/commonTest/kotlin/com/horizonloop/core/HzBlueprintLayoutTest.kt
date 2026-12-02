package com.horizonloop.core

import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.round
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The layout draws the same diagram as the web: the expectations are `layoutBlueprint` (horizon-ui
 * `src/components/ai/blueprintLayout.ts`) run on `DEMO_BLUEPRINT` (= [HzAgentSamples]), boxes, ports, routes (as SVG
 * path data) and chip positions, for the wide and narrow overview and the opened Client app group.
 */
class HzBlueprintLayoutTest {
    private fun n(v: Float): String {
        val r = round(v * 100.0) / 100.0
        return if (r == kotlin.math.floor(r)) r.toLong().toString() else r.toString()
    }

    private fun box(b: HzBox) = "${n(b.x)},${n(b.y)},${n(b.w)},${n(b.h)}"

    /** The web `roundedPath` as SVG path data. */
    private fun d(points: List<Pair<Float, Float>>): String {
        val pts = points.filterIndexed { i, p -> i == 0 || p != points[i - 1] }
        val s = StringBuilder("M${n(pts[0].first)} ${n(pts[0].second)}")
        for (i in 1 until pts.size - 1) {
            val (ax, ay) = pts[i - 1]
            val (bx, by) = pts[i]
            val (cx, cy) = pts[i + 1]
            val la = hypot(ax - bx, ay - by)
            val lc = hypot(cx - bx, cy - by)
            val k = min(8f, min(la / 2, lc / 2))
            s.append(" L${n(bx + (ax - bx) / la * k)} ${n(by + (ay - by) / la * k)} Q${n(bx)} ${n(by)} ${n(bx + (cx - bx) / lc * k)} ${n(by + (cy - by) / lc * k)}")
        }
        s.append(" L${n(pts.last().first)} ${n(pts.last().second)}")
        return s.toString()
    }

    private fun case(level: String, narrow: Boolean, size: String, nodes: String, groups: String, ports: String, edges: String) {
        val l = hzLayoutBlueprint(HzAgentSamples.blueprintNodes, HzAgentSamples.blueprintGroups, HzAgentSamples.blueprintEdges, level, narrow)
        val name = "level \"$level\", ${if (narrow) "narrow" else "wide"}"
        assertEquals(size, "${n(l.width)}x${n(l.height)}", "$name: size")
        assertEquals(nodes, l.nodes.joinToString(" ") { "${it.vid}@${box(it.box)}" }, "$name: nodes")
        assertEquals(groups, l.groups.joinToString(" ") { "${it.vid}@${box(it.box)}#${it.count}${if (it.collapsed) "c" else ""}" }, "$name: groups")
        assertEquals(ports, l.ports.joinToString(" ") { "${it.vid}@${box(it.box)}=${it.label}" }, "$name: ports")
        assertEquals(edges, l.edges.joinToString("\n") { e -> "${e.key}|${d(e.points)}|${e.label?.let { "${n(it.x)},${n(it.y)}" } ?: ""}" }, "$name: edges")
    }

    @Test fun wideOverview() = case(
        level = "", narrow = false, size = "794x362",
        nodes = "n:model@28,50,124,52 n:sdk@28,146,124,52 n:tools@206,50,138,52 n:stream@210,146,130,52 n:processor@458,146,124,52 n:registry@630,146,124,52 n:data@455,254,130,52 n:views@630,254,124,52",
        groups = "g:host@16,16,148,194#2 g:client@434,78,344,240#5 g:renderer@446,112,320,98#2",
        ports = "",
        edges = "n:model>n:sdk|M90 102 L90 146|90,124\nn:sdk>n:stream|M152 172 L210 172|181,172\nn:model>n:tools|M152 76 L206 76|179,76\nn:stream>n:processor|M340 172 L458 172|399,172\nn:processor>n:registry|M582 172 L630 172|606,172\nn:registry>n:views|M692 198 L692 254|692,226\nn:processor>n:data|M520 198 L520 254|520,226\nn:data>n:stream|M455 280 L283 280 Q275 280 275 272 L275 198|365,280",
    )

    @Test fun wideOpenedGroup() = case(
        level = "client", narrow = false, size = "772x254",
        nodes = "n:processor@246,50,124,52 n:registry@246,146,124,52 n:data@442,50,130,52 n:views@445,146,124,52",
        groups = "g:renderer@234,16,148,194#2",
        ports = "p:in:stream@16,63,128,26=from SSE stream p:out:stream@656,63,100,26=to SSE stream",
        edges = "p:in:stream>n:processor|M144 76 L246 76|195,76\nn:processor>n:registry|M308 102 L308 146|308,124\nn:registry>n:views|M370 172 L445 172|407.5,172\nn:processor>n:data|M370 76 L442 76|406,76\nn:data>p:out:stream|M572 76 L656 76|614,76",
    )

    @Test fun narrowOpenedGroup() = case(
        level = "client", narrow = true, size = "348x392",
        nodes = "n:processor@26,118,124,52 n:registry@198,118,124,52 n:data@23,226,130,52 n:views@198,226,124,52",
        groups = "g:renderer@14,84,320,98#2",
        ports = "p:in:stream@24,14,128,26=from SSE stream p:out:stream@38,322,100,26=to SSE stream",
        edges = "p:in:stream>n:processor|M88 40 L88 118|88,79\nn:processor>n:registry|M150 144 L198 144|174,144\nn:registry>n:views|M260 170 L260 226|260,198\nn:processor>n:data|M88 170 L88 226|88,198\nn:data>p:out:stream|M88 278 L88 322|88,300",
    )

    @Test fun narrowOverviewClosesTheTopGroups() = case(
        level = "", narrow = true, size = "316x330",
        nodes = "n:tools@14,110,138,52 n:stream@172,110,130,52",
        groups = "g:host@21,14,124,52#2c g:client@175,234,124,52#5c",
        ports = "",
        edges = "g:host>n:stream|M83 66 L83 80 Q83 88 91 88 L229 88 Q237 88 237 96 L237 110|160,88\ng:host>n:tools|M83 66 L83 110|83,88\nn:stream>g:client|M247 162 L247 234|247,183.6\ng:client>n:stream|M227 234 L227 162|227,212.4",
    )

    @Test fun flowStatesAndNavigation() {
        val l = hzLayoutBlueprint(HzAgentSamples.blueprintNodes, HzAgentSamples.blueprintGroups, HzAgentSamples.blueprintEdges, "", false)
        val v = hzBlueprintFlowView(l, HzAgentSamples.blueprintEdges, HzAgentSamples.blueprintFlows[0].steps, 2)
        assertEquals(HzFlowEdgeState.Past, v.edgeState["n:model>n:sdk"])
        assertEquals(HzFlowEdgeState.Current, v.edgeState["n:stream>n:processor"])
        assertEquals(HzFlowEdgeState.Next, v.edgeState["n:registry>n:views"])
        assertEquals(setOf("n:stream", "n:processor"), v.lit)
        assertEquals("createSurface", v.chip)
        val stops = hzBlueprintFocusables(l)
        assertEquals("n:processor", hzBlueprintNearest(stops, "n:stream", 1, 0))
        assertEquals("n:sdk", hzBlueprintNearest(stops, "n:model", 0, 1))
        // The fit scales down only, centred across, top aligned.
        assertEquals(HzBlueprintView(1f, 3f, 0f), HzBlueprintView.fit(l, 800f, 420f))
        assertEquals(0.5f, HzBlueprintView.fit(l, 397f, 420f).zoom)
    }
}
