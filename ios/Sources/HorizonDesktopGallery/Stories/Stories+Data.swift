#if os(macOS)
import HorizonCore
import HorizonDesktop
import SwiftUI

// Surface levels, Card, Sidebar, Tree, StatusPill (sections foundations-elevation, data-cards, nav-sidebar, data-tree,
// data-badges).

private let cardBody = "All 42 checks passed. Ready to deploy."

private let vcsNodes: [HzTreeNode] = [
    HzTreeNode("app", label: "app", kind: .module, children: [
        HzTreeNode("app/src", label: "src", kind: .folder, children: [
            HzTreeNode("app/src/Main.kt", label: "Main.kt", kind: .kotlin, status: .modified, meta: "M"),
            HzTreeNode("app/src/Router.kt", label: "Router.kt", kind: .kotlin, status: .added, meta: "A"),
            HzTreeNode("app/src/Old.kt", label: "Old.kt", kind: .kotlin, status: .deleted, meta: "D"),
            HzTreeNode("app/src/Merge.kt", label: "Merge.kt", kind: .kotlin, status: .conflict, meta: "C"),
            HzTreeNode("app/src/locked.kt", label: "locked.kt", kind: .kotlin, disabled: true),
        ]),
        HzTreeNode("app/dist", label: "dist", kind: .folder, status: .ignored),
        HzTreeNode("app/README.md", label: "README.md", kind: .md),
    ]),
]

extension DesktopStories {
    @MainActor static var dataStories: [DesktopStory] {
        [
            DesktopStory("surface-levels", section: "foundations-elevation", width: 1216, height: 278) {
                SpecimenFrame("Levels 0 to 4 on canvas") { SurfaceLevels() }
            },
            DesktopStory("card-elevations", section: "data-cards", width: 1160, height: 348) {
                CropFrame(\.canvas, pad: 8) { CardGrid() }
            },
            DesktopStory("sidebar", section: "nav-sidebar", width: 1176, height: 592) {
                ThemeBlockFrame { SidebarDemo() }
            },
            DesktopStory("tree", section: "data-tree", width: 382, height: 392) {
                CropFrame(\.canvas, pad: 8) {
                    HzTree(nodes: HzTreeNode.demo, defaultExpanded: HzTreeNode.demoExpanded,
                           defaultSelected: HzTreeNode.demoSelected)
                }
            },
            DesktopStory("tree-vcs", section: "data-tree", width: 382, height: 262) {
                CropFrame(\.canvas, pad: 8) {
                    HzTree(nodes: vcsNodes, defaultExpanded: ["app", "app/src"], defaultSelected: "app/src/Main.kt",
                           highlighted: "app/src/Router.kt")
                }
            },
            DesktopStory("status-pill", section: "data-badges", width: 1002, height: 50) {
                CropFrame(\.canvas, pad: 8) {
                    HStack(spacing: T.Space.s12) {
                        HzStatusPill(.ok, label: "Synced")
                        HzStatusPill(.syncing, label: "Offline", detail: "4 queued")
                        HzStatusPill(.warning, label: "Slow network")
                        HzStatusPill(.error, label: "Sync error")
                        HzStatusPill(.ai, label: "Apollo", detail: "acting")
                        HzStatusPill(.idle, label: "Idle")
                    }
                }
            },
        ]
    }
}

/// The playground's elevation specimen: five 112 tall surfaces on a canvas panel, 56 apart.
private struct SurfaceLevels: View {
    @Environment(\.hzDesktopTheme) private var theme
    private let labels = ["0 flat", "1 card", "2 raised", "3 popover", "4 dialog"]

    var body: some View {
        HStack(spacing: 56) { // web: gap 56 (inline style)
            ForEach(HzElevation.allCases, id: \.self) { level in
                Text(labels[level.rawValue])
                    .hzFont(HzDesktopTextStyle(T.Typography.sm))
                    .foregroundStyle(theme.colors.fgMuted)
                    .padding(T.Space.s12)
                    .frame(maxWidth: .infinity, alignment: .bottomLeading)
                    .frame(height: 112) // web: h-28
                    .background {
                        // web: the specimen's level 0 is bg-hz-surface alone (Card adds the hairline ring)
                        if level == .flat {
                            RoundedRectangle(cornerRadius: T.Radius.card).fill(theme.colors.surface)
                        } else {
                            Color.clear.hzSurface(level)
                        }
                    }
            }
        }
        .padding(T.Space.s48)
        .background(theme.colors.canvas, in: RoundedRectangle(cornerRadius: T.Radius.card))
    }
}
private struct CardGrid: View {
    @Environment(\.hzDesktopTheme) private var theme

    private func body(_ text: String = cardBody) -> some View {
        Text(text).hzFont(HzDesktopTextStyle(T.Typography.md)).foregroundStyle(theme.colors.fgMuted)
    }

    var body: some View {
        VStack(spacing: T.Space.s16) {
            HStack(spacing: T.Space.s16) {
                ForEach(0..<3) { e in
                    HzCard(title: "Elevation \(e)", description: "Hairline at 0, shadow above",
                           elevation: HzElevation(rawValue: e)!) { body() }
                }
            }
            HStack(spacing: T.Space.s16) {
                ForEach(3..<5) { e in
                    HzCard(title: "Elevation \(e)", description: "Hairline at 0, shadow above",
                           elevation: HzElevation(rawValue: e)!) { body() }
                }
                HzCard(title: "Interactive", description: "Hover lifts one level", interactive: true) { body() }
            }
            HStack(spacing: T.Space.s16) {
                HzCard(title: "With actions", description: "The title is the button", interactive: true) {
                    body()
                } actions: {
                    HzButton("Details", variant: .ghost, size: .sm)
                }
                HzCard(title: "Disabled", description: "Dimmed, not focusable", interactive: true) { body() }
                    .disabled(true)
                Color.clear.frame(maxWidth: .infinity)
            }
        }
        .fixedSize(horizontal: false, vertical: true)
    }
}

private struct SidebarHeader: View {
    let rail: Bool
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        HStack(spacing: T.Space.s8) {
            Text("H")
                .hzFont(HzDesktopTextStyle(T.Typography.xs, weight: T.Typography.Weight.semibold))
                .foregroundStyle(theme.colors.onInk)
                .frame(width: 24, height: 24)
                .hzBoxShadow([], fill: theme.inkFill, in: RoundedRectangle(cornerRadius: T.Radius.chip))
            if !rail {
                Text("Horizon Loop")
                    .hzFont(HzDesktopTextStyle(T.Typography.base, weight: T.Typography.Weight.medium))
                    .foregroundStyle(theme.colors.fg)
            }
        }
    }
}

private struct SidebarFooter: View {
    let rail: Bool
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        HStack(spacing: T.Space.s8) {
            HzAvatar("Ada Lovelace", size: 24, status: .online)
            if !rail {
                Text("Ada Lovelace").hzFont(HzDesktopTextStyle(T.Typography.base)).foregroundStyle(theme.colors.fg)
            }
        }
    }
}

private struct SidebarDemo: View {
    @Environment(\.hzDesktopTheme) private var theme

    private func frame(_ sidebar: some View) -> some View {
        sidebar.frame(height: 560)
            .background(theme.colors.canvas)
            .clipShape(RoundedRectangle(cornerRadius: T.Radius.card))
    }

    var body: some View {
        HStack(alignment: .top, spacing: T.Space.s24) {
            frame(HzSidebar(defaultSelection: "runs",
                            header: { SidebarHeader(rail: $0) }, footer: { SidebarFooter(rail: $0) }))
            frame(HzSidebar(sections: [HzSidebarSection("p", title: "Projects", items: [
                HzSidebarItem("projects", label: "Projects", icon: .folder, children: [
                    HzSidebarItem("kotlin-service", label: "kotlin-service"),
                    HzSidebarItem("web-console", label: "web-console"),
                ], defaultOpen: true),
                HzSidebarItem("settings", label: "Settings", icon: .settings, badge: .text("2")),
            ])], defaultSelection: "kotlin-service",
            header: { SidebarHeader(rail: $0) }, footer: { SidebarFooter(rail: $0) }))
            frame(HzSidebar(defaultSelection: "runs", defaultCollapsed: true,
                            header: { SidebarHeader(rail: $0) }, footer: { SidebarFooter(rail: $0) }))
        }
    }
}
#endif
