import CoreGraphics
import Foundation

/// One level of a Blueprint diagram, laid out as layered blocks (web `blueprintLayout.ts`, followed exactly so every
/// runtime draws the same diagram).
///
/// The open level (the whole diagram, or one group) is laid out along a base direction: left to right on a wide
/// canvas, top to bottom on a narrow one. Each group inside it is a block laid out the other way, and so on down.
/// Within a level, items (nodes and blocks) are ranked by the longest path through the edges between them (cycles
/// broken at DFS back edges), and each item is moved across the flow to line up with the nodes that point at it.
/// Edges that leave the open level end at ports: "from X" before the level, "to Y" after it.
public struct HzBlueprintLayout: Sendable {
    public enum Direction: Sendable { case horizontal, vertical }
    public enum End: Sendable { case from, to }
    public enum PortDirection: Sendable { case `in`, out }

    public struct Margin: Equatable, Sendable {
        public var x: CGFloat
        public var top: CGFloat
        public var bottom: CGFloat

        public init(x: CGFloat, top: CGFloat, bottom: CGFloat) {
            self.x = x
            self.top = top
            self.bottom = bottom
        }
    }

    public struct LaidNode: Sendable {
        /// The drawn item's id: `n:<node id>`.
        public let vid: String
        public let box: CGRect
        public let node: HzBlueprintNode
    }

    public struct LaidGroup: Sendable {
        /// `g:<group id>`.
        public let vid: String
        public let box: CGRect
        public let group: HzBlueprintGroup
        /// 1 for a top-level group.
        public let depth: Int
        /// Everything inside (nodes and groups): the label's number.
        public let count: Int
        /// The nodes inside.
        public let nodes: Int
        /// Drawn as a closed card (narrow overview).
        public let collapsed: Bool
    }

    public struct LaidPort: Sendable {
        /// `p:in:<node id>` or `p:out:<node id>`.
        public let vid: String
        public let box: CGRect
        public let direction: PortDirection
        /// "from SSE stream", "to Data model".
        public let label: String
    }

    public struct LaidEdge: Sendable {
        /// `<from vid>><to vid>`: one drawn edge, which may stand for several edges between collapsed groups.
        public let key: String
        public let from: String
        public let to: String
        /// The orthogonal route; corners are rounded when drawn (`path`).
        public let points: [CGPoint]
        public let label: (point: CGPoint, text: String)?
        public let kind: HzBlueprintEdgeKind
        public let members: [HzBlueprintEdge]
    }

    public let nodes: [LaidNode]
    /// Outer groups first, so inner ones draw over them.
    public let groups: [LaidGroup]
    public let ports: [LaidPort]
    public let edges: [LaidEdge]
    /// The boxes of the open level's top items, for the minimap.
    public let outline: [CGRect]
    public let width: CGFloat
    public let height: CGFloat
    private let inside: [String: String]
    private let portIDs: Set<String>

    /// The drawn item standing for a node at this level: itself, a collapsed group, a port, or nil when hidden.
    public func visual(of nodeID: String, end: End) -> String? {
        if let vid = inside[nodeID] { return vid }
        let port = "p:\(end == .from ? "in" : "out"):\(nodeID)"
        return portIDs.contains(port) ? port : nil
    }

    // MARK: Constants

    public static let nodeMinWidth: CGFloat = 124
    public static let nodeHeight: CGFloat = 52
    static let gap: [Direction: CGFloat] = [.horizontal: 40, .vertical: 44]
    static let crossGap: CGFloat = 20
    /// How far apart an edge and its reverse twin run.
    static let twinGap: CGFloat = 10
    static let padTop: CGFloat = 34, padSide: CGFloat = 12, padBottom: CGFloat = 12
    static let portHeight: CGFloat = 26
    public static let corner: CGFloat = 8

    /// A node is as wide as its text needs (13px label, 11px mono detail), plus its kind chip (28 + 9 gap) and 10px
    /// sides; 124 to 200.
    static func cardWidth(_ label: String, _ detail: String, chip: Bool = false) -> CGFloat {
        let text = max(CGFloat(label.utf16.count) * 7.3, CGFloat(detail.utf16.count) * 6.6)
        return min(200, max(nodeMinWidth, (text + 20 + (chip ? 37 : 18)).rounded(.up)))
    }

    /// Edge chips are 11px text with 6px padding; Inter averages about 6px a character at that size.
    public static func chipWidth(_ text: String) -> CGFloat { (CGFloat(text.utf16.count) * 6 + 12).rounded(.up) }

    static func portWidth(_ label: String, icon: Bool) -> CGFloat {
        (CGFloat(label.utf16.count) * 6 + 22 + (icon ? 16 : 0)).rounded(.up)
    }

    /// JavaScript's `Math.round` (halves round up, toward +∞).
    public static func jsRound(_ value: CGFloat) -> CGFloat { (value + 0.5).rounded(.down) }

    // MARK: Layout

    private final class Item {
        let vid: String
        let w: CGFloat
        let h: CGFloat
        let block: Block?
        let index: Int

        init(vid: String, w: CGFloat, h: CGFloat, block: Block? = nil, index: Int) {
            self.vid = vid
            self.w = w
            self.h = h
            self.block = block
            self.index = index
        }
    }

    private final class Block {
        let w: CGFloat
        let h: CGFloat
        /// Every drawn box inside, relative to the block, in drawing order.
        let boxes: [(String, CGRect)]
        let items: [(item: Item, x: CGFloat, y: CGFloat)]

        init(w: CGFloat, h: CGFloat, boxes: [(String, CGRect)], items: [(item: Item, x: CGFloat, y: CGFloat)]) {
            self.w = w
            self.h = h
            self.boxes = boxes
            self.items = items
        }
    }

    private struct Drawn {
        let from: String
        let to: String
        var members: [HzBlueprintEdge]
    }

    /// Lays out `level` ("" for the whole diagram) on a wide or narrow canvas with `margin` around the content.
    public init(nodes: [HzBlueprintNode], groups: [HzBlueprintGroup], edges: [HzBlueprintEdge], level: String,
                narrow: Bool, margin: Margin) {
        var groupByID: [String: HzBlueprintGroup] = [:]
        for group in groups { groupByID[group.id] = group }
        func parentOf(_ gid: String?) -> String {
            guard let gid, let group = groupByID[gid] else { return "" }
            return group.parent ?? ""
        }
        func containerOf(_ node: HzBlueprintNode) -> String {
            guard let group = node.group, groupByID[group] != nil else { return "" }
            return group
        }
        /// Whether container `c` sits at or below `ancestor` ("" is the root).
        func within(_ c: String, _ ancestor: String) -> Bool {
            var current = c
            for _ in 0..<64 {
                if current == ancestor { return true }
                if current.isEmpty { return false }
                current = parentOf(current)
            }
            return false
        }
        func depthOf(_ gid: String) -> Int {
            var depth = 0
            var current = gid
            while !current.isEmpty && depth < 64 {
                depth += 1
                current = parentOf(current)
            }
            return depth
        }
        // On a narrow canvas the overview shows its groups closed; opening one shows its insides.
        func collapsed(_ gid: String) -> Bool { narrow && level.isEmpty && parentOf(gid).isEmpty }
        var nodeByID: [String: HzBlueprintNode] = [:]
        for node in nodes where nodeByID[node.id] == nil { nodeByID[node.id] = node }

        /// The drawn item a node is part of at this level, or nil when it is outside the open level.
        func insideOf(_ nodeID: String) -> String? {
            guard let node = nodeByID[nodeID], within(containerOf(node), level) else { return nil }
            var vid = "n:\(node.id)"
            var current = containerOf(node)
            while current != level && !current.isEmpty {
                if collapsed(current) { vid = "g:\(current)" }
                current = parentOf(current)
            }
            return vid
        }

        // Drawn edges: endpoints mapped to drawn items; edges leaving the level end at a port per outside node.
        var portOrder: [String] = []
        var portLabels: [String: (direction: PortDirection, label: String)] = [:]
        func setPort(_ vid: String, _ direction: PortDirection, _ label: String) {
            if portLabels[vid] == nil { portOrder.append(vid) }
            portLabels[vid] = (direction, label)
        }
        var drawnOrder: [String] = []
        var drawn: [String: Drawn] = [:]
        for edge in edges {
            let a = insideOf(edge.from), b = insideOf(edge.to)
            guard a != nil || b != nil, let fromNode = nodeByID[edge.from], let toNode = nodeByID[edge.to] else { continue }
            var from = a ?? "", to = b ?? ""
            if a == nil {
                from = "p:in:\(edge.from)"
                setPort(from, .in, "from \(fromNode.label)")
            }
            if b == nil {
                to = "p:out:\(edge.to)"
                setPort(to, .out, "to \(toNode.label)")
            }
            if from == to { continue }
            let key = "\(from)>\(to)"
            if drawn[key] == nil {
                drawnOrder.append(key)
                drawn[key] = Drawn(from: from, to: to, members: [])
            }
            drawn[key]?.members.append(edge)
        }
        let drawnEdges = drawnOrder.map { drawn[$0]! }
        func labelOf(_ members: [HzBlueprintEdge]) -> String? { members.first { $0.label?.isEmpty == false }?.label }

        func layoutContainer(_ cid: String, _ dir: Direction) -> Block {
            var items: [Item] = []
            var seen = Set<String>()
            func push(_ vid: String, _ w: CGFloat, _ h: CGFloat, _ block: Block? = nil) {
                guard !seen.contains(vid) else { return }
                seen.insert(vid)
                items.append(Item(vid: vid, w: w, h: h, block: block, index: items.count))
            }
            let flipped: Direction = dir == .horizontal ? .vertical : .horizontal
            if cid == level {
                for vid in portOrder where portLabels[vid]!.direction == .in {
                    push(vid, Self.portWidth(portLabels[vid]!.label, icon: true), Self.portHeight)
                }
            }
            for node in nodes {
                let c = containerOf(node)
                guard within(c, cid) else { continue }
                if c == cid {
                    push("n:\(node.id)", Self.cardWidth(node.label, node.detail ?? "", chip: true), Self.nodeHeight)
                    continue
                }
                // The child group of `cid` that holds this node.
                var child = c
                while parentOf(child) != cid { child = parentOf(child) }
                let vid = "g:\(child)"
                if seen.contains(vid) { continue }
                if collapsed(child) {
                    push(vid, Self.cardWidth(groupByID[child]!.label, "00 nodes"), Self.nodeHeight)
                } else {
                    let inner = layoutContainer(child, flipped)
                    push(vid, inner.w + Self.padSide * 2, inner.h + Self.padTop + Self.padBottom, inner)
                }
            }
            for group in groups {
                // Empty groups still show, after the rest.
                guard parentOf(group.id) == cid, group.parent != group.id, !seen.contains("g:\(group.id)") else { continue }
                if collapsed(group.id) {
                    push("g:\(group.id)", Self.cardWidth(group.label, ""), Self.nodeHeight)
                } else {
                    let inner = layoutContainer(group.id, flipped)
                    push("g:\(group.id)", max(inner.w + Self.padSide * 2, Self.nodeMinWidth),
                         inner.h + Self.padTop + Self.padBottom, inner)
                }
            }
            if cid == level {
                for vid in portOrder where portLabels[vid]!.direction == .out {
                    push(vid, Self.portWidth(portLabels[vid]!.label, icon: false), Self.portHeight)
                }
            }

            // Which item holds a drawn item; its box inside that item (relative).
            var holder: [String: Item] = [:]
            var relBox: [String: CGRect] = [:]
            for item in items {
                holder[item.vid] = item
                relBox[item.vid] = CGRect(x: 0, y: 0, width: item.w, height: item.h)
                if let block = item.block {
                    for (vid, b) in block.boxes {
                        holder[vid] = item
                        relBox[vid] = CGRect(x: b.minX + Self.padSide, y: b.minY + Self.padTop, width: b.width,
                                             height: b.height)
                    }
                }
            }
            struct Local {
                let edge: Drawn
                let a: Item
                let b: Item
            }
            let local: [Local] = drawnEdges.compactMap { edge in
                guard let a = holder[edge.from], let b = holder[edge.to], a !== b else { return nil }
                return Local(edge: edge, a: a, b: b)
            }

            // Rank by longest path, dropping DFS back edges.
            var out: [[Item]] = Array(repeating: [], count: items.count)
            for e in local where !out[e.a.index].contains(where: { $0 === e.b }) { out[e.a.index].append(e.b) }
            var state = Array(repeating: 0, count: items.count)
            var order: [Item] = []
            var fwd: [[Item]] = Array(repeating: [], count: items.count)
            func visit(_ i: Item) {
                state[i.index] = 1
                for t in out[i.index] {
                    if state[t.index] == 1 { continue }
                    fwd[i.index].append(t)
                    if state[t.index] == 0 { visit(t) }
                }
                state[i.index] = 2
                order.append(i)
            }
            for item in items where state[item.index] == 0 { visit(item) }
            var rank = Array(repeating: 0, count: items.count)
            for i in order.reversed() {
                for t in fwd[i.index] { rank[t.index] = max(rank[t.index], rank[i.index] + 1) }
            }
            var ranks: [[Item]] = Array(repeating: [], count: (rank.max() ?? 0) + 1)
            for item in items { ranks[rank[item.index]].append(item) }

            func main(_ w: CGFloat, _ h: CGFloat) -> CGFloat { dir == .horizontal ? w : h }
            func cross(_ w: CGFloat, _ h: CGFloat) -> CGFloat { dir == .horizontal ? h : w }
            func crossOf(_ b: CGRect) -> CGFloat { dir == .horizontal ? b.minY + b.height / 2 : b.minX + b.width / 2 }

            // Main-axis gap after each rank: room for the labels of the edges that cross it.
            let rankSize = ranks.map { row in max(0, row.map { main($0.w, $0.h) }.max() ?? 0) }
            let gaps: [CGFloat] = ranks.indices.map { r in
                var g = Self.gap[dir]!
                for e in local {
                    guard let text = labelOf(e.edge.members) else { continue }
                    let ra = rank[e.a.index], rb = rank[e.b.index]
                    guard min(ra, rb) == r, max(ra, rb) == r + 1 else { continue }
                    if dir == .horizontal {
                        g = max(g, Self.chipWidth(text) + 12 - (e.a.block != nil ? Self.padSide : 0)
                                - (e.b.block != nil ? Self.padSide : 0))
                    } else if local.contains(where: { $0.a === e.b && $0.b === e.a && labelOf($0.edge.members) != nil }) {
                        // A labelled edge and its labelled reverse share the gap: room for two chips, one above the other.
                        g = max(g, 72)
                    }
                }
                return g
            }

            // Cross positions: each rank in barycentre order, each item pulled in line with the items that point at it.
            var placedCross: [Int: CGFloat] = [:]
            func absCross(_ vid: String) -> CGFloat { placedCross[holder[vid]!.index]! + crossOf(relBox[vid]!) }
            for r in ranks.indices {
                var want: [Int: CGFloat] = [:]
                for item in ranks[r] {
                    let ins = local.filter { $0.b === item && placedCross[$0.a.index] != nil }
                    if !ins.isEmpty {
                        want[item.index] = ins.reduce(0) { $0 + absCross($1.edge.from) - crossOf(relBox[$1.edge.to]!) }
                            / CGFloat(ins.count)
                    }
                }
                ranks[r].sort { p, q in
                    let kp = want[p.index], kq = want[q.index]
                    switch (kp, kq) {
                    case let (x?, y?) where x != y: return x < y
                    case (.some, nil): return true
                    case (nil, .some): return false
                    default: return p.index < q.index
                    }
                }
                var end: CGFloat?
                for item in ranks[r] {
                    let w = want[item.index]
                    let pos: CGFloat
                    if let end { pos = max(w ?? end + Self.crossGap, end + Self.crossGap) } else { pos = w ?? 0 }
                    placedCross[item.index] = pos
                    end = pos + cross(item.w, item.h)
                }
            }
            let minCross = min(0, placedCross.values.min() ?? 0)

            var placed: [(item: Item, x: CGFloat, y: CGFloat)] = []
            var at: CGFloat = 0
            for (r, row) in ranks.enumerated() {
                for item in row {
                    let m = at + (rankSize[r] - main(item.w, item.h)) / 2
                    let c = placedCross[item.index]! - minCross
                    placed.append((item, dir == .horizontal ? m : c, dir == .horizontal ? c : m))
                }
                at += rankSize[r] + (r < ranks.count - 1 ? gaps[r] : 0)
            }
            var boxes: [(String, CGRect)] = []
            var w: CGFloat = 0, h: CGFloat = 0
            for (item, x, y) in placed {
                boxes.append((item.vid, CGRect(x: x, y: y, width: item.w, height: item.h)))
                if let block = item.block {
                    for (vid, b) in block.boxes {
                        boxes.append((vid, CGRect(x: x + Self.padSide + b.minX, y: y + Self.padTop + b.minY,
                                                  width: b.width, height: b.height)))
                    }
                }
                w = max(w, x + item.w)
                h = max(h, y + item.h)
            }
            return Block(w: w, h: h, boxes: boxes, items: placed)
        }

        let baseDir: Direction = narrow ? .vertical : .horizontal
        let root = layoutContainer(level, baseDir)
        var absolute: [String: CGRect] = [:]
        var absoluteOrder: [String] = []
        for (vid, b) in root.boxes {
            if absolute[vid] == nil { absoluteOrder.append(vid) }
            absolute[vid] = b.offsetBy(dx: margin.x, dy: margin.top)
        }

        var laidNodes: [LaidNode] = []
        var laidGroups: [LaidGroup] = []
        var laidPorts: [LaidPort] = []
        func countIn(_ gid: String) -> Int {
            nodes.filter { within(containerOf($0), gid) }.count + groups.filter { $0.id != gid && within($0.id, gid) }.count
        }
        for vid in absoluteOrder {
            let box = absolute[vid]!
            if vid.hasPrefix("n:") {
                laidNodes.append(LaidNode(vid: vid, box: box, node: nodeByID[String(vid.dropFirst(2))]!))
            } else if vid.hasPrefix("g:") {
                let group = groupByID[String(vid.dropFirst(2))]!
                laidGroups.append(LaidGroup(vid: vid, box: box, group: group, depth: depthOf(group.id),
                                            count: countIn(group.id),
                                            nodes: nodes.filter { within(containerOf($0), group.id) }.count,
                                            collapsed: collapsed(group.id)))
            } else if let port = portLabels[vid] {
                laidPorts.append(LaidPort(vid: vid, box: box, direction: port.direction, label: port.label))
            }
        }
        // Outer groups first, so inner ones draw over them (a stable sort, as the web's).
        laidGroups = laidGroups.enumerated().sorted { a, b in
            a.element.depth != b.element.depth ? a.element.depth < b.element.depth : a.offset < b.offset
        }.map(\.element)

        let laidEdges: [LaidEdge] = drawnEdges.map { edge in
            let twin = drawn["\(edge.to)>\(edge.from)"] != nil
            let shift: CGFloat = twin ? (edge.from < edge.to ? -Self.twinGap : Self.twinGap) : 0
            let points = Self.route(absolute[edge.from]!, absolute[edge.to]!, baseDir, shift: shift)
            var label: (CGPoint, String)?
            if let text = labelOf(edge.members) {
                // On the longest segment: its middle, or a third of the way along for twins (which run opposite
                // ways), so their two chips sit at opposite ends.
                let f: CGFloat = twin ? 0.3 : 0.5
                var best: CGFloat = 0
                var spot = points[0]
                for i in 1..<points.count {
                    let a = points[i - 1], b = points[i]
                    let length = hypot(b.x - a.x, b.y - a.y)
                    if length > best {
                        best = length
                        spot = CGPoint(x: a.x + (b.x - a.x) * f, y: a.y + (b.y - a.y) * f)
                    }
                }
                label = (spot, text)
            }
            return LaidEdge(key: "\(edge.from)>\(edge.to)", from: edge.from, to: edge.to, points: points,
                            label: label, kind: edge.members[0].kind, members: edge.members)
        }

        var insideMap: [String: String] = [:]
        for node in nodes { if let vid = insideOf(node.id) { insideMap[node.id] = vid } }
        self.nodes = laidNodes
        self.groups = laidGroups
        self.ports = laidPorts
        self.edges = laidEdges
        self.outline = root.items.compactMap { absolute[$0.item.vid] }
        self.width = root.w + margin.x * 2
        self.height = root.h + margin.top + margin.bottom
        self.inside = insideMap
        self.portIDs = Set(portOrder)
    }

    /// Points of an orthogonal route from box `s` to box `t`: straight where they overlap across the line, an elbow
    /// when `t` lies ahead along the base direction, an L that comes back into `t`'s near side otherwise. `shift`
    /// moves a straight edge sideways, so an edge and its reverse twin run side by side.
    static func route(_ s: CGRect, _ t: CGRect, _ dir: Direction, shift: CGFloat) -> [CGPoint] {
        let scx = s.midX, scy = s.midY, tcx = t.midX, tcy = t.midY
        let ox = min(s.maxX, t.maxX) - max(s.minX, t.minX)
        let oy = min(s.maxY, t.maxY) - max(s.minY, t.minY)
        if ox >= 24 {
            let x = jsRound(max(s.minX, t.minX) + ox / 2) + shift
            return t.minY >= s.maxY ? [CGPoint(x: x, y: s.maxY), CGPoint(x: x, y: t.minY)]
                : [CGPoint(x: x, y: s.minY), CGPoint(x: x, y: t.maxY)]
        }
        if oy >= 16 {
            let y = jsRound(max(s.minY, t.minY) + oy / 2) + shift
            return t.minX >= s.maxX ? [CGPoint(x: s.maxX, y: y), CGPoint(x: t.minX, y: y)]
                : [CGPoint(x: s.minX, y: y), CGPoint(x: t.maxX, y: y)]
        }
        if dir == .horizontal {
            if t.minX >= s.maxX {
                let mx = jsRound((s.maxX + t.minX) / 2)
                return [CGPoint(x: s.maxX, y: scy), CGPoint(x: mx, y: scy), CGPoint(x: mx, y: tcy),
                        CGPoint(x: t.minX, y: tcy)]
            }
            let sx = tcx < scx ? s.minX : s.maxX
            return [CGPoint(x: sx, y: scy), CGPoint(x: tcx, y: scy), CGPoint(x: tcx, y: scy > tcy ? t.maxY : t.minY)]
        }
        if t.minY >= s.maxY {
            let my = jsRound((s.maxY + t.minY) / 2)
            return [CGPoint(x: scx, y: s.maxY), CGPoint(x: scx, y: my), CGPoint(x: tcx, y: my), CGPoint(x: tcx, y: t.minY)]
        }
        let sy = tcy < scy ? s.minY : s.maxY
        return [CGPoint(x: scx, y: sy), CGPoint(x: scx, y: tcy), CGPoint(x: scx > tcx ? t.maxX : t.minX, y: tcy)]
    }

    /// A rounded polyline (web `roundedPath`): each interior corner becomes a quadratic curve that starts and ends
    /// `radius` away (or half a segment).
    public static func roundedPath(_ points: [CGPoint], radius: CGFloat = corner) -> CGPath {
        var pts: [CGPoint] = []
        for p in points where pts.last != p { pts.append(p) }
        let path = CGMutablePath()
        guard pts.count >= 2 else { return path }
        path.move(to: pts[0])
        for i in 1..<(pts.count - 1) {
            let a = pts[i - 1], b = pts[i], c = pts[i + 1]
            let la = hypot(a.x - b.x, a.y - b.y), lc = hypot(c.x - b.x, c.y - b.y)
            let k = min(radius, la / 2, lc / 2)
            path.addLine(to: CGPoint(x: b.x + (a.x - b.x) / la * k, y: b.y + (a.y - b.y) / la * k))
            path.addQuadCurve(to: CGPoint(x: b.x + (c.x - b.x) / lc * k, y: b.y + (c.y - b.y) / lc * k), control: b)
        }
        path.addLine(to: pts[pts.count - 1])
        return path
    }
}
