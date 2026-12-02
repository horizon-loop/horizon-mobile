import AppKit
@testable import HorizonDesktop
import SwiftUI
import XCTest

/// Behaviour of the agent dashboard's components: sparkline geometry, delta pills, session list selection and
/// keyboard, workflow graph layout and navigation, toasts (queue, dismissal, auto-dismiss clock), the read-only
/// search field that opens the command palette, and the palette's filtering and keyboard.
@MainActor
final class DesktopDashboardTests: XCTestCase {
    // MARK: Sparkline

    func testSparklinePointsSpanTheInsetBox() {
        let pts = HzSparklineMath.points([0, 5, 10], width: 106, height: 32)
        XCTAssertEqual(pts, [CGPoint(x: 3, y: 29), CGPoint(x: 53, y: 16), CGPoint(x: 103, y: 3)])
        // A flat series sits on the bottom line; one point has no step.
        XCTAssertEqual(HzSparklineMath.points([4, 4], width: 106, height: 32).map(\.y), [29, 29])
        XCTAssertEqual(HzSparklineMath.points([7], width: 120, height: 32), [CGPoint(x: 3, y: 29)])
        XCTAssertTrue(HzSparklineMath.points([], width: 120, height: 32).isEmpty)
    }

    func testFluidSparklineStretchesTheDrawingBox() {
        // Laid out 160 wide, stretched to 320: x doubles (insets included), y stays.
        let fluid = HzSparklineMath.fluidPoints([0, 10], width: 320, height: 32)
        XCTAssertEqual(fluid, [CGPoint(x: 6, y: 29), CGPoint(x: 314, y: 3)])
    }

    func testSparklineAreaClosesAlongTheBottom() {
        let pts = HzSparklineMath.points([0, 10], width: 106, height: 32)
        let area = HzSparklineMath.area(pts, height: 32).boundingRect
        XCTAssertEqual(area, CGRect(x: 3, y: 3, width: 100, height: 29))
        XCTAssertTrue(HzSparklineMath.area([CGPoint(x: 3, y: 3)], height: 32).isEmpty)
    }

    // MARK: Delta pill and stat

    func testDeltaDirectionToneAndText() {
        XCTAssertEqual(HzDeltaDirection(12.4), .up)
        XCTAssertEqual(HzDeltaDirection(-18.4), .down)
        XCTAssertEqual(HzDeltaDirection(0), .flat)
        XCTAssertEqual(HzDeltaDirection.up.tone, .success)
        XCTAssertEqual(HzDeltaDirection.down.tone, .danger)
        XCTAssertEqual(HzDeltaDirection.flat.tone, .neutral)
        XCTAssertEqual(HzDeltaDirection.up.icon, .arrowUp)
        XCTAssertEqual(HzDeltaDirection.down.icon, .arrowDown)
        XCTAssertNil(HzDeltaDirection.flat.icon)
        // The sign is the arrow; the text is the magnitude to one decimal.
        XCTAssertEqual(HzDeltaDirection.percent(-18.4), "18.4%")
        XCTAssertEqual(HzDeltaDirection.percent(4.25), "4.3%")
        XCTAssertEqual(HzDeltaDirection.percent(0), "0.0%")
    }

    func testStatSparkToneFollowsToneThenSign() {
        XCTAssertEqual(HzStat.sparkTone(tone: .warning, delta: -3), .warning)
        XCTAssertEqual(HzStat.sparkTone(tone: nil, delta: -3), .danger)
        XCTAssertEqual(HzStat.sparkTone(tone: nil, delta: 0), .success)
        XCTAssertEqual(HzStat.sparkTone(tone: nil, delta: nil), .success)
    }

    func testInsightPaging() {
        let paging = HzInsightPaging(count: 7, pageSize: 3)
        XCTAssertEqual(paging.pages, 3)
        XCTAssertEqual(paging.range(0), 0..<3)
        XCTAssertEqual(paging.range(2), 6..<7)
        XCTAssertEqual(paging.clamp(9), 2)
        XCTAssertEqual(paging.clamp(-1), 0)
        XCTAssertEqual(HzInsightPaging(count: 0, pageSize: 0).pages, 1)
        XCTAssertEqual(HzInsightPaging(count: 3, pageSize: 3).pages, 1)
    }

    // MARK: Session list

    func testSessionListStartsOnTheSelectionAndMovesWithoutWrapping() {
        var nav = HzSessionListNavigation(ids: ["s1", "s2", "s3"], selected: "s2")
        XCTAssertEqual(nav.focused, "s2")
        nav.handle(.down)
        XCTAssertEqual(nav.focused, "s3")
        nav.handle(.down)
        XCTAssertEqual(nav.focused, "s3", "Down stops at the last row")
        nav.handle(.home)
        XCTAssertEqual(nav.focused, "s1")
        nav.handle(.up)
        XCTAssertEqual(nav.focused, "s1", "Up stops at the first row")
        nav.handle(.end)
        XCTAssertEqual(nav.focused, "s3")
        XCTAssertEqual(nav.selected, "s2", "moving focus does not select")
        XCTAssertEqual(nav.handle(.select), "s3")
        XCTAssertEqual(nav.selected, "s3")
    }

    func testSessionListClickSelectsAndFocuses() {
        var nav = HzSessionListNavigation(ids: ["s1", "s2"], selected: nil)
        XCTAssertEqual(nav.focused, "s1", "without a selection focus starts on the first row")
        XCTAssertEqual(nav.click("s2"), "s2")
        XCTAssertEqual(nav.focused, "s2")
        XCTAssertEqual(nav.selected, "s2")
        XCTAssertNil(nav.click("missing"))
        XCTAssertNil(HzSessionListNavigation(ids: [], selected: nil).tabStop)
    }

    func testSessionDotsFollowTheAgentState() {
        XCTAssertEqual(HzAgentState.acting.sessionDot, .ai)
        XCTAssertEqual(HzAgentState.thinking.sessionDot, .ai)
        XCTAssertEqual(HzAgentState.waiting.sessionDot, .warning)
        XCTAssertEqual(HzAgentState.error.sessionDot, .error)
        XCTAssertEqual(HzAgentState.done.sessionDot, .success)
        XCTAssertEqual(HzAgentState.idle.sessionDot, .idle)
    }

    // MARK: Workflow graph

    private let flowNodes = [
        HzFlowNode("t", label: "Nightly schedule", kind: .trigger, status: .done),
        HzFlowNode("c", label: "Any failures?", kind: .condition, status: .done),
        HzFlowNode("a", label: "Triage agent", kind: .agent, status: .running),
        HzFlowNode("o", label: "Post summary", kind: .output),
    ]
    private let flowEdges = [
        HzFlowEdge(from: "t", to: "c"), HzFlowEdge(from: "c", to: "a", label: "yes"),
        HzFlowEdge(from: "c", to: "o", label: "no"),
    ]

    func testHorizontalLayoutRanksAndCentresNodes() {
        let layout = HzWorkflowLayout(nodes: flowNodes, edges: flowEdges, direction: .horizontal)
        XCTAssertEqual(layout.rows, [["t"], ["c"], ["a", "o"]])
        // Ranks 212 + 80 apart from the 28 pad; the two-node rank spans 64 + 28 + 64, single nodes centre on it.
        XCTAssertEqual(layout.placed["t"]?.origin, CGPoint(x: 28, y: 74))
        XCTAssertEqual(layout.placed["c"]?.origin, CGPoint(x: 320, y: 74))
        XCTAssertEqual(layout.placed["a"]?.origin, CGPoint(x: 612, y: 28))
        XCTAssertEqual(layout.placed["o"]?.origin, CGPoint(x: 612, y: 120))
        XCTAssertEqual(layout.size, CGSize(width: 852, height: 212))
    }

    func testHorizontalEdgesAreElbowsWithLabelsByTheTarget() {
        let layout = HzWorkflowLayout(nodes: flowNodes, edges: flowEdges, direction: .horizontal)
        XCTAssertEqual(layout.edges.map(\.points), [
            [CGPoint(x: 240, y: 106), CGPoint(x: 320, y: 106)],
            [CGPoint(x: 532, y: 106), CGPoint(x: 572, y: 106), CGPoint(x: 572, y: 60), CGPoint(x: 612, y: 60)],
            [CGPoint(x: 532, y: 106), CGPoint(x: 572, y: 106), CGPoint(x: 572, y: 152), CGPoint(x: 612, y: 152)],
        ])
        XCTAssertEqual(layout.edges.map(\.label), [nil, CGPoint(x: 592, y: 60), CGPoint(x: 592, y: 152)])
        XCTAssertEqual(layout.next["c"], ["a", "o"])
        XCTAssertEqual(layout.prev["a"], ["c"])
    }

    func testVerticalLayoutCyclesAndSkippedRanks() {
        // a → b → c, a → c skips a rank (a lane beside the graph), c → a closes a cycle (dropped from ranking).
        let nodes = ["a", "b", "c"].map { HzFlowNode($0, label: $0) }
        let edges = [HzFlowEdge(from: "a", to: "b"), HzFlowEdge(from: "b", to: "c"), HzFlowEdge(from: "a", to: "c"),
                     HzFlowEdge(from: "c", to: "a"), HzFlowEdge(from: "a", to: "missing")]
        let layout = HzWorkflowLayout(nodes: nodes, edges: edges, direction: .vertical)
        XCTAssertEqual(layout.rows, [["a"], ["b"], ["c"]])
        XCTAssertEqual(layout.edges.count, 4, "edges to unknown nodes are dropped")
        // Two lane edges (a → c skips, c → a runs back): the flow axis starts half a gap + label room further in.
        let u0: CGFloat = 28 + 30 + 12
        XCTAssertEqual(layout.placed["a"]?.origin, CGPoint(x: 28, y: u0))
        XCTAssertEqual(layout.placed["c"]?.origin.y, u0 + 2 * (64 + 60))
        let lane = layout.edges[2].points
        XCTAssertEqual(lane.count, 6)
        let laneBase: CGFloat = 28 + 212 + 18
        XCTAssertEqual(lane[2].x, laneBase, "the first lane runs 18 beside the widest rank")
        XCTAssertEqual(layout.edges[3].points[2].x, laneBase + 10, "the next lane 10 further out")
        let width: CGFloat = laneBase + 28 + 20
        XCTAssertEqual(layout.size.width, width, "pad, widest rank, lane gap, two lanes, pad")
    }

    func testRoundedPathCurvesInteriorCorners() {
        let path = HzWorkflowLayout.roundedPath([CGPoint(x: 0, y: 0), CGPoint(x: 40, y: 0), CGPoint(x: 40, y: 40)])
        XCTAssertEqual(path.boundingRect, CGRect(x: 0, y: 0, width: 40, height: 40))
        XCTAssertTrue(path.contains(CGPoint(x: 36, y: 3)))
        XCTAssertFalse(path.contains(CGPoint(x: 39.5, y: 0.5)), "the corner is cut by the curve")
        XCTAssertTrue(HzWorkflowLayout.roundedPath([CGPoint(x: 1, y: 1), CGPoint(x: 1, y: 1)]).isEmpty)
    }

    func testGraphArrowKeysFollowTheFlow() {
        let layout = HzWorkflowLayout(nodes: flowNodes, edges: flowEdges, direction: .horizontal)
        XCTAssertEqual(HzWorkflowLayout.Move(key: .rightArrow, direction: .horizontal), .ahead)
        XCTAssertEqual(HzWorkflowLayout.Move(key: .downArrow, direction: .horizontal), .after)
        XCTAssertEqual(HzWorkflowLayout.Move(key: .downArrow, direction: .vertical), .ahead)
        XCTAssertNil(HzWorkflowLayout.Move(key: .space, direction: .vertical))
        XCTAssertEqual(layout.target(from: "t", .ahead), "c")
        XCTAssertEqual(layout.target(from: "c", .ahead), "a", "the first follower")
        XCTAssertEqual(layout.target(from: "a", .after), "o")
        XCTAssertNil(layout.target(from: "o", .after))
        XCTAssertEqual(layout.target(from: "o", .before), "a")
        XCTAssertEqual(layout.target(from: "o", .back), "c")
        XCTAssertNil(layout.target(from: "t", .back))
        XCTAssertNil(layout.target(from: "a", .ahead), "no rank after the last")
    }

    // MARK: Toasts

    func testToastQueuePushReplaceDismissRemove() {
        var queue = HzToastQueue()
        let first = queue.push(HzToastOptions("One"))
        let second = queue.push(HzToastOptions("Two"))
        XCTAssertNotEqual(first, second)
        XCTAssertEqual(queue.push(HzToastOptions("Fixed", id: "x")), "x")
        queue.push(HzToastOptions("Fixed again", id: "x"))
        XCTAssertEqual(queue.entries.map(\.id), [first, second, "x"], "reusing an id replaces in place")
        XCTAssertEqual(queue.entries.last?.revision, 1)
        XCTAssertEqual(queue.entries.last?.options.title, "Fixed again")

        queue.dismiss(first)
        XCTAssertTrue(queue.entries[0].leaving, "a dismissed toast fades out first")
        XCTAssertFalse(queue.isAlive(first))
        queue.remove(first)
        XCTAssertEqual(queue.entries.map(\.id), [second, "x"])
        queue.dismiss(nil, animated: false)
        XCTAssertTrue(queue.entries.isEmpty, "without a toaster dismissal removes at once")
    }

    func testToastQueueCapsAndTrims() {
        var queue = HzToastQueue()
        for i in 0..<25 { queue.push(HzToastOptions("t\(i)", id: "t\(i)")) }
        XCTAssertEqual(queue.entries.count, HzToastQueue.cap)
        XCTAssertEqual(queue.entries.first?.id, "t5", "the oldest go first")
        queue.trim(to: 5)
        XCTAssertEqual(queue.entries.map(\.id), ["t20", "t21", "t22", "t23", "t24"])
        queue.dismiss("t20")
        queue.dropLeaving()
        XCTAssertEqual(queue.entries.count, 4)
    }

    func testToastClockTimesOutPausesAndResets() {
        let t0 = Date(timeIntervalSinceReferenceDate: 1000)
        var clock = HzToastClock(duration: 5)
        clock.start(at: t0)
        XCTAssertEqual(clock.deadline, t0.addingTimeInterval(5))
        // Hovered after 2s: the clock stops with 3s left; focus keeps it paused after the pointer leaves.
        clock.setHovered(true, at: t0.addingTimeInterval(2))
        XCTAssertNil(clock.deadline)
        XCTAssertEqual(clock.remaining, 3)
        clock.setFocused(true, at: t0.addingTimeInterval(3))
        clock.setHovered(false, at: t0.addingTimeInterval(4))
        XCTAssertTrue(clock.isPaused)
        XCTAssertNil(clock.deadline)
        clock.setFocused(false, at: t0.addingTimeInterval(10))
        XCTAssertEqual(clock.deadline, t0.addingTimeInterval(13), "resumes with what was left")
        clock.reset(duration: 5, at: t0.addingTimeInterval(11))
        XCTAssertEqual(clock.deadline, t0.addingTimeInterval(16), "a new revision restarts the full duration")
        clock.reset(duration: 8, at: t0.addingTimeInterval(12))
        XCTAssertEqual(clock.deadline, t0.addingTimeInterval(20), "with the new revision's duration")

        var sticky = HzToastClock(duration: nil)
        sticky.start(at: t0)
        XCTAssertNil(sticky.deadline, "a toast without a duration stays until dismissed")
    }

    func testToastPausesWhileKeyboardFocusIsOnItsDismissButton() {
        let t0 = Date(timeIntervalSinceReferenceDate: 1000)
        var clock = HzToastClock(duration: 5)
        clock.start(at: t0)
        // Tab lands on this toast's dismiss button: the toast's subtree publishes its id as the focused toast.
        clock.focusWithin("toast-a", id: "toast-a", at: t0.addingTimeInterval(1))
        XCTAssertTrue(clock.isPaused)
        XCTAssertNil(clock.deadline)
        XCTAssertEqual(clock.remaining, 4)
        // Focus inside another toast does not hold this one.
        clock.focusWithin("toast-b", id: "toast-a", at: t0.addingTimeInterval(3))
        XCTAssertEqual(clock.deadline, t0.addingTimeInterval(7), "focus left: it resumes with what was left")
        clock.focusWithin("toast-a", id: "toast-a", at: t0.addingTimeInterval(4))
        clock.reset(duration: 5, at: t0.addingTimeInterval(5))
        XCTAssertNil(clock.deadline, "a replaced toast stays paused while focused")
        clock.focusWithin(nil, id: "toast-a", at: t0.addingTimeInterval(6))
        XCTAssertEqual(clock.deadline, t0.addingTimeInterval(11))
    }

    private var windows: [NSWindow] = []

    override func tearDown() {
        windows.forEach { $0.close() }
        windows = []
    }

    private func settle(_ seconds: TimeInterval) {
        RunLoop.main.run(until: Date().addingTimeInterval(seconds))
    }

    /// The live path: a toaster in a window, Tab focus on the dismiss button. macOS gives buttons keyboard focus
    /// only with keyboard navigation on (System Settings › Keyboard), so the test needs it.
    func testFocusedDismissButtonHoldsTheToastInALiveToaster() throws {
        try XCTSkipUnless(NSApplication.shared.isFullKeyboardAccessEnabled,
                          "buttons take keyboard focus only with keyboard navigation on")
        let store = HzToastStore()
        let scope = HzFocusScope()
        let size = CGSize(width: 480, height: 200)
        let view = NSHostingView(rootView: HzToaster(store: store, position: .bottomLeft)
            .hzFocusScope(scope).frame(width: size.width, height: size.height).hzDesktopTheme(.light))
        let window = NSWindow(contentRect: NSRect(origin: .zero, size: size), styleMask: [.titled],
                              backing: .buffered, defer: false)
        window.isReleasedWhenClosed = false
        window.contentView = view
        window.makeKeyAndOrderFront(nil)
        windows.append(window)
        settle(0.2)

        store.ai("Apollo finished", duration: 0.8, id: "held")
        settle(0.2)
        scope.focusFirst() // Tab onto the toast's dismiss button
        settle(1.2)
        XCTAssertEqual(store.entries.map(\.id), ["held"], "focus inside the toast pauses its clock")
        XCTAssertFalse(store.entries.first?.leaving ?? true)

        window.makeFirstResponder(nil) // focus leaves the toast
        settle(1.4)
        XCTAssertTrue(store.entries.isEmpty, "with focus gone it runs out and fades away")
    }

    func testToastStoreDismissesAtOnceWithoutAToaster() {
        let store = HzToastStore()
        let id = store.ai("Apollo finished", description: "12 files changed.", duration: nil, id: "dashboard-ai")
        XCTAssertEqual(id, "dashboard-ai")
        XCTAssertEqual(store.entries.first?.options.tone, .ai)
        XCTAssertEqual(store.entries.first?.options.resolvedIcon, .sparkles)
        store.dismiss(id)
        XCTAssertTrue(store.entries.isEmpty)

        store.mounted = 1
        store.success("Saved")
        store.dismiss()
        XCTAssertEqual(store.entries.map(\.leaving), [true], "with a toaster it fades out first")
        store.remove(store.entries[0].id)
        XCTAssertTrue(store.entries.isEmpty)
    }

    func testToastPromiseSwapsTheLoadingToast() async throws {
        let store = HzToastStore()
        let value = await store.promise({ 42 }, loading: "Saving", success: "Saved", error: "Failed")
        XCTAssertEqual(value, 42)
        XCTAssertEqual(store.entries.map(\.options.title), ["Saved"])
        XCTAssertEqual(store.entries.first?.options.tone, .success)
        XCTAssertEqual(store.entries.first?.revision, 1)

        struct Boom: Error {}
        do {
            _ = try await store.promise({ () async throws -> Int in throw Boom() }, loading: "Saving",
                                        success: "Saved", error: "Failed")
            XCTFail("the error is rethrown")
        } catch {
            XCTAssertEqual(store.entries.last?.options.title, "Failed")
            XCTAssertEqual(store.entries.last?.options.tone, .danger)
        }
    }

    // MARK: Search field and command palette

    func testSearchFieldShortcutShowsOnlyWhileEmptyAndIdle() {
        XCTAssertTrue(HzSearchFieldLogic.showsShortcut(text: "", loading: false, shortcut: ["⌘", "K"]))
        XCTAssertFalse(HzSearchFieldLogic.showsShortcut(text: "r", loading: false, shortcut: ["⌘", "K"]))
        XCTAssertFalse(HzSearchFieldLogic.showsShortcut(text: "", loading: true, shortcut: ["⌘", "K"]))
        XCTAssertFalse(HzSearchFieldLogic.showsShortcut(text: "", loading: false, shortcut: []))
    }

    func testReadOnlySearchFieldOpensOnClickReturnAndTyping() {
        XCTAssertEqual(HzSearchFieldLogic.clickQuery, "")
        XCTAssertEqual(HzSearchFieldLogic.openQuery(for: "\r", isReturn: true, modifiers: []), "")
        XCTAssertEqual(HzSearchFieldLogic.openQuery(for: "r", isReturn: false, modifiers: []), "r")
        XCTAssertEqual(HzSearchFieldLogic.openQuery(for: "R", isReturn: false, modifiers: .shift), "R")
        XCTAssertNil(HzSearchFieldLogic.openQuery(for: " ", isReturn: false, modifiers: []), "Space does not open")
        XCTAssertNil(HzSearchFieldLogic.openQuery(for: "k", isReturn: false, modifiers: .command), "⌘K is the hotkey")
        XCTAssertNil(HzSearchFieldLogic.openQuery(for: "\u{1B}", isReturn: false, modifiers: []), "Escape")
        XCTAssertNil(HzSearchFieldLogic.openQuery(for: "\u{F700}", isReturn: false, modifiers: []), "an arrow key")
        XCTAssertNil(HzSearchFieldLogic.openQuery(for: "\t", isReturn: false, modifiers: []), "Tab moves focus")
    }

    func testTypingIntoTheSearchFieldFiltersThePalette() {
        // The dashboard opens the palette with the typed character as its query.
        let query = HzSearchFieldLogic.openQuery(for: "r", isReturn: false, modifiers: []) ?? "-"
        var model = HzCommandPaletteModel(items: HzCommandItem.defaults, tabs: HzCommandItem.defaultTabs,
                                          query: query)
        XCTAssertTrue(model.flat.allSatisfy { $0.item.label.lowercased().contains("r") })
        model.setQuery("rate")
        XCTAssertEqual(model.sections.map(\.group), ["Files", "Symbols"])
        XCTAssertEqual(Set(model.flat.map(\.item.id)), ["f2", "f7", "s2", "s3"])
        XCTAssertEqual(model.sections[0].rows.first?.item.label, "RateTable.kt", "the best match leads its group")
        XCTAssertEqual(model.flat[0].ranges, [0..<4])
        XCTAssertEqual(model.active, 0, "the first row is active after every change")
        model.setQuery("zzz")
        XCTAssertTrue(model.flat.isEmpty)
        XCTAssertNil(model.activeItem)
    }

    func testPaletteTabsFilterAndCycle() {
        var model = HzCommandPaletteModel(items: HzCommandItem.defaults, tabs: HzCommandItem.defaultTabs)
        XCTAssertEqual(model.flat.count, 20)
        XCTAssertEqual(model.sections.map(\.rows.count), [7, 6, 7])
        XCTAssertTrue(model.cycleTab(forward: true))
        XCTAssertEqual(model.tab, "Files")
        XCTAssertEqual(model.flat.count, 7)
        model.cycleTab(forward: false)
        model.cycleTab(forward: false)
        XCTAssertEqual(model.tab, "Actions", "Shift-Tab wraps to the last tab")
        XCTAssertEqual(model.flat.map(\.item.id).first, "a1")
        var single = HzCommandPaletteModel(items: HzCommandItem.defaults, tabs: [])
        XCTAssertFalse(single.cycleTab(forward: true), "no tabs: Tab is not taken")
    }

    func testPaletteArrowsWrap() {
        var model = HzCommandPaletteModel(items: HzCommandItem.defaults, tabs: HzCommandItem.defaultTabs,
                                          query: "ledger")
        XCTAssertEqual(Set(model.flat.map(\.item.label)), ["ledger.ts", "parseLedger", "LedgerEntry"])
        let count = model.flat.count
        XCTAssertGreaterThan(count, 1)
        model.move(by: -1)
        XCTAssertEqual(model.active, count - 1, "Up from the first row wraps to the last")
        model.move(by: 1)
        XCTAssertEqual(model.active, 0)
        model.setActive(1)
        XCTAssertEqual(model.activeItem?.id, model.flat[1].item.id)
    }

    // MARK: Formats

    func testTokenFormats() {
        XCTAssertEqual(HzTokenFormat.tokens(1_240_000), "1.24M")
        XCTAssertEqual(HzTokenFormat.tokens(182_000), "182k")
        XCTAssertEqual(HzTokenFormat.tokens(1_500), "1.5k")
        XCTAssertEqual(HzTokenFormat.tokens(640), "640")
        XCTAssertEqual(HzTokenFormat.money(18.42, currency: "USD"), "$18.42")
        XCTAssertEqual(HzTokenFormat.money(3, currency: "XYZ"), "XYZ 3.00")
        XCTAssertEqual(HzTokenUsage.budgetRatio(cost: 40, budget: 50), 0.8)
        XCTAssertEqual(HzTokenUsage.budgetRatio(cost: 40, budget: 0), 0)
        XCTAssertEqual(HzTokenUsage.budgetCaption(cost: 0.63, budget: 2, currency: "USD")?.label, "Budget $2.00")
        XCTAssertEqual(HzTokenUsage.budgetCaption(cost: 0.63, budget: 2, currency: "USD")?.percent, "32%")
        XCTAssertEqual(HzTokenUsage.budgetCaption(cost: 75, budget: 50, currency: "USD")?.percent, "100%")
        XCTAssertNil(HzTokenUsage.budgetCaption(cost: 40, budget: 0, currency: "USD"))
    }
}
