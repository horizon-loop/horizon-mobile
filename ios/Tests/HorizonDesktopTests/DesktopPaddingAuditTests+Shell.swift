import AppKit
@testable import HorizonDesktop
import SwiftUI
import XCTest

/// Padding audits for the shell: title bar and its chips, status bar and its items, dock panel header, editor tabs,
/// path bar, split pane panes, and the app frame's panel gaps.
final class DesktopShellPaddingAuditTests: DesktopAuditTestCase {
    /// Centred both ways, no gap rule (a bar or chip around one run of content).
    private let centred = HzPaddingRule(uniform: false, centredY: true, centredX: true, boundaryOverGap: false,
                                        concentric: false)

    func testTitleBar() {
        for platform in HzWindowPlatform.allCases {
            let tags = auditLayout(HzTitleBar(project: "kotlin-service", branch: "feature/rate-table",
                                              platform: platform) { HzRunControl() }, width: 1144)
            assertPadding("title bar \(platform)", tags, outer: "titlebar", items: ["titlebar.content"], rule: centred)
            let bar = tags["titlebar"]?.frame ?? .zero
            let content = tags["titlebar.content"]?.frame ?? .zero
            XCTAssertEqual(bar.height, 44, "\(platform)")
            XCTAssertEqual(content.minX - bar.minX, 12, accuracy: 0.5, "\(platform)")
        }
        // The project chip: 12 sideways around its content, centred in its 28.
        let tags = auditLayout(HzTitleBar(project: "kotlin-service"), width: 900)
        assertPadding("project chip", tags, outer: "chip", items: ["chip.content"], rule: centred)
        XCTAssertEqual(tags["chip"]?.frame.height, 28)
        if let chip = tags["chip"]?.frame, let content = tags["chip.content"]?.frame {
            XCTAssertEqual(content.minX - chip.minX, 12, accuracy: 0.5)
        }
        // Drawn lights: 52 wide, then 12 before the project chip (6 gap + 12 margin of the lights).
        if let bar = tags["titlebar.content"]?.frame, let chip = tags["titlebar.project"]?.frame {
            XCTAssertEqual(chip.minX - bar.minX, 52 + 12 + 6, accuracy: 0.5)
        }
    }

    func testStatusBarAndItems() {
        let tags = auditLayout(HzStatusBar(), width: 1144)
        assertPadding("status bar", tags, outer: "statusbar", items: ["statusbar.content"], rule: centred)
        XCTAssertEqual(tags["statusbar"]?.frame.height, 30)
        let item = auditLayout(HzStatusBarItem("feature/rate-table", icon: .gitBranch))
        assertPadding("status item", item, outer: "status.item", items: ["status.item.icon", "status.item.text"],
                      rule: centred)
        XCTAssertEqual(item["status.item"]?.frame.height, 22)
        if let cell = item["status.item"]?.frame, let icon = item["status.item.icon"]?.frame {
            XCTAssertEqual(icon.minX - cell.minX, 8, accuracy: 0.5)
        }
        assertOnScale("status bar", [12, 2, 8, 6, 4])
    }

    func testDockPanelHeader() {
        let tags = auditLayout(HzDockPanel("Files") { Text("Body") }.frame(width: 256, height: 300))
        assertPadding("dock header", tags, outer: "dock.header", items: ["dock.header.title", "dock.header.hide"],
                      rule: .row)
        XCTAssertEqual(tags["dock.header"]?.frame.height, 40)
        if let header = tags["dock.header"]?.frame, let title = tags["dock.header.title"]?.frame,
           let hide = tags["dock.header.hide"]?.frame {
            XCTAssertEqual(title.minX - header.minX, 14, accuracy: 0.5) // web: pl-3.5, the optical exception
            XCTAssertEqual(header.maxX - hide.maxX, 8, accuracy: 0.5)
        }
        assertOnScale("dock header", [8, 4], except: [14])
    }

    func testEditorTabsAndPathBar() {
        let tags = auditLayout(HzEditorTabs(tabs: HzEditorTab.demo, onClose: { _ in }), width: 900)
        XCTAssertEqual(tags["editor.tabs"]?.frame.height, 40)
        for tab in HzEditorTab.demo {
            let outer = "editor.tab.\(tab.id)"
            assertPadding(outer, tags, outer: outer, items: ["\(outer).content"], rule: .row)
            if let frame = tags[outer]?.frame, let content = tags["\(outer).content"]?.frame {
                XCTAssertEqual(frame.height, 30, outer)
                XCTAssertEqual(content.minX - frame.minX, 12, accuracy: 0.5, outer)
                XCTAssertEqual(frame.maxX - content.maxX, 28, accuracy: 0.5, "\(outer): the trailing slot's room")
            }
        }
        if let strip = tags["editor.tabs"]?.frame, let first = tags["editor.tab.invoice"]?.frame {
            XCTAssertEqual(first.minX - strip.minX, 6, accuracy: 0.5)
            XCTAssertEqual(first.midY, strip.midY, accuracy: 0.5)
        }
        let path = auditLayout(HzPathBar(HzPathBarSegment.demo), width: 600)
        assertPadding("path bar", path, outer: "pathbar", items: ["pathbar.content"], rule: .row)
        XCTAssertEqual(path["pathbar"]?.frame.height, 28)
        if let bar = path["pathbar"]?.frame, let content = path["pathbar.content"]?.frame {
            XCTAssertEqual(content.minX - bar.minX, 16, accuracy: 0.5)
        }
    }

    func testSplitPanePadsItsPanes() {
        let tags = auditLayout(HzSplitPane(defaultSize: 130, min: 80, max: 240) {
            Text("Explorer").hzFont(HzDesktopTextStyle(HzDesktopTokens.Typography.sm))
        } second: {
            Color.clear.frame(width: 10, height: 10)
        }.frame(height: 128), width: 352)
        let pane = tags["split.first"]?.frame ?? .zero
        let content = tags["split.first.content"]?.frame ?? .zero
        XCTAssertEqual(pane.width, 130, accuracy: 0.5)
        XCTAssertEqual(content.minX - pane.minX, 12, accuracy: 0.5)
        XCTAssertEqual(content.minY - pane.minY, 12, accuracy: 0.5)
        XCTAssertEqual(tags["split.divider"]?.frame.width, 1)
    }

    func testAppFramePanelsFloatSixApart() {
        let frame = HzAppFrame(style: .embedded) {
            HzTitleBar(project: "kotlin-service")
        } left: {
            HzDockPanel("Files") { Text("Tree") }
        } right: {
            HzDockPanel("Apollo") { Text("Chat") }
        } bottom: { _ in
            HzDockPanel("Console") { Text("Run") }
        } editor: {
            Text("Editor")
        } statusBar: {
            HzStatusBar()
        }
        let tags = auditLayout(frame.frame(width: 1144, height: 640))
        guard let left = tags["frame.left"]?.frame, let editor = tags["frame.editor"]?.frame,
              let right = tags["frame.right"]?.frame, let bottom = tags["frame.bottom"]?.frame,
              let bar = tags["titlebar"]?.frame, let status = tags["statusbar"]?.frame else {
            return XCTFail("missing frame tags: \(tags.keys.sorted())")
        }
        XCTAssertEqual(left.minX, 6 + 44 + 6, accuracy: 0.5, "canvas margin, stripe, gap")
        XCTAssertEqual(left.width, 280, accuracy: 0.5)
        XCTAssertEqual(editor.minX - left.maxX, 6, accuracy: 0.5)
        XCTAssertEqual(right.minX - editor.maxX, 6, accuracy: 0.5)
        XCTAssertEqual(right.width, 380, accuracy: 0.5)
        XCTAssertEqual(bottom.minY - editor.maxY, 6, accuracy: 0.5)
        XCTAssertEqual(bottom.height, 220, accuracy: 0.5)
        XCTAssertEqual(1144 - right.maxX, 6 + 44 + 6, accuracy: 0.5)
        XCTAssertEqual(left.minY, bar.maxY, accuracy: 0.5, "panels start under the title bar")
        XCTAssertEqual(status.minY, left.maxY, accuracy: 0.5, "and end on the status bar")
        XCTAssertEqual(tags["frame.left"]?.radius, HzDesktopTokens.Radius.card)
    }
}

/// Every focusable shell control joins the focus scope around it, so frame regions (F6) and dialogs can move focus
/// into them.
@MainActor
final class DesktopShellFocusTests: XCTestCase {
    private var windows: [NSWindow] = []

    override func tearDown() {
        windows.forEach { $0.close() }
        windows = []
    }

    private func host(_ content: some View, in scope: HzFocusScope) {
        let view = NSHostingView(rootView: content.hzFocusScope(scope).hzOverlayHost()
            .frame(width: 1200, height: 700).hzDesktopTheme(.light))
        let window = NSWindow(contentRect: NSRect(x: 0, y: 0, width: 1200, height: 700), styleMask: [.titled],
                              backing: .buffered, defer: false)
        window.isReleasedWhenClosed = false
        window.contentView = view
        window.orderBack(nil)
        windows.append(window)
        RunLoop.main.run(until: Date().addingTimeInterval(0.4))
    }

    func testTabStops() {
        let cases: [(String, AnyView, Int)] = [
            ("split pane divider", AnyView(HzSplitPane { Color.clear } second: { Color.clear }), 1),
            ("dock bar (roving)", AnyView(HzDockBar(top: HzDockBarItem.demoLeft.top,
                                                    bottom: HzDockBarItem.demoLeft.bottom)), 1),
            ("editor tabs (roving)", AnyView(HzEditorTabs(tabs: HzEditorTab.demo, onClose: { _ in })), 1),
            // Project and branch chips, the run chip with Run and Debug, then Ask Apollo, Search and Settings.
            ("title bar", AnyView(HzTitleBar(project: "p", branch: "b") { HzRunControl() }), 8),
            ("windows title bar", AnyView(HzTitleBar(platform: .windows)), 6),
            ("status bar buttons", AnyView(HzStatusBar {
                HzStatusBarItem("2 warnings", tooltip: "Open problems")
            } trailing: {
                HzStatusBarItem("UTF-8", action: {})
                HzStatusBarItem("LF")
            }), 2),
            ("code editor gutter (roving)", AnyView(HzCodeEditor(code: "a\nb\nc", language: .plain)), 1),
        ]
        for (name, view, stops) in cases {
            let scope = HzFocusScope()
            host(view, in: scope)
            XCTAssertEqual(scope.tabOrder.count, stops, name)
        }
    }
}
