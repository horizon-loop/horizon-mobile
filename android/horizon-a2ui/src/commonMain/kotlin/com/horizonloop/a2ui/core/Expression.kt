package com.horizonloop.a2ui.core

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// The `${...}` template language of `formatString`: literal text, data paths (`${/user/name}`, `${name}`) and
// renderer function calls (`${formatDate(value: ${/date}, format: 'yyyy')}`). Same grammar, limits and errors as the
// A2UI reference parsers (Python `expression_parser.py`, TypeScript `expression_parser.ts`). Lengths and positions
// count code points.

public const val MAX_TEMPLATE_LENGTH: Int = 10_000
public const val MAX_PARTS: Int = 1_000

/** Nesting limit for interpolations and call arguments; every reference engine uses 100. */
public const val MAX_DEPTH: Int = 100

/** One parsed part of a template, or one call argument. */
public sealed class Expr {
    /** Text, a quoted string, a number or a boolean (`null` parses to `""`). */
    public data class Literal(val value: JsonElement) : Expr()

    /** A JSON Pointer, absolute (`/a/b`) or relative to the data context (`name`). */
    public data class Path(val path: String) : Expr()

    /** A function call with named arguments, in written order. */
    public data class Call(val name: String, val args: List<Pair<String, Expr>>) : Expr()

    /** The reference parsers' JSON shape (`"text"`, `{path}`, `{call, args, returnType}`), for conformance tests. */
    public fun toJson(): JsonElement = when (this) {
        is Literal -> value
        is Path -> jsonObjectOf("path" to JsonPrimitive(path))
        is Call -> jsonObjectOf(
            "call" to JsonPrimitive(name),
            "args" to JsonObject(LinkedHashMap<String, JsonElement>().also { map ->
                for ((key, value) in args) map[key] = value.toJson()
            }),
            "returnType" to JsonPrimitive("any"),
        )
    }
}

/** Parses a template into parts; adjacent literal text is joined, empty text dropped. */
public fun parseTemplate(input: String): List<Expr> = parseParts(scalars(input), 0)

private fun error(message: String): A2uiError = A2uiError.expression(message)

private fun parseParts(input: IntArray, depth: Int): List<Expr> {
    if (depth > MAX_DEPTH) throw error("Max recursion depth reached in parse")
    if (input.size > MAX_TEMPLATE_LENGTH) {
        throw error("Expression template length (${input.size}) exceeds maximum limit ($MAX_TEMPLATE_LENGTH)")
    }
    val parts = mutableListOf<Expr>()
    val text = StringBuilder()
    val s = TemplateScanner(input)
    var count = 0
    while (!s.atEnd()) {
        count += 1
        if (count > MAX_PARTS) throw error("Expression parts count exceeds maximum limit ($MAX_PARTS)")
        if (s.startsWith("\${")) {
            s.pos += 2
            val content = s.interpolationContent()
            pushPart(parts, text, parseExpression(content, depth + 1))
        } else if (s.startsWith("\\\${")) {
            s.pos += 3
            text.append("\${")
        } else {
            while (!s.atEnd() && !s.startsWith("\${") && !s.startsWith("\\\${")) appendScalar(text, s.next())
        }
    }
    if (text.isNotEmpty()) parts.add(Expr.Literal(JsonPrimitive(text.toString())))
    return parts
}

private fun pushPart(parts: MutableList<Expr>, text: StringBuilder, part: Expr) {
    if (part is Expr.Literal && part.value.isString) {
        text.append(part.value.asString)
        return
    }
    if (text.isNotEmpty()) {
        parts.add(Expr.Literal(JsonPrimitive(text.toString())))
        text.clear()
    }
    parts.add(part)
}

private val EMPTY = Expr.Literal(JsonPrimitive(""))

private fun parseExpression(expr: IntArray, depth: Int): Expr {
    if (depth > MAX_DEPTH) throw error("Max recursion depth reached in parse")
    val trimmed = trim(expr)
    if (trimmed.isEmpty()) return EMPTY
    val s = TemplateScanner(trimmed)
    val result = expression(s, depth)
    if (!s.atEnd()) {
        throw error("Unexpected characters at end of expression: '${codePointText(s.input, s.pos)}'")
    }
    return result
}

private fun trim(chars: IntArray): IntArray {
    var start = 0
    while (start < chars.size && isWhiteSpace(chars[start])) start++
    var end = chars.size
    while (end > start && isWhiteSpace(chars[end - 1])) end--
    return chars.copyOfRange(start, end)
}

private fun expression(s: TemplateScanner, depth: Int): Expr {
    if (depth > MAX_DEPTH) throw error("Max recursion depth reached in parse")
    s.skipWhitespace()
    if (s.atEnd()) return EMPTY
    if (s.startsWith("\${")) {
        s.pos += 2
        val content = s.interpolationContent()
        return parseExpression(content, depth + 1)
    }
    if (s.peek(0) == '\''.code || s.peek(0) == '"'.code) return Expr.Literal(JsonPrimitive(s.stringLiteral()))
    if (s.atNumber()) return Expr.Literal(s.numberLiteral())
    if (s.keyword("true")) return Expr.Literal(JsonPrimitive(true))
    if (s.keyword("false")) return Expr.Literal(JsonPrimitive(false))
    if (s.keyword("null")) return EMPTY
    val token = s.pathOrIdentifier()
    s.skipWhitespace()
    if (s.peek(0) == '('.code) return functionCall(token, s, depth)
    if (token.startsWith('@')) throw error("Expected '(' after function name '$token'")
    if (token.isEmpty()) return EMPTY
    return Expr.Path(token)
}

private fun functionCall(name: String, s: TemplateScanner, depth: Int): Expr {
    s.pos += 1
    s.skipWhitespace()
    val args = mutableListOf<Pair<String, Expr>>()
    while (!s.atEnd() && s.peek(0) != ')'.code) {
        val start = s.pos
        while (!s.atEnd() && isXidContinue(s.peek(0))) s.pos += 1
        val arg = codePointText(s.input, start, s.pos)
        s.skipWhitespace()
        if (!s.eat(':'.code)) throw error("Expected ':' after argument name '$arg' in function '$name'")
        s.skipWhitespace()
        val value = expression(s, depth + 1)
        val slot = args.indexOfFirst { it.first == arg }
        if (slot >= 0) args[slot] = arg to value else args.add(arg to value)
        s.skipWhitespace()
        if (s.eat(','.code)) s.skipWhitespace()
    }
    if (!s.eat(')'.code)) throw error("Expected ')' after function arguments for '$name'")
    return Expr.Call(name, args)
}

private fun isAsciiDigit(c: Int): Boolean = c in '0'.code..'9'.code

private fun isAsciiAlphabetic(c: Int): Boolean = c in 'a'.code..'z'.code || c in 'A'.code..'Z'.code

private class TemplateScanner(val input: IntArray) {
    var pos = 0

    fun atEnd(): Boolean = pos >= input.size

    fun peek(offset: Int): Int = input.getOrElse(pos + offset) { 0 }

    fun next(): Int {
        val c = peek(0)
        pos += 1
        return c
    }

    fun eat(expected: Int): Boolean {
        val matched = !atEnd() && peek(0) == expected
        if (matched) pos += 1
        return matched
    }

    /** [text] is ASCII. */
    fun startsWith(text: String): Boolean = text.indices.all { input.getOrNull(pos + it) == text[it].code }

    fun keyword(keyword: String): Boolean {
        if (startsWith(keyword) && !isXidContinue(peek(keyword.length))) {
            pos += keyword.length
            return true
        }
        return false
    }

    fun skipWhitespace() {
        while (!atEnd() && isWhiteSpace(peek(0))) pos += 1
    }

    /** Everything up to the `}` closing the `${` just consumed; quoted strings may hold braces. */
    fun interpolationContent(): IntArray {
        val start = pos
        var balance = 1
        while (!atEnd() && balance > 0) {
            when (val c = next()) {
                '{'.code -> balance += 1
                '}'.code -> balance -= 1
                '\''.code, '"'.code -> while (!atEnd()) {
                    val d = next()
                    if (d == '\\'.code) pos += 1 else if (d == c) break
                }
            }
        }
        if (balance > 0) throw error("Unclosed interpolation: missing '}'")
        return input.copyOfRange(start, pos - 1)
    }

    fun stringLiteral(): String {
        val quote = next()
        val out = StringBuilder()
        while (!atEnd()) {
            val c = next()
            when {
                c == '\\'.code -> when (val escaped = next()) {
                    'n'.code -> out.append('\n')
                    't'.code -> out.append('\t')
                    'r'.code -> out.append('\r')
                    0 -> {}
                    else -> appendScalar(out, escaped)
                }
                c == quote -> break
                else -> appendScalar(out, c)
            }
        }
        return out.toString()
    }

    /** A digit, or `.` then a digit, optionally after one `+`/`-`. */
    fun atNumber(): Boolean {
        val offset = if (peek(0) == '-'.code || peek(0) == '+'.code) 1 else 0
        return isAsciiDigit(peek(offset)) || (peek(offset) == '.'.code && isAsciiDigit(peek(offset + 1)))
    }

    fun numberLiteral(): JsonPrimitive {
        val start = pos
        if (peek(0) == '-'.code || peek(0) == '+'.code) pos += 1
        while (!atEnd() && (isAsciiDigit(peek(0)) || peek(0) == '.'.code)) pos += 1
        if (peek(0) == 'e'.code || peek(0) == 'E'.code) {
            pos += 1
            if (peek(0) == '+'.code || peek(0) == '-'.code) pos += 1
            while (isAsciiDigit(peek(0))) pos += 1
        }
        val text = codePointText(input, start, pos)
        if (!validNumber(text)) throw error("Invalid number literal: '$text'")
        val float = text.toDoubleOrNull() ?: throw error("Invalid number literal: '$text'")
        if (float.isNaN() || float.isInfinite()) throw error("Number literal is out of range: '$text'")
        if ('.' !in text && 'e' !in text && 'E' !in text) {
            val digits = text.trimStart('+', '-').trimStart('0')
            val negative = text.startsWith('-')
            val magnitude = if (digits.isEmpty()) 0L else digits.toLongOrNull()
            if (magnitude != null) return JsonPrimitive(if (negative) -magnitude else magnitude)
        }
        return jsonNumber(float)
    }

    /** `@name` (ASCII) for system functions, else a run of XID_Continue characters, `/`, `.` and `-`. */
    fun pathOrIdentifier(): String {
        val start = pos
        if (peek(0) == '@'.code) {
            if (!(isAsciiAlphabetic(peek(1)) || peek(1) == '_'.code)) {
                throw error("Invalid identifier starting with '@' in expression")
            }
            pos += 1
            while (!atEnd() && (isAsciiAlphabetic(peek(0)) || isAsciiDigit(peek(0)) || peek(0) == '_'.code)) pos += 1
        } else {
            while (!atEnd() && (isXidContinue(peek(0)) || peek(0) == '/'.code || peek(0) == '.'.code || peek(0) == '-'.code)) {
                pos += 1
            }
        }
        return codePointText(input, start, pos)
    }
}

/** `^[+-]?(?:[0-9]+\.?[0-9]*|\.[0-9]+)(?:[eE][+-]?[0-9]+)?$` */
private fun validNumber(text: String): Boolean {
    val body = text.trimStart('+', '-')
    if (text.length - body.length > 1) return false
    var i = 0
    fun digitsFrom(at: Int): Int {
        var n = 0
        while (at + n < body.length && body[at + n] in '0'..'9') n++
        return n
    }
    val intDigits = digitsFrom(i)
    i += intDigits
    var fracDigits = 0
    if (body.getOrNull(i) == '.') {
        i += 1
        fracDigits = digitsFrom(i)
        i += fracDigits
    }
    if (intDigits == 0 && fracDigits == 0) return false
    if (body.getOrNull(i) == 'e' || body.getOrNull(i) == 'E') {
        i += 1
        if (body.getOrNull(i) == '+' || body.getOrNull(i) == '-') i += 1
        val expDigits = digitsFrom(i)
        if (expDigits == 0) return false
        i += expDigits
    }
    return i == body.length
}
