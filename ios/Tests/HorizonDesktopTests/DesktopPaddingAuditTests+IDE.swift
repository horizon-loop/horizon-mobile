import AppKit
@testable import HorizonDesktop
import SwiftUI
import XCTest

/// Padding audits for the IDE screen's parts: agent status, sheet header and body, diff review summary and file
/// header, problems summary and rows.
final class DesktopIDEPaddingAuditTests: DesktopAuditTestCase {
    func testAgentStatus() {
        let tags = auditLayout(HzAgentStatus(name: "Apollo", state: .acting, detail: "Editing InvoiceService.kt",
                                             elapsedMilliseconds: 42_000, model: "apollo-balanced"), width: 432)
        assertPadding("agent status", tags, outer: "agent.status", items: ["agent.avatar", "agent.text"], rule: .row)
        if let avatar = tags["agent.avatar"]?.frame, let text = tags["agent.text"]?.frame,
           let row = tags["agent.status"]?.frame {
            XCTAssertEqual(avatar.width, 32)
            XCTAssertEqual(text.minX - avatar.maxX, 12, accuracy: 0.5, "web: gap-3")
            XCTAssertEqual(text.maxX, row.maxX, accuracy: 0.5, "the elapsed time ends at the row's end")
            XCTAssertEqual(row.height, 34, accuracy: 0.5, "a base line (18) over a sm line (16)")
        }
        let compact = auditLayout(HzAgentStatus(name: "Apollo", state: .waiting, compact: true), width: 300)
        XCTAssertEqual(compact["agent.status"]?.frame.height, 24)
        assertOnScale("agent status", [12, 8])
    }

    func testSheetHeaderAndBody() {
        let view = HzSheetPanel(title: "Review changes", description: "2 files changed by Apollo") {
            Text("Body")
        } footer: {
            HzButton("Done") {}
        }
        .frame(width: 640, height: 500)
        let tags = auditLayout(view)
        XCTAssertEqual(tags["sheet"]?.frame.width, 640)
        guard let header = tags["sheet.header"]?.frame, let content = tags["sheet.header.content"]?.frame,
              let body = tags["sheet.body"]?.frame, let bodyContent = tags["sheet.body.content"]?.frame,
              let close = tags["sheet.close"]?.frame, let footer = tags["sheet.footer"]?.frame,
              let sheet = tags["sheet"]?.frame else {
            return XCTFail("no sheet frames: \(tags.keys.sorted())")
        }
        XCTAssertEqual(content.minX - header.minX, 20)
        XCTAssertEqual(header.maxX - content.maxX, 20)
        XCTAssertEqual(content.minY - header.minY, 20)
        XCTAssertEqual(header.maxY - content.maxY, 12)
        XCTAssertEqual(close.maxX, content.maxX, accuracy: 0.5, "the close button ends the header row")
        XCTAssertEqual(bodyContent.minX - body.minX, 20)
        XCTAssertEqual(body.maxX - bodyContent.maxX, 20)
        XCTAssertEqual(footer.maxY, sheet.maxY, accuracy: 0.5, "the footer sits at the panel's bottom")
        assertOnScale("sheet", [20, 12, 4, 16, 8])
    }

    func testDiffReviewSummaryAndFileHeader() {
        let tags = auditLayout(HzDiffReview(files: DesktopIDETests.diff), width: 600)
        guard let tray = tags["diff.summary"]?.frame, let text = tags["diff.summary.text"]?.frame,
              let accept = tags["diff.summary.accept"]?.frame else {
            return XCTFail("no summary frames: \(tags.keys.sorted())")
        }
        XCTAssertEqual(text.minX - tray.minX, 14, accuracy: 0.5, "web: pl-3.5")
        XCTAssertEqual(tray.maxX - accept.maxX, 8, accuracy: 0.5, "web: pr-2")
        XCTAssertEqual(accept.midY, tray.midY, accuracy: 0.5)
        assertPadding("diff file header", tags, outer: "diff.file.header", items: ["diff.file.header.content"],
                      rule: .row)
        if let header = tags["diff.file.header"]?.frame, let content = tags["diff.file.header.content"]?.frame {
            XCTAssertEqual(header.height, 36)
            XCTAssertEqual(content.minX - header.minX, 8, accuracy: 0.5)
            XCTAssertEqual(header.maxX - content.maxX, 8, accuracy: 0.5)
        }
        XCTAssertEqual(tags["diff.hunk.header"]?.frame.height, 28)
        assertOnScale("diff review", [12, 8, 4], except: [14])
    }

    func testProblemsRows() {
        let tags = auditLayout(HzProblemsList(problems: DesktopIDETests.problems).frame(height: 240), width: 640)
        XCTAssertEqual(tags["problems.summary"]?.frame.height, 26)
        assertPadding("problems file row", tags, outer: "problems.file", items: ["problems.file.content"], rule: .row)
        assertPadding("problems row", tags, outer: "problems.row", items: ["problems.row.content"], rule: .row)
        if let row = tags["problems.row"]?.frame, let content = tags["problems.row.content"]?.frame,
           let file = tags["problems.file"]?.frame, let fileContent = tags["problems.file.content"]?.frame,
           let tree = tags["problems.tree"]?.frame {
            XCTAssertEqual(row.height, 26)
            XCTAssertEqual(content.minX - row.minX, 24, accuracy: 0.5, "grouped problems indent 24")
            XCTAssertEqual(content.maxX, row.maxX, accuracy: 0.5, "the fix slot ends the row")
            XCTAssertEqual(fileContent.minX - file.minX, 6, accuracy: 0.5)
            XCTAssertEqual(file.maxX - fileContent.maxX, 8, accuracy: 0.5)
            XCTAssertEqual(file.minX - tree.minX, 6, accuracy: 0.5, "the list pads 6")
        }
        assertOnScale("problems", [12, 6, 8, 24, 4])
    }
}
