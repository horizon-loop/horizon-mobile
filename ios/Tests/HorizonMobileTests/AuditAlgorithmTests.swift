#if os(iOS)
@testable import HorizonMobile
import XCTest

/// The audit algorithm itself (ported from horizon-core/src/audit.rs, same cases).
final class AuditAlgorithmTests: XCTestCase {
    private func rect(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat) -> CGRect {
        CGRect(x: x, y: y, width: w, height: h)
    }

    func testAPillToolbarPasses() {
        let outer = HzAuditShape(rect(0, 0, 144, 56), radius: 1000)  // 8 + 3 × 40 + 2 × 4 + 8
        let keys = (0..<3).map { HzAuditShape(rect(8 + CGFloat($0) * 44, 8, 40, 40), radius: 20) }
        XCTAssertEqual(HzPaddingAudit.audit(outer: outer, items: keys, rule: .uniform), [])
    }

    func testSquareKeysInAPillTrayAreNotConcentric() {
        let outer = HzAuditShape(rect(0, 0, 100, 56), radius: 1000)
        let keys = [HzAuditShape(rect(8, 8, 40, 40), radius: 12), HzAuditShape(rect(52, 8, 40, 40), radius: 12)]
        let violations = HzPaddingAudit.audit(outer: outer, items: keys, rule: .uniform)
        XCTAssertEqual(violations.count, 2)
        guard case .notConcentric(item: 0, _, _, _, _) = violations[0],
              case .notConcentric(item: 1, _, _, _, _) = violations[1] else {
            return XCTFail("\(violations)")
        }
    }

    func testUnevenPaddingAndATightEdgeAreReported() {
        let outer = HzAuditShape(rect(0, 0, 94, 38), radius: 8)  // 12 + 30 + 10 + 30 + 12
        let items = [HzAuditShape(rect(12, 4, 30, 30), radius: 4), HzAuditShape(rect(52, 4, 30, 30), radius: 4)]
        let violations = HzPaddingAudit.audit(outer: outer, items: items, rule: .uniform)
        XCTAssert(violations.contains { if case .notUniform = $0 { return true } else { return false } })
        XCTAssert(violations.contains { if case .tighterThanGap = $0 { return true } else { return false } })
    }

    func testOffCentreRowsAreReportedAndStartAlignedTextIsNot() {
        let outer = HzAuditShape(rect(0, 0, 200, 32), radius: 8)
        let label = [HzAuditShape(rect(10, 6, 120, 18))]
        XCTAssertEqual(HzPaddingAudit.audit(outer: outer, items: label, rule: .row),
                       [.unbalanced(what: "top and bottom insets", a: 6, b: 8)])
    }
}
#endif
