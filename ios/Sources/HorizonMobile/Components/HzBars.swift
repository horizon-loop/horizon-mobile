#if os(iOS)
import SwiftUI

/// A 44pt nav bar: optional back button, centred title (+ subtitle), trailing icon buttons. Padding 0 8, gap 4.
public struct HzNavBar<Actions: View>: View {
    let title: String?
    let subtitle: String?
    let onBack: (() -> Void)?
    let actions: Actions
    @Environment(\.hzTheme) private var theme

    public init(_ title: String? = nil, subtitle: String? = nil, onBack: (() -> Void)? = nil,
                @ViewBuilder actions: () -> Actions) {
        self.title = title
        self.subtitle = subtitle
        self.onBack = onBack
        self.actions = actions()
    }

    public var body: some View {
        HStack(spacing: 4) {
            if let onBack {
                HzIconButton(.back, label: "Back", action: onBack)
            }
            VStack(spacing: 0) {
                if let title {
                    Text(title)
                        .hzFont(subtitle == nil ? HzTokens.Typography.navTitle : HzTokens.Typography.navTitleStacked)
                        .foregroundStyle(theme.colors.fg)
                        .accessibilityAddTraits(.isHeader)
                }
                if let subtitle {
                    Text(subtitle).hzFont(HzTokens.Typography.navSubtitle).foregroundStyle(theme.colors.muted)
                }
            }
            .lineLimit(1)
            .frame(maxWidth: .infinity)
            actions
        }
        .padding(.horizontal, 8)
        .frame(height: HzTokens.Size.navBar)
    }
}

extension HzNavBar where Actions == EmptyView {
    public init(_ title: String? = nil, subtitle: String? = nil, onBack: (() -> Void)? = nil) {
        self.init(title, subtitle: subtitle, onBack: onBack) { EmptyView() }
    }
}

/// One tab of an `HzTabBar`.
public struct HzTabItem: Identifiable, Sendable {
    public let id: String
    public let title: String
    public let icon: HzIcon
    public let badge: String?

    public init(_ title: String, icon: HzIcon, badge: String? = nil) {
        self.id = title
        self.title = title
        self.icon = icon
        self.badge = badge
    }
}

/// The floating tab bar: the screen's one raised tray (64 tall, pill, padding 6, gap 4); the selected tab is the
/// raised thumb (26 = 32 − 6). Place it 16 from the sides and 4 above the bottom safe area.
public struct HzTabBar: View {
    let items: [HzTabItem]
    @Binding var selection: Int
    @Environment(\.hzTheme) private var theme
    @Namespace private var thumb

    public init(_ items: [HzTabItem], selection: Binding<Int>) {
        self.items = items
        self._selection = selection
    }

    public var body: some View {
        HStack(spacing: HzTokens.Size.tabBarGap) {
            ForEach(items.indices, id: \.self) { i in tab(i) }
        }
        .padding(HzTokens.Size.tabBarPadding)
        .frame(height: HzTokens.Size.tabBar)
        .hzDepth(theme.depths.tray, in: Capsule())
        .hzAuditTag("tabbar", radius: HzTokens.Radius.pill)
    }

    private func tab(_ i: Int) -> some View {
        let item = items[i]
        let on = i == selection
        return Button {
            guard selection != i else { return }
            HzHaptics.selection()
            withAnimation(.spring(response: 0.3, dampingFraction: 0.86)) { selection = i }
        } label: {
            VStack(spacing: 3) {
                HzIconView(item.icon)
                Text(item.title).hzFont(HzTokens.Typography.tab).lineLimit(1)
            }
            .foregroundStyle(on ? theme.colors.fg : theme.colors.muted)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .overlay {
                if let badge = item.badge {
                    // Leading edge 2pt right of the tab's centre, bottom on the centre line (the design's offsets):
                    // hang it off a zero-size point at the centre.
                    Color.clear.frame(width: 0, height: 0).overlay(alignment: .bottomLeading) {
                        Text(badge)
                            .hzFont(HzTokens.Typography.badge)
                            .foregroundStyle(theme.colors.accentFg)
                            .padding(.horizontal, 5)
                            .frame(minWidth: HzTokens.Size.badge)
                            .frame(height: HzTokens.Size.badge)
                            .background(Capsule().fill(theme.colors.risk))
                            .fixedSize()
                            .offset(x: 2)
                            .accessibilityLabel("\(badge) new")
                    }
                }
            }
            .background {
                if on {
                    HzDepthPaint(depth: theme.depths.raised, shape: Capsule())
                        .matchedGeometryEffect(id: "thumb", in: thumb)
                }
            }
            .contentShape(Capsule())
        }
        .buttonStyle(HzPressStyle(shape: Capsule(), tint: !on))
        .hzAuditTag("tabbar.tab.\(i)", radius: HzTokens.Radius.pill)
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}

/// A floating pill tray message (min 52, padding 8 8 8 16, gap 12) with an optional icon and a ghost action.
public struct HzToast: View {
    let message: String
    let icon: HzIcon?
    let iconTone: HzTone
    let actionTitle: String?
    let action: () -> Void
    @Environment(\.hzTheme) private var theme

    public init(_ message: String, icon: HzIcon? = nil, iconTone: HzTone = .risk, actionTitle: String? = nil,
                action: @escaping () -> Void = {}) {
        self.message = message
        self.icon = icon
        self.iconTone = iconTone
        self.actionTitle = actionTitle
        self.action = action
    }

    public var body: some View {
        HStack(spacing: 12) {
            if let icon {
                HzIconView(icon, size: HzTokens.Size.iconSmall).foregroundStyle(theme.tone(iconTone).fg)
                    .hzAuditTag("toast.icon")
            }
            Text(message)
                .hzFont(HzTokens.Typography.subheadStrong)
                .foregroundStyle(theme.colors.fg)
                .lineLimit(1)
                .frame(maxWidth: .infinity, alignment: .leading)
                .hzAuditTag("toast.text")
            if let actionTitle {
                HzButton(actionTitle, variant: .ghost, size: .small, action: action).hzAuditTag("toast.action")
            }
        }
        .padding(EdgeInsets(top: 8, leading: 16, bottom: 8, trailing: 8))
        .frame(minHeight: HzTokens.Size.toast)
        .hzDepth(theme.depths.tray, in: Capsule())
        .hzAuditTag("toast", radius: HzTokens.Radius.pill)
        .accessibilityElement(children: .contain)
    }
}

/// The chat composer tray (60 tall, pill, padding 8, gap 4): attach, sunken pill field, send (ghost keys: the
/// field is the tray's one sunken element and nothing else in it is raised).
/// Uniform: 8 all round; keys are 44 circles (22 = 30 − 8).
public struct HzComposer: View {
    let placeholder: String
    let text: Binding<String>?
    let onAttach: () -> Void
    let onSend: () -> Void
    @Environment(\.hzTheme) private var theme

    public init(_ placeholder: String, text: Binding<String>? = nil, onAttach: @escaping () -> Void = {},
                onSend: @escaping () -> Void = {}) {
        self.placeholder = placeholder
        self.text = text
        self.onAttach = onAttach
        self.onSend = onSend
    }

    public var body: some View {
        HStack(spacing: 4) {
            HzIconButton(.clip, label: "Attach", action: onAttach)
                .hzAuditTag("composer.attach", radius: HzTokens.Radius.pill)
            HzField(placeholder, text: text, shape: .pill)
                .hzAuditTag("composer.field", radius: HzTokens.Radius.pill)
            HzIconButton(.send, label: "Send", iconSize: HzTokens.Size.iconSmall, action: onSend)
                .hzAuditTag("composer.send", radius: HzTokens.Radius.pill)
        }
        .padding(HzTokens.Size.composerPadding)
        .frame(height: HzTokens.Size.composer)
        .hzDepth(theme.depths.tray, in: Capsule())
        .hzAuditTag("composer", radius: HzTokens.Radius.pill)
    }
}

/// The bottom action bar of a pushed screen (68 tall, pill, padding 8, gap 8): two full-width buttons,
/// secondary then primary (26 = 34 − 8).
public struct HzActionBar: View {
    let secondary: HzButton
    let primary: HzButton
    @Environment(\.hzTheme) private var theme

    public init(secondary: HzButton, primary: HzButton) {
        var secondary = secondary, primary = primary
        secondary.fullWidth = true
        primary.fullWidth = true
        self.secondary = secondary
        self.primary = primary
    }

    public var body: some View {
        HStack(spacing: 8) {
            secondary.hzAuditTag("actionbar.item.0", radius: HzTokens.Radius.pill)
            primary.hzAuditTag("actionbar.item.1", radius: HzTokens.Radius.pill)
        }
        .padding(HzTokens.Size.actionBarPadding)
        .frame(height: HzTokens.Size.actionBar)
        .hzDepth(theme.depths.tray, in: Capsule())
        .hzAuditTag("actionbar", radius: HzTokens.Radius.pill)
    }
}
#endif
