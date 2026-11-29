import SwiftUI

/// One CSS `box-shadow` layer: `x y blur spread color`, `inset` for an inner shadow. `blur` is the CSS blur radius
/// (the shadow's edge fades over `blur`, a Gaussian of σ = blur / 2). Lists of layers keep the CSS order: the first
/// layer paints on top.
public struct HzShadowLayer: Sendable, Hashable {
    public let x, y, blur, spread: CGFloat
    public let color: Color
    public let inset: Bool

    public init(x: CGFloat, y: CGFloat, blur: CGFloat, spread: CGFloat = 0, color: Color, inset: Bool = false) {
        self.x = x
        self.y = y
        self.blur = blur
        self.spread = spread
        self.color = color
        self.inset = inset
    }

    /// How far this layer paints outside the box (0 for inset layers).
    public var outset: CGFloat {
        inset ? 0 : max(0, spread + blur + max(abs(x), abs(y)))
    }
}

/// A CSS `linear-gradient`: `angle` in CSS degrees (0 = to top, 90 = to right, 180 = to bottom, the CSS default) and
/// colour stops at 0...1 along the gradient line.
public struct HzGradient: Sendable, Hashable {
    public struct Stop: Sendable, Hashable {
        public let color: Color
        public let location: CGFloat

        public init(_ color: Color, _ location: CGFloat) {
            self.color = color
            self.location = location
        }
    }

    public let angle: CGFloat
    public let stops: [Stop]

    public init(angle: CGFloat = 180, stops: [Stop]) {
        self.angle = angle
        self.stops = stops
    }

    /// Evenly spaced stops, as CSS places stops without positions.
    public init(angle: CGFloat = 180, colors: [Color]) {
        let n = colors.count
        self.init(angle: angle, stops: colors.enumerated().map { i, color in
            Stop(color, n <= 1 ? 0 : CGFloat(i) / CGFloat(n - 1))
        })
    }

    /// The CSS gradient line for a box: it runs through the centre at `angle` and is long enough that the corners
    /// get the first and last colours (`|w sin a| + |h cos a|`).
    public func line(in rect: CGRect) -> (start: CGPoint, end: CGPoint) {
        let radians = angle * .pi / 180
        let dx = sin(radians), dy = -cos(radians)
        let length = abs(rect.width * dx) + abs(rect.height * dy)
        let half = CGPoint(x: dx * length / 2, y: dy * length / 2)
        return (CGPoint(x: rect.midX - half.x, y: rect.midY - half.y),
                CGPoint(x: rect.midX + half.x, y: rect.midY + half.y))
    }

    /// The SwiftUI gradient through the stops.
    public var gradient: Gradient {
        Gradient(stops: stops.map { Gradient.Stop(color: $0.color, location: $0.location) })
    }
}

/// A surface background: nothing, a flat colour, a linear gradient, or a CSS background stack (`layers`, CSS order:
/// the first paints on top, e.g. `[.color(hover), .gradient(key)]` for a hovered keycap).
public enum HzFill: Sendable, Hashable {
    case none
    case color(Color)
    case gradient(HzGradient)
    indirect case layers([HzFill])
}
