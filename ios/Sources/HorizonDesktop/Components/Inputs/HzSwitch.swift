#if os(macOS)
import HorizonCore
import SwiftUI

/// A switch's size (web `Switch` `size`): `sm` 28 × 16 track, 12 thumb; `md` 36 × 20, 16.
public enum HzSwitchSize: String, Sendable, CaseIterable {
    case sm, md

    var track: CGSize { self == .sm ? CGSize(width: 28, height: 16) : CGSize(width: 36, height: 20) }
    var thumb: CGFloat { self == .sm ? 12 : 16 }
}

/// On/off switch: a well track with a keycap thumb that slides on a spring (web `Switch`). Off: the well with a
/// strong hairline ring (hover darkens it toward the foreground); on: the accent with the well's inner shadow (hover
/// brightens the whole switch to 110 %). The thumb sits 2 inside the track. Pressed shrinks it to 90 %; keyboard focus
/// draws the focus ring. The md label follows 8 away; a click on the row, Space or Return toggles.
public struct HzSwitch: View {
    let title: String?
    @Binding var isOn: Bool
    let size: HzSwitchSize
    let state: HzControlState?
    @Environment(\.hzDesktopTheme) private var theme

    public init(_ title: String? = nil, isOn: Binding<Bool>, size: HzSwitchSize = .md, state: HzControlState? = nil) {
        self.title = title
        self._isOn = isOn
        self.size = size
        self.state = state
    }

    public var body: some View {
        HzPressable(state: state, action: { isOn.toggle() }) { interaction in
            HStack(spacing: T.Space.s8) {
                track(interaction)
                if let title {
                    Text(title).hzFont(HzDesktopTextStyle(T.Typography.md)).foregroundStyle(theme.colors.fg)
                }
            }
            .hzDisabledLook(!interaction.isEnabled)
        }
        .accessibilityLabel(title ?? "")
        .accessibilityValue(isOn ? "on" : "off")
    }

    private func track(_ interaction: HzInteraction) -> some View {
        let shape = Capsule()
        let k = isOn && interaction.isHovered ? 1.1 : 1
        let shadows = isOn ? theme.shadows.well.hzBrightness(k)
            : [theme.ring(theme.colors.lineStrong)] + theme.shadows.well
        let fill = isOn ? theme.colors.accent.hzBrightness(k)
            : interaction.isHovered ? theme.colors.well.hzMix(theme.colors.fg, selfShare: 0.88) : theme.colors.well
        let travel = size.track.width - size.thumb - 2 * T.Space.s2
        return Color.clear
            .frame(width: size.thumb, height: size.thumb)
            .hzBoxShadow(theme.shadows.thumb.hzBrightness(k), fill: theme.gradients.thumb.hzFill.hzBrightness(k),
                         in: Circle())
            .hzAuditTag("switch.thumb", radius: size.thumb / 2)
            .offset(x: isOn ? travel : 0)
            .padding(T.Space.s2)
            .frame(width: size.track.width, height: size.track.height, alignment: .leading)
            .hzBoxShadow(shadows, fill: .color(fill), in: shape)
            .hzAuditTag("switch.track", radius: size.track.height / 2)
            .hzFocusRing(interaction.isFocused, in: shape)
            .scaleEffect(interaction.isPressed ? 0.9 : 1)
            .animation(.timingCurve(0.34, 1.56, 0.64, 1, duration: T.Motion.d3), value: isOn)
            .animation(.timingCurve(0.23, 1, 0.32, 1, duration: T.Motion.d1), value: interaction)
    }
}

extension HzGradient {
    /// This gradient as a fill.
    var hzFill: HzFill { .gradient(self) }
}
#endif
