#if os(macOS)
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

/// The web's two densities: `comfortable` (the default; controls 26 / 30 / 36) and `compact` (24 / 26 / 32).
public enum HzDesktopDensity: String, Sendable, CaseIterable {
    case comfortable, compact
}

/// Control and row heights for one density (`HzDesktopTokens.Size` / `.SizeCompact`).
public struct HzDesktopSizes: Sendable, Equatable {
    public let controlSm, controlMd, controlLg, field, fieldLg, keySm, key, row, listRow, paletteRow: CGFloat

    public static let comfortable = HzDesktopSizes(
        controlSm: HzDesktopTokens.Size.controlSm, controlMd: HzDesktopTokens.Size.controlMd,
        controlLg: HzDesktopTokens.Size.controlLg, field: HzDesktopTokens.Size.field,
        fieldLg: HzDesktopTokens.Size.fieldLg, keySm: HzDesktopTokens.Size.keySm, key: HzDesktopTokens.Size.key,
        row: HzDesktopTokens.Size.row, listRow: HzDesktopTokens.Size.listRow,
        paletteRow: HzDesktopTokens.Size.paletteRow)
    public static let compact = HzDesktopSizes(
        controlSm: HzDesktopTokens.SizeCompact.controlSm, controlMd: HzDesktopTokens.SizeCompact.controlMd,
        controlLg: HzDesktopTokens.SizeCompact.controlLg, field: HzDesktopTokens.SizeCompact.field,
        fieldLg: HzDesktopTokens.SizeCompact.fieldLg, keySm: HzDesktopTokens.SizeCompact.keySm,
        key: HzDesktopTokens.SizeCompact.key, row: HzDesktopTokens.SizeCompact.row,
        listRow: HzDesktopTokens.SizeCompact.listRow, paletteRow: HzDesktopTokens.SizeCompact.paletteRow)

    public static func of(_ density: HzDesktopDensity) -> HzDesktopSizes {
        density == .compact ? .compact : .comfortable
    }

    /// The control height for a control size.
    public func control(_ size: HzControlSize) -> CGFloat {
        switch size {
        case .sm: return controlSm
        case .md: return controlMd
        case .lg: return controlLg
        }
    }
}

private struct HzDesktopSizesKey: EnvironmentKey {
    static let defaultValue = HzDesktopSizes.comfortable
}

extension EnvironmentValues {
    /// The control heights of the current density (`hzDesktopDensity(_:)`).
    public var hzDesktopSizes: HzDesktopSizes {
        get { self[HzDesktopSizesKey.self] }
        set { self[HzDesktopSizesKey.self] = newValue }
    }
}

extension View {
    /// Sets the density for this subtree (comfortable is the default).
    public func hzDesktopDensity(_ density: HzDesktopDensity) -> some View {
        environment(\.hzDesktopSizes, .of(density))
    }
}
#endif
