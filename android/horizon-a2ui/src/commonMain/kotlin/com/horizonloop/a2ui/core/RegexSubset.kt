// Ported from the A2UI project's reference regex subset (Apache-2.0, github.com/a2ui-project/a2ui).

// A2UI regex dialect: parser, static safety guard, and backtracking matcher.
//
// The dialect is a portable subset of ECMAScript `Pattern` syntax evaluated in Unicode (`u`) mode with no other
// flags. Matching runs over Unicode scalar values with search semantics, like `RegExp.prototype.test`.

package com.horizonloop.a2ui.core

/** Patterns longer than this many code points are rejected with `PATTERN_TOO_LONG`. */
public const val MAX_PATTERN_CODE_POINTS: Int = 256

/** Values longer than this many code points never match. */
public const val MAX_VALUE_CODE_POINTS: Int = 4096

private const val MAX_QUANTIFIER_BOUND: ULong = 65535uL
private const val MAX_CODE_POINT: Int = 0x10FFFF
private const val SURROGATE_START: Int = 0xD800
private const val SURROGATE_END: Int = 0xDFFF

internal const val UNSUPPORTED_SYNTAX: String = "UNSUPPORTED_SYNTAX"
internal const val PATTERN_TOO_LONG: String = "PATTERN_TOO_LONG"
internal const val NESTED_QUANTIFIER: String = "NESTED_QUANTIFIER"
internal const val OVERLAPPING_ALTERNATION: String = "OVERLAPPING_ALTERNATION"
internal const val ADJACENT_OVERLAP: String = "ADJACENT_OVERLAP"

/**
 * Rejection of a pattern by the parser or the static safety guard.
 *
 * [code] is one of `UNSUPPORTED_SYNTAX`, `PATTERN_TOO_LONG`, `NESTED_QUANTIFIER`, `OVERLAPPING_ALTERNATION`,
 * `ADJACENT_OVERLAP`; [message] always contains [code].
 */
public class RegexError(public val code: String, message: String) : Exception(message) {
    override val message: String get() = super.message!!
    override fun toString(): String = message

    internal companion object {
        fun of(code: String, detail: String): RegexError =
            RegexError(code, "Invalid or unsafe regex pattern ($code): $detail")
    }
}

/**
 * Parses and safety-checks [pattern], then tests [value] with search semantics.
 *
 * Pattern errors take precedence (thrown as [RegexError]); a value over [MAX_VALUE_CODE_POINTS] then yields false.
 */
public fun regexTest(pattern: String, value: String): Boolean = SubsetRegex(pattern).isMatch(value)

/** A parsed, safety-checked, and compiled A2UI regex pattern. Construction throws [RegexError]. */
public class SubsetRegex(pattern: String) {
    private val program: Array<Inst>
    private val registers: Int

    init {
        val tree = analyze(pattern)
        val compiler = Compiler()
        compiler.emit(tree)
        compiler.program.add(Inst.Match)
        program = compiler.program.toTypedArray()
        registers = compiler.registers
    }

    /** Returns whether the pattern matches anywhere in [value]; values over [MAX_VALUE_CODE_POINTS] never match. */
    public fun isMatch(value: String): Boolean {
        if (codePointCount(value) > MAX_VALUE_CODE_POINTS) return false
        val text = codePoints(value)
        val regs = IntArray(registers)
        val stack = ArrayList<Long>()
        for (start in 0..text.size) {
            if (run(0, start, text, regs, stack)) return true
        }
        return false
    }

    // Runs the program from `pc` at `pos` until `Match`; `stack` is scratch space left at its entry size on return.
    // Frames are packed Longs: Branch = (BRANCH_TAG | pc, pos), Restore = (reg, previous value).
    private fun run(startPc: Int, startPos: Int, text: IntArray, regs: IntArray, stack: ArrayList<Long>): Boolean {
        var pc = startPc
        var pos = startPos
        val base = stack.size
        while (true) {
            val ok = when (val inst = program[pc]) {
                is Inst.Char -> {
                    val hit = pos < text.size && rangesContain(inst.ranges, text[pos])
                    pos += 1
                    pc += 1
                    hit
                }
                is Inst.Assert -> {
                    pc += 1
                    when (inst.anchor) {
                        Anchor.Start -> pos == 0
                        Anchor.End -> pos == text.size
                        Anchor.WordBoundary -> isBoundary(text, pos)
                        Anchor.NotWordBoundary -> !isBoundary(text, pos)
                    }
                }
                is Inst.Split -> {
                    stack.add(branch(inst.second, pos))
                    pc = inst.first
                    true
                }
                is Inst.Jmp -> {
                    pc = inst.target
                    true
                }
                is Inst.Look -> {
                    val found = run(pc + 1, pos, text, regs, stack)
                    pc = inst.next
                    found != inst.negated
                }
                is Inst.RepeatInit -> {
                    setReg(regs, stack, inst.counter, 0)
                    pc += 1
                    true
                }
                is Inst.RepeatCheck -> {
                    val n = regs[inst.counter]
                    val max = inst.max
                    if (n < inst.min) {
                        pc += 1
                    } else if (max != null && n >= max) {
                        pc = inst.exit
                    } else if (inst.lazy) {
                        stack.add(branch(pc + 1, pos))
                        pc = inst.exit
                    } else {
                        stack.add(branch(inst.exit, pos))
                        pc += 1
                    }
                    true
                }
                is Inst.IterStart -> {
                    setReg(regs, stack, inst.mark, pos)
                    pc += 1
                    true
                }
                is Inst.IterEnd -> {
                    val n = regs[inst.counter]
                    if (n >= inst.min && pos == regs[inst.mark]) {
                        false
                    } else {
                        setReg(regs, stack, inst.counter, n + 1)
                        pc = inst.check
                        true
                    }
                }
                Inst.Match -> {
                    // Lookahead bodies are atomic: discard their remaining alternatives but keep register state.
                    while (stack.size > base) stack.removeAt(stack.size - 1)
                    return true
                }
            }
            if (ok) continue
            while (true) {
                if (stack.size == base) return false
                val frame = stack.removeAt(stack.size - 1)
                val hi = (frame ushr 32).toInt()
                val lo = frame.toInt()
                if (hi and BRANCH_TAG != 0) {
                    pc = hi and BRANCH_TAG.inv()
                    pos = lo
                    break
                }
                regs[hi] = lo
            }
        }
    }

    private companion object {
        const val BRANCH_TAG: Int = 1 shl 30

        fun branch(pc: Int, pos: Int): Long = ((pc or BRANCH_TAG).toLong() shl 32) or (pos.toLong() and 0xFFFFFFFFL)

        fun restore(reg: Int, value: Int): Long = (reg.toLong() shl 32) or (value.toLong() and 0xFFFFFFFFL)

        fun setReg(regs: IntArray, stack: ArrayList<Long>, reg: Int, value: Int) {
            stack.add(restore(reg, regs[reg]))
            regs[reg] = value
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Code points
// ---------------------------------------------------------------------------------------------------------------------

private fun codePointCount(s: String): Int {
    var count = 0
    var i = 0
    while (i < s.length) {
        val c = s[i]
        i += if (c.isHighSurrogate() && i + 1 < s.length && s[i + 1].isLowSurrogate()) 2 else 1
        count += 1
    }
    return count
}

/** Decodes UTF-16 into code points; unpaired surrogates are kept as their own value. */
private fun codePoints(s: String): IntArray {
    val out = IntArray(codePointCount(s))
    var i = 0
    var n = 0
    while (i < s.length) {
        val c = s[i]
        if (c.isHighSurrogate() && i + 1 < s.length && s[i + 1].isLowSurrogate()) {
            out[n++] = 0x10000 + ((c.code - 0xD800) shl 10) + (s[i + 1].code - 0xDC00)
            i += 2
        } else {
            out[n++] = c.code
            i += 1
        }
    }
    return out
}

// ---------------------------------------------------------------------------------------------------------------------
// Code-point ranges
// ---------------------------------------------------------------------------------------------------------------------

/** Closed inclusive code-point interval. */
internal data class CpRange(val start: Int, val end: Int)

private val DIGIT_RANGES = listOf(CpRange(0x30, 0x39))
private val WORD_RANGES = listOf(CpRange(0x30, 0x39), CpRange(0x41, 0x5A), CpRange(0x5F, 0x5F), CpRange(0x61, 0x7A))
private val SPACE_RANGES = listOf(
    CpRange(0x09, 0x0D),
    CpRange(0x20, 0x20),
    CpRange(0xA0, 0xA0),
    CpRange(0x1680, 0x1680),
    CpRange(0x2000, 0x200A),
    CpRange(0x2028, 0x2029),
    CpRange(0x202F, 0x202F),
    CpRange(0x205F, 0x205F),
    CpRange(0x3000, 0x3000),
    CpRange(0xFEFF, 0xFEFF),
)
private val LINE_TERMINATOR_RANGES = listOf(CpRange(0x0A, 0x0A), CpRange(0x0D, 0x0D), CpRange(0x2028, 0x2029))

private fun excludeSurrogates(r: CpRange, out: MutableList<CpRange>) {
    if (r.start > r.end) return
    if (r.end < SURROGATE_START || r.start > SURROGATE_END) {
        out.add(r)
        return
    }
    if (r.start < SURROGATE_START) out.add(CpRange(r.start, SURROGATE_START - 1))
    if (r.end > SURROGATE_END) out.add(CpRange(SURROGATE_END + 1, r.end))
}

/** Sorts, merges, and strips surrogates from intervals. */
internal fun normalizeRanges(ranges: List<CpRange>): List<CpRange> {
    val split = ArrayList<CpRange>(ranges.size)
    for (r in ranges) excludeSurrogates(r, split)
    split.sortWith(compareBy<CpRange>({ it.start }, { it.end }))
    val merged = ArrayList<CpRange>(split.size)
    for (curr in split) {
        val prev = merged.lastOrNull()
        if (prev != null && curr.start <= prev.end + 1) {
            merged[merged.size - 1] = CpRange(prev.start, maxOf(prev.end, curr.end))
        } else {
            merged.add(curr)
        }
    }
    return merged
}

/** Complement of [ranges] over all Unicode scalar values. */
internal fun complementRanges(ranges: List<CpRange>): List<CpRange> {
    val result = ArrayList<CpRange>()
    var cursor = 0
    for (r in normalizeRanges(ranges)) {
        if (r.start > cursor) excludeSurrogates(CpRange(cursor, r.start - 1), result)
        cursor = r.end + 1
    }
    if (cursor <= MAX_CODE_POINT) excludeSurrogates(CpRange(cursor, MAX_CODE_POINT), result)
    return result
}

/** Whether two normalized interval lists intersect. */
internal fun rangesOverlap(a: List<CpRange>, b: List<CpRange>): Boolean {
    var i = 0
    var j = 0
    while (i < a.size && j < b.size) {
        if (a[i].end < b[j].start) {
            i += 1
        } else if (b[j].end < a[i].start) {
            j += 1
        } else {
            return true
        }
    }
    return false
}

private fun rangesContain(ranges: List<CpRange>, cp: Int): Boolean {
    var lo = 0
    var hi = ranges.size
    while (lo < hi) {
        val mid = (lo + hi) ushr 1
        val r = ranges[mid]
        if (r.end < cp) {
            lo = mid + 1
        } else if (r.start > cp) {
            hi = mid
        } else {
            return true
        }
    }
    return false
}

// ---------------------------------------------------------------------------------------------------------------------
// Parser
// ---------------------------------------------------------------------------------------------------------------------

internal enum class Anchor { Start, End, WordBoundary, NotWordBoundary }

internal sealed class Node {
    object Empty : Node()
    class CharSet(val ranges: List<CpRange>) : Node()
    class Group(val child: Node) : Node()
    class Lookahead(val negated: Boolean, val child: Node) : Node()
    class AnchorNode(val anchor: Anchor) : Node()
    class Concat(val items: List<Node>) : Node()
    class Alt(val items: List<Node>) : Node()
    class Repeat(val child: Node, val min: Int, val max: Int?, val lazy: Boolean) : Node()
}

/** Parser failure carrying the human-readable detail (Rust `PResult` error). */
private class ParseFail(val detail: String) : Exception(detail)

private fun fail(detail: String): Nothing = throw ParseFail(detail)

private class Scanner(val cps: IntArray) {
    var pos = 0

    fun eof(): Boolean = pos >= cps.size

    fun peek(offset: Int): Int? = cps.getOrNull(pos + offset)

    fun next(): Int {
        val cp = peek(0) ?: fail("Unexpected end of pattern")
        pos += 1
        return cp
    }

    fun eat(cp: Char): Boolean {
        val hit = peek(0) == cp.code
        if (hit) pos += 1
        return hit
    }

    fun peekIs(offset: Int, cp: Char): Boolean = peek(offset) == cp.code
}

private sealed class Escape {
    class Single(val cp: Int) : Escape()
    class Ranges(val ranges: List<CpRange>) : Escape()
    class AnchorEscape(val anchor: Anchor) : Escape()
}

private fun isSyntaxChar(cp: Int): Boolean = cp < 0x80 && cp.toChar() in "^$\\.*+?()[]{}|/"

private fun classEscape(cp: Int): List<CpRange>? = when (cp) {
    'd'.code -> DIGIT_RANGES
    'D'.code -> complementRanges(DIGIT_RANGES)
    'w'.code -> WORD_RANGES
    'W'.code -> complementRanges(WORD_RANGES)
    's'.code -> SPACE_RANGES
    'S'.code -> complementRanges(SPACE_RANGES)
    else -> null
}

private fun controlEscape(cp: Int): Int? = when (cp) {
    't'.code -> 0x09
    'n'.code -> 0x0A
    'v'.code -> 0x0B
    'f'.code -> 0x0C
    'r'.code -> 0x0D
    else -> null
}

private fun hexDigit(cp: Int?): Int? = when (cp) {
    null -> null
    in '0'.code..'9'.code -> cp - '0'.code
    in 'a'.code..'f'.code -> cp - 'a'.code + 10
    in 'A'.code..'F'.code -> cp - 'A'.code + 10
    else -> null
}

private fun decimalDigit(cp: Int?): Int? = if (cp != null && cp in '0'.code..'9'.code) cp - '0'.code else null

private fun parseFixedHex(s: Scanner, digits: Int): Int {
    var value = 0
    repeat(digits) {
        val hv = hexDigit(s.peek(0)) ?: fail("Invalid hexadecimal escape")
        s.pos += 1
        value = (value shl 4) or hv
    }
    return value
}

private fun rejectIfSurrogate(cp: Int): Int {
    if (cp in SURROGATE_START..SURROGATE_END) fail("Surrogate code point escape is not supported")
    return cp
}

private fun parseBracedHex(s: Scanner): Int {
    var value = 0
    var count = 0
    while (true) {
        val c = s.peek(0) ?: break
        if (c == '}'.code) break
        val hv = hexDigit(c) ?: fail("Invalid braced Unicode escape")
        s.pos += 1
        value = value * 16 + hv
        count += 1
        if (value > MAX_CODE_POINT) fail("Unicode escape exceeds U+10FFFF")
    }
    if (count == 0 || !s.eat('}')) fail("Malformed braced Unicode escape")
    return rejectIfSurrogate(value)
}

private fun parseUnicodeEscape(s: Scanner): Int {
    if (!s.eat('{')) return rejectIfSurrogate(parseFixedHex(s, 4))
    return parseBracedHex(s)
}

private fun parseNumericOrHexEscape(s: Scanner, cp: Int): Int? = when {
    cp == '0'.code && decimalDigit(s.peek(0)) != null -> fail("Octal escape is not supported")
    cp == '0'.code -> 0
    cp in '1'.code..'9'.code -> fail("Backreference or octal escape is not supported")
    cp == 'x'.code -> parseFixedHex(s, 2)
    cp == 'u'.code -> parseUnicodeEscape(s)
    else -> null
}

private fun parseEscape(s: Scanner, inClass: Boolean): Escape {
    val cp = s.peek(0) ?: fail("Trailing backslash in pattern")
    s.pos += 1
    if (cp == 'b'.code) return if (inClass) Escape.Single(0x08) else Escape.AnchorEscape(Anchor.WordBoundary)
    if (cp == 'B'.code) {
        if (inClass) fail("\\B is not supported inside a character class")
        return Escape.AnchorEscape(Anchor.NotWordBoundary)
    }
    classEscape(cp)?.let { return Escape.Ranges(it) }
    controlEscape(cp)?.let { return Escape.Single(it) }
    parseNumericOrHexEscape(s, cp)?.let { return Escape.Single(it) }
    if (isSyntaxChar(cp) || (inClass && cp == '-'.code)) return Escape.Single(cp)
    fail("Unsupported escape sequence")
}

/** Parses one class atom: its single code point (if any) and its ranges. */
private fun parseClassAtom(s: Scanner): Pair<Int?, List<CpRange>> {
    if (s.peekIs(0, '\\')) {
        s.pos += 1
        return when (val e = parseEscape(s, true)) {
            is Escape.Single -> e.cp to listOf(CpRange(e.cp, e.cp))
            is Escape.Ranges -> null to e.ranges
            is Escape.AnchorEscape -> error("anchors are rejected inside classes")
        }
    }
    if (s.peekIs(0, '[')) fail("Nested character class is not supported")
    if (s.peekIs(0, '&') && s.peekIs(1, '&')) fail("Character class intersection is not supported")
    val lit = s.next()
    return lit to listOf(CpRange(lit, lit))
}

private fun parseClassItem(s: Scanner): List<CpRange> {
    val (firstSingle, firstRanges) = parseClassAtom(s)
    if (!s.peekIs(0, '-') || s.peekIs(1, ']')) return firstRanges
    s.pos += 1
    if (s.peekIs(0, '-')) fail("Character class subtraction is not supported")
    val (secondSingle, _) = parseClassAtom(s)
    if (firstSingle == null || secondSingle == null) fail("Character class escape cannot form a range")
    if (firstSingle > secondSingle) fail("Character class range out of order")
    return listOf(CpRange(firstSingle, secondSingle))
}

private fun parseClass(s: Scanner): Node {
    val negated = s.eat('^')
    val ranges = ArrayList<CpRange>()
    while (!s.eof() && !s.peekIs(0, ']')) ranges.addAll(parseClassItem(s))
    if (!s.eat(']')) fail("Unclosed character class")
    if (ranges.isEmpty()) fail("Empty character class")
    val normalized = normalizeRanges(ranges)
    return Node.CharSet(if (negated) complementRanges(normalized) else normalized)
}

private fun parseDecimalInt(s: Scanner): ULong? {
    var value: ULong? = null
    while (true) {
        val d = decimalDigit(s.peek(0)) ?: break
        s.pos += 1
        val v = value ?: 0uL
        val mul = if (v > ULong.MAX_VALUE / 10uL) ULong.MAX_VALUE else v * 10uL
        val add = d.toULong()
        value = if (mul > ULong.MAX_VALUE - add) ULong.MAX_VALUE else mul + add
    }
    return value
}

private const val MALFORMED = "Malformed brace quantifier"

private fun parseBracedBounds(s: Scanner): Pair<Int, Int?> {
    val minRaw = parseDecimalInt(s) ?: fail(MALFORMED)
    if (minRaw > MAX_QUANTIFIER_BOUND) fail("Quantifier lower bound $minRaw exceeds $MAX_QUANTIFIER_BOUND")
    val min = minRaw.toInt()
    if (s.eat('}')) return min to min
    if (!s.eat(',')) fail(MALFORMED)
    if (s.eat('}')) return min to null
    val maxRaw = parseDecimalInt(s)
    if (maxRaw == null || !s.eat('}')) fail(MALFORMED)
    if (maxRaw > MAX_QUANTIFIER_BOUND) fail("Quantifier upper bound $maxRaw exceeds $MAX_QUANTIFIER_BOUND")
    val max = maxRaw.toInt()
    if (max < min) fail("Quantifier minimum exceeds maximum")
    return min to max
}

private fun isQuantifierStart(cp: Int?): Boolean =
    cp == '*'.code || cp == '+'.code || cp == '?'.code || cp == '{'.code

private fun parseQuantifier(s: Scanner, child: Node): Node {
    val (min, max) = when (s.next()) {
        '*'.code -> 0 to null
        '+'.code -> 1 to null
        '?'.code -> 0 to 1
        else -> parseBracedBounds(s)
    }
    val lazy = s.eat('?')
    if (isQuantifierStart(s.peek(0))) fail("Possessive or chained quantifiers are not supported")
    return Node.Repeat(child, min, max, lazy)
}

private fun parseGroup(s: Scanner): Node {
    if (!s.eat('?')) {
        val body = parseDisjunction(s)
        if (!s.eat(')')) fail("Unclosed group")
        return Node.Group(body)
    }
    val modifier = s.peek(0)
    if (modifier != ':'.code && modifier != '='.code && modifier != '!'.code) fail("Unsupported group extension")
    s.pos += 1
    val body = parseDisjunction(s)
    if (!s.eat(')')) fail("Unclosed group")
    return if (modifier == ':'.code) Node.Group(body) else Node.Lookahead(modifier == '!'.code, body)
}

private fun parseAtom(s: Scanner): Node = when (val cp = s.next()) {
    '^'.code -> Node.AnchorNode(Anchor.Start)
    '$'.code -> Node.AnchorNode(Anchor.End)
    '.'.code -> Node.CharSet(complementRanges(LINE_TERMINATOR_RANGES))
    '['.code -> parseClass(s)
    '('.code -> parseGroup(s)
    '\\'.code -> when (val e = parseEscape(s, false)) {
        is Escape.AnchorEscape -> Node.AnchorNode(e.anchor)
        is Escape.Ranges -> Node.CharSet(e.ranges)
        is Escape.Single -> Node.CharSet(listOf(CpRange(e.cp, e.cp)))
    }
    '{'.code, '}'.code, ']'.code -> fail("Unescaped brace or bracket is not supported")
    '*'.code, '+'.code, '?'.code -> fail("Nothing to repeat")
    else -> Node.CharSet(listOf(CpRange(cp, cp)))
}

private fun parseTerm(s: Scanner): Node {
    val atom = parseAtom(s)
    if (!isQuantifierStart(s.peek(0))) return atom
    if (atom is Node.AnchorNode || atom is Node.Lookahead) fail("Quantifier on an assertion is not supported")
    return parseQuantifier(s, atom)
}

private fun parseAlternative(s: Scanner): Node {
    val items = ArrayList<Node>()
    while (!s.eof() && !s.peekIs(0, '|') && !s.peekIs(0, ')')) items.add(parseTerm(s))
    return when (items.size) {
        0 -> Node.Empty
        1 -> items[0]
        else -> Node.Concat(items)
    }
}

private fun parseDisjunction(s: Scanner): Node {
    val branches = arrayListOf(parseAlternative(s))
    while (s.eat('|')) branches.add(parseAlternative(s))
    return if (branches.size == 1) branches[0] else Node.Alt(branches)
}

/** Parses [pattern]; the failure carries the parser detail as its message. */
internal fun parseRegexSubset(pattern: String): Result<Node> = try {
    Result.success(parseTree(pattern))
} catch (e: ParseFail) {
    Result.failure(IllegalArgumentException(e.detail))
}

private fun parseTree(pattern: String): Node {
    val s = Scanner(codePoints(pattern))
    val tree = parseDisjunction(s)
    if (!s.eof()) fail("Unmatched closing parenthesis")
    return tree
}

// ---------------------------------------------------------------------------------------------------------------------
// Static safety analysis
// ---------------------------------------------------------------------------------------------------------------------

/** Strips outer group wrappers. */
internal fun unwrap(node: Node): Node {
    var curr = node
    while (curr is Node.Group) curr = curr.child
    return curr
}

private fun childrenOf(node: Node): List<Node> = when (node) {
    is Node.Group -> listOf(node.child)
    is Node.Lookahead -> listOf(node.child)
    is Node.Repeat -> listOf(node.child)
    is Node.Concat -> node.items
    is Node.Alt -> node.items
    Node.Empty, is Node.CharSet, is Node.AnchorNode -> emptyList()
}

/** Whether [node] can match the empty string. */
internal fun nullable(node: Node): Boolean = when (node) {
    Node.Empty, is Node.AnchorNode, is Node.Lookahead -> true
    is Node.CharSet -> false
    is Node.Repeat -> node.min == 0 || nullable(node.child)
    is Node.Alt -> node.items.any(::nullable)
    else -> childrenOf(node).all(::nullable)
}

/** Code points that can start a non-empty match of [node]. */
internal fun first(node: Node): List<CpRange> = when (node) {
    is Node.CharSet -> node.ranges
    is Node.Group -> first(node.child)
    is Node.Repeat -> if (node.max == 0) emptyList() else first(node.child)
    is Node.Alt -> normalizeRanges(node.items.flatMap(::first))
    is Node.Concat -> {
        val acc = ArrayList<CpRange>()
        for (item in node.items) {
            acc.addAll(first(item))
            if (!nullable(item)) break
        }
        normalizeRanges(acc)
    }
    Node.Empty, is Node.AnchorNode, is Node.Lookahead -> emptyList()
}

/** Union of all character sets consumed by [node] outside lookaheads. */
internal fun chars(node: Node): List<CpRange> {
    val children: List<Node> = when (node) {
        is Node.CharSet -> return node.ranges
        is Node.Group -> listOf(node.child)
        is Node.Repeat -> if (node.max == 0) emptyList() else listOf(node.child)
        is Node.Concat -> node.items
        is Node.Alt -> node.items
        Node.Empty, is Node.AnchorNode, is Node.Lookahead -> emptyList()
    }
    if (children.isEmpty()) return emptyList()
    return normalizeRanges(children.flatMap(::chars))
}

/** Whether [node] or any descendant is an unbounded quantifier. */
internal fun hasUnbounded(node: Node): Boolean =
    (node is Node.Repeat && node.max == null) || childrenOf(node).any(::hasUnbounded)

/** Rule 2: a quantifier with upper bound above 1 over a subexpression containing an unbounded quantifier. */
private fun hasNestedQuantifier(node: Node): Boolean {
    if (node is Node.Repeat && (node.max == null || node.max > 1) && hasUnbounded(node.child)) return true
    return childrenOf(node).any(::hasNestedQuantifier)
}

private fun branchesOverlap(branches: List<Node>): Boolean {
    val firstSets = branches.map { first(unwrap(it)) }
    for (i in firstSets.indices) {
        for (j in i + 1 until firstSets.size) {
            if (rangesOverlap(firstSets[i], firstSets[j])) return true
        }
    }
    return false
}

/** Rule 3: an unbounded quantifier over an alternation whose branches share a first character. */
private fun hasOverlappingAlternation(node: Node): Boolean {
    if (node is Node.Repeat && node.max == null) {
        val inner = unwrap(node.child)
        if (inner is Node.Alt && branchesOverlap(inner.items)) return true
    }
    return childrenOf(node).any(::hasOverlappingAlternation)
}

private fun followsWithOverlappingUnbounded(xChars: List<CpRange>, items: List<Node>, from: Int): Boolean {
    for (k in from until items.size) {
        val item = items[k]
        val u = unwrap(item)
        if (u is Node.Repeat && u.max == null && rangesOverlap(xChars, chars(u.child))) return true
        if (!nullable(item)) break
    }
    return false
}

private fun concatHasAdjacentOverlap(items: List<Node>): Boolean = items.indices.any { i ->
    val u = unwrap(items[i])
    u is Node.Repeat && u.max == null && followsWithOverlappingUnbounded(chars(u.child), items, i + 1)
}

/** Rule 4: overlapping unbounded atoms adjacent in a concatenation, separated only by nullable items. */
private fun hasAdjacentOverlap(node: Node): Boolean {
    if (node is Node.Concat && concatHasAdjacentOverlap(node.items)) return true
    return childrenOf(node).any(::hasAdjacentOverlap)
}

/** Applies safety rules 2-4 to a parsed tree, returning the first rejection code. */
internal fun checkRegexSafety(tree: Node): String? = when {
    hasNestedQuantifier(tree) -> NESTED_QUANTIFIER
    hasOverlappingAlternation(tree) -> OVERLAPPING_ALTERNATION
    hasAdjacentOverlap(tree) -> ADJACENT_OVERLAP
    else -> null
}

/** Length check, parse, then safety check. */
private fun analyze(pattern: String): Node {
    if (codePointCount(pattern) > MAX_PATTERN_CODE_POINTS) {
        throw RegexError.of(
            PATTERN_TOO_LONG,
            "Pattern exceeds maximum length of $MAX_PATTERN_CODE_POINTS code points",
        )
    }
    val tree = try {
        parseTree(pattern)
    } catch (e: ParseFail) {
        throw RegexError.of(UNSUPPORTED_SYNTAX, e.detail)
    }
    checkRegexSafety(tree)?.let { throw RegexError.of(it, "Unsafe regex pattern ($it)") }
    return tree
}

// ---------------------------------------------------------------------------------------------------------------------
// Backtracking matcher program
// ---------------------------------------------------------------------------------------------------------------------

private sealed class Inst {
    /** Consumes one code point from the set. */
    class Char(val ranges: List<CpRange>) : Inst()
    class Assert(val anchor: Anchor) : Inst()

    /** Tries [first], backtracking to [second]. */
    class Split(val first: Int, val second: Int) : Inst()
    class Jmp(val target: Int) : Inst()

    /** Atomically runs the body at `pc + 1` (terminated by [Match]), then continues at [next]. */
    class Look(val negated: Boolean, val next: Int) : Inst()

    /** Resets a repeat's iteration counter. */
    class RepeatInit(val counter: Int) : Inst()

    /** Decides between another iteration (`pc + 1`) and [exit]. */
    class RepeatCheck(val counter: Int, val min: Int, val max: Int?, val lazy: Boolean, val exit: Int) : Inst()

    /** Records the iteration start position. */
    class IterStart(val mark: Int) : Inst()

    /** Rejects empty iterations past [min], bumps the counter, and loops back to [check]. */
    class IterEnd(val counter: Int, val mark: Int, val min: Int, val check: Int) : Inst()
    object Match : Inst()
}

private class Compiler {
    val program = ArrayList<Inst>()
    var registers = 0

    fun push(inst: Inst): Int {
        program.add(inst)
        return program.size - 1
    }

    fun emit(node: Node) {
        when (node) {
            Node.Empty -> {}
            is Node.CharSet -> push(Inst.Char(node.ranges))
            is Node.AnchorNode -> push(Inst.Assert(node.anchor))
            is Node.Group -> emit(node.child)
            is Node.Concat -> node.items.forEach(::emit)
            is Node.Lookahead -> {
                val look = push(Inst.Match)
                emit(node.child)
                push(Inst.Match)
                program[look] = Inst.Look(node.negated, program.size)
            }
            is Node.Alt -> {
                val jumps = ArrayList<Int>(node.items.size)
                for ((i, branch) in node.items.withIndex()) {
                    if (i + 1 == node.items.size) {
                        emit(branch)
                        break
                    }
                    val split = push(Inst.Match)
                    emit(branch)
                    jumps.add(push(Inst.Match))
                    program[split] = Inst.Split(split + 1, program.size)
                }
                val end = program.size
                for (jump in jumps) program[jump] = Inst.Jmp(end)
            }
            is Node.Repeat -> {
                val counter = registers
                val mark = registers + 1
                registers += 2
                push(Inst.RepeatInit(counter))
                val check = push(Inst.Match)
                push(Inst.IterStart(mark))
                emit(node.child)
                push(Inst.IterEnd(counter, mark, node.min, check))
                program[check] = Inst.RepeatCheck(counter, node.min, node.max, node.lazy, program.size)
            }
        }
    }
}

private fun isWordAt(text: IntArray, pos: Int): Boolean {
    if (pos < 0 || pos >= text.size) return false
    val c = text[pos]
    return c in 0x30..0x39 || c in 0x41..0x5A || c in 0x61..0x7A || c == 0x5F
}

/** ASCII word boundary between `pos - 1` and `pos`. */
private fun isBoundary(text: IntArray, pos: Int): Boolean = (pos > 0 && isWordAt(text, pos - 1)) != isWordAt(text, pos)
