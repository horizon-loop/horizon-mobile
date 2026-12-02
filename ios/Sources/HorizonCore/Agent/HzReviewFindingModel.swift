import Foundation

/// How bad a finding is (web `FindingSeverity`).
public enum HzFindingSeverity: String, Sendable, CaseIterable {
    case blocker, major, minor, nit

    public var label: String {
        switch self {
        case .blocker: return "Blocker"
        case .major: return "Major"
        case .minor: return "Minor"
        case .nit: return "Nit"
        }
    }
}

/// Where a finding stands (web `FindingStatus`): `applying` shows Apply fix busy; resolved and dismissed findings
/// collapse, struck through, with Reopen.
public enum HzFindingStatus: String, Sendable, CaseIterable {
    case open, applying, resolved, dismissed

    /// Resolved or dismissed.
    public var isSettled: Bool { self == .resolved || self == .dismissed }
}

/// One code review finding (web `Finding`).
public struct HzFinding: Hashable, Sendable, Identifiable {
    public var id: String
    public var severity: HzFindingSeverity
    public var title: String
    /// The file's path, e.g. "src/payments/retry.ts".
    public var file: String
    /// The first flagged line.
    public var line: Int
    /// The last flagged line, when the finding spans several.
    public var endLine: Int?
    /// Who found it ("Reviewer"): "Found by Reviewer".
    public var reviewer: String?
    /// The kind of problem: "correctness", "security", "style".
    public var category: String?
    /// Source around the flagged lines; its first line is `codeStart`.
    public var code: String?
    /// The number of `code`'s first line (default `line`).
    public var codeStart: Int?
    /// Why it is a problem and what to do; `inline code` in backticks.
    public var reasoning: String?
    /// The suggested fix as unified diff lines, each starting with "+", "-" or a space. Shows Apply fix.
    public var fix: [String]
    /// The number of the fix's first line, on both sides (default `codeStart`).
    public var fixStart: Int?
    /// The host's state; the user's Apply fix, Dismiss and Reopen show at once and hold until this changes.
    public var status: HzFindingStatus?
    /// Shown on a resolved or dismissed finding, e.g. "Fixed in 3f2c1a9".
    public var resolution: String?
    public var replies: [HzThreadReply]

    public init(id: String, severity: HzFindingSeverity, title: String, file: String, line: Int, endLine: Int? = nil,
                reviewer: String? = nil, category: String? = nil, code: String? = nil, codeStart: Int? = nil,
                reasoning: String? = nil, fix: [String] = [], fixStart: Int? = nil, status: HzFindingStatus? = nil,
                resolution: String? = nil, replies: [HzThreadReply] = []) {
        self.id = id
        self.severity = severity
        self.title = title
        self.file = file
        self.line = line
        self.endLine = endLine
        self.reviewer = reviewer
        self.category = category
        self.code = code
        self.codeStart = codeStart
        self.reasoning = reasoning
        self.fix = fix
        self.fixStart = fixStart
        self.status = status
        self.resolution = resolution
        self.replies = replies
    }
}

/// The rules of a ReviewFinding (web `ReviewFinding`), shared by both kits.
public enum HzReviewFindingLogic {
    /// A row of the suggested fix: its text, its sign (nil for context) and its old and new line numbers.
    public struct FixRow: Hashable, Sendable {
        public enum Sign: String, Sendable { case add = "+", remove = "-" }
        public let text: String
        public let sign: Sign?
        public let oldNumber: Int?
        public let newNumber: Int?
    }

    /// A status the user set: it holds while the host's status is still `base`.
    public struct LocalStatus: Equatable, Sendable {
        public var base: HzFindingStatus?
        public var status: HzFindingStatus

        public init(base: HzFindingStatus?, status: HzFindingStatus) {
            self.base = base
            self.status = status
        }
    }

    /// The file name of a path.
    public static func baseName(_ path: String) -> String {
        path.split(separator: "/", omittingEmptySubsequences: false).last.map(String.init) ?? path
    }

    /// The extensions the web highlights (anything else is plain text).
    public static let languageExtensions: Set<String> = [
        "ts", "mts", "cts", "tsx", "js", "mjs", "jsx", "kt", "kts", "go", "rs", "py", "json", "sh", "bash", "zsh",
    ]

    /// The file's extension, lower-cased, when it names a highlighted language ("ts"); nil for plain text.
    public static func languageExtension(_ path: String) -> String? {
        let name = baseName(path)
        guard let dot = name.lastIndex(of: ".") else { return nil }
        let ext = name[name.index(after: dot)...].lowercased()
        return languageExtensions.contains(ext) ? ext : nil
    }

    /// The excerpt header's caps tag: the file's own extension ("ts"), shown only for a highlighted language.
    public static func languageTag(_ path: String) -> String? {
        guard languageExtension(path) != nil else { return nil }
        return baseName(path).split(separator: ".").last.map(String.init)
    }

    /// "43–45", or "43" for one line.
    public static func span(_ finding: HzFinding) -> String {
        if let end = finding.endLine, end != finding.line { return "\(finding.line)–\(end)" }
        return "\(finding.line)"
    }

    /// "Found by Reviewer · correctness".
    public static func found(_ finding: HzFinding) -> String {
        [finding.reviewer.map { "Found by \($0)" }, finding.category].compactMap { $0 }.filter { !$0.isEmpty }
            .joined(separator: " · ")
    }

    /// The excerpt's lines and the number of the first.
    public static func excerpt(_ finding: HzFinding) -> (start: Int, lines: [String]) {
        (finding.codeStart ?? finding.line, (finding.code ?? "").components(separatedBy: "\n"))
    }

    /// Whether excerpt line `number` is flagged.
    public static func isFlagged(_ number: Int, in finding: HzFinding) -> Bool {
        number >= finding.line && number <= (finding.endLine ?? finding.line)
    }

    /// The fix's rows, numbered from `fixStart` (else `codeStart`, else `line`) on both sides.
    public static func fixRows(_ finding: HzFinding) -> [FixRow] {
        var old = finding.fixStart ?? finding.codeStart ?? finding.line
        var new = old
        return finding.fix.map { raw in
            let first = raw.first
            let sign: FixRow.Sign? = first == "+" ? .add : first == "-" ? .remove : nil
            let text = sign != nil || first == " " ? String(raw.dropFirst()) : raw
            switch sign {
            case .add: defer { new += 1 }; return FixRow(text: text, sign: .add, oldNumber: nil, newNumber: new)
            case .remove: defer { old += 1 }; return FixRow(text: text, sign: .remove, oldNumber: old, newNumber: nil)
            case nil:
                defer { old += 1; new += 1 }
                return FixRow(text: text, sign: nil, oldNumber: old, newNumber: new)
            }
        }
    }

    /// The fixed code (context and added lines), as Copy puts it on the clipboard.
    public static func fixedText(_ rows: [FixRow]) -> String {
        rows.filter { $0.sign != .remove }.map(\.text).joined(separator: "\n")
    }

    /// A finding's status: the user's while the host's is unchanged, else the host's (default open).
    public static func status(of finding: HzFinding, local: [String: LocalStatus]) -> HzFindingStatus {
        if let mine = local[finding.id], mine.base == finding.status { return mine.status }
        return finding.status ?? .open
    }

    /// The finding open at first: the first unsettled one, else the first.
    public static func firstActive(_ findings: [HzFinding], local: [String: LocalStatus] = [:]) -> HzFinding? {
        findings.first { !status(of: $0, local: local).isSettled } ?? findings.first
    }

    /// The other findings card's title: "4 more findings in retry.ts" (the file only when they share one).
    public static func othersTitle(_ others: [HzFinding]) -> String {
        let files = Set(others.map { baseName($0.file) })
        let noun = others.count == 1 ? "finding" : "findings"
        return "\(others.count) more \(noun)" + (files.count == 1 ? " in \(files.first!)" : "")
    }

    /// A settled finding's note: its resolution, else "Dismissed" / "Resolved".
    public static func settledNote(_ finding: HzFinding, status: HzFindingStatus) -> String {
        finding.resolution ?? (status == .dismissed ? "Dismissed" : "Resolved")
    }
}
