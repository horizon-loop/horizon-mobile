import CoreText
import SwiftUI

extension View {
    /// Sets a fixed-size font with CSS line-height semantics: one line is exactly `lineHeight` tall (half the leading
    /// above, half below) and wrapped lines advance by `lineHeight`. `tracking` is in points; `uppercase` is CSS
    /// `text-transform: uppercase`; `features` are OpenType tags switched on (CSS `font-feature-settings: "x" 1`).
    /// The face must be registered (see `HzFontRegistry`).
    public func hzCSSText(postScriptName: String, size: CGFloat, lineHeight: CGFloat, tracking: CGFloat = 0,
                          uppercase: Bool = false, features: [String] = []) -> some View {
        let leading = lineHeight - HzFontRegistry.naturalLineHeight(postScriptName: postScriptName, size: size)
        return font(HzFontRegistry.font(postScriptName: postScriptName, size: size, features: features))
            .tracking(tracking)
            .textCase(uppercase ? .uppercase : nil)
            .lineSpacing(max(0, leading))
            .padding(.vertical, leading / 2)
    }
}

extension HzFontRegistry {
    /// A fixed-size SwiftUI font for a registered face, with OpenType `features` switched on.
    public static func font(postScriptName: String, size: CGFloat, features: [String] = []) -> Font {
        if features.isEmpty { return .custom(postScriptName, fixedSize: size) }
        let settings = features.map {
            [kCTFontOpenTypeFeatureTag: $0, kCTFontOpenTypeFeatureValue: 1] as [CFString: Any]
        }
        let attributes = [kCTFontNameAttribute: postScriptName, kCTFontFeatureSettingsAttribute: settings]
            as [CFString: Any]
        let descriptor = CTFontDescriptorCreateWithAttributes(attributes as CFDictionary)
        return Font(CTFontCreateWithFontDescriptor(descriptor, size, nil))
    }
}
