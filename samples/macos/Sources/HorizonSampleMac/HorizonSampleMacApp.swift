import HorizonDesktop
import SwiftUI

/// One window: Horizon's title bar over full-size content (the native traffic lights move into it), and a few
/// components. `swift run` from samples/macos starts it.
@main
struct HorizonSampleMacApp: App {
    init() {
        HzDesktopFonts.register()
        HzDesktopFonts.useWebFontSmoothing()
    }

    var body: some Scene {
        WindowGroup("Horizon Sample") {
            SampleView()
                .hzDesktopAutomaticTheme()
                .frame(minWidth: 640, minHeight: 480)
        }
        .windowStyle(.hiddenTitleBar)
        .defaultSize(width: 720, height: 520)
    }
}

struct SampleView: View {
    @Environment(\.hzDesktopTheme) private var theme
    @State private var name = "Refactor billing"
    @State private var mode = "agent"
    @State private var autoApprove = HzCheckedState.unchecked
    @State private var notify = true

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HzTitleBar(project: "horizon-sample", branch: "main", lights: .native) { EmptyView() }
            VStack(alignment: .leading, spacing: 16) {
                Text("New session")
                    .hzFont(HzDesktopTextStyle(HzDesktopTokens.Typography.xl,
                                               weight: HzDesktopTokens.Typography.Weight.semibold))
                    .foregroundStyle(theme.colors.fg)
                HzCard(title: "Session", description: "Runs on your machine.") {
                    VStack(alignment: .leading, spacing: 12) {
                        HzFormField("Name") { HzTextField(text: $name) }
                        HzSegmentedControl([HzSegmentedOption("ask", label: "Ask"),
                                            HzSegmentedOption("agent", label: "Agent"),
                                            HzSegmentedOption("plan", label: "Plan")],
                                           selection: $mode, label: "Mode")
                        HzCheckbox("Auto-approve read-only tools", checked: $autoApprove)
                        HzSwitch("Notify when done", isOn: $notify)
                    }
                }
                .frame(width: 480)
                HStack(spacing: 8) {
                    HzButton("Start", variant: .primary)
                    HzButton("Cancel")
                    HzBadge("Beta", tone: .ai)
                }
            }
            .padding(24)
            Spacer(minLength: 0)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .background(theme.colors.canvas)
        .hzWindowChrome()
    }
}
