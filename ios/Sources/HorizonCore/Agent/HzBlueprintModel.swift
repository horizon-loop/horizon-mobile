import CoreGraphics
import Foundation

/// What a Blueprint node is (web `BlueprintKind`): picks the kind chip's colour and glyph.
public enum HzBlueprintKind: String, Sendable, CaseIterable {
    case agent, service, stream, function, store, library, external

    /// The screen-reader name of the kind ("Agent").
    public var label: String { rawValue.prefix(1).uppercased() + rawValue.dropFirst() }
}

/// A box on the diagram (web `BlueprintNode`).
public struct HzBlueprintNode: Hashable, Sendable, Identifiable {
    public var id: String
    public var label: String
    /// A short mono line under the label: a protocol, a role, a count.
    public var detail: String?
    public var kind: HzBlueprintKind
    /// The group the node sits in; nil for the top level.
    public var group: String?

    public init(id: String, label: String, detail: String? = nil, kind: HzBlueprintKind = .service,
                group: String? = nil) {
        self.id = id
        self.label = label
        self.detail = detail
        self.kind = kind
        self.group = group
    }
}

/// A group of nodes (web `BlueprintGroup`), nested by `parent`.
public struct HzBlueprintGroup: Hashable, Sendable, Identifiable {
    public var id: String
    public var label: String
    public var parent: String?

    public init(id: String, label: String, parent: String? = nil) {
        self.id = id
        self.label = label
        self.parent = parent
    }
}

/// How an edge is drawn (web `BlueprintEdge.kind`): solid data, dashed async, dotted dependency.
public enum HzBlueprintEdgeKind: String, Sendable, CaseIterable { case data, async, dependency }

/// A connection between two nodes (web `BlueprintEdge`); `label` is drawn as a chip on it.
public struct HzBlueprintEdge: Hashable, Sendable {
    public var from: String
    public var to: String
    public var label: String?
    public var kind: HzBlueprintEdgeKind

    public init(from: String, to: String, label: String? = nil, kind: HzBlueprintEdgeKind = .data) {
        self.from = from
        self.to = to
        self.label = label
        self.kind = kind
    }
}

/// One step of a flow: the edge it walks and a sentence on what happens (web `BlueprintStep`).
public struct HzBlueprintStep: Hashable, Sendable {
    public var from: String
    public var to: String
    public var text: String

    public init(from: String, to: String, text: String) {
        self.from = from
        self.to = to
        self.text = text
    }
}

/// A walk-through of the diagram (web `BlueprintFlow`), picked from the flow menu.
public struct HzBlueprintFlow: Hashable, Sendable, Identifiable {
    public var id: String
    public var label: String
    public var steps: [HzBlueprintStep]

    public init(id: String, label: String, steps: [HzBlueprintStep]) {
        self.id = id
        self.label = label
        self.steps = steps
    }
}

/// A whole diagram: what `HzBlueprint` draws.
public struct HzBlueprintDiagram: Hashable, Sendable {
    public var title: String?
    public var nodes: [HzBlueprintNode]
    public var groups: [HzBlueprintGroup]
    public var edges: [HzBlueprintEdge]
    public var flows: [HzBlueprintFlow]

    public init(title: String? = nil, nodes: [HzBlueprintNode] = [], groups: [HzBlueprintGroup] = [],
                edges: [HzBlueprintEdge] = [], flows: [HzBlueprintFlow] = []) {
        self.title = title
        self.nodes = nodes
        self.groups = groups
        self.edges = edges
        self.flows = flows
    }
}

/// Where an edge stands in the current flow (web `EdgeState`).
public enum HzBlueprintEdgeState: String, Sendable { case off, past, current, next }

/// The pan and zoom of the canvas: content scaled by `zoom`, then moved by (`x`, `y`).
public struct HzBlueprintView: Equatable, Sendable {
    public var zoom: CGFloat
    public var x: CGFloat
    public var y: CGFloat

    public init(zoom: CGFloat = 1, x: CGFloat = 0, y: CGFloat = 0) {
        self.zoom = zoom
        self.x = x
        self.y = y
    }
}

/// The Blueprint's rules outside the layout (web `Blueprint`): flow state, the summary, the breadcrumb, fit and zoom.
public enum HzBlueprintLogic {
    public static let minZoom: CGFloat = 0.4
    public static let maxZoom: CGFloat = 2
    /// The zoom buttons' factor.
    public static let zoomStep: CGFloat = 1.2
    /// Narrower than this the Blueprint shows one level at a time, top to bottom.
    public static let narrowBelow: CGFloat = 560

    public static func clampZoom(_ zoom: CGFloat) -> CGFloat { min(maxZoom, max(minZoom, zoom)) }

    /// The canvas padding: 16 (narrow 14) at the sides and top, 44 below (room for the legend or zoom pill).
    public static func margin(narrow: Bool) -> HzBlueprintLayout.Margin {
        narrow ? .init(x: 14, top: 14, bottom: 44) : .init(x: 16, top: 16, bottom: 44)
    }

    /// The canvas height: `height`, else 420 (narrow 380).
    public static func canvasHeight(_ height: CGFloat?, narrow: Bool) -> CGFloat { height ?? (narrow ? 380 : 420) }

    /// The flow shown: `id`'s, else the first.
    public static func flow(_ flows: [HzBlueprintFlow], id: String?) -> HzBlueprintFlow? {
        flows.first { $0.id == id } ?? flows.first
    }

    /// `step` clamped to the flow's steps.
    public static func stepIndex(_ step: Int, in steps: [HzBlueprintStep]) -> Int {
        steps.isEmpty ? 0 : min(max(0, step), steps.count - 1)
    }

    /// The state of each drawn edge (by `LaidEdge.key`) at step `index`: past steps, the current one and the next;
    /// several steps on one drawn edge show the current, else past over next.
    public static func edgeStates(_ layout: HzBlueprintLayout, steps: [HzBlueprintStep],
                                  index: Int) -> [String: HzBlueprintEdgeState] {
        var states: [String: HzBlueprintEdgeState] = [:]
        for (i, step) in steps.enumerated() {
            let key = "\(layout.visual(of: step.from, end: .from) ?? "undefined")>\(layout.visual(of: step.to, end: .to) ?? "undefined")"
            let state: HzBlueprintEdgeState = i < index ? .past : i == index ? .current : .next
            let was = states[key]
            if was == nil || state == .current || (state == .past && was == .next) { states[key] = state }
        }
        return states
    }

    /// The drawn items the current step joins (they get the accent ring).
    public static func lit(_ layout: HzBlueprintLayout, step: HzBlueprintStep?) -> Set<String> {
        guard let step else { return [] }
        return Set([layout.visual(of: step.from, end: .from), layout.visual(of: step.to, end: .to)].compactMap { $0 })
    }

    /// The current step's edge label (the step bar's chip).
    public static func chip(_ edges: [HzBlueprintEdge], step: HzBlueprintStep?) -> String? {
        guard let step else { return nil }
        return edges.first { $0.from == step.from && $0.to == step.to }?.label
    }

    /// The header's subtitle: "3 groups · 8 nodes · drag to pan · ⌘ scroll to zoom · double-click a group to open it".
    public static func summary(groups: Int, nodes: Int) -> String {
        [groups > 0 ? "\(groups) \(groups == 1 ? "group" : "groups")" : "",
         "\(nodes) \(nodes == 1 ? "node" : "nodes")", "drag to pan", "⌘ scroll to zoom",
         groups > 0 ? "double-click a group to open it" : ""].filter { !$0.isEmpty }.joined(separator: " · ")
    }

    /// The open level: `level` when it names a group, else "" (the whole diagram).
    public static func level(_ level: String, in groups: [HzBlueprintGroup]) -> String {
        groups.contains { $0.id == level } ? level : ""
    }

    /// The breadcrumb's groups, outermost first, ending at the open level.
    public static func crumbs(_ level: String, in groups: [HzBlueprintGroup]) -> [HzBlueprintGroup] {
        var out: [HzBlueprintGroup] = []
        var current = groups.first { $0.id == level }
        while let group = current, out.count < 64 {
            out.insert(group, at: 0)
            current = group.parent.flatMap { parent in groups.first { $0.id == parent } }
        }
        return out
    }

    /// The level one up from `level` ("" from a top-level group).
    public static func parent(of level: String, in groups: [HzBlueprintGroup]) -> String {
        groups.first { $0.id == level }?.parent ?? ""
    }

    /// Fit: scaled down to the canvas when the level is bigger (never up), centred across, from the top.
    public static func fit(_ layout: HzBlueprintLayout, viewport: CGSize) -> HzBlueprintView {
        let width = viewport.width > 0 ? viewport.width : layout.width
        let zoom = clampZoom(min(1, width / layout.width, viewport.height / layout.height))
        return HzBlueprintView(zoom: zoom, x: HzBlueprintLayout.jsRound((width - layout.width * zoom) / 2), y: 0)
    }

    /// `view` zoomed by `factor` about the point `at` (canvas coordinates).
    public static func zoom(_ view: HzBlueprintView, by factor: CGFloat, at point: CGPoint) -> HzBlueprintView {
        let zoom = clampZoom(view.zoom * factor)
        return HzBlueprintView(zoom: zoom, x: point.x - (point.x - view.x) * zoom / view.zoom,
                               y: point.y - (point.y - view.y) * zoom / view.zoom)
    }

    /// The zoom percentage label: "99%".
    public static func percent(_ zoom: CGFloat) -> String { "\(Int(HzBlueprintLayout.jsRound(zoom * 100)))%" }

    /// "1 node", "3 nodes".
    public static func nodes(_ count: Int) -> String { "\(count) \(count == 1 ? "node" : "nodes")" }
}
