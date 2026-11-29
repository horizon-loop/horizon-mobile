import HorizonDesktop
import SwiftUI
import XCTest

/// Padding audits for the settings screen: the settings layout's aside (search), page header and footer, and the
/// parameter panel.
final class DesktopSettingsPaddingAuditTests: DesktopAuditTestCase {
    private func layoutTags(modified: Bool = true) -> [String: HzAuditShape] {
        auditLayout(HzSettingsLayout(tree: HzSettingsNode.demo, defaultSelected: "apollo-models",
                                     isModified: modified) { _ in Text("Page") }
            .frame(width: 840, height: 660))
    }

    func testSettingsAside() {
        let tags = layoutTags()
        // The search field sits 10 in on every side of its strip (web p-2.5).
        assertPadding("settings search", tags, outer: "settings.search", items: ["settings.search.field"],
                      rule: .uniform)
        let aside = tags["settings.aside"]?.frame ?? .zero
        XCTAssertEqual(aside.width, 240)
        XCTAssertEqual(aside.height, 660, "the aside runs the layout's full height")
        XCTAssertEqual(tags["settings.search.field"]?.frame.height, HzDesktopSizes.comfortable.controlSm)
        assertOnScale("settings aside", [10, 16, 12])
    }

    func testSettingsHeader() {
        for modified in [true, false] {
            let tags = layoutTags(modified: modified)
            let items = modified ? ["settings.title", "settings.modified"] : ["settings.title"]
            assertPadding("settings header \(modified)", tags, outer: "settings.header", items: items, rule: .row)
            let header = tags["settings.header"]?.frame ?? .zero
            let content = tags["settings.header.content"]?.frame ?? .zero
            XCTAssertEqual(header.height, 48)
            XCTAssertEqual(content.minX - header.minX, 24)
            if modified, let title = tags["settings.title"]?.frame, let badge = tags["settings.modified"]?.frame {
                XCTAssertEqual(badge.minX - title.maxX, 10, accuracy: 0.5)
            }
        }
    }

    func testSettingsContentAndFooter() {
        let tags = layoutTags()
        assertPadding("settings footer", tags, outer: "settings.footer", items: ["settings.footer.content"],
                      rule: .row)
        let footer = tags["settings.footer"]?.frame ?? .zero
        let actions = tags["settings.footer.content"]?.frame ?? .zero
        XCTAssertEqual(footer.height, 56)
        XCTAssertEqual(footer.maxX - actions.maxX, 24, "actions 24 from the trailing edge")
        XCTAssertEqual(footer.maxY, 660, "the footer closes the page")
        let content = tags["settings.content"]?.frame ?? .zero
        let body = tags["settings.content.body"]?.frame ?? .zero
        XCTAssertEqual(body.minX - content.minX, 24)
        XCTAssertEqual(body.minY - content.minY, 8)
        assertOnScale("settings page", [24, 8, 10])
    }

    func testParameterPanel() {
        let panel = HzParameterPanel(title: "Generation", fields: [
            HzParameterField("temperature", label: "Temperature", range: 0...2, step: 0.1, value: 0.7,
                             hint: "Lower is more precise"),
        ], options: [
            HzParameterOption("stream", label: "Stream responses", isOn: true),
            HzParameterOption("sources", label: "Show sources", isOn: false),
        ])
        let tags = auditLayout(panel, width: 552)
        // The card's 16 surrounds its title row and body evenly.
        assertPadding("parameter card", tags, outer: "card", items: ["parameter.title", "card.content"],
                      rule: .uniform)
        let options = tags["parameter.options"]?.frame ?? .zero
        let switches = tags["parameter.options.content"]?.frame ?? .zero
        XCTAssertEqual(switches.minY - options.minY, 14, "switches 14 under the hairline")
        XCTAssertEqual(options.width, (tags["card.content"]?.frame.width ?? 0), "the hairline spans the body")
        assertOnScale("parameter panel", [16, 12, 6, 10], except: [14]) // web: pt-3.5
    }
}
