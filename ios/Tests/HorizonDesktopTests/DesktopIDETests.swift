import AppKit
@testable import HorizonDesktop
import SwiftUI
import XCTest

/// Behaviour of the IDE screen's parts: agent status labels and elapsed time, code editor inline hints, the sheet's
/// dismissal, the diff review's numbering, totals and collapsing, the problems list's keys, and the app frame's
/// Hide buttons.
@MainActor
final class DesktopIDETests: XCTestCase {
    static let diff: [HzDiffFile] = [
        HzDiffFile("billing/service/InvoiceService.kt", hunks: [
            HzDiffHunk("h1", header: "@@ -4,3 +4,3 @@ class InvoiceService", lines: [
                line("    fun post(invoice: Invoice): Receipt {"),
                line("        val rate = rates[invoice.currency]", .remove),
                line("        val rate = rateTable.lookup(invoice.currency)", .add),
                line("        val total = invoice.lines.sumOf { it.minor } * rate"),
            ]),
        ]),
        HzDiffFile("billing/service/InvoiceServiceTest.kt", hunks: [
            HzDiffHunk("h2", header: "@@ -31,1 +31,4 @@ class InvoiceServiceTest", lines: [
                line("    @Test fun `rounds half up`() { /* ... */ }"),
                line("    @Test fun `missing rate throws MissingRateException`() {", .add),
                line("        assertFailsWith<MissingRateException> { service.post(invoiceIn(\"XTS\")) }", .add),
                line("    }", .add),
            ]),
        ]),
    ]

    static let problems: [HzProblem] = [
        HzProblem("p1", severity: .error, message: "Expected MissingRateException, but nothing was thrown",
                  file: "InvoiceServiceTest.kt", line: 34, source: "test"),
        HzProblem("p2", severity: .warning, message: "Result of rateTable.lookup() may be null",
                  file: "InvoiceService.kt", line: 5, source: "compiler", quickFix: "Throw MissingRateException"),
        HzProblem("p3", severity: .info, message: "Parameter 'receipt' could be a value class",
                  file: "InvoiceService.kt", line: 11, source: "lint"),
    ]

    private static func line(_ text: String, _ diff: HzCodeLine.Diff? = nil) -> HzCodeLine {
        var line = HzSyntax.highlight(text, language: .kotlin)[0]
        line.diff = diff
        return line
    }

    private var windows: [NSWindow] = []

    override func tearDown() {
        windows.forEach { $0.close() }
        windows = []
    }

    /// What a hosted view reports: the frames it tags (`hzAuditTag`, top-left window coordinates) and the overlay
    /// entries it publishes to its host.
    private final class Probe {
        var tags: [String: HzAuditShape] = [:]
        var entries: [HzOverlayEntry] = []
    }

    /// Hosts `content` in a live window of `size` under an overlay host; `probe` receives its tags and overlay entries
    /// (read between the content and the host, as the host reads them). Nothing here waits a fixed time: tests wait
    /// on the state they need with `waitUntil`.
    @discardableResult
    private func host(_ content: some View, size: CGSize, probe: Probe = Probe()) -> NSWindow {
        let view = NSHostingView(rootView: content.frame(width: size.width, height: size.height)
            .transformPreference(HzOverlayKey.self) { probe.entries = $0 }
            .hzOverlayHost()
            .hzAuditCollect { probe.tags = $0 }
            .hzDesktopTheme(.light))
        let window = NSWindow(contentRect: NSRect(origin: .zero, size: size), styleMask: [.titled],
                              backing: .buffered, defer: false)
        window.isReleasedWhenClosed = false
        window.contentView = view
        window.makeKeyAndOrderFront(nil)
        windows.append(window)
        return window
    }

    /// Runs the main run loop until `condition` holds (or `timeout` passes, failing with `what`).
    private func waitUntil(_ what: String, timeout: TimeInterval = 10, file: StaticString = #filePath,
                           line: UInt = #line, _ condition: () -> Bool) {
        let deadline = Date().addingTimeInterval(timeout)
        while !condition() && Date() < deadline {
            RunLoop.main.run(until: Date().addingTimeInterval(0.02))
        }
        XCTAssertTrue(condition(), what, file: file, line: line)
    }

    /// Presses Escape on the window's first responder (the focused SwiftUI view).
    private func pressEscape(_ window: NSWindow) {
        let escape = NSEvent.keyEvent(with: .keyDown, location: .zero, modifierFlags: [],
                                      timestamp: ProcessInfo.processInfo.systemUptime,
                                      windowNumber: window.windowNumber, context: nil, characters: "\u{1B}",
                                      charactersIgnoringModifiers: "\u{1B}", isARepeat: false, keyCode: 53)!
        window.firstResponder?.keyDown(with: escape)
    }

    private final class Flag { var value: Bool; init(_ value: Bool) { self.value = value } }

    private func binding(_ flag: Flag) -> Binding<Bool> {
        Binding(get: { flag.value }, set: { flag.value = $0 })
    }

    // MARK: Agent status

    func testAgentStatusElapsedAndLabels() {
        XCTAssertEqual(HzAgentStatusFormat.elapsed(milliseconds: 42_000), "00:42")
        XCTAssertEqual(HzAgentStatusFormat.elapsed(milliseconds: 61_999), "01:01", "whole seconds, floored")
        XCTAssertEqual(HzAgentStatusFormat.elapsed(milliseconds: 0), "00:00")
        XCTAssertEqual(HzAgentStatusFormat.elapsed(milliseconds: -5_000), "00:00", "negative times show zero")
        XCTAssertEqual(HzAgentStatusFormat.elapsed(milliseconds: 3_725_000), "62:05", "minutes are unbounded")
        XCTAssertEqual(HzAgentState.allCases.map(\.label),
                       ["Idle", "Thinking", "Working", "Waiting for you", "Error", "Done"])
        XCTAssertEqual(HzAgentState.allCases.filter(\.isLive), [.thinking, .acting])
    }

    // MARK: Code editor inline hints

    func testInlineHintSitsAfterTheTextAndTheGhostChip() throws {
        let lines = HzSyntax.highlight("val a = 1\nval b = 2", language: .kotlin)
        var ghosted = lines
        ghosted[1].ghost = " + 3"
        let style = HzCodeFontSize.regular.style
        func hintX(_ lines: [HzCodeLine], line: Int) throws -> CGFloat {
            let tags = DesktopAuditTestCase().auditLayout(
                HzCodeEditor(lines: lines, inlineHints: [line: HzCodeHint("Apollo") { HzBadge("Apollo", tone: .ai, size: .sm) }])
                    .frame(height: 120), width: 600)
            return try XCTUnwrap(tags["code.hint.\(line)"]?.frame.minX, "no hint on line \(line)")
        }
        // No ghost: 24 after the text (gutter 53, code 14 in).
        let plain = try hintX(lines, line: 1)
        XCTAssertEqual(plain, HzCodeEditor.gutterWidth + HzCodeEditor.codeLeading + 9 * style.cellWidth + 24,
                       accuracy: 0.5)
        // With a ghost: after the ghost text, the 10-spaced chip, then 24.
        let after = try hintX(ghosted, line: 2)
        XCTAssertGreaterThan(after, HzCodeEditor.gutterWidth + HzCodeEditor.codeLeading + 13 * style.cellWidth
                             + 10 + 24 + 40, "the chip sits between the ghost and the hint")
        // Lines without a hint carry none.
        let tags = DesktopAuditTestCase().auditLayout(
            HzCodeEditor(lines: lines, inlineHints: [2: HzCodeHint("x") { Text("x") }]).frame(height: 120), width: 600)
        XCTAssertNil(tags["code.hint.1"])
        XCTAssertNotNil(tags["code.hint.2"])
    }

    func testInlineHintIsPartOfTheLinesSpokenLabel() {
        XCTAssertEqual(HzCodeEditor.lineLabel(6, hint: HzCodeHint("Apollo suggestion") { Text("Apollo") }),
                       "Line 6, Apollo suggestion")
        XCTAssertEqual(HzCodeEditor.lineLabel(5, hint: nil), "Line 5")
    }

    // MARK: Sheet

    func testSheetPanelFrames() {
        let region = CGSize(width: 1000, height: 700)
        XCTAssertEqual(HzSheetLayout.panelFrame(side: .right, width: 640, height: 0, in: region),
                       CGRect(x: 360, y: 0, width: 640, height: 700))
        XCTAssertEqual(HzSheetLayout.panelFrame(side: .left, width: 420, height: 0, in: region),
                       CGRect(x: 0, y: 0, width: 420, height: 700))
        XCTAssertEqual(HzSheetLayout.panelFrame(side: .right, width: 1400, height: 0, in: region).width, 1000,
                       "never wider than the region")
        XCTAssertEqual(HzSheetLayout.panelFrame(side: .bottom, width: 0, height: 900, in: region).height, 595,
                       "at most 85 % tall")
    }

    /// A 900 x 600 window with a 400 wide right sheet open over it, once the sheet has slid fully in.
    @discardableResult
    private func sheetWindow(_ flag: Flag, dismissible: Bool = true, probe: Probe) -> NSWindow {
        let window = host(Color.clear.hzSheet(isPresented: binding(flag), width: 400, title: "Review changes",
                                              description: "2 files changed", isDismissible: dismissible) {
            Text("Body")
        }, size: CGSize(width: 900, height: 600), probe: probe)
        waitUntil("the sheet slides in against the right edge") {
            probe.tags["sheet"].map { abs($0.frame.maxX - 900) < 0.5 } ?? false
        }
        return window
    }

    func testSheetClosesOnEscape() {
        let flag = Flag(true)
        let window = sheetWindow(flag, probe: Probe())
        XCTAssertTrue(flag.value)
        // The panel claims focus once shown; Escape goes to whatever holds it then.
        waitUntil("Escape closes the sheet") {
            pressEscape(window)
            return !flag.value
        }
    }

    /// The close button sits at the end of the header, 20 in from the panel's right and top edges, so a click there
    /// lands on it; it calls the panel's `onClose`, the same close Escape runs (`testSheetClosesOnEscape`). A sheet
    /// that isn't dismissible has none.
    func testSheetClosesFromItsCloseButton() throws {
        let probe = Probe()
        sheetWindow(Flag(true), probe: probe)
        let sheet = try XCTUnwrap(probe.tags["sheet"]?.frame)
        let close = try XCTUnwrap(probe.tags["sheet.close"]?.frame, "a dismissible sheet has a close button")
        XCTAssertTrue(close.contains(CGPoint(x: 900 - 20 - 13, y: 20 + 13)),
                      "the 26 button is under the point: \(close)")
        XCTAssertEqual(close.maxX, sheet.maxX - 20, accuracy: 0.5)
        XCTAssertEqual(close.minY, sheet.minY + 20, accuracy: 0.5)
        XCTAssertEqual(close.size, CGSize(width: 26, height: 26))

        let fixed = Probe()
        sheetWindow(Flag(true), dismissible: false, probe: fixed)
        XCTAssertNotNil(fixed.tags["sheet.header"])
        XCTAssertNil(fixed.tags["sheet.close"], "no close button when the sheet can't be dismissed")
    }

    /// A click left of the panel lands on the scrim, whose tap runs the entry's `outsideClick()`: that closes a
    /// dismissible sheet and nothing else. A click on the panel lands on the panel, which never dismisses.
    func testSheetClosesOnScrimClickButNotOnPanelClick() throws {
        let flag = Flag(true)
        let probe = Probe()
        sheetWindow(flag, probe: probe)
        let sheet = try XCTUnwrap(probe.tags["sheet"]?.frame)
        XCTAssertTrue(sheet.contains(CGPoint(x: 700, y: 300)), "the panel covers its side: \(sheet)")
        XCTAssertFalse(sheet.contains(CGPoint(x: 100, y: 300)), "the scrim shows beside it")
        let entry = try XCTUnwrap(probe.entries.first, "the open sheet publishes its overlay")
        XCTAssertEqual(entry.modality, .scrim(dismissible: true))
        entry.outsideClick()
        XCTAssertFalse(flag.value, "a click on the scrim closes it")

        let fixedFlag = Flag(true)
        let fixed = Probe()
        sheetWindow(fixedFlag, dismissible: false, probe: fixed)
        try XCTUnwrap(fixed.entries.first).outsideClick()
        XCTAssertTrue(fixedFlag.value, "a sheet that isn't dismissible stays")
        XCTAssertTrue(HzOverlayModality.dismissOnOutsideClick.dismissesOnOutsideClick)
        XCTAssertFalse(HzOverlayModality.attached.dismissesOnOutsideClick)
        XCTAssertFalse(HzOverlayModality.passive.dismissesOnOutsideClick)
    }

    // MARK: Diff review

    func testDiffReviewNumbersAndCounts() {
        let rows = HzDiffReviewLogic.numbered(Self.diff[0].hunks[0])
        XCTAssertEqual(rows.map(\.oldNumber), [4, 5, nil, 6])
        XCTAssertEqual(rows.map(\.newNumber), [4, nil, 5, 6])
        let split = HzDiffReviewLogic.split(rows)
        XCTAssertEqual(split.count, 3, "the removal and the addition share a row")
        XCTAssertEqual(split[1].before?.oldNumber, 5)
        XCTAssertEqual(split[1].after?.newNumber, 5)
        let added = HzDiffReviewLogic.split(HzDiffReviewLogic.numbered(Self.diff[1].hunks[0]))
        XCTAssertEqual(added.filter { $0.before == nil }.count, 3, "additions alone leave the before side empty")
        XCTAssertEqual(Self.diff.map(\.added), [1, 3])
        XCTAssertEqual(Self.diff.map(\.removed), [1, 0])
        XCTAssertEqual(HzDiffReviewLogic.totals(Self.diff).added, 4)
        XCTAssertEqual(HzDiffReviewLogic.totals(Self.diff).removed, 1)
        XCTAssertEqual(HzDiffReviewLogic.summary(Self.diff), "2 files changed")
        XCTAssertEqual(HzDiffReviewLogic.summary([Self.diff[0]]), "1 file changed")
        XCTAssertEqual(HzDiffReviewLogic.numbered(HzDiffHunk("x", header: "no numbers", lines: [Self.line("a")]))
            .first?.oldNumber, 1)
    }

    func testDiffReviewDecisions() {
        var decisions: [String: HzDiffDecision] = [:]
        XCTAssertEqual(HzDiffReviewLogic.pending(Self.diff, decisions: decisions).map(\.1), ["h1", "h2"])
        decisions[HzDiffReviewLogic.key(file: 0, hunk: "h1")] = .accepted
        XCTAssertEqual(HzDiffReviewLogic.status(of: Self.diff[0].hunks[0], file: 0, decisions: decisions), .accepted)
        XCTAssertEqual(HzDiffReviewLogic.pending(Self.diff, decisions: decisions).map(\.1), ["h2"])
        let controlled = HzDiffHunk("h3", header: "@@ -1 +1 @@", lines: [], status: .rejected)
        XCTAssertEqual(HzDiffReviewLogic.status(of: controlled, file: 0,
                                                decisions: [HzDiffReviewLogic.key(file: 0, hunk: "h3"): .accepted]),
                       .rejected, "a hunk's own status wins")
    }

    /// The file header is the card's top row, so a click on it lands there; it runs the review's toggle
    /// (`HzDiffReviewLogic.toggling`), and a collapsed card shows no hunks.
    func testDiffReviewFileHeaderCollapsesItsHunks() throws {
        let file = Self.diff[0]
        let tags = DesktopAuditTestCase().auditLayout(HzDiffReview(files: [file]), width: 700)
        let header = try XCTUnwrap(tags["diff.file.header"]?.frame)
        let card = try XCTUnwrap(tags["diff.file"]?.frame)
        let hunk = try XCTUnwrap(tags["diff.hunk.header"]?.frame, "files start open")
        XCTAssertEqual(header.minY, card.minY, accuracy: 0.5, "the header is the card's top row")
        XCTAssertEqual(header.width, card.width, accuracy: 0.5)
        XCTAssertFalse(hunk.contains(CGPoint(x: header.midX, y: header.midY)), "the hunks start below it")

        var collapsed = HzDiffReviewLogic.toggling(file.path, in: [])
        XCTAssertEqual(collapsed, [file.path], "a click collapses an open file")
        func cardTags(open: Bool) -> [String: HzAuditShape] {
            DesktopAuditTestCase().auditLayout(HzDiffFileCard(file: file, fileIndex: 0, view: .unified, decisions: [:],
                                                              isOpen: open, onToggle: {}, decide: { _, _ in }),
                                               width: 700)
        }
        XCTAssertNil(cardTags(open: !collapsed.contains(file.path))["diff.hunk.header"], "a collapsed file hides them")
        collapsed = HzDiffReviewLogic.toggling(file.path, in: collapsed)
        XCTAssertEqual(collapsed, [], "a second click opens it")
        XCTAssertNotNil(cardTags(open: !collapsed.contains(file.path))["diff.hunk.header"])
        XCTAssertEqual(HzDiffReviewLogic.toggling("b.kt", in: ["a.kt"]), ["a.kt", "b.kt"], "files toggle alone")
    }

    /// Reject and Accept stay hidden at rest and show on hover or while focus is inside the hunk (its rows region,
    /// or either button, published as the focused hunk).
    func testHunkActionsShowWhileKeyboardFocusIsInsideTheHunk() {
        let rest = DesktopAuditTestCase().auditLayout(HzDiffReview(files: [Self.diff[0]]), width: 700)
        XCTAssertNotNil(rest["diff.hunk.actions.hidden"], "hidden at rest")
        XCTAssertNil(rest["diff.hunk.actions"])
        let key = "a.kt#h1"
        XCTAssertFalse(HzDiffReviewLogic.showsHunkActions(hovered: false, regionFocused: false, focusedHunk: nil,
                                                          hunk: key))
        XCTAssertTrue(HzDiffReviewLogic.showsHunkActions(hovered: true, regionFocused: false, focusedHunk: nil,
                                                         hunk: key))
        XCTAssertTrue(HzDiffReviewLogic.showsHunkActions(hovered: false, regionFocused: true, focusedHunk: nil,
                                                         hunk: key), "focus on the rows region")
        XCTAssertTrue(HzDiffReviewLogic.showsHunkActions(hovered: false, regionFocused: false, focusedHunk: key,
                                                         hunk: key), "focus on one of its buttons")
        XCTAssertFalse(HzDiffReviewLogic.showsHunkActions(hovered: false, regionFocused: false,
                                                          focusedHunk: "a.kt#h2", hunk: key),
                       "focus in another hunk")
    }

    // MARK: Problems list

    func testProblemsListKeys() {
        let logic = HzProblemsListLogic(problems: Self.problems)
        XCTAssertEqual(logic.summary, "1 error · 1 warning · 1 info")
        XCTAssertEqual(HzProblemsListLogic(problems: []).summary, "No problems")
        XCTAssertEqual(logic.nodes, [.file("InvoiceServiceTest.kt"), .problem("p1"), .file("InvoiceService.kt"),
                                     .problem("p2"), .problem("p3")])
        XCTAssertEqual(logic.handle(.down, at: .problem("p1")), .focus(.file("InvoiceService.kt")))
        XCTAssertEqual(logic.handle(.up, at: .file("InvoiceServiceTest.kt")), .none, "no wrap")
        XCTAssertEqual(logic.handle(.end, at: .problem("p1")), .focus(.problem("p3")))
        XCTAssertEqual(logic.handle(.home, at: .problem("p3")), .focus(.file("InvoiceServiceTest.kt")))
        XCTAssertEqual(logic.handle(.left, at: .file("InvoiceService.kt")),
                       .setOpen(file: "InvoiceService.kt", open: false))
        XCTAssertEqual(logic.handle(.right, at: .file("InvoiceService.kt")), .focus(.problem("p2")),
                       "Right on an open file steps into it")
        XCTAssertEqual(logic.handle(.left, at: .problem("p3")), .focus(.file("InvoiceService.kt")))
        XCTAssertEqual(logic.handle(.enter, at: .problem("p2")), .open(problem: "p2"))
        XCTAssertEqual(logic.handle(.space, at: .file("InvoiceService.kt")),
                       .setOpen(file: "InvoiceService.kt", open: false))
        XCTAssertEqual(logic.handle(.right, at: .problem("p2")), .focusFix(true), "a fix is reachable")
        XCTAssertEqual(logic.handle(.right, at: .problem("p3")), .none, "no fix, no move")
        XCTAssertEqual(logic.handle(.escape, at: .problem("p2"), onFix: true), .focusFix(false))
        XCTAssertEqual(logic.handle(.left, at: .problem("p2"), onFix: true), .focusFix(false))

        let closed = HzProblemsListLogic(problems: Self.problems, closed: ["InvoiceService.kt"])
        XCTAssertEqual(closed.nodes.count, 3, "a closed file hides its problems")
        XCTAssertEqual(closed.handle(.right, at: .file("InvoiceService.kt")),
                       .setOpen(file: "InvoiceService.kt", open: true))
        let flat = HzProblemsListLogic(problems: Self.problems, groupByFile: false)
        XCTAssertEqual(flat.nodes, [.problem("p1"), .problem("p2"), .problem("p3")])
        XCTAssertEqual(flat.handle(.left, at: .problem("p2")), .none)
    }

    // MARK: App frame Hide buttons

    /// Reads the frame slot's panel context (what a dock panel's Hide button calls after its own `onHide`).
    private struct FramePanelProbe: View {
        let report: (HzFramePanel?) -> Void
        @Environment(\.hzFramePanel) private var panel

        var body: some View {
            let _ = report(panel)
            Color.clear
        }
    }

    /// Each panel's Hide button ends its header, so a click there lands on it; the button runs the slot's
    /// `HzFramePanel.hide`, which collapses that slot only.
    func testHideButtonsCollapseTheirPanels() throws {
        final class Box {
            var state = HzToolWindows()
            var panel: HzFramePanel?
        }
        let box = Box()
        let state = Binding(get: { box.state }, set: { box.state = $0 })
        let size = CGSize(width: 1000, height: 600)
        func check(_ region: String, _ frame: some View, hide: () -> Void) throws {
            let probe = Probe()
            host(frame, size: size, probe: probe)
            waitUntil("\(region) lays out") { probe.tags["dock.header.hide"] != nil && box.panel != nil }
            let button = try XCTUnwrap(probe.tags["dock.header.hide"]?.frame)
            let header = try XCTUnwrap(probe.tags["dock.header"]?.frame)
            let slot = try XCTUnwrap(probe.tags["frame.\(region)"]?.frame)
            XCTAssertTrue(header.contains(CGPoint(x: button.midX, y: button.midY)), "\(region): in its header")
            XCTAssertEqual(button.maxX, header.maxX - 8, accuracy: 0.5, "\(region): it ends the header")
            XCTAssertTrue(slot.contains(CGPoint(x: button.midX, y: button.midY)), "\(region): inside its slot")
            hide()
        }

        let right = HzAppFrame(toolWindows: state) { EmptyView() } left: { EmptyView() } right: {
            HzDockPanel("Apollo") { Text("Chat") }.background(FramePanelProbe { box.panel = $0 })
        } bottom: { _ in EmptyView() } editor: { Color.clear } statusBar: { EmptyView() }
        try check("right", right) {
            XCTAssertTrue(box.state.rightOpen)
            box.panel?.hide()
            XCTAssertFalse(box.state.rightOpen, "Hide collapses the right panel")
            XCTAssertTrue(box.state.leftOpen)
            XCTAssertTrue(box.state.bottomOpen)
        }

        box.state = HzToolWindows()
        box.panel = nil
        let bottom = HzAppFrame(toolWindows: state) { EmptyView() } left: { EmptyView() } right: { EmptyView() }
            bottom: { _ in HzDockPanel("Run") { Text("Console") }.background(FramePanelProbe { box.panel = $0 }) }
            editor: { Color.clear } statusBar: { EmptyView() }
        try check("bottom", bottom) {
            box.panel?.hide()
            XCTAssertFalse(box.state.bottomOpen, "Hide collapses the bottom panel")
            XCTAssertTrue(box.state.rightOpen)
        }
    }
}
