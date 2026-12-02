#if os(macOS)
import A2UICore
import A2UISwiftUI
import HorizonCore
import HorizonDesktop
import JSONSchema
import SwiftUI

// HorizonUI agent components: Markdown, CodeBlock, ToolRun, PlanChecklist, PermissionPrompt, DiffReview,
// DecisionCard, AgentStatus, TokenUsage, WorkflowGraph, InsightCarousel.

private typealias T = HzDesktopTokens

/// `Markdown`: HzMarkdown.
struct DesktopMarkdown: View {
    let node: Node

    var body: some View {
        HzMarkdown(node.string(for: "source") ?? "", streaming: node.bool(for: "streaming") ?? false)
            .a2uiAccessibleText(node.string(for: "source"))
    }
}

/// `CodeBlock`: HzCodeBlock; Apply and Insert show when `onApply` / `onInsert` are set.
struct DesktopCodeBlock: View {
    let node: Node

    var body: some View {
        HzCodeBlock(code: node.string(for: "code") ?? "", language: node.string(for: "language"),
                    filename: node.string(for: "filename"),
                    variant: node.string(for: "variant") == "diff" ? .diff : .code,
                    showLineNumbers: node.bool(for: "showLineNumbers") ?? false,
                    maxHeight: node.double(for: "maxHeight").map { CGFloat($0) }, wrap: node.bool(for: "wrap") ?? false,
                    applied: node.bool(for: "applied") ?? false, label: node.string(for: "label"),
                    onApply: node.a2uiHasAction("onApply") ? { node.a2uiPerform("onApply") } : nil,
                    onInsert: node.a2uiHasAction("onInsert") ? { node.a2uiPerform("onInsert") } : nil)
    }
}

/// `ToolRun`: HzToolRun for the `call` object.
struct DesktopToolRun: View {
    let node: Node

    var body: some View {
        HzToolRun(Self.data(node.a2uiJSON("call") ?? .null))
    }

    static func data(_ call: JSONValue) -> HzToolRunData {
        var data = HzToolRunData(
            id: call["id"]?.stringValue ?? "", tool: call["tool"]?.stringValue ?? "tool", title: call["title"]?.stringValue,
            result: call["result"].map(DesktopProps.display),
            resultKind: call["resultKind"]?.stringValue.flatMap(HzToolRunResultKind.init(rawValue:)) ?? .text,
            status: call["status"]?.stringValue.flatMap(HzToolRunStatus.init(rawValue:)) ?? .pending,
            durationMs: call["durationMs"]?.doubleValue.map { Int($0) }, error: call["error"]?.stringValue)
        data.args = call["args"]?.objectValue?.map { HzToolRunArgument($0.key, DesktopProps.display($0.value)) } ?? []
        return data
    }
}

/// `PlanChecklist`: "Title · N of M" over an xs progress bar (AI while a step runs), then rows with status marks
/// (or capsules). `onToggle` makes each step a button that fires with its id as `itemId`.
struct DesktopPlanChecklist: View {
    let node: Node
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        let items = node.a2uiItems("items")
        let resolved = items.filter { ["done", "skipped"].contains($0["status"]?.stringValue ?? "") }.count
        let live = items.contains { $0["status"]?.stringValue == "active" }
        let title = node.string(for: "title") ?? "Plan"
        VStack(alignment: .leading, spacing: T.Space.s10) {
            VStack(alignment: .leading, spacing: T.Space.s6) {
                HStack(alignment: .firstTextBaseline, spacing: T.Space.s12) {
                    HStack(spacing: T.Space.s6) {
                        HzIconView(.listChecks, size: 16).foregroundStyle(theme.colors.fgMuted)
                        Text(title).hzFont(HzDesktopTextStyle(T.Typography.base, weight: T.Typography.Weight.medium))
                            .foregroundStyle(theme.colors.fg)
                    }
                    .accessibilityAddTraits(.isHeader)
                    Spacer(minLength: 0)
                    Text("\(resolved) of \(items.count)").hzFont(HzDesktopTextStyle(T.Typography.sm)).monospacedDigit()
                        .foregroundStyle(theme.colors.fgMuted)
                }
                HzProgressBar(value: Double(resolved), total: Double(max(1, items.count)), tone: live ? .ai : .neutral,
                              size: .xs, label: "\(title) progress")
            }
            if node.string(for: "variant") == "capsules" {
                A2UIFlowLayout(spacing: T.Space.s6) {
                    ForEach(Array(items.enumerated()), id: \.offset) { _, item in capsule(item) }
                }
            } else {
                VStack(alignment: .leading, spacing: 0) {
                    ForEach(Array(items.enumerated()), id: \.offset) { _, item in DesktopPlanRow(node: node, item: item, depth: 0) }
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    @ViewBuilder
    private func capsule(_ item: JSONValue) -> some View {
        let status = item["status"]?.stringValue ?? "pending"
        let label = HStack(spacing: T.Space.s6) {
            DesktopPlanMark(status: status, size: 16)
            Text(item["label"]?.stringValue ?? "").lineLimit(1).strikethrough(status == "skipped")
        }
        .hzFont(HzDesktopTextStyle(T.Typography.sm))
        .foregroundStyle(capsuleText(status))
        .padding(.leading, T.Space.s8)
        .padding(.trailing, T.Space.s12)
        .frame(height: 28)
        .frame(maxWidth: 256)
        .background(Capsule().fill(capsuleFill(status)))
        .fixedSize()
        if node.a2uiHasAction("onToggle") {
            Button { node.a2uiPerform("onToggle", attaching: ["itemId": .string(item["id"]?.stringValue ?? "")]) } label: { label }
                .buttonStyle(.plain)
        } else {
            label
        }
    }

    private func capsuleFill(_ status: String) -> Color {
        switch status {
        case "active": return HzTone.ai.tint(theme.colors)
        case "done": return theme.colors.successTint
        case "failed": return theme.colors.dangerTint
        default: return theme.colors.hover2
        }
    }

    private func capsuleText(_ status: String) -> Color {
        switch status {
        case "active": return theme.colors.fg
        case "done": return theme.colors.successFg
        case "failed": return theme.colors.dangerFg
        case "skipped": return theme.colors.fgSubtle
        default: return theme.colors.fgMuted
        }
    }
}

/// One PlanChecklist row and its sub-steps (indented on a line-strong rail).
struct DesktopPlanRow: View {
    let node: Node
    let item: JSONValue
    let depth: Int
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        let status = item["status"]?.stringValue ?? "pending"
        let children = item["children"]?.arrayValue ?? []
        VStack(alignment: .leading, spacing: 0) {
            Group {
                if node.a2uiHasAction("onToggle") {
                    HzPressable(action: {
                        node.a2uiPerform("onToggle", attaching: ["itemId": .string(item["id"]?.stringValue ?? "")])
                    }) { interaction in
                        row(status).background(RoundedRectangle(cornerRadius: T.Radius.key)
                            .fill(interaction.isHovered ? theme.colors.hover2 : .clear))
                    }
                } else {
                    row(status)
                }
            }
            .accessibilityElement(children: .combine)
            if !children.isEmpty {
                VStack(alignment: .leading, spacing: 0) {
                    ForEach(Array(children.enumerated()), id: \.offset) { _, child in
                        DesktopPlanRow(node: node, item: child, depth: depth + 1)
                    }
                }
                .padding(.leading, T.Space.s12)
                .overlay(alignment: .leading) { theme.colors.lineStrong.frame(width: 1) }
                .padding(.leading, T.Space.s10)
            }
        }
    }

    private func row(_ status: String) -> some View {
        HStack(alignment: .top, spacing: T.Space.s10) {
            DesktopPlanMark(status: status, size: 20).padding(.top, 1)
            VStack(alignment: .leading, spacing: 0) {
                Text(item["label"]?.stringValue ?? "")
                    .hzFont(HzDesktopTextStyle(T.Typography.base))
                    .strikethrough(status == "skipped")
                    .foregroundStyle(status == "pending" ? theme.colors.fgMuted
                                     : status == "skipped" ? theme.colors.fgSubtle : theme.colors.fg)
                if let detail = item["detail"]?.stringValue {
                    Text(detail).hzFont(HzDesktopTextStyle(T.Typography.sm)).foregroundStyle(theme.colors.fgMuted)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.vertical, T.Space.s4)
        .padding(.leading, depth > 0 ? T.Space.s4 : 0)
        .contentShape(Rectangle())
        .accessibilityLabel("\(Self.statusText(status)): \(item["label"]?.stringValue ?? "")")
    }

    static func statusText(_ status: String) -> String {
        ["pending": "Pending", "active": "In progress", "done": "Done", "skipped": "Skipped", "failed": "Failed"][status]
            ?? status
    }
}

/// The round status mark of a plan step (20 in rows, 16 in capsules).
struct DesktopPlanMark: View {
    let status: String
    let size: CGFloat
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        let box = size == 20 ? 20.0 : 16.0
        let glyph = size == 20 ? 12.0 : 10.0
        Group {
            switch status {
            case "done":
                HzIconView(.check, size: glyph, strokeWidth: 3.5).foregroundStyle(theme.colors.onFill)
                    .frame(width: box, height: box).background(Circle().fill(theme.colors.success))
            case "active":
                HzSpinner(size: size == 20 ? 16 : 14, tone: .ai)
            case "failed":
                HzIconView(.error, size: box).foregroundStyle(theme.colors.dangerFg)
            case "skipped":
                HzIconView(.minus, size: glyph).foregroundStyle(theme.colors.fgSubtle)
                    .frame(width: box, height: box).overlay(Circle().inset(by: 0.5).stroke(theme.colors.lineStrong))
            default:
                Circle().inset(by: 0.5).stroke(theme.colors.lineStrong).frame(width: box, height: box)
            }
        }
        .frame(width: box, height: box)
        .accessibilityHidden(true)
    }
}

/// `PermissionPrompt`: HzPermissionPrompt for the `action`; deciding writes `decided` (and `decidedNote`) and fires
/// `onDecision`.
struct DesktopPermissionPrompt: View {
    let node: Node
    @State private var localDecision: String?
    @State private var localNote: String?

    var body: some View {
        let action = node.a2uiJSON("action") ?? .null
        let decided = node.a2uiText("decided", local: $localDecision)
        let note = node.a2uiText("decidedNote", local: $localNote)
        HzPermissionPrompt(
            assistantName: node.string(for: "assistantName") ?? "Apollo", title: node.string(for: "title"),
            description: node.string(for: "description"),
            action: HzPermissionAction(tool: action["tool"]?.stringValue ?? "", summary: action["summary"]?.stringValue ?? "",
                                       command: action["command"]?.stringValue,
                                       files: DesktopProps.strings(action["files"]),
                                       risk: action["risk"]?.stringValue.flatMap(HzPermissionRisk.init(rawValue:)) ?? .low),
            decided: HzPermissionDecision(rawValue: decided.wrappedValue),
            decidedNote: note.wrappedValue.isEmpty ? nil : note.wrappedValue
        ) { decision, decisionNote in
            decided.wrappedValue = decision.rawValue
            note.wrappedValue = decisionNote ?? ""
            node.a2uiPerform("onDecision")
        }
    }
}

/// `DiffReview`: HzDiffReview over the `files` (unified-diff lines, syntax by file type). A hunk decision writes its
/// `status` into `files` and fires `onHunkDecision` with `fileIndex`, `hunkId` and `decision`; Accept all / Reject
/// all show when their actions are set and settle every pending hunk first.
struct DesktopDiffReview: View {
    let node: Node
    @State private var local: JSONValue?

    var body: some View {
        let files = local ?? node.a2uiJSON("files") ?? .array([])
        HzDiffReview(files: Self.files(files),
                     defaultView: node.string(for: "view") == "split" ? .split : .unified,
                     onHunkDecision: { fileIndex, hunkID, decision in
                         write(Self.setting(files, status: decision.rawValue) { $0 == fileIndex && $1 == hunkID })
                         node.a2uiPerform("onHunkDecision", attaching: [
                             "fileIndex": .integer(fileIndex), "hunkId": .string(hunkID),
                             "decision": .string(decision.rawValue),
                         ])
                     },
                     onAcceptAll: node.a2uiHasAction("onAcceptAll") ? { settleAll(files, "accepted", "onAcceptAll") } : nil,
                     onRejectAll: node.a2uiHasAction("onRejectAll") ? { settleAll(files, "rejected", "onRejectAll") } : nil)
    }

    private func settleAll(_ files: JSONValue, _ status: String, _ action: String) {
        write(Self.setting(files, status: status, onlyPending: true) { _, _ in true })
        node.a2uiPerform(action)
    }

    private func write(_ files: JSONValue) {
        if !node.a2uiWrite("files", files) { local = files }
    }

    /// `files` with `status` set on the hunks `matching` (file index, hunk id); `onlyPending` skips decided hunks.
    static func setting(_ files: JSONValue, status: String, onlyPending: Bool = false,
                        matching: (Int, String) -> Bool) -> JSONValue {
        guard let list = files.arrayValue else { return files }
        return .array(list.enumerated().map { fileIndex, file in
            guard var fileObject = file.objectValue, let hunks = fileObject["hunks"]?.arrayValue else { return file }
            fileObject["hunks"] = .array(hunks.map { hunk in
                guard var hunkObject = hunk.objectValue, matching(fileIndex, hunk["id"]?.stringValue ?? "") else { return hunk }
                let current = hunkObject["status"]?.stringValue ?? "pending"
                if onlyPending && current != "pending" { return hunk }
                hunkObject["status"] = .string(status)
                return .object(hunkObject)
            })
            return .object(fileObject)
        })
    }

    static func files(_ json: JSONValue) -> [HzDiffFile] {
        (json.arrayValue ?? []).map { file in
            let path = file["path"]?.stringValue ?? ""
            let kind = HzFileKind.from(name: path)
            let language: HzCodeLanguage = kind == .kotlin ? .kotlin : kind == .json ? .json : .plain
            let hunks = (file["hunks"]?.arrayValue ?? []).enumerated().map { index, hunk in
                HzDiffHunk(hunk["id"]?.stringValue ?? "h\(index)", header: hunk["header"]?.stringValue ?? "",
                           lines: DesktopProps.strings(hunk["lines"]).map { line($0, language: language) },
                           status: hunk["status"]?.stringValue.flatMap(HzDiffHunkStatus.init(rawValue:)))
            }
            return HzDiffFile(path, kind: kind, hunks: hunks, added: file["added"]?.intValue, removed: file["removed"]?.intValue)
        }
    }

    /// A unified-diff line (`+added`, `-removed`, ` context`) as a highlighted code line.
    static func line(_ raw: String, language: HzCodeLanguage) -> HzCodeLine {
        let diff: HzCodeLine.Diff? = raw.hasPrefix("+") ? .add : raw.hasPrefix("-") ? .remove : nil
        let text = raw.hasPrefix("+") || raw.hasPrefix("-") || raw.hasPrefix(" ") ? String(raw.dropFirst()) : raw
        var line = HzSyntax.highlight(text, language: language).first ?? HzCodeLine([HzCodeToken(text)])
        line.diff = diff
        return line
    }
}

/// `DecisionCard`: an HzCard titled with the AI sparkle, radio option cards (the recommended one in the AI ring,
/// the chosen one lifted), pros and cons, and Confirm, which fires `onConfirm` with the choice in `value`. Like the
/// web renderer, nothing is chosen until `value` holds an option id.
struct DesktopDecisionCard: View {
    let node: Node
    @State private var local: String?
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        let options = node.a2uiItems("options")
        let value = node.a2uiText("value", local: $local)
        let current = value.wrappedValue
        HzCard {
            VStack(alignment: .leading, spacing: T.Space.s12) {
                HStack(spacing: T.Space.s6) {
                    HzIconView(.sparkles, size: 16).foregroundStyle(theme.colors.ai2)
                    Text(node.string(for: "title") ?? "")
                        .hzFont(HzDesktopTextStyle(T.Typography.md, weight: T.Typography.Weight.semibold))
                        .foregroundStyle(theme.colors.fg)
                }
                .accessibilityAddTraits(.isHeader)
                VStack(alignment: .leading, spacing: T.Space.s10) {
                    ForEach(Array(options.enumerated()), id: \.offset) { _, option in
                        let id = option["id"]?.stringValue ?? ""
                        optionCard(option, selected: id == current) { value.wrappedValue = id }
                    }
                }
                HStack {
                    Spacer(minLength: 0)
                    HzButton("Confirm", variant: .primary) {
                        node.a2uiPerform("onConfirm")
                    }
                    .disabled(current.isEmpty)
                }
            }
        }
    }

    private func optionCard(_ option: JSONValue, selected: Bool, select: @escaping () -> Void) -> some View {
        let recommended = option["recommended"]?.boolValue ?? false
        let shape = RoundedRectangle(cornerRadius: T.Radius.card)
        let pros = DesktopProps.strings(option["pros"])
        let cons = DesktopProps.strings(option["cons"])
        return HzPressable(action: select) { interaction in
            HStack(alignment: .top, spacing: T.Space.s12) {
                ZStack {
                    if selected { HzIconView(.check, size: 10, strokeWidth: 2.4).foregroundStyle(theme.colors.onInk) }
                }
                .frame(width: 16, height: 16)
                .hzBoxShadow(selected ? theme.shadows.fill : theme.shadows.well,
                             fill: selected ? theme.inkFill : .color(theme.colors.well), in: Circle())
                .padding(.top, 2)
                VStack(alignment: .leading, spacing: T.Space.s8) {
                    HStack(spacing: T.Space.s8) {
                        Text(option["title"]?.stringValue ?? "")
                            .hzFont(HzDesktopTextStyle(T.Typography.md, weight: T.Typography.Weight.medium))
                            .foregroundStyle(theme.colors.fg)
                        if recommended { HzBadge("Recommended", tone: .ai, size: .sm, icon: .sparkles) }
                        if let effort = option["effort"]?.stringValue {
                            Spacer(minLength: 0)
                            HzBadge("\(effort.prefix(1).uppercased() + effort.dropFirst()) effort", tone: .neutral, size: .sm)
                        }
                    }
                    if let description = option["description"]?.stringValue {
                        Text(description).hzFont(HzDesktopTextStyle(T.Typography.base)).foregroundStyle(theme.colors.fgMuted)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    if !pros.isEmpty || !cons.isEmpty {
                        HStack(alignment: .top, spacing: T.Space.s16) {
                            notes(pros, icon: .check, iconColor: theme.colors.success, text: theme.colors.fg)
                            notes(cons, icon: .minus, iconColor: theme.colors.fgSubtle, text: theme.colors.fgMuted)
                        }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(14)
            .hzBoxShadow(selected ? theme.shadows.elevation3 : theme.shadows.elevation1,
                         fill: .color(theme.colors.surface), in: shape)
            .overlay {
                if !recommended {
                    shape.inset(by: 0.5).stroke(selected ? theme.colors.fg.opacity(0.6) : theme.colors.line)
                }
            }
            .hzAIRing(recommended, in: shape)
            .hzFocusRing(interaction.isFocused, in: shape)
            .offset(y: selected ? -1 : 0)
        }
        .accessibilityLabel(option["title"]?.stringValue ?? "")
        .accessibilityAddTraits(selected ? [.isButton, .isSelected] : .isButton)
    }

    private func notes(_ items: [String], icon: HzIcon, iconColor: Color, text: Color) -> some View {
        VStack(alignment: .leading, spacing: T.Space.s4) {
            ForEach(items, id: \.self) { item in
                HStack(alignment: .top, spacing: T.Space.s6) {
                    HzIconView(icon, size: 14).foregroundStyle(iconColor).padding(.top, 1)
                    Text(item).hzFont(HzDesktopTextStyle(T.Typography.sm)).foregroundStyle(text)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .topLeading)
    }
}

/// `AgentStatus`: HzAgentStatus.
struct DesktopAgentStatus: View {
    let node: Node

    var body: some View {
        HzAgentStatus(name: node.string(for: "name") ?? "Apollo",
                      state: node.string(for: "state").flatMap(HzAgentState.init(rawValue:)) ?? .idle,
                      detail: node.string(for: "detail"), elapsedMilliseconds: node.double(for: "elapsedMs").map { Int($0) },
                      model: node.string(for: "model"), compact: node.bool(for: "compact") ?? false)
    }
}

/// `TokenUsage`: HzTokenUsage.
struct DesktopTokenUsage: View {
    let node: Node

    var body: some View {
        HzTokenUsage(input: node.double(for: "input"), output: node.double(for: "output"),
                     cached: node.double(for: "cached"), cost: node.double(for: "cost"),
                     currency: node.string(for: "currency") ?? "USD", period: node.string(for: "period"),
                     history: DesktopProps.numbers(node.a2uiJSON("history")), budget: node.double(for: "budget") ?? 0)
    }
}

/// `WorkflowGraph`: HzWorkflowGraph; `onNodeClick` fires with the node's id as `nodeId`.
struct DesktopWorkflowGraph: View {
    let node: Node

    var body: some View {
        HzWorkflowGraph(
            nodes: node.a2uiItems("nodes").map { item in
                let id = item["id"]?.stringValue ?? ""
                return HzFlowNode(id, label: item["label"]?.stringValue ?? id,
                                  kind: item["kind"]?.stringValue.flatMap(HzFlowNode.Kind.init(rawValue:)) ?? .tool,
                                  status: item["status"]?.stringValue.flatMap(HzFlowNode.Status.init(rawValue:)) ?? .idle,
                                  detail: item["detail"]?.stringValue)
            },
            edges: node.a2uiItems("edges").map {
                HzFlowEdge(from: $0["from"]?.stringValue ?? "", to: $0["to"]?.stringValue ?? "", label: $0["label"]?.stringValue)
            },
            direction: node.string(for: "direction") == "horizontal" ? .horizontal : .vertical,
            onNodeClick: node.a2uiHasAction("onNodeClick") ? { id in
                node.a2uiPerform("onNodeClick", attaching: ["nodeId": .string(id)])
            } : nil)
    }
}

/// `InsightCarousel`: HzInsightCarousel.
struct DesktopInsightCarousel: View {
    let node: Node

    var body: some View {
        HzInsightCarousel(
            insights: node.a2uiItems("insights").enumerated().map { index, item in
                HzInsight(item["id"]?.stringValue ?? String(index), title: item["title"]?.stringValue ?? "",
                          value: item["value"]?.stringValue, delta: item["delta"]?.doubleValue, body: item["body"]?.stringValue,
                          series: DesktopProps.numbers(item["series"]),
                          tone: DesktopProps.tone(item["tone"]?.stringValue))
            },
            pageSize: max(node.int(for: "pageSize") ?? 3, 1))
    }
}
#endif
