import HorizonCore
import SwiftUI

/// The resolved desktop theme: colours, shadow recipes and gradients for light or dark.
public struct HzDesktopTheme: Sendable {
    public let isDark: Bool
    public let colors: HzDesktopColors
    public let shadows: HzDesktopShadows
    public let gradients: HzDesktopGradients

    public static let light = HzDesktopTheme(isDark: false, colors: HzDesktopTokens.Color.light,
                                             shadows: HzDesktopTokens.Depth.light,
                                             gradients: HzDesktopTokens.Gradient.light)
    public static let dark = HzDesktopTheme(isDark: true, colors: HzDesktopTokens.Color.dark,
                                            shadows: HzDesktopTokens.Depth.dark,
                                            gradients: HzDesktopTokens.Gradient.dark)

    public static func of(_ scheme: ColorScheme) -> HzDesktopTheme { scheme == .dark ? .dark : .light }

    /// `light` or `dark`, as in file names and the web's theme attribute.
    public var name: String { isDark ? "dark" : "light" }
}

private struct HzDesktopThemeKey: EnvironmentKey {
    static let defaultValue = HzDesktopTheme.light
}

extension EnvironmentValues {
    public var hzDesktopTheme: HzDesktopTheme {
        get { self[HzDesktopThemeKey.self] }
        set { self[HzDesktopThemeKey.self] = newValue }
    }
}

extension View {
    /// Pins the desktop theme (and the matching colour scheme) for this subtree.
    public func hzDesktopTheme(_ theme: HzDesktopTheme) -> some View {
        environment(\.hzDesktopTheme, theme).environment(\.colorScheme, theme.isDark ? .dark : .light)
    }

    /// Follows the system colour scheme: dark → `HzDesktopTheme.dark`, light → `HzDesktopTheme.light`.
    public func hzDesktopAutomaticTheme() -> some View { modifier(HzDesktopAutomaticTheme()) }
}

private struct HzDesktopAutomaticTheme: ViewModifier {
    @Environment(\.colorScheme) private var scheme
    func body(content: Content) -> some View { content.environment(\.hzDesktopTheme, .of(scheme)) }
}
