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

    /// Hosts `content` in a live window of `size` and lets it settle.
    private func host(_ content: some View, size: CGSize) -> NSWindow {
        let view = NSHostingView(rootView: content.frame(width: size.width, height: size.height)
            .hzOverlayHost().hzDesktopTheme(.light))
        let window = NSWindow(contentRect: NSRect(origin: .zero, size: size), styleMask: [.titled],
                              backing: .buffered, defer: false)
        window.isReleasedWhenClosed = false
        window.contentView = view
        window.makeKeyAndOrderFront(nil)
        windows.append(window)
        settle()
        return window
    }

    private func settle(_ seconds: TimeInterval = 0.4) {
        RunLoop.main.run(until: Date().addingTimeInterval(seconds))
    }

    /// Clicks at `point` (top-left content coordinates) on the view hit there. The test runner is not the active
    /// app, so the window drops queued events: the click goes straight to the hit view.
    private func click(_ window: NSWindow, at point: CGPoint) {
        guard let content = window.contentView else { return XCTFail("no content view") }
        let location = NSPoint(x: point.x, y: content.bounds.height - point.y)
        let hit = content.hitTest(location)
        for type in [NSEvent.EventType.leftMouseDown, .leftMouseUp] {
            let event = NSEvent.mouseEvent(with: type, location: location, modifierFlags: [],
                                           timestamp: ProcessInfo.processInfo.systemUptime,
                                           windowNumber: window.windowNumber, context: nil, eventNumber: 0,
                                           clickCount: 1, pressure: 1)!
            if type == .leftMouseDown { hit?.mouseDown(with: event) } else { hit?.mouseUp(with: event) }
            settle(0.1)
        }
        settle(0.3)
    }

    /// Presses Escape on the window's first responder (the focused SwiftUI view).
    private func pressEscape(_ window: NSWindow) {
        let escape = NSEvent.keyEvent(with: .keyDown, location: .zero, modifierFlags: [],
                                      timestamp: ProcessInfo.processInfo.systemUptime,
                                      windowNumber: window.windowNumber, context: nil, characters: "\u{1B}",
                                      charactersIgnoringModifiers: "\u{1B}", isARepeat: false, keyCode: 53)!
        window.firstResponder?.keyDown(with: escape)
        settle(0.3)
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

    private func sheetWindow(_ flag: Flag) -> NSWindow {
        host(Color.clear.hzSheet(isPresented: binding(flag), width: 400, title: "Review changes",
                                 description: "2 files changed") { Text("Body") },
             size: CGSize(width: 900, height: 600))
    }

    func testSheetClosesOnEscape() {
        let flag = Flag(true)
        let window = sheetWindow(flag)
        XCTAssertTrue(flag.value)
        pressEscape(window)
        XCTAssertFalse(flag.value, "Escape closes the sheet")
    }

    func testSheetClosesFromItsCloseButton() {
        let flag = Flag(true)
        let window = sheetWindow(flag)
        // The 26 close button ends the header: 20 in from the panel's right and top edges.
        click(window, at: CGPoint(x: 900 - 20 - 13, y: 20 + 13))
        XCTAssertFalse(flag.value, "the close button closes the sheet")
    }

    func testSheetClosesOnScrimClickButNotOnPanelClick() {
        let flag = Flag(true)
        let window = sheetWindow(flag)
        click(window, at: CGPoint(x: 700, y: 300))
        XCTAssertTrue(flag.value, "a click on the panel keeps it")
        click(window, at: CGPoint(x: 100, y: 300))
        XCTAssertFalse(flag.value, "a click on the scrim closes it")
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

    func testDiffReviewFileHeaderCollapsesItsHunks() throws {
        let view = HzDiffReview(files: [Self.diff[0]])
        let tags = DesktopAuditTestCase().auditLayout(view, width: 700)
        let header = try XCTUnwrap(tags["diff.file.header"]?.frame)
        var collapsed: [String: HzAuditShape] = [:]
        let window = host(view.hzAuditCollect { collapsed = $0 }.frame(maxHeight: .infinity, alignment: .top),
                          size: CGSize(width: 700, height: 400))
        XCTAssertNotNil(collapsed["diff.hunk.header"], "files start open")
        click(window, at: CGPoint(x: header.midX, y: header.midY))
        XCTAssertNil(collapsed["diff.hunk.header"], "a click on the file header collapses its hunks")
        click(window, at: CGPoint(x: header.midX, y: header.midY))
        XCTAssertNotNil(collapsed["diff.hunk.header"], "and a second one opens them")
    }

    func testHunkActionsShowWhileKeyboardFocusIsInsideTheHunk() throws {
        let rest = DesktopAuditTestCase().auditLayout(HzDiffReview(files: [Self.diff[0]]), width: 700)
        XCTAssertNotNil(rest["diff.hunk.actions.hidden"], "hidden at rest")
        XCTAssertNil(rest["diff.hunk.actions"])
        var tags: [String: HzAuditShape] = [:]
        let window = host(HzDiffReview(files: [Self.diff[0]]).hzAuditCollect { tags = $0 }
            .frame(maxHeight: .infinity, alignment: .top), size: CGSize(width: 700, height: 400))
        // Focus the hunk's rows region (web: its focusable, tabIndex 0 region) with a click on its first row; no
        // pointer moves, so only focus can reveal the buttons.
        let header = try XCTUnwrap(tags["diff.hunk.header"]?.frame)
        click(window, at: CGPoint(x: 200, y: header.maxY + 4 + 10))
        XCTAssertNotNil(tags["diff.hunk.actions"], "focus inside the hunk shows Reject and Accept")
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

    func testHideButtonsCollapseTheirPanels() throws {
        final class Box { var state = HzToolWindows() }
        let box = Box()
        let state = Binding(get: { box.state }, set: { box.state = $0 })
        // Only the right panel, so its Hide button is the only one.
        let right = HzAppFrame(toolWindows: state) { EmptyView() } left: { EmptyView() } right: {
            HzDockPanel("Apollo") { Text("Chat") }
        } bottom: { _ in EmptyView() } editor: { Color.clear } statusBar: { EmptyView() }
        let size = CGSize(width: 1000, height: 600)
        let tags = DesktopAuditTestCase().auditLayout(right.frame(height: size.height), width: size.width)
        let hide = try XCTUnwrap(tags["dock.header.hide"]?.frame)
        let window = host(right, size: size)
        XCTAssertTrue(box.state.rightOpen)
        click(window, at: CGPoint(x: hide.midX, y: hide.midY))
        XCTAssertFalse(box.state.rightOpen, "Hide collapses the right panel")
        XCTAssertTrue(box.state.leftOpen)

        box.state = HzToolWindows()
        let bottom = HzAppFrame(toolWindows: state) { EmptyView() } left: { EmptyView() } right: { EmptyView() }
            bottom: { _ in HzDockPanel("Run") { Text("Console") } } editor: { Color.clear } statusBar: { EmptyView() }
        let bottomTags = DesktopAuditTestCase().auditLayout(bottom.frame(height: size.height), width: size.width)
        let bottomHide = try XCTUnwrap(bottomTags["dock.header.hide"]?.frame)
        let bottomWindow = host(bottom, size: size)
        click(bottomWindow, at: CGPoint(x: bottomHide.midX, y: bottomHide.midY))
        XCTAssertFalse(box.state.bottomOpen, "Hide collapses the bottom panel")
    }
}
