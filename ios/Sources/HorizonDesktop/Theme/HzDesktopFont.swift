import HorizonCore
import SwiftUI

/// Inter and JetBrains Mono (the web's faces, static TTFs, OFL 1.1), bundled as package resources (`Fonts/`, from
/// `fonts/desktop`) and registered for the process on first use.
public enum HzDesktopFonts {
    /// Registers every bundled TTF. Idempotent; a missing face traps (no silent system-font fallback).
    public static func register() { _ = registration }

    private static let registration: Void = {
        HzFontRegistry.register(bundle: .module, subdirectory: "Fonts", postScriptNames: postScriptNames,
                                owner: "HorizonDesktop")
    }()

    static let postScriptNames = [
        "Inter-Regular", "Inter-Medium", "Inter-SemiBold", "Inter-Bold", "JetBrainsMono-Regular",
        "JetBrainsMono-Medium",
    ]
}

/// The two desktop families: Inter for UI text, JetBrains Mono for code, paths and figures.
public enum HzDesktopFontFamily: Sendable, Hashable { case sans, mono }

/// A desktop text style: family, size and CSS line height in points, CSS weight, tracking in em (as the tokens),
/// uppercase (CSS `text-transform`).
public struct HzDesktopTextStyle: Sendable, Hashable {
    public let family: HzDesktopFontFamily
    public let size: CGFloat
    public let lineHeight: CGFloat
    public let weight: Int
    public let tracking: CGFloat
    public let uppercase: Bool

    public init(family: HzDesktopFontFamily = .sans, size: CGFloat, lineHeight: CGFloat,
                weight: Int = HzDesktopTokens.Typography.Weight.regular, tracking: CGFloat = 0,
                uppercase: Bool = false) {
        self.family = family
        self.size = size
        self.lineHeight = lineHeight
        self.weight = weight
        self.tracking = tracking
        self.uppercase = uppercase
    }

    /// A style on a step of the type scale (`HzDesktopTokens.Typography`).
    public init(_ step: HzTextStep, family: HzDesktopFontFamily = .sans,
                weight: Int = HzDesktopTokens.Typography.Weight.regular, tracking: CGFloat = 0,
                uppercase: Bool = false) {
        self.init(family: family, size: step.size, lineHeight: step.lineHeight, weight: weight, tracking: tracking,
                  uppercase: uppercase)
    }

    /// The web's `hz-caps` label: mono, uppercase, wide tracking, on `step`.
    public static func caps(_ step: HzTextStep = HzDesktopTokens.Typography.xs) -> HzDesktopTextStyle {
        HzDesktopTextStyle(step, family: .mono, weight: HzDesktopTokens.Typography.Weight.caps,
                           tracking: HzDesktopTokens.Typography.Tracking.caps, uppercase: true)
    }

    /// This style with another weight.
    public func weighted(_ weight: Int) -> HzDesktopTextStyle {
        HzDesktopTextStyle(family: family, size: size, lineHeight: lineHeight, weight: weight, tracking: tracking,
                           uppercase: uppercase)
    }

    /// This style in another family.
    public func family(_ family: HzDesktopFontFamily) -> HzDesktopTextStyle {
        HzDesktopTextStyle(family: family, size: size, lineHeight: lineHeight, weight: weight, tracking: tracking,
                           uppercase: uppercase)
    }

    /// The bundled face for this family and weight (sans ships 400–700, mono 400 and 500).
    public var postScriptName: String {
        switch family {
        case .sans:
            switch weight {
            case ..<450: return "Inter-Regular"
            case ..<550: return "Inter-Medium"
            case ..<650: return "Inter-SemiBold"
            default: return "Inter-Bold"
            }
        case .mono:
            return weight < 450 ? "JetBrainsMono-Regular" : "JetBrainsMono-Medium"
        }
    }

    /// The font at its fixed size with the web root's OpenType features (desktop text does not scale with Dynamic
    /// Type; the web's px are points).
    public var font: Font {
        HzDesktopFonts.register()
        return HzFontRegistry.font(postScriptName: postScriptName, size: size,
                                   features: HzDesktopTokens.Typography.fontFeatures)
    }
}

extension View {
    /// Sets a desktop text style with CSS line-height semantics (one line is exactly `lineHeight` tall) and the web
    /// root's OpenType features.
    public func hzFont(_ style: HzDesktopTextStyle) -> some View {
        HzDesktopFonts.register()
        return hzCSSText(postScriptName: style.postScriptName, size: style.size, lineHeight: style.lineHeight,
                         tracking: style.tracking * style.size, uppercase: style.uppercase,
                         features: HzDesktopTokens.Typography.fontFeatures)
    }
}
