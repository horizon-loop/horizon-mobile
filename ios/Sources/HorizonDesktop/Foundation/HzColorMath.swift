#if os(macOS)
import HorizonCore
import SwiftUI

// The two colour operations the web components use at runtime: `color-mix(in oklch, …)` and the `brightness()`
// filter. Token colours are fixed sRGB values, so they resolve in an empty environment.

extension Color {
    /// CSS `color-mix(in oklch, self <selfShare>, other)`: `selfShare` (0...1) of this colour, the rest of `other`.
    public func hzMix(_ other: Color, selfShare: Double) -> Color {
        hzMixed(with: other, amount: 1 - selfShare, in: EnvironmentValues())
    }

    /// CSS `filter: brightness(k)` on this colour: each gamma-encoded sRGB channel times `k`, clamped.
    public func hzBrightness(_ k: Double) -> Color {
        if k == 1 { return self }
        let c = resolve(in: EnvironmentValues())
        func f(_ v: Float) -> Double { min(max(Double(v) * k, 0), 1) }
        return Color(.sRGB, red: f(c.red), green: f(c.green), blue: f(c.blue), opacity: Double(c.opacity))
    }
}

extension HzGradient {
    /// Every stop through `brightness(k)`.
    public func hzBrightness(_ k: Double) -> HzGradient {
        k == 1 ? self : HzGradient(angle: angle, stops: stops.map { .init($0.color.hzBrightness(k), $0.location) })
    }
}

extension HzFill {
    /// The fill through `brightness(k)`.
    public func hzBrightness(_ k: Double) -> HzFill {
        if k == 1 { return self }
        switch self {
        case .none: return .none
        case .color(let c): return .color(c.hzBrightness(k))
        case .gradient(let g): return .gradient(g.hzBrightness(k))
        case .layers(let layers): return .layers(layers.map { $0.hzBrightness(k) })
        }
    }
}

extension Array where Element == HzShadowLayer {
    /// Every layer's colour through `brightness(k)` (a CSS filter darkens or lightens the element's shadows too).
    public func hzBrightness(_ k: Double) -> [HzShadowLayer] {
        k == 1 ? self : map {
            HzShadowLayer(x: $0.x, y: $0.y, blur: $0.blur, spread: $0.spread, color: $0.color.hzBrightness(k),
                          inset: $0.inset)
        }
    }
}

extension HzDesktopTheme {
    /// The web's `bg-hz-ai`: `linear-gradient(110deg, ai-1, ai-2 55%, ai-3)`.
    public var aiGradient: HzGradient {
        HzGradient(angle: 110, stops: [.init(colors.ai1, 0), .init(colors.ai2, 0.55), .init(colors.ai3, 1)])
    }

    /// `bg-hz-ink-fill`: the ink gradient over the ink colour.
    public var inkFill: HzFill { .layers([.gradient(gradients.ink), .color(colors.ink)]) }

    /// `bg-hz-accent-fill`: the accent gradient over the solid accent.
    public var accentFill: HzFill { .layers([.gradient(gradients.accent), .color(colors.accentSolid)]) }

    /// `bg-hz-key`: the keycap gradient.
    public var keyFill: HzFill { .gradient(gradients.key) }

    /// `bg-hz-key-hover`: the hover tint over the keycap gradient.
    public var keyHoverFill: HzFill { .layers([.color(colors.hover), .gradient(gradients.key)]) }

    /// A 1px ring (`ring-1 ring-<color>`, Tailwind's outer box-shadow).
    public func ring(_ color: Color, width: CGFloat = 1) -> HzShadowLayer {
        HzShadowLayer(x: 0, y: 0, blur: 0, spread: width, color: color)
    }

    /// An inner 1px line on one side (`hz-hairline-*`): `dx`/`dy` as in `inset <dx> <dy> 0 line`.
    public func hairline(dx: CGFloat = 0, dy: CGFloat = 0) -> HzShadowLayer {
        HzShadowLayer(x: dx, y: dy, blur: 0, color: colors.line, inset: true)
    }
}
#endif
