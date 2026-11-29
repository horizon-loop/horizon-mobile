import HorizonDesktop
import SwiftUI
import XCTest

/// Padding audits for the data family: cards, sidebar rows and sections, tree rows.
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
}
