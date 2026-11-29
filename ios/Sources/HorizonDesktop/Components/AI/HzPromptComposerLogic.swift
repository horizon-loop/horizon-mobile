#if os(macOS)
import Foundation

/// A slash command offered when a line starts with "/" (web `SlashCommand`): its name (without the slash), a
/// one-line description, and an icon (default: the slash glyph).
public struct HzSlashCommand: Identifiable, Hashable, Sendable {
    public let name: String
    public let description: String
    public let icon: HzIcon?

    public var id: String { name }

    public init(_ name: String, description: String, icon: HzIcon? = nil) {
        self.name = name
        self.description = description
        self.icon = icon
    }

    /// The playground's commands (web `DEMO_COMMANDS`).
    public static let demo: [HzSlashCommand] = [
        HzSlashCommand("explain", description: "Explain the selected code"),
        HzSlashCommand("fix", description: "Fix the failing test or error"),
        HzSlashCommand("test", description: "Write tests for this file"),
        HzSlashCommand("refactor", description: "Restructure without changing behaviour"),
        HzSlashCommand("doc", description: "Document the public API"),
    ]
}

/// A file or symbol offered after "@" (web `MentionItem`): id, label, kind (from the label when nil), and a detail
/// (its folder, "function").
public struct HzMentionItem: Identifiable, Hashable, Sendable {
    public let id: String
    public let label: String
    public let kind: HzFileKind?
    public let detail: String?

    public init(id: String, label: String, kind: HzFileKind? = nil, detail: String? = nil) {
        self.id = id
        self.label = label
        self.kind = kind
        self.detail = detail
    }

    /// The playground's files and symbols (web `DEMO_MENTIONS`).
    public static let demo: [HzMentionItem] = [
        HzMentionItem(id: "m-invoice", label: "InvoiceService.kt", kind: .kotlin, detail: "billing/"),
        HzMentionItem(id: "m-invoice-test", label: "InvoiceServiceTest.kt", kind: .kotlin, detail: "billing/test/"),
        HzMentionItem(id: "m-rate", label: "RateTable.kt", kind: .kotlin, detail: "billing/"),
        HzMentionItem(id: "m-ledger", label: "LedgerRepository.kt", kind: .kotlin, detail: "ledger/"),
        HzMentionItem(id: "m-missing", label: "MissingRateException.kt", kind: .kotlin, detail: "billing/"),
        HzMentionItem(id: "m-config", label: "build.config", kind: .config, detail: "billing/"),
        HzMentionItem(id: "m-readme", label: "README.md", kind: .md),
        HzMentionItem(id: "m-lookup", label: "RateTable.lookup", kind: .kotlin, detail: "function"),
    ]
}

/// What the composer sends (web `onSubmit` argument): the trimmed text, the attachments, the chosen model id.
public struct HzPromptSubmission: Equatable, Sendable {
    public let text: String
    public let attachments: [HzAttachment]
    public let model: String?
}

/// What the caret is completing (web `Trigger`): a "/command" at the start of its line, or an "@mention" after
/// whitespace; `start` and `end` are UTF-16 offsets of the typed token (slash or at sign included).
public struct HzComposerTrigger: Equatable, Sendable {
    public enum Kind: String, Sendable { case slash, mention }
    public let kind: Kind
    public let query: String
    public let start: Int
    public let end: Int
}

/// The prompt composer's editing rules (web `PromptComposer`), separate from its view so tests reach them: trigger
/// detection, filtering, the popup's keyboard, choosing a command or mention, removing attachments, sending.
/// Offsets are UTF-16, as the DOM's.
public struct HzPromptComposerLogic: Equatable, Sendable {
    /// The popup's own state, kept by the view between edits.
    public struct Nav: Equatable, Sendable {
        /// The active row, -1 for none.
        public var active = -1
        /// The "text|caret" the user closed the popup at (Escape); it stays closed until the text or caret moves.
        public var dismissed: String?
        /// The kind and query the popup last opened for (a new one makes the first row active).
        var openedFor: String?

        public init() {}
    }

    /// The outcome of a key in the text area.
    public enum KeyOutcome: Equatable, Sendable {
        /// Not the composer's: the text area acts on it.
        case ignored
        /// Taken (the popup moved, chose or closed; Return without anything to send).
        case handled
        /// Return sent the message.
        case submitted(HzPromptSubmission)
    }

    public var text: String
    public var caret: Int
    public var attachments: [HzAttachment]
    public var nav: Nav
    public let commands: [HzSlashCommand]
    public let mentions: [HzMentionItem]
    public var isDisabled: Bool
    public var isBusy: Bool

    public init(text: String, caret: Int? = nil, attachments: [HzAttachment] = [], nav: Nav = Nav(),
                commands: [HzSlashCommand] = [], mentions: [HzMentionItem] = [], isDisabled: Bool = false,
                isBusy: Bool = false) {
        self.text = text
        self.caret = min(max(0, caret ?? text.utf16.count), text.utf16.count)
        self.attachments = attachments
        self.nav = nav
        self.commands = commands
        self.mentions = mentions
        self.isDisabled = isDisabled
        self.isBusy = isBusy
    }

    // MARK: Trigger and popup

    /// The token the caret completes in `text` (web `detect`): `/[\w-]*` alone on its line before the caret, else
    /// `@[\w./-]*` at the start or after whitespace (`\w` being ASCII letters, digits and `_`, as JavaScript's).
    public static func detect(_ text: String, caret: Int) -> HzComposerTrigger? {
        let units = Array(text.utf16)
        let end = min(max(0, caret), units.count)
        let before = Array(units[0..<end])
        let lineStart = (before.lastIndex(of: 0x0A).map { $0 + 1 }) ?? 0
        let line = before[lineStart...]
        if line.first == 0x2F, line.dropFirst().allSatisfy({ isWord($0) || $0 == 0x2D }) {
            return HzComposerTrigger(kind: .slash, query: string(line.dropFirst()), start: lineStart, end: end)
        }
        var i = end
        while i > 0, isWord(before[i - 1]) || [0x2E, 0x2F, 0x2D].contains(before[i - 1]) { i -= 1 }
        guard i > 0, before[i - 1] == 0x40 else { return nil }
        let at = i - 1
        if at > 0 {
            guard let scalar = Unicode.Scalar(before[at - 1]), scalar.properties.isWhitespace else { return nil }
        }
        return HzComposerTrigger(kind: .mention, query: string(before[i..<end]), start: at, end: end)
    }

    private static func isWord(_ unit: UInt16) -> Bool {
        (0x30...0x39).contains(unit) || (0x41...0x5A).contains(unit) || (0x61...0x7A).contains(unit) || unit == 0x5F
    }

    private static func string<C: Collection>(_ units: C) -> String where C.Element == UInt16 {
        String(decoding: Array(units), as: UTF16.self)
    }

    public var trigger: HzComposerTrigger? { Self.detect(text, caret: caret) }

    /// Commands whose name starts with the query (case-insensitive), while a slash token is typed.
    public var slashItems: [HzSlashCommand] {
        guard let trigger, trigger.kind == .slash else { return [] }
        let q = trigger.query.lowercased()
        return commands.filter { $0.name.lowercased().hasPrefix(q) }
    }

    /// Files and symbols whose label contains the query (case-insensitive), while a mention is typed.
    public var mentionItems: [HzMentionItem] {
        guard let trigger, trigger.kind == .mention else { return [] }
        let q = trigger.query.lowercased()
        return mentions.filter { q.isEmpty || $0.label.lowercased().contains(q) }
    }

    /// Rows in the popup.
    public var itemCount: Int { trigger?.kind == .slash ? slashItems.count : mentionItems.count }

    private var key: String { "\(text)|\(caret)" }

    /// The popup shows: a token with matches, not dismissed here, the composer enabled.
    public var isOpen: Bool { !isDisabled && trigger != nil && itemCount > 0 && nav.dismissed != key }

    /// The first row becomes active whenever the popup opens or its kind or query changes.
    mutating func syncNav() {
        guard isOpen, let trigger else {
            nav.openedFor = nil
            return
        }
        let opened = "\(trigger.kind.rawValue)|\(trigger.query)"
        if nav.openedFor != opened {
            nav.openedFor = opened
            nav.active = 0
        }
    }

    /// Closes the popup (Escape, a click outside) until the text or the caret moves.
    public mutating func dismiss() {
        nav.dismissed = key
        nav.active = -1
        syncNav()
    }

    // MARK: Editing

    /// The text area changed (typing, pasting): the popup may open again.
    public mutating func edit(_ newText: String, caret newCaret: Int) {
        text = newText
        caret = min(max(0, newCaret), newText.utf16.count)
        nav.dismissed = nil
        syncNav()
    }

    /// The caret moved without an edit.
    public mutating func moveCaret(_ newCaret: Int) {
        caret = min(max(0, newCaret), text.utf16.count)
        syncNav()
    }

    /// Replaces UTF-16 `start..<end` with `insert` and puts the caret after it.
    public mutating func replace(_ start: Int, _ end: Int, with insert: String) {
        let units = Array(text.utf16)
        let s = min(max(0, start), units.count), e = min(max(s, end), units.count)
        text = Self.string(units[0..<s]) + insert + Self.string(units[e...])
        caret = s + insert.utf16.count
        syncNav()
    }

    /// Chooses row `index`: a command becomes "/name "; a mention becomes "@Label " and adds its chip (once; the text
    /// and the chip are independent).
    public mutating func choose(_ index: Int) {
        guard let trigger else { return }
        switch trigger.kind {
        case .slash:
            let items = slashItems
            guard items.indices.contains(index) else { return }
            replace(trigger.start, trigger.end, with: "/\(items[index].name) ")
        case .mention:
            let items = mentionItems
            guard items.indices.contains(index) else { return }
            let m = items[index]
            replace(trigger.start, trigger.end, with: "@\(m.label) ")
            if !attachments.contains(where: { $0.id == m.id }) {
                attachments.append(HzAttachment(id: m.id, name: m.label, kind: m.kind))
            }
        }
    }

    /// The mention button: an "@" at the caret, after a space unless the caret already follows whitespace.
    public mutating func insertMention() {
        let units = Array(text.utf16)
        var needsSpace = false
        if caret > 0, let scalar = Unicode.Scalar(units[caret - 1]) { needsSpace = !scalar.properties.isWhitespace }
        replace(caret, caret, with: needsSpace ? " @" : "@")
    }

    /// Adds attachments not already attached (by id).
    public mutating func attach(_ items: [HzAttachment]) {
        for item in items where !attachments.contains(where: { $0.id == item.id }) { attachments.append(item) }
    }

    /// Removes an attachment; returns the id of the chip that takes focus (the next, else the previous), or nil
    /// for the text area.
    @discardableResult
    public mutating func remove(_ id: String) -> String? {
        guard let i = attachments.firstIndex(where: { $0.id == id }) else { return nil }
        let next = attachments.indices.contains(i + 1) ? attachments[i + 1].id
            : attachments.indices.contains(i - 1) ? attachments[i - 1].id : nil
        attachments.remove(at: i)
        return next
    }

    // MARK: Sending

    /// Something to send: text that is not only whitespace, or an attachment; and enabled.
    public var canSend: Bool {
        !isDisabled && (!text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || !attachments.isEmpty)
    }

    /// Sends (unless busy or empty): returns the submission and clears the text and the attachments.
    public mutating func submit(model: String?) -> HzPromptSubmission? {
        guard !isBusy, canSend else { return nil }
        let submission = HzPromptSubmission(text: text.trimmingCharacters(in: .whitespacesAndNewlines),
                                            attachments: attachments, model: model)
        text = ""
        attachments = []
        caret = 0
        syncNav()
        return submission
    }

    /// A key in the text area (web `onKeyDown`). With the popup open, Return (without Shift) and Tab choose the
    /// active row, the arrows move it (wrapping), Escape closes the popup. Otherwise Return without Shift sends;
    /// Shift-Return, and every other key, is the text area's.
    public mutating func key(_ press: HzTextAreaKeyPress, model: String?) -> KeyOutcome {
        if isOpen {
            if (press.key == .enter && !press.shift) || press.key == .tab, nav.active >= 0 {
                choose(nav.active)
                return .handled
            }
            switch press.key {
            case .downArrow, .upArrow:
                let count = itemCount
                let a = nav.active
                if press.key == .downArrow {
                    nav.active = a < 0 ? 0 : (a + 1) % count
                } else {
                    nav.active = a < 0 ? count - 1 : (a - 1 + count) % count
                }
                return .handled
            case .escape:
                dismiss()
                return .handled
            default:
                break
            }
        }
        if press.key == .enter && !press.shift {
            return submit(model: model).map { .submitted($0) } ?? .handled
        }
        return .ignored
    }
}
#endif
