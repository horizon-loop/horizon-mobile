#if os(macOS)
import HorizonCore
import HorizonDesktop
import SwiftUI

// The IDE with Apollo docked on the right (playground AdeScreen, section screens-ade).

extension DesktopStories {
    @MainActor static var ideScreenStories: [DesktopStory] {
        [
            // web: a bare section, the screen on the canvas 12 in (`p-3`), the frame a rounded window.
            DesktopStory("screen-ide", section: "screens-ade", width: 1440, height: 900) {
                IDEScreen().padding(T.Space.s12)
            },
        ]
    }
}

/// The playground's `AdeScreen`: one story runs through it. Apollo (Balanced) moves the rate lookup in post() onto
/// RateTable and is about to make a missing rate throw MissingRateException; the test for that case fails until the
/// throw exists. Everything is fixture-driven; panels open and close through their Hide buttons and the dock bars.
struct IDEScreen: View {
    @State private var toolWindows = HzToolWindows()
    @State private var leftWidth: CGFloat = 220
    @State private var rightWidth: CGFloat = 460
    @State private var tab = "invoice"
    @State private var reviewOpen = false

    var body: some View {
        HzAppFrame(toolWindows: $toolWindows, leftWidth: $leftWidth, rightWidth: $rightWidth, style: .embedded) {
            HzTitleBar(project: "kotlin-service", branch: "feature/rate-table", aiActive: true, onStop: {}) {
                HzRunControl()
            }
        } left: {
            HzDockPanel("Files") {
                HzTree(nodes: HzTreeNode.demo, defaultExpanded: HzTreeNode.demoExpanded,
                       defaultSelected: HzTreeNode.demoSelected)
            }
        } right: {
            HzDockPanel("Apollo") {
                HzButton("Review changes (\(IDEFixtures.diff.count))", size: .sm, leading: .diff) { reviewOpen = true }
            } content: {
                ApolloPanel()
            }
        } bottom: { _ in
            HzDockPanel("Run", tabs: [HzDockPanelTab("console", label: "Console"),
                                      HzDockPanelTab("issues", label: "Issues", count: IDEFixtures.problems.count)],
                        activeTab: bottomTab) {
                if toolWindows.bottomTool == .console {
                    HzTerminal(lines: IDEFixtures.terminal, cwd: "~/kotlin-service")
                } else {
                    HzProblemsList(problems: IDEFixtures.problems)
                }
            }
        } editor: {
            VStack(spacing: 0) {
                HzEditorTabs(tabs: HzEditorTab.demo, active: $tab)
                HzPathBar(HzPathBarSegment.demo)
                HzCodeEditor(lines: IDEFixtures.lines, caretLine: 6, fontSize: .regular, inlineHints: [
                    6: HzCodeHint("Apollo") { HzBadge("Apollo", tone: .ai, size: .sm, icon: .sparkles) },
                ])
            }
        } statusBar: {
            HzStatusBar {
                HzBreadcrumbs(["kotlin-service", "billing", "InvoiceService.kt"].map { HzBreadcrumbItem($0) },
                              maxItems: 5, size: .sm)
            } trailing: {
                HzStatusBarItem("6:13", mono: true)
                HzStatusBarItem("UTF-8")
                HzStatusBarItem("feature/rate-table", icon: .gitBranch)
                HzStatusBarItem("Apollo · working", shimmers: true) { HzStatusDot(.ai) }
            }
        }
        .hzSheet(isPresented: $reviewOpen, width: 640, title: "Review changes",
                 description: "\(IDEFixtures.diff.count) files changed by Apollo") {
            HzDiffReview(files: IDEFixtures.diff)
        }
    }

    /// The Run panel's tab follows the frame's bottom tool (the dock bar's Console and Issues pick it too).
    private var bottomTab: Binding<String> {
        Binding(get: { toolWindows.bottomTool.rawValue },
                set: { toolWindows.bottomTool = HzBottomTool(rawValue: $0) ?? .console })
    }
}

/// Apollo's column: its live status, the thread with the pending permission, the composer.
private struct ApolloPanel: View {
    @State private var text = ""
    @State private var attachments = IDEFixtures.attachments
    @State private var model = IDEFixtures.model

    var body: some View {
        VStack(spacing: 0) {
            HzAgentStatus(name: "Apollo", state: .acting, detail: "Editing InvoiceService.kt",
                          elapsedMilliseconds: 42_000, model: IDEFixtures.model)
                .padding(.horizontal, 14) // web: px-3.5
                .padding(.bottom, T.Space.s8)
            HzChatThread(messages: IDEFixtures.messages, assistantName: "Apollo") {
                HzPermissionPrompt(assistantName: "Apollo", description: nil, action: HzPermissionAction(
                    tool: "bash", summary: "Run the InvoiceService tests",
                    command: "./build test --only InvoiceServiceTest", risk: .medium))
            }
            .frame(maxHeight: .infinity)
            HzPromptComposer(text: $text, attachments: $attachments, model: $model, models: IDEFixtures.models,
                             commands: IDEFixtures.commands, mentions: IDEFixtures.mentions, assistantName: "Apollo",
                             placeholder: "Ask Apollo, or type / for commands") {
                HzContextMeter(compact: true)
            }
            .padding(T.Space.s12)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
    }
}

extension IDEFixtures {
    static let models: [HzModelOption] = [
        HzModelOption(id: "apollo-deep", name: "Apollo Deep", description: "Hardest refactors and long investigations",
                      context: "200K", badge: "Most capable", speed: 1, intelligence: 3),
        HzModelOption(id: "apollo-balanced", name: "Apollo Balanced",
                      description: "Everyday edits, reviews and tests", context: "200K", speed: 2, intelligence: 2),
        HzModelOption(id: "apollo-fast", name: "Apollo Fast", description: "Quick questions and small fixes",
                      context: "128K", badge: "Fastest", speed: 3, intelligence: 1),
    ]

    static let commands: [HzSlashCommand] = [
        HzSlashCommand("explain", description: "Explain the selected code"),
        HzSlashCommand("fix", description: "Fix the failing test or error"),
        HzSlashCommand("test", description: "Write tests for this file"),
        HzSlashCommand("refactor", description: "Restructure without changing behaviour"),
    ]

    static let mentions: [HzMentionItem] = [
        HzMentionItem(id: "m-invoice", label: "InvoiceService.kt", kind: .kotlin, detail: "billing/"),
        HzMentionItem(id: "m-rate", label: "RateTable.kt", kind: .kotlin, detail: "billing/"),
        HzMentionItem(id: "m-readme", label: "README.md", kind: .md),
    ]

    static let attachments: [HzAttachment] = [
        HzAttachment(id: "f1", name: "InvoiceService.kt", kind: .kotlin, tokens: 1240),
        HzAttachment(id: "f2", name: "RateTable.kt", kind: .kotlin, tokens: 1850),
    ]

    static let messages: [HzChatMessageData] = [
        HzChatMessageData(id: "u1", role: .user, content: "Use RateTable in post(); fail on a missing rate.",
                          createdAt: "10:42"),
        HzChatMessageData(
            id: "a1", role: .assistant,
            content: "```kotlin\nval rate = rateTable.lookup(invoice.currency)\n```\n\n"
                + "Next: throw `MissingRateException`, then run",
            streaming: true,
            thinking: HzThoughtTraceData(steps: [
                HzThoughtStep("read", label: "Reading InvoiceService.kt", status: .done),
                HzThoughtStep("usages", label: "Finding RateTable usages", status: .done),
                HzThoughtStep("plan", label: "Planning the edit", status: .done),
            ], elapsedMs: 6000, defaultCollapsed: true),
            toolCalls: [HzToolRunData(id: "t2", tool: "edit_file", title: "Edit InvoiceService.kt", status: .running)],
            createdAt: "10:42", model: "Apollo Balanced"),
    ]
}

/// The screen's fixtures (AdeScreen.tsx).
enum IDEFixtures {
    static let model = "apollo-balanced"

    /// The file in the editor; line 6 is the caret line, mid-edit under the lookup, with the ghost suggestion.
    static let source = [
        "package billing.service",
        "",
        "class InvoiceService(private val rateTable: RateTable) {",
        "    fun post(invoice: Invoice): Receipt {",
        "        val rate = rateTable.lookup(invoice.currency)",
        "            ",
        "        val total = invoice.lines.sumOf { it.minor } * rate",
        "        return ledger.record(invoice.id, total)",
        "    }",
        "",
        "    fun refund(receipt: Receipt) = ledger.reverse(receipt)",
        "}",
    ].joined(separator: "\n")

    static var lines: [HzCodeLine] {
        HzSyntax.highlight(source, language: .kotlin).enumerated().map { index, line in
            var line = line
            if index == 4 { line.marker = .modified }
            if index == 5 { line.ghost = "?: throw MissingRateException()"; line.marker = .added }
            return line
        }
    }

    static let terminal: [HzTerminalLine] = [
        HzTerminalLine("./build test --only InvoiceServiceTest", isPrompt: true),
        HzTerminalLine("Compiling 14 sources", tone: .muted),
        HzTerminalLine("✓ InvoiceServiceTest › posts a converted line item  (42 ms)", tone: .success),
        HzTerminalLine("✓ InvoiceServiceTest › rounds half up  (18 ms)", tone: .success),
        HzTerminalLine("✗ InvoiceServiceTest › missing rate throws MissingRateException", tone: .danger),
        HzTerminalLine("    expected MissingRateException, but nothing was thrown", tone: .danger),
        HzTerminalLine("    at InvoiceService.post (InvoiceService.kt:5)", tone: .muted),
        HzTerminalLine("3 checks · 2 ok · 1 failed", tone: .info),
    ]

    static let problems: [HzProblem] = [
        HzProblem("p1", severity: .error, message: "Expected MissingRateException, but nothing was thrown",
                  file: "InvoiceServiceTest.kt", line: 34, source: "test"),
        HzProblem("p2", severity: .warning, message: "Result of rateTable.lookup() may be null",
                  file: "InvoiceService.kt", line: 5, source: "compiler", quickFix: "Throw MissingRateException"),
        HzProblem("p3", severity: .info, message: "Parameter 'receipt' could be a value class",
                  file: "InvoiceService.kt", line: 11, source: "lint"),
    ]

    /// A hunk built from its lines, so the header counts always match what is shown.
    private static func hunk(_ id: String, old: Int, new: Int, scope: String,
                             _ lines: [(HzCodeLine.Diff?, String)]) -> HzDiffHunk {
        let oldCount = lines.filter { $0.0 != .add }.count
        let newCount = lines.filter { $0.0 != .remove }.count
        let highlighted = lines.map { diff, text in
            var line = HzSyntax.highlight(text, language: .kotlin)[0]
            line.diff = diff
            return line
        }
        return HzDiffHunk(id, header: "@@ -\(old),\(oldCount) +\(new),\(newCount) @@ \(scope)", lines: highlighted)
    }

    static let diff: [HzDiffFile] = [
        HzDiffFile("billing/service/InvoiceService.kt", kind: .kotlin, hunks: [
            hunk("h1", old: 4, new: 4, scope: "class InvoiceService", [
                (nil, "    fun post(invoice: Invoice): Receipt {"),
                (.remove, "        val rate = rates[invoice.currency]"),
                (.add, "        val rate = rateTable.lookup(invoice.currency)"),
                (nil, "        val total = invoice.lines.sumOf { it.minor } * rate"),
            ]),
        ]),
        HzDiffFile("billing/service/InvoiceServiceTest.kt", kind: .kotlin, hunks: [
            hunk("h2", old: 31, new: 31, scope: "class InvoiceServiceTest", [
                (nil, "    @Test fun `rounds half up`() { /* ... */ }"),
                (.add, "    @Test fun `missing rate throws MissingRateException`() {"),
                (.add, "        assertFailsWith<MissingRateException> { service.post(invoiceIn(\"XTS\")) }"),
                (.add, "    }"),
            ]),
        ]),
    ]
}
#endif
