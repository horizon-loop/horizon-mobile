#if os(macOS)
import HorizonCore
import SwiftUI

/// The web's status tones (`Tone`): what a status bar item, a progress bar or a dot is about.
public enum HzTone: String, Sendable, CaseIterable {
    case neutral, accent, success, warning, danger, info, ai

    /// The saturated hue (web `TONE_FILL`): dots, bars, fills. Neutral is ink.
    public func fill(_ c: HzDesktopColors) -> Color {
        switch self {
        case .neutral: return c.ink
        case .accent: return c.accent
        case .success: return c.success
        case .warning: return c.warning
        case .danger: return c.danger
        case .info: return c.info
        case .ai: return c.ai2
        }
    }

    /// Text in the tone on a plain surface (web `TONE_FG`): AI text stays ink, its hue goes on icons only.
    public func foreground(_ c: HzDesktopColors) -> Color {
        switch self {
        case .neutral: return c.fgMuted
        case .accent: return c.accentFg
        case .success: return c.successFg
        case .warning: return c.warningFg
        case .danger: return c.dangerFg
        case .info: return c.infoFg
        case .ai: return c.fg
        }
    }

    /// The saturated hue as a glyph colour (web `TONE_TEXT`): icons, strokes, pulse rings.
    public func glyph(_ c: HzDesktopColors) -> Color {
        switch self {
        case .neutral: return c.fgSubtle
        case .accent: return c.accent
        case .success: return c.success
        case .warning: return c.warning
        case .danger: return c.danger
        case .info: return c.info
        case .ai: return c.ai2
        }
    }

    /// The soft tint behind tinted chips (web `TONE_TINT`), with `foreground` on it.
    public func tint(_ c: HzDesktopColors) -> Color {
        switch self {
        case .neutral: return c.hover2
        case .accent: return c.accentTint
        case .success: return c.successTint
        case .warning: return c.warningTint
        case .danger: return c.dangerTint
        case .info: return c.infoTint
        case .ai: return c.ai2.opacity(0.1)
        }
    }
}

/// Track heights of a progress bar: `xs` 2, `sm` 4, `md` 6.
public enum HzProgressSize: String, Sendable, CaseIterable {
    case xs, sm, md

    var height: CGFloat {
        switch self {
        case .xs: return 2
        case .sm: return 4
        case .md: return 6
        }
    }
}

/// A determinate or indeterminate bar (web `ProgressBar` without its label row): a pill track in hover-2 and the
/// fill in the tone (ink when determinate, accent when indeterminate). The indeterminate fill is 2/5 of the track and
/// sweeps across it every 1.3s; reduced motion and still renders rest it at the start.
public struct HzProgressBar: View {
    let value: Double?
    let total: Double
    let tone: HzTone?
    let size: HzProgressSize
    let label: String

    @Environment(\.hzDesktopTheme) private var theme
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.hzStaticRendering) private var isStatic

    /// `value` nil is indeterminate.
    public init(value: Double?, total: Double = 100, tone: HzTone? = nil, size: HzProgressSize = .sm,
                label: String = "Progress") {
        self.value = value
        self.total = total
        self.tone = tone
        self.size = size
        self.label = label
    }

    public var body: some View {
        let tone = tone ?? (value == nil ? .accent : .neutral)
        // web `TONE_FILL`: the AI tone paints the AI gradient (`bg-hz-ai`), the others their hue.
        let fill: HzFill = tone == .ai ? .gradient(theme.aiGradient) : .color(tone.fill(theme.colors))
        let bar = Color.clear.hzBoxShadow([], fill: fill, in: Capsule())
        GeometryReader { proxy in
            let width = proxy.size.width
            ZStack(alignment: .leading) {
                if let value {
                    let fraction = total > 0 ? min(max(value, 0), total) / total : 0
                    bar.frame(width: width * fraction)
                } else if reduceMotion || isStatic {
                    bar.frame(width: width * 0.4)
                } else {
                    TimelineView(.animation) { context in
                        let t = context.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 1.3) / 1.3
                        let eased = T.Motion.inOut.curve.value(at: t)
                        // web: translateX from -100% to 250% of the fill's own width.
                        bar.frame(width: width * 0.4)
                            .offset(x: width * 0.4 * (-1 + 3.5 * eased))
                    }
                }
            }
            .frame(width: width, height: size.height, alignment: .leading)
        }
        .frame(height: size.height)
        .background(Capsule().fill(theme.colors.hover2))
        .clipShape(Capsule())
        .accessibilityElement()
        .accessibilityLabel(label)
        .accessibilityValue(value.map { "\(Int((total > 0 ? $0 / total : 0) * 100)) percent" } ?? "in progress")
    }
}

/// The status kinds of a dot (web `StatusDot`); `syncing` is the amber working state.
public enum HzStatusDotStatus: String, Sendable, CaseIterable {
    case idle, running, success, warning, error, ai, syncing

    var tone: HzTone {
        switch self {
        case .idle: return .neutral
        case .running: return .accent
        case .success: return .success
        case .warning, .syncing: return .warning
        case .error: return .danger
        case .ai: return .ai
        }
    }

    var isLive: Bool { self == .running || self == .ai || self == .syncing }
}

/// The 8pt status indicator (web `StatusDot`): idle is a quiet subtle grey, ai the AI gradient (`bg-hz-ai`), the
/// rest their tone's hue; live statuses (running, ai, syncing) pulse a ring unless `pulse` is off or motion is
/// reduced.
public struct HzStatusDot: View {
    let status: HzStatusDotStatus
    let pulse: Bool
    let size: CGFloat
    @Environment(\.hzDesktopTheme) private var theme

    public init(_ status: HzStatusDotStatus = .running, pulse: Bool = true, size: CGFloat = 8) {
        self.status = status
        self.pulse = pulse
        self.size = size
    }

    /// The dot's paint (web `TONE_FILL`; idle `bg-hz-fg-subtle`).
    public static func fill(_ status: HzStatusDotStatus, _ theme: HzDesktopTheme) -> HzFill {
        switch status {
        case .idle: return .color(theme.colors.fgSubtle)
        case .ai: return .gradient(theme.aiGradient)
        default: return .color(status.tone.fill(theme.colors))
        }
    }

    public var body: some View {
        Color.clear.frame(width: size, height: size)
            .hzBoxShadow([], fill: Self.fill(status, theme), in: Circle())
            .hzRingPulse(pulse && status.isLive, color: status.tone.glyph(theme.colors))
            .accessibilityElement()
            .accessibilityLabel(status.rawValue)
    }
}

extension View {
    /// The web's `hz-animate-ring-pulse`: a ring of `color` at 45 % grows from 0 to 6pt out while fading, every 1.6s.
    /// At rest (reduced motion, still renders) nothing shows, as in the web's reduced-motion references.
    public func hzRingPulse(_ active: Bool, color: Color) -> some View {
        modifier(HzRingPulse(active: active, color: color))
    }
}

private struct HzRingPulse: ViewModifier {
    let active: Bool
    let color: Color
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.hzStaticRendering) private var isStatic

    func body(content: Content) -> some View {
        if active && !reduceMotion && !isStatic {
            content.background {
                TimelineView(.animation) { context in
                    let t = context.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 1.6) / 1.6
                    let k = T.Motion.out.curve.value(at: t)
                    Capsule().stroke(color.opacity(0.45 * (1 - k)), lineWidth: 6 * k)
                        .padding(-3 * k)
                }
            }
        } else {
            content
        }
    }
}
#endif
