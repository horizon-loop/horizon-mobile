import HorizonCore
import HorizonDesktop
import XCTest

/// The agent components' shared rules (HorizonCore, drawn by both kits): the Blueprint layout matches the web's
/// `layoutBlueprint` box for box on the demo diagram, and the Question / ReviewFinding rules match the web's.
final class DesktopAgentTests: XCTestCase {
    private let demo = HzAgentDemo.blueprint

    private func layout(level: String, narrow: Bool) -> HzBlueprintLayout {
        HzBlueprintLayout(nodes: demo.nodes, groups: demo.groups, edges: demo.edges, level: level, narrow: narrow,
                          margin: HzBlueprintLogic.margin(narrow: narrow))
    }

    func testWideOverviewMatchesTheWeb() {
        let l = layout(level: "", narrow: false)
        XCTAssertEqual(CGSize(width: l.width, height: l.height), CGSize(width: 794, height: 362))
        let boxes = Dictionary(uniqueKeysWithValues: l.nodes.map { ($0.vid, $0.box) })
        XCTAssertEqual(boxes["n:model"], CGRect(x: 28, y: 50, width: 124, height: 52))
        XCTAssertEqual(boxes["n:tools"], CGRect(x: 206, y: 50, width: 138, height: 52))
        XCTAssertEqual(boxes["n:data"], CGRect(x: 455, y: 254, width: 130, height: 52))
        XCTAssertEqual(l.groups.map(\.vid), ["g:host", "g:client", "g:renderer"])
        XCTAssertEqual(l.groups.first { $0.vid == "g:client" }?.box, CGRect(x: 434, y: 78, width: 344, height: 240))
        XCTAssertEqual(l.groups.first { $0.vid == "g:client" }?.count, 5)
        let back = l.edges.first { $0.key == "n:data>n:stream" }
        XCTAssertEqual(back?.points, [CGPoint(x: 455, y: 280), CGPoint(x: 275, y: 280), CGPoint(x: 275, y: 198)])
        XCTAssertEqual(back?.label?.point, CGPoint(x: 365, y: 280))
    }

    func testOpenedGroupEndsLeavingEdgesAtPorts() {
        let l = layout(level: "client", narrow: false)
        XCTAssertEqual(l.ports.map(\.label), ["from SSE stream", "to SSE stream"])
        XCTAssertEqual(l.ports.first?.box, CGRect(x: 16, y: 63, width: 128, height: 26))
        XCTAssertEqual(l.visual(of: "stream", end: .from), "p:in:stream")
        XCTAssertNil(l.visual(of: "model", end: .from))
    }

    func testNarrowOverviewClosesTopGroupsAndSplitsTwins() {
        let l = layout(level: "", narrow: true)
        XCTAssertEqual(CGSize(width: l.width, height: l.height), CGSize(width: 316, height: 330))
        XCTAssertEqual(l.groups.filter(\.collapsed).map(\.vid), ["g:host", "g:client"])
        let there = l.edges.first { $0.key == "n:stream>g:client" }, back = l.edges.first { $0.key == "g:client>n:stream" }
        XCTAssertEqual(there?.points.first?.x, 247)
        XCTAssertEqual(back?.points.first?.x, 227)
        XCTAssertEqual(Double(there?.label?.point.y ?? 0), 183.6, accuracy: 0.001)
    }

    func testFlowStatesAndFit() {
        let l = layout(level: "", narrow: false)
        let steps = demo.flows[0].steps
        let states = HzBlueprintLogic.edgeStates(l, steps: steps, index: 2)
        XCTAssertEqual(states["n:model>n:sdk"], .past)
        XCTAssertEqual(states["n:stream>n:processor"], .current)
        XCTAssertEqual(states["n:registry>n:views"], .next)
        XCTAssertEqual(HzBlueprintLogic.lit(l, step: steps[2]), ["n:stream", "n:processor"])
        XCTAssertEqual(HzBlueprintLogic.percent(HzBlueprintLogic.fit(l, viewport: CGSize(width: 784, height: 420)).zoom),
                       "99%")
        XCTAssertEqual(HzBlueprintLogic.summary(groups: 3, nodes: 8),
                       "3 groups · 8 nodes · drag to pan · ⌘ scroll to zoom · double-click a group to open it")
    }

    func testQuestionRules() {
        XCTAssertEqual(HzQuestionLogic.picking("a", in: ["more"], multiple: true), ["a"])
        XCTAssertEqual(HzQuestionLogic.picking("more", in: ["a", "b"], multiple: true), ["more"])
        XCTAssertEqual(HzQuestionLogic.picking("a", in: ["a", "b"], multiple: true), ["b"])
        XCTAssertEqual(HzQuestionLogic.typingOther("x", in: ["a"], multiple: false), ["other"])
        XCTAssertFalse(HzQuestionLogic.isReady(["other"], otherText: "  "))
        XCTAssertEqual(HzQuestionLogic.statusLine(.open, value: ["a"], multiple: false), "1 picked · not sent yet")
        XCTAssertEqual(HzQuestionLogic.statusLine(.open, value: ["a", "b"], multiple: true), "2 picked")
        XCTAssertEqual(HzQuestionLogic.answeredLine(replies: 1), "Answered · 1 reply")
        XCTAssertEqual(HzQuestionLogic.initiallyOpen(HzAgentDemo.questionOptions, value: [], multiple: false), "backoff")
        XCTAssertEqual(HzAgentDemo.questionOptions[0].footnote, "Low effort · 12 lines in `retry.ts`")
        XCTAssertEqual(HzDecisionLogic.initialValue(HzAgentDemo.decisions), "fake-clock")
        XCTAssertEqual(HzInlineCode.runs("a `b` c ``d").map(\.isCode), [false, true, false])
    }

    func testFindingRules() {
        let f = HzAgentDemo.findings[0]
        XCTAssertEqual(HzReviewFindingLogic.span(f), "43–45")
        XCTAssertEqual(HzReviewFindingLogic.found(f), "Found by Reviewer · correctness")
        XCTAssertEqual(HzReviewFindingLogic.languageTag(f.file), "ts")
        let rows = HzReviewFindingLogic.fixRows(f)
        XCTAssertEqual(rows[1].sign, .add)
        XCTAssertEqual(rows[1].newNumber, 41)
        XCTAssertNil(rows[1].oldNumber)
        XCTAssertEqual(rows[5].oldNumber, 44)
        XCTAssertEqual(HzReviewFindingLogic.othersTitle(Array(HzAgentDemo.findings.dropFirst())),
                       "4 more findings in retry.ts")
        var local = ["double-charge": HzReviewFindingLogic.LocalStatus(base: nil, status: .dismissed)]
        XCTAssertEqual(HzReviewFindingLogic.status(of: f, local: local), .dismissed)
        XCTAssertEqual(HzReviewFindingLogic.firstActive(HzAgentDemo.findings, local: local)?.id, "retry-after")
        local["double-charge"]?.base = .applying
        XCTAssertEqual(HzReviewFindingLogic.status(of: f, local: local), .open)
    }
}
