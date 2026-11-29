import SwiftUI

/// A colour in OKLCH (Björn Ottosson's Oklab in polar form), the space the HorizonUI tokens are written in.
/// `l` is 0...1 (CSS `oklch(64% …)` is 0.64), `c` the chroma, `h` the hue in degrees, `alpha` 0...1.
public struct HzOklch: Sendable, Hashable {
    public var l: Double
    public var c: Double
    public var h: Double
    public var alpha: Double

    public init(l: Double, c: Double, h: Double, alpha: Double = 1) {
        self.l = l
        self.c = c
        self.h = h
        self.alpha = alpha
    }

    /// From gamma-encoded sRGB components (0...1).
    public init(red: Double, green: Double, blue: Double, alpha: Double = 1) {
        let r = HzOklch.linear(red), g = HzOklch.linear(green), b = HzOklch.linear(blue)
        let l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        let m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        let s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        let labL = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s
        let labA = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
        let labB = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        let chroma = (labA * labA + labB * labB).squareRoot()
        var hue = atan2(labB, labA) * 180 / .pi
        if hue < 0 { hue += 360 }
        self.init(l: labL, c: chroma, h: chroma < HzOklch.achromatic ? 0 : hue, alpha: alpha)
    }

    /// From a resolved SwiftUI colour.
    public init(_ resolved: Color.Resolved) {
        self.init(red: Double(resolved.red), green: Double(resolved.green), blue: Double(resolved.blue),
                  alpha: Double(resolved.opacity))
    }

    /// Gamma-encoded sRGB components, clipped to the gamut per channel (what browsers do for CSS colours).
    public var srgb: (red: Double, green: Double, blue: Double, alpha: Double) {
        let radians = h * .pi / 180
        let a = c * cos(radians), b = c * sin(radians)
        let l_ = l + 0.3963377774 * a + 0.2158037573 * b
        let m_ = l - 0.1055613458 * a - 0.0638541728 * b
        let s_ = l - 0.0894841775 * a - 1.2914855480 * b
        let l3 = l_ * l_ * l_, m3 = m_ * m_ * m_, s3 = s_ * s_ * s_
        let r = 4.0767416621 * l3 - 3.3077115913 * m3 + 0.2309699292 * s3
        let g = -1.2684380046 * l3 + 2.6097574011 * m3 - 0.3413193965 * s3
        let bl = -0.0041960863 * l3 - 0.7034186147 * m3 + 1.7076147010 * s3
        return (HzOklch.encode(r), HzOklch.encode(g), HzOklch.encode(bl), min(max(alpha, 0), 1))
    }

    /// The colour in the sRGB space.
    public var color: Color {
        let c = srgb
        return Color(.sRGB, red: c.red, green: c.green, blue: c.blue, opacity: c.alpha)
    }

    /// This colour with another alpha.
    public func opacity(_ alpha: Double) -> HzOklch { HzOklch(l: l, c: c, h: h, alpha: alpha) }

    /// CSS `color-mix(in oklch, self, other amount)`: `amount` (0...1) of `other`, hue along the shorter arc,
    /// premultiplied alpha. An achromatic side (white, black, greys) takes the other side's hue, as in CSS.
    public func mixed(with other: HzOklch, amount: Double) -> HzOklch {
        let t = min(max(amount, 0), 1)
        var h1 = h, h2 = other.h
        if c < HzOklch.achromatic { h1 = h2 }
        if other.c < HzOklch.achromatic { h2 = h1 }
        var delta = h2 - h1
        if delta > 180 { delta -= 360 } else if delta < -180 { delta += 360 }
        var hue = h1 + delta * t
        hue = hue.truncatingRemainder(dividingBy: 360)
        if hue < 0 { hue += 360 }
        let alpha = alpha * (1 - t) + other.alpha * t
        func premultiplied(_ a: Double, _ b: Double) -> Double {
            alpha == 0 ? a * (1 - t) + b * t : (a * self.alpha * (1 - t) + b * other.alpha * t) / alpha
        }
        return HzOklch(l: premultiplied(l, other.l), c: premultiplied(c, other.c), h: hue, alpha: alpha)
    }

    /// Below this chroma the hue is powerless (CSS treats it as missing when interpolating).
    static let achromatic = 1e-4

    private static func linear(_ v: Double) -> Double {
        v <= 0.04045 ? v / 12.92 : pow((v + 0.055) / 1.055, 2.4)
    }

    private static func encode(_ v: Double) -> Double {
        let e = v <= 0.0031308 ? 12.92 * v : 1.055 * pow(v, 1 / 2.4) - 0.055
        return min(max(e, 0), 1)
    }
}

extension Color {
    /// A colour from OKLCH coordinates (`l` 0...1, hue in degrees).
    public init(oklch l: Double, _ c: Double, _ h: Double, opacity: Double = 1) {
        self = HzOklch(l: l, c: c, h: h, alpha: opacity).color
    }

    /// CSS `color-mix(in oklch, self, other amount)`, resolved in `environment` (colours may be dynamic).
    public func hzMixed(with other: Color, amount: Double, in environment: EnvironmentValues) -> Color {
        HzOklch(resolve(in: environment)).mixed(with: HzOklch(other.resolve(in: environment)), amount: amount).color
    }
}
