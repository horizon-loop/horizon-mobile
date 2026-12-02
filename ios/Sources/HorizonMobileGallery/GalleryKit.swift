#if os(iOS)
import HorizonMobile
import SwiftUI

/// Where the gallery can push.
public enum GalleryRoute: Hashable {
    case session(approve: Bool)
    case review
    case components
    case agentComponents
}

/// Actions a screen can trigger in the app shell (no-ops in screenshots).
struct GalleryActions {
    var push: (GalleryRoute) -> Void = { _ in }
}

private struct GalleryActionsKey: EnvironmentKey {
    static let defaultValue = GalleryActions()
}

extension EnvironmentValues {
    var galleryActions: GalleryActions {
        get { self[GalleryActionsKey.self] }
        set { self[GalleryActionsKey.self] = newValue }
    }
}

/// A screen: background, nav bar (fixed), scrolling content with the 16 screen margin and room for the floating
/// tray at the bottom.
struct GalleryScreen<Nav: View, Content: View>: View {
    let bottomInset: CGFloat
    let nav: Nav
    let content: Content
    @Environment(\.hzTheme) private var theme

    init(bottomInset: CGFloat = HzTokens.Size.contentBottomInset, @ViewBuilder nav: () -> Nav,
         @ViewBuilder content: () -> Content) {
        self.bottomInset = bottomInset
        self.nav = nav()
        self.content = content()
    }

    var body: some View {
        VStack(spacing: 0) {
            nav
            HzScroll {
                VStack(alignment: .leading, spacing: 0) { content }
                    .padding(.horizontal, HzTokens.Space.screenMargin)
                    .padding(.bottom, bottomInset)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .background(theme.colors.bg.ignoresSafeArea())
    }
}

/// A chat bubble from the user: right-aligned, r20 with a 6pt tail corner bottom-right.
struct UserBubble: View {
    let text: String
    let maxWidth: CGFloat
    let depth: KeyPath<HzDepths, HzDepth>?
    @Environment(\.hzTheme) private var theme

    /// `depth`: nil paints the raised fill with the flat card shadow (the session stream).
    init(_ text: String, maxWidth: CGFloat, depth: KeyPath<HzDepths, HzDepth>? = nil) {
        self.text = text
        self.maxWidth = maxWidth
        self.depth = depth
    }

    var body: some View {
        let shape = UnevenRoundedRectangle(topLeadingRadius: HzTokens.Radius.bubble,
                                           bottomLeadingRadius: HzTokens.Radius.bubble,
                                           bottomTrailingRadius: HzTokens.Radius.bubbleTail,
                                           topTrailingRadius: HzTokens.Radius.bubble, style: .circular)
        Text(text)
            .hzFont(HzTokens.Typography.body)
            .foregroundStyle(theme.colors.fg)
            .fixedSize(horizontal: false, vertical: true)
            .padding(.vertical, 12)
            .padding(.horizontal, 16)
            .frame(maxWidth: maxWidth, alignment: .leading)
            .hzDepth(depth.map { theme.depths[keyPath: $0] } ?? theme.depths.card.withFill(of: theme.depths.raised),
                     in: shape)
            .frame(maxWidth: .infinity, alignment: .trailing)
    }
}

/// The 4pt progress track under a running agent's subtitle.
struct ProgressTrack: View {
    let value: CGFloat
    @Environment(\.hzTheme) private var theme

    var body: some View {
        Capsule()
            .fill(theme.sunkenFill)
            .frame(width: 120, height: 4)
            .overlay(alignment: .leading) {
                Capsule().fill(theme.colors.accent).frame(width: 120 * value)
            }
            .clipShape(Capsule())
            .padding(.top, 6)
    }
}

/// The app's four tabs.
enum GalleryTab: Int, CaseIterable {
    case agents, runs, inbox, settings

    static func items(inboxBadge: String?) -> [HzTabItem] {
        [HzTabItem("Agents", icon: .bot), HzTabItem("Runs", icon: .activity),
         HzTabItem("Inbox", icon: .inbox, badge: inboxBadge), HzTabItem("Settings", icon: .gear)]
    }
}

/// Lays children out in rows, wrapping to the next row when one is full (the design's `.wrap`).
struct FlowLayout: Layout {
    var spacing: CGFloat = 8

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = arrange(width: proposal.width ?? .infinity, subviews: subviews)
        let width = rows.map { $0.width }.max() ?? 0
        let height = rows.map(\.height).reduce(0, +) + spacing * CGFloat(max(0, rows.count - 1))
        return CGSize(width: proposal.width ?? width, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var y = bounds.minY
        for row in arrange(width: bounds.width, subviews: subviews) {
            var x = bounds.minX
            for i in row.indices {
                let size = subviews[i].sizeThatFits(.unspecified)
                subviews[i].place(at: CGPoint(x: x, y: y + (row.height - size.height) / 2), proposal: .unspecified)
                x += size.width + spacing
            }
            y += row.height + spacing
        }
    }

    private struct Row {
        var indices: [Int] = []
        var width: CGFloat = 0
        var height: CGFloat = 0
    }

    private func arrange(width: CGFloat, subviews: Subviews) -> [Row] {
        var rows: [Row] = []
        var row = Row()
        for i in subviews.indices {
            let size = subviews[i].sizeThatFits(.unspecified)
            let needed = row.indices.isEmpty ? size.width : row.width + spacing + size.width
            if !row.indices.isEmpty && needed > width {
                rows.append(row)
                row = Row()
            }
            row.width = row.indices.isEmpty ? size.width : row.width + spacing + size.width
            row.height = max(row.height, size.height)
            row.indices.append(i)
        }
        if !row.indices.isEmpty { rows.append(row) }
        return rows
    }
}
#endif
