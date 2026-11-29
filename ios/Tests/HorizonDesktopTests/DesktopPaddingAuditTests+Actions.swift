import HorizonDesktop
import SwiftUI
import XCTest

/// Padding audits for the action family: buttons, icon buttons, trays.
final class DesktopActionPaddingAuditTests: DesktopAuditTestCase {
    func testButtons() {
        for variant in HzButtonVariant.allCases {
            for size in HzControlSize.allCases {
                for (leading, trailing) in [(nil, nil), (HzIcon.play, nil), (nil, HzIcon.arrowRight)] as [(HzIcon?, HzIcon?)] {
                    let tags = auditLayout(HzButton("Run tests", variant: variant, size: size, leading: leading,
                                                    trailing: trailing))
                    let name = "button \(variant) \(size) \(leading.map { "\($0)" } ?? "-") \(trailing.map { "\($0)" } ?? "-")"
                    assertPadding(name, tags, outer: "button", items: ["button.content"], rule: .control)
                    XCTAssertEqual(tags["button"]?.frame.height, HzDesktopSizes.comfortable.control(size), name)
                    // P6: horizontal padding ≥ 0.4 × height.
                    if let outer = tags["button"]?.frame, let inner = tags["button.content"]?.frame {
                        XCTAssertGreaterThanOrEqual(inner.minX - outer.minX, 0.4 * outer.height - 0.5, name)
                    }
                }
            }
        }
    }

    func testIconButtonsAreSquare() {
        for variant in HzIconButtonVariant.allCases {
            for size in HzControlSize.allCases {
                let tags = auditLayout(HzIconButton(.settings, label: "Settings", variant: variant, size: size))
                let name = "icon button \(variant) \(size)"
                assertPadding(name, tags, outer: "button", items: ["button.content"], rule: .control)
                let frame = tags["button"]?.frame ?? .zero
                XCTAssertEqual(frame.width, frame.height, name)
                XCTAssertEqual(frame.height, HzDesktopSizes.comfortable.control(size), name)
            }
        }
    }
}

final class DesktopTactilePaddingAuditTests: DesktopAuditTestCase {
    func testSegmentedTrackPadsEvenly() {
        let options = [HzSegmentedOption("a", label: "Code"), HzSegmentedOption("b", label: "Split"),
                       HzSegmentedOption("c", label: "Preview")]
        for size in HzControlSize.allCases {
            let tags = auditLayout(HzSegmentedControl(options, selection: .constant("b"), size: size))
            assertPadding("segmented \(size)", tags, outer: "segmented",
                          items: (0..<3).map { "segmented.item.\($0)" }, rule: .uniform)
        }
    }

    func testToolbarTrayPadsEvenly() {
        for size in HzKeySize.allCases {
            // One key: the tray's insets around it are its padding on every side (P2) and concentric (P3).
            let tags = auditLayout(HzToolbar(size: size) { HzKey(.play, label: "Run") })
            assertPadding("toolbar \(size)", tags, outer: "tray", items: ["key"], rule: .uniform)
        }
    }

    func testSearchWellIsCentred() {
        let tags = auditLayout(HzToolbarSearch(shortcut: ["⌘", "K"]))
        let well = tags["search"]?.frame ?? .zero
        XCTAssertEqual(well.height, HzDesktopTokens.Size.key)
    }
}
