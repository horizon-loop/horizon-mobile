#if os(macOS)
import HorizonCore
import HorizonDesktop
import SwiftUI

// Menus, Tooltip, Dialog, Tabs (sections overlays-menus, data-tooltip, overlays-dialog, nav-tabs).

extension DesktopStories {
    @MainActor static var overlayStories: [DesktopStory] {
        [
            DesktopStory("dropdown-menu", section: "overlays-menus", width: 580, height: 432) {
                ThemeBlockFrame { DropdownSpecimen() }
            },
            DesktopStory("context-menu", section: "overlays-menus", width: 580, height: 432) {
                ThemeBlockFrame { ContextSpecimen() }
            },
            DesktopStory("tooltip", section: "data-tooltip", width: 220, height: 80) {
                TooltipSpecimen()
            },
            DesktopStory("dialog", section: "overlays-dialog", width: 1176, height: 452) {
                ThemeBlockFrame { RenameDialogStage() }
            },
            DesktopStory("dialog-not-dismissible", section: "overlays-dialog", width: 1176, height: 412) {
                ThemeBlockFrame { DeleteDialogStage() }
            },
            DesktopStory("tabs", section: "nav-tabs", width: 1176, height: 252) {
                ThemeBlockFrame { TabsDemo() }
            },
        ]
    }
}

// MARK: Menus

/// The playground's `DropdownSpecimen`: the default trigger with the menu open and its Edit submenu open.
private struct DropdownSpecimen: View {
    @State private var open = true
    @State private var wrap = true
    @State private var minimap = false

    var body: some View {
        HzDropdownMenu(items: [
            .item("copy-path", "Copy path", icon: .copy, shortcut: "⌘⇧C"),
            .item("copy-link", "Copy link", icon: .link),
            .item("open-window", "Open in new window", icon: .externalLink, isDisabled: true),
            .submenu("edit", "Edit", icon: .edit, isInitiallyOpen: true, items: [
                .item("rename", "Rename", shortcut: "F2"),
                .item("duplicate", "Duplicate", shortcut: "⌘D"),
                .item("move", "Move to…"),
            ]),
            .separator("s1"),
            .checkbox("wrap", "Wrap lines", isOn: $wrap),
            .checkbox("minimap", "Minimap", isOn: $minimap),
            .separator("s2"),
            .item("delete", "Delete", icon: .trash, isDanger: true),
        ], isPresented: $open)
        .frame(minHeight: 400, alignment: .topLeading)
    }
}

/// The playground's `ContextSpecimen`: a dashed right-click target with its menu opened at (40, 30) in it.
private struct ContextSpecimen: View {
    @State private var open = true
    @State private var location = CGPoint(x: 40, y: 30)
    @State private var tier = "apollo-balanced"
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        Text("Right-click here")
            .hzFont(HzDesktopTextStyle(T.Typography.sm))
            .foregroundStyle(theme.colors.fgMuted)
            .frame(width: 288, height: 96)
            .overlay {
                RoundedRectangle(cornerRadius: T.Radius.card)
                    .inset(by: 0.5)
                    .stroke(theme.colors.lineStrong, style: StrokeStyle(lineWidth: 1, dash: [3, 3]))
            }
            .contentShape(Rectangle())
            .hzContextMenu([
                .item("cut", "Cut", icon: .cut, shortcut: "⌘X"),
                .item("copy", "Copy", icon: .copy, shortcut: "⌘C"),
                .item("paste", "Paste", icon: .clipboard, shortcut: "⌘V", isDisabled: true),
                .separator("s1"),
                .label("model", "Model"),
                .radio("tier", selection: $tier, options: [
                    HzMenuOption("apollo-fast", "Apollo Fast"),
                    HzMenuOption("apollo-balanced", "Apollo Balanced"),
                    HzMenuOption("apollo-deep", "Apollo Deep"),
                ]),
                .separator("s2"),
                .item("delete", "Delete", icon: .trash, isDanger: true),
            ], isPresented: $open, location: $location)
            .frame(maxWidth: .infinity, minHeight: 400, alignment: .topLeading)
    }
}

// MARK: Tooltip

/// The playground's `Tips` picked around its two buttons (pad 8): "Run tests ⌘R" above the play button, "Rerun
/// failed" right of the rerun button. The theme block starts 10 into the crop; the buttons sit 24 into it (its 16
/// padding and the row's 8). The overlays get a host larger than the crop, as the web page's viewport is: the
/// first bubble runs past the crop's leading edge rather than being shifted in.
private struct TooltipSpecimen: View {
    @Environment(\.hzDesktopTheme) private var theme
    private static let slack = CGSize(width: 100, height: 50)

    var body: some View {
        ZStack(alignment: .topLeading) {
            theme.colors.surface
            RoundedRectangle(cornerRadius: T.Radius.card).fill(theme.colors.canvas)
                .frame(width: 400, height: 128)
                .padding(.leading, Self.slack.width + 10)
                .padding(.top, Self.slack.height - 40)
            HStack(spacing: T.Space.s24) {
                HzIconButton(.play, label: "Run tests", tooltip: false)
                    .hzTooltip("Run tests", shortcut: ["⌘", "R"], side: .top, isPresented: .constant(true))
                HzIconButton(.rerun, label: "Rerun failed", tooltip: false)
                    .hzTooltip("Rerun failed", side: .trailing, isPresented: .constant(true))
            }
            .padding(.leading, Self.slack.width + 34)
            .padding(.top, Self.slack.height + 42)
        }
        .frame(width: 220 + 2 * Self.slack.width, height: 80 + 2 * Self.slack.height, alignment: .topLeading)
        .hzOverlayHost()
        .frame(width: 220, height: 80)
    }
}

// MARK: Dialog

/// The playground's `Stage`: a rounded canvas box that contains the dialog and its scrim, with workspace text.
private struct DialogStage<Dialog: View>: View {
    let height: CGFloat
    @Binding var isPresented: Bool
    let dialog: (AnyView) -> Dialog
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        dialog(AnyView(workspace))
            .hzOverlayHost()
            .clipShape(RoundedRectangle(cornerRadius: T.Radius.card))
    }

    private var workspace: some View {
        VStack(alignment: .leading, spacing: T.Space.s12) {
            Text("Workspace content behind the overlay")
                .hzFont(HzDesktopTextStyle(T.Typography.sm))
                .foregroundStyle(theme.colors.fgMuted)
            if !isPresented {
                HzButton("Open dialog") { isPresented = true }
            }
        }
        .padding(T.Space.s16)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .frame(height: height)
        .background(theme.colors.canvas)
    }
}

/// The playground's `DialogStage`: the default dialog (Rename file).
private struct RenameDialogStage: View {
    @State private var open = true
    @State private var name = "invoice-service.ts"

    var body: some View {
        DialogStage(height: 420, isPresented: $open) { workspace in
            workspace.hzDialog(isPresented: $open, title: "Rename file",
                               description: "Update references in 4 files.") {
                HzFormField("New name") { HzTextField(text: $name) }
            } footer: {
                HzButton("Cancel", variant: .ghost) { open = false }
                HzButton("Rename", variant: .primary) { open = false }
            }
        }
    }
}

/// The playground's `DialogVariants`: small and not dismissible.
private struct DeleteDialogStage: View {
    @State private var open = true

    var body: some View {
        DialogStage(height: 380, isPresented: $open) { workspace in
            workspace.hzDialog(isPresented: $open, title: "Delete 12 files?",
                               description: "This removes them from the working tree.", size: .sm,
                               isDismissible: false) {
                MutedText("Not dismissible: no close button, Escape and outside clicks are ignored.")
            } footer: {
                HzButton("Cancel", variant: .ghost) { open = false }
                HzButton("Delete", variant: .danger) { open = false }
            }
        }
    }
}

private struct MutedText: View {
    let text: String
    @Environment(\.hzDesktopTheme) private var theme

    init(_ text: String) { self.text = text }

    var body: some View {
        HzWrappedText(text, style: HzDesktopTextStyle(T.Typography.md)).foregroundStyle(theme.colors.fgMuted)
    }
}

// MARK: Tabs

/// The playground's `TabsDemo`: pill and underline tabs with panels, the small sizes, editor-like closable tabs and
/// icon tabs, in two columns 32 apart, rows 24 apart.
private struct TabsDemo: View {
    var body: some View {
        VStack(alignment: .leading, spacing: T.Space.s24) {
            columns {
                TabsSample(items: HzTabItem.demo, initial: "changes", label: "Pill tabs", panels: true)
            } right: {
                TabsSample(items: HzTabItem.demo, initial: "changes", variant: .underline, label: "Underline tabs",
                           panels: true)
            }
            columns {
                TabsSample(items: HzTabItem.demo, initial: "overview", size: .sm, label: "Small pill tabs")
            } right: {
                TabsSample(items: HzTabItem.demo, initial: "checks", variant: .underline, size: .sm,
                           label: "Small underline tabs")
            }
            columns {
                TabsSample(items: [
                    HzTabItem("invoice", "InvoiceService.kt", icon: .fileCode, isClosable: true),
                    HzTabItem("rates", "RateTable.kt", icon: .fileCode, isClosable: true),
                    HzTabItem("build", "build.config", icon: .file, isDisabled: true),
                ], initial: "invoice", variant: .underline, label: "Editor tabs")
            } right: {
                TabsSample(items: [
                    HzTabItem("agents", "Agents", icon: .bot),
                    HzTabItem("runs", "Runs", icon: .play, count: 4),
                    HzTabItem("evals", "Evals", icon: .test),
                ], initial: "runs", label: "Icon tabs")
            }
        }
    }

    private func columns<L: View, R: View>(@ViewBuilder _ left: () -> L, @ViewBuilder right: () -> R) -> some View {
        HStack(alignment: .top, spacing: T.Space.s32) {
            left().frame(maxWidth: .infinity, alignment: .topLeading)
            right().frame(maxWidth: .infinity, alignment: .topLeading)
        }
    }
}

private struct TabsSample: View {
    let items: [HzTabItem]
    var variant: HzTabsVariant = .pill
    var size: HzTabsSize = .md
    let label: String
    let panels: Bool
    @State private var selection: String
    @State private var closed: Set<String> = []

    init(items: [HzTabItem], initial: String, variant: HzTabsVariant = .pill, size: HzTabsSize = .md,
         label: String, panels: Bool = false) {
        self.items = items
        self.variant = variant
        self.size = size
        self.label = label
        self.panels = panels
        _selection = State(initialValue: initial)
    }

    var body: some View {
        let shown = items.filter { !closed.contains($0.value) }
        if panels {
            HzTabs(items: shown, selection: $selection, variant: variant, size: size, label: label) {
                HzTabPanel("overview", text: "Overview of the current run.")
                HzTabPanel("changes", text: "12 files changed across 3 modules.")
                HzTabPanel("checks", text: "All checks passed.")
                HzTabPanel("files", text: "48 files in the working tree.")
            }
        } else {
            HzTabs(items: shown, selection: $selection, variant: variant, size: size, label: label,
                   onClose: { value in
                       closed.insert(value)
                       if selection == value, let next = shown.first(where: { $0.value != value }) {
                           selection = next.value
                       }
                   })
        }
    }
}
#endif
