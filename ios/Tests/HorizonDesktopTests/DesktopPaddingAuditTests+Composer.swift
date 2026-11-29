import HorizonDesktop
import SwiftUI
import XCTest

/// Padding audits for the composer family: the composer tray, its well and toolbar, attachment chips, the slash and
/// mention popup rows, the model list rows, and the permission prompt.
final class DesktopComposerPaddingAuditTests: DesktopAuditTestCase {
    private let attached = [
        HzAttachment(id: "1", name: "InvoiceService.kt", kind: .kotlin, tokens: 1850),
        HzAttachment(id: "2", name: "RateTable.kt", kind: .kotlin, tokens: 640),
    ]

    /// The web keeps the card radius (12) on the well and the key radius (8) on rows inside 16 / 12 containers
    /// whose padding is not the difference: every rule but concentricity.
    private let uniformNotConcentric = HzPaddingRule(uniform: true, centredY: true, centredX: true,
                                                     boundaryOverGap: true, concentric: false)

    private func composer(text: String = "", attachments: [HzAttachment] = []) -> some View {
        HzPromptComposer(text: .constant(text), attachments: .constant(attachments))
    }

    func testComposerTray() {
        for attachments in [[], attached] {
            let tags = auditLayout(composer(attachments: attachments), width: 576)
            let name = "composer tray, \(attachments.count) chips"
            // 12 inside a 1px clear border: 13 from the tray's edge on every side.
            var items = ["composer.well", "composer.toolbar"]
            if !attachments.isEmpty { items.append("composer.chips") }
            assertPadding(name, tags, outer: "composer", items: items, rule: uniformNotConcentric)
            if let tray = tags["composer"]?.frame, let content = tags["composer.content"]?.frame {
                XCTAssertEqual(content.minX - tray.minX, 13, name)
                XCTAssertEqual(tray.maxY - content.maxY, 13, name)
            } else {
                XCTFail("\(name): no tray frames")
            }
            if let well = tags["composer.well"]?.frame, let toolbar = tags["composer.toolbar"]?.frame {
                XCTAssertEqual(toolbar.minY - well.maxY, 10, "\(name): 10 between well and toolbar")
                XCTAssertEqual(toolbar.height, 26, "\(name): sm controls")
            }
        }
        assertOnScale("composer", [12, 10, 6, 4])
    }

    func testComposerWell() {
        let tags = auditLayout(composer(), width: 576)
        // web: px-3 py-2.5 around one 20 line.
        assertPadding("composer well", tags, outer: "composer.well", items: ["composer.text"], rule: .control)
        if let well = tags["composer.well"]?.frame, let text = tags["composer.text"]?.frame {
            XCTAssertEqual(text.minX - well.minX, 12)
            XCTAssertEqual(text.minY - well.minY, 10)
            XCTAssertEqual(well.height, 40)
        } else {
            XCTFail("no well frames")
        }
    }

    func testAttachmentChips() {
        for removable in [false, true] {
            let chip = HzAttachmentChip(attached[0], onRemove: removable ? {} : nil)
            let tags = auditLayout(chip)
            let name = "chip removable \(removable)"
            XCTAssertEqual(tags["chip"]?.frame.height, 24, name)
            // A remove button keeps 4 on the trailing side; without it the chip is centred (8 / 8).
            assertPadding(name, tags, outer: "chip", items: ["chip.content"], rule: removable ? .row : .control)
            if let chip = tags["chip"]?.frame, let content = tags["chip.content"]?.frame {
                XCTAssertEqual(content.minX - chip.minX, 8, name)
                XCTAssertEqual(chip.maxX - content.maxX, removable ? 4 : 8, name)
            }
        }
    }

    func testCommandPopupRows() {
        let view = composer(text: "/").padding(.top, 260).frame(width: 576).hzOverlayHost()
        let tags = auditLayout(view, width: 576)
        let rows = (0..<5).map { "composer.popup.row.\($0)" }
        assertPadding("command popup", tags, outer: "composer.popup", items: rows, rule: .uniform)
        XCTAssertEqual(tags["composer.popup"]?.frame.width ?? 0, tags["composer"]?.frame.width ?? -1,
                       accuracy: 0.5, "the popup is as wide as the composer")
        for row in rows {
            assertPadding(row, tags, outer: row, items: ["\(row).content"], rule: .row)
            XCTAssertEqual(tags[row]?.frame.height, 36, row)
            if let frame = tags[row]?.frame, let content = tags["\(row).content"]?.frame {
                XCTAssertEqual(content.minX - frame.minX, 10, row)
            }
        }
        if let popup = tags["composer.popup"]?.frame, let tray = tags["composer"]?.frame {
            XCTAssertEqual(tray.minY - popup.maxY, 8, "8 above the composer")
        }
    }

    func testMentionPopupRows() {
        let view = composer(text: "Check @Inv").padding(.top, 260).frame(width: 576).hzOverlayHost()
        let tags = auditLayout(view, width: 576)
        let rows = (0..<2).map { "composer.popup.row.\($0)" }
        assertPadding("mention popup", tags, outer: "composer.popup", items: rows, rule: .uniform)
        for row in rows {
            assertPadding(row, tags, outer: row, items: ["\(row).content"], rule: .control)
        }
    }

    func testModelListRows() {
        let picker = HzModelPicker(selection: .constant(HzModelOption.defaultID), isPresented: .constant(true))
        let tags = auditLayout(picker.frame(width: 400, height: 320, alignment: .topLeading).hzOverlayHost(),
                               width: 400)
        let rows = (0..<3).map { "model.row.\($0)" }
        // web: `p-1.5` (6) in the 12-radius popover around key-radius rows.
        assertPadding("model list", tags, outer: "popover", items: rows, rule: uniformNotConcentric)
        XCTAssertEqual(tags["popover"]?.frame.width, 300)
        for (index, row) in rows.enumerated() {
            assertPadding(row, tags, outer: row, items: ["model.row.\(index).content"], rule: .row)
            if let frame = tags[row]?.frame, let content = tags["model.row.\(index).content"]?.frame {
                XCTAssertEqual(content.minX - frame.minX, 10, row)
                XCTAssertEqual(content.minY - frame.minY, 8, row)
            }
        }
        if let first = tags["model.row.0"]?.frame, let second = tags["model.row.1"]?.frame {
            XCTAssertEqual(second.minY - first.maxY, 2, "rows 2 apart")
        }
        assertOnScale("model list", [6, 8, 10, 2, 4, 12])
    }

    func testPermissionPrompt() {
        for description in ["The run checks the InvoiceService change.", nil] as [String?] {
            let tags = auditLayout(HzPermissionPrompt(description: description), width: 576)
            let name = "permission prompt, description \(description == nil ? "nil" : "set")"
            // web: p-4.5, 18 on every side.
            assertPadding(name, tags, outer: "permission", items: ["permission.content"], rule: .uniform)
            if let outer = tags["permission"]?.frame, let content = tags["permission.content"]?.frame {
                XCTAssertEqual(content.minX - outer.minX, 18, name)
            }
            assertPadding("\(name) command", tags, outer: "permission.command",
                          items: ["permission.command.content"], rule: .row)
            if let well = tags["permission.command"]?.frame, let line = tags["permission.command.content"]?.frame {
                XCTAssertEqual(line.minX - well.minX, 12, name)
                XCTAssertEqual(line.minY - well.minY, 8, name)
            }
            if let actions = tags["permission.actions"]?.frame, let content = tags["permission.content"]?.frame {
                XCTAssertEqual(actions.maxX, content.maxX, accuracy: 0.5, "\(name): buttons at the end")
            }
        }
        // web: `p-4.5` is the prompt's own exception to the scale.
        assertOnScale("permission prompt", [18, 12, 8, 6], except: [18])
    }
}
