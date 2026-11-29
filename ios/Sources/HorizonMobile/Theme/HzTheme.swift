#if os(iOS)
import SwiftUI

/// The resolved Horizon theme: colours and depth recipes for dark or light.
public struct HzTheme: Sendable {
    public let isDark: Bool
    public let colors: HzColors
    public let depths: HzDepths

    public static let dark = HzTheme(isDark: true, colors: HzTokens.darkColors, depths: HzTokens.darkDepths)
    public static let light = HzTheme(isDark: false, colors: HzTokens.lightColors, depths: HzTokens.lightDepths)

    public static func of(_ scheme: ColorScheme) -> HzTheme { scheme == .dark ? .dark : .light }

    /// The flat colour of the sunken fill (progress tracks, wells without the recipe's shadows).
    public var sunkenFill: Color { depths.sunken.fill[0] }
}

private struct HzThemeKey: EnvironmentKey {
    static let defaultValue = HzTheme.dark
}

extension EnvironmentValues {
    public var hzTheme: HzTheme {
        get { self[HzThemeKey.self] }
        set { self[HzThemeKey.self] = newValue }
    }
}

extension View {
    /// Pins the Horizon theme (and the matching colour scheme) for this subtree.
    public func hzTheme(_ theme: HzTheme) -> some View {
        environment(\.hzTheme, theme).environment(\.colorScheme, theme.isDark ? .dark : .light)
    }

    /// Follows the system colour scheme: dark → `HzTheme.dark`, light → `HzTheme.light`.
    public func hzAutomaticTheme() -> some View { modifier(HzAutomaticTheme()) }
}

private struct HzAutomaticTheme: ViewModifier {
    @Environment(\.colorScheme) private var scheme
    func body(content: Content) -> some View { content.environment(\.hzTheme, .of(scheme)) }
}

extension HzDepth {
    /// The same recipe painted with another fill (e.g. the knob colour on the raised shadow).
    public func withFill(_ colors: [Color], stops: [CGFloat]? = nil, horizontal: Bool = false) -> HzDepth {
        HzDepth(fill: colors, stops: stops ?? HzDepth.evenStops(colors.count), horizontal: horizontal, ring: ring,
                innerRing: innerRing, litEdge: litEdge, inner: inner, drops: drops)
    }

    /// This recipe's shadows with `other`'s fill (e.g. the raised fill on the flat card shadow).
    public func withFill(of other: HzDepth) -> HzDepth {
        withFill(other.fill, stops: other.stops, horizontal: other.horizontal)
    }

    /// Only the fill, no rings, edges or shadows.
    public var fillOnly: HzDepth {
        HzDepth(fill: fill, stops: stops, horizontal: horizontal, ring: nil, innerRing: nil, litEdge: nil, inner: [],
                drops: [])
    }

    static func evenStops(_ n: Int) -> [CGFloat] {
        n <= 1 ? [0] : (0..<n).map { CGFloat($0) / CGFloat(n - 1) }
    }
}
#endif
