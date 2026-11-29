import HorizonDesktop
import SwiftUI
import XCTest

/// Padding audits for the overlay family: menu tray and rows, tooltip, dialog header / body / footer, tabs.
final class DesktopOverlayPaddingAuditTests: DesktopAuditTestCase {
    private var menuItems: [HzMenuItem] {
        [
            .item("copy", "Copy path", icon: .copy, shortcut: "⌘⇧C"),
            .submenu("edit", "Edit", icon: .edit, items: [.item("rename", "Rename")]),
            .separator("s1"),
            .label("model", "Model"),
            .checkbox("wrap", "Wrap lines", isOn: .constant(true)),
            .radio("tier", selection: .constant("a"), options: [HzMenuOption("a", "Apollo Fast")]),
            .separator("s2"),
            .item("delete", "Delete", icon: .trash, isDanger: true),
        ]
    }

    func testMenuTray() {
        let tags = auditLayout(HzMenuPanel(items: menuItems, highlightsFirst: false) { _ in })
        // The tray's 8 is uniform around its first and last rows (P2) and concentric with them (16 = 8 + 8).
        // Every part of the stack: rows, separator blocks, group labels.
        let parts = tags.keys.filter {
            ($0.hasPrefix("menu.row.") && !$0.hasSuffix(".content")) || $0.hasPrefix("menu.separator.")
                || $0.hasPrefix("menu.label.")
        }
        XCTAssertEqual(parts.count, 5 + 2 + 1)
        assertPadding("menu tray", tags, outer: "menu", items: parts, rule: .uniform)
        XCTAssertGreaterThanOrEqual(tags["menu"]?.frame.width ?? 0, 240)
    }

    func testMenuRows() {
        let tags = auditLayout(HzMenuPanel(items: menuItems, highlightsFirst: false) { _ in })
        for index in 0..<5 {
            let name = "menu row \(index)"
            assertPadding(name, tags, outer: "menu.row.\(index)", items: ["menu.row.\(index).content"], rule: .row)
            XCTAssertEqual(tags["menu.row.\(index)"]?.frame.height, HzDesktopSizes.comfortable.listRow, name)
            if let row = tags["menu.row.\(index)"]?.frame, let content = tags["menu.row.\(index).content"]?.frame {
                XCTAssertEqual(content.minX - row.minX, 10, name)
                XCTAssertEqual(row.maxX - content.maxX, 10, name)
            }
        }
    }

    func testTooltip() {
        for shortcut in [[], ["⌘", "R"]] {
            let tags = auditLayout(HzTooltipBubble("Run tests", shortcut: shortcut))
            let frame = tags["tooltip"]?.frame ?? .zero
            XCTAssertEqual(frame.height, 28, "tooltip \(shortcut)") // 6 + 16 + 6
        }
    }

    func testDialog() {
        for dismissible in [true, false] {
            let view = HzDialogPanel(title: "Rename file", description: "Update references in 4 files.",
                                     isDismissible: dismissible) {
                Text("Body")
            } footer: {
                HzButton("Cancel", variant: .ghost)
                HzButton("Rename", variant: .primary)
            }
            let tags = auditLayout(view)
            let name = "dialog dismissible \(dismissible)"
            XCTAssertEqual(tags["dialog"]?.frame.width, HzDialogSize.md.width, name)
            if let header = tags["dialog.header"]?.frame, let content = tags["dialog.header.content"]?.frame {
                XCTAssertEqual(content.minX - header.minX, 20, name)
                XCTAssertEqual(header.maxX - content.maxX, 20, name)
                XCTAssertEqual(content.minY - header.minY, 20, name)
                XCTAssertEqual(header.maxY - content.maxY, 12, name)
            } else {
                XCTFail("\(name): no header frames")
            }
            if let body = tags["dialog.body"]?.frame, let content = tags["dialog.body.content"]?.frame {
                XCTAssertEqual(content.minX - body.minX, 20, name)
                XCTAssertEqual(body.maxX - content.maxX, 20, name)
                XCTAssertEqual(body.maxY - content.maxY, 20, name)
            } else {
                XCTFail("\(name): no body frames")
            }
            // The footer bar: 16 on every side around its actions, which sit at the trailing end.
            if let footer = tags["dialog.footer"]?.frame, let actions = tags["dialog.footer.content"]?.frame {
                XCTAssertEqual(footer.maxX - actions.maxX, 16, name)
                XCTAssertEqual(actions.minY - footer.minY, 16, name)
                XCTAssertEqual(footer.maxY - actions.maxY, 16, name)
                XCTAssertEqual(footer.maxY, tags["dialog"]?.frame.maxY, name)
            } else {
                XCTFail("\(name): no footer frames")
            }
        }
    }

    func testTabs() {
        for size in HzTabsSize.allCases {
            let tabs = auditLayout(HzTabs(items: HzTabItem.demo, selection: .constant("changes"), size: size))
            let name = "pill tabs \(size)"
            assertPadding(name, tabs, outer: "tabs.list", items: (0..<4).map { "tabs.tab.\($0)" },
                          rule: .uniform)
            for index in 0..<4 {
                assertPadding("\(name) tab \(index)", tabs, outer: "tabs.tab.\(index)",
                              items: ["tabs.tab.\(index).content"], rule: .control)
            }
            XCTAssertEqual(tabs["tabs.tab.0"]?.frame.height, size == .sm ? 24 : 28, name)

            let underline = auditLayout(HzTabs(items: HzTabItem.demo, selection: .constant("changes"),
                                               variant: .underline, size: size), width: 556)
            for index in 0..<4 {
                assertPadding("underline tabs \(size) tab \(index)", underline, outer: "tabs.tab.\(index)",
                              items: ["tabs.tab.\(index).content"], rule: .control)
            }
            XCTAssertEqual(underline["tabs.tab.0"]?.frame.height, size == .sm ? 32 : 36)
            XCTAssertEqual(underline["tabs.tab.0"]?.frame.maxY, underline["tabs.list"]?.frame.maxY)
        }
    }
}
