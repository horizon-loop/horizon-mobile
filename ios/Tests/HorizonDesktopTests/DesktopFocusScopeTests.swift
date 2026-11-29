import AppKit
@testable import HorizonDesktop
import SwiftUI
import XCTest

/// Every focusable wave-1 control joins the focus scope around it, so a dialog's Tab trap cycles through all of
/// them and back to the first.
@MainActor
final class DesktopFocusScopeTests: XCTestCase {
    private var windows: [NSWindow] = []

    override func tearDown() {
        windows.forEach { $0.close() }
        windows = []
    }

    /// Hosts `content` inside `scope` in a live window (focus registration runs on appear) and lets it settle.
    private func host(_ content: some View, in scope: HzFocusScope) {
        let view = NSHostingView(rootView: content.hzFocusScope(scope, trapsTab: true).hzOverlayHost()
            .frame(width: 900, height: 1400).hzDesktopTheme(.light))
        let window = NSWindow(contentRect: NSRect(x: 0, y: 0, width: 900, height: 1400), styleMask: [.titled],
                              backing: .buffered, defer: false)
        window.isReleasedWhenClosed = false // the test keeps it; AppKit must not release it a second time
        window.contentView = view
        window.orderBack(nil)
        windows.append(window)
        RunLoop.main.run(until: Date().addingTimeInterval(0.4))
    }

    private static let menu: [HzMenuItem] = [.item("a", "Rename"), .item("b", "Delete")]
    private static let tree = [HzTreeNode("src", label: "src", kind: .folder,
                                          children: [HzTreeNode("a", label: "App.kt")])]
    private static let options = [HzSegmentedOption("a", label: "Code"), HzSegmentedOption("b", label: "Split")]

    /// Each control alone: how many Tab stops it adds (one, a split button two).
    private func controls() -> [(String, AnyView, Int)] {
        [
            ("button", AnyView(HzButton("Save")), 1),
            ("icon button", AnyView(HzIconButton(.settings, label: "Settings")), 1),
            ("toggle button", AnyView(HzToggleButton("Wrap", isOn: .constant(false))), 1),
            ("split button", AnyView(HzSplitButton("Run", menu: Self.menu)), 2),
            ("segmented control", AnyView(HzSegmentedControl(Self.options, selection: .constant("a"))), 1),
            ("toolbar key + search", AnyView(HzToolbar { HzKey(.play, label: "Run"); HzToolbarSearch() }), 1),
            ("text field", AnyView(HzTextField("Name", text: .constant(""))), 1),
            ("select", AnyView(HzSelect([HzSelectOption("a", label: "Open")], selection: .constant("a"))), 1),
            ("checkbox", AnyView(HzCheckbox("Assigned to me", isOn: .constant(true))), 1),
            ("switch", AnyView(HzSwitch("Auto-save", isOn: .constant(true))), 1),
            ("slider", AnyView(HzSlider(value: .constant(0.7)).frame(width: 240)), 1),
            ("tabs", AnyView(HzTabs(items: [HzTabItem("a", "Changes"), HzTabItem("b", "Files")],
                                    selection: .constant("a")) {
                HzTabPanel("a", text: "One")
                HzTabPanel("b", text: "Two")
            }), 1),
            ("dropdown menu", AnyView(HzDropdownMenu(items: Self.menu)), 1),
            ("tree", AnyView(HzTree(nodes: Self.tree)), 1),
        ]
    }

    func testEveryControlJoinsTheScope() {
        for (name, view, stops) in controls() {
            let scope = HzFocusScope()
            host(view, in: scope)
            XCTAssertEqual(scope.tabOrder.count, stops, name)
        }
        // The sidebar: its collapse button, then its rows as one stop (arrows move between them).
        let scope = HzFocusScope()
        host(HzSidebar(header: { _ in EmptyView() }, footer: { _ in EmptyView() }), in: scope)
        XCTAssertEqual(scope.tabOrder.count, 2, "sidebar")
    }

    func testDialogTabCyclesThroughEveryControlAndBack() {
        let all = controls()
        let scope = HzFocusScope()
        host(VStack(alignment: .leading, spacing: 8) {
            ForEach(Array(all.enumerated()), id: \.offset) { _, control in control.1 }
        }, in: scope)
        let order = scope.tabOrder
        XCTAssertEqual(order.count, all.map(\.2).reduce(0, +))
        // Tab from each stop lands on the next and wraps from the last to the first; Shift-Tab goes back.
        var visited: [AnyHashable] = []
        scope.current = nil
        for _ in 0..<order.count {
            XCTAssertTrue(scope.move(forward: true))
            let next = try! XCTUnwrap(scope.request)
            visited.append(next)
            scope.request = nil
            scope.current = next
        }
        XCTAssertEqual(visited, order)
        scope.move(forward: true)
        XCTAssertEqual(scope.request, order.first, "Tab from the last control wraps to the first")
        scope.request = nil
        scope.current = order.first
        scope.move(forward: false)
        XCTAssertEqual(scope.request, order.last, "Shift-Tab from the first control wraps to the last")
    }
}
