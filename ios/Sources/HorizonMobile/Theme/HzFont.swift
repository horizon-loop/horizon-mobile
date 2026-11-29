import CoreText
import SwiftUI
import UIKit

/// Geist and Geist Mono, bundled as package resources (`Fonts/`) and registered for the process on first use.
public enum HzFonts {
    /// Registers every bundled TTF. Idempotent; a missing or unloadable font is a programming error and traps:
    /// Horizon never falls back to the system font silently.
    public static func register() { _ = registration }

    private static let registration: Void = {
        let urls = Bundle.module.urls(forResourcesWithExtension: "ttf", subdirectory: "Fonts") ?? []
        precondition(!urls.isEmpty, "HorizonMobile: no Geist TTFs in the package bundle (Fonts/)")
        for url in urls {
            var error: Unmanaged<CFError>?
            if !CTFontManagerRegisterFontsForURL(url as CFURL, .process, &error) {
                let cfError = error?.takeRetainedValue()
                // Already registered (e.g. by a host app that bundles the same files) is fine.
                let code = cfError.map { CFErrorGetCode($0) } ?? 0
                precondition(code == CTFontManagerError.alreadyRegistered.rawValue,
                             "HorizonMobile: cannot register \(url.lastPathComponent): \(String(describing: cfError))")
            }
        }
        for name in postScriptNames {
            precondition(UIFont(name: name, size: 12) != nil, "HorizonMobile: font \(name) did not load")
        }
    }()

    static let postScriptNames = [
        "Geist-Regular", "Geist-Medium", "Geist-SemiBold", "Geist-Bold", "GeistMono-Regular", "GeistMono-Medium",
    ]
}

extension HzTypeStyle {
    /// A sans style off the type scale (same rules: size, CSS line height, weight).
    public static func sans(_ size: CGFloat, line: CGFloat, weight: Int = 400, tracking: CGFloat = 0) -> HzTypeStyle {
        HzTypeStyle(family: .sans, size: size, lineHeight: line, weight: weight, tracking: tracking, uppercase: false)
    }

    /// A mono style off the type scale.
    public static func mono(_ size: CGFloat, line: CGFloat, weight: Int = 400) -> HzTypeStyle {
        HzTypeStyle(family: .mono, size: size, lineHeight: line, weight: weight, tracking: 0, uppercase: false)
    }

    /// This style with another size and line height.
    public func sized(_ size: CGFloat, line: CGFloat) -> HzTypeStyle {
        HzTypeStyle(family: family, size: size, lineHeight: line, weight: weight, tracking: tracking,
                    uppercase: uppercase)
    }

    /// This style with another weight.
    public func weighted(_ weight: Int) -> HzTypeStyle {
        HzTypeStyle(family: family, size: size, lineHeight: lineHeight, weight: weight, tracking: tracking,
                    uppercase: uppercase)
    }

    /// The bundled face for this family and weight (mono ships 400 and 500; sans 400–700).
    public var postScriptName: String {
        switch family {
        case .sans:
            switch weight {
            case ..<450: return "Geist-Regular"
            case ..<550: return "Geist-Medium"
            case ..<650: return "Geist-SemiBold"
            default: return "Geist-Bold"
            }
        case .mono:
            return weight < 450 ? "GeistMono-Regular" : "GeistMono-Medium"
        }
    }

    /// The Dynamic Type style this size scales with.
    public var textStyle: Font.TextStyle {
        switch size {
        case 30...: return .largeTitle
        case 22...: return .title2
        case 17...: return .body
        case 16...: return .callout
        case 15...: return .subheadline
        case 13...: return .footnote
        case 12...: return .caption
        default: return .caption2
        }
    }

    var uiTextStyle: UIFont.TextStyle {
        switch textStyle {
        case .largeTitle: return .largeTitle
        case .title2: return .title2
        case .body: return .body
        case .callout: return .callout
        case .subheadline: return .subheadline
        case .footnote: return .footnote
        case .caption: return .caption1
        default: return .caption2
        }
    }

    /// The font, scaling with Dynamic Type relative to `textStyle`.
    public var font: Font {
        HzFonts.register()
        return Font.custom(postScriptName, size: size, relativeTo: textStyle)
    }
}

extension View {
    /// Sets a Horizon type style with CSS line-height semantics: one line is exactly `lineHeight` tall (half the
    /// leading above, half below) and wrapped lines advance by `lineHeight`. Size, line height and tracking scale
    /// with Dynamic Type.
    public func hzFont(_ style: HzTypeStyle) -> some View { modifier(HzFontModifier(style: style)) }
}

private struct HzFontModifier: ViewModifier {
    let style: HzTypeStyle
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    func body(content: Content) -> some View {
        let traits = UITraitCollection(preferredContentSizeCategory: UIContentSizeCategory(dynamicTypeSize))
        let metrics = UIFontMetrics(forTextStyle: style.uiTextStyle)
        let size = metrics.scaledValue(for: style.size, compatibleWith: traits)
        let line = metrics.scaledValue(for: style.lineHeight, compatibleWith: traits)
        HzFonts.register()
        let natural = UIFont(name: style.postScriptName, size: size)!.lineHeight
        let leading = line - natural
        return content
            .font(style.font)
            .tracking(style.tracking * size / style.size)
            .textCase(style.uppercase ? .uppercase : nil)
            .lineSpacing(max(0, leading))
            .padding(.vertical, leading / 2)
    }
}
