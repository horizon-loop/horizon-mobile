import HorizonCore
import HorizonDesktop
import SwiftUI

// The IDE shell: AppFrame, TitleBar, DockBar + DockPanel, EditorTabs, StatusBar, SplitPane (sections shell-*,
// foundations-layout).

extension DesktopStories {
    @MainActor static var shellStories: [DesktopStory] {
        [
            DesktopStory("app-frame", section: "shell-app-frame", width: 1176, height: 672) {
                ThemeBlockFrame { AppFrameDemo().frame(height: 640) }
            },
            DesktopStory("title-bar-mac", section: "shell-titlebar", width: 1160, height: 60) {
                CropFrame(\.canvas, pad: 8) {
                    HzTitleBar(project: "kotlin-service", branch: "feature/rate-table") { HzRunControl() }
                }
            },
            DesktopStory("title-bar-mac-ai", section: "shell-titlebar", width: 1160, height: 60) {
                CropFrame(\.canvas, pad: 8) {
                    HzTitleBar(project: "kotlin-service", branch: "feature/rate-table", aiActive: true,
                               onStop: {}) { HzRunControl(status: .running) }
                }
            },
            DesktopStory("title-bar-windows", section: "shell-titlebar", width: 1160, height: 60) {
                CropFrame(\.canvas, pad: 8) {
                    HzTitleBar(project: "kotlin-service", branch: "feature/rate-table", platform: .windows) {
                        HzRunControl(status: .building)
                    }
                }
            },
            DesktopStory("dock-panel", section: "shell-toolwindow", width: 1176, height: 416) {
                ThemeBlockFrame { ToolWindowDemo() }
            },
            DesktopStory("editor-tabs", section: "shell-editor", width: 1144, height: 40) {
                CropFrame(\.canvas, pad: 0) { EditorTabsDemo() }
            },
            DesktopStory("status-bar", section: "shell-statusbar", width: 1176, height: 188) {
                ThemeBlockFrame { StatusBarDemo() }
            },
            DesktopStory("split-pane", section: "foundations-layout", width: 392, height: 198) {
                SpecimenFrame("SplitPane") { SplitPaneDemo() }
            },
        ]
    }
}

// MARK: App frame

/// The playground's `AppFrameDemo`: the default title and status bars, Files on the left, an Apollo chat on the
/// right, the Console under the editor (tabs, path bar, code).
struct AppFrameDemo: View {
    var body: some View {
        HzAppFrame(style: .embedded) {
            HzTitleBar(project: "kotlin-service", branch: "feature/rate-table") { HzRunControl() }
        } left: {
            FilesPanel()
        } right: {
            HzDockPanel("Apollo") { ApolloChat() }
        } bottom: { _ in
            HzDockPanel("Console") { HzTerminal.demo }
        } editor: {
            VStack(spacing: 0) {
                HzEditorTabs(tabs: HzEditorTab.demo)
                HzPathBar(HzPathBarSegment.demo)
                HzCodeEditor.demo
            }
        } statusBar: {
            HzStatusBar()
        }
    }
}

/// The default dock panel: Files with Reveal and Collapse, the demo project tree.
private struct FilesPanel: View {
    var body: some View {
        HzDockPanel("Files") {
            HzIconButton(.locate, label: "Reveal", size: .sm)
            HzIconButton(.collapse, label: "Collapse", size: .sm)
        } content: {
            HzTree(nodes: HzTreeNode.demo, defaultExpanded: HzTreeNode.demoExpanded,
                   defaultSelected: HzTreeNode.demoSelected)
        }
    }
}

/// Two chat turns (web `ChatMessage`, wave 2's chat stands in here as plain views): the user's bubble, then Apollo's
/// answer beside its avatar, in a 14-padded column 16 apart.
private struct ApolloChat: View {
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        let body = HzDesktopTextStyle(T.Typography.md)
        let prompt = "Refactor post() to use RateTable.lookup and fail fast on a missing rate."
        GeometryReader { proxy in
            // web: max-w-[85%] in an items-end column: the bubble is as wide as its text on one line, or the
            // maximum when the text has to wrap (CSS fit-content).
            let bubble = min(body.width(of: prompt) + 28, (proxy.size.width - 28) * 0.85)
            VStack(alignment: .leading, spacing: T.Space.s16) {
                HzWrappedText(prompt, style: body)
                    .foregroundStyle(theme.colors.fg)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal, 14) // web: px-3.5
                    .padding(.vertical, T.Space.s10)
                    .frame(width: bubble)
                    .background(UnevenRoundedRectangle(topLeadingRadius: T.Radius.card,
                                                       bottomLeadingRadius: T.Radius.card,
                                                       bottomTrailingRadius: T.Radius.chip,
                                                       topTrailingRadius: T.Radius.card)
                        .fill(theme.colors.hover2))
                    .frame(maxWidth: .infinity, alignment: .trailing)
                HStack(alignment: .top, spacing: T.Space.s12) {
                    HzAvatar("Apollo", size: 24, bot: true).padding(.top, T.Space.s2)
                    VStack(alignment: .leading, spacing: T.Space.s8) {
                        Text("Apollo")
                            .hzFont(HzDesktopTextStyle(T.Typography.base, weight: T.Typography.Weight.medium))
                            .frame(height: 24)
                        HzWrappedText("Moved the lookup into RateTable; waiting on the test run before I touch the "
                                      + "ledger.", style: body)
                    }
                    .foregroundStyle(theme.colors.fg)
                }
            }
            .padding(14) // web: p-3.5
        }
    }
}

// MARK: Title bar, dock

/// The playground's `ToolWindowDemo`: the left dock bar (Files open), the Files panel, the Issues panel with tabs,
/// the right dock bar (Apollo open), 6 apart in a 384 tall row.
private struct ToolWindowDemo: View {
    @State private var active: String? = "files"
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        HStack(spacing: T.Space.s6) {
            HzDockBar(top: HzDockBarItem.demoLeft.top, bottom: HzDockBarItem.demoLeft.bottom, active: $active)
            if active != nil {
                HzDockPanel("Files") {
                    HzIconButton(.locate, label: "Reveal", size: .sm)
                    HzIconButton(.collapse, label: "Collapse", size: .sm)
                } content: {
                    HzTree(nodes: HzTreeNode.demo, defaultExpanded: HzTreeNode.demoExpanded,
                           defaultSelected: HzTreeNode.demoSelected)
                } onHide: {
                    active = nil
                }
                .frame(width: 256)
            } else {
                Text("Tool window closed")
                    .hzFont(HzDesktopTextStyle(T.Typography.sm))
                    .foregroundStyle(theme.colors.fgSubtle)
                    .frame(width: 256)
                    .frame(maxHeight: .infinity)
            }
            HzDockPanel("Issues", tabs: [HzDockPanelTab("file", label: "This file", count: 3),
                                         HzDockPanelTab("project", label: "All files")],
                        defaultActiveTab: "file") {
                HzWrappedText("3 warnings in InvoiceService.kt", style: HzDesktopTextStyle(T.Typography.sm))
                    .foregroundStyle(theme.colors.fgMuted)
                    .padding(T.Space.s16)
            }
            .frame(width: 288)
            HzDockBar(side: .right, top: [HzDockBarItem("apollo", label: "Apollo", icon: .sparkles),
                                          HzDockBarItem("db", label: "Database", icon: .database)],
                      defaultActive: "apollo")
        }
        .frame(height: 384) // web: h-96
    }
}

// MARK: Editor tabs

/// The playground's editor panel (a raised tray-radius surface) cropped to its tab strip: the demo tabs, closable,
/// with a "Tab actions" button.
private struct EditorTabsDemo: View {
    @State private var tabs = HzEditorTab.demo.map {
        HzEditorTab($0.id, label: $0.label, isDirty: $0.isDirty, isPinned: $0.isPinned, isPreview: $0.isPreview)
    }
    @State private var active = "invoice"
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        VStack(spacing: 0) {
            HzEditorTabs(tabs: tabs, active: $active, onClose: close) {
                HzIconButton(.moreHorizontal, label: "Tab actions", size: .sm)
            }
            Spacer(minLength: 0)
        }
        .frame(height: 480, alignment: .top)
        .hzBoxShadow(theme.shadows.elevation2, fill: .color(theme.colors.surface),
                     in: RoundedRectangle(cornerRadius: T.Radius.tray))
    }

    private func close(_ id: String) {
        if id == active, let next = HzEditorTabsLogic.neighbour(closing: id, in: tabs) { active = next }
        tabs.removeAll { $0.id == id }
    }
}

// MARK: Status bar

/// The playground's `StatusBarDemo`: the default bar, then with an indeterminate and a determinate task, then a bar
/// of custom items in every tone.
private struct StatusBarDemo: View {
    var body: some View {
        VStack(spacing: T.Space.s12) {
            card { HzStatusBar() }
            card { HzStatusBar(progress: HzStatusProgress("Running tests")) }
            card { HzStatusBar(progress: HzStatusProgress("Indexing 62%", value: 62)) }
            card {
                HzStatusBar {
                    HzStatusBarItem("2 warnings", icon: .warning, tone: .warning, tooltip: "Open problems")
                } trailing: {
                    ForEach([HzTone.accent, .success, .danger, .info, .ai], id: \.self) { tone in
                        HzStatusBarItem(tone.rawValue, tone: tone, action: {})
                    }
                }
            }
        }
    }

    private func card(@ViewBuilder _ content: () -> some View) -> some View {
        content().clipShape(RoundedRectangle(cornerRadius: T.Radius.card))
    }
}

// MARK: Split pane

/// The foundations SplitPane specimen: Explorer and Editor in a 128 tall panel well (inset hairline ring), the first
/// pane 130 wide (80–240).
private struct SplitPaneDemo: View {
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        HzSplitPane(defaultSize: 130, min: 80, max: 240, label: "Resize Explorer") {
            Text("Explorer").hzFont(HzDesktopTextStyle(T.Typography.sm))
        } second: {
            Text("Editor").hzFont(HzDesktopTextStyle(T.Typography.sm)).foregroundStyle(theme.colors.fg)
        }
        .frame(height: 128) // web: h-32
        .background(theme.colors.panel)
        .overlay { RoundedRectangle(cornerRadius: T.Radius.field).inset(by: 0.5).stroke(theme.colors.line) }
        .clipShape(RoundedRectangle(cornerRadius: T.Radius.field))
    }
}
