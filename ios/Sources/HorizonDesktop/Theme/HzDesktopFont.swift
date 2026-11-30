#if os(macOS)
import CoreText
import HorizonCore
import SwiftUI

/// Inter and JetBrains Mono (the web's faces, static TTFs, OFL 1.1), bundled as package resources (`Fonts/`, the one
/// copy, which the Gradle build also reads) and registered for the process on first use.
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

    /// Draws this app's text the way the web root asks the browser to (`-webkit-font-smoothing: antialiased`):
    /// grayscale anti-aliasing without CoreText's stem darkening, which otherwise makes Inter a shade heavier than
    /// the references. It sets the `AppleFontSmoothing` default in the app's own preferences domain, so it applies to
    /// this app only and persists across launches (other apps and the system setting are untouched). Call it once at
    /// launch, before any window draws. Libraries never call it on a host app's behalf.
    public static func useWebFontSmoothing() {
        UserDefaults.standard.set(0, forKey: "AppleFontSmoothing")
    }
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

    /// The font at its fixed size (desktop text does not scale with Dynamic Type; the web's px are points).
    ///
    /// The web root asks for `cv11` and `ss01` (`HzDesktopTokens.Typography.fontFeatures`), but the Inter Variable
    /// subset it bundles does not carry them: Chrome renders the default double-story `a` and closed digits, and its
    /// advances equal CoreText's without features (measured: "default" 43.48 in both, 44.00 with `cv11`). The
    /// target is what the browser draws, so the bundled Inter is used with its defaults.
    public var font: Font {
        HzDesktopFonts.register()
        return HzFontRegistry.font(postScriptName: postScriptName, size: size)
    }
}

extension View {
    /// Sets a desktop text style with Chrome's CSS line boxes: every line is exactly `lineHeight` tall and the
    /// baseline sits where Blink puts it at 2x (ascent and descent rounded to device pixels, the half-leading
    /// above them).
    public func hzFont(_ style: HzDesktopTextStyle) -> some View {
        HzDesktopFonts.register()
        let box = HzCSSLineMetrics(style)
        return HzCSSLineBox(metrics: box) {
            font(style.font)
                .tracking(style.tracking * style.size)
                .textCase(style.uppercase ? .uppercase : nil)
                .lineSpacing(box.lineSpacing)
        }
    }
}

/// How SwiftUI and Chrome lay out one line of a face, and the shift that makes them agree.
struct HzCSSLineMetrics: Equatable {
    /// CSS line height.
    let lineHeight: CGFloat
    /// SwiftUI's single-line text height: the face's ascent and descent each rounded to a point.
    let swiftUILine: CGFloat
    /// SwiftUI's first baseline from the top of the text.
    let swiftUIBaseline: CGFloat
    /// Chrome's baseline from the top of the line box at 2x: ascent and descent rounded to device pixels, the
    /// half-leading (floored) above.
    let cssBaseline: CGFloat

    init(_ style: HzDesktopTextStyle) {
        let font = CTFontCreateWithName(style.postScriptName as CFString, style.size, nil)
        let ascent = CTFontGetAscent(font), descent = CTFontGetDescent(font)
        lineHeight = style.lineHeight
        swiftUILine = ascent.rounded() + descent.rounded()
        swiftUIBaseline = ascent.rounded()
        let a2 = (ascent * 2).rounded(), d2 = (descent * 2).rounded()
        cssBaseline = (a2 + ((style.lineHeight * 2 - a2 - d2) / 2).rounded(.down)) / 2
    }

    /// Extra space between wrapped lines so each advances by exactly the line height.
    var lineSpacing: CGFloat { max(0, lineHeight - swiftUILine) }
}

/// Wraps styled text in CSS line boxes: the reported height is a whole number of lines and the text moves so its
/// first baseline lands on Chrome's.
struct HzCSSLineBox: Layout {
    let metrics: HzCSSLineMetrics

    private var shift: CGFloat { metrics.cssBaseline - metrics.swiftUIBaseline }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        guard let child = subviews.first else { return .zero }
        let size = child.sizeThatFits(proposal)
        let lines = max(1, ((size.height - metrics.swiftUILine) / metrics.lineHeight).rounded() + 1)
        return CGSize(width: size.width, height: max(lines * metrics.lineHeight, size.height + shift))
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        guard let child = subviews.first else { return }
        child.place(at: CGPoint(x: bounds.minX, y: bounds.minY + shift),
                    proposal: ProposedViewSize(width: bounds.width, height: nil))
    }
}
#endif
