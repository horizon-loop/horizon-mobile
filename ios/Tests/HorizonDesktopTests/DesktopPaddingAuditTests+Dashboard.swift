import HorizonDesktop
import SwiftUI
import XCTest

/// Padding audits for the dashboard family: insight card, delta pill, session rows and header, token usage, workflow
/// nodes, toast, command palette tray and rows.
final class DesktopDashboardPaddingAuditTests: DesktopAuditTestCase {
    func testInsightCard() {
        let insight = HzInsight("flaky", title: "Test flakiness", value: "2.1%", delta: -18.4,
                                series: [4.2, 3.8, 3.1, 2.1], tone: .success)
        let tags = auditLayout(HzInsightCarousel(insights: [insight], pageSize: 1), width: 368)
        // The card's 16 is even around the stat (label, value row, full-width trend).
        assertPadding("insight card", tags, outer: "card", items: ["stat.label", "stat.value", "stat.spark"],
                      rule: .uniform)
        XCTAssertEqual(tags["card"]?.frame.height, 126, "16 + label 14 + 8 + value 32 + 8 + trend 32 + 16")
    }

    func testDeltaPill() {
        for delta in [12.4, -3.0, 0] {
            let tags = auditLayout(HzDeltaPill(delta: delta))
            assertPadding("delta \(delta)", tags, outer: "delta", items: ["delta.change"], rule: .control)
            XCTAssertEqual(tags["delta"]?.frame.height, 20)
            if let pill = tags["delta"]?.frame, let change = tags["delta.change"]?.frame {
                XCTAssertEqual(change.minX - pill.minX, 8, accuracy: 0.5, "px-2")
            }
        }
    }

    func testSessionRowsAndHeader() {
        let sessions = [
            HzSessionItem("s1", title: "Move InvoiceService onto RateTable", status: .acting, updated: "now",
                          branch: "rate-table-refactor", changes: .init(added: 42, removed: 31)),
        ]
        let tags = auditLayout(HzSessionList(sessions: sessions, defaultSelection: "s1"), width: 296)
        assertPadding("session row", tags, outer: "session.row", items: ["session.row.title", "session.row.meta"],
                      rule: HzPaddingRule(uniform: false, centredY: true, centredX: true, boundaryOverGap: false,
                                          concentric: false))
        XCTAssertEqual(tags["session.row"]?.frame.height, 56, "8 + 18 + 4 + 18 + 8")
        if let row = tags["session.row"]?.frame, let title = tags["session.row.title"]?.frame {
            XCTAssertEqual(title.minX - row.minX, 10, accuracy: 0.5)
            XCTAssertEqual(title.minY - row.minY, 8, accuracy: 0.5)
        }
        assertPadding("sessions header", tags, outer: "sessions.header",
                      items: ["sessions.header.title", "sessions.header.new"], rule: .row)
        XCTAssertEqual(tags["sessions.header"]?.frame.height, 36)
        if let header = tags["sessions.header"]?.frame, let title = tags["sessions.header.title"]?.frame,
           let button = tags["sessions.header.new"]?.frame {
            XCTAssertEqual(title.minX - header.minX, 10, accuracy: 0.5, "pl-2.5")
            XCTAssertEqual(header.maxX - button.maxX, 4, accuracy: 0.5, "pr-1")
        }
        assertOnScale("session list", [10, 8, 4, 6, 2])
    }

    func testTokenUsage() {
        let tags = auditLayout(HzTokenUsage(input: 1_240_000, output: 182_000, cached: 640_000, cost: 18.42,
                                            period: "Today"), width: 320)
        assertPadding("token usage", tags, outer: "card", items: ["card.title", "card.content"], rule: .uniform)
        XCTAssertEqual(tags["card"]?.frame.height, 178, "16 + title 36 + 12 + cost 50 + 12 + stats 36 + 16")
        XCTAssertEqual(tags["tokens.stats"]?.frame.width, 320 - 32)
    }

    func testWorkflowNode() {
        let nodes = [HzFlowNode("t", label: "Nightly schedule", kind: .trigger, status: .done, detail: "02:00 UTC")]
        let tags = auditLayout(HzWorkflowGraph(nodes: nodes, edges: [], direction: .horizontal), width: 400)
        assertPadding("flow node", tags, outer: "flow.node", items: ["flow.node.chip", "flow.node.text",
                                                                    "flow.node.dot"], rule: .control)
        XCTAssertEqual(tags["flow.node"]?.frame.size, HzWorkflowLayout.nodeSize)
        if let node = tags["flow.node"]?.frame, let chip = tags["flow.node.chip"]?.frame {
            XCTAssertEqual(chip.minX - node.minX, 12, accuracy: 0.5, "px-3")
            XCTAssertEqual(chip.midY, node.midY, accuracy: 0.5, "the chip is centred")
        }
    }

    func testToast() {
        let tags = auditLayout(HzToastCard(HzToastOptions("Apollo finished Rate table refactor",
                                                          description: "12 files changed. Review the diff.",
                                                          tone: .ai)))
        let rule = HzPaddingRule(uniform: false, centredY: true, centredX: false, boundaryOverGap: false,
                                 concentric: false)
        assertPadding("toast", tags, outer: "toast", items: ["toast.icon", "toast.text"], rule: rule)
        XCTAssertEqual(tags["toast"]?.frame.size, CGSize(width: 360, height: 64))
        if let toast = tags["toast"]?.frame, let icon = tags["toast.icon"]?.frame {
            XCTAssertEqual(icon.minX - toast.minX, 12, accuracy: 0.5, "p-3")
        }
    }

    func testPaletteTrayAndRows() {
        let tags = auditLayout(HzCommandPalette(query: .constant("")))
        // Even 8 around the parts. Not concentric by design: the web's search well keeps the card radius (12) in
        // the 16 tray, and the tall result list sits between the tabs and the footer (no typical gap to beat).
        let tray = HzPaddingRule(uniform: true, centredY: true, centredX: true, boundaryOverGap: false,
                                 concentric: false)
        assertPadding("palette tray", tags, outer: "palette", items: ["palette.field", "palette.tabs",
                                                                     "palette.footer"], rule: tray)
        XCTAssertEqual(tags["palette"]?.frame.width, 560)
        XCTAssertEqual(tags["palette.field"]?.frame.height, 48)
        assertPadding("palette row", tags, outer: "palette.row", items: ["palette.row.icon", "palette.row.label"],
                      rule: .row)
        XCTAssertEqual(tags["palette.row"]?.frame.height, HzDesktopSizes.comfortable.paletteRow)
        if let row = tags["palette.row"]?.frame, let icon = tags["palette.row.icon"]?.frame {
            XCTAssertEqual(icon.minX - row.minX, 12, accuracy: 0.5, "px-3")
        }
    }
}
