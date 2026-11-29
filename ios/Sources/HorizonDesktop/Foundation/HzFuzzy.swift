#if os(macOS)
import Foundation

/// A fuzzy match of a query in a text (web `FuzzyMatch`): its score and the matched character spans.
public struct HzFuzzyMatch: Sendable, Equatable {
    public var score: Double
    /// Half-open spans of matched characters (offsets in `Character`s), in order, for highlighting.
    public var ranges: [Range<Int>]

    public init(score: Double, ranges: [Range<Int>]) {
        self.score = score
        self.ranges = ranges
    }
}

/// The library's fuzzy matcher (web `lib/fuzzy.ts`, used by SettingsLayout and CommandPalette).
public enum HzFuzzy {
    private static let wordStartBonus = 5.0
    private static let consecutiveBonus = 4.0
    private static let gapPenalty = 0.05
    private static let leadPenalty = 0.01

    private static func isAlnum(_ c: Character) -> Bool { c.isASCII && (c.isLetter || c.isNumber) }
    private static func isUpper(_ c: Character) -> Bool { c.lowercased() != String(c) }
    private static func isDigit(_ c: Character) -> Bool { c.isASCII && c.isNumber }
    private static func isLetter(_ c: Character) -> Bool { c.isASCII && c.isLetter }

    /// A word start: the first character, one after a separator, a lower-to-upper camel hump, a letter after a digit,
    /// or the last capital of an acronym run before a lowercase letter (the P in HTMLParser).
    static func isWordStart(_ text: [Character], _ i: Int) -> Bool {
        if i == 0 { return true }
        let prev = text[i - 1], c = text[i]
        if !isAlnum(prev) { return true }
        if isUpper(c) && !isUpper(prev) { return true }
        if isUpper(c) && isUpper(prev) && i >= 2 && isUpper(text[i - 2]) && i + 1 < text.count
            && text[i + 1].uppercased() != String(text[i + 1]) { return true }
        return isDigit(prev) && isLetter(c)
    }

    /// Case-insensitive subsequence match of `query` in `text`. Consecutive runs and word-start hits score up, gaps
    /// and late starts lightly down; the best alignment wins. After the first character a match may move into another
    /// word only on that word's first character ("rate" matches RateTable, not "Reformat Code"). Nil when none exists.
    public static func match(_ query: String, in text: String) -> HzFuzzyMatch? {
        let q = Array(query.lowercased())
        let original = Array(text)
        // One lowered character per text character, so offsets stay the text's.
        let t = original.map { $0.lowercased().first ?? $0 }
        let m = q.count, n = t.count
        if m == 0 { return HzFuzzyMatch(score: 0, ranges: []) }
        if m > n { return nil }

        let starts = (0..<n).map { isWordStart(original, $0) }
        var word = [Int](repeating: 0, count: n)
        for j in 0..<n { word[j] = (j > 0 ? word[j - 1] : -1) + (starts[j] ? 1 : 0) }

        var best = [[Double]](repeating: [Double](repeating: -.infinity, count: n), count: m)
        var from = [[Int]](repeating: [Int](repeating: -1, count: n), count: m)
        for i in 0..<m {
            for j in i..<n where t[j] == q[i] {
                let own = 1 + (starts[j] ? wordStartBonus : 0)
                if i == 0 { best[i][j] = own - leadPenalty * Double(j); continue }
                for k in (i - 1)..<j {
                    let prev = best[i - 1][k]
                    if prev == -.infinity { continue }
                    if word[k] != word[j] && !starts[j] { continue }
                    let s = prev + own + (k == j - 1 ? consecutiveBonus : -gapPenalty * Double(j - k - 1))
                    if s > best[i][j] { best[i][j] = s; from[i][j] = k }
                }
            }
        }
        var end = -1
        var score = -Double.infinity
        for j in 0..<n where best[m - 1][j] > score { score = best[m - 1][j]; end = j }
        if end < 0 { return nil }
        var idx: [Int] = []
        var j = end
        for i in stride(from: m - 1, through: 0, by: -1) { idx.insert(j, at: 0); j = from[i][j] }
        return HzFuzzyMatch(score: score, ranges: spans(idx))
    }

    private static func spans(_ idx: [Int]) -> [Range<Int>] {
        var ranges: [Range<Int>] = []
        for j in idx {
            if let last = ranges.last, last.upperBound == j { ranges[ranges.count - 1] = last.lowerBound..<(j + 1) }
            else { ranges.append(j..<(j + 1)) }
        }
        return ranges
    }
}
#endif
