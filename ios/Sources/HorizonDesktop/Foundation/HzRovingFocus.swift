#if os(macOS)
import Observation
import SwiftUI

/// Roving keyboard focus for a group of controls (Radix `RovingFocusGroup`: toolbars, segmented controls, tab
/// strips): Tab enters and leaves the group at one stop (the last focused item, else the first), arrows move between
/// the items along `axis` (wrapping when `loops`), Home and End jump to the ends. Disabled items are skipped.
///
/// A container creates one, puts it in the environment with `hzRovingFocus(_:)`, and its items pass a `rovingID`
/// to `HzPressable`; items are ordered by their position on screen.
@MainActor @Observable
public final class HzRovingFocus {
    public let axis: Axis
    public let loops: Bool
    /// Every arrow moves (Radix radio groups): up and left go back, down and right go on, whatever the axis.
    public let allArrows: Bool
    /// Called with the item an arrow, Home or End moved focus to (a radio group selects it).
    @ObservationIgnored public var onMove: ((AnyHashable) -> Void)?

    /// The item Tab lands on.
    public internal(set) var tabStop: AnyHashable?
    /// The item asked to take focus (consumed by that item).
    var request: AnyHashable?
    @ObservationIgnored private var positions: [AnyHashable: CGFloat] = [:]

    public init(axis: Axis = .horizontal, loops: Bool = true, allArrows: Bool = false) {
        self.axis = axis
        self.loops = loops
        self.allArrows = allArrows
    }

    var ordered: [AnyHashable] { positions.sorted { $0.value < $1.value }.map(\.key) }

    func register(_ id: AnyHashable, position: CGFloat) {
        positions[id] = position
        if id == preferred {
            tabStop = id
        } else if tabStop == nil || positions[tabStop!] == nil {
            tabStop = ordered.first
        }
    }

    func unregister(_ id: AnyHashable) {
        positions[id] = nil
        if tabStop == id { tabStop = ordered.first }
    }

    /// Makes `id` the tab stop (it was focused, or selected).
    func adopt(_ id: AnyHashable) {
        if positions[id] != nil { tabStop = id }
    }

    /// The item Tab lands on whenever it is in the group (a radio group's checked radio; Radix), else the default.
    @ObservationIgnored private var preferred: AnyHashable?

    /// Makes `id` the preferred tab stop (nil: back to the last focused item, else the first).
    public func prefer(_ id: AnyHashable?) {
        preferred = id
        if let id { adopt(id) }
    }

    /// Moves focus `delta` items from `id` (`Int.min` / `Int.max`: the first / last item).
    func move(from id: AnyHashable, by delta: Int) {
        let items = ordered
        guard !items.isEmpty, let index = items.firstIndex(of: id) else { return }
        let target: Int
        switch delta {
        case .min: target = 0
        case .max: target = items.count - 1
        default:
            let raw = index + delta
            target = loops ? (raw % items.count + items.count) % items.count : min(max(raw, 0), items.count - 1)
        }
        tabStop = items[target]
        request = items[target]
        onMove?(items[target])
    }

    /// How far an arrow key moves focus (-1 back, 1 on), or nil when it does not move along this group.
    func step(for key: KeyEquivalent) -> Int? {
        if allArrows {
            if key == .upArrow || key == .leftArrow { return -1 }
            if key == .downArrow || key == .rightArrow { return 1 }
            return nil
        }
        if key == keys.previous { return -1 }
        if key == keys.next { return 1 }
        return nil
    }

    /// The arrow keys that move focus along the axis: (previous, next).
    var keys: (previous: KeyEquivalent, next: KeyEquivalent) {
        axis == .horizontal ? (.leftArrow, .rightArrow) : (.upArrow, .downArrow)
    }
}

private struct HzRovingFocusKey: EnvironmentKey {
    static let defaultValue: HzRovingFocus? = nil
}

extension EnvironmentValues {
    /// The roving focus group the controls below belong to.
    public var hzRovingFocus: HzRovingFocus? {
        get { self[HzRovingFocusKey.self] }
        set { self[HzRovingFocusKey.self] = newValue }
    }
}

extension View {
    /// Makes the `HzPressable` items below (those with a `rovingID`) one roving focus group.
    public func hzRovingFocus(_ group: HzRovingFocus) -> some View {
        environment(\.hzRovingFocus, group)
    }
}
#endif
