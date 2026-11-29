import HorizonDesktop
import SwiftUI
import XCTest

/// Padding audits for the grid family: data grid header cells, rows, cells and empty state; track list rows.
final class DesktopGridPaddingAuditTests: DesktopAuditTestCase {
    private struct Run: Identifiable {
        let id: String
        let name: String
        let ms: Double
    }

    private var columns: [HzDataGridColumn<Run>] {
        [
            HzDataGridColumn("name", header: "Test", minWidth: 180, sortable: true, mono: true, value: { .text($0.name) }),
            HzDataGridColumn("ms", header: "Duration", width: 120, align: .right, sortable: true, mono: true,
                             value: { .number($0.ms) }),
            HzDataGridColumn("status", header: "Status", width: 110, value: { _ in .text("passing") }) { _ in
                HzBadge("passing", tone: .success)
            },
        ]
    }

    /// Centred vertically, sides checked one by one (cells are start-, end- or centre-aligned).
    private let cellRule = HzPaddingRule(uniform: false, centredY: true, centredX: false, boundaryOverGap: false,
                                         concentric: false)

    func testHeaderCells() {
        for density in HzDataGridDensity.allCases {
            let tags = auditLayout(HzDataGrid(columns: columns, rows: [Run(id: "a", name: "InvoiceTest", ms: 1240)],
                                              selectable: true, resizableColumns: true, density: density), width: 640)
            for key in ["name", "ms", "status"] {
                assertPadding("header \(key) \(density)", tags, outer: "datagrid.header.\(key)",
                              items: ["datagrid.header.\(key).label"], rule: cellRule)
            }
            XCTAssertEqual(tags["datagrid.header"]?.frame.height, 32)
            if let cell = tags["datagrid.header.name"]?.frame, let label = tags["datagrid.header.name.label"]?.frame {
                XCTAssertEqual(label.minX - cell.minX, 12, accuracy: 0.5, "header labels sit 12 in")
            }
            if let cell = tags["datagrid.header.ms"]?.frame, let label = tags["datagrid.header.ms.label"]?.frame {
                XCTAssertEqual(cell.maxX - label.maxX, 12, accuracy: 0.5, "right-aligned headers end 12 in")
            }
            if let all = tags["datagrid.selectall"]?.frame { XCTAssertEqual(all.width, 40) }
            if let handle = tags["datagrid.resize"]?.frame {
                XCTAssertEqual(handle.width, 8)
                XCTAssertEqual(handle.height, 24, "4 in from the header's top and bottom")
            }
        }
    }

    func testRowsAndCells() {
        for density in HzDataGridDensity.allCases {
            let tags = auditLayout(HzDataGrid(columns: columns, rows: [Run(id: "a", name: "InvoiceTest", ms: 1240)],
                                              density: density), width: 640)
            let height = density == .compact ? HzDesktopSizes.comfortable.row : HzDesktopSizes.comfortable.listRow
            XCTAssertEqual(tags["datagrid.row"]?.frame.height, height, "\(density)")
            for key in ["name", "ms", "status"] {
                assertPadding("cell \(key) \(density)", tags, outer: "datagrid.cell.\(key)",
                              items: ["datagrid.cell.\(key).content"], rule: cellRule)
            }
            if let cell = tags["datagrid.cell.name"]?.frame, let text = tags["datagrid.cell.name.content"]?.frame {
                XCTAssertEqual(text.minX - cell.minX, 12, accuracy: 0.5)
            }
            if let cell = tags["datagrid.cell.ms"]?.frame, let text = tags["datagrid.cell.ms.content"]?.frame {
                XCTAssertEqual(cell.maxX - text.maxX, 12, accuracy: 0.5)
            }
        }
        assertOnScale("datagrid", [12, 6, 4, 2, 8, 24])
    }

    func testEmptyState() {
        for empty in ["No test runs yet", nil] {
            let tags = auditLayout(HzDataGrid(columns: columns, rows: [], emptyState: empty), width: 560)
            assertPadding("empty \(empty ?? "default")", tags, outer: "datagrid.empty",
                          items: ["datagrid.empty.content"], rule: .control)
            if let cell = tags["datagrid.empty"]?.frame, let content = tags["datagrid.empty.content"]?.frame {
                XCTAssertEqual(content.minY - cell.minY, 24, accuracy: 0.5)
                XCTAssertEqual(content.minX - cell.minX, 12, accuracy: 0.5)
            }
            XCTAssertNil(tags["datagrid.row"], "no rows")
        }
    }

    func testTrackListRows() {
        for dense in [false, true] {
            let tags = auditLayout(HzTrackList(items: [HzTrackItem("a", label: "Open project", trailing: "Cmd O")],
                                               dense: dense), width: 400)
            assertPadding("track row \(dense)", tags, outer: "tracklist.row",
                          items: ["tracklist.icon", "tracklist.label", "tracklist.trailing"], rule: .row)
            let sizes = HzDesktopSizes.comfortable
            XCTAssertEqual(tags["tracklist.row"]?.frame.height, dense ? sizes.row : sizes.listRow)
            if let row = tags["tracklist.row"]?.frame, let icon = tags["tracklist.icon"]?.frame,
               let trailing = tags["tracklist.trailing"]?.frame {
                XCTAssertEqual(icon.minX - row.minX, 10, accuracy: 0.5)
                XCTAssertEqual(row.maxX - trailing.maxX, 10, accuracy: 0.5, "even sides")
            }
        }
        assertOnScale("tracklist", [10])
    }
}
