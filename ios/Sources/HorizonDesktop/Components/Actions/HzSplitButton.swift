#if os(macOS)
import HorizonCore
import SwiftUI

/// A main action plus a chevron that opens related actions (web `SplitButton`): two halves of one pill, squared
/// where they meet, a 1px divider between them (30 % of the on-ink colour on primary, the groove on secondary); the
/// chevron half is square (the control height) and opens `menu` below it, aligned to its end. The static `state`
/// acts on the main half.
public struct HzSplitButton: View {
    /// The two looks a split button takes.
    public enum Variant: Sendable { case primary, secondary }

    let title: String
    let variant: Variant
    let size: HzControlSize
    let state: HzControlState?
    let menu: [HzMenuItem]
    let action: () -> Void
    @State private var menuOpen = false
    @Environment(\.hzDesktopTheme) private var theme
    @Environment(\.hzDesktopSizes) private var sizes

    public init(_ title: String, variant: Variant = .primary, size: HzControlSize = .md,
                state: HzControlState? = nil, menu: [HzMenuItem], action: @escaping () -> Void = {}) {
        self.title = title
        self.variant = variant
        self.size = size
        self.state = state
        self.menu = menu
        self.action = action
    }

    private var buttonVariant: HzButtonVariant { variant == .primary ? .primary : .secondary }

    public var body: some View {
        HStack(spacing: 0) {
            HzButton(title, variant: buttonVariant, size: size, state: state, action: action)
                .grouped(HzButtonGroupPosition(isFirst: true, isLast: false, trims: false))
            divider
            HzButton(nil, variant: buttonVariant, size: size, state: nil, isLoading: false, fullWidth: false,
                     leadingView: AnyView(HzButtonIcon(.chevronDown, size: size)), trailingView: nil,
                     shape: HzButtonShape(isSquare: true, isPill: true), isSelected: false) { menuOpen.toggle() }
                .grouped(HzButtonGroupPosition(isFirst: false, isLast: true, trims: false))
                .accessibilityLabel("More options")
                .hzDropdownMenu(isPresented: $menuOpen, items: menu, align: .end)
        }
        .fixedSize()
    }

    private var divider: some View {
        Group {
            if variant == .primary {
                theme.colors.onInk.opacity(0.3)
            } else {
                Color.clear.hzBoxShadow([], fill: .gradient(theme.gradients.groove), in: Rectangle())
            }
        }
        .frame(width: 1, height: sizes.control(size))
        .accessibilityHidden(true)
    }
}
#endif
