#if os(iOS)
import SwiftUI

private struct HzStaticRenderingKey: EnvironmentKey {
    static let defaultValue = false
}

extension EnvironmentValues {
    /// True under an offscreen renderer (`ImageRenderer` cannot draw UIKit-backed views such as scroll views and
    /// text fields): Horizon containers swap in plain SwiftUI equivalents that look the same at rest.
    public var hzStaticRendering: Bool {
        get { self[HzStaticRenderingKey.self] }
        set { self[HzStaticRenderingKey.self] = newValue }
    }
}

extension View {
    /// Marks this subtree as rendered offscreen (screenshot tests, thumbnails).
    public func hzStaticRendering(_ enabled: Bool = true) -> some View {
        environment(\.hzStaticRendering, enabled)
    }
}

/// A scroll view whose content runs under the bottom safe area (floating trays sit over it). Offscreen it renders
/// the content leading/top-aligned and clipped, as the scroll view shows it at rest.
public struct HzScroll<Content: View>: View {
    let axis: Axis
    let content: Content
    @Environment(\.hzStaticRendering) private var isStatic

    public init(_ axis: Axis = .vertical, @ViewBuilder content: () -> Content) {
        self.axis = axis
        self.content = content()
    }

    public var body: some View {
        if isStatic {
            switch axis {
            case .vertical:
                // Run the content on under the bottom safe area (as a scroll view does) without ignoring the safe
                // area, which would also move this view's siblings.
                GeometryReader { proxy in
                    VStack(spacing: 0) { content }
                        .fixedSize(horizontal: false, vertical: true)
                        .frame(width: proxy.size.width, height: proxy.size.height + proxy.safeAreaInsets.bottom,
                               alignment: .top)
                        .clipped()
                }
            case .horizontal:
                HStack(spacing: 0) { content }
                    .fixedSize(horizontal: true, vertical: false)
                    .frame(minWidth: 0, maxWidth: .infinity, alignment: .leading)  // min + max: take the proposal
                    .clipped()
            }
        } else {
            ScrollView(axis == .vertical ? .vertical : .horizontal) { content }
                .scrollIndicators(.hidden)
        }
    }
}
#endif
