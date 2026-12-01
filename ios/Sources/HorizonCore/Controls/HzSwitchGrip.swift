import SwiftUI

/// The switch knob's grip (web `Switch` GRIP, E2 "grip key, oval"), laid over the knob: two 1pt ridges centred on it
/// (left edges at centre − 2 and centre + 1) spanning its middle 40%. The knob is light in both themes, so the ridges
/// are always oklch(23% 0.01 264 / 0.28), never the theme foreground.
public struct HzSwitchGrip: View {
    private static let ridge = Color(oklch: 0.23, 0.01, 264, opacity: 0.28)

    public init() {}

    public var body: some View {
        Canvas { context, size in
            let centre = size.width / 2
            for left in [centre - 2, centre + 1] {
                let rect = CGRect(x: left, y: size.height * 0.3, width: 1, height: size.height * 0.4)
                context.fill(Path(roundedRect: rect, cornerRadius: 0.5), with: .color(Self.ridge))
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}
