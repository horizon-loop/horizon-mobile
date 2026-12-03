import HorizonDesktop
import SwiftUI
import XCTest

/// Padding audits for the input family: text field and select wells, the select list tray, checkbox, switch,
/// popover.
final class DesktopInputPaddingAuditTests: DesktopAuditTestCase {
    private let options = [
        HzSelectOption("a", label: "Runtime 21", icon: .cpu, description: "LTS"),
        HzSelectOption("b", label: "Runtime 17"),
        HzSelectOption("c", label: "Native image", icon: .zap),
    ]

    /// A field well is a one-line row: content centred vertically (its height sets the top and bottom insets), 12
    /// on both sides, which is at least the 8 between its items.
    private func assertWell(_ name: String, _ tags: [String: HzAuditShape], outer: String, items: [String],
                            file: StaticString = #filePath, line: UInt = #line) {
        assertPadding(name, tags, outer: outer, items: items, rule: .row, file: file, line: line)
        guard let well = tags[outer]?.frame else { return }
        let frames = items.compactMap { tags[$0]?.frame }
        guard let first = frames.first else { return }
        let union = frames.dropFirst().reduce(first) { $0.union($1) }
        XCTAssertEqual(union.minX - well.minX, 12, accuracy: 0.5, "\(name) leading inset", file: file, line: line)
        XCTAssertEqual(well.maxX - union.maxX, 12, accuracy: 0.5, "\(name) trailing inset", file: file, line: line)
    }

    func testTextField() {
        for size in HzControlSize.allCases {
            let tags = auditLayout(HzTextField(text: .constant("feature/rate-table"), size: size), width: 300)
            assertWell("text field \(size)", tags, outer: "field", items: ["field.text"])
            XCTAssertEqual(tags["field"]?.frame.height, HzFieldWell<EmptyView>.height(size, .comfortable))
        }
        let tags = auditLayout(HzTextField(text: .constant("x"), leading: .search), width: 300)
        assertWell("text field leading", tags, outer: "field", items: ["field.leading", "field.text"])
    }

    func testSelectTrigger() {
        for size in HzControlSize.allCases {
            let tags = auditLayout(HzSelect(options, selection: .constant("a"), size: size), width: 300)
            assertWell("select \(size)", tags, outer: "select", items: ["select.value", "select.chevron"])
            XCTAssertEqual(tags["select"]?.frame.height, HzFieldWell<EmptyView>.height(size, .comfortable))
        }
    }

    func testSelectListTray() {
        let view = HzSelect(options, selection: .constant("b"), isPresented: .constant(true))
            .frame(width: 300)
            .frame(height: 260, alignment: .top)
            .hzOverlayHost()
        let tags = auditLayout(view, width: 300)
        assertPadding("select list", tags, outer: "select.list", items: options.map { "select.row.\($0.value)" },
                      rule: .uniform)
        XCTAssertEqual(tags["select.list"]?.frame.width ?? 0, 300, accuracy: 0.5, "list as wide as its trigger")
        for option in options {
            XCTAssertEqual(tags["select.row.\(option.value)"]?.frame.height, HzDesktopSizes.comfortable.listRow)
        }
    }

    func testCheckbox() {
        for checked in [HzCheckedState.unchecked, .checked, .indeterminate] {
            let tags = auditLayout(HzCheckbox("Format on save", checked: .constant(checked)))
            assertPadding("checkbox \(checked)", tags, outer: "checkbox.box", items: ["checkbox.mark"],
                          rule: .control)
            XCTAssertEqual(tags["checkbox.box"]?.frame.size, CGSize(width: 16, height: 16))
        }
    }

    func testSwitch() {
        for size in HzSwitchSize.allCases {
            for on in [false, true] {
                let tags = auditLayout(HzSwitch("Auto-save", isOn: .constant(on), size: size))
                let name = "switch \(size) \(on)"
                assertPadding(name, tags, outer: "switch.track", items: ["switch.thumb"], rule: .row)
                guard let track = tags["switch.track"]?.frame, let thumb = tags["switch.thumb"]?.frame else { continue }
                // The thumb rests 2 inside the end it sits at, as on the top and bottom.
                XCTAssertEqual(on ? track.maxX - thumb.maxX : thumb.minX - track.minX, 2, accuracy: 0.5, name)
                XCTAssertEqual(thumb.minY - track.minY, 2, accuracy: 0.5, name)
            }
        }
    }

    func testPopover() {
        let tags = auditLayout(HzPopoverPanel {
            HzFormField("Search in") { HzTextField(text: .constant("src/components")) }
        })
        assertPadding("popover", tags, outer: "popover", items: ["popover.content"], rule: .uniform)
        XCTAssertEqual(tags["popover"]?.frame.width, 280)
    }

    func testRadio() {
        for selected in [false, true] {
            let options = [HzRadioOption("a", label: "Merge", description: "Keep every commit"),
                           HzRadioOption("b", label: "Rebase")]
            let tags = auditLayout(HzRadioGroup(options, selection: .constant(selected ? "a" : "b")))
            assertPadding("radio \(selected)", tags, outer: "radio.circle", items: ["radio.dot"], rule: .control)
            XCTAssertEqual(tags["radio.circle"]?.frame.size, CGSize(width: 16, height: 16))
        }
    }
}
