import AppKit
@testable import HorizonDesktop
import SwiftUI
import XCTest

/// Behaviour of the chat components: Markdown parsing and inline layout, the thought trace's header and collapse,
/// tool-run counts and opening, code block copy, the streaming caret, thread scroll rules.
@MainActor
final class DesktopChatTests: DesktopAuditTestCase {
    // MARK: Markdown

    func testMarkdownBlocksOfTheDemoAnswer() {
        let blocks = HzMarkdownParser.blocks(HzChatMessageData.demoAnswer)
        XCTAssertEqual(blocks.count, 5)
        guard blocks.count == 5 else { return }
        if case .paragraph(let text) = blocks[0] {
            XCTAssertTrue(text.hasPrefix("I moved the rate handling"))
            XCTAssertTrue(text.hasSuffix("falling back to 1.0."), "the two source lines join with a space")
        } else { XCTFail("paragraph first: \(blocks[0])") }
        XCTAssertEqual(blocks[1], .heading(level: 3, text: "What changed"))
        if case .bulletList(let items) = blocks[2] {
            XCTAssertEqual(items.count, 3)
            XCTAssertEqual(items[2], "Added a test for the missing-rate path")
        } else { XCTFail("list third: \(blocks[2])") }
        if case .code(let language, let code) = blocks[3] {
            XCTAssertEqual(language, "kotlin")
            XCTAssertEqual(code.components(separatedBy: "\n").count, 5)
            XCTAssertTrue(code.hasPrefix("fun post(invoice: Invoice): Receipt {"))
        } else { XCTFail("code fourth: \(blocks[3])") }
        XCTAssertEqual(blocks[4], .table(head: ["File", "Change"], align: [.left, .left],
                                         rows: [["InvoiceService.kt", "use RateTable"],
                                                ["InvoiceServiceTest.kt", "missing-rate test"]]))
    }

    func testMarkdownOtherBlocks() {
        let source = "1. one\n2) two\n\n> quoted\n> more\n\n# Title\n\n```\nopen fence runs to the end"
        XCTAssertEqual(HzMarkdownParser.blocks(source), [
            .orderedList(["one", "two"]), .quote("quoted more"), .heading(level: 1, text: "Title"),
            .code(language: "", code: "open fence runs to the end"),
        ])
        XCTAssertEqual(HzMarkdownParser.blocks("a | b\n|:---:|---:|\n1 | 2"),
                       [.table(head: ["a", "b"], align: [.center, .right], rows: [["1", "2"]])])
        XCTAssertEqual(HzMarkdownParser.cells(#"| a \| b | `c|d` |"#), ["a | b", "`c|d`"])
        XCTAssertEqual(HzMarkdownParser.blocks("\n\n"), [])
    }

    func testMarkdownInlineSpans() {
        XCTAssertEqual(HzMarkdownParser.spans("in **InvoiceService.kt** onto `RateTable`."), [
            .text("in "), .strong([.text("InvoiceService.kt")]), .text(" onto "), .code("RateTable"), .text("."),
        ])
        XCTAssertEqual(HzMarkdownParser.spans("*soft* and ***both***"),
                       [.emphasis([.text("soft")]), .text(" and "), .strong([.emphasis([.text("both")])])])
        XCTAssertEqual(HzMarkdownParser.spans("**bold `code` inside**"),
                       [.strong([.text("bold "), .code("code"), .text(" inside")])])
        XCTAssertEqual(HzMarkdownParser.spans("see [docs](https://example.com/a_(b))"),
                       [.text("see "), .link(label: "docs", url: "https://example.com/a_(b)")])
        XCTAssertEqual(HzMarkdownParser.spans("[x](javascript:alert(1))"), [.text("x")], "unsafe links stay text")
        XCTAssertEqual(HzMarkdownParser.spans("2 * 3 * 4"), [.text("2 * 3 * 4")], "a lone star is text")
    }

    func testSafeURLsAndLanguages() {
        XCTAssertTrue(HzMarkdownParser.isSafeURL("https://a.b"))
        XCTAssertTrue(HzMarkdownParser.isSafeURL("mailto:a@b.c"))
        XCTAssertTrue(HzMarkdownParser.isSafeURL("docs/readme.md"))
        XCTAssertFalse(HzMarkdownParser.isSafeURL(" javascript:x"))
        XCTAssertFalse(HzMarkdownParser.isSafeURL("//evil.host"))
        XCTAssertFalse(HzMarkdownParser.isSafeURL("data:text/html,x"))
        XCTAssertFalse(HzMarkdownParser.isSafeURL(nil))
        XCTAssertEqual(HzMarkdownParser.language("KT"), "kotlin")
        XCTAssertEqual(HzMarkdownParser.language("zsh"), "bash")
        XCTAssertEqual(HzMarkdownParser.language("cobol"), "plain")
        XCTAssertEqual(HzCodeBlockLogic.label("plain"), "text")
        XCTAssertEqual(HzCodeBlockLogic.label("kotlin"), "kotlin")
        XCTAssertEqual(HzCodeBlockLogic.language(nil, variant: .diff), "diff")
    }

    func testStreamingHidesDanglingOpeners() {
        XCTAssertEqual(HzMarkdownParser.hideDangling("Next: throw `Missing"), "Next: throw Missing")
        XCTAssertEqual(HzMarkdownParser.hideDangling("a\n- **bold"), "a\n- bold")
        XCTAssertEqual(HzMarkdownParser.hideDangling("*em"), "em")
        XCTAssertEqual(HzMarkdownParser.hideDangling("```kotlin\nval a = `x"), "```kotlin\nval a = `x",
                       "inside an open fence everything is literal")
        XCTAssertEqual(HzMarkdownParser.hideDangling("done **here**"), "done **here**")
    }

    func testInlineAtomsAndLineBreaking() {
        let metrics = HzInlineMetrics(style: HzDesktopTextStyle(HzDesktopTokens.Typography.md))
        let atoms = metrics.atoms(HzMarkdownParser.spans("onto `RateTable`. now"), caret: false)
        XCTAssertEqual(atoms.map { $0.segments.map(\.text) }, [["onto"], ["RateTable", "."], ["now", ""]],
                       "punctuation sticks to the code span; the caret to the last word")
        XCTAssertEqual(atoms[0].spaceBefore, 0)
        XCTAssertGreaterThan(atoms[1].spaceBefore, 0)
        XCTAssertEqual(atoms[1].segments[0].width,
                       metrics.code.width(of: "RateTable") + 2 * HzInlineMetrics.codePadding, accuracy: 0.01)
        let lines = HzInlineLines.arrange([(30, 0), (30, 4), (30, 4)], width: 70)
        XCTAssertEqual(lines.map { $0.items.map(\.index) }, [[0, 1], [2]])
        XCTAssertEqual(lines[0].width, 64)
        XCTAssertEqual(lines[1].items[0].x, 0, "the space before a line's first word is dropped")
        XCTAssertEqual(HzInlineLines.arrange([(100, 0)], width: 40).count, 1, "an over-long word sits alone")
    }

    // MARK: Caret

    func testStreamingCaretOnAndOff() {
        XCTAssertEqual(HzStreamedAnswer.caret(content: "", streaming: true), true, "blinks before the first token")
        XCTAssertEqual(HzStreamedAnswer.caret(content: "Hi", streaming: true), false)
        XCTAssertNil(HzStreamedAnswer.caret(content: "Hi", streaming: false))
        XCTAssertTrue(HzCaret.isVisible(idle: false, at: 0.8))
        XCTAssertTrue(HzCaret.isVisible(idle: true, at: 0.2))
        XCTAssertFalse(HzCaret.isVisible(idle: true, at: 0.8))
        let live = auditLayout(HzStreamedAnswer("Next: throw `MissingRateException`, then run", streaming: true),
                               width: 420)
        XCTAssertNotNil(live["caret"])
        let done = auditLayout(HzStreamedAnswer("Done.", streaming: false), width: 420)
        XCTAssertNil(done["caret"])
        let afterCode = auditLayout(HzStreamedAnswer("```kotlin\nval a = 1\n```", streaming: true), width: 420)
        if let caret = afterCode["caret"]?.frame, let block = afterCode["codeblock"]?.frame {
            XCTAssertEqual(caret.minY - block.maxY, 12, accuracy: 0.5, "a caret after a code block takes a line")
        } else { XCTFail("caret and code block expected: \(afterCode.keys.sorted())") }
    }

    // MARK: Thought trace

    func testThoughtTraceLabelAndElapsed() {
        let done = HzThoughtTraceData(steps: [HzThoughtStep("a", label: "A", status: .done)], elapsedMs: 8000)
        XCTAssertTrue(HzThoughtTraceLogic.isSettled(done))
        XCTAssertEqual(HzThoughtTraceLogic.label(done), "Thought for 8s")
        var busy = done
        busy.steps.append(HzThoughtStep("b", label: "B", status: .active))
        XCTAssertEqual(HzThoughtTraceLogic.label(busy), "Thinking…")
        XCTAssertEqual(HzThoughtTraceLogic.label(HzThoughtTraceData(steps: [])), "Thought")
        XCTAssertEqual(HzThoughtTraceLogic.label(HzThoughtTraceData(variant: .reasoning)), "Thinking…")
        XCTAssertEqual(HzThoughtTraceLogic.label(HzThoughtTraceData(variant: .reasoning, elapsedMs: 400)),
                       "Thought for 1s", "at least a second")
        XCTAssertEqual(HzThoughtTraceLogic.formatElapsed(65_000), "1m 5s")
        XCTAssertEqual(HzThoughtTraceLogic.formatElapsed(6_000), "6s")
    }

    func testThoughtTraceCollapseHidesTheSteps() {
        let steps = [HzThoughtStep("a", label: "Reading InvoiceService.kt", status: .done)]
        let open = auditLayout(HzThoughtTrace(steps: steps, elapsedMs: 6000), width: 400)
        XCTAssertNotNil(open["thought.steps"])
        let collapsed = auditLayout(HzThoughtTrace(steps: steps, elapsedMs: 6000, defaultCollapsed: true), width: 400)
        XCTAssertNil(collapsed["thought.steps"])
        XCTAssertEqual(collapsed["thought"]?.frame.height, 28, "only the header")
        XCTAssertTrue(HzThoughtTraceLogic.showsBody(.reasoning, collapsed: true), "reasoning stays, clamped")
        XCTAssertFalse(HzThoughtTraceLogic.showsBody(.search, collapsed: true))
    }

    func testThoughtTraceFollowsItsCollapsedBinding() {
        let steps = [HzThoughtStep("a", label: "A", status: .done)]
        XCTAssertNil(auditLayout(HzThoughtTrace(steps: steps, collapsed: .constant(true)), width: 400)["thought.steps"])
        XCTAssertNotNil(auditLayout(HzThoughtTrace(steps: steps, collapsed: .constant(false),
                                                   defaultCollapsed: true), width: 400)["thought.steps"],
                        "a binding wins over the default")
    }

    // MARK: Tool runs

    func testToolRunGroupCountsAndDefaultOpen() {
        let calls = [
            HzToolRunData(id: "r", tool: "web", status: .running),
            HzToolRunData(id: "p", tool: "search", status: .pending),
            HzToolRunData(id: "s", tool: "read_file", status: .success, durationMs: 90),
            HzToolRunData(id: "e", tool: "bash", status: .error, durationMs: 5100),
        ]
        XCTAssertEqual(HzToolRunLogic.activeCount(calls), 2)
        XCTAssertEqual(HzToolRunLogic.failedCount(calls), 1)
        XCTAssertEqual(HzToolRunLogic.groupLabel(calls), "Used 4 tools")
        XCTAssertEqual(HzToolRunLogic.groupLabel([calls[0]]), "Used 1 tool")
        XCTAssertTrue(HzToolRunLogic.groupOpensByDefault(calls))
        XCTAssertFalse(HzToolRunLogic.groupOpensByDefault(HzToolRunData.demo), "all finished: closed")
        XCTAssertEqual(HzToolRunLogic.formatDuration(90), "90ms")
        XCTAssertEqual(HzToolRunLogic.formatDuration(5100), "5.1s")
        XCTAssertEqual(HzToolRunLogic.icon("edit_file"), .edit)
        XCTAssertEqual(HzToolRunLogic.icon("mystery"), .tool)
        XCTAssertEqual(HzToolRunLogic.spoken(calls[3]), "bash, Failed, 5.1s")
        // Rendered: closed shows no rows; open (in flight) shows them.
        XCTAssertNil(auditLayout(HzToolRunGroup(HzToolRunData.demo), width: 500)["toolrun.row"])
        XCTAssertNotNil(auditLayout(HzToolRunGroup(calls), width: 500)["toolrun.row"])
    }

    func testToolRunOpensWithItsBindingOrDefault() {
        XCTAssertNotNil(auditLayout(HzToolRun(HzToolRunData.demo[1], open: .constant(true)), width: 560)["toolrun.details"])
        XCTAssertNil(auditLayout(HzToolRun(HzToolRunData.demo[1], open: .constant(false), defaultOpen: true),
                                 width: 560)["toolrun.details"], "a binding wins over the default")
        let empty = auditLayout(HzToolRun(HzToolRunData(id: "x", tool: "bash", status: .denied), defaultOpen: true),
                                width: 560)
        XCTAssertNotNil(empty["toolrun.details"], "No details.")
        XCTAssertNil(empty["codeblock"])
        let open = auditLayout(HzToolRun(HzToolRunData.demo[1], defaultOpen: true), width: 560)
        XCTAssertNotNil(open["toolrun.details"])
        XCTAssertNotNil(open["codeblock"], "the diff result")
        XCTAssertNil(auditLayout(HzToolRun(HzToolRunData.demo[1]), width: 560)["toolrun.details"])
    }

    // MARK: Code block

    func testCodeBlockCopiesToThePasteboard() {
        let board = NSPasteboard(name: NSPasteboard.Name("hz.test.\(UUID().uuidString)"))
        defer { board.releaseGlobally() }
        XCTAssertTrue(HzCodeBlockLogic.copy("val a = 1", to: board))
        XCTAssertEqual(board.string(forType: .string), "val a = 1")
        let lines = HzSyntax.highlight("a\nb", language: .kotlin)
        XCTAssertEqual(HzCodeBlockLogic.source(code: nil, lines: lines), "a\nb")
        XCTAssertEqual(HzCodeBlockLogic.rows(code: "+x\n-y", language: "diff", lines: nil).map(\.diff), [.add, .remove])
        XCTAssertEqual(HzCodeBlockLogic.rows(code: "x", language: "typescript", lines: nil).first?.text, "x",
                       "languages without a grammar are plain text")
    }

    // MARK: Thread

    func testThreadScrollRulesAndTypingRow() {
        XCTAssertTrue(HzChatThreadLogic.isNearBottom(contentHeight: 1000, offset: 590, viewport: 400))
        XCTAssertFalse(HzChatThreadLogic.isNearBottom(contentHeight: 1000, offset: 500, viewport: 400))
        XCTAssertEqual(HzChatThreadLogic.rows(HzChatMessageData.demo, typing: true).last?.id, "typing")
        XCTAssertEqual(HzChatThreadLogic.rows(HzChatMessageData.demo, typing: false).count, 2)
        XCTAssertTrue(HzChatMessageLogic.showsActions(HzChatMessageData.demo[1]))
        XCTAssertFalse(HzChatMessageLogic.showsActions(HzChatThreadLogic.typingMessage))
        XCTAssertTrue(HzChatMessageLogic.showsAnswer(HzChatThreadLogic.typingMessage), "streaming shows the caret")
    }
}
