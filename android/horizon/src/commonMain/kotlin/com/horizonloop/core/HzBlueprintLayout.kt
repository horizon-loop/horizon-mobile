package com.horizonloop.core

import androidx.compose.ui.graphics.Path
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/*
 * Blueprint's data and layout (web `ai/Blueprint.tsx`, `ai/blueprintLayout.ts`), shared by the desktop and phone
 * builds so every runtime draws the same diagram. One level of a nested diagram is laid out as layered blocks: the
 * open level (the whole diagram, or one group) runs along a base direction, left to right on a wide canvas and top to
 * bottom on a narrow one; each group inside it is a block laid out the other way, and so on down. Within a level,
 * items are ranked by the longest path through the edges between them (cycles broken at DFS back edges), and each item
 * moves across the flow to line up with the items that point at it. Edges that leave the open level end at ports:
 * "from X" before the level, "to Y" after it. Units are dp (web px).
 */

/** Web `BlueprintKind`: the node's chip colour and glyph. */
enum class HzBlueprintKind(val text: String) {
    Agent("Agent"), Service("Service"), Stream("Stream"), Function("Function"), Store("Store"), Library("Library"), External("External"),
}

/** A box on the diagram: a service, a store, an agent. [detail] is a short mono line under the label. */
data class HzBlueprintNode(
    val id: String,
    val label: String,
    val detail: String? = null,
    val kind: HzBlueprintKind = HzBlueprintKind.Service,
    val group: String? = null,
)

/** A group of nodes; [parent] nests it. */
data class HzBlueprintGroup(val id: String, val label: String, val parent: String? = null)

/** Web `BlueprintEdge.kind`: solid data, dashed async, dotted dependency. */
enum class HzBlueprintEdgeKind { Data, Async, Dependency }

/** An arrow between two nodes, with an optional chip [label]. */
data class HzBlueprintEdge(
    val from: String,
    val to: String,
    val label: String? = null,
    val kind: HzBlueprintEdgeKind = HzBlueprintEdgeKind.Data,
)

/** One step of a flow: the edge it walks and what happens on it. */
data class HzBlueprintStep(val from: String, val to: String, val text: String)

/** A walk-through of the diagram, picked from the flow menu. */
data class HzBlueprintFlow(val id: String, val label: String, val steps: List<HzBlueprintStep>)

/** A box in diagram units (dp). */
data class HzBox(val x: Float, val y: Float, val w: Float, val h: Float) {
    val cx: Float get() = x + w / 2
    val cy: Float get() = y + h / 2
}

/** A drawn node; [vid] is `n:<id>`. */
data class HzLaidNode(val vid: String, val box: HzBox, val node: HzBlueprintNode)

/**
 * A drawn group; [vid] is `g:<id>`. [count] is everything inside (nodes and groups, the label's number), [nodes] the
 * nodes alone; a [collapsed] group draws as a closed card.
 */
data class HzLaidGroup(
    val vid: String,
    val box: HzBox,
    val group: HzBlueprintGroup,
    val depth: Int,
    val count: Int,
    val nodes: Int,
    val collapsed: Boolean,
)

/** A port where an edge leaves the open level: "from X" ([incoming]) or "to Y". */
data class HzLaidPort(val vid: String, val box: HzBox, val incoming: Boolean, val label: String)

/** A chip on an edge, centred on ([x], [y]). */
data class HzEdgeLabel(val x: Float, val y: Float, val text: String)

/**
 * One drawn edge ([key] `<from vid>><to vid>`), which may stand for several edges between closed groups: its
 * orthogonal route [points] (corners rounded when drawn, see [hzRoundedPath]) and its chip.
 */
data class HzLaidEdge(
    val key: String,
    val from: String,
    val to: String,
    val points: List<Pair<Float, Float>>,
    val label: HzEdgeLabel?,
    val kind: HzBlueprintEdgeKind,
    val members: List<HzBlueprintEdge>,
)

/** Canvas padding around the content. */
data class HzBlueprintMargin(val x: Float, val top: Float, val bottom: Float) {
    companion object {
        val Wide = HzBlueprintMargin(16f, 16f, 44f)
        val Narrow = HzBlueprintMargin(14f, 14f, 44f)
    }
}

/** One level laid out: what to draw, the open level's top items ([outline], for the minimap) and the canvas size. */
class HzBlueprintLayout internal constructor(
    val nodes: List<HzLaidNode>,
    val groups: List<HzLaidGroup>,
    val ports: List<HzLaidPort>,
    val edges: List<HzLaidEdge>,
    val outline: List<HzBox>,
    val width: Float,
    val height: Float,
    private val visual: (String, Boolean) -> String?,
) {
    /** The drawn item standing for a node at this level: itself, a closed group, a port, or null when it is hidden. */
    fun visualOf(nodeId: String, from: Boolean): String? = visual(nodeId, from)
}

const val HZ_BLUEPRINT_NODE_MIN_W = 124f
const val HZ_BLUEPRINT_NODE_H = 52f
private const val GAP_H = 40f
private const val GAP_V = 44f
private const val CROSS_GAP = 20f
private const val TWIN_GAP = 10f
private const val PAD_TOP = 34f
private const val PAD_SIDE = 12f
private const val PAD_BOTTOM = 12f
private const val PORT_H = 26f
private const val CORNER = 8f

/** A node is as wide as its text needs (13 label, 11 mono detail), plus its kind chip (28 + 9 gap) and 10 sides; 124 to 200. */
private fun cardWidth(label: String, detail: String, chip: Boolean = false): Float =
    min(200f, max(HZ_BLUEPRINT_NODE_MIN_W, ceil(max(label.length * 7.3f, detail.length * 6.6f) + 20f + (if (chip) 37f else 18f))))

/** Edge chips are 11 text with 6 padding; Inter averages about 6 a character at that size. */
fun hzBlueprintChipWidth(text: String): Float = ceil(text.length * 6f + 12f)

private fun portWidth(label: String, icon: Boolean): Float = ceil(label.length * 6f + 22f + (if (icon) 16f else 0f))

/** JavaScript's `Math.round`: halves round up. */
private fun jsRound(v: Float): Float = floor(v + 0.5f)

private class Item(val vid: String, val w: Float, val h: Float, val block: Block? = null)

private class Block(val w: Float, val h: Float, val boxes: Map<String, HzBox>, val items: List<Triple<Item, Float, Float>>)

private class Drawn(val from: String, val to: String, val members: MutableList<HzBlueprintEdge>)

/**
 * Lays out [level] ("" for the whole diagram) of a diagram: wide (left to right) or [narrow] (top to bottom, the
 * top-level groups closed on the overview).
 */
fun hzLayoutBlueprint(
    nodes: List<HzBlueprintNode>,
    groups: List<HzBlueprintGroup>,
    edges: List<HzBlueprintEdge>,
    level: String,
    narrow: Boolean,
    margin: HzBlueprintMargin = if (narrow) HzBlueprintMargin.Narrow else HzBlueprintMargin.Wide,
): HzBlueprintLayout {
    val groupById = LinkedHashMap<String, HzBlueprintGroup>().apply { for (g in groups) put(g.id, g) }
    fun parentOf(gid: String?): String = if (gid != null && gid in groupById) groupById.getValue(gid).parent ?: "" else ""
    fun containerOf(n: HzBlueprintNode): String = if (n.group != null && n.group in groupById) n.group else ""
    fun within(c: String, ancestor: String): Boolean {
        var cur = c
        repeat(64) {
            if (cur == ancestor) return true
            if (cur == "") return false
            cur = parentOf(cur)
        }
        return false
    }
    fun depthOf(gid: String): Int {
        var d = 0
        var cur = gid
        while (cur != "" && d < 64) { d++; cur = parentOf(cur) }
        return d
    }
    // On a narrow canvas the overview shows its groups closed; opening one shows its insides.
    fun collapsed(gid: String) = narrow && level == "" && parentOf(gid) == ""
    val nodeById = LinkedHashMap<String, HzBlueprintNode>().apply { for (n in nodes) put(n.id, n) }

    fun inside(nodeId: String): String? {
        val n = nodeById[nodeId] ?: return null
        if (!within(containerOf(n), level)) return null
        var vid = "n:${n.id}"
        var cur = containerOf(n)
        while (cur != level && cur != "") {
            if (collapsed(cur)) vid = "g:$cur"
            cur = parentOf(cur)
        }
        return vid
    }

    // Drawn edges: endpoints mapped to drawn items; edges leaving the level end at a port per outside node.
    val portLabels = LinkedHashMap<String, Pair<Boolean, String>>()
    val drawn = LinkedHashMap<String, Drawn>()
    for (e in edges) {
        val a = inside(e.from)
        val b = inside(e.to)
        if ((a == null && b == null) || e.from !in nodeById || e.to !in nodeById) continue
        val from = a ?: "p:in:${e.from}".also { portLabels[it] = true to "from ${nodeById.getValue(e.from).label}" }
        val to = b ?: "p:out:${e.to}".also { portLabels[it] = false to "to ${nodeById.getValue(e.to).label}" }
        if (from == to) continue
        drawn.getOrPut("$from>$to") { Drawn(from, to, ArrayList()) }.members += e
    }
    val drawnEdges = drawn.values.toList()
    fun labelOf(members: List<HzBlueprintEdge>) = members.firstOrNull { !it.label.isNullOrEmpty() }?.label
    val baseHorizontal = !narrow

    fun layoutContainer(cid: String, horizontal: Boolean): Block {
        val items = ArrayList<Item>()
        val seen = HashSet<String>()
        fun push(it: Item) { if (seen.add(it.vid)) items += it }
        if (cid == level) for ((vid, p) in portLabels) if (p.first) push(Item(vid, portWidth(p.second, true), PORT_H))
        // Items in first-appearance order: groups where their first node appears, then nodes.
        for (n in nodes) {
            val c = containerOf(n)
            if (!within(c, cid)) continue
            if (c == cid) {
                push(Item("n:${n.id}", cardWidth(n.label, n.detail ?: "", true), HZ_BLUEPRINT_NODE_H))
                continue
            }
            var child = c
            while (parentOf(child) != cid) child = parentOf(child)
            val vid = "g:$child"
            if (vid in seen) continue
            if (collapsed(child)) {
                push(Item(vid, cardWidth(groupById.getValue(child).label, "00 nodes"), HZ_BLUEPRINT_NODE_H))
            } else {
                val inner = layoutContainer(child, !horizontal)
                push(Item(vid, inner.w + PAD_SIDE * 2, inner.h + PAD_TOP + PAD_BOTTOM, inner))
            }
        }
        // Empty groups still show, after the rest.
        for (g in groups) {
            if (parentOf(g.id) == cid && g.parent != g.id && "g:${g.id}" !in seen) {
                val inner = if (collapsed(g.id)) null else layoutContainer(g.id, !horizontal)
                push(
                    if (inner != null) Item("g:${g.id}", max(inner.w + PAD_SIDE * 2, HZ_BLUEPRINT_NODE_MIN_W), inner.h + PAD_TOP + PAD_BOTTOM, inner)
                    else Item("g:${g.id}", cardWidth(g.label, ""), HZ_BLUEPRINT_NODE_H),
                )
            }
        }
        if (cid == level) for ((vid, p) in portLabels) if (!p.first) push(Item(vid, portWidth(p.second, false), PORT_H))

        // Which item holds a drawn item; its box inside that item (relative).
        val holder = HashMap<String, Item>()
        val relBox = HashMap<String, HzBox>()
        for (it in items) {
            holder[it.vid] = it
            relBox[it.vid] = HzBox(0f, 0f, it.w, it.h)
            it.block?.boxes?.forEach { (vid, b) ->
                holder[vid] = it
                relBox[vid] = HzBox(b.x + PAD_SIDE, b.y + PAD_TOP, b.w, b.h)
            }
        }
        class Local(val e: Drawn, val a: Item, val b: Item)
        val local = drawnEdges.filter { holder[it.from] != null && holder[it.to] != null && holder[it.from] !== holder[it.to] }
            .map { Local(it, holder.getValue(it.from), holder.getValue(it.to)) }

        // Rank by longest path, dropping DFS back edges.
        val out = LinkedHashMap<Item, MutableList<Item>>().apply { for (i in items) put(i, ArrayList()) }
        for (e in local) if (e.b !in out.getValue(e.a)) out.getValue(e.a) += e.b
        val state = HashMap<Item, Int>()
        val order = ArrayList<Item>()
        val fwd = HashMap<Item, MutableList<Item>>().apply { for (i in items) put(i, ArrayList()) }
        fun visit(i: Item) {
            state[i] = 1
            for (t in out.getValue(i)) {
                if (state[t] == 1) continue
                fwd.getValue(i) += t
                if (state[t] == null) visit(t)
            }
            state[i] = 2
            order += i
        }
        for (i in items) if (state[i] == null) visit(i)
        val rank = HashMap<Item, Int>().apply { for (i in items) put(i, 0) }
        for (i in order.asReversed()) for (t in fwd.getValue(i)) rank[t] = max(rank.getValue(t), rank.getValue(i) + 1)
        val ranks = List((rank.values.maxOrNull() ?: 0) + 1) { ArrayList<Item>() }
        for (i in items) ranks[rank.getValue(i)] += i

        fun main(w: Float, h: Float) = if (horizontal) w else h
        fun cross(w: Float, h: Float) = if (horizontal) h else w
        fun crossOf(b: HzBox) = if (horizontal) b.y + b.h / 2 else b.x + b.w / 2

        // Main-axis gap after each rank: room for the labels of the edges that cross it.
        val rankSize = ranks.map { r -> r.maxOfOrNull { main(it.w, it.h) }?.coerceAtLeast(0f) ?: 0f }
        val gaps = ranks.indices.map { r ->
            var g = if (horizontal) GAP_H else GAP_V
            for (e in local) {
                val text = labelOf(e.e.members) ?: continue
                val ra = rank.getValue(e.a)
                val rb = rank.getValue(e.b)
                if (min(ra, rb) != r || max(ra, rb) != r + 1) continue
                if (horizontal) {
                    g = max(g, hzBlueprintChipWidth(text) + 12f - (if (e.a.block != null) PAD_SIDE else 0f) - (if (e.b.block != null) PAD_SIDE else 0f))
                } else if (local.any { o -> o.a === e.b && o.b === e.a && labelOf(o.e.members) != null }) {
                    // A labelled edge and its labelled reverse share the gap: room for two chips, one above the other.
                    g = max(g, 72f)
                }
            }
            g
        }

        // Cross positions: each rank in barycentre order, each item pulled in line with the items that point at it.
        val placedCross = HashMap<Item, Float>()
        fun absCross(vid: String): Float = placedCross.getValue(holder.getValue(vid)) + crossOf(relBox.getValue(vid))
        for (row in ranks) {
            val want = HashMap<Item, Float?>()
            for (it in row) {
                val ins = local.filter { e -> e.b === it && e.a in placedCross }
                want[it] = if (ins.isEmpty()) null else ins.sumOf { e -> (absCross(e.e.from) - crossOf(relBox.getValue(e.e.to))).toDouble() }.toFloat() / ins.size
            }
            row.sortWith(compareBy<Item>({ want[it] ?: Float.POSITIVE_INFINITY }, { items.indexOf(it) }))
            var end = Float.NEGATIVE_INFINITY
            for (it in row) {
                val w = want[it]
                val pos = if (end == Float.NEGATIVE_INFINITY) w ?: 0f else max(w ?: (end + CROSS_GAP), end + CROSS_GAP)
                placedCross[it] = pos
                end = pos + cross(it.w, it.h)
            }
        }
        val minCross = min(0f, placedCross.values.minOrNull() ?: 0f)

        val placed = ArrayList<Triple<Item, Float, Float>>()
        var at = 0f
        ranks.forEachIndexed { r, row ->
            for (it in row) {
                val m = at + (rankSize[r] - main(it.w, it.h)) / 2
                val c = placedCross.getValue(it) - minCross
                placed += Triple(it, if (horizontal) m else c, if (horizontal) c else m)
            }
            at += rankSize[r] + if (r < ranks.size - 1) gaps[r] else 0f
        }
        val boxes = LinkedHashMap<String, HzBox>()
        var w = 0f
        var h = 0f
        for ((item, x, y) in placed) {
            boxes[item.vid] = HzBox(x, y, item.w, item.h)
            item.block?.boxes?.forEach { (vid, b) -> boxes[vid] = HzBox(x + PAD_SIDE + b.x, y + PAD_TOP + b.y, b.w, b.h) }
            w = max(w, x + item.w)
            h = max(h, y + item.h)
        }
        return Block(w, h, boxes, placed)
    }

    val root = layoutContainer(level, baseHorizontal)
    val abs = LinkedHashMap<String, HzBox>()
    for ((vid, b) in root.boxes) abs[vid] = HzBox(b.x + margin.x, b.y + margin.top, b.w, b.h)

    val laidNodes = ArrayList<HzLaidNode>()
    val laidGroups = ArrayList<HzLaidGroup>()
    val laidPorts = ArrayList<HzLaidPort>()
    fun nodesIn(gid: String) = nodes.count { within(containerOf(it), gid) }
    for ((vid, box) in abs) {
        when {
            vid.startsWith("n:") -> laidNodes += HzLaidNode(vid, box, nodeById.getValue(vid.substring(2)))
            vid.startsWith("g:") -> {
                val g = groupById.getValue(vid.substring(2))
                val count = nodesIn(g.id) + groups.count { it.id != g.id && within(it.id, g.id) }
                laidGroups += HzLaidGroup(vid, box, g, depthOf(g.id), count, nodesIn(g.id), collapsed(g.id))
            }
            else -> portLabels.getValue(vid).let { laidPorts += HzLaidPort(vid, box, it.first, it.second) }
        }
    }
    // Outer groups first, so inner ones draw over them.
    laidGroups.sortBy { it.depth }

    val laidEdges = drawnEdges.map { d ->
        val twin = "${d.to}>${d.from}" in drawn
        val pts = route(abs.getValue(d.from), abs.getValue(d.to), baseHorizontal, if (twin) (if (d.from < d.to) -TWIN_GAP else TWIN_GAP) else 0f)
        val text = labelOf(d.members)
        val label = text?.let {
            // On the longest segment: its middle, or 30% along for twins (which run opposite ways), so the two chips
            // sit at opposite ends.
            val f = if (twin) 0.3f else 0.5f
            var best = 0f
            var at = pts[0]
            for (i in 1 until pts.size) {
                val (ax, ay) = pts[i - 1]
                val (bx, by) = pts[i]
                val len = hypot(bx - ax, by - ay)
                if (len > best) { best = len; at = (ax + (bx - ax) * f) to (ay + (by - ay) * f) }
            }
            HzEdgeLabel(at.first, at.second, it)
        }
        HzLaidEdge("${d.from}>${d.to}", d.from, d.to, pts, label, d.members[0].kind, d.members)
    }

    val outline = root.items.mapNotNull { abs[it.first.vid] }
    return HzBlueprintLayout(
        laidNodes, laidGroups, laidPorts, laidEdges, outline,
        root.w + margin.x * 2, root.h + margin.top + margin.bottom,
    ) { nodeId, from ->
        inside(nodeId) ?: "p:${if (from) "in" else "out"}:$nodeId".takeIf { it in portLabels }
    }
}

/**
 * An orthogonal route from box [s] to box [t]: straight where they overlap across the line, an elbow when [t] lies
 * ahead along the base direction, an L that comes back into [t]'s near side otherwise. [shift] moves a straight edge
 * sideways, so an edge and its reverse twin run side by side.
 */
private fun route(s: HzBox, t: HzBox, horizontal: Boolean, shift: Float): List<Pair<Float, Float>> {
    val ox = min(s.x + s.w, t.x + t.w) - max(s.x, t.x)
    val oy = min(s.y + s.h, t.y + t.h) - max(s.y, t.y)
    if (ox >= 24) {
        val x = jsRound(max(s.x, t.x) + ox / 2) + shift
        return if (t.y >= s.y + s.h) listOf(x to s.y + s.h, x to t.y) else listOf(x to s.y, x to t.y + t.h)
    }
    if (oy >= 16) {
        val y = jsRound(max(s.y, t.y) + oy / 2) + shift
        return if (t.x >= s.x + s.w) listOf(s.x + s.w to y, t.x to y) else listOf(s.x to y, t.x + t.w to y)
    }
    if (horizontal) {
        if (t.x >= s.x + s.w) {
            val mx = jsRound((s.x + s.w + t.x) / 2)
            return listOf(s.x + s.w to s.cy, mx to s.cy, mx to t.cy, t.x to t.cy)
        }
        val sx = if (t.cx < s.cx) s.x else s.x + s.w
        return listOf(sx to s.cy, t.cx to s.cy, t.cx to if (s.cy > t.cy) t.y + t.h else t.y)
    }
    if (t.y >= s.y + s.h) {
        val my = jsRound((s.y + s.h + t.y) / 2)
        return listOf(s.cx to s.y + s.h, s.cx to my, t.cx to my, t.cx to t.y)
    }
    val sy = if (t.cy < s.cy) s.y else s.y + s.h
    return listOf(s.cx to sy, s.cx to t.cy, (if (s.cx > t.cx) t.x + t.w else t.x) to t.cy)
}

/** [points] without consecutive repeats. */
private fun clean(points: List<Pair<Float, Float>>): List<Pair<Float, Float>> =
    points.filterIndexed { i, p -> i == 0 || p != points[i - 1] }

/**
 * The rounded polyline of [points] (web `roundedPath`): each interior corner becomes a quadratic curve that starts and
 * ends [radius] away (or half a segment), everything scaled by [scale] (dp to px).
 */
fun hzRoundedPath(points: List<Pair<Float, Float>>, scale: Float, radius: Float = CORNER): Path {
    val pts = clean(points)
    val path = Path()
    if (pts.size < 2) return path
    path.moveTo(pts[0].first * scale, pts[0].second * scale)
    for (i in 1 until pts.size - 1) {
        val (ax, ay) = pts[i - 1]
        val (bx, by) = pts[i]
        val (cx, cy) = pts[i + 1]
        val la = hypot(ax - bx, ay - by)
        val lc = hypot(cx - bx, cy - by)
        val k = min(radius, min(la / 2, lc / 2))
        path.lineTo((bx + (ax - bx) / la * k) * scale, (by + (ay - by) / la * k) * scale)
        path.quadraticTo(bx * scale, by * scale, (bx + (cx - bx) / lc * k) * scale, (by + (cy - by) / lc * k) * scale)
    }
    path.lineTo(pts.last().first * scale, pts.last().second * scale)
    return path
}

/** The end of [points] and the unit direction of its last segment (where the arrow head goes). */
fun hzRouteEnd(points: List<Pair<Float, Float>>): Pair<Pair<Float, Float>, Pair<Float, Float>> {
    val pts = clean(points)
    val end = pts.last()
    val prev = pts.getOrElse(pts.size - 2) { end }
    val len = hypot(end.first - prev.first, end.second - prev.second).takeIf { it > 0f } ?: 1f
    return end to ((end.first - prev.first) / len to (end.second - prev.second) / len)
}

/** Where a flow step's edge stands relative to the current step. */
enum class HzFlowEdgeState { Off, Past, Current, Next }

/**
 * A flow's look on a layout: each drawn edge's state, the drawn items of the current step ([lit]) and the current edge's
 * label ([chip]).
 */
class HzBlueprintFlowView(val edgeState: Map<String, HzFlowEdgeState>, val lit: Set<String>, val chip: String?)

/** The flow view of step [index] of [steps] on [layout]. */
fun hzBlueprintFlowView(layout: HzBlueprintLayout, edges: List<HzBlueprintEdge>, steps: List<HzBlueprintStep>, index: Int): HzBlueprintFlowView {
    val state = LinkedHashMap<String, HzFlowEdgeState>()
    steps.forEachIndexed { i, s ->
        val key = "${layout.visualOf(s.from, true)}>${layout.visualOf(s.to, false)}"
        val st = when {
            i < index -> HzFlowEdgeState.Past
            i == index -> HzFlowEdgeState.Current
            else -> HzFlowEdgeState.Next
        }
        val was = state[key]
        if (was == null || st == HzFlowEdgeState.Current || (st == HzFlowEdgeState.Past && was == HzFlowEdgeState.Next)) state[key] = st
    }
    val current = steps.getOrNull(index)
    val lit = if (current == null) emptySet() else setOfNotNull(layout.visualOf(current.from, true), layout.visualOf(current.to, false))
    val chip = current?.let { c -> edges.firstOrNull { it.from == c.from && it.to == c.to }?.label }
    return HzBlueprintFlowView(state, lit, chip)
}

/** Blueprint's pan and zoom: content offset ([x], [y], canvas units) and [zoom]. */
data class HzBlueprintView(val zoom: Float, val x: Float, val y: Float) {
    companion object {
        const val MIN = 0.4f
        const val MAX = 2f
        const val STEP = 1.2f

        fun clamp(z: Float): Float = min(MAX, max(MIN, z))

        /** Fit: scaled down to the canvas when the level is bigger, never up; centred across, from the top down. */
        fun fit(layout: HzBlueprintLayout, width: Float, height: Float): HzBlueprintView {
            val z = clamp(min(1f, min(width / layout.width, height / layout.height)))
            return HzBlueprintView(z, jsRound((width - layout.width * z) / 2), 0f)
        }
    }

    /** Zoomed by [factor] about ([cx], [cy]) in canvas coordinates. */
    fun zoomAt(factor: Float, cx: Float, cy: Float): HzBlueprintView {
        val z = clamp(zoom * factor)
        return HzBlueprintView(z, cx - (cx - x) * z / zoom, cy - (cy - y) * z / zoom)
    }

    /** Moved so that [b] is inside the canvas ([width] x [height]) with 8 to spare. */
    fun reveal(b: HzBox, width: Float, height: Float): HzBlueprintView {
        val left = x + b.x * zoom
        val top = y + b.y * zoom
        val right = left + b.w * zoom
        val bottom = top + b.h * zoom
        val dx = if (left < 8) 8 - left else if (right > width - 8) width - 8 - right else 0f
        val dy = if (top < 8) 8 - top else if (bottom > height - 8) height - 8 - bottom else 0f
        return if (dx != 0f || dy != 0f) copy(x = x + dx, y = y + dy) else this
    }
}

/**
 * The focus stops of a layout (web `focusables`): each group's label (a closed group: its card) and each node, by
 * drawn id, with the box keyboard focus scrolls into view.
 */
fun hzBlueprintFocusables(layout: HzBlueprintLayout): List<Pair<String, HzBox>> =
    layout.groups.map { g -> g.vid to (if (g.collapsed) g.box else HzBox(g.box.x, g.box.y, min(g.box.w, 160f), 28f)) } +
        layout.nodes.map { it.vid to it.box }

/** The focus stop nearest [from] in direction ([dx], [dy]) (arrow keys), or null. */
fun hzBlueprintNearest(stops: List<Pair<String, HzBox>>, from: String, dx: Int, dy: Int): String? {
    val here = stops.firstOrNull { it.first == from }?.second ?: return null
    var best: Pair<String, Float>? = null
    for ((vid, b) in stops) {
        if (vid == from) continue
        val ddx = b.cx - here.cx
        val ddy = b.cy - here.cy
        val along = ddx * dx + ddy * dy
        if (along <= 4) continue
        val score = along + abs(ddx * dy + ddy * dx) * 2
        if (best == null || score < best.second) best = vid to score
    }
    return best?.first
}

/** The header's summary: "3 groups · 8 nodes · drag to pan · ⌘ scroll to zoom · double-click a group to open it". */
fun hzBlueprintSummary(groups: Int, nodes: Int): String = listOfNotNull(
    if (groups > 0) "$groups ${if (groups == 1) "group" else "groups"}" else null,
    "$nodes ${if (nodes == 1) "node" else "nodes"}",
    "drag to pan",
    "⌘ scroll to zoom",
    if (groups > 0) "double-click a group to open it" else null,
).joinToString(" · ")
