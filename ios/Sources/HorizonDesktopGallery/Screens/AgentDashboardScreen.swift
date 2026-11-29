#if os(macOS)
import HorizonCore
import HorizonDesktop
import SwiftUI

// The agent operations dashboard (playground AgentDashboard, section screens-agent-dashboard): runs, sessions, spend
// and the active workflow. Prop-driven demo data; nothing runs.

extension DesktopStories {
    @MainActor static var dashboardScreenStories: [DesktopStory] {
        [
            DesktopStory("screen-agent-dashboard", section: "screens-agent-dashboard", width: 1440, height: 900) {
                AgentDashboardScreen()
            },
        ]
    }
}

private struct DashboardRun: Identifiable {
    enum Status { case running, passed, failed, waiting }

    let id: String
    let name: String
    let status: Status
    let seconds: Int
    let owner: String
    let cost: Double

    var badge: (label: String, tone: HzTone) {
        switch status {
        case .running: return ("Running", .accent)
        case .waiting: return ("Waiting for you", .warning)
        case .failed: return ("Failed", .danger)
        case .passed: return ("Passed", .success)
        }
    }

    var duration: String { "\(seconds / 60)m \(String(format: "%02d", seconds % 60))s" }
}

private let runs: [DashboardRun] = [
    DashboardRun(id: "r1", name: "Nightly triage", status: .running, seconds: 312, owner: "Ada Lovelace", cost: 1.84),
    DashboardRun(id: "r2", name: "Rate table refactor", status: .waiting, seconds: 905, owner: "Grace Hopper", cost: 3.2),
    DashboardRun(id: "r3", name: "Flaky rounding test", status: .failed, seconds: 188, owner: "Alan Turing", cost: 0.74),
    DashboardRun(id: "r4", name: "Ledger export docs", status: .passed, seconds: 421, owner: "Barbara Liskov", cost: 0.92),
    DashboardRun(id: "r5", name: "Webhook retry audit", status: .passed, seconds: 1260, owner: "Edsger Dijkstra",
                 cost: 4.15),
    DashboardRun(id: "r6", name: "Billing import cleanup", status: .passed, seconds: 96, owner: "Donald Knuth", cost: 0.31),
    DashboardRun(id: "r7", name: "Schema migration plan", status: .passed, seconds: 733, owner: "Ada Lovelace", cost: 2.08),
]

private let sections: [HzSidebarSection] = [
    HzSidebarSection("workspace", title: "Workspace", items: [
        HzSidebarItem("agents", label: "Agents", icon: .bot),
        HzSidebarItem("runs", label: "Runs", icon: .play),
        HzSidebarItem("workflows", label: "Workflows", icon: .gitBranch),
        HzSidebarItem("datasets", label: "Datasets", icon: .database),
    ]),
    HzSidebarSection("admin", title: "Admin", items: [
        HzSidebarItem("usage", label: "Usage", icon: .chart),
        HzSidebarItem("settings", label: "Settings", icon: .settings),
    ]),
]

private let sessions: [HzSessionItem] = [
    HzSessionItem("s1", title: "Move InvoiceService onto RateTable", status: .acting, updated: "now",
                  branch: "rate-table-refactor", changes: .init(added: 42, removed: 31)),
    HzSessionItem("s2", title: "Approve the ledger export change", status: .waiting, updated: "2m",
                  branch: "ledger-export", changes: .init(added: 8, removed: 2), unread: true),
]

private let nodes: [HzFlowNode] = [
    HzFlowNode("t", label: "Nightly schedule", kind: .trigger, status: .done, detail: "02:00 UTC"),
    HzFlowNode("c", label: "Any failures?", kind: .condition, status: .done, detail: "14 failing tests"),
    HzFlowNode("a", label: "Triage agent", kind: .agent, status: .running, detail: "Grouping failures"),
    HzFlowNode("o", label: "Post summary", kind: .output, detail: "All green"),
]

private let edges: [HzFlowEdge] = [
    HzFlowEdge(from: "t", to: "c"), HzFlowEdge(from: "c", to: "a", label: "yes"),
    HzFlowEdge(from: "c", to: "o", label: "no"),
]

/// Insight cards without body text keep the carousel one row tall, so the whole screen fits the viewport.
private let insights: [HzInsight] = [
    HzInsight("flaky", title: "Test flakiness", value: "2.1%", delta: -18.4,
              series: [4.2, 4.0, 3.8, 3.9, 3.4, 3.1, 2.9, 2.6, 2.4, 2.2, 2.1], tone: .success),
    HzInsight("build", title: "Build time", value: "6m 12s", delta: 4.3,
              series: [5.4, 5.5, 5.5, 5.7, 5.6, 5.9, 6.0, 5.9, 6.1, 6.2], tone: .warning),
    HzInsight("success", title: "Agent success rate", value: "87%", delta: 5.2,
              series: [78, 80, 79, 82, 83, 85, 84, 86, 87], tone: .success),
]

private let columns: [HzDataGridColumn<DashboardRun>] = [
    HzDataGridColumn("name", header: "Run", minWidth: 180, sortable: true, value: { .text($0.name) }),
    HzDataGridColumn("status", header: "Status", width: 150, value: { .text($0.badge.label) }) { run in
        HzBadge(run.badge.label, tone: run.badge.tone, size: .sm)
    },
    HzDataGridColumn("seconds", header: "Duration", width: 120, align: .right, sortable: true, mono: true,
                     value: { .number(Double($0.seconds)) }, text: { $0.duration }),
    HzDataGridColumn("owner", header: "Owner", width: 190, value: { .text($0.owner) }) { run in
        OwnerCell(name: run.owner)
    },
    HzDataGridColumn("cost", header: "Cost", width: 80, align: .right, sortable: true, mono: true,
                     value: { .number($0.cost) }, text: { String(format: "$%.2f", $0.cost) }),
]

private struct OwnerCell: View {
    let name: String
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        HStack(spacing: HzDesktopTokens.Space.s8) {
            HzAvatar(name, size: 20)
            Text(name).hzFont(HzDesktopTextStyle(HzDesktopTokens.Typography.base)).lineLimit(1)
                .foregroundStyle(theme.colors.fg)
        }
    }
}

/// The playground's bare screen frame (canvas, 12 in, 900 tall) around the dashboard, with the command palette over
/// it and the AI toast in the bottom-left corner of the viewport.
struct AgentDashboardScreen: View {
    @State private var palette = false
    @State private var query = ""
    /// One AI toast on mount, kept until dismissed so a screenshot always catches it.
    @State private var toasts: HzToastStore = {
        let store = HzToastStore()
        store.ai("Apollo finished Rate table refactor", description: "12 files changed. Review the diff.",
                 duration: nil, id: "dashboard-ai")
        return store
    }()
    @Environment(\.hzDesktopTheme) private var theme
    @Environment(\.hzStaticRendering) private var isStatic

    private typealias S = HzDesktopTokens.Space

    var body: some View {
        HStack(spacing: 0) {
            HzSidebar(sections: sections, defaultSelection: "runs") { _ in
                Text("Horizon Loop")
                    .hzFont(HzDesktopTextStyle(HzDesktopTokens.Typography.base,
                                               weight: HzDesktopTokens.Typography.Weight.medium))
                    .foregroundStyle(theme.colors.fg)
                    .lineLimit(1)
            } footer: { _ in
                Color.clear.frame(height: S.s4).accessibilityHidden(true) // web: a 4 tall spacer, no avatar
            }
            VStack(spacing: 0) {
                header
                scroller {
                    VStack(spacing: S.s12) {
                        HzInsightCarousel(insights: insights)
                        DashboardRow(spacing: S.s12, trailingWidth: 320) {
                            HzCard(title: "Runs", description: "Last 24 hours", padding: .sm) {
                                HzDataGrid(columns: columns, rows: runs, defaultSort: HzSortState("seconds", .desc),
                                           density: .compact, accessibilityLabel: "Runs")
                            }
                            VStack(spacing: S.s16) {
                                HzCard(title: nil, description: nil, padding: .sm) {
                                    HzSessionList(sessions: sessions, defaultSelection: "s1")
                                }
                                .fixedSize(horizontal: false, vertical: true)
                                HzTokenUsage(input: 1_240_000, output: 182_000, cached: 640_000, cost: 18.42,
                                             period: "Today")
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                        }
                        HzCard(title: "Nightly triage", description: "Active workflow", padding: .sm) {
                            HzWorkflowGraph(nodes: nodes, edges: edges, direction: .horizontal)
                        }
                        .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(.horizontal, S.s24)
                    .padding(.bottom, S.s12)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .padding(S.s12) // web: the bare section's p-3
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(theme.colors.canvas)
        .hzCommandPalette(isPresented: $palette, query: $query)
        // web: Toaster bottom-left (fixed to the viewport), so it never covers the totals or the workflow.
        .overlay { HzToaster(store: toasts, position: .bottomLeft) }
        .onDisappear { toasts.dismiss("dashboard-ai") }
    }

    private var header: some View {
        HStack(spacing: S.s16) {
            HzBreadcrumbs([HzBreadcrumbItem("Workspace"), HzBreadcrumbItem("Runs")])
            Spacer(minLength: 0)
            // The search field is a button in disguise: click, Return or typing opens the palette.
            HzSearchField("Search runs", readOnly: { q in
                query = q
                palette = true
            }, shortcut: ["⌘", "K"])
            .frame(width: 288) // web: w-72
            HzButton("New agent", variant: .ai, leading: .sparkles)
        }
        .padding(.horizontal, S.s24)
        .frame(height: 56) // web: h-14
    }

    /// web: `overflow-auto` (still renders show it clipped at rest).
    @ViewBuilder private func scroller<Content: View>(@ViewBuilder _ content: () -> Content) -> some View {
        if isStatic {
            content().frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top).clipped()
        } else {
            ScrollView(.vertical) { content() }.scrollIndicators(.automatic)
        }
    }
}

/// The dashboard's middle row (web `flex gap-3` with a `w-80` column): the first child takes the free width, the
/// second `trailingWidth`; both as tall as the taller (flex items stretch).
private struct DashboardRow: Layout {
    let spacing: CGFloat
    let trailingWidth: CGFloat

    private func widths(_ total: CGFloat) -> (CGFloat, CGFloat) { (max(0, total - spacing - trailingWidth), trailingWidth) }

    private func height(_ subviews: Subviews, _ width: CGFloat) -> CGFloat {
        guard subviews.count == 2 else { return 0 }
        let (a, b) = widths(width)
        return max(subviews[0].sizeThatFits(ProposedViewSize(width: a, height: nil)).height,
                   subviews[1].sizeThatFits(ProposedViewSize(width: b, height: nil)).height)
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width ?? 1000
        return CGSize(width: width, height: height(subviews, width))
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        guard subviews.count == 2 else { return }
        let (a, b) = widths(bounds.width)
        subviews[0].place(at: bounds.origin, proposal: ProposedViewSize(width: a, height: bounds.height))
        subviews[1].place(at: CGPoint(x: bounds.maxX - b, y: bounds.minY),
                          proposal: ProposedViewSize(width: b, height: bounds.height))
    }
}
#endif
