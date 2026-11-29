#if os(macOS)
import HorizonCore
import HorizonDesktop
import SwiftUI

typealias T = HzDesktopTokens

/// The web playground's section page: canvas, 32 padding, the title (xl semibold), then the specimens in a grid of
/// columns at least 340 wide, 20 apart (`playground/src/Section.tsx`).
struct GallerySectionPage<Content: View>: View {
    let title: String
    let content: Content
    @Environment(\.hzDesktopTheme) private var theme

    init(_ title: String, @ViewBuilder content: () -> Content) {
        self.title = title
        self.content = content()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: T.Space.s24) {
            Text(title)
                .hzFont(HzDesktopTextStyle(T.Typography.xl, weight: T.Typography.Weight.semibold))
                .foregroundStyle(theme.colors.fg)
            GalleryGrid(minColumn: 340, spacing: T.Space.s20) { content }
        }
        .padding(T.Space.s32)
        .frame(maxWidth: .infinity, alignment: .topLeading)
        .background(theme.colors.canvas)
    }
}

/// One specimen card: surface, elevation 1, card radius, 20 padding, an uppercase xs label 16 above the content.
/// `wide` spans the whole grid row.
struct Specimen<Content: View>: View {
    let label: String
    let content: Content
    @Environment(\.hzDesktopTheme) private var theme

    init(_ label: String, @ViewBuilder content: () -> Content) {
        self.label = label
        self.content = content()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: T.Space.s16) {
            Text(label)
                .hzFont(HzDesktopTextStyle(T.Typography.xs, tracking: T.Typography.Tracking.wide, uppercase: true))
                .foregroundStyle(theme.colors.fgSubtle)
            content
        }
        .padding(T.Space.s20)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .hzBoxShadow(theme.shadows.elevation1, fill: .color(theme.colors.surface),
                     in: RoundedRectangle(cornerRadius: T.Radius.card, style: .circular))
    }
}

/// Marks a grid item as spanning the whole row (CSS `grid-column: 1 / -1`).
struct GalleryWide: LayoutValueKey {
    static let defaultValue = false
}

extension View {
    func galleryWide() -> some View { layoutValue(key: GalleryWide.self, value: true) }
}

/// CSS `grid-template-columns: repeat(auto-fill, minmax(<minColumn>px, 1fr))` with `gap: <spacing>`: as many equal
/// columns as fit, items placed in order, wide items on their own row, each row as tall as its tallest item (items
/// stretch to it, as grid items do).
struct GalleryGrid: Layout {
    let minColumn: CGFloat
    let spacing: CGFloat

    struct Placement {
        var frame: CGRect
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        // An unbounded (nil or infinite) proposal asks for the ideal size: one column.
        let width = proposal.width.flatMap { $0.isFinite ? $0 : nil } ?? minColumn
        let rows = place(subviews, width: width)
        return CGSize(width: width, height: rows.last.map { $0.frame.maxY } ?? 0)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        for (subview, placement) in zip(subviews, place(subviews, width: bounds.width)) {
            let frame = placement.frame.offsetBy(dx: bounds.minX, dy: bounds.minY)
            subview.place(at: frame.origin, proposal: ProposedViewSize(frame.size))
        }
    }

    private func place(_ subviews: Subviews, width: CGFloat) -> [Placement] {
        let columns = max(1, Int(((width + spacing) / (minColumn + spacing)).rounded(.down)))
        let column = (width - spacing * CGFloat(columns - 1)) / CGFloat(columns)
        var placements: [Placement] = []
        var row: [(index: Int, x: CGFloat, width: CGFloat)] = []
        var y: CGFloat = 0
        var nextColumn = 0

        func flush() {
            guard !row.isEmpty else { return }
            let height = row.map { subviews[$0.index].sizeThatFits(ProposedViewSize(width: $0.width, height: nil)).height }
                .max() ?? 0
            for cell in row { placements[cell.index].frame = CGRect(x: cell.x, y: y, width: cell.width, height: height) }
            y += height + spacing
            row = []
            nextColumn = 0
        }

        for (index, subview) in subviews.enumerated() {
            placements.append(Placement(frame: .zero))
            if subview[GalleryWide.self] {
                flush()
                row = [(index, 0, width)]
                flush()
            } else {
                row.append((index, CGFloat(nextColumn) * (column + spacing), column))
                nextColumn += 1
                if nextColumn == columns { flush() }
            }
        }
        flush()
        return placements
    }
}

/// A sample surface over its caption (mono xs, subtle), like the web's swatches.
struct Captioned<Content: View>: View {
    let caption: String
    let content: Content
    @Environment(\.hzDesktopTheme) private var theme

    init(_ caption: String, @ViewBuilder content: () -> Content) {
        self.caption = caption
        self.content = content()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: T.Space.s6) {
            content
            Text(caption)
                .hzFont(HzDesktopTextStyle(T.Typography.xs, family: .mono))
                .foregroundStyle(theme.colors.fgSubtle)
                .lineLimit(1)
                .truncationMode(.tail)
        }
    }
}

extension HzDesktopTextStyle {
    static let sm = HzDesktopTextStyle(T.Typography.sm)
    static let base = HzDesktopTextStyle(T.Typography.base)
    static let md = HzDesktopTextStyle(T.Typography.md)
}
#endif
