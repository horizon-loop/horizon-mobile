import Foundation

// The data and rules the agent components (Question, ReviewFinding, Blueprint, DecisionCard) share between the phone
// kit (HorizonMobile) and the desktop kit (HorizonDesktop). Each kit re-exports these types under the same names and
// draws them at its own scale; the contract is the web's `a2ui/components/agent-components.md`.

/// One message in a Question's or a ReviewFinding's thread (web `ThreadReply`).
public struct HzThreadReply: Hashable, Sendable {
    public var id: String?
    /// Display name ("You", "Dana", "Reviewer"); its first letter is the avatar.
    public var author: String
    /// The message; `inline code` in backticks.
    public var text: String
    /// A muted note after the name: a role ("author") or a revision ("rev 2").
    public var meta: String?
    /// Written by the agent: the avatar is the AI gradient with a sparkle.
    public var agent: Bool

    public init(id: String? = nil, author: String, text: String, meta: String? = nil, agent: Bool = false) {
        self.id = id
        self.author = author
        self.text = text
        self.meta = meta
        self.agent = agent
    }

    /// The avatar's letter: the author's first character, upper-cased.
    public var initial: String {
        author.trimmingCharacters(in: .whitespaces).first.map { String($0).uppercased() } ?? ""
    }
}

/// Agent text with `inline code` spans (web `InlineText`): the text split into plain and code runs.
public enum HzInlineCode {
    public struct Run: Hashable, Sendable {
        public let text: String
        public let isCode: Bool
    }

    /// `text` split at backtick pairs: a run of at least one character between backticks is code (without the
    /// backticks); everything else, unmatched backticks included, is plain.
    public static func runs(_ text: String) -> [Run] {
        var runs: [Run] = []
        var plain = ""
        var rest = Substring(text)
        while let open = rest.firstIndex(of: "`") {
            let after = rest.index(after: open)
            guard let close = rest[after...].firstIndex(of: "`"), close > after else {
                plain += rest[...open]
                rest = rest[after...]
                continue
            }
            plain += rest[..<open]
            if !plain.isEmpty { runs.append(Run(text: plain, isCode: false)) }
            plain = ""
            runs.append(Run(text: String(rest[after..<close]), isCode: true))
            rest = rest[rest.index(after: close)...]
        }
        plain += rest
        if !plain.isEmpty { runs.append(Run(text: plain, isCode: false)) }
        return runs
    }
}

/// A reply the user sent that shows at once and stays until the host's thread value changes (web `echo`): the
/// replies are kept against the `base` they were added to.
public struct HzThreadEcho: Equatable, Sendable {
    public var base: [HzThreadReply]
    public var replies: [HzThreadReply]

    public init(base: [HzThreadReply], replies: [HzThreadReply] = []) {
        self.base = base
        self.replies = replies
    }

    /// The thread as shown: the host's replies, then the echoed ones while the host's value is still `base`.
    public static func shown(_ thread: [HzThreadReply], echo: HzThreadEcho?) -> [HzThreadReply] {
        guard let echo, echo.base == thread else { return thread }
        return thread + echo.replies
    }

    /// The echo after the user sends `text` against `thread`.
    public static func adding(_ text: String, to thread: [HzThreadReply], echo: HzThreadEcho?) -> HzThreadEcho {
        let kept = echo.flatMap { $0.base == thread ? $0.replies : nil } ?? []
        return HzThreadEcho(base: thread, replies: kept + [HzThreadReply(author: "You", text: text)])
    }
}
