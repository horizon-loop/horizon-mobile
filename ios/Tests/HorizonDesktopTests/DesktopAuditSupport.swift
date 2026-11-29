import AppKit
import HorizonDesktop
import SwiftUI
import XCTest

/// The HorizonUI padding audit (P2–P6) for desktop components: lay a component out offscreen, read the frames it
/// tags with `hzAuditTag`, check the rules with `HzPaddingAudit`. Each family's tests live in
/// `DesktopPaddingAuditTests+<Family>.swift`.
@MainActor
class DesktopAuditTestCase: XCTestCase {
    private final class Box { var tags: [String: HzAuditShape] = [:] }

    /// The tagged frames of `view` laid out at its ideal size (or `width`), in `theme`.
    func auditLayout<V: View>(_ view: V, width: CGFloat? = nil,
                              theme: HzDesktopTheme = .light) -> [String: HzAuditShape] {
        let box = Box()
        let renderer = ImageRenderer(content: view
            .fixedSize(horizontal: width == nil, vertical: true)
            .frame(width: width)
            .hzAuditCollect { box.tags = $0 }
            .hzStaticRendering()
            .hzDesktopTheme(theme))
        renderer.scale = 2
        _ = renderer.cgImage
        return box.tags
    }

    func assertPadding(_ name: String, _ tags: [String: HzAuditShape], outer: String, items: [String],
                       rule: HzPaddingRule, file: StaticString = #filePath, line: UInt = #line) {
        guard let container = tags[outer] else {
            return XCTFail("\(name): no `\(outer)` frame (tags: \(tags.keys.sorted()))", file: file, line: line)
        }
        let shapes = items.compactMap { tags[$0] }
        XCTAssertEqual(shapes.count, items.count, "\(name): missing item frames (tags: \(tags.keys.sorted()))",
                       file: file, line: line)
        let violations = HzPaddingAudit.audit(outer: container, items: shapes, rule: rule)
        XCTAssert(violations.isEmpty, "padding rules broken in `\(name)`:\n"
            + violations.map { "  - \($0)" }.joined(separator: "\n"), file: file, line: line)
    }

    /// Every value is on the padding scale (P1) unless listed as a marked exception.
    func assertOnScale(_ name: String, _ values: [CGFloat], except: Set<CGFloat> = [],
                       file: StaticString = #filePath, line: UInt = #line) {
        let scale = Set(HzDesktopTokens.Space.all.map(\.1))
        for value in values where !scale.contains(value) && !except.contains(value) {
            XCTFail("\(name): \(value) is off the padding scale", file: file, line: line)
        }
    }
}
