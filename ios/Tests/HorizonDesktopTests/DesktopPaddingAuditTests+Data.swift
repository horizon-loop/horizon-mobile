import HorizonDesktop
import SwiftUI
import XCTest

/// Padding audits for the data family: cards, sidebar rows and sections, tree rows, status pills.
final class DesktopDataPaddingAuditTests: DesktopAuditTestCase {
    func testCards() {
        for padding in [HzCardPadding.sm, .md, .lg] {
            for elevation in HzElevation.allCases {
                let tags = auditLayout(HzCard(title: "Build", description: "main", elevation: elevation,
                                              padding: padding) { Text("Body") }, width: 320)
                assertPadding("card \(padding) \(elevation)", tags, outer: "card",
                              items: ["card.title", "card.content"], rule: .uniform)
            }
        }
    }

    func testSidebarRowsAndSections() {
        let sections = [HzSidebarSection("w", title: "Workspace", items: [HzSidebarItem("runs", label: "Runs", icon: .play)])]
        let tags = auditLayout(HzSidebar(sections: sections, defaultSelection: "runs", header: { _ in EmptyView() },
                                         footer: { _ in Text("Ada") }).frame(height: 600))
        assertPadding("sidebar row", tags, outer: "sidebar.row", items: ["sidebar.row.icon", "sidebar.row.label"],
                      rule: .row)
        XCTAssertEqual(tags["sidebar.row"]?.frame.height, HzDesktopSizes.comfortable.listRow)
        XCTAssertNotNil(tags["sidebar.section.w"])
        if let row = tags["sidebar.row"]?.frame, let icon = tags["sidebar.row.icon"]?.frame {
            XCTAssertEqual(icon.minX - row.minX, 10, accuracy: 0.5)
        }
        assertOnScale("sidebar", [8, 10, 12, 4, 2])
    }

    func testTreeRows() {
        let node = HzTreeNode("a", label: "Main.kt", kind: .kotlin)
        let tags = auditLayout(HzTree(nodes: [node]), width: 300)
        assertPadding("tree row", tags, outer: "tree.row", items: ["tree.icon", "tree.label"], rule: .row)
        XCTAssertEqual(tags["tree.row"]?.frame.height, HzDesktopSizes.comfortable.row)
    }

    func testStatusPill() {
        for status in HzStatusPillStatus.allCases {
            let tags = auditLayout(HzStatusPill(status, label: "Offline", detail: "4 queued"))
            assertPadding("status pill \(status)", tags, outer: "statuspill",
                          items: ["statuspill.icon", "statuspill.label"], rule: .row)
            XCTAssertEqual(tags["statuspill"]?.frame.height, 34)
            if let pill = tags["statuspill"]?.frame, let icon = tags["statuspill.icon"]?.frame,
               let label = tags["statuspill.label"]?.frame {
                XCTAssertEqual(icon.minX - pill.minX, 12, accuracy: 0.5)
                XCTAssertEqual(pill.maxX - label.maxX, 16, accuracy: 0.5)
            }
        }
        assertOnScale("status pill", [12, 16, 10])
    }
}
