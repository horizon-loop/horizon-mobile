#if os(macOS)
import SwiftUI
#if canImport(AppKit)
import AppKit
#endif

/// The web's `ControlSize`: `sm`, `md`, `lg`.
public enum HzControlSize: String, Sendable, CaseIterable {
    case sm, md, lg
}

/// A static look for mocks and docs (the web's `state` prop): what hover, press or keyboard focus would show.
public enum HzControlState: String, Sendable, CaseIterable {
    case hover, pressed, focused
}

/// What a control shows right now: pointer over it, pressed (pointer or key down), keyboard focus (focus-visible: a
/// click does not set it), enabled.
public struct HzInteraction: Sendable, Equatable {
    public var isHovered: Bool
    public var isPressed: Bool
    public var isFocused: Bool
    public var isEnabled: Bool

    public init(isHovered: Bool = false, isPressed: Bool = false, isFocused: Bool = false, isEnabled: Bool = true) {
        self.isHovered = isHovered
        self.isPressed = isPressed
        self.isFocused = isFocused
        self.isEnabled = isEnabled
    }

    /// The look a static `state` asks for, on top of the live one.
    public func forcing(_ state: HzControlState?) -> HzInteraction {
        var out = self
        guard isEnabled, let state else { return out }
        switch state {
        case .hover: out.isHovered = true
        case .pressed: out.isPressed = true
        case .focused: out.isFocused = true
        }
        return out
    }
}

/// The pointer the web shows over a control (Tailwind's preflight: buttons keep the arrow).
public enum HzCursor: Sendable {
    case arrow, pointer, text, notAllowed, progress
    /// A split pane divider: `col-resize` (side by side) and `row-resize` (stacked).
    case resizeLeftRight, resizeUpDown

    #if canImport(AppKit)
    var nsCursor: NSCursor {
        switch self {
        case .arrow, .progress: return .arrow
        case .pointer: return .pointingHand
        case .text: return .iBeam
        case .notAllowed: return .operationNotAllowed
        case .resizeLeftRight: return .resizeLeftRight
        case .resizeUpDown: return .resizeUpDown
        }
    }
    #endif
}

extension View {
    /// Shows `cursor` while the pointer is over this view.
    public func hzCursor(_ cursor: HzCursor) -> some View {
        #if canImport(AppKit)
        onContinuousHover { phase in
            switch phase {
            case .active: cursor.nsCursor.set()
            case .ended: NSCursor.arrow.set()
            }
        }
        #else
        self
        #endif
    }
}

/// A button-like control: tracks hover, press (pointer down anywhere until release, as CSS `:active`) and keyboard
/// focus, runs `action` on a click released inside, Return, or Space (on key up, as browsers do), and hands the
/// current `HzInteraction` to `label`. It takes keyboard focus the way macOS buttons do (Tab, with keyboard
/// navigation on); a click never shows the focus ring. Disabled through `.disabled(_:)` or `isEnabled`.
public struct HzPressable<Label: View>: View {
    let isEnabledProp: Bool
    let state: HzControlState?
    let focusable: Bool
    let cursor: HzCursor
    let rovingID: AnyHashable?
    let action: () -> Void
    let label: (HzInteraction) -> Label

    @Environment(\.isEnabled) private var environmentEnabled
    @Environment(\.hzRovingFocus) private var roving
    @State private var hovered = false
    @State private var pointerDown = false
    @State private var keyDown = false
    @State private var size: CGSize = .zero
    @FocusState private var focused: Bool

    /// `rovingID` joins the `hzRovingFocus` group above (toolbar keys, segments, tabs): one Tab stop for the group,
    /// arrows, Home and End move between its items.
    public init(isEnabled: Bool = true, state: HzControlState? = nil, focusable: Bool = true,
                cursor: HzCursor = .arrow, rovingID: AnyHashable? = nil, action: @escaping () -> Void,
                @ViewBuilder label: @escaping (HzInteraction) -> Label) {
        self.isEnabledProp = isEnabled
        self.state = state
        self.focusable = focusable
        self.cursor = cursor
        self.rovingID = rovingID
        self.action = action
        self.label = label
    }

    private var enabled: Bool { isEnabledProp && environmentEnabled }

    /// The roving group this item belongs to, if any (disabled items leave it).
    private var group: (HzRovingFocus, AnyHashable)? {
        guard enabled, let roving, let rovingID else { return nil }
        return (roving, rovingID)
    }

    private var isTabStop: Bool {
        guard let (roving, id) = group else { return true }
        return roving.tabStop == id
    }

    public var body: some View {
        let interaction = HzInteraction(isHovered: enabled && hovered, isPressed: enabled && (pointerDown || keyDown),
                                        isFocused: enabled && focused, isEnabled: enabled).forcing(state)
        label(interaction)
            .contentShape(Rectangle())
            .background(GeometryReader { proxy in
                let frame = proxy.frame(in: .global)
                Color.clear
                    .onAppear {
                        size = proxy.size
                        register(frame)
                    }
                    .onChange(of: frame) { _, new in
                        size = new.size
                        register(new)
                    }
                    .onChange(of: enabled) { _, _ in register(frame) }
                    .onDisappear { if let roving, let rovingID { roving.unregister(rovingID) } }
            })
            .onHover { hovered = $0 }
            .hzCursor(enabled ? cursor : .notAllowed)
            .gesture(DragGesture(minimumDistance: 0)
                .onChanged { _ in if enabled { pointerDown = true } }
                .onEnded { value in
                    pointerDown = false
                    if enabled && CGRect(origin: .zero, size: size).contains(value.location) { action() }
                },
                including: enabled ? .all : .subviews)
            .focusable(enabled && focusable && isTabStop, interactions: .activate)
            .focused($focused)
            .hzFocusScopeItem($focused, isEnabled: enabled && focusable && isTabStop)
            .focusEffectDisabled()
            .onKeyPress(keys: [.space, .return], phases: [.down, .up]) { press in
                guard enabled else { return .ignored }
                if press.key == .return {
                    if press.phase == .down { action() }
                    return .handled
                }
                if press.phase == .down {
                    keyDown = true
                } else if keyDown {
                    keyDown = false
                    action()
                }
                return .handled
            }
            .onKeyPress(keys: [.leftArrow, .rightArrow, .upArrow, .downArrow, .home, .end]) { press in
                guard let (roving, id) = group else { return .ignored }
                if press.key == .home {
                    roving.move(from: id, by: .min)
                } else if press.key == .end {
                    roving.move(from: id, by: .max)
                } else if let step = roving.step(for: press.key) {
                    roving.move(from: id, by: step)
                } else {
                    return .ignored
                }
                return .handled
            }
            .onChange(of: roving?.request) { _, request in
                guard let (roving, id) = group, request == id else { return }
                roving.request = nil
                // The item became the tab stop (focusable) in this same update; focus it once that has applied.
                DispatchQueue.main.async { focused = true }
            }
            .onChange(of: focused) { _, isFocused in
                if !isFocused { keyDown = false }
                if isFocused, let (roving, id) = group { roving.adopt(id) }
            }
            .accessibilityElement(children: .combine)
            .accessibilityAddTraits(.isButton)
            .accessibilityAction { if enabled { action() } }
    }

    private func register(_ frame: CGRect) {
        guard let roving, let rovingID else { return }
        if enabled {
            roving.register(rovingID, position: roving.axis == .horizontal ? frame.minX : frame.minY)
        } else {
            roving.unregister(rovingID)
        }
    }
}

/// Hover, press and keyboard focus for a control that manages its own activation (fields, sliders): `label` gets
/// the interaction; nothing runs on click.
public struct HzHoverable<Label: View>: View {
    let state: HzControlState?
    let cursor: HzCursor
    let label: (HzInteraction) -> Label
    @Environment(\.isEnabled) private var enabled
    @State private var hovered = false

    public init(state: HzControlState? = nil, cursor: HzCursor = .arrow,
                @ViewBuilder label: @escaping (HzInteraction) -> Label) {
        self.state = state
        self.cursor = cursor
        self.label = label
    }

    public var body: some View {
        label(HzInteraction(isHovered: enabled && hovered, isEnabled: enabled).forcing(state))
            .onHover { hovered = $0 }
            .hzCursor(enabled ? cursor : .notAllowed)
    }
}

extension View {
    /// The web's one disabled look (ruling R41): 45 % opacity, nothing else.
    public func hzDisabledLook(_ disabled: Bool) -> some View {
        opacity(disabled ? 0.45 : 1)
    }
}

private struct HzStaticRenderingKey: EnvironmentKey {
    static let defaultValue = false
}

extension EnvironmentValues {
    /// Rendering a still (screenshots, `ImageRenderer`): looping animations rest, as the web's reduced-motion
    /// references do. Components treat it like Reduce Motion.
    public var hzStaticRendering: Bool {
        get { self[HzStaticRenderingKey.self] }
        set { self[HzStaticRenderingKey.self] = newValue }
    }
}

extension View {
    /// Marks this subtree as a still render (see `hzStaticRendering`).
    public func hzStaticRendering(_ isStatic: Bool = true) -> some View {
        environment(\.hzStaticRendering, isStatic)
    }
}
#endif
