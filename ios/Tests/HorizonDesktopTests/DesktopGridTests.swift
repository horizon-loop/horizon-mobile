import AppKit
@testable import HorizonDesktop
import SwiftUI
import XCTest

/// Behaviour of HzDataGrid and HzTrackList: sorting, selection, the roving keyboard model, column widths and resizing,
/// the empty state and lazy rows.
@MainActor
final class DesktopGridTests: XCTestCase {
    private struct Run: Identifiable {
        let id: String
        let name: String
        let ms: Double
    }

    private let runs = [
        Run(id: "a", name: "Test10", ms: 920), Run(id: "b", name: "Test2", ms: 5120),
        Run(id: "c", name: "alpha", ms: 920), Run(id: "d", name: "Beta", ms: 160),
    ]

    // MARK: Sorting

    func testHeaderClickCyclesAscendingDescendingUnsorted() {
        let asc = HzDataGridLogic.nextSort(nil, clicking: "ms")
        XCTAssertEqual(asc, HzSortState("ms", .asc))
        let desc = HzDataGridLogic.nextSort(asc, clicking: "ms")
        XCTAssertEqual(desc, HzSortState("ms", .desc))
        XCTAssertNil(HzDataGridLogic.nextSort(desc, clicking: "ms"), "the third click clears the sort")
        XCTAssertEqual(HzDataGridLogic.nextSort(desc, clicking: "name"), HzSortState("name", .asc),
                       "another column starts ascending")
    }

    func testSortOrdersNumbersNumericallyAndKeepsTiesStable() {
        let value: (Run) -> HzGridValue = { .number($0.ms) }
        XCTAssertEqual(HzDataGridLogic.sorted(runs, by: HzSortState("ms", .asc), value: value).map(\.id),
                       ["d", "a", "c", "b"], "equal durations keep their order")
        XCTAssertEqual(HzDataGridLogic.sorted(runs, by: HzSortState("ms", .desc), value: value).map(\.id),
                       ["b", "a", "c", "d"], "descending keeps ties in their original order too")
        XCTAssertEqual(HzDataGridLogic.sorted(runs, by: nil, value: value).map(\.id), ["a", "b", "c", "d"])
        XCTAssertEqual(HzDataGridLogic.sorted(runs, by: HzSortState("ms"), value: nil).map(\.id), ["a", "b", "c", "d"],
                       "a column without a value does not sort")
    }

    func testTextSortsNumericAwareAndCaseInsensitive() {
        let sorted = HzDataGridLogic.sorted(runs, by: HzSortState("name"), value: { .text($0.name) }).map(\.name)
        XCTAssertEqual(sorted, ["alpha", "Beta", "Test2", "Test10"])
        XCTAssertEqual(HzGridValue.number(1240).text, "1240")
        XCTAssertEqual(HzGridValue.number(0.5).text, "0.5")
    }

    // MARK: Selection

    func testSelectAllShowsPartialSelectionAndToggles() {
        let ids = ["r1", "r2", "r3"]
        XCTAssertEqual(HzDataGridLogic.selectAllState(rows: ids, selected: []), .unchecked)
        XCTAssertEqual(HzDataGridLogic.selectAllState(rows: ids, selected: ["r2"]), .indeterminate)
        XCTAssertEqual(HzDataGridLogic.selectAllState(rows: ids, selected: Set(ids)), .checked)
        XCTAssertEqual(HzDataGridLogic.selectAllState(rows: ids, selected: ["gone"]), .unchecked,
                       "ids not among the rows do not count")
        XCTAssertEqual(HzDataGridLogic.toggledAll(rows: ids, selected: ["r2"]), Set(ids), "partial → all")
        XCTAssertEqual(HzDataGridLogic.toggledAll(rows: ids, selected: Set(ids)), [], "all → none")
        XCTAssertEqual(HzDataGridLogic.toggled("r1", in: ["r2"]), ["r1", "r2"])
        XCTAssertEqual(HzDataGridLogic.toggled("r2", in: ["r2"]), [])
    }

    // MARK: Keyboard

    func testArrowsHomeEndAndPagesMoveAndClamp() {
        let ids = (0..<20).map { "r\($0)" }
        XCTAssertEqual(HzListNavigation.target(.down, from: "r0", in: ids), "r1")
        XCTAssertEqual(HzListNavigation.target(.up, from: "r0", in: ids), "r0", "arrows clamp at the top")
        XCTAssertEqual(HzListNavigation.target(.down, from: "r19", in: ids), "r19", "and at the bottom")
        XCTAssertEqual(HzListNavigation.target(.home, from: "r7", in: ids), "r0")
        XCTAssertEqual(HzListNavigation.target(.end, from: "r7", in: ids), "r19")
        XCTAssertEqual(HzListNavigation.target(.pageDown, from: "r2", in: ids, page: 7), "r9")
        XCTAssertEqual(HzListNavigation.target(.pageDown, from: "r15", in: ids, page: 7), "r19")
        XCTAssertEqual(HzListNavigation.target(.pageUp, from: "r9", in: ids, page: 7), "r2")
        XCTAssertEqual(HzListNavigation.target(.pageUp, from: "r3", in: ids, page: 7), "r0")
        XCTAssertEqual(HzListNavigation.target(.down, from: nil, in: ids), "r1", "no focus acts from the first row")
        XCTAssertNil(HzListNavigation.target(.down, from: nil, in: [String]()))
        XCTAssertEqual(HzListKey(.pageDown), .pageDown)
        XCTAssertNil(HzListKey(.space))
    }

    func testPageSizeIsTheWholeRowsInTheViewport() {
        XCTAssertEqual(HzDataGridLayout.pageSize(viewport: 266, rowHeight: 36), 7)
        XCTAssertEqual(HzDataGridLayout.pageSize(viewport: 10, rowHeight: 36), 1)
        XCTAssertEqual(HzDataGridLayout.pageSize(viewport: 0, rowHeight: 0), 1)
    }

    func testTrackListSkipsDisabledRowsAndTabsToTheSelection() {
        let items = [HzTrackItem("a", label: "Open project", trailing: "Cmd O"),
                     HzTrackItem("b", label: "Recent", description: "6 items"),
                     HzTrackItem("c", label: "Disabled row", disabled: true),
                     HzTrackItem("billing-api", label: "billing-api")]
        let ids = items.map(\.id)
        let disabled: (String) -> Bool = { id in items.first { $0.id == id }!.disabled }
        XCTAssertEqual(HzListNavigation.target(.down, from: "b", in: ids, isDisabled: disabled), "billing-api")
        XCTAssertEqual(HzListNavigation.target(.up, from: "billing-api", in: ids, isDisabled: disabled), "b")
        XCTAssertEqual(HzListNavigation.tabStop(focused: nil, selected: "billing-api", in: ids, isDisabled: disabled),
                       "billing-api", "Tab lands on the selected row")
        XCTAssertEqual(HzListNavigation.tabStop(focused: "b", selected: "billing-api", in: ids, isDisabled: disabled),
                       "b", "until focus moved")
        XCTAssertEqual(HzListNavigation.tabStop(focused: "c", selected: nil, in: ids, isDisabled: disabled), "a",
                       "a disabled row never takes the tab stop")
        XCTAssertNil(HzListNavigation.target(.down, from: "c", in: ["c"], isDisabled: disabled))
        XCTAssertEqual(HzTrackItem.demo.map(\.id).first, "kotlin-service")
    }

    // MARK: Columns

    func testFlexibleColumnsShareTheFreeSpaceAboveTheirMinimums() {
        // The story: select column, Test (min 180), Status 110, Duration 120, Owner (min 150), Updated 110 in 1142.
        let specs = [HzDataGridLayout.Spec(minWidth: 180), .init(width: 110), .init(width: 120),
                     .init(minWidth: 150), .init(width: 110)]
        XCTAssertEqual(HzDataGridLayout.minimumWidth(specs, selectable: true), 710)
        XCTAssertEqual(HzDataGridLayout.columnWidths(specs, available: 1142 - 40), [381, 110, 120, 381, 110])
        // Too narrow: flexible columns keep their minimums (the row overflows and scrolls).
        XCTAssertEqual(HzDataGridLayout.columnWidths(specs, available: 558), [180, 110, 120, 150, 110])
        // One flexible column pinned at its minimum, the other takes the rest.
        let uneven = [HzDataGridLayout.Spec(minWidth: 300), .init(), .init(width: 100)]
        XCTAssertEqual(HzDataGridLayout.columnWidths(uneven, available: 500), [300, 100, 100])
        XCTAssertEqual(HzDataGridLayout.columnWidths(uneven, available: 800), [350, 350, 100])
        XCTAssertEqual(HzDataGridLayout.columnWidths([.init(minWidth: 20)], available: 40), [60],
                       "no column is narrower than 60")
    }

    func testResizeFollowsTheDragAndClamps() {
        XCTAssertEqual(HzDataGridLayout.resized(120, by: 40, minWidth: nil), 160)
        XCTAssertEqual(HzDataGridLayout.resized(120, by: -100, minWidth: nil), 60, "never under 60")
        XCTAssertEqual(HzDataGridLayout.resized(200, by: -100, minWidth: 180), 180, "never under the column's minimum")
        XCTAssertEqual(HzDataGridLayout.resized(120, by: HzDataGridLayout.keyStep, minWidth: nil), 128,
                       "an arrow key steps 8")
    }

    // MARK: Rows

    func testVisibleRowRange() {
        XCTAssertEqual(HzDataGridLayout.visibleRows(offset: 0, viewport: 266, rowHeight: 36, count: 12), 0..<8)
        XCTAssertEqual(HzDataGridLayout.visibleRows(offset: 100, viewport: 266, rowHeight: 36, count: 1000), 2..<11)
        XCTAssertEqual(HzDataGridLayout.visibleRows(offset: 0, viewport: 266, rowHeight: 36, count: 3), 0..<3)
        XCTAssertEqual(HzDataGridLayout.visibleRows(offset: 0, viewport: 0, rowHeight: 36, count: 3), 0..<0)
    }

    /// Only the rows on screen are built: a 5 000 row grid capped at 300 evaluates a few dozen cells.
    func testRowsAreBuiltLazily() {
        final class Counter { var built = Set<String>() }
        let counter = Counter()
        let rows = (0..<5000).map { Run(id: "r\($0)", name: "Test\($0)", ms: Double($0)) }
        let columns = [HzDataGridColumn<Run>("name", header: "Test", value: { .text($0.name) }) { row in
            let _ = counter.built.insert(row.id)
            Text(row.name)
        }]
        let host = NSHostingView(rootView: HzDataGrid(columns: columns, rows: rows, maxHeight: 300).frame(width: 600))
        let window = NSWindow(contentRect: NSRect(x: 0, y: 0, width: 600, height: 400), styleMask: [.borderless],
                              backing: .buffered, defer: false)
        window.contentView = host
        host.layoutSubtreeIfNeeded()
        RunLoop.main.run(until: Date().addingTimeInterval(0.2))
        XCTAssertGreaterThan(counter.built.count, 0, "the visible rows are built")
        XCTAssertLessThan(counter.built.count, 60, "rows far below the viewport are not built")
        XCTAssertFalse(counter.built.contains("r4999"))
        XCTAssertEqual(host.fittingSize.height, 300, accuracy: 0.5, "maxHeight caps the grid")
        window.contentView = nil
    }

    func testEmptyGridShowsTheEmptyStateUnderTheHeader() {
        let empty = HzDataGrid(columns: [HzDataGridColumn<Run>("name", header: "Test", value: { .text($0.name) })],
                               rows: [], emptyState: "No test runs yet")
        let size = NSHostingView(rootView: empty.frame(width: 560).hzStaticRendering()).fittingSize
        // web: border 2 + header 32 + the cell (24 + sm line 16 + 24).
        XCTAssertEqual(size.height, 98, accuracy: 0.5)
        XCTAssertEqual(HzDataGridLogic.selectAllState(rows: [String](), selected: []), .unchecked)
    }
}
