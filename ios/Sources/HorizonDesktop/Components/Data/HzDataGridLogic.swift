#if os(macOS)
import Foundation
import SwiftUI

/// A column's alignment (web `align`).
public enum HzColumnAlign: String, Sendable, CaseIterable {
    case left, right, center

    var frame: Alignment {
        switch self {
        case .left: return .leading
        case .right: return .trailing
        case .center: return .center
        }
    }
}

/// Sort direction (web `"asc" | "desc"`).
public enum HzSortDirection: String, Sendable, CaseIterable { case asc, desc }

/// The column a grid is sorted by and the direction (web `SortState`; nil is unsorted).
public struct HzSortState: Sendable, Equatable {
    public var key: String
    public var direction: HzSortDirection

    public init(_ key: String, _ direction: HzSortDirection = .asc) {
        self.key = key
        self.direction = direction
    }
}

/// A cell's sortable value (web accessor result `string | number`): numbers compare numerically, text with
/// numeric-aware ordering ("Test2" before "Test10").
public enum HzGridValue: Sendable, Equatable {
    case number(Double)
    case text(String)

    /// The text a cell shows for the value (web `String(value)`).
    public var text: String {
        switch self {
        case .text(let s): return s
        case .number(let n):
            return n.rounded() == n && abs(n) < 1e15 ? String(Int64(n)) : String(n)
        }
    }
}

/// Column-width math of `HzDataGrid` (web grid template): fixed columns take their width (or the width the user
/// dragged them to), the others `minmax(max(60, minWidth), 1fr)`; the select column is 40. When the grid is narrower
/// than the sum of the minimums, rows keep that sum and the grid scrolls sideways.
public enum HzDataGridLayout {
    /// The narrowest a column gets (web `MIN_RESIZE`).
    public static let minColumn: CGFloat = 60
    /// Width change per arrow key on a resize handle (web `KEY_STEP`).
    public static let keyStep: CGFloat = 8
    /// The checkbox column (web `SELECT_COL`).
    public static let selectColumn: CGFloat = 40

    /// One column's sizing: a fixed `width`, else flexible from `minWidth`.
    public struct Spec: Sendable, Equatable {
        public var width: CGFloat?
        public var minWidth: CGFloat?

        public init(width: CGFloat? = nil, minWidth: CGFloat? = nil) {
            self.width = width
            self.minWidth = minWidth
        }

        /// A flexible column's minimum (web `Math.max(MIN_RESIZE, minWidth)`).
        var flexMin: CGFloat { max(HzDataGridLayout.minColumn, minWidth ?? HzDataGridLayout.minColumn) }
        /// What the column needs at least.
        var minimum: CGFloat { width ?? flexMin }
    }

    /// The narrowest a row gets (web `minTotal`).
    public static func minimumWidth(_ specs: [Spec], selectable: Bool) -> CGFloat {
        (selectable ? selectColumn : 0) + specs.reduce(0) { $0 + $1.minimum }
    }

    /// Each column's width in a row `available` wide (without the select column), as CSS grid resolves
    /// `minmax(min, 1fr)`: the free space is shared equally between the flexible columns; one whose share would be
    /// under its minimum keeps its minimum and the rest share what is left.
    public static func columnWidths(_ specs: [Spec], available: CGFloat) -> [CGFloat] {
        var widths = specs.map { $0.width ?? 0 }
        var flexible = Set(specs.indices.filter { specs[$0].width == nil })
        var free = available - specs.compactMap(\.width).reduce(0, +)
        while !flexible.isEmpty {
            let share = max(0, free) / CGFloat(flexible.count)
            let pinned = flexible.filter { specs[$0].flexMin > share }
            if pinned.isEmpty {
                for i in flexible { widths[i] = share }
                break
            }
            for i in pinned {
                widths[i] = specs[i].flexMin
                free -= specs[i].flexMin
                flexible.remove(i)
            }
        }
        return widths
    }

    /// A resized column's width: the start width moved by `delta`, never under 60 or the column's `minWidth`.
    public static func resized(_ width: CGFloat, by delta: CGFloat, minWidth: CGFloat?) -> CGFloat {
        max(minColumn, minWidth ?? 0, width + delta)
    }

    /// The rows a viewport shows: those overlapping `offset ..< offset + viewport` (rows `rowHeight` tall).
    public static func visibleRows(offset: CGFloat, viewport: CGFloat, rowHeight: CGFloat, count: Int) -> Range<Int> {
        guard count > 0, rowHeight > 0, viewport > 0 else { return 0..<0 }
        let first = min(count, max(0, Int((offset / rowHeight).rounded(.down))))
        let end = min(count, max(first, Int(((offset + viewport) / rowHeight).rounded(.up))))
        return first..<end
    }

    /// Rows per Page Up / Page Down: the rows that fit the viewport whole (at least 1).
    public static func pageSize(viewport: CGFloat, rowHeight: CGFloat) -> Int {
        guard rowHeight > 0 else { return 1 }
        return max(1, Int((viewport / rowHeight).rounded(.down)))
    }
}

/// Sorting and selection rules of `HzDataGrid` (web `DataGrid`).
public enum HzDataGridLogic {
    /// What clicking a header does to the sort: another column sorts ascending, then the same column descending,
    /// then unsorted.
    public static func nextSort(_ current: HzSortState?, clicking key: String) -> HzSortState? {
        guard let current, current.key == key else { return HzSortState(key, .asc) }
        return current.direction == .asc ? HzSortState(key, .desc) : nil
    }

    /// Orders two cell values (numbers numerically, else text with numeric-aware, locale ordering).
    public static func compare(_ a: HzGridValue?, _ b: HzGridValue?) -> ComparisonResult {
        if case .number(let x)? = a, case .number(let y)? = b {
            return x < y ? .orderedAscending : x > y ? .orderedDescending : .orderedSame
        }
        return (a?.text ?? "").localizedStandardCompare(b?.text ?? "")
    }

    /// `rows` in `sort` order through `value` (stable: equal values keep their order); unsorted when `sort` is nil or
    /// names no sortable value.
    public static func sorted<Row>(_ rows: [Row], by sort: HzSortState?, value: ((Row) -> HzGridValue)?) -> [Row] {
        guard let sort, let value else { return rows }
        let keyed = rows.enumerated().map { ($0.offset, $0.element, value($0.element)) }
        return keyed.sorted { a, b in
            var order = compare(a.2, b.2)
            if sort.direction == .desc && order != .orderedSame {
                order = order == .orderedAscending ? .orderedDescending : .orderedAscending
            }
            return order == .orderedSame ? a.0 < b.0 : order == .orderedAscending
        }.map(\.1)
    }

    /// The select-all box: off with none picked, on with every row picked, mixed between.
    public static func selectAllState<ID: Hashable>(rows ids: [ID], selected: Set<ID>) -> HzCheckedState {
        let picked = ids.filter(selected.contains).count
        return picked == 0 ? .unchecked : picked == ids.count ? .checked : .indeterminate
    }

    /// Clicking select-all: everything when not all rows are picked, else nothing.
    public static func toggledAll<ID: Hashable>(rows ids: [ID], selected: Set<ID>) -> Set<ID> {
        selectAllState(rows: ids, selected: selected) == .checked ? [] : Set(ids)
    }

    /// Toggling one row's box (or Space on it).
    public static func toggled<ID: Hashable>(_ id: ID, in selected: Set<ID>) -> Set<ID> {
        var out = selected
        if out.contains(id) { out.remove(id) } else { out.insert(id) }
        return out
    }
}
#endif
