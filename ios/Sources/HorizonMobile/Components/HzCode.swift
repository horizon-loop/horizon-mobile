#if os(iOS)
import SwiftUI

public enum HzDiffKind: Sendable {
    case context, add, remove
}

/// One diff line (mono 13/20, 16 side padding): optional right-aligned line number (28 wide), sign column (16),
/// code (one line, tail-truncated). Added lines tint ok, removed lines tint risk.
public struct HzDiffLine: View {
    let text: String
    let kind: HzDiffKind
    let number: Int?
    @Environment(\.hzTheme) private var theme

    public init(_ text: String, kind: HzDiffKind = .context, number: Int? = nil) {
        self.text = text
        self.kind = kind
        self.number = number
    }

    public var body: some View {
        HStack(spacing: 0) {
            if let number {
                Text(verbatim: "\(number)")
                    .foregroundStyle(theme.colors.muted)
                    .frame(width: 20, alignment: .trailing)
                    .padding(.trailing, 8)
            }
            Text(verbatim: sign).foregroundStyle(signColor).frame(width: 16, alignment: .leading)
            Text(verbatim: text).foregroundStyle(theme.colors.fg).lineLimit(1).truncationMode(.tail)
        }
        .hzFont(HzTokens.Typography.code)
        .padding(.horizontal, 16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(tint)
    }

    private var sign: String {
        switch kind {
        case .context: return " "
        case .add: return "+"
        case .remove: return "\u{2212}"
        }
    }

    private var signColor: Color {
        switch kind {
        case .context: return theme.colors.muted
        case .add: return theme.colors.okFg
        case .remove: return theme.colors.riskFg
        }
    }

    private var tint: Color {
        switch kind {
        case .context: return .clear
        case .add: return theme.colors.okTint
        case .remove: return theme.colors.riskTint
        }
    }
}

/// A hunk header line (mono 13/20, muted, hover tint, hairline above).
public struct HzDiffHunk: View {
    let text: String
    @Environment(\.hzTheme) private var theme

    public init(_ text: String) { self.text = text }

    public var body: some View {
        Text(verbatim: text)
            .hzFont(HzTokens.Typography.code)
            .foregroundStyle(theme.colors.muted)
            .lineLimit(1)
            .padding(.vertical, 6)
            .padding(.horizontal, 16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(theme.colors.hover)
            .overlay(alignment: .top) { theme.colors.hair.frame(height: 1) }
    }
}

/// A code card: a 44pt header (file icon, mono path, trailing tag) over diff lines, 8 above and below the lines.
public struct HzCodeBlock<Lines: View>: View {
    let title: String
    let icon: HzIcon
    let badge: String?
    let lines: Lines
    @Environment(\.hzTheme) private var theme

    public init(_ title: String, icon: HzIcon = .file, badge: String? = nil, @ViewBuilder lines: () -> Lines) {
        self.title = title
        self.icon = icon
        self.badge = badge
        self.lines = lines()
    }

    public var body: some View {
        HzCard(padding: 0) {
            VStack(spacing: 0) {
                HStack(spacing: 8) {
                    HzIconView(icon, size: HzTokens.Size.iconXSmall)
                    Text(verbatim: title)
                        .hzFont(.mono(13, line: 16, weight: 500))
                        .lineLimit(1)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    if let badge { HzTag(badge) }
                }
                .foregroundStyle(theme.colors.muted)
                .padding(.leading, 16)
                .padding(.trailing, 8)
                .frame(height: HzTokens.Size.minTarget)
                .overlay(alignment: .bottom) { theme.colors.hair.frame(height: 1) }
                VStack(spacing: 0) { lines }
                    .padding(.vertical, 8)
            }
        }
    }
}
#endif
