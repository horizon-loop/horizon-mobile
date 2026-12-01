#if os(iOS)
import HorizonCore
import SwiftUI

/// A sunken pill track with a raised thumb on the selected segment: 44 tall, 3 padding, 2 gap (19 = 22 − 3).
public struct HzSegmented: View {
    let options: [String]
    @Binding var selection: Int
    let textStyle: HzTypeStyle
    @Environment(\.hzTheme) private var theme
    @Namespace private var thumb

    /// `textStyle`: 500 14 by default (the review screen uses 15).
    public init(_ options: [String], selection: Binding<Int>,
                textStyle: HzTypeStyle = .sans(14, line: 16, weight: 500)) {
        self.options = options
        self._selection = selection
        self.textStyle = textStyle
    }

    public var body: some View {
        HStack(spacing: HzTokens.Size.segmentedGap) {
            ForEach(options.indices, id: \.self) { i in
                let on = i == selection
                Button {
                    guard selection != i else { return }
                    HzHaptics.selection()
                    withAnimation(.spring(response: 0.3, dampingFraction: 0.86)) { selection = i }
                } label: {
                    Text(options[i])
                        .hzFont(textStyle)
                        .lineLimit(1)
                        .foregroundStyle(on ? theme.colors.fg : theme.colors.muted)
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .background {
                            if on {
                                HzDepthPaint(depth: theme.depths.raised, shape: Capsule())
                                    .matchedGeometryEffect(id: "thumb", in: thumb)
                            }
                        }
                        .contentShape(Capsule())
                }
                .buttonStyle(HzPressStyle(shape: Capsule(), tint: !on))
                .hzAuditTag("segmented.item.\(i)", radius: HzTokens.Radius.pill)
                .accessibilityAddTraits(on ? .isSelected : [])
            }
        }
        .padding(HzTokens.Size.segmentedPadding)
        .frame(height: HzTokens.Size.segmented)
        .hzDepth(theme.depths.sunken, in: Capsule())
        .hzAuditTag("segmented", radius: HzTokens.Radius.pill)
    }
}

/// A 36pt filter chip: hover-tinted, raised when on. `count` is a mono risk figure after the label.
public struct HzChip: View {
    let title: String
    let isOn: Bool
    let count: String?
    let action: () -> Void
    @Environment(\.hzTheme) private var theme

    public init(_ title: String, isOn: Bool = false, count: String? = nil, action: @escaping () -> Void = {}) {
        self.title = title
        self.isOn = isOn
        self.count = count
        self.action = action
    }

    public var body: some View {
        Button(action: action) {
            HStack(spacing: 6) {
                Text(title).hzFont(HzTokens.Typography.chip)
                if let count {
                    Text(count).hzFont(.mono(12, line: 16, weight: 500).weighted(600))
                        .foregroundStyle(theme.colors.riskFg)
                }
            }
            .lineLimit(1)
            .hzAuditTag("chip.content")
            .foregroundStyle(theme.colors.fg)
            .padding(.horizontal, 14)
            .frame(height: HzTokens.Size.chip)
            .background {
                if isOn {
                    HzDepthPaint(depth: theme.depths.raised, shape: Capsule())
                } else {
                    Capsule().fill(theme.colors.hover)
                }
            }
            .hzAuditTag("chip", radius: HzTokens.Radius.pill)
        }
        .buttonStyle(HzPressStyle(shape: Capsule()))
        .accessibilityAddTraits(isOn ? .isSelected : [])
    }
}

public enum HzTone: Sendable, CaseIterable {
    case neutral, ok, risk, warn, accent, ai
}

extension HzTheme {
    /// Background tint and foreground for a status tone.
    public func tone(_ tone: HzTone) -> (tint: Color, fg: Color) {
        switch tone {
        case .neutral: return (colors.hover, colors.fg)
        case .ok: return (colors.okTint, colors.okFg)
        case .risk: return (colors.riskTint, colors.riskFg)
        case .warn: return (colors.warnTint, colors.warnFg)
        case .accent: return (colors.accentTint, colors.accentText)
        case .ai: return (colors.aiTint, colors.ai2)
        }
    }
}

/// A 24pt status tag: tinted pill, optional leading dot.
public struct HzTag: View {
    let text: String
    let tone: HzTone
    let dot: Bool
    @Environment(\.hzTheme) private var theme

    public init(_ text: String, tone: HzTone = .neutral, dot: Bool = false) {
        self.text = text
        self.tone = tone
        self.dot = dot
    }

    public var body: some View {
        let (tint, fg) = theme.tone(tone)
        HStack(spacing: 6) {
            if dot { Circle().fill(fg).frame(width: HzTokens.Size.dot, height: HzTokens.Size.dot) }
            Text(text).hzFont(HzTokens.Typography.caption).lineLimit(1)
        }
        .foregroundStyle(fg)
        .padding(.horizontal, 10)
        .frame(height: HzTokens.Size.tag)
        .background(Capsule().fill(tint))
        .fixedSize()
    }
}

/// A 38×22 switch, E2 "grip key, oval": a round sunken track padded 3 around a 20×16 pill key with two grip ridges
/// (concentric: 11 − 3 = 8); the track takes the raised accent fill when on.
/// Put it in a 56pt row and make the whole row toggle it.
public struct HzSwitch: View {
    @Binding var isOn: Bool
    @Environment(\.hzTheme) private var theme

    public init(isOn: Binding<Bool>) { self._isOn = isOn }

    public var body: some View {
        Button {
            HzHaptics.selection()
            withAnimation(.spring(response: 0.25, dampingFraction: 0.8)) { isOn.toggle() }
        } label: {
            let track = RoundedRectangle(cornerRadius: HzTokens.Radius.switchTrack, style: .circular)
            let knob = RoundedRectangle(cornerRadius: HzTokens.Radius.switchKnob, style: .circular)
            Color.clear
                .frame(width: HzTokens.Size.switchKnobWidth, height: HzTokens.Size.switchKnob)
                .hzDepth(theme.depths.raised.withFill([theme.colors.knob]), in: knob)
                .overlay(HzSwitchGrip())
                .hzAuditTag("switch.knob", radius: HzTokens.Radius.switchKnob)
                .frame(maxWidth: .infinity, alignment: isOn ? .trailing : .leading)
                .padding(HzTokens.Size.switchPadding)
                .frame(width: HzTokens.Size.switchWidth, height: HzTokens.Size.switchHeight)
                .hzDepth(isOn ? theme.depths.accent : theme.depths.sunken, in: track)
                .hzAuditTag("switch", radius: HzTokens.Radius.switchTrack)
        }
        .buttonStyle(HzPressStyle(shape: RoundedRectangle(cornerRadius: HzTokens.Radius.switchTrack), tint: false))
        .accessibilityRepresentation { Toggle(isOn: $isOn) { EmptyView() } }
    }
}

public enum HzFieldShape: Sendable {
    /// 52 tall, radius 14.
    case rounded
    /// 44 tall pill.
    case pill
}

/// A sunken text field: rounded (52, r14) or pill (44), optional leading icon, muted placeholder. Without a text
/// binding it shows the placeholder only (a field that opens search elsewhere).
public struct HzField: View {
    let placeholder: String
    let text: Binding<String>?
    let icon: HzIcon?
    let shape: HzFieldShape
    @Environment(\.hzTheme) private var theme
    @Environment(\.hzStaticRendering) private var isStatic

    public init(_ placeholder: String, text: Binding<String>? = nil, icon: HzIcon? = nil,
                shape: HzFieldShape = .rounded) {
        self.placeholder = placeholder
        self.text = text
        self.icon = icon
        self.shape = shape
    }

    public var body: some View {
        HStack(spacing: 10) {
            if let icon { HzIconView(icon, size: HzTokens.Size.iconSmall) }
            ZStack(alignment: .leading) {
                if text?.wrappedValue.isEmpty ?? true {
                    Text(placeholder).lineLimit(1).allowsHitTesting(false)
                }
                if let text, !isStatic {
                    TextField("", text: text)
                        .foregroundStyle(theme.colors.fg)
                        .tint(theme.colors.accent)
                        .accessibilityLabel(placeholder)
                }
            }
            .hzFont(HzTokens.Typography.body)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .foregroundStyle(theme.colors.muted)
        .padding(.horizontal, 16)
        .frame(height: shape == .pill ? HzTokens.Size.fieldPill : HzTokens.Size.field)
        .background {
            switch shape {
            case .pill: HzDepthPaint(depth: theme.depths.sunken, shape: Capsule())
            case .rounded:
                HzDepthPaint(depth: theme.depths.sunken,
                             shape: RoundedRectangle(cornerRadius: HzTokens.Radius.field, style: .circular))
            }
        }
        .hzAuditTag("field", radius: shape == .pill ? HzTokens.Radius.pill : HzTokens.Radius.field)
    }
}
#endif
