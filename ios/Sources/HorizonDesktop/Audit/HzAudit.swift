#if os(macOS)
import SwiftUI

// Padding audit for the desktop kit: the measurable half of the HorizonUI padding rules (P2–P6), ported from
// horizon-gpui/crates/horizon-core/src/audit.rs (the same algorithm as HorizonMobile's, which is iOS-only).
// Components tag their container and items with `hzAuditTag`; a test host collects the frames with `hzAuditCollect`
// and checks them with `HzPaddingAudit.audit`.

/// A tagged box and its corner radius (a pill passes half its height or any larger value: it is clamped).
public struct HzAuditShape: Equatable, Sendable {
    public var frame: CGRect
    public var radius: CGFloat

    public init(_ frame: CGRect, radius: CGFloat = 0) {
        self.frame = frame
        self.radius = radius
    }

    /// The radius SwiftUI paints: at most half the shorter side.
    var paintedRadius: CGFloat { min(radius, min(frame.width, frame.height) / 2) }
}

struct HzAuditKey: PreferenceKey {
    static let defaultValue: [String: (anchor: Anchor<CGRect>, radius: CGFloat)] = [:]
    static func reduce(value: inout [String: (anchor: Anchor<CGRect>, radius: CGFloat)],
                       nextValue: () -> [String: (anchor: Anchor<CGRect>, radius: CGFloat)]) {
        value.merge(nextValue()) { _, new in new }
    }
}

private struct HzAuditEnabledKey: EnvironmentKey {
    static let defaultValue = false
}

extension EnvironmentValues {
    var hzAuditEnabled: Bool {
        get { self[HzAuditEnabledKey.self] }
        set { self[HzAuditEnabledKey.self] = newValue }
    }
}

extension View {
    /// Records this view's frame (and corner radius) under `name` for a padding audit. A no-op unless an ancestor
    /// collects with `hzAuditCollect`.
    public func hzAuditTag(_ name: String, radius: CGFloat = 0) -> some View {
        modifier(HzAuditTag(name: name, radius: radius))
    }

    /// Collects every `hzAuditTag` frame below, in this view's coordinate space, and hands them to `report` on each
    /// layout pass (test hosts render once).
    public func hzAuditCollect(_ report: @escaping ([String: HzAuditShape]) -> Void) -> some View {
        environment(\.hzAuditEnabled, true)
            .backgroundPreferenceValue(HzAuditKey.self) { tags in
                GeometryReader { proxy in
                    let shapes = tags.mapValues { HzAuditShape(proxy[$0.anchor], radius: $0.radius) }
                    let _ = report(shapes)
                    Color.clear
                }
            }
    }
}

private struct HzAuditTag: ViewModifier {
    let name: String
    let radius: CGFloat
    @Environment(\.hzAuditEnabled) private var enabled

    func body(content: Content) -> some View {
        if enabled {
            // Transform, not set: the container's tag must keep its items' tags from below.
            content.transformAnchorPreference(key: HzAuditKey.self, value: .bounds) { tags, anchor in
                tags[name] = (anchor, radius)
            }
        } else {
            content
        }
    }
}

/// What a container promises about its padding.
public struct HzPaddingRule: Equatable, Sendable {
    /// All four insets equal (trays, wells, segmented tracks, toolbars).
    public var uniform: Bool
    /// Top inset = bottom inset.
    public var centredY: Bool
    /// Leading inset = trailing inset.
    public var centredX: Bool
    /// The inset is at least the typical gap between items.
    public var boundaryOverGap: Bool
    /// Items in a corner region follow the container's corner (inner radius = outer − inset).
    public var concentric: Bool

    public init(uniform: Bool, centredY: Bool, centredX: Bool, boundaryOverGap: Bool, concentric: Bool) {
        self.uniform = uniform
        self.centredY = centredY
        self.centredX = centredX
        self.boundaryOverGap = boundaryOverGap
        self.concentric = concentric
    }

    /// Trays, toolbars, wells and segmented tracks: every rule.
    public static let uniform = HzPaddingRule(uniform: true, centredY: true, centredX: true, boundaryOverGap: true,
                                              concentric: true)
    /// Buttons, chips, tags: content centred both ways.
    public static let control = HzPaddingRule(uniform: false, centredY: true, centredX: true, boundaryOverGap: true,
                                              concentric: false)
    /// List rows and bars of leading content: centred vertically, start-aligned.
    public static let row = HzPaddingRule(uniform: false, centredY: true, centredX: false, boundaryOverGap: false,
                                          concentric: false)
}

public struct HzInsets: Equatable, Sendable {
    public var top, right, bottom, left: CGFloat
}

public enum HzPaddingViolation: Equatable, CustomStringConvertible, Sendable {
    /// Insets that should match differ.
    case unbalanced(what: String, a: CGFloat, b: CGFloat)
    /// Insets differ between the axes of a uniform container.
    case notUniform(HzInsets)
    /// The container's edge is closer to its items than they typically are to each other.
    case tighterThanGap(inset: CGFloat, gap: CGFloat)
    /// An item in a corner region does not follow the corner.
    case notConcentric(item: Int, outer: CGFloat, inset: CGFloat, expected: CGFloat, actual: CGFloat)
    /// An item pokes out of the container.
    case overflow(HzInsets)

    public var description: String {
        func f(_ v: CGFloat) -> String { String(format: "%.1f", Double(v)) }
        switch self {
        case let .unbalanced(what, a, b): return "\(what) differ: \(f(a))pt vs \(f(b))pt"
        case let .notUniform(i):
            return "insets are not uniform: top \(f(i.top)), right \(f(i.right)), bottom \(f(i.bottom)), "
                + "left \(f(i.left)) (pad every side the same)"
        case let .tighterThanGap(inset, gap):
            return "edge inset \(f(inset))pt is tighter than the \(f(gap))pt typical gap between items"
        case let .notConcentric(item, outer, inset, expected, actual):
            return "item \(item): radius \(f(actual))pt, expected \(f(expected))pt (outer \(f(outer)) − inset \(f(inset)))"
        case let .overflow(i):
            return "items overflow the container: top \(f(i.top)), right \(f(i.right)), bottom \(f(i.bottom)), "
                + "left \(f(i.left))"
        }
    }
}

public enum HzPaddingAudit {
    /// Rendered-pixel tolerance: layout snaps to device pixels at 2x, so half a point is the finest real difference.
    public static let tolerance: CGFloat = 0.5

    /// The insets of `items` inside `outer`.
    public static func insets(_ outer: CGRect, _ items: [CGRect]) -> HzInsets? {
        guard let first = items.first else { return nil }
        let union = items.dropFirst().reduce(first) { $0.union($1) }
        return HzInsets(top: union.minY - outer.minY, right: outer.maxX - union.maxX, bottom: outer.maxY - union.maxY,
                        left: union.minX - outer.minX)
    }

    /// The typical (median) space between neighbouring items along the row (or column) they form.
    static func typicalGap(_ items: [CGRect]) -> CGFloat {
        let row = zip(items, items.dropFirst()).allSatisfy { abs($0.midY - $1.midY) <= tolerance }
        var gaps: [CGFloat]
        if row {
            let sorted = items.sorted { $0.minX < $1.minX }
            gaps = zip(sorted, sorted.dropFirst()).map { $1.minX - $0.maxX }
        } else {
            let sorted = items.sorted { $0.minY < $1.minY }
            gaps = zip(sorted, sorted.dropFirst()).map { $1.minY - $0.maxY }
        }
        gaps.sort()
        return gaps.isEmpty ? 0 : gaps[gaps.count / 2]
    }

    /// Every violation of `rule` by `items` inside `outer`.
    public static func audit(outer: HzAuditShape, items: [HzAuditShape], rule: HzPaddingRule) -> [HzPaddingViolation] {
        let frames = items.map(\.frame)
        guard let i = insets(outer.frame, frames) else { return [] }
        if [i.top, i.right, i.bottom, i.left].contains(where: { $0 < -tolerance }) { return [.overflow(i)] }
        var out: [HzPaddingViolation] = []
        let differ = { (a: CGFloat, b: CGFloat) in abs(a - b) > tolerance }
        if rule.uniform && (differ(i.top, i.bottom) || differ(i.left, i.right) || differ(i.top, i.left)) {
            out.append(.notUniform(i))
        } else {
            if rule.centredY && differ(i.top, i.bottom) {
                out.append(.unbalanced(what: "top and bottom insets", a: i.top, b: i.bottom))
            }
            if rule.centredX && differ(i.left, i.right) {
                out.append(.unbalanced(what: "leading and trailing insets", a: i.left, b: i.right))
            }
        }
        if rule.boundaryOverGap {
            let gap = typicalGap(frames)
            let inset = min(i.top, i.right, i.bottom, i.left)
            if gap - inset > tolerance { out.append(.tighterThanGap(inset: inset, gap: gap)) }
        }
        if rule.concentric {
            let outerR = outer.paintedRadius
            for (ix, item) in items.enumerated() {
                // Only items that reach into a corner region: within the radius of two adjacent edges.
                let horizontal = min(item.frame.minX - outer.frame.minX, outer.frame.maxX - item.frame.maxX)
                let vertical = min(item.frame.minY - outer.frame.minY, outer.frame.maxY - item.frame.maxY)
                if horizontal >= outerR || vertical >= outerR { continue }
                let inset = max(horizontal, vertical)
                let expected = min(max(outerR - inset, 0), min(item.frame.width, item.frame.height) / 2)
                let actual = item.paintedRadius
                if abs(expected - actual) > tolerance {
                    out.append(.notConcentric(item: ix, outer: outerR, inset: inset, expected: expected, actual: actual))
                }
            }
        }
        return out
    }
}
#endif
