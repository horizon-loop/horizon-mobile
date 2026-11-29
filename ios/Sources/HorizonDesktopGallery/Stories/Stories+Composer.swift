#if os(macOS)
import HorizonCore
import HorizonDesktop
import SwiftUI

// PromptComposer, ModelPicker and PermissionPrompt (sections ai-composer, ai-approval).

extension DesktopStories {
    @MainActor static var composerStories: [DesktopStory] {
        [
            DesktopStory("prompt-composer", section: "ai-composer", width: 592, height: 118) {
                CropFrame(\.surface) { ComposerSample() }
            },
            DesktopStory("prompt-composer-slash", section: "ai-composer", width: 592, height: 392) {
                CropFrame(\.surface) {
                    // web: `paddingTop: 240` leaves room for the popup above the composer.
                    ComposerSample(text: "/te", attachments: ComposerSample.attached, state: .focused)
                        .padding(.top, 240)
                }
            },
            DesktopStory("model-picker", section: "ai-composer", width: 592, height: 290) {
                CropFrame(\.surface) {
                    // web: `flex items-start gap-4` with `minHeight: 260`.
                    HStack(alignment: .top, spacing: T.Space.s16) {
                        ModelPickerSample(open: true)
                        ModelPickerSample(compact: true)
                    }
                    .frame(maxWidth: .infinity, minHeight: 260, alignment: .topLeading)
                }
            },
            DesktopStory("permission-prompt", section: "ai-approval", width: 592, height: 240) {
                CropFrame(\.surface) {
                    HzPermissionPrompt()
                }
            },
            DesktopStory("permission-prompt-high-risk", section: "ai-approval", width: 592, height: 240) {
                CropFrame(\.surface) {
                    HzPermissionPrompt(title: "Apollo wants to reset the working tree",
                                       description: "Uncommitted changes in billing/ will be discarded.",
                                       action: HzPermissionAction(tool: "bash", summary: "Discard local edits",
                                                                  command: "git reset --hard HEAD",
                                                                  files: ["billing/InvoiceService.kt",
                                                                          "billing/RateTable.kt"],
                                                                  risk: .high))
                }
            },
        ]
    }
}

/// A composer with its own text, attachments and model (the playground's uncontrolled `PromptComposer`).
private struct ComposerSample: View {
    /// The playground's `ATTACHED`.
    static let attached = [
        HzAttachment(id: "1", name: "InvoiceService.kt", kind: .kotlin, tokens: 1850),
        HzAttachment(id: "2", name: "RateTable.kt", kind: .kotlin, tokens: 640),
        HzAttachment(id: "3", name: "ledger-export.png", size: "48 KB"),
    ]

    let state: HzControlState?
    @State private var text: String
    @State private var attachments: [HzAttachment]
    @State private var model = HzModelOption.defaultID

    init(text: String = "", attachments: [HzAttachment] = [], state: HzControlState? = nil) {
        self.state = state
        self._text = State(initialValue: text)
        self._attachments = State(initialValue: attachments)
    }

    var body: some View {
        HzPromptComposer(text: $text, attachments: $attachments, model: $model, state: state)
    }
}

/// A model picker with its own selection, pinned open or closed.
private struct ModelPickerSample: View {
    let compact: Bool
    @State private var selection = HzModelOption.defaultID
    @State private var open: Bool

    init(open: Bool = false, compact: Bool = false) {
        self.compact = compact
        self._open = State(initialValue: open)
    }

    var body: some View {
        HzModelPicker(selection: $selection, isPresented: $open, compact: compact)
    }
}
#endif
