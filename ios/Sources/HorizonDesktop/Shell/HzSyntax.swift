#if os(macOS)
import Foundation
import SwiftUI

/// What a code token is (web `SyntaxKind`); each kind has a `syn-*` colour.
public enum HzSyntaxKind: String, Sendable, CaseIterable {
    case plain, keyword, string, number, comment, doc, function, type, constant, field, annotation, `operator`, tag

    public func color(_ c: HzDesktopColors) -> Color {
        switch self {
        case .plain: return c.fg
        case .keyword: return c.synKeyword
        case .string: return c.synString
        case .number: return c.synNumber
        case .comment: return c.synComment
        case .doc: return c.synDoc
        case .function: return c.synFunction
        case .type: return c.synType
        case .constant: return c.synConstant
        case .field: return c.synField
        case .annotation: return c.synAnnotation
        case .operator: return c.synOperator
        case .tag: return c.synTag
        }
    }
}

/// A run of code text of one kind (web `CodeToken`).
public struct HzCodeToken: Sendable, Equatable {
    public var text: String
    public var kind: HzSyntaxKind

    public init(_ text: String, _ kind: HzSyntaxKind = .plain) {
        self.text = text
        self.kind = kind
    }
}

/// One line of code with its decorations (web `CodeLine`): a VCS marker in the gutter, a diff background, and a ghost
/// suggestion after the text.
public struct HzCodeLine: Sendable, Equatable {
    public enum Marker: String, Sendable { case added, modified, deleted }
    public enum Diff: String, Sendable { case add, remove }

    public var tokens: [HzCodeToken]
    public var marker: Marker?
    public var diff: Diff?
    public var ghost: String?

    public init(_ tokens: [HzCodeToken], marker: Marker? = nil, diff: Diff? = nil, ghost: String? = nil) {
        self.tokens = tokens
        self.marker = marker
        self.diff = diff
        self.ghost = ghost
    }

    /// The line's text.
    public var text: String { tokens.map(\.text).joined() }
}

/// The languages `HzSyntax` tokenizes (the web's `highlight` grammars; the raw values are the web's language names).
public enum HzCodeLanguage: String, Sendable, CaseIterable {
    case kotlin, typescript, tsx, javascript, python, go, rust, json, bash, diff, plain

    /// The grammar for a file name's extension (web `EXT_LANGUAGE`); anything unknown is plain.
    public static func of(fileName: String) -> HzCodeLanguage {
        switch fileName.split(separator: ".").last.map({ $0.lowercased() }) ?? "" {
        case "kt", "kts": return .kotlin
        case "ts", "mts", "cts": return .typescript
        case "tsx": return .tsx
        case "js", "mjs", "jsx": return .javascript
        case "go": return .go
        case "rs": return .rust
        case "py": return .python
        case "json": return .json
        case "sh", "bash", "zsh": return .bash
        default: return .plain
        }
    }

    /// A Markdown fence or code block language name (web `toLanguage`: `kt`, `ts`, `sh`, … and the full names);
    /// anything unknown is plain.
    public static func named(_ name: String) -> HzCodeLanguage {
        switch name.lowercased() {
        case "kotlin", "kt": return .kotlin
        case "typescript", "ts": return .typescript
        case "tsx", "jsx": return .tsx
        case "javascript", "js": return .javascript
        case "python", "py": return .python
        case "go": return .go
        case "rust", "rs": return .rust
        case "json": return .json
        case "bash", "sh", "shell", "zsh": return .bash
        case "diff": return .diff
        default: return .plain
        }
    }
}

/// A small tokenizer for demos and code blocks (web `highlight`): one regular expression per language classifies
/// comments, strings, numbers, annotations and words; it is not a parser. Every character lands in exactly one token,
/// so joining a result's lines with newlines gives the input back.
public enum HzSyntax {
    public static func highlight(_ code: String, language: HzCodeLanguage) -> [HzCodeLine] {
        switch language {
        case .plain:
            return code.components(separatedBy: "\n").map { HzCodeLine($0.isEmpty ? [] : [HzCodeToken($0)]) }
        case .diff:
            return code.components(separatedBy: "\n").map { text in
                var line = HzCodeLine(text.isEmpty ? [] : [HzCodeToken(text, text.hasPrefix("@@") ? .keyword : .plain)])
                if text.hasPrefix("+") && !text.hasPrefix("+++") { line.diff = .add }
                if text.hasPrefix("-") && !text.hasPrefix("---") { line.diff = .remove }
                return line
            }
        default:
            return lines(tokenize(code, grammar(language)))
        }
    }

    // MARK: Grammars

    private struct Grammar {
        let keywords: Set<String>
        let constants: Set<String>
        let regex: NSRegularExpression
        let jsonKeys: Bool
        /// The named groups the expression has (asking a match for a missing name raises).
        let groups: Set<String>

        init(keywords: String, constants: String, comment: String, string: String, open: String,
             doc: String? = nil, annotation: String? = nil, tag: Bool = false, variable: Bool = false,
             jsonKeys: Bool = false) {
            self.keywords = Set(keywords.split(separator: " ").map(String.init))
            self.constants = Set(constants.split(separator: " ").map(String.init))
            self.jsonKeys = jsonKeys
            var parts: [(String, String)] = []
            if let doc { parts.append(("doc", doc)) }
            parts.append(("comment", comment))
            parts.append(("string", string))
            parts.append(("open", open))
            if let annotation { parts.append(("annotation", annotation)) }
            if tag { parts.append(("tag", #"</?[A-Za-z][\w.]*"#)) }
            if variable { parts.append(("variable", #"\$\{[^}\n]*\}|\$\w+|\$[#?$!@*-]"#)) }
            parts.append(("number", "\\b(?:\(HzSyntax.number))"))
            parts.append(("word", #"[A-Za-z_$][\w$]*"#))
            parts.append(("op", #"[+\-*/%=<>!&|^~?:]+"#))
            parts.append(("space", #"\s+"#))
            parts.append(("other", #"[\s\S]"#))
            groups = Set(parts.map(\.0))
            // swiftlint:disable:next force_try
            regex = try! NSRegularExpression(pattern: parts.map { "(?<\($0.0)>\($0.1))" }.joined(separator: "|"))
        }
    }

    private static let dq = #""(?:\\.|[^"\\\n])*""#
    private static let sq = #"'(?:\\.|[^'\\\n])*'"#
    private static let bt = #"`(?:\\.|[^`\\])*`"#
    private static let dqOpen = #""(?:\\.|[^"\\\n])*"#
    private static let sqOpen = #"'(?:\\.|[^'\\\n])*"#
    private static let btOpen = #"`(?:\\.|[^`\\])*"#
    private static let slashComment = #"\/\/[^\n]*|\/\*[\s\S]*?(?:\*\/|$)"#
    private static let slashDoc = #"\/\*\*[\s\S]*?(?:\*\/|$)"#
    private static let atAnnotation = #"@[A-Za-z_][\w.]*"#
    private static let number = #"0[xX][\da-fA-F_]+|0[bB][01_]+|\d[\d_]*(?:\.\d+)?(?:[eE][+-]?\d+)?[fFLuUdD]?"#

    private static let tsKeywords = "import export from default const let var function return if else for while do "
        + "switch case break continue new class extends implements interface type enum async await try catch finally "
        + "throw typeof instanceof in of as public private protected readonly static abstract declare namespace void "
        + "yield"
    private static let tsConstants = "true false null undefined this super NaN Infinity"

    private static let kotlin = Grammar(
        keywords: "package import class interface object fun val var if else when for while do return break "
            + "continue is in as try catch finally throw private public protected internal override open abstract "
            + "sealed data enum companion const suspend inline init constructor typealias by where lateinit",
        constants: "true false null this super it", comment: slashComment,
        string: #""""[\s\S]*?(?:"""|$)|"# + dq + "|" + sq, open: dqOpen + "|" + sqOpen, doc: slashDoc,
        annotation: atAnnotation)

    private static let typescript = Grammar(
        keywords: tsKeywords, constants: tsConstants, comment: slashComment, string: [dq, sq, bt].joined(separator: "|"),
        open: [dqOpen, sqOpen, btOpen].joined(separator: "|"), doc: slashDoc, annotation: atAnnotation)

    private static let tsx = Grammar(
        keywords: tsKeywords, constants: tsConstants, comment: slashComment, string: [dq, sq, bt].joined(separator: "|"),
        open: [dqOpen, sqOpen, btOpen].joined(separator: "|"), doc: slashDoc, tag: true)

    private static let javascript = Grammar(
        keywords: "import export from default const let var function return if else for while do switch case break "
            + "continue new class extends async await try catch finally throw typeof instanceof in of static yield "
            + "void delete",
        constants: tsConstants, comment: slashComment, string: [dq, sq, bt].joined(separator: "|"),
        open: [dqOpen, sqOpen, btOpen].joined(separator: "|"), doc: slashDoc)

    private static let python = Grammar(
        keywords: "def class return if elif else for while in not and or is import from as with try except finally "
            + "raise pass break continue lambda yield async await global nonlocal del assert",
        constants: "True False None self cls", comment: #"#[^\n]*"#,
        string: #""""[\s\S]*?(?:"""|$)|'''[\s\S]*?(?:'''|$)|"# + dq + "|" + sq, open: dqOpen + "|" + sqOpen,
        annotation: atAnnotation)

    private static let go = Grammar(
        keywords: "package import func return if else for range switch case default break continue go defer select "
            + "chan map struct interface type var const fallthrough goto",
        constants: "true false nil iota", comment: slashComment, string: dq + "|" + bt + "|" + #"'(?:\\.|[^'\\\n])+'"#,
        open: [dqOpen, btOpen, sqOpen].joined(separator: "|"), doc: slashDoc)

    private static let rust = Grammar(
        keywords: "fn let mut const static struct enum impl trait pub use mod crate super match if else for while loop "
            + "return break continue as in ref move async await unsafe where type dyn",
        constants: "true false None Some Ok Err self Self", comment: slashComment, string: dq, open: dqOpen,
        doc: #"\/\/\/[^\n]*|\/\*\*[\s\S]*?(?:\*\/|$)"#, annotation: #"#!?\[[^\]\n]*\]"#)

    private static let json = Grammar(
        keywords: "", constants: "true false null", comment: #"\/\/[^\n]*"#, string: dq, open: dqOpen, jsonKeys: true)

    private static let bash = Grammar(
        keywords: "if then else elif fi for while until do done case esac in function return exit export local "
            + "source echo cd set unset",
        constants: "", comment: #"(?<![^\s;|&(])#[^\n]*"#, string: dq + "|" + sq, open: dqOpen + "|" + sqOpen,
        variable: true)

    private static func grammar(_ language: HzCodeLanguage) -> Grammar {
        switch language {
        case .json: return json
        case .typescript: return typescript
        case .tsx: return tsx
        case .javascript: return javascript
        case .python: return python
        case .go: return go
        case .rust: return rust
        case .bash: return bash
        default: return kotlin
        }
    }

    private static func classify(_ word: String, _ g: Grammar, previous: Character?, next: Character?) -> HzSyntaxKind {
        if g.keywords.contains(word) { return .keyword }
        if g.constants.contains(word) || word.range(of: #"^[A-Z][A-Z0-9_]+$"#, options: .regularExpression) != nil {
            return .constant
        }
        if word.first?.isUppercase == true && word.first?.isASCII == true { return .type }
        if next == "(" { return .function }
        if previous == "." { return .field }
        return .plain
    }

    private static func tokenize(_ code: String, _ g: Grammar) -> [HzCodeToken] {
        let ns = code as NSString
        var out: [HzCodeToken] = []
        var previous: Character?
        for match in g.regex.matches(in: code, range: NSRange(location: 0, length: ns.length)) {
            let text = ns.substring(with: match.range)
            func has(_ name: String) -> Bool {
                g.groups.contains(name) && match.range(withName: name).location != NSNotFound
            }
            let end = match.range.location + match.range.length
            var kind: HzSyntaxKind = .plain
            if has("doc") {
                kind = .doc
            } else if has("comment") {
                kind = .comment
            } else if has("string") {
                let rest = ns.substring(from: end)
                kind = g.jsonKeys && rest.range(of: #"^\s*:"#, options: .regularExpression) != nil ? .field : .string
            } else if has("annotation") {
                kind = .annotation
            } else if has("tag") {
                kind = .tag
            } else if has("variable") {
                kind = .constant
            } else if has("number") {
                kind = .number
            } else if has("word") {
                let next = end < ns.length ? Character(ns.substring(with: NSRange(location: end, length: 1))) : nil
                kind = classify(text, g, previous: previous, next: next)
            } else if has("op") {
                kind = .operator
            }
            if !has("space"), let last = text.last { previous = last }
            if kind == .plain, let last = out.last, last.kind == .plain {
                out[out.count - 1].text += text
            } else {
                out.append(HzCodeToken(text, kind))
            }
        }
        return out
    }

    /// Splits tokens at newlines so each belongs to one line; empty pieces are dropped.
    private static func lines(_ tokens: [HzCodeToken]) -> [HzCodeLine] {
        var lines = [HzCodeLine([])]
        for token in tokens {
            for (index, piece) in token.text.components(separatedBy: "\n").enumerated() {
                if index > 0 { lines.append(HzCodeLine([])) }
                if !piece.isEmpty { lines[lines.count - 1].tokens.append(HzCodeToken(piece, token.kind)) }
            }
        }
        return lines
    }
}

/// The web's demo source and decorations (`DEMO_CODE`, `DEMO_CODE_LINES`, `DEMO_EDITOR_STATE`).
public enum HzCodeDemo {
    public static let code = """
    @Service
    class InvoiceService(
        private val rates: RateTable,
        private val ledger: Ledger,
    ) {

        /** Converts and posts a single line item. */
        fun post(item: LineItem, currency: String): Receipt {
            val rate = rates.lookup(currency)
                ?: error("no rate for $currency")
            val amount = item.minor * rate.factor
            return ledger.record(amount, currency)
        }

        companion object {
            // hard ceiling, see billing RFC-114
            const val MAX_MINOR = 50_000_00
        }
    }
    """

    /// The demo file with VCS markers on lines 8–10 and a ghost suggestion on its own line 12.
    public static let lines: [HzCodeLine] = {
        var lines = HzSyntax.highlight(code, language: .kotlin)
        lines[7].marker = .modified
        lines[8].marker = .modified
        lines[9].marker = .added
        lines.insert(HzCodeLine([], ghost: "        require(amount <= MAX_MINOR)"), at: 11)
        return lines
    }()

    public static let caretLine = 11
    public static let breakpoints: Set<Int> = [8]
}
#endif
