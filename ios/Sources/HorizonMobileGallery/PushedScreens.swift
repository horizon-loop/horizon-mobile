#if os(iOS)
import HorizonMobile
import SwiftUI

// MARK: Session

struct SessionScreen: View {
    @State private var approve: Bool
    @State private var draft = ""
    @Environment(\.hzTheme) private var theme
    @Environment(\.galleryActions) private var actions
    @Environment(\.dismiss) private var dismiss

    init(approve: Bool = false) { _approve = State(initialValue: approve) }

    var body: some View {
        GalleryScreen(bottomInset: 88) {
            HzNavBar("Fix flaky invoice test", subtitle: "Apollo · billing-service", onBack: { dismiss() }) {
                HzIconButton(.more, label: "More") {}
            }
        } content: {
            Text("Today 09:41")
                .hzFont(HzTokens.Typography.caption)
                .foregroundStyle(theme.colors.muted)
                .frame(maxWidth: .infinity)
                .padding(.top, 16)  // 8 stream padding + 8 stamp margin
                .padding(.bottom, 16)
            UserBubble("The invoice totals test fails about one run in five on CI. Can you find out why and fix it?",
                       maxWidth: 300)
                .padding(.bottom, 24)
            HStack(spacing: 8) {
                HzIconView(.spark, size: HzTokens.Size.iconXSmall)
                    .foregroundStyle(theme.colors.ai2)
                    .frame(width: 24, height: 24)
                    .background(RoundedRectangle(cornerRadius: 8, style: .circular).fill(theme.colors.aiTint))
                Text("Apollo").hzFont(.sans(14, line: 20, weight: 600)).foregroundStyle(theme.colors.fg)
            }
            .padding(.bottom, 8)
            prose([("Found it. ", false), ("invoiceTotals", true), (" reads ", false), ("Date.now()", true),
                   (", so runs that cross midnight UTC land in the next tax period. I pinned the clock and re-ran the suite.", false)])
            HzListGroup {
                HzRow(lead: HzRowLead(.terminal), chevron: .chevronRight, action: { actions.push(.review) }) {
                    HzRowText("Ran 3 tests", subtitle: "pnpm test invoice · 4.2s")
                } trailing: {
                    HzTag("2 passed, 1 failed", tone: .warn, dot: true)
                }
            }
            .padding(.bottom, 12)
            prose([("prorates a partial month", true),
                   (" still assumes 30-day months. Switching it to the billing calendar:", false)])
            HzCodeBlock("src/invoice/proration.ts", badge: "+2 \u{2212}1") {
                HzDiffLine("const used = usage.days;")
                HzDiffLine("const days = 30;", kind: .remove)
                HzDiffLine("const days =", kind: .add)
                HzDiffLine("  daysInPeriod(period);", kind: .add)
                HzDiffLine("return used / days;")
            }
            .padding(.bottom, 12)
            HStack(spacing: 10) {
                HStack(spacing: 4) {
                    ForEach([1.0, 0.6, 0.3], id: \.self) { o in
                        Circle().fill(theme.colors.ai2).opacity(o).frame(width: 6, height: 6)
                    }
                }
                Text("Re-running the invoice suite…").hzFont(HzTokens.Typography.subhead)
                    .foregroundStyle(theme.colors.muted)
            }
            .frame(height: 32)
        }
        .overlay(alignment: .bottom) {
            HzComposer("Ask Apollo…", text: $draft, onSend: { draft = "" })
                .padding(.horizontal, 12)
                .padding(.bottom, 4)
        }
        .hzSheet(isPresented: $approve) {
            ApproveSheetContent { approve = false }
        }
    }

    /// A paragraph (16/24) with inline code spans (mono 14 on the hover tint).
    private func prose(_ runs: [(String, Bool)]) -> some View {
        var text = AttributedString()
        for (s, code) in runs {
            var run = AttributedString(s)
            if code {
                run.font = HzTypeStyle.mono(14, line: 20).font
                run.backgroundColor = theme.colors.hover
            }
            text += run
        }
        return Text(text)
            .hzFont(.sans(16, line: 24))
            .foregroundStyle(theme.colors.fg)
            .fixedSize(horizontal: false, vertical: true)
            .padding(.bottom, 12)
    }
}

// MARK: Approve

/// The approval sheet's content (actions last, primary first). Haptics on both decisions.
struct ApproveSheetContent: View {
    let done: () -> Void
    @State private var always = false

    private var alwaysAllow: AttributedString {
        var command = AttributedString("npm publish --tag next")
        command.font = HzTypeStyle.mono(14, line: 20).font
        return AttributedString("Always allow ") + command + AttributedString(" here")
    }
    @Environment(\.hzTheme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 12) {
                HzRowLead(.shield, tone: .risk, large: true)
                VStack(alignment: .leading, spacing: 0) {
                    Text("Run npm publish?").hzFont(HzTokens.Typography.title).foregroundStyle(theme.colors.fg)
                    Text("Apollo asks before commands that leave your machine.")
                        .hzFont(HzTokens.Typography.subhead).foregroundStyle(theme.colors.muted)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .padding(.bottom, 16)
            (Text(verbatim: "$ ").foregroundColor(theme.colors.muted) + Text(verbatim: "npm publish --tag next"))
                .hzFont(HzTokens.Typography.codeLarge)
                .foregroundStyle(theme.colors.fg)
                .padding(.vertical, 14)
                .padding(.horizontal, 16)
                .frame(maxWidth: .infinity, alignment: .leading)
                .hzDepth(theme.depths.sunken, in: RoundedRectangle(cornerRadius: HzTokens.Radius.code, style: .circular))
                .padding(.bottom, 16)
            Grid(alignment: .leading, horizontalSpacing: 16, verticalSpacing: 10) {
                GridRow {
                    Text("Repo").foregroundStyle(theme.colors.muted)
                    Text(verbatim: "billing-service").font(HzTypeStyle.mono(14, line: 20).font)
                }
                GridRow {
                    Text("Publishes").foregroundStyle(theme.colors.muted)
                    Text(verbatim: "@acme/billing 2.4.1-next.0")
                }
                GridRow {
                    Text("Registry").foregroundStyle(theme.colors.muted)
                    Text(verbatim: "npmjs.com · public")
                }
            }
            .hzFont(HzTokens.Typography.subhead)
            .foregroundStyle(theme.colors.fg)
            .padding(.horizontal, 4)
            .padding(.bottom, 16)
            Button {
                HzHaptics.selection()
                withAnimation(.spring(response: 0.25, dampingFraction: 0.8)) { always.toggle() }
            } label: {
                HStack(spacing: 12) {
                    Text(alwaysAllow)
                        .hzFont(HzTokens.Typography.subhead)
                        .foregroundStyle(theme.colors.fg)
                        .fixedSize(horizontal: false, vertical: true)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    HzSwitch(isOn: $always)
                }
                .padding(.horizontal, 4)
                .frame(minHeight: HzTokens.Size.row)
                .overlay(alignment: .top) { theme.colors.hair.frame(height: 1) }
                .overlay(alignment: .bottom) { theme.colors.hair.frame(height: 1) }
                .contentShape(Rectangle())
            }
            .buttonStyle(HzPressStyle(shape: Rectangle(), tint: false, scales: false))
            .padding(.bottom, 20)
            VStack(spacing: 8) {
                HzButton("Run once", fullWidth: true) {
                    HzHaptics.impact(.medium)
                    done()
                }
                HzButton("Deny", variant: .ghost, fullWidth: true) {
                    HzHaptics.impact(.rigid)
                    done()
                }
            }
        }
    }
}

/// The approve reference: the session behind a scrim with the sheet docked (ImageRenderer cannot capture a system
/// sheet, so this is the static composition of the same parts).
struct ApproveComposition: View {
    @Environment(\.hzTheme) private var theme

    var body: some View {
        ZStack(alignment: .bottom) {
            VStack(alignment: .leading, spacing: 0) {
                HzNavBar("Fix flaky invoice test", onBack: {}) { HzIconButton(.more, label: "More") {} }
                VStack(alignment: .leading, spacing: 0) {
                    UserBubble("Bump the version and publish a pre-release so web-console can try the fix.",
                               maxWidth: (390 - 32) * 0.78, depth: \.raised)
                        .padding(.top, 8)  // its 8 bottom margin collapses into the reply's 16
                    Text("Version bumped to 2.4.1-next.0. Publishing needs your OK.")
                        .hzFont(HzTokens.Typography.body)
                        .foregroundStyle(theme.colors.fg)
                        .padding(.vertical, 16)
                }
                .padding(.horizontal, 16)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            .background(theme.colors.bg.ignoresSafeArea())
            HzScrim()
            HzSheet { ApproveSheetContent {} }
        }
    }
}

// MARK: Review

struct ReviewScreen: View {
    @State private var tab = 0
    @Environment(\.hzTheme) private var theme
    @Environment(\.dismiss) private var dismiss

    private static let mono14 = HzTypeStyle.mono(14, line: 20, weight: 500)

    var body: some View {
        GalleryScreen(bottomInset: 88) {
            HzNavBar("Review changes", onBack: { dismiss() }) { HzIconButton(.more, label: "More") {} }
        } content: {
            HzCard {
                VStack(alignment: .leading, spacing: 0) {
                    HStack(spacing: 12) {
                        Text("Fix flaky invoice test").hzFont(.sans(17, line: 22, weight: 600))
                            .foregroundStyle(theme.colors.fg)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        HzTag("touches billing", tone: .risk, dot: true)
                    }
                    HStack(spacing: 4) {
                        HzIconView(.branch, size: HzTokens.Size.iconXSmall)
                        Text("apollo/pin-invoice-clock → main").hzFont(HzTokens.Typography.footnote)
                    }
                    .foregroundStyle(theme.colors.muted)
                    .padding(.top, 4)
                    HStack(spacing: 12) {
                        Text("3 files").foregroundStyle(theme.colors.fg)
                        Text("+42").foregroundStyle(theme.colors.okFg)
                        Text("\u{2212}18").foregroundStyle(theme.colors.riskFg)
                    }
                    .hzFont(Self.mono14)
                    .padding(.top, 12)
                }
            }
            .padding(.top, 8)
            HzSegmented(["Changes", "Files", "Tests"], selection: $tab,
                        textStyle: .sans(15, line: 16, weight: 500))
                .padding(.vertical, 16)
            HzListGroup {
                file("invoice/proration.ts", "src · TypeScript", "+14", "\u{2212}6", expanded: true)
                HzDiffHunk("@@ -38,7 +38,9 @@ prorate()")
                VStack(spacing: 0) {
                    HzDiffLine("export function prorate(", number: 38)
                    HzDiffLine("  usage: Usage,", number: 39)
                    HzDiffLine("  now = Date.now(),", kind: .remove, number: 40)
                    HzDiffLine("  clock: Clock,", kind: .add, number: 40)
                    HzDiffLine(") {", number: 41)
                    HzDiffLine("  const days = 30;", kind: .remove, number: 42)
                    HzDiffLine("  const period =", kind: .add, number: 42)
                    HzDiffLine("    periodAt(clock.now());", kind: .add, number: 43)
                    HzDiffLine("  const days =", kind: .add, number: 44)
                    HzDiffLine("    daysInPeriod(period);", kind: .add, number: 45)
                    HzDiffLine("  return usage.days / days;", number: 46)
                }
                .padding(.bottom, 8)
            }
            HzListGroup {
                file("invoice/clock.ts", "src · new file", "+20", "\u{2212}4", expanded: false)
                file("totals.test.ts", "test/invoice", "+8", "\u{2212}8", expanded: false)
            }
            .padding(.top, 12)
        }
        .overlay(alignment: .bottom) {
            HzActionBar(secondary: HzButton("Request changes", variant: .secondary) { HzHaptics.impact(.rigid) },
                        primary: HzButton("Approve", icon: .check) {
                            HzHaptics.impact(.medium)
                            dismiss()
                        })
                .padding(.horizontal, 16)
                .padding(.bottom, 4)
        }
    }

    private func file(_ path: String, _ dir: String, _ plus: String, _ minus: String, expanded: Bool) -> some View {
        HzRow(lead: HzRowLead(.file), chevron: expanded ? .chevronDown : .chevronRight, action: {}) {
            HzRowText(path, subtitle: dir, titleStyle: Self.mono14)
        } trailing: {
            HStack(spacing: 8) {
                Text(plus).foregroundStyle(theme.colors.okFg)
                Text(minus).foregroundStyle(theme.colors.riskFg)
            }
            .hzFont(.mono(13, line: 16, weight: 500))
            .fixedSize()
        }
    }
}
#endif
