#if os(macOS)
import SwiftUI

/// The variants an icon button takes (web `IconButton` `variant`).
public enum HzIconButtonVariant: String, Sendable, CaseIterable {
    case ghost, secondary, ai

    var button: HzButtonVariant {
        switch self {
        case .ghost: return .ghost
        case .secondary: return .secondary
        case .ai: return .ai
        }
    }
}

/// Square icon-only button with an accessible name and a tooltip (web `IconButton`): the control height square, the
/// control radius (8), no padding. `isSelected` is the persistent toggled-on look: a sunken ghost, a pressed keycap,
/// or an AI ring.
public struct HzIconButton: View {
    let icon: HzIcon
    let label: String
    let variant: HzIconButtonVariant
    let size: HzControlSize
    let state: HzControlState?
    let isSelected: Bool
    var position: HzButtonGroupPosition?
    let isLoading: Bool
    let tooltip: Bool
    let tint: Color?
    let action: () -> Void

    /// `tint` colours the icon at rest (hover and press show the variant's own foreground), as the web's
    /// `className="text-hz-danger"` on the run control's Stop.
    public init(_ icon: HzIcon, label: String, variant: HzIconButtonVariant = .ghost, size: HzControlSize = .md,
                state: HzControlState? = nil, isSelected: Bool = false, isLoading: Bool = false,
                tooltip: Bool = true, tint: Color? = nil, action: @escaping () -> Void = {}) {
        self.icon = icon
        self.label = label
        self.variant = variant
        self.size = size
        self.state = state
        self.isSelected = isSelected
        self.isLoading = isLoading
        self.tooltip = tooltip
        self.tint = tint
        self.action = action
    }

    private var base: HzButton {
        var button = HzButton(nil, variant: variant.button, size: size, state: state, isLoading: isLoading,
                              fullWidth: false,
                              leadingView: isLoading ? nil : AnyView(HzButtonIcon(icon, size: size)),
                              trailingView: nil, shape: .square, isSelected: isSelected, action: action)
        button.restTint = tint
        return button
    }

    public var body: some View {
        let button = base
            .placed(position)
            .accessibilityLabel(label)
            .accessibilityAddTraits(isSelected ? .isSelected : [])
        if tooltip {
            button.hzTooltip(label, side: .bottom)
        } else {
            button
        }
    }
}

extension HzIconButton: HzGroupableButton {
    public func grouped(_ position: HzButtonGroupPosition) -> HzIconButton {
        var copy = self
        copy.position = position
        return copy
    }
}
#endif