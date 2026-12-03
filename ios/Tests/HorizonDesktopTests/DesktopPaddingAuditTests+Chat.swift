import HorizonDesktop
import SwiftUI
import XCTest

/// Padding audits for the chat family: the user bubble, the assistant body, the code block header, the tool-run row
/// and group pill, the thought trace header and steps, the plan checklist's capsules and rows.
final class DesktopChatPaddingAuditTests: DesktopAuditTestCase {
    /// Centred both ways, no gap rule (a pill or bubble around one run of content).
    private let centred = HzPaddingRule(uniform: false, centredY: true, centredX: true, boundaryOverGap: false,
                                        concentric: false)
    /// Only "nothing pokes out" (columns whose items are start-aligned by design).
    private let contains = HzPaddingRule(uniform: false, centredY: false, centredX: false, boundaryOverGap: false,
                                         concentric: false)

    func testUserBubble() {
        let message = HzChatMessageData(id: "u", role: .user, content: "Refactor post() to use RateTable.lookup.")
        let tags = auditLayout(HzChatMessage(message), width: 420)
        assertPadding("user bubble", tags, outer: "chat.bubble", items: ["chat.bubble.text"], rule: centred)
        if let bubble = tags["chat.bubble"]?.frame, let text = tags["chat.bubble.text"]?.frame {
            XCTAssertEqual(text.minX - bubble.minX, 14, accuracy: 0.5) // web: px-3.5, the optical exception
            XCTAssertEqual(text.minY - bubble.minY, 10, accuracy: 0.5)
            XCTAssertEqual(bubble.maxX, 420, accuracy: 0.5, "right-aligned")
        }
        // A long prompt wraps at 85 % of the column.
        let long = HzChatMessageData(id: "l", role: .user, content: String(repeating: "wrap these words ", count: 12))
        let wrapped = auditLayout(HzChatMessage(long), width: 400)
        XCTAssertEqual(wrapped["chat.bubble"]?.frame.width ?? 0, 340, accuracy: 0.5)
        assertOnScale("user bubble", [10, 6], except: [14])
    }

    func testAssistantBody() {
        let message = HzChatMessageData(id: "a", role: .assistant, content: "Moved the lookup into RateTable.",
                                        createdAt: "10:42", model: "Apollo Deep")
        let tags = auditLayout(HzChatMessage(message), width: 420)
        assertPadding("assistant body", tags, outer: "chat.assistant.body", items: ["chat.header", "chat.answer"],
                      rule: contains)
        assertPadding("assistant header", tags, outer: "chat.header", items: ["chat.header.name"], rule: .row)
        XCTAssertEqual(tags["chat.header"]?.frame.height, 24)
        if let row = tags["chat.assistant"]?.frame, let body = tags["chat.assistant.body"]?.frame,
           let header = tags["chat.header"]?.frame, let answer = tags["chat.answer"]?.frame {
            XCTAssertEqual(body.minX - row.minX, 24 + 12, accuracy: 0.5, "avatar, then 12")
            XCTAssertEqual(answer.minY - header.maxY, 8, accuracy: 0.5)
        }
        assertOnScale("assistant", [12, 8, 2])
    }

    func testCodeBlockHeader() {
        for filename in [nil, "RateTable.kt"] {
            let tags = auditLayout(HzCodeBlock(code: "val a = 1", language: "kotlin", filename: filename), width: 480)
            let lead = filename == nil ? "codeblock.header.language" : "codeblock.header.icon"
            assertPadding("code block header \(filename ?? "")", tags, outer: "codeblock.header",
                          items: [lead, "codeblock.header.copy"], rule: .row)
            if let header = tags["codeblock.header"]?.frame, let first = tags[lead]?.frame,
               let copy = tags["codeblock.header.copy"]?.frame {
                XCTAssertEqual(header.height, 32)
                XCTAssertEqual(first.minX - header.minX, 12, accuracy: 0.5)
                XCTAssertEqual(header.maxX - copy.maxX, 6, accuracy: 0.5)
            }
            if let block = tags["codeblock"]?.frame {
                XCTAssertEqual(block.height, 32 + 20 + 2 * 10, accuracy: 0.5, "header, one row, 10 above and below")
            }
        }
        assertOnScale("code block", [12, 6, 8, 10])
    }

    func testToolRunRowAndGroupPill() {
        let tags = auditLayout(HzToolRun(HzToolRunData(id: "s", tool: "read_file", title: "Read RateTable.kt",
                                                       status: .success, durationMs: 90)), width: 576)
        assertPadding("tool run row", tags, outer: "toolrun.row",
                      items: ["toolrun.icon", "toolrun.title", "toolrun.chevron"], rule: centred)
        XCTAssertEqual(tags["toolrun.row"]?.frame.height, 36)
        if let row = tags["toolrun.row"]?.frame, let icon = tags["toolrun.icon"]?.frame {
            XCTAssertEqual(icon.minX - row.minX, 10, accuracy: 0.5)
        }
        let group = auditLayout(HzToolRunGroup(HzToolRunData.demo, defaultOpen: false))
        assertPadding("tool group pill", group, outer: "toolgroup.trigger",
                      items: ["toolgroup.icon", "toolgroup.chevron"], rule: .row)
        if let pill = group["toolgroup.trigger"]?.frame, let icon = group["toolgroup.icon"]?.frame,
           let chevron = group["toolgroup.chevron"]?.frame {
            XCTAssertEqual(pill.height, 28)
            XCTAssertEqual(icon.minX - pill.minX, 10, accuracy: 0.5)
            XCTAssertEqual(pill.maxX - chevron.maxX, 8, accuracy: 0.5)
        }
        let open = auditLayout(HzToolRun(HzToolRunData.demo[1], defaultOpen: true), width: 576)
        if let details = open["toolrun.details"]?.frame, let row = open["toolrun.row"]?.frame {
            XCTAssertEqual(details.minY - row.maxY, 6, accuracy: 0.5)
        }
        assertOnScale("tool run", [10, 8, 6, 4, 2, 12])
    }

    func testThoughtTrace() {
        let trace = HzThoughtTrace(steps: [HzThoughtStep("a", label: "Reading InvoiceService.kt", status: .done)],
                                   elapsedMs: 8000)
        let tags = auditLayout(trace, width: 480)
        assertPadding("thought header", tags, outer: "thought.header",
                      items: ["thought.header.icon", "thought.header.label"], rule: .row)
        XCTAssertEqual(tags["thought.header"]?.frame.height, 28)
        assertPadding("thought steps", tags, outer: "thought.steps", items: ["thought.step"], rule: contains)
        if let steps = tags["thought.steps"]?.frame, let step = tags["thought.step"]?.frame,
           let icon = tags["thought.step.icon"]?.frame, let label = tags["thought.step.label"]?.frame,
           let header = tags["thought.header"]?.frame {
            XCTAssertEqual(step.minX - steps.minX, 6 + 1 + 16, accuracy: 0.5, "ml-1.5, the rail, pl-4")
            XCTAssertEqual(label.minX - icon.maxX, 8, accuracy: 0.5)
            XCTAssertEqual(steps.minY - header.maxY, 8, accuracy: 0.5)
        }
        assertOnScale("thought trace", [6, 16, 8, 10])
    }

    func testPlanCapsulesAndRows() {
        for status in HzPlanStatus.allCases {
            let item = HzPlanItem("a", "Update the call sites", status: status)
            let capsules = auditLayout(HzPlanChecklist([item], title: "Plan", variant: .capsules), width: 480)
            assertPadding("plan capsule \(status)", capsules, outer: "plan.capsule",
                          items: ["plan.capsule.mark", "plan.capsule.label"], rule: .row)
            XCTAssertEqual(capsules["plan.capsule"]?.frame.height, 28)
            if let pill = capsules["plan.capsule"]?.frame, let mark = capsules["plan.capsule.mark"]?.frame,
               let label = capsules["plan.capsule.label"]?.frame {
                XCTAssertEqual(mark.minX - pill.minX, 8, accuracy: 0.5)
                XCTAssertEqual(pill.maxX - label.maxX, 12, accuracy: 0.5)
            }
            let rows = auditLayout(HzPlanChecklist([item], title: "Plan"), width: 480)
            XCTAssertEqual(rows["plan.step"]?.frame.height, 29, "the 20 mark 1 down, 4 above and below")
        }
        assertOnScale("plan checklist", [8, 12, 6, 10, 4])
    }
}
