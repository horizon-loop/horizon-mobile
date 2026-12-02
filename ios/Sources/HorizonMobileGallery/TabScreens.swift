#if os(iOS)
import HorizonMobile
import SwiftUI

// MARK: Agents

struct AgentsScreen: View {
    @Environment(\.hzTheme) private var theme
    @Environment(\.galleryActions) private var actions

    var body: some View {
        GalleryScreen {
            HzNavBar {
                HzIconButton(.search, label: "Search agents") {}
            }
        } content: {
            HzLargeTitle("Agents", subtitle: "3 running · 1 needs you").padding(.top, 4)
            needsYou.padding(.top, 16)
            HzSectionLabel("Running")
            HzListGroup {
                running("Fix flaky invoice test", "billing-service · step 3 of 7", 0.42, "4m")
                running("Migrate charts to v3 API", "web-console · step 6 of 9", 0.68, "11m")
                running("Add dark tokens to Tag", "design-system · step 1 of 4", 0.15, "1m")
            }
            HzSectionLabel("Done today")
            HzListGroup {
                HzRow("Retry webhooks with backoff", subtitle: "billing-service · PR #212 opened",
                      lead: HzRowLead(.check, tone: .ok), chevron: .chevronRight, action: { actions.push(.review) })
                HzRow("Split search index by locale", subtitle: "web-console · merged",
                      lead: HzRowLead(.check, tone: .ok), chevron: .chevronRight, action: { actions.push(.review) })
            }
        }
        .overlay(alignment: .bottomTrailing) {
            HzButton("New task", variant: .ai, icon: .spark) { actions.push(.session(approve: false)) }
                .padding(.trailing, 16)
                .padding(.bottom, 84)
        }
    }

    private var needsYou: some View {
        HzCard {
            VStack(alignment: .leading, spacing: 12) {
                HStack(alignment: .top, spacing: 12) {
                    HzRowLead(.shield, tone: .risk)
                    VStack(alignment: .leading, spacing: 0) {
                        Text("Apollo wants to run a command").hzFont(HzTokens.Typography.headline)
                            .foregroundStyle(theme.colors.fg)
                        Text(verbatim: "npm publish --tag next").hzFont(.mono(14, line: 20, weight: 500))
                            .foregroundStyle(theme.colors.fg)
                        Text("billing-service · 2 min ago").hzFont(HzTokens.Typography.footnote)
                            .foregroundStyle(theme.colors.muted)
                    }
                }
                HStack(spacing: 8) {
                    HzButton("Deny", variant: .secondary, size: .small, fullWidth: true) {
                        HzHaptics.impact(.rigid)
                    }
                    HzButton("Review", size: .small, fullWidth: true) { actions.push(.session(approve: true)) }
                }
            }
        }
    }

    private func running(_ title: String, _ subtitle: String, _ progress: CGFloat, _ time: String) -> some View {
        HzRow(lead: HzRowLead(.bot, tone: .ai), action: { actions.push(.session(approve: false)) }) {
            HzRowText(title, subtitle: subtitle) { ProgressTrack(value: progress) }
        } trailing: {
            HzTag(time, tone: .accent, dot: true)
        }
    }
}

// MARK: Runs

struct RunsScreen: View {
    @State private var filter = 0
    @State private var swiped: Bool
    @State private var toast: Bool
    @Environment(\.hzTheme) private var theme
    @Environment(\.galleryActions) private var actions

    /// The reference state: the failed run swiped open and the rollback toast shown.
    init(swiped: Bool = false, toast: Bool = false) {
        _swiped = State(initialValue: swiped)
        _toast = State(initialValue: toast)
    }

    private static let mono = HzTypeStyle.mono(13, line: 20)

    var body: some View {
        GalleryScreen {
            HzNavBar {
                HzIconButton(.filter, label: "Filter runs") {}
            }
        } content: {
            HzLargeTitle("Runs").padding(.top, 4)
            HzScroll(.horizontal) {
                HStack(spacing: 8) {
                    ForEach(Array(["All", "Failed", "Running", "Deploys", "Scheduled"].enumerated()), id: \.offset) { i, t in
                        HzChip(t, isOn: filter == i, count: i == 1 ? "2" : nil) {
                            withAnimation(.easeOut(duration: HzTokens.Motion.fast)) { filter = i }
                        }
                    }
                }
                .padding(.vertical, 4)
                .padding(.trailing, 16)
            }
            // The chip row runs off the right edge of the screen (it scrolls).
            .padding(.trailing, -16)
            .padding(.top, 8)
            HzSectionLabel("Today")
            HzListGroup {
                run(.run, .accent, "Add usage chart to billing overview", "web-console · a41c9e2 · 3m 02s", "now")
                SwipeRow(open: $swiped) {
                    run(.xCircle, .risk, "Bump tokens to 1.1 and regenerate themes",
                        "design-system · c7d0e54 · 1m 47s", "10:58")
                } actions: {
                    swipeAction("Retry", .retry, depth: theme.depths.accent, fg: theme.colors.accentFg) {
                        withAnimation { swiped = false; toast = true }
                    }
                    swipeAction("Logs", .logs, depth: theme.depths.raised.fillOnly, fg: theme.colors.fg) {
                        withAnimation { swiped = false }
                    }
                }
                run(.rocket, .risk, "Deploy #4821: ship usage-based pricing page", "web-console · 7be2f90 · 6m 31s", "10:41")
                run(.checkCircle, .ok, "Fix webhook retry backoff for Stripe events", "billing-service · 9f3b21c · 4m 18s", "09:26")
                run(.checkCircle, .ok, "Migrate invoices table to bigint ids", "billing-service · 2d81aa6 · 8m 54s", "08:13")
            }
            HzSectionLabel("Yesterday")
            HzListGroup {
                run(.checkCircle, .ok, "Split Button into Button and IconButton", "design-system · 51c0d3e · 2m 09s", "18:37")
                run(.rocket, .ok, "Deploy #4817: dunning emails v2", "billing-service · e04b7c1 · 5m 40s", "16:05")
            }
        }
        .overlay(alignment: .bottom) {
            if toast {
                HzToast("Deploy #4821 rolled back", icon: .retry, iconTone: .risk, actionTitle: "Undo") {
                    withAnimation { toast = false }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 80)
                .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
    }

    private func run(_ icon: HzIcon, _ tone: HzTone, _ title: String, _ meta: String, _ time: String) -> some View {
        HzRow(lead: HzRowLead(icon, tone: tone), chevron: .chevronRight,
              action: { actions.push(.session(approve: false)) }) {
            HzRowText(title, subtitle: meta, subtitleStyle: Self.mono)
        } trailing: {
            Text(time).hzFont(HzTokens.Typography.footnote).foregroundStyle(theme.colors.muted).fixedSize()
        }
    }

    private func swipeAction(_ title: String, _ icon: HzIcon, depth: HzDepth, fg: Color,
                             action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 4) {
                HzIconView(icon, size: HzTokens.Size.iconSmall)
                Text(title).hzFont(.sans(13, line: 16, weight: 600))
            }
            .foregroundStyle(fg)
            .frame(width: 72)
            .frame(maxHeight: .infinity)
            .background(HzDepthPaint(depth: depth, shape: Rectangle()))
        }
        .buttonStyle(HzPressStyle(shape: Rectangle(), scales: false))
    }
}

/// A row that slides left (144pt) to reveal two 72pt actions; the hairline above it stays put.
struct SwipeRow<Row: View, Actions: View>: View {
    @Binding var open: Bool
    let row: Row
    let actions: Actions
    @GestureState private var drag: CGFloat = 0
    @Environment(\.hzTheme) private var theme

    init(open: Binding<Bool>, @ViewBuilder row: () -> Row, @ViewBuilder actions: () -> Actions) {
        _open = open
        self.row = row()
        self.actions = actions()
    }

    var body: some View {
        let reveal: CGFloat = 144
        let offset = min(0, max(-reveal - 24, (open ? -reveal : 0) + drag))
        row
            .background(theme.colors.card)
            .offset(x: offset)
            .background(alignment: .trailing) {
                HStack(spacing: 0) { actions }.opacity(offset < 0 ? 1 : 0)
            }
            .clipped()  // the actions' rings stay inside the row
            .gesture(
                DragGesture(minimumDistance: 12)
                    .updating($drag) { value, state, _ in state = value.translation.width }
                    .onEnded { value in
                        withAnimation(.spring(response: 0.3, dampingFraction: 0.86)) {
                            open = (open ? -reveal : 0) + value.translation.width < -reveal / 2
                        }
                    }
            )
    }
}

// MARK: Inbox

struct InboxScreen: View {
    @Environment(\.galleryActions) private var actions

    var body: some View {
        GalleryScreen {
            HzNavBar()
        } content: {
            HzLargeTitle("Inbox", subtitle: "2 need you").padding(.top, 4)
            HzListGroup {
                HzRow("Apollo wants to run a command", subtitle: "npm publish --tag next · billing-service",
                      lead: HzRowLead(.shield, tone: .risk), chevron: .chevronRight,
                      action: { actions.push(.session(approve: true)) })
                HzRow("Review changes", subtitle: "Fix flaky invoice test · 3 files",
                      lead: HzRowLead(.branch, tone: .accent), chevron: .chevronRight, action: { actions.push(.review) })
            }
            .padding(.top, 16)
            HzSectionLabel("Gallery")
            HzListGroup {
                HzRow("Components", subtitle: "Every Horizon Mobile component", lead: HzRowLead(.spark, tone: .ai),
                      chevron: .chevronRight, action: { actions.push(.components) })
                HzRow("Agent components", subtitle: "Blueprint, Question, ReviewFinding, DecisionCard",
                      lead: HzRowLead(.spark, tone: .ai), chevron: .chevronRight,
                      action: { actions.push(.agentComponents) })
            }
        }
    }
}

// MARK: Settings

struct SettingsScreen: View {
    @Binding var appearance: Int
    @State private var askCommands = true
    @State private var autoReadOnly = false
    @State private var approvals = true
    @State private var failures = true
    @Environment(\.hzTheme) private var theme

    var body: some View {
        GalleryScreen {
            EmptyView()
        } content: {
            HzLargeTitle("Settings").padding(.top, 8)
            account.padding(.top, 12)
            HzSectionLabel("Agents", top: 20)
            HzListGroup {
                HzRow("Default model", lead: HzRowLead(.spark, tone: .ai), chevron: .chevronRight, action: {}) {
                    value("Apollo Deep")
                }
                toggleRow("Ask before running commands", .terminal, .neutral, $askCommands)
                toggleRow("Auto-approve read-only tools", .eye, .neutral, $autoReadOnly)
            }
            HzSectionLabel("Notifications", top: 20)
            HzListGroup {
                toggleRow("Approvals", .shieldCheck, .accent, $approvals)
                toggleRow("Run failures", .alert, .risk, $failures)
                HzRow("Quiet hours", lead: HzRowLead(.moon), chevron: .chevronRight, action: {}) {
                    value("22:00–07:00")
                }
            }
            HzSectionLabel("Appearance", top: 20)
            HzCard {
                HzSegmented(["Light", "Dark", "System"], selection: $appearance)
            }
            HzSectionLabel("About", top: 20)
            HzListGroup {
                HzRow("Version", lead: HzRowLead(.info)) {
                    Text("1.1.0").hzFont(.mono(14, line: 20)).foregroundStyle(theme.colors.muted)
                }
            }
            HzListGroup {
                HzRow(action: {}) {
                    Text("Sign out").hzFont(HzTokens.Typography.headline).foregroundStyle(theme.colors.risk)
                        .frame(maxWidth: .infinity)
                }
            }
            .padding(.top, 20)
        }
    }

    private var account: some View {
        HzCard {
            HStack(spacing: 12) {
                Text("AL")
                    .hzFont(.sans(17, line: 17, weight: 600, tracking: 0.34))
                    .foregroundStyle(theme.colors.accentFg)
                    .frame(width: 48, height: 48)
                    .background(Circle().fill(LinearGradient(colors: [theme.colors.ai1, theme.colors.ai2],
                                                             startPoint: .topLeading, endPoint: .bottomTrailing)))
                VStack(alignment: .leading, spacing: 0) {
                    Text("Ada Lovelace").hzFont(.sans(17, line: 22, weight: 600)).foregroundStyle(theme.colors.fg)
                    Text(verbatim: "ada@example.com").hzFont(HzTokens.Typography.footnote)
                        .foregroundStyle(theme.colors.muted)
                }
                .lineLimit(1)
                .frame(maxWidth: .infinity, alignment: .leading)
                HzIconView(.chevronRight, size: HzTokens.Size.iconSmall).foregroundStyle(theme.colors.muted)
            }
        }
    }

    private func value(_ text: String) -> some View {
        Text(text).hzFont(HzTokens.Typography.subhead).foregroundStyle(theme.colors.muted).fixedSize()
    }

    private func toggleRow(_ title: String, _ icon: HzIcon, _ tone: HzTone, _ isOn: Binding<Bool>) -> some View {
        HzRow(title, lead: HzRowLead(icon, tone: tone), action: {
            HzHaptics.selection()
            withAnimation(.spring(response: 0.25, dampingFraction: 0.8)) { isOn.wrappedValue.toggle() }
        }) {
            HzSwitch(isOn: isOn)
        }
    }
}
#endif
