#if os(iOS)
import HorizonMobile
import SwiftUI

/// Every component on one page (the `components` reference: 390 wide, padding 24 16 32).
struct ComponentsPage: View {
    @State private var segment = 0
    @State private var chip = 0
    @State private var askCommands = true
    @State private var autoReadOnly = false
    @State private var tab = 0
    @State private var bell = true
    @State private var search = ""
    @State private var branch = ""
    @Environment(\.hzTheme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text("Horizon Mobile").hzFont(HzTokens.Typography.title).foregroundStyle(theme.colors.fg)
                .padding(.bottom, 4)
            Text("HorizonUI 1.1's palette and soft depth, rebuilt for the thumb: 44pt targets, pills, one raised tray per screen.")
                .hzFont(HzTokens.Typography.footnote).foregroundStyle(theme.colors.muted)
                .fixedSize(horizontal: false, vertical: true)

            HzSectionLabel("Buttons · 52 / 36")
            VStack(alignment: .leading, spacing: 8) {
                HzButton("Approve changes", fullWidth: true) {}
                HStack(spacing: 8) {
                    HzButton("Request changes", variant: .secondary, fullWidth: true) {}
                    HzButton("Skip", variant: .ghost) {}
                }
                HStack(spacing: 8) {
                    HzButton("Ask Apollo", variant: .ai, icon: .spark, fullWidth: true) {}
                    HzButton("Roll back", variant: .danger, fullWidth: true) {}
                }
                FlowLayout {
                    HzButton("Review", size: .small) {}
                    HzButton("Deny", variant: .secondary, size: .small) {}
                    HzButton("Later", variant: .ghost, size: .small) {}
                    HzButton("Retry", variant: .accent, size: .small) {}
                }
            }

            HzSectionLabel("Icon buttons · 44")
            HStack(spacing: 8) {
                HzIconButton(.back, label: "Back") {}
                HzIconButton(.search, label: "Search") {}
                HzIconButton(.bell, label: "Notifications on", isOn: bell) { bell.toggle() }
                HzIconButton(.more, label: "More") {}
            }

            HzSectionLabel("Segmented · chips · tags")
            VStack(alignment: .leading, spacing: 12) {
                HzSegmented(["Changes", "Files", "Tests"], selection: $segment)
                HStack(spacing: 8) {
                    ForEach(Array(["All", "Failed · 2", "Running", "Deploys"].enumerated()), id: \.offset) { i, t in
                        HzChip(t, isOn: chip == i) { chip = i }
                    }
                }
                FlowLayout {
                    HzTag("passing", tone: .ok, dot: true)
                    HzTag("2 failing", tone: .risk, dot: true)
                    HzTag("waiting", tone: .warn, dot: true)
                    HzTag("running", tone: .accent, dot: true)
                    HzTag("draft")
                }
            }

            HzSectionLabel("Fields · switches")
            VStack(alignment: .leading, spacing: 12) {
                HzField("Search runs", text: $search, icon: .search, shape: .pill)
                HzField("Branch name", text: $branch)
                HzListGroup {
                    HzRow("Ask before running commands", action: { askCommands.toggle() }) {
                        HzSwitch(isOn: $askCommands)
                    }
                    HzRow("Auto-approve read-only tools", action: { autoReadOnly.toggle() }) {
                        HzSwitch(isOn: $autoReadOnly)
                    }
                }
            }

            HzSectionLabel("List rows · 56")
            HzListGroup {
                HzRow("Fix flaky invoice test", subtitle: "billing-service · step 3 of 7",
                      lead: HzRowLead(.bot, tone: .ai)) {
                    HzTag("4m", tone: .accent, dot: true)
                }
                HzRow("Retry webhooks with backoff", subtitle: "PR #212 opened", lead: HzRowLead(.check, tone: .ok),
                      chevron: .chevronRight, action: {})
                HzRow(lead: HzRowLead(.x, tone: .risk), chevron: .chevronRight, action: {}) {
                    HzRowText("Bump image resizer to 4.2", subtitle: "worker · e5d2b10 · 4m 40s",
                              subtitleStyle: .sans(13, line: 20))
                }
            }

            HzSectionLabel("Card")
            HzCard {
                VStack(alignment: .leading, spacing: 0) {
                    Text("Success rate, 7 days").hzFont(HzTokens.Typography.headline)
                        .foregroundStyle(theme.colors.fg)
                    Text("99.2%").hzFont(.sans(32, line: 38, weight: 700)).foregroundStyle(theme.colors.fg)
                        .padding(.top, 4)
                    Text("+0.4 pts").hzFont(HzTokens.Typography.footnote).foregroundStyle(theme.colors.okFg)
                }
            }

            HzSectionLabel("Toast")
            HzToast("Deploy #4821 rolled back", actionTitle: "Undo")

            HzSectionLabel("Tab bar · the raised tray")
            HzTabBar(GalleryTab.items(inboxBadge: "2"), selection: $tab)

            HzSectionLabel("Sheet")
            HzSheet(style: .floating) {
                VStack(alignment: .leading, spacing: 0) {
                    Text("Run npm publish?").hzFont(HzTokens.Typography.title).foregroundStyle(theme.colors.fg)
                        .padding(.bottom, 8)
                    Text("Sheets carry decisions; their actions sit at the bottom, primary first.")
                        .hzFont(HzTokens.Typography.footnote).foregroundStyle(theme.colors.muted)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.bottom, 16)
                    VStack(spacing: 8) {
                        HzButton("Run once", fullWidth: true) { HzHaptics.impact(.medium) }
                        HzButton("Deny", variant: .ghost, fullWidth: true) { HzHaptics.impact(.rigid) }
                    }
                }
            }
        }
        .padding(EdgeInsets(top: 24, leading: 16, bottom: 32, trailing: 16))
        .frame(maxWidth: .infinity, alignment: .topLeading)
        .background(theme.colors.bg)
    }
}

/// The pushed Components screen in the app: nav bar over the scrolling page.
struct ComponentsScreen: View {
    @Environment(\.hzTheme) private var theme
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(spacing: 0) {
            HzNavBar("Components", onBack: { dismiss() })
            HzScroll { ComponentsPage() }
        }
        .background(theme.colors.bg.ignoresSafeArea())
    }
}
#endif
