#if os(iOS)
import SwiftUI

public enum HzSheetStyle: Sendable {
    /// Docked to the bottom edge: top corners 28, background runs under the home indicator.
    case docked
    /// A free-standing card with all corners 28 (component galleries).
    case floating
    /// Inside a system sheet: the presentation paints the background and corners.
    case presented
}

/// The Horizon sheet panel: grab handle (36×5), 8 top padding, 20 side margins, content, actions last.
public struct HzSheet<Content: View>: View {
    let style: HzSheetStyle
    let content: Content
    @Environment(\.hzTheme) private var theme

    public init(style: HzSheetStyle = .docked, @ViewBuilder content: () -> Content) {
        self.style = style
        self.content = content()
    }

    public var body: some View {
        VStack(spacing: 0) {
            Capsule()
                .fill(theme.colors.grab)
                .frame(width: HzTokens.Size.grabWidth, height: HzTokens.Size.grabHeight)
                .padding(.bottom, 16)
                .accessibilityHidden(true)
            content
        }
        .padding(.top, 8)
        .padding(.horizontal, HzTokens.Space.sheetMargin)
        .padding(.bottom, style == .floating ? HzTokens.Space.sheetMargin : 16)
        .frame(maxWidth: .infinity)
        .background {
            switch style {
            case .docked:
                HzDepthPaint(depth: theme.depths.sheet,
                             shape: UnevenRoundedRectangle(topLeadingRadius: HzTokens.Radius.sheet,
                                                           topTrailingRadius: HzTokens.Radius.sheet, style: .circular))
                    .ignoresSafeArea(edges: .bottom)
            case .floating:
                HzDepthPaint(depth: theme.depths.sheet,
                             shape: RoundedRectangle(cornerRadius: HzTokens.Radius.sheet, style: .circular))
            case .presented:
                EmptyView()
            }
        }
    }
}

/// The dimming layer under a docked sheet.
public struct HzScrim: View {
    @Environment(\.hzTheme) private var theme
    public init() {}
    public var body: some View { theme.colors.scrim.ignoresSafeArea() }
}

extension View {
    /// Presents `content` in an `HzSheet` with native sheet behaviour: drag to dismiss, a detent sized to the
    /// content (and `.large`), the system scrim, Horizon background, 28pt corners and the Horizon grab handle.
    public func hzSheet<Content: View>(isPresented: Binding<Bool>, onDismiss: (() -> Void)? = nil,
                                       @ViewBuilder content: @escaping () -> Content) -> some View {
        modifier(HzSheetPresenter(isPresented: isPresented, onDismiss: onDismiss, sheet: content))
    }
}

private struct HzSheetPresenter<Sheet: View>: ViewModifier {
    @Binding var isPresented: Bool
    let onDismiss: (() -> Void)?
    let sheet: () -> Sheet
    @Environment(\.hzTheme) private var theme
    @State private var height: CGFloat = 420

    func body(content: Content) -> some View {
        content.sheet(isPresented: $isPresented, onDismiss: onDismiss) {
            HzSheet(style: .presented, content: sheet)
                .fixedSize(horizontal: false, vertical: true)
                .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { height = $0 }
                .frame(maxHeight: .infinity, alignment: .top)
                .presentationDetents([.height(height), .large])
                .presentationCornerRadius(HzTokens.Radius.sheet)
                .presentationBackground(theme.colors.sheet)
                .presentationDragIndicator(.hidden)
                .hzTheme(theme)
        }
    }
}
#endif
