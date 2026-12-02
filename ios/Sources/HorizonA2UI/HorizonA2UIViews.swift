import A2UICore
import A2UISwiftUI
import SwiftUI

/// The view builders of this platform's kit: HorizonMobile on iOS, HorizonDesktop on macOS.
@MainActor
enum HorizonA2UIViews {
    #if os(iOS)
    static let builders = MobileViews.basic.merging(MobileViews.horizon) { basic, _ in basic }
    static let substitutes = MobileViews.basicSubstitutes.merging(MobileViews.horizonSubstitutes) { basic, _ in basic }
    #elseif os(macOS)
    static let builders = DesktopViews.basic.merging(DesktopViews.horizon) { basic, _ in basic }
    static let substitutes = DesktopViews.basicSubstitutes.merging(DesktopViews.horizonSubstitutes) { basic, _ in basic }
    #else
    static let builders: [String: ComponentViewBuilder] = [:]
    static let substitutes: [String: String] = [:]
    #endif

    /// A component this platform has no view for draws its `child` / `children` (nothing if it has none), so a
    /// newer catalog never breaks a surface; `HorizonA2UITests` fails while any catalog component lacks a view.
    static func builder(for name: String) -> ComponentViewBuilder {
        builders[name] ?? { AnyView(A2UIChildrenOnly(node: $0)) }
    }
}

/// The fallback view: the node's `child` and `children`, stacked.
struct A2UIChildrenOnly: View {
    let node: Node

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            if let child = node.child(for: "child") { ComponentNodeView(node: child) }
            ForEach(node.children(for: "children")) { ComponentNodeView(node: $0) }
        }
    }
}
