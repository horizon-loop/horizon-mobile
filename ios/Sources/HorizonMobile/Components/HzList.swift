#if os(iOS)
import SwiftUI

/// The 32pt lead tile of a row (radius 10, 18pt icon), tinted by tone. `large` is the 44pt sheet header tile (r14).
public struct HzRowLead: View {
    let icon: HzIcon
    let tone: HzTone
    let large: Bool
    @Environment(\.hzTheme) private var theme

    public init(_ icon: HzIcon, tone: HzTone = .neutral, large: Bool = false) {
        self.icon = icon
        self.tone = tone
        self.large = large
    }

    public var body: some View {
        let (tint, fg) = theme.tone(tone)
        let side = large ? HzTokens.Size.leadLarge : HzTokens.Size.rowLead
        HzIconView(icon, size: large ? HzTokens.Size.icon : HzTokens.Size.iconSmall)
            .foregroundStyle(fg)
            .frame(width: side, height: side)
            .background(RoundedRectangle(cornerRadius: large ? HzTokens.Radius.leadLarge : HzTokens.Radius.rowLead,
                                         style: .circular).fill(tint))
    }
}

/// The text column of a row: a one-line title (500 16/22) over an optional one-line muted subtitle (14/20).
public struct HzRowText<Below: View>: View {
    let title: String
    let subtitle: String?
    let titleStyle: HzTypeStyle
    let subtitleStyle: HzTypeStyle
    let below: Below
    @Environment(\.hzTheme) private var theme

    public init(_ title: String, subtitle: String? = nil, titleStyle: HzTypeStyle = HzTokens.Typography.bodyStrong,
                subtitleStyle: HzTypeStyle = HzTokens.Typography.footnote, @ViewBuilder below: () -> Below) {
        self.title = title
        self.subtitle = subtitle
        self.titleStyle = titleStyle
        self.subtitleStyle = subtitleStyle
        self.below = below()
    }

    public var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(title).hzFont(titleStyle).foregroundStyle(theme.colors.fg)
            if let subtitle {
                Text(subtitle).hzFont(subtitleStyle).foregroundStyle(theme.colors.muted)
            }
            below
        }
        .lineLimit(1)
        .truncationMode(.tail)
    }
}

extension HzRowText where Below == EmptyView {
    public init(_ title: String, subtitle: String? = nil, titleStyle: HzTypeStyle = HzTokens.Typography.bodyStrong,
                subtitleStyle: HzTypeStyle = HzTokens.Typography.footnote) {
        self.init(title, subtitle: subtitle, titleStyle: titleStyle, subtitleStyle: subtitleStyle) { EmptyView() }
    }
}

/// Where a row's separator starts (60 after a lead tile, 16 without); rows publish it, `HzListGroup` draws it.
public struct HzRowSeparatorInsetKey: PreferenceKey {
    public static let defaultValue: CGFloat? = nil
    public static func reduce(value: inout CGFloat?, nextValue: () -> CGFloat?) { value = value ?? nextValue() }
}

/// A list row: min 56 tall, padding 8 16, gap 12, centred: lead tile, text column, trailing slot, chevron.
/// In an `HzListGroup`, rows after the first get a hairline from the text edge (x 60, or 16 without a lead).
public struct HzRow<Content: View, Trailing: View>: View {
    let lead: HzRowLead?
    let chevron: HzIcon?
    let action: (() -> Void)?
    let content: Content
    let trailing: Trailing
    @Environment(\.hzTheme) private var theme

    /// `chevron`: `.chevronRight` for drill-in rows, `.chevronDown` for expanded sections.
    public init(lead: HzRowLead? = nil, chevron: HzIcon? = nil, action: (() -> Void)? = nil,
                @ViewBuilder content: () -> Content, @ViewBuilder trailing: () -> Trailing) {
        self.lead = lead
        self.chevron = chevron
        self.action = action
        self.content = content()
        self.trailing = trailing()
    }

    public var body: some View {
        if let action {
            Button(action: action) { row }
                .buttonStyle(HzPressStyle(shape: Rectangle(), scales: false))
        } else {
            row
        }
    }

    private var row: some View {
        HStack(spacing: 12) {
            if let lead { lead.hzAuditTag("row.lead", radius: HzTokens.Radius.rowLead) }
            content
                .frame(maxWidth: .infinity, alignment: .leading)
                .hzAuditTag("row.text")
            HStack(spacing: 12) {
                trailing
                if let chevron {
                    HzIconView(chevron, size: HzTokens.Size.iconSmall).foregroundStyle(theme.colors.muted)
                }
            }
            .hzAuditTag("row.trailing")
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .frame(minHeight: HzTokens.Size.row)
        .contentShape(Rectangle())
        .hzAuditTag("row")
        .preference(key: HzRowSeparatorInsetKey.self, value: lead == nil ? 16 : 60)
    }
}

extension HzRow where Content == HzRowText<EmptyView> {
    /// A title/subtitle row.
    public init(_ title: String, subtitle: String? = nil, lead: HzRowLead? = nil, chevron: HzIcon? = nil,
                action: (() -> Void)? = nil, @ViewBuilder trailing: () -> Trailing) {
        self.init(lead: lead, chevron: chevron, action: action, content: { HzRowText(title, subtitle: subtitle) },
                  trailing: trailing)
    }
}

extension HzRow where Content == HzRowText<EmptyView>, Trailing == EmptyView {
    public init(_ title: String, subtitle: String? = nil, lead: HzRowLead? = nil, chevron: HzIcon? = nil,
                action: (() -> Void)? = nil) {
        self.init(lead: lead, chevron: chevron, action: action, content: { HzRowText(title, subtitle: subtitle) },
                  trailing: { EmptyView() })
    }
}

extension HzRow where Trailing == EmptyView {
    public init(lead: HzRowLead? = nil, chevron: HzIcon? = nil, action: (() -> Void)? = nil,
                @ViewBuilder content: () -> Content) {
        self.init(lead: lead, chevron: chevron, action: action, content: content, trailing: { EmptyView() })
    }
}

/// A flat card group of rows (r16, card ring + lit edge, clipped). Rows after the first get hairlines; other
/// children (hunks, code) draw their own.
public struct HzListGroup<Content: View>: View {
    let content: Content
    @Environment(\.hzTheme) private var theme

    public init(@ViewBuilder content: () -> Content) { self.content = content() }

    public var body: some View {
        let shape = RoundedRectangle(cornerRadius: HzTokens.Radius.card, style: .circular)
        _VariadicView.Tree(HzListGroupLayout()) { content }
            .clipShape(shape)
            .hzDepth(theme.depths.card, in: shape)
    }
}

private struct HzListGroupLayout: _VariadicView_UnaryViewRoot {
    func body(children: _VariadicView.Children) -> some View {
        let first = children.first?.id
        VStack(spacing: 0) {
            ForEach(children) { child in
                HzSeparated(following: child.id != first) { child }
            }
        }
    }
}

private struct HzSeparated<Content: View>: View {
    let following: Bool
    @ViewBuilder let content: Content
    @Environment(\.hzTheme) private var theme

    var body: some View {
        content.overlayPreferenceValue(HzRowSeparatorInsetKey.self, alignment: .top) { inset in
            if following, let inset {
                theme.colors.hair.frame(height: 1).padding(.leading, inset)
            }
        }
    }
}

/// A flat card: r16, card ring and lit edge, 16 padding (text ≥ 16 from the edge).
public struct HzCard<Content: View>: View {
    let padding: CGFloat
    let content: Content
    @Environment(\.hzTheme) private var theme

    public init(padding: CGFloat = 16, @ViewBuilder content: () -> Content) {
        self.padding = padding
        self.content = content()
    }

    public var body: some View {
        let shape = RoundedRectangle(cornerRadius: HzTokens.Radius.card, style: .circular)
        content
            .padding(padding)
            .frame(maxWidth: .infinity, alignment: .leading)
            .clipShape(shape)
            .hzDepth(theme.depths.card, in: shape)
    }
}

/// A mono caps section label (500 12/16, +0.06em), 4pt in from the content edge, 24 above and 8 below.
public struct HzSectionLabel: View {
    let text: String
    let top: CGFloat
    @Environment(\.hzTheme) private var theme

    public init(_ text: String, top: CGFloat = HzTokens.Space.labelTop) {
        self.text = text
        self.top = top
    }

    public var body: some View {
        Text(text)
            .hzFont(HzTokens.Typography.sectionLabel)
            .foregroundStyle(theme.colors.muted)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 4)
            .padding(.top, top)
            .padding(.bottom, HzTokens.Space.labelBottom)
            .accessibilityAddTraits(.isHeader)
    }
}

/// The large title header (700 32/38, −0.02em) with an optional muted summary line (15/20) 4pt below.
public struct HzLargeTitle: View {
    let title: String
    let subtitle: String?
    @Environment(\.hzTheme) private var theme

    public init(_ title: String, subtitle: String? = nil) {
        self.title = title
        self.subtitle = subtitle
    }

    public var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title).hzFont(HzTokens.Typography.largeTitle).foregroundStyle(theme.colors.fg)
                .accessibilityAddTraits(.isHeader)
            if let subtitle {
                Text(subtitle).hzFont(HzTokens.Typography.subhead).foregroundStyle(theme.colors.muted)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}
#endif
