package com.horizonloop.desktop

import androidx.compose.ui.graphics.Color
import com.horizonloop.desktop.tokens.HzDesktopColors

/** Web `SyntaxKind` (`lib/highlight.ts`) without `plain` (a token with no kind is plain text). */
enum class HzSyntax {
    Keyword, String, Number, Comment, Doc, Function, Type, Constant, Field, Annotation, Operator, Tag;

    /** The `syn-*` colour of this kind. */
    fun color(c: HzDesktopColors): Color = when (this) {
        Keyword -> c.synKeyword
        String -> c.synString
        Number -> c.synNumber
        Comment -> c.synComment
        Doc -> c.synDoc
        Function -> c.synFunction
        Type -> c.synType
        Constant -> c.synConstant
        Field -> c.synField
        Annotation -> c.synAnnotation
        Operator -> c.synOperator
        Tag -> c.synTag
    }
}

/** One classified run of code text (web `CodeToken`). */
data class HzCodeToken(val text: String, val kind: HzSyntax? = null)

/** A VCS change marker in the editor gutter. */
enum class HzVcsMarker { Added, Modified, Deleted }

/** A diff line's sign and tint. */
enum class HzDiff { Add, Remove }

/**
 * One line of code (web `CodeLine`): its [tokens], a gutter [marker], a [diff] tint, and a [ghost] suggestion drawn
 * after the text (italic, `fg-subtle`, with a "Tab to accept" chip).
 */
data class HzCodeLine(
    val tokens: List<HzCodeToken>,
    val marker: HzVcsMarker? = null,
    val diff: HzDiff? = null,
    val ghost: String? = null,
) {
    val text: String get() = tokens.joinToString("") { it.text }
}

/** Web `Language`. */
enum class HzCodeLanguage { Kotlin, TypeScript, Tsx, JavaScript, Python, Go, Rust, Json, Bash, Diff, Plain }

private class Grammar(
    val keywords: Set<String>,
    val constants: Set<String>,
    val comment: String,
    val string: String,
    val open: String,
    val doc: String? = null,
    val annotation: String? = null,
    val tag: Boolean = false,
    val variable: Boolean = false,
    val jsonKeys: Boolean = false,
)

private fun words(s: String) = s.split(" ").filter { it.isNotEmpty() }.toSet()

private const val SLASH_COMMENT = """//[^\n]*|/\*[\s\S]*?(?:\*/|$)"""
private const val SLASH_DOC = """/\*\*[\s\S]*?(?:\*/|$)"""
private const val DQ = """"(?:\\.|[^"\\\n])*""""
private const val SQ = """'(?:\\.|[^'\\\n])*'"""
private const val BT = """`(?:\\.|[^`\\])*`"""
private const val DQ_OPEN = """"(?:\\.|[^"\\\n])*"""
private const val SQ_OPEN = """'(?:\\.|[^'\\\n])*"""
private const val BT_OPEN = """`(?:\\.|[^`\\])*"""

private val TS_KEYWORDS = words(
    "import export from default const let var function return if else for while do switch case break continue new class extends implements interface type enum async await try catch finally throw typeof instanceof in of as public private protected readonly static abstract declare namespace void yield",
)
private val TS_CONSTANTS = words("true false null undefined this super NaN Infinity")

private val GRAMMARS: Map<HzCodeLanguage, Grammar> = mapOf(
    HzCodeLanguage.Kotlin to Grammar(
        keywords = words(
            "package import class interface object fun val var if else when for while do return break continue is in as try catch finally throw private public protected internal override open abstract sealed data enum companion const suspend inline init constructor typealias by where lateinit",
        ),
        constants = words("true false null this super it"),
        comment = SLASH_COMMENT, doc = SLASH_DOC,
        string = """""${'"'}[\s\S]*?(?:""${'"'}|$)|$DQ|$SQ""",
        open = "$DQ_OPEN|$SQ_OPEN",
        annotation = """@[A-Za-z_][\w.]*""",
    ),
    HzCodeLanguage.TypeScript to Grammar(
        TS_KEYWORDS, TS_CONSTANTS, SLASH_COMMENT, "$DQ|$SQ|$BT", "$DQ_OPEN|$SQ_OPEN|$BT_OPEN",
        doc = SLASH_DOC, annotation = """@[A-Za-z_][\w.]*""",
    ),
    HzCodeLanguage.Tsx to Grammar(
        TS_KEYWORDS, TS_CONSTANTS, SLASH_COMMENT, "$DQ|$SQ|$BT", "$DQ_OPEN|$SQ_OPEN|$BT_OPEN", doc = SLASH_DOC, tag = true,
    ),
    HzCodeLanguage.JavaScript to Grammar(
        words(
            "import export from default const let var function return if else for while do switch case break continue new class extends async await try catch finally throw typeof instanceof in of static yield void delete",
        ),
        TS_CONSTANTS, SLASH_COMMENT, "$DQ|$SQ|$BT", "$DQ_OPEN|$SQ_OPEN|$BT_OPEN", doc = SLASH_DOC,
    ),
    HzCodeLanguage.Python to Grammar(
        words(
            "def class return if elif else for while in not and or is import from as with try except finally raise pass break continue lambda yield async await global nonlocal del assert",
        ),
        words("True False None self cls"),
        comment = """#[^\n]*""",
        string = """""${'"'}[\s\S]*?(?:""${'"'}|$)|'''[\s\S]*?(?:'''|$)|$DQ|$SQ""",
        open = "$DQ_OPEN|$SQ_OPEN",
        annotation = """@[A-Za-z_][\w.]*""",
    ),
    HzCodeLanguage.Go to Grammar(
        words(
            "package import func return if else for range switch case default break continue go defer select chan map struct interface type var const fallthrough goto",
        ),
        words("true false nil iota"),
        SLASH_COMMENT, """$DQ|$BT|'(?:\\.|[^'\\\n])+'""", "$DQ_OPEN|$BT_OPEN|$SQ_OPEN", doc = SLASH_DOC,
    ),
    HzCodeLanguage.Rust to Grammar(
        words(
            "fn let mut const static struct enum impl trait pub use mod crate super match if else for while loop return break continue as in ref move async await unsafe where type dyn",
        ),
        words("true false None Some Ok Err self Self"),
        SLASH_COMMENT, DQ, DQ_OPEN,
        doc = """///[^\n]*|/\*\*[\s\S]*?(?:\*/|$)""",
        annotation = """#!?\[[^\]\n]*\]""",
    ),
    HzCodeLanguage.Json to Grammar(emptySet(), words("true false null"), """//[^\n]*""", DQ, DQ_OPEN, jsonKeys = true),
    HzCodeLanguage.Bash to Grammar(
        words("if then else elif fi for while until do done case esac in function return exit export local source echo cd set unset"),
        emptySet(),
        comment = """(?<![^\s;|&(])#[^\n]*""",
        string = "$DQ|$SQ",
        open = "$DQ_OPEN|$SQ_OPEN",
        variable = true,
    ),
)

private const val NUMBER = """0[xX][\da-fA-F_]+|0[bB][01_]+|\d[\d_]*(?:\.\d+)?(?:[eE][+-]?\d+)?[fFLuUdD]?"""
private const val OPERATOR = """[+\-*/%=<>!&|^~?:]+"""

private val compiled = HashMap<HzCodeLanguage, Regex>()

private fun regexFor(lang: HzCodeLanguage): Regex = synchronized(compiled) {
    compiled.getOrPut(lang) {
        val g = GRAMMARS.getValue(lang)
        val parts = buildList {
            g.doc?.let { add("(?<doc>$it)") }
            add("(?<comment>${g.comment})")
            add("(?<string>${g.string})")
            add("(?<open>${g.open})")
            g.annotation?.let { add("(?<annotation>$it)") }
            if (g.tag) add("""(?<tag></?[A-Za-z][\w.]*)""")
            if (g.variable) add("""(?<variable>\$\{[^}\n]*\}|\$\w+|\$[#?$!@*-])""")
            add("""(?<number>\b(?:$NUMBER))""")
            add("""(?<word>[A-Za-z_$][\w$]*)""")
            add("(?<op>$OPERATOR)")
            add("""(?<space>\s+)""")
            add("""(?<other>[\s\S])""")
        }
        Regex(parts.joinToString("|"))
    }
}

private val CONSTANT_CASE = Regex("^[A-Z][A-Z0-9_]+$")

private fun classify(word: String, g: Grammar, prev: Char?, next: Char?): HzSyntax? = when {
    word in g.keywords -> HzSyntax.Keyword
    word in g.constants || CONSTANT_CASE.matches(word) -> HzSyntax.Constant
    word[0].isUpperCase() && word[0] in 'A'..'Z' -> HzSyntax.Type
    next == '(' -> HzSyntax.Function
    prev == '.' -> HzSyntax.Field
    else -> null
}

private fun tokenize(code: String, lang: HzCodeLanguage): List<HzCodeToken> {
    val g = GRAMMARS.getValue(lang)
    val out = ArrayList<HzCodeToken>()
    var prev: Char? = null
    val afterColon = Regex("""^\s*:""")
    for (m in regexFor(lang).findAll(code)) {
        val text = m.value
        val gr = m.groups
        fun has(name: String) = runCatching { gr[name] }.getOrNull() != null
        val end = m.range.last + 1
        val kind: HzSyntax? = when {
            has("doc") -> HzSyntax.Doc
            has("comment") -> HzSyntax.Comment
            has("string") -> if (g.jsonKeys && afterColon.containsMatchIn(code.substring(end))) HzSyntax.Field else HzSyntax.String
            has("annotation") -> HzSyntax.Annotation
            has("tag") -> HzSyntax.Tag
            has("variable") -> HzSyntax.Constant
            has("number") -> HzSyntax.Number
            has("word") -> classify(text, g, prev, code.getOrNull(end))
            has("op") -> HzSyntax.Operator
            else -> null
        }
        if (!has("space")) prev = text.last()
        val last = out.lastOrNull()
        if (kind == null && last != null && last.kind == null) {
            out[out.lastIndex] = HzCodeToken(last.text + text)
        } else {
            out += HzCodeToken(text, kind)
        }
    }
    return out
}

private fun toLines(tokens: List<HzCodeToken>): List<HzCodeLine> {
    val lines = mutableListOf(mutableListOf<HzCodeToken>())
    for (t in tokens) {
        t.text.split("\n").forEachIndexed { i, piece ->
            if (i > 0) lines += mutableListOf<HzCodeToken>()
            if (piece.isNotEmpty()) lines.last() += HzCodeToken(piece, t.kind)
        }
    }
    return lines.map { HzCodeLine(it) }
}

/**
 * Tokenizes [code] into lines of classified tokens (web `highlight`, a small original tokenizer for demos and code
 * blocks, not a parser): one regex per language family classifies comments, strings, numbers, annotations and words.
 * Concatenating each line's token text, joined with newlines, gives back [code] exactly.
 */
fun hzHighlight(code: String, language: HzCodeLanguage): List<HzCodeLine> = when (language) {
    HzCodeLanguage.Plain -> code.split("\n").map { HzCodeLine(if (it.isEmpty()) emptyList() else listOf(HzCodeToken(it))) }
    HzCodeLanguage.Diff -> code.split("\n").map { text ->
        HzCodeLine(
            if (text.isEmpty()) emptyList() else listOf(HzCodeToken(text, if (text.startsWith("@@")) HzSyntax.Keyword else null)),
            diff = when {
                text.startsWith("+") && !text.startsWith("+++") -> HzDiff.Add
                text.startsWith("-") && !text.startsWith("---") -> HzDiff.Remove
                else -> null
            },
        )
    }
    else -> toLines(tokenize(code, language))
}
