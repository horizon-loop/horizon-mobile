import AppKit
@testable import HorizonDesktop
import SwiftUI
import XCTest

/// Behaviour of the status pill, the plan checklist, the radio group's roving focus, and the code block's grammars
/// and wrapping words.
@MainActor
final class DesktopStatusPlanRadioTests: XCTestCase {
    // MARK: StatusPill

    func testStatusPillTextAndGlyphs() {
        XCTAssertEqual(HzStatusPillStatus.text(label: "Offline", detail: "4 queued"), "OFFLINE · 4 QUEUED")
        XCTAssertEqual(HzStatusPillStatus.text(label: "Synced", detail: nil), "SYNCED")
        XCTAssertEqual(HzStatusPillStatus.syncing.icon, .synced)
        XCTAssertEqual(HzStatusPillStatus.ai.icon, .sparkles)
        XCTAssertEqual(HzStatusPillStatus.idle.icon, .circle)
    }

    // MARK: PlanChecklist

    private let plan = [
        HzPlanItem("a", "Read", status: .done),
        HzPlanItem("b", "Drop", status: .skipped),
        HzPlanItem("c", "Update", status: .active, children: [HzPlanItem("c1", "One", status: .done)]),
        HzPlanItem("d", "Run", status: .failed),
        HzPlanItem("e", "Summarise"),
    ]

    func testPlanCountsDoneAndSkippedTopLevelSteps() {
        XCTAssertEqual(HzPlanChecklistLogic.resolved(plan), 2)
        XCTAssertEqual(HzPlanChecklistLogic.count(plan), "2 of 5")
        XCTAssertTrue(HzPlanChecklistLogic.isLive(plan))
        XCTAssertFalse(HzPlanChecklistLogic.isLive(plan.filter { $0.status != .active }))
        XCTAssertEqual(HzPlanChecklistLogic.spoken(plan[2]), "In progress: Update")
    }

    func testPlanToggleReportsTheStepID() {
        var toggled: [String] = []
        let view = HzPlanChecklist(plan, title: "Plan", variant: .capsules) { toggled.append($0) }
        view.onToggle?("d")
        XCTAssertEqual(toggled, ["d"])
    }

    // MARK: RadioGroup

    func testRadioArrowsMoveEitherWayAndReportTheMove() {
        let group = HzRovingFocus(axis: .vertical, loops: true, allArrows: true)
        group.register("merge", position: 0)
        group.register("rebase", position: 20)
        group.register("squash", position: 40)
        var moved: [AnyHashable] = []
        group.onMove = { moved.append($0) }
        XCTAssertEqual(group.step(for: .rightArrow), 1)
        XCTAssertEqual(group.step(for: .downArrow), 1)
        XCTAssertEqual(group.step(for: .leftArrow), -1)
        XCTAssertEqual(group.step(for: .upArrow), -1)
        group.move(from: "merge", by: -1)
        XCTAssertEqual(moved, ["squash"], "arrows wrap and the group hears where focus went")
        XCTAssertEqual(group.tabStop, "squash")
    }

    func testRadioTabStopIsTheCheckedRadio() {
        let group = HzRovingFocus(axis: .vertical, allArrows: true)
        group.prefer("rebase")
        group.register("merge", position: 0)
        group.register("rebase", position: 20)
        XCTAssertEqual(group.tabStop, "rebase")
        group.prefer("merge")
        XCTAssertEqual(group.tabStop, "merge")
    }

    func testOneAxisGroupsIgnoreTheOtherArrows() {
        let toolbar = HzRovingFocus(axis: .horizontal)
        XCTAssertEqual(toolbar.step(for: .rightArrow), 1)
        XCTAssertNil(toolbar.step(for: .downArrow))
    }

    // MARK: Code grammars and wrapping

    func testLanguageNamesAndExtensions() {
        XCTAssertEqual(HzCodeLanguage.named("sh"), .bash)
        XCTAssertEqual(HzCodeLanguage.named("kt"), .kotlin)
        XCTAssertEqual(HzCodeLanguage.named("ts"), .typescript)
        XCTAssertEqual(HzCodeLanguage.named("brainfuck"), .plain)
        XCTAssertEqual(HzCodeLanguage.of(fileName: "rates.py"), .python)
        XCTAssertEqual(HzCodeLanguage.of(fileName: "main.rs"), .rust)
        XCTAssertEqual(HzCodeLanguage.of(fileName: "App.tsx"), .tsx)
        XCTAssertEqual(HzCodeLanguage.of(fileName: "index.js"), .javascript)
    }

    func testEveryGrammarGivesItsInputBack() {
        let code = "fn main() { let x = 42; // done\n  println!(\"$HOME #{x}\"); } <App/> `t` 'c' # tail"
        for language in HzCodeLanguage.allCases {
            let lines = HzSyntax.highlight(code, language: language)
            XCTAssertEqual(lines.map(\.text).joined(separator: "\n"), code, language.rawValue)
        }
    }

    func testBashKinds() {
        let tokens = HzSyntax.highlight("echo $HOME --retries 2 a#b # note", language: .bash)[0].tokens
        func kind(_ text: String) -> HzSyntaxKind? { tokens.first { $0.text == text }?.kind }
        XCTAssertEqual(kind("echo"), .keyword)
        XCTAssertEqual(kind("$HOME"), .constant)
        XCTAssertEqual(kind("2"), .number)
        XCTAssertEqual(kind("# note"), .comment)
        XCTAssertFalse(tokens.contains { $0.kind == .comment && $0.text.hasPrefix("#b") }, "a # inside a word is not a comment")
    }

    func testWrappedCodeBreaksOnlyAtSpaces() {
        let line = HzSyntax.highlight("./build --report-dir build/reports  x", language: .bash)[0]
        let words = HzCodeBlockLogic.words(line).map { $0.map(\.text).joined() }
        XCTAssertEqual(words, ["./build", "--report-dir", "build/reports", "", "x"])
    }
}
