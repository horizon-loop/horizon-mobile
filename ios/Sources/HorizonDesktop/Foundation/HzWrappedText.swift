#if os(macOS)
import CoreText
import HorizonCore
import SwiftUI

/// Multi-line text that wraps the way the web does: greedily, at spaces, filling each line before starting the next.
/// SwiftUI's `Text` uses TextKit's "push out" line breaking, which moves a word down to avoid a one-word last line,
/// so the same paragraph breaks differently from the browser. One-line text does not need this.
public struct HzWrappedText: View {
    let text: String
    let style: HzDesktopTextStyle

    public init(_ text: String, style: HzDesktopTextStyle) {
        self.text = text
        self.style = style
    }

    public var body: some View {
        let words = text.split(separator: " ", omittingEmptySubsequences: true).map(String.init)
        HzGreedyLines(space: style.spaceWidth) {
            ForEach(Array(words.enumerated()), id: \.offset) { _, word in
                // Chrome's fractional advances: a Text rounds its width up, and the words of a line drift apart.
                Text(word).hzFont(style).hzExactWidth(style.width(of: word))
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(text)
    }
}

extension HzDesktopTextStyle {
    /// The advance of a space in this style (tracking included), the gap between words of `HzWrappedText`.
    public var spaceWidth: CGFloat {
        HzDesktopFonts.register()
        let font = CTFontCreateWithName(postScriptName as CFString, size, nil)
        var glyph = CGGlyph()
        var space: UniChar = 0x20
        CTFontGetGlyphsForCharacters(font, &space, &glyph, 1)
        var advance = CGSize.zero
        CTFontGetAdvancesForGlyphs(font, .horizontal, &glyph, &advance, 1)
        return advance.width + tracking * size
    }
}

/// Flows words left to right, `space` apart, breaking before a word that would cross the proposed width.
struct HzGreedyLines: Layout {
    let space: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let lines = arrange(subviews, width: proposal.width ?? .infinity)
        return CGSize(width: lines.map(\.width).max() ?? 0, height: lines.map(\.height).reduce(0, +))
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var y = bounds.minY
        for line in arrange(subviews, width: bounds.width) {
            var x = bounds.minX
            for (index, size) in line.items {
                subviews[index].place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(size))
                x += size.width + space
            }
            y += line.height
        }
    }

    private struct Line {
        var items: [(Int, CGSize)] = []
        var width: CGFloat = 0
        var height: CGFloat = 0
    }

    private func arrange(_ subviews: Subviews, width: CGFloat) -> [Line] {
        var lines: [Line] = []
        var line = Line()
        for (index, subview) in subviews.enumerated() {
            let size = subview.sizeThatFits(.unspecified)
            let next = line.items.isEmpty ? size.width : line.width + space + size.width
            if !line.items.isEmpty && next > width + 0.01 {
                lines.append(line)
                line = Line()
            }
            line.width = line.items.isEmpty ? size.width : line.width + space + size.width
            line.height = max(line.height, size.height)
            line.items.append((index, size))
        }
        if !line.items.isEmpty { lines.append(line) }
        return lines
    }
}

extension HzDesktopTextStyle {
    /// The advance width of one line of `text` in this style, unrounded (Chrome lays out fractional widths; SwiftUI
    /// rounds a `Text`'s width up to a point, which drifts rows of labels apart).
    public func width(of text: String) -> CGFloat {
        HzDesktopFonts.register()
        let font = CTFontCreateWithName(postScriptName as CFString, size, nil)
        let string = uppercase ? text.uppercased() : text
        let line = CTLineCreateWithAttributedString(NSAttributedString(
            string: string, attributes: [NSAttributedString.Key(kCTFontAttributeName as String): font]))
        return CGFloat(CTLineGetTypographicBounds(line, nil, nil, nil)) + tracking * size * CGFloat(string.count)
    }
}

extension View {
    /// Reports `width` as this view's width (a one-line label's exact advance) while drawing it at its own size.
    /// `truncates`: offered less than `width`, the label takes what it is offered and truncates (a `lineLimit(1)`
    /// text), instead of keeping its width.
    public func hzExactWidth(_ width: CGFloat, truncates: Bool = false) -> some View {
        HzExactWidth(width: width, truncates: truncates) { self.fixedSize(horizontal: !truncates, vertical: true) }
    }
}

private struct HzExactWidth: Layout {
    let width: CGFloat
    let truncates: Bool

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let shown = truncates ? min(width, proposal.width ?? width) : width
        return CGSize(width: shown, height: subviews.first?.sizeThatFits(.unspecified).height ?? 0)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        // At its full width the label draws at its own (rounded-up) size; narrower, it truncates to the bounds.
        let full = !truncates || bounds.width >= width - 0.01
        subviews.first?.place(at: bounds.origin,
                              proposal: full ? .unspecified : ProposedViewSize(width: bounds.width, height: nil))
    }
}
#endif
