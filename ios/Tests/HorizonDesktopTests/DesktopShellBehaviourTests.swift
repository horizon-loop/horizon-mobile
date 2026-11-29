import AppKit
@testable import HorizonDesktop
import SwiftUI
import XCTest

/// Keyboard and pointer rules of the shell components (split pane, editor tabs, dock bar, app frame regions, window
/// chrome) and the text helpers they draw with.
@MainActor
final class DesktopShellBehaviourTests: XCTestCase {
    // MARK: Split pane

    func testSplitPaneKeysStepClampAndJump() {
        let first = HzSplitPaneMath(min: 80, max: 240, fixed: .first)
        XCTAssertEqual(first.keyed(.rightArrow, from: 130), 146)
        XCTAssertEqual(first.keyed(.downArrow, from: 130), 146)
        XCTAssertEqual(first.keyed(.leftArrow, from: 130), 114)
        XCTAssertEqual(first.keyed(.upArrow, from: 130), 114)
        XCTAssertEqual(first.keyed(.home, from: 130), 80)
        XCTAssertEqual(first.keyed(.end, from: 130), 240)
        XCTAssertEqual(first.keyed(.rightArrow, from: 236), 240, "steps stop at max")
        XCTAssertEqual(first.keyed(.leftArrow, from: 90), 80, "steps stop at min")
        XCTAssertNil(first.keyed(.space, from: 130))
        // The sized pane after the divider grows when the divider moves toward the start.
        let second = HzSplitPaneMath(min: 280, max: 640, fixed: .second)
        XCTAssertEqual(second.keyed(.leftArrow, from: 380), 396)
        XCTAssertEqual(second.keyed(.rightArrow, from: 380), 364)
    }

    func testSplitPaneDragFollowsThePointerWithinLimits() {
        let first = HzSplitPaneMath(min: 200, max: 480, fixed: .first)
        XCTAssertEqual(first.dragged(from: 280, by: 40), 320)
        XCTAssertEqual(first.dragged(from: 280, by: -500), 200)
        XCTAssertEqual(first.dragged(from: 280, by: 500), 480)
        let second = HzSplitPaneMath(min: 120, max: 480, fixed: .second)
        XCTAssertEqual(second.dragged(from: 220, by: -30), 250, "dragging a bottom panel's divider up grows it")
        XCTAssertEqual(second.clamp(10), 120)
    }

    // MARK: Editor tabs

    func testClosingATabHandsFocusToItsNeighbour() {
        let tabs = HzEditorTab.demo
        XCTAssertEqual(HzEditorTabsLogic.neighbour(closing: "invoice", in: tabs), "rates")
        XCTAssertEqual(HzEditorTabsLogic.neighbour(closing: "readme", in: tabs), "json", "the last tab falls back")
        XCTAssertNil(HzEditorTabsLogic.neighbour(closing: "only", in: [HzEditorTab("only", label: "a.kt")]))
    }

    func testCommandWClosesTheActiveTabUnlessPinned() {
        let tabs = HzEditorTab.demo
        XCTAssertEqual(HzEditorTabsLogic.closeTarget(active: "rates", in: tabs), "rates")
        XCTAssertNil(HzEditorTabsLogic.closeTarget(active: "readme", in: tabs), "pinned tabs stay")
        XCTAssertNil(HzEditorTabsLogic.closeTarget(active: nil, in: tabs))
    }

    func testCloseButtonShowsAtRestOnlyOnTheCleanSelectedTab() {
        let dirty = HzEditorTab.demo[0], clean = HzEditorTab.demo[1], pinned = HzEditorTab.demo[3]
        XCTAssertFalse(HzEditorTabsLogic.showsCloseAtRest(dirty, selected: true), "the dirty dot shows instead")
        XCTAssertTrue(HzEditorTabsLogic.showsCloseAtRest(clean, selected: true))
        XCTAssertFalse(HzEditorTabsLogic.showsCloseAtRest(clean, selected: false))
        XCTAssertFalse(HzEditorTabsLogic.showsCloseAtRest(pinned, selected: true))
        XCTAssertEqual(HzEditorTab("x", label: "rates.json").fileKind, .json, "the icon comes from the extension")
    }

    // MARK: Dock bar, tool windows

    func testDockBarClickOpensOrClosesItsToolWindow() {
        XCTAssertEqual(HzDockBarSelection.activating("files", active: nil), "files")
        XCTAssertEqual(HzDockBarSelection.activating("history", active: "files"), "history")
        XCTAssertNil(HzDockBarSelection.activating("files", active: "files"))
    }

    func testStripeItemsDriveThePanels() {
        var windows = HzToolWindows(leftOpen: true, rightOpen: false, bottomOpen: false)
        XCTAssertEqual(windows.pressedLeft(hasLeft: true, hasBottom: false), ["files"])
        windows.pressLeft("files", next: false)
        XCTAssertFalse(windows.leftOpen)
        windows.pressLeft("issues", next: true)
        XCTAssertTrue(windows.bottomOpen)
        XCTAssertEqual(windows.bottomTool, .issues)
        XCTAssertEqual(windows.pressedLeft(hasLeft: false, hasBottom: true), ["issues"])
        // Pressing the other bottom tool while the panel is open switches it and keeps the panel.
        windows.pressLeft("console", next: true)
        XCTAssertTrue(windows.bottomOpen)
        XCTAssertEqual(windows.bottomTool, .console)
        windows.pressLeft("console", next: false)
        XCTAssertFalse(windows.bottomOpen)
        windows.pressLeft("history", next: true)
        XCTAssertEqual(windows, HzToolWindows(leftOpen: false, rightOpen: false, bottomOpen: false,
                                              bottomTool: .console), "unmapped items change nothing")
        windows.pressRight("apollo", next: true)
        XCTAssertTrue(windows.rightOpen)
        XCTAssertEqual(windows.pressedRight(hasRight: true), ["apollo"])
    }

    func testF6CyclesThroughTheRegionsThatCanTakeFocus() {
        let all = Set(HzFrameRegion.allCases)
        XCTAssertEqual(HzFrameRegions.next(from: nil, forward: true, focusable: all), .titleBar)
        XCTAssertEqual(HzFrameRegions.next(from: nil, forward: false, focusable: all), .status)
        XCTAssertEqual(HzFrameRegions.next(from: .titleBar, forward: true, focusable: all), .leftStripe)
        XCTAssertEqual(HzFrameRegions.next(from: .status, forward: true, focusable: all), .titleBar)
        XCTAssertEqual(HzFrameRegions.next(from: .titleBar, forward: false, focusable: all), .status)
        // Closed panels (nothing to focus) are skipped.
        let open: Set<HzFrameRegion> = [.titleBar, .leftStripe, .editor, .rightStripe, .status]
        XCTAssertEqual(HzFrameRegions.next(from: .leftStripe, forward: true, focusable: open), .editor)
        XCTAssertEqual(HzFrameRegions.next(from: .editor, forward: true, focusable: open), .rightStripe)
        XCTAssertNil(HzFrameRegions.next(from: nil, forward: true, focusable: []))
    }

    // MARK: Window chrome

    func testTitleBarDoubleClickFollowsTheDockSetting() {
        XCTAssertEqual(HzTitleBarDoubleClick.from(action: "Maximize"), .zoom)
        XCTAssertEqual(HzTitleBarDoubleClick.from(action: "Fill"), .zoom)
        XCTAssertEqual(HzTitleBarDoubleClick.from(action: "Minimize"), .minimize)
        XCTAssertEqual(HzTitleBarDoubleClick.from(action: "None"), .none)
        XCTAssertEqual(HzTitleBarDoubleClick.from(action: nil), .zoom)
        XCTAssertEqual(HzTitleBarDoubleClick.from(action: nil, miniaturize: true), .minimize)
    }

    func testTrafficLightsSitOnTheWebDots() {
        let layout = HzTrafficLightLayout(height: 44, leading: 12)
        let button = CGSize(width: 14, height: 16)
        // Centres at 18, 38, 58 (the web's 12pt dots 8 apart from 12), centred in the 44pt row.
        XCTAssertEqual(layout.origin(index: 0, size: button), CGPoint(x: 11, y: 14))
        XCTAssertEqual(layout.origin(index: 1, size: button), CGPoint(x: 31, y: 14))
        XCTAssertEqual(layout.origin(index: 2, size: button), CGPoint(x: 51, y: 14))
        XCTAssertEqual(HzTrafficLightLayout.width, 52)
    }

    /// A real window under `hzWindowChrome()`: full-size content under a transparent title bar, the native lights
    /// centred in the 44pt title bar row where the drawn dots would be, and the title bar's own controls (here the
    /// Search key) still taking clicks under the title bar.
    func testWindowChromeKeepsNativeLightsAndClickableTitleBar() throws {
        let content = VStack(spacing: 0) {
            HzTitleBar(project: "kotlin-service", lights: .native)
            Color.clear
        }
        .hzWindowChrome()
        .hzDesktopTheme(.light)
        let window = NSWindow(contentRect: NSRect(x: 0, y: 0, width: 900, height: 500),
                              styleMask: [.titled, .closable, .miniaturizable, .resizable], backing: .buffered,
                              defer: false)
        window.isReleasedWhenClosed = false
        let host = NSHostingView(rootView: content)
        window.contentView = host
        window.orderBack(nil)
        defer { window.close() }
        RunLoop.main.run(until: Date().addingTimeInterval(0.4))

        XCTAssertTrue(window.styleMask.contains(.fullSizeContentView))
        XCTAssertTrue(window.titlebarAppearsTransparent)
        let close = try XCTUnwrap(window.standardWindowButton(.closeButton))
        let frame = close.convert(close.bounds, to: nil)
        let top = window.frame.height // full-size content: the content reaches the window's top edge
        XCTAssertEqual(frame.midX, 18, accuracy: 1, "the close light sits on the first drawn dot")
        XCTAssertEqual(top - frame.midY, 22, accuracy: 1, "centred in the 44pt title bar row")
        let zoom = try XCTUnwrap(window.standardWindowButton(.zoomButton)).convert(close.bounds, to: nil)
        XCTAssertEqual(zoom.midX, 58, accuracy: 1)

        // The Search key: 12 from the right edge, past Settings (30) and a 4 gap, then its own 30.
        let search = NSPoint(x: host.bounds.width - 12 - 30 - 4 - 15, y: top - 22)
        let hit = try XCTUnwrap(window.contentView?.superview?.hitTest(search))
        XCTAssertTrue(hit.isDescendant(of: host), "title bar controls take clicks under the transparent title bar")
    }

    // MARK: Text

    func testTerminalWrapsLikePreformattedText() {
        let line = "✓ InvoiceServiceTest › posts a converted line item  (42 ms)"
        XCTAssertEqual(HzMonoWrap.lines(line, columns: 48),
                       ["✓ InvoiceServiceTest › posts a converted line ", "item  (42 ms)"])
        XCTAssertEqual(HzMonoWrap.lines("short", columns: 48), ["short"])
        XCTAssertEqual(HzMonoWrap.lines("abcdefghij", columns: 4), ["abcd", "efgh", "ij"], "long words break")
        XCTAssertEqual(HzMonoWrap.lines("    expected X, but nothing", columns: 20),
                       ["    expected X, but ", "nothing"], "leading spaces are kept")
    }

    func testHighlighterRoundTripsAndClassifies() {
        let lines = HzSyntax.highlight(HzCodeDemo.code, language: .kotlin)
        XCTAssertEqual(lines.map(\.text).joined(separator: "\n"), HzCodeDemo.code)
        func kind(_ text: String) -> HzSyntaxKind? {
            lines.flatMap(\.tokens).first { $0.text == text }?.kind
        }
        XCTAssertEqual(kind("@Service"), .annotation)
        XCTAssertEqual(kind("class"), .keyword)
        XCTAssertEqual(kind("InvoiceService"), .type)
        XCTAssertEqual(kind("post"), .function)
        XCTAssertEqual(kind("lookup"), .function)
        XCTAssertEqual(kind("factor"), .field)
        XCTAssertEqual(kind("MAX_MINOR"), .constant)
        XCTAssertEqual(kind("\"no rate for $currency\""), .string)
        XCTAssertEqual(kind("/** Converts and posts a single line item. */"), .doc)
        XCTAssertEqual(kind("// hard ceiling, see billing RFC-114"), .comment)
        XCTAssertEqual(kind("50_000_00"), .number)

        let json = HzSyntax.highlight("{\n  \"currency\": \"EUR\", \"factor\": 1.0842, \"live\": true\n}", language: .json)
        let tokens = json.flatMap(\.tokens)
        XCTAssertEqual(tokens.first { $0.text == "\"currency\"" }?.kind, .field)
        XCTAssertEqual(tokens.first { $0.text == "\"EUR\"" }?.kind, .string)
        XCTAssertEqual(tokens.first { $0.text == "true" }?.kind, .constant)

        XCTAssertEqual(HzCodeDemo.lines.count, lines.count + 1, "the ghost suggestion is a line of its own")
        XCTAssertEqual(HzCodeDemo.lines[11].ghost, "        require(amount <= MAX_MINOR)")
        XCTAssertEqual(HzCodeDemo.lines[7].marker, .modified)
        XCTAssertEqual(HzCodeDemo.lines[9].marker, .added)
    }
}
