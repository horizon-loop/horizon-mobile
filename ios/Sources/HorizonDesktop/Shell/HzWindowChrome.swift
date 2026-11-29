#if os(macOS)
import SwiftUI
#if canImport(AppKit)
import AppKit
#endif

/// The window chrome a title bar draws for (web `TitleBar` `platform`): `mac` leaves the traffic lights to the left,
/// `windows` and `linux` draw minimise, maximise and close at the right.
public enum HzWindowPlatform: String, Sendable, CaseIterable { case mac, windows, linux }

/// The mac traffic lights in an `HzTitleBar`: `drawn` paints the web's three 12pt dots (mocks, screenshots, a window
/// without native buttons); `native` leaves their room clear for the real buttons that `hzWindowChrome()` moves
/// there.
public enum HzTrafficLights: String, Sendable, CaseIterable { case drawn, native }

/// What a double click on a title bar does, from the user's Dock setting ("Double-click a window's title bar to").
public enum HzTitleBarDoubleClick: String, Sendable, CaseIterable {
    case zoom, minimize, none

    /// The action for the `AppleActionOnDoubleClick` value (`Maximize`, `Fill`, `Minimize`, `None`); the older
    /// `AppleMiniaturizeOnDoubleClick` flag when that is missing; zoom by default.
    public static func from(action: String?, miniaturize: Bool = false) -> HzTitleBarDoubleClick {
        switch action {
        case "Minimize": return .minimize
        case "None": return .none
        case "Maximize", "Fill": return .zoom
        default: return miniaturize ? .minimize : .zoom
        }
    }

    /// The user's current setting.
    public static var current: HzTitleBarDoubleClick {
        let defaults = UserDefaults.standard
        return from(action: defaults.string(forKey: "AppleActionOnDoubleClick"),
                    miniaturize: defaults.bool(forKey: "AppleMiniaturizeOnDoubleClick"))
    }
}

/// Where the traffic lights go in a title bar row: centred on the web's dots (12 across, 8 apart, the first `leading`
/// from the window edge), vertically centred in `height`.
public struct HzTrafficLightLayout: Sendable, Equatable {
    public let height: CGFloat
    public let leading: CGFloat

    /// The web's dots: 12 across, 20 from centre to centre.
    public static let dot: CGFloat = 12
    public static let pitch: CGFloat = 20
    /// The room the lights take in the row (three dots, two 8 gaps).
    public static let width: CGFloat = 3 * dot + 2 * (pitch - dot)

    public init(height: CGFloat = 44, leading: CGFloat = 12) {
        self.height = height
        self.leading = leading
    }

    /// The origin of button `index` (0 close, 1 minimise, 2 zoom) of `size`, in a title bar view `height` tall whose
    /// origin is its bottom-left corner (AppKit), on whole points.
    public func origin(index: Int, size: CGSize) -> CGPoint {
        let centre = leading + Self.dot / 2 + Self.pitch * CGFloat(index)
        return CGPoint(x: (centre - size.width / 2).rounded(), y: ((height - size.height) / 2).rounded())
    }
}

extension View {
    /// Draws this view under a transparent title bar (full-size content) and moves the window's traffic lights into a
    /// title bar row `titleBarHeight` tall, the first light `lightsLeading` from the edge, where an `HzTitleBar` with
    /// `lights: .native` leaves them room. The window keeps its native buttons, resizing and full screen; the
    /// layout is re-applied whenever AppKit moves the buttons back (resizes, key changes, leaving full screen).
    public func hzWindowChrome(titleBarHeight: CGFloat = 44, lightsLeading: CGFloat = 12) -> some View {
        #if canImport(AppKit)
        background(HzWindowChromeInstaller(layout: HzTrafficLightLayout(height: titleBarHeight,
                                                                          leading: lightsLeading)))
            .ignoresSafeArea(.container, edges: .top)
        #else
        self
        #endif
    }
}

#if canImport(AppKit)

/// Installs the chrome on the window that hosts it.
private struct HzWindowChromeInstaller: NSViewRepresentable {
    let layout: HzTrafficLightLayout

    func makeNSView(context: Context) -> HzWindowProbe {
        let view = HzWindowProbe()
        view.onWindow = { window in context.coordinator.attach(window, layout: layout) }
        return view
    }

    func updateNSView(_ nsView: HzWindowProbe, context: Context) {
        context.coordinator.layout = layout
        context.coordinator.apply()
    }

    static func dismantleNSView(_ nsView: HzWindowProbe, coordinator: HzWindowChromeController) {
        coordinator.detach()
    }

    func makeCoordinator() -> HzWindowChromeController { HzWindowChromeController(layout: layout) }
}

/// An empty view that reports the window it lands in.
final class HzWindowProbe: NSView {
    var onWindow: ((NSWindow) -> Void)?

    override func viewDidMoveToWindow() {
        super.viewDidMoveToWindow()
        if let window { onWindow?(window) }
    }

    override func hitTest(_ point: NSPoint) -> NSView? { nil }
}

/// Keeps one window's chrome: full-size content under a transparent, untitled title bar, the traffic lights where
/// `layout` puts them.
@MainActor
final class HzWindowChromeController: NSObject {
    var layout: HzTrafficLightLayout
    private weak var window: NSWindow?
    private var observers: [NSObjectProtocol] = []
    private var applying = false

    init(layout: HzTrafficLightLayout) {
        self.layout = layout
    }

    func attach(_ window: NSWindow, layout: HzTrafficLightLayout) {
        self.layout = layout
        guard window !== self.window else { return apply() }
        detach()
        self.window = window
        window.styleMask.insert(.fullSizeContentView)
        window.titlebarAppearsTransparent = true
        window.titleVisibility = .hidden
        let center = NotificationCenter.default
        let names: [Notification.Name] = [
            NSWindow.didResizeNotification, NSWindow.didEndLiveResizeNotification,
            NSWindow.didExitFullScreenNotification, NSWindow.didBecomeKeyNotification,
            NSWindow.didResignKeyNotification, NSWindow.didChangeBackingPropertiesNotification,
        ]
        for name in names {
            observers.append(center.addObserver(forName: name, object: window, queue: .main) { [weak self] _ in
                MainActor.assumeIsolated { self?.apply() }
            })
        }
        // AppKit lays the buttons out again on its own schedule (title changes, appearance changes): put them back.
        if let close = window.standardWindowButton(.closeButton) {
            close.postsFrameChangedNotifications = true
            observers.append(center.addObserver(forName: NSView.frameDidChangeNotification, object: close,
                                                queue: .main) { [weak self] _ in
                MainActor.assumeIsolated { self?.apply() }
            })
        }
        apply()
        DispatchQueue.main.async { [weak self] in self?.apply() }
    }

    func detach() {
        observers.forEach(NotificationCenter.default.removeObserver)
        observers = []
        window = nil
    }

    /// Grows the title bar container to the row's height and centres the lights in it (not in full screen, where
    /// AppKit shows them in the menu bar overlay).
    func apply() {
        guard !applying, let window, !window.styleMask.contains(.fullScreen),
              let close = window.standardWindowButton(.closeButton),
              let container = close.superview?.superview else { return }
        applying = true
        defer { applying = false }
        var frame = container.frame
        if frame.height != layout.height || frame.minY != window.frame.height - layout.height {
            frame.size.height = layout.height
            frame.origin.y = window.frame.height - layout.height
            container.frame = frame
        }
        let kinds: [NSWindow.ButtonType] = [.closeButton, .miniaturizeButton, .zoomButton]
        for (index, kind) in kinds.enumerated() {
            guard let button = window.standardWindowButton(kind) else { continue }
            let origin = layout.origin(index: index, size: button.frame.size)
            if button.frame.origin != origin { button.setFrameOrigin(origin) }
        }
    }
}

/// The clear area behind a title bar's controls: dragging it moves the window, a double click zooms or minimises it
/// (the user's setting). Controls drawn above it keep their clicks.
struct HzWindowDragArea: NSViewRepresentable {
    func makeNSView(context: Context) -> HzWindowDragView { HzWindowDragView() }
    func updateNSView(_ nsView: HzWindowDragView, context: Context) {}
}

final class HzWindowDragView: NSView {
    override var mouseDownCanMoveWindow: Bool { true }

    override func mouseDown(with event: NSEvent) {
        guard let window else { return }
        if event.clickCount == 2 {
            HzWindowActions.titleBarDoubleClick(window)
        } else {
            window.performDrag(with: event)
        }
    }
}

/// The drawn window buttons' actions (Windows and Linux title bars) on the window that hosts them.
@MainActor
enum HzWindowActions {
    static func titleBarDoubleClick(_ window: NSWindow, action: HzTitleBarDoubleClick = .current) {
        switch action {
        case .zoom: window.zoom(nil)
        case .minimize: window.miniaturize(nil)
        case .none: break
        }
    }
}

/// Hands its window to `onWindow` (once it is in one); `HzTitleBar`'s drawn window buttons act on it.
struct HzWindowReader: NSViewRepresentable {
    let onWindow: (NSWindow) -> Void

    func makeNSView(context: Context) -> HzWindowProbe {
        let view = HzWindowProbe()
        view.onWindow = onWindow
        return view
    }

    func updateNSView(_ nsView: HzWindowProbe, context: Context) {
        nsView.onWindow = onWindow
        if let window = nsView.window { onWindow(window) }
    }
}

#endif
#endif
