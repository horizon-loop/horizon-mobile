#if os(macOS)
import Observation
import SwiftUI

/// The focusable controls inside one region (a dialog, a popover, a trigger), in reading order, so the region can
/// move keyboard focus itself: into its first control when it opens (fields first, as the web dialog does), around
/// its controls on Tab / Shift-Tab without leaving (a focus trap), and back to a trigger when an overlay closes.
///
/// Controls join the scope in their environment through `hzFocusScopeItem(_:)` (`HzPressable`, `HzTextField` and
/// the select trigger do); a region installs one with `hzFocusScope(_:trapsTab:)`.
@MainActor @Observable
public final class HzFocusScope {
    /// The control asked to take focus (consumed by it).
    var request: AnyHashable?
    @ObservationIgnored private var items: [AnyHashable: (origin: CGPoint, isField: Bool)] = [:]
    @ObservationIgnored var current: AnyHashable? {
        didSet { if let current { last = current } }
    }
    /// The control that held focus most recently (kept after focus leaves the scope).
    @ObservationIgnored private var last: AnyHashable?

    public init() {}

    /// The registered controls in Tab order (tests).
    var tabOrder: [AnyHashable] { ordered }

    private var ordered: [AnyHashable] {
        items.sorted { a, b in
            abs(a.value.origin.y - b.value.origin.y) > 1 ? a.value.origin.y < b.value.origin.y
                : a.value.origin.x < b.value.origin.x
        }.map(\.key)
    }

    func register(_ id: AnyHashable, origin: CGPoint, isField: Bool) { items[id] = (origin, isField) }

    func unregister(_ id: AnyHashable) {
        items[id] = nil
        if current == id { current = nil }
    }

    /// Focuses the first field, else the first control.
    public func focusFirst() {
        let order = ordered
        request = order.first { items[$0]?.isField == true } ?? order.first
    }

    /// Moves focus to the next (or previous) control, wrapping. Returns false when the scope has none.
    @discardableResult
    public func move(forward: Bool) -> Bool {
        let order = ordered
        guard !order.isEmpty else { return false }
        guard let current, let index = order.firstIndex(of: current) else {
            request = forward ? order.first : order.last
            return true
        }
        request = order[(index + (forward ? 1 : -1) + order.count) % order.count]
        return true
    }

    /// Focuses the control that held focus last (an opener, once its dialog closes).
    public func restoreLast() {
        if let last, items[last] != nil { request = last }
    }
}

private struct HzFocusScopeKey: EnvironmentKey {
    static let defaultValue: HzFocusScope? = nil
}

extension EnvironmentValues {
    /// The focus scope the controls below belong to.
    public var hzFocusScope: HzFocusScope? {
        get { self[HzFocusScopeKey.self] }
        set { self[HzFocusScopeKey.self] = newValue }
    }
}

extension View {
    /// Makes this region a focus scope: its controls register in `scope`; with `trapsTab`, Tab and Shift-Tab cycle
    /// through them and never leave the region.
    public func hzFocusScope(_ scope: HzFocusScope, trapsTab: Bool = false) -> some View {
        environment(\.hzFocusScope, scope)
            .onKeyPress(keys: [.tab]) { press in
                guard trapsTab else { return .ignored }
                return scope.move(forward: !press.modifiers.contains(.shift)) ? .handled : .ignored
            }
    }

    /// Joins the surrounding focus scope with the control whose keyboard focus is `focus` (`isField`: a text
    /// input, preferred for initial focus). No-op outside a scope or while `isEnabled` is false.
    public func hzFocusScopeItem(_ focus: FocusState<Bool>.Binding, isField: Bool = false,
                                 isEnabled: Bool = true) -> some View {
        modifier(HzFocusScopeItem(isFocused: focus.wrappedValue, focus: { focus.wrappedValue = true },
                                  isField: isField, isEnabled: isEnabled))
    }

    /// Joins the surrounding focus scope with one part of a control whose parts share an optional focus state (a
    /// slider's thumbs): focused when `focus` equals `value`.
    public func hzFocusScopeItem<Value: Hashable>(_ focus: FocusState<Value?>.Binding, equals value: Value,
                                                  isEnabled: Bool = true) -> some View {
        modifier(HzFocusScopeItem(isFocused: focus.wrappedValue == value, focus: { focus.wrappedValue = value },
                                  isField: false, isEnabled: isEnabled))
    }
}

private struct HzFocusScopeItem: ViewModifier {
    let isFocused: Bool
    let focus: () -> Void
    let isField: Bool
    let isEnabled: Bool
    @Environment(\.hzFocusScope) private var scope
    @State private var id = UUID()

    func body(content: Content) -> some View {
        if let scope {
            content
                .background(GeometryReader { proxy in
                    let origin = proxy.frame(in: .global).origin
                    Color.clear
                        .onAppear { sync(scope, origin) }
                        .onChange(of: origin) { _, new in sync(scope, new) }
                        .onChange(of: isEnabled) { _, _ in sync(scope, origin) }
                        .onDisappear { scope.unregister(id) }
                })
                .onChange(of: scope.request) { _, request in
                    guard request == AnyHashable(id) else { return }
                    scope.request = nil
                    DispatchQueue.main.async { focus() }
                }
                .onChange(of: isFocused) { _, focused in
                    if focused { scope.current = id } else if scope.current == AnyHashable(id) { scope.current = nil }
                }
        } else {
            content
        }
    }

    private func sync(_ scope: HzFocusScope, _ origin: CGPoint) {
        if isEnabled { scope.register(id, origin: origin, isField: isField) } else { scope.unregister(id) }
    }
}
#endif
