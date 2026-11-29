#if os(iOS)
import SwiftUI
import UIKit

/// Horizon press feedback: scale 0.97 and the theme's press tint over the control's shape. No ripples, no
/// highlight flash.
public struct HzPressStyle<S: Shape>: ButtonStyle {
    let shape: S
    let tint: Bool
    let scales: Bool

    /// `tint`: lay the press colour over the shape; `scales`: shrink to 0.97 (full-width rows only tint).
    public init(shape: S, tint: Bool = true, scales: Bool = true) {
        self.shape = shape
        self.tint = tint
        self.scales = scales
    }

    public func makeBody(configuration: Configuration) -> some View {
        HzPressBody(configuration: configuration, shape: shape, tint: tint, scales: scales)
    }
}

private struct HzPressBody<S: Shape>: View {
    let configuration: ButtonStyleConfiguration
    let shape: S
    let tint: Bool
    let scales: Bool
    @Environment(\.hzTheme) private var theme

    var body: some View {
        configuration.label
            .overlay {
                if tint {
                    shape.fill(theme.colors.press).opacity(configuration.isPressed ? 1 : 0).allowsHitTesting(false)
                }
            }
            .contentShape(shape)
            .scaleEffect(configuration.isPressed && scales ? HzTokens.Motion.pressScale : 1)
            .animation(.easeOut(duration: HzTokens.Motion.fast), value: configuration.isPressed)
    }
}

/// Haptic taps for decisions (approve, deny, destructive actions).
public enum HzHaptics {
    @MainActor public static func impact(_ style: UIImpactFeedbackGenerator.FeedbackStyle = .medium) {
        UIImpactFeedbackGenerator(style: style).impactOccurred()
    }

    @MainActor public static func selection() {
        UISelectionFeedbackGenerator().selectionChanged()
    }
}
#endif
