#if os(macOS)
import HorizonCore
import HorizonDesktop
import SwiftUI

// ChatThread, ToolRun and PlanChecklist (sections ai-chat, ai-tools, ai-plan).

extension DesktopStories {
    @MainActor static var chatStories: [DesktopStory] {
        [
            DesktopStory("chat-thread", section: "ai-chat", width: 1160, height: 656) {
                CropFrame(\.surface, pad: 8) { ChatDemo() }
            },
            DesktopStory("tool-run", section: "ai-tools", width: 592, height: 220) {
                CropFrame(\.surface, pad: 8) {
                    VStack(spacing: T.Space.s6) {
                        ForEach(HzToolRunData.states) { HzToolRun($0) }
                    }
                }
            },
            DesktopStory("tool-run-expanded", section: "ai-tools", width: 592, height: 278) {
                CropFrame(\.surface, pad: 8) { HzToolRun(.expanded, defaultOpen: true) }
            },
            DesktopStory("plan-checklist", section: "ai-plan", width: 592, height: 226) {
                CropFrame(\.surface, pad: 8) { HzPlanChecklist(HzPlanItem.demoPlan, title: "Plan") }
            },
            DesktopStory("plan-checklist-states", section: "ai-plan", width: 592, height: 284) {
                CropFrame(\.surface, pad: 8) {
                    HzPlanChecklist(HzPlanItem.planStates, title: "Refactor plan", onToggle: { _ in })
                }
            },
            DesktopStory("plan-checklist-capsules", section: "ai-plan", width: 592, height: 117) {
                CropFrame(\.surface, pad: 8) {
                    HzPlanChecklist(HzPlanItem.planStates.filter(\.children.isEmpty), title: "Refactor plan",
                                    variant: .capsules)
                }
            },
        ]
    }
}

extension HzPlanItem {
    /// Web `DEMO_PLAN`.
    static let demoPlan: [HzPlanItem] = [
        HzPlanItem("p1", "Read InvoiceService and its call sites", status: .done),
        HzPlanItem("p2", "Replace the inline rate map with RateTable.lookup", status: .done,
                   detail: "billing/InvoiceService.kt"),
        HzPlanItem("p3", "Throw MissingRateException when a rate is absent", status: .active, detail: "Editing post()"),
        HzPlanItem("p4", "Add a test for the missing-rate path"),
        HzPlanItem("p5", "Run InvoiceServiceTest"),
    ]

    /// The plan story's `PLAN_STATES`: every status, with a nested step.
    static let planStates: [HzPlanItem] = [
        HzPlanItem("a", "Read InvoiceService.kt", status: .done),
        HzPlanItem("b", "Drop the defaultRate fallback", status: .skipped, detail: "Still used by the export job"),
        HzPlanItem("c", "Update the call sites", status: .active, children: [
            HzPlanItem("c1", "billing/InvoiceService.kt", status: .done),
            HzPlanItem("c2", "billing/LedgerExport.kt", status: .active),
        ]),
        HzPlanItem("d", "Run InvoiceServiceTest", status: .failed, detail: "1 failing"),
        HzPlanItem("e", "Summarise the change"),
    ]
}

/// The playground's `ChatDemo` first specimen: a 640 tall card (surface, elevation 1) holding the demo thread kept
/// at the top, then the composer 16 in from the sides and bottom.
private struct ChatDemo: View {
    @State private var text = ""

    var body: some View {
        VStack(spacing: 0) {
            HzChatThread(messages: HzChatMessageData.demo, autoScroll: false)
            HzPromptComposer(text: $text)
                .padding([.horizontal, .bottom], T.Space.s16)
        }
        .frame(height: 640)
        .clipShape(RoundedRectangle(cornerRadius: T.Radius.card))
        .hzSurface(.card)
    }
}

extension HzToolRunData {
    /// The playground's `TOOL_STATES`: one call per status.
    static let states: [HzToolRunData] = [
        HzToolRunData(id: "p", tool: "search", title: "Search for defaultRate", status: .pending),
        HzToolRunData(id: "r", tool: "web", title: "Fetch the rate table notes", status: .running),
        HzToolRunData(id: "s", tool: "read_file", title: "Read RateTable.kt", status: .success, durationMs: 90),
        HzToolRunData(id: "e", tool: "bash", title: "./build test --only InvoiceServiceTest", status: .error,
                      durationMs: 5100),
        HzToolRunData(id: "d", tool: "edit_file", title: "Edit LedgerExport.kt", status: .denied),
    ]

    /// The playground's `EXPANDED`: a finished edit with its arguments and diff.
    static let expanded = HzToolRunData(id: "x", tool: "edit_file", title: "Edit InvoiceService.kt",
                                        args: ["path": "billing/InvoiceService.kt", "replacements": "1"],
                                        result: HzToolRunData.demoEditDiff, resultKind: .diff, status: .success,
                                        durationMs: 340)
}
#endif
