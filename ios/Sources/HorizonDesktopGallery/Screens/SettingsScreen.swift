#if os(macOS)
import HorizonCore
import HorizonDesktop
import SwiftUI

// The IDE under the Settings dialog, Apollo > Models open (playground SettingsScreen, section screens-settings).

extension DesktopStories {
    @MainActor static var settingsScreenStories: [DesktopStory] {
        [
            DesktopStory("screen-settings", section: "screens-settings", width: 1440, height: 900) {
                SettingsScreen()
            },
        ]
    }
}

/// The playground's `SettingsScreen` as its bare screen page shows it (12 in on the canvas): the IDE window
/// (default title bar, Files, the editor with its tabs and path bar, the status bar) with the Settings dialog (xl,
/// the settings layout 660 tall) open over the page. The title bar's Settings key opens it again once closed.
///
/// The screen keeps the settings: the dialog edits a draft; Apply keeps it (the Modified badge goes, Apply
/// disables), OK applies and closes, Cancel drops the draft and closes. It opens with unapplied changes, as the
/// playground's `modified` does.
struct SettingsScreen: View {
    @State private var isOpen = true
    @State private var draft = ModelsSettings()
    @State private var applied = ModelsSettings()
    @State private var isModified = true

    var body: some View {
        HzAppFrame(style: .embedded) {
            HzTitleBar(project: "kotlin-service", branch: "feature/rate-table", onSettings: { isOpen = true }) {
                HzRunControl()
            }
        } left: {
            SettingsFilesPanel()
        } right: {
            EmptyView()
        } bottom: { _ in
            EmptyView()
        } editor: {
            VStack(spacing: 0) {
                HzEditorTabs(tabs: HzEditorTab.demo)
                HzPathBar(HzPathBarSegment.demo)
                HzCodeEditor.demo
            }
        } statusBar: {
            HzStatusBar()
        }
        .padding(T.Space.s12) // web: the bare screen page's p-3
        .hzDialog(isPresented: $isOpen, title: "Settings", size: .xl) {
            SettingsDialogBody(
                settings: Binding(get: { draft }, set: { draft = $0; isModified = true }),
                isModified: $isModified,
                onCancel: {
                    draft = applied
                    isModified = false
                    isOpen = false
                },
                onApply: apply,
                onOK: {
                    apply()
                    isOpen = false
                })
        }
    }

    private func apply() {
        applied = draft
        isModified = false
    }
}

/// The default dock panel: Files with Reveal and Collapse, the demo project tree.
private struct SettingsFilesPanel: View {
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

/// The settings the Models page edits.
private struct ModelsSettings: Equatable {
    var model = "apollo-balanced"
    var approval = "ask"
    var temperature = 0.7
    var maxOutput = 16.0
    var stream = true
    var showSources = false
    var includeOpenFiles = true
    var suggestInline = true
    var runInBackground = false

    /// The Generation panel's Reset: its sliders and switches back to their defaults.
    mutating func resetGeneration() {
        let defaults = ModelsSettings()
        temperature = defaults.temperature
        maxOutput = defaults.maxOutput
        stream = defaults.stream
        showSources = defaults.showSources
    }
}

/// The playground's `SettingsDialog` body: the settings layout (660 tall) on Apollo › Models.
private struct SettingsDialogBody: View {
    @Binding var settings: ModelsSettings
    @Binding var isModified: Bool
    let onCancel: () -> Void
    let onApply: () -> Void
    let onOK: () -> Void
    @Environment(\.hzStaticRendering) private var isStatic

    var body: some View {
        HzSettingsLayout(tree: HzSettingsNode.demo, defaultSelected: HzSettingsNode.demoSelected,
                         isModified: isModified,
                         // A still shows what the live dialog shows at open: initial focus in the search field.
                         searchState: isStatic ? .focused : nil,
                         onCancel: onCancel, onApply: onApply, onOK: onOK) { page in
            if page == HzSettingsNode.demoSelected {
                ModelsPage(settings: $settings)
            } else {
                NoOptionsPage()
            }
        }
        .frame(height: 660)
    }
}

/// The playground's `ModelsPage`: default model, approval mode, the Generation parameters and three switches, 24
/// apart in a column at most 576 wide (web `max-w-xl`).
private struct ModelsPage: View {
    @Binding var settings: ModelsSettings

    private static let approval = [
        HzSegmentedOption("ask", label: "Ask every time"),
        HzSegmentedOption("edits", label: "Allow edits"),
        HzSegmentedOption("all", label: "Allow all"),
    ]

    private var fields: [HzParameterField] {
        [
            HzParameterField("temperature", label: "Temperature", range: 0...2, step: 0.1,
                             value: settings.temperature, hint: "Lower is more precise"),
            HzParameterField("maxOutput", label: "Maximum output", range: 1...64, step: 1, value: settings.maxOutput,
                             format: { "\(Int($0))K tokens" }, hint: "Longest single answer"),
        ]
    }

    private var options: [HzParameterOption] {
        [
            HzParameterOption("stream", label: "Stream responses", isOn: settings.stream),
            HzParameterOption("sources", label: "Show sources", isOn: settings.showSources),
        ]
    }

    var body: some View {
        VStack(alignment: .leading, spacing: T.Space.s24) {
            HzFormField("Default model", hint: "Used for new conversations") {
                HzModelPicker(models: HzModelOption.defaults, selection: $settings.model)
            }
            HzFormField("Approval mode", hint: "When Apollo may run commands and change files") {
                HzSegmentedControl(Self.approval, selection: $settings.approval, label: "Approval mode",
                                   fillsWidth: true)
            }
            HzParameterPanel(title: "Generation", fields: fields, options: options,
                             onChange: { id, value in
                                 switch (id, value) {
                                 case ("temperature", .number(let v)): settings.temperature = v
                                 case ("maxOutput", .number(let v)): settings.maxOutput = v
                                 case ("stream", .flag(let on)): settings.stream = on
                                 case ("sources", .flag(let on)): settings.showSources = on
                                 default: break
                                 }
                             },
                             onReset: { settings.resetGeneration() })
            VStack(alignment: .leading, spacing: T.Space.s12) {
                HzSwitch("Include open files as context", isOn: $settings.includeOpenFiles, size: .sm)
                HzSwitch("Suggest edits inline while typing", isOn: $settings.suggestInline, size: .sm)
                HzSwitch("Run in the background when the window closes", isOn: $settings.runInBackground,
                         size: .sm)
            }
        }
        .frame(maxWidth: 576, alignment: .leading)
    }
}

/// The other pages (web: the layout's note when a page has no content).
private struct NoOptionsPage: View {
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        Text("No options on this page yet.")
            .hzFont(HzDesktopTextStyle(T.Typography.md))
            .foregroundStyle(theme.colors.fgMuted)
    }
}
#endif
