package com.horizonloop.a2ui.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.abs

// Renderer-side functions: the Basic Catalog's validators, formatters and logic, plus any the host registers.
// `formatString`, `openUrl` and `@index` need the evaluator and live in Eval.kt.

/** What a function sees besides its arguments. */
public class CallContext(
    public val surfaceId: String,
    /** The surface's data model. */
    public val data: JsonElement,
    public val scope: Scope,
    public val mode: Mode,
    internal val effects: MutableList<Effect>?,
) {
    /**
     * Writes [value] at [path] (relative to the call's scope) once the action finishes. Only actions may write;
     * elsewhere this is an expression error.
     */
    public fun write(path: String, value: JsonElement) {
        val effects = effects?.takeIf { mode == Mode.Action }
            ?: throw A2uiError.expression("Only actions may write to the data model")
        effects.add(Effect.Write(surfaceId, resolvePath(scope.path, path), value))
    }
}

/** A renderer function over resolved arguments. */
public typealias FunctionImpl = (args: JsonObject, context: CallContext) -> JsonElement

/** Names the evaluator implements itself. */
public val CONTEXT_FUNCTIONS: List<String> = listOf("formatString", "openUrl")

/**
 * The functions this renderer can execute, by name. A call runs here only when the catalog it resolves to declares
 * the name; otherwise it is routed to the agent (`callAgentFunction`). A new instance holds the Basic Catalog's
 * functions.
 */
public class Functions private constructor(
    private val byName: HashMap<String, FunctionImpl>,
    private val templates: HashSet<String>,
) {
    public constructor() : this(HashMap(), hashSetOf("formatString")) {
        val basic: List<Pair<String, (JsonObject) -> JsonElement>> = listOf(
            "required" to ::required,
            "regex" to ::regex,
            "length" to ::length,
            "numeric" to ::numeric,
            "email" to ::email,
            "formatNumber" to ::formatNumber,
            "formatCurrency" to ::formatCurrency,
            "formatDate" to ::formatDate,
            "pluralize" to ::pluralize,
            "and" to ::allOf,
            "or" to ::anyOf,
            "not" to ::negation,
        )
        for ((name, function) in basic) register(name) { args, _ -> function(args) }
    }

    /**
     * Adds or replaces a renderer function (a host capability such as `getScreenResolution`, or a local action that
     * writes to the data model through [CallContext.write]). The catalog must declare it for calls to run it.
     */
    public fun register(name: String, function: FunctionImpl) {
        byName[name] = function
    }

    public fun get(name: String): FunctionImpl? = byName[name]

    /**
     * Makes [name] a template function like `formatString`: the evaluator formats its `value` argument (a template
     * with `${...}` expressions, whose calls inherit the function's catalog) into the result, and the calls in the
     * template are checked like nested calls when the agent calls it (`callRendererFunction`).
     */
    public fun registerTemplate(name: String) {
        templates += name
    }

    /** Whether [name] is a template function ([registerTemplate]; `formatString` always is). */
    public fun isTemplate(name: String): Boolean = name in templates

    /** Whether [name] runs on the renderer (a registered function or one the evaluator implements). */
    public fun has(name: String): Boolean = name in byName || name in CONTEXT_FUNCTIONS || name in templates

    /** An independent copy (Rust's `Clone`). */
    public fun copy(): Functions = Functions(HashMap(byName), HashSet(templates))
}

/**
 * `DynamicBoolean` coercion: booleans as is, a `ValidationResult` by `valid`, `"true"`/`"false"` in any case,
 * numbers other than 0; everything else is false.
 */
public fun toBool(value: JsonElement?): Boolean = when {
    value.isBoolean -> value.asBoolean!!
    value is JsonObject -> value["valid"].asBoolean ?: false
    value.isString -> asciiEqualsIgnoreCase(value.asString!!, "true")
    value.isNumber -> value.asDouble.let { it != null && it != 0.0 }
    else -> false
}

/** Interpolation text: `null` → empty, objects and arrays as compact JSON, numbers in their shortest form. */
public fun toText(value: JsonElement?): String = when {
    value.isNull -> ""
    value.isString -> value.asString!!
    value.isBoolean -> value.asBoolean.toString()
    value.isNumber -> numberText((value as JsonPrimitive).content)
    else -> StringBuilder().also { writeJson(it, value!!) }.toString()
}

/** A number from a number, a numeric string (Rust's `f64` grammar, trimmed) or a boolean. */
public fun toNumber(value: JsonElement?): Double? = when {
    value.isNumber -> value.asDouble
    value.isString -> value.asString!!.trimWhiteSpace().let { text ->
        if (isRustFloat(text)) text.toDoubleOrNull()?.takeIf { it.isFinite() } else null
    }
    value.isBoolean -> if (value.asBoolean!!) 1.0 else 0.0
    else -> null
}

/** `number_from_f64` for function results. */
public fun number(value: Double): JsonElement = jsonNumber(value)

private fun arg(args: JsonObject, name: String): JsonElement = args[name] ?: JsonNull

private fun valid(valid: Boolean): JsonElement = jsonObjectOf("valid" to JsonPrimitive(valid))

private fun required(args: JsonObject): JsonElement {
    val value = arg(args, "value")
    val empty = value.isNull || value.asString == "" || value.asArray?.isEmpty() == true
    return valid(!empty)
}

private fun regex(args: JsonObject): JsonElement {
    val pattern = toText(arg(args, "pattern"))
    val value = toText(arg(args, "value"))
    return try {
        valid(regexTest(pattern, value))
    } catch (error: RegexError) {
        throw A2uiError.expression(error.message)
    }
}

private fun length(args: JsonObject): JsonElement {
    val value = arg(args, "value")
    val len = when {
        value is JsonArray -> value.size
        value.isNull -> 0
        else -> codePointCount(toText(value))
    }.toDouble()
    val min = toNumber(arg(args, "min"))
    val max = toNumber(arg(args, "max"))
    return valid((min == null || len >= min) && (max == null || len <= max))
}

private fun numeric(args: JsonObject): JsonElement {
    val value = toNumber(arg(args, "value")) ?: return valid(false)
    // A missing bound is fine, an unreadable one fails.
    var readable = true
    fun bound(name: String): Double? {
        val raw = arg(args, name)
        if (raw.isNull) return null
        return toNumber(raw).also { if (it == null) readable = false }
    }
    val min = bound("min")
    val max = bound("max")
    if (!readable) return valid(false)
    return valid((min == null || value >= min) && (max == null || value <= max))
}

/** `^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$` */
private fun email(args: JsonObject): JsonElement {
    val text = toText(arg(args, "value"))
    val at = text.indexOf('@')
    val ok = at >= 0 && run {
        val local = text.substring(0, at)
        val domain = text.substring(at + 1)
        val localOk = local.isNotEmpty() && local.all { it.isAsciiAlphanumeric() || it in "._%+-" }
        val dot = domain.lastIndexOf('.')
        val domainOk = dot >= 0 && run {
            val host = domain.substring(0, dot)
            val tld = domain.substring(dot + 1)
            host.isNotEmpty() &&
                host.all { it.isAsciiAlphanumeric() || it in ".-" } &&
                tld.length >= 2 &&
                tld.all { it.isAsciiAlphabetic() }
        }
        localOk && domainOk
    }
    if (ok) return valid(true)
    return jsonObjectOf(
        "valid" to JsonPrimitive(false),
        "code" to JsonPrimitive("INVALID_EMAIL"),
        "message" to JsonPrimitive("Please enter a valid email address (e.g. user@example.com)."),
        "severity" to JsonPrimitive("error"),
    )
}

private fun decimalsArg(args: JsonObject): Int? {
    val raw = arg(args, "decimals")
    if (raw.isNull) return null
    val decimals = toNumber(raw)?.takeIf { it in 0.0..20.0 }
        ?: throw A2uiError.expression("decimals must be a number from 0 to 20")
    return decimals.toInt()
}

private fun groupingArg(args: JsonObject): Boolean {
    val raw = arg(args, "grouping")
    return if (raw.isNull) true else toBool(raw)
}

private fun formatNumber(args: JsonObject): JsonElement {
    val value = toNumber(arg(args, "value")) ?: throw A2uiError.expression("formatNumber needs a number")
    val decimals = decimalsArg(args)
    val text = if (decimals != null) {
        fixed(value, decimals)
    } else {
        // `Intl.NumberFormat` defaults: up to three fraction digits, trailing zeros dropped.
        val long = fixed(value, 3)
        val trimmed = if ('.' in long) long.trimEnd('0').trimEnd('.') else long
        if (trimmed == "-0") "0" else trimmed
    }
    return JsonPrimitive(if (groupingArg(args)) group(text) else text)
}

private fun formatCurrency(args: JsonObject): JsonElement {
    val value = toNumber(arg(args, "value")) ?: throw A2uiError.expression("formatCurrency needs a number")
    val rawCurrency = arg(args, "currency")
    val currency = if (rawCurrency.isNull) "USD" else toText(rawCurrency).uppercase()
    val (symbol, defaultDecimals) = when (currency) {
        "USD" -> "$" to 2
        "EUR" -> "€" to 2
        "GBP" -> "£" to 2
        "JPY" -> "¥" to 0
        "CNY" -> "CN¥" to 2
        "INR" -> "₹" to 2
        "KRW" -> "₩" to 0
        "CAD" -> "CA$" to 2
        "AUD" -> "A$" to 2
        else -> "" to 2
    }
    val decimals = decimalsArg(args) ?: defaultDecimals
    val digits = fixed(abs(value), decimals)
    val text = if (groupingArg(args)) group(digits) else digits
    val sign = if (value < 0.0 && text.any { it in '1'..'9' }) "-" else ""
    // CLDR `currencySpacing`: an alphabetic symbol (a bare ISO code) is followed by a no-break space.
    val shown = symbol.ifEmpty { "$currency\u00a0" }
    return JsonPrimitive("$sign$shown$text")
}

/** [value] with exactly [decimals] fraction digits, ties rounded away from zero like `Intl.NumberFormat`. */
private fun fixed(value: Double, decimals: Int): String {
    val long = rustFixed(abs(value), decimals + 30)
    val point = long.indexOf('.')
    val intPart = long.substring(0, point)
    val fraction = long.substring(point + 1)
    val roundUp = fraction[decimals] >= '5'
    val digits = (intPart + fraction.substring(0, decimals)).toCharArray().toMutableList()
    if (roundUp) {
        var index = digits.size
        while (true) {
            if (index == 0) {
                digits.add(0, '1')
                break
            }
            index -= 1
            if (digits[index] == '9') {
                digits[index] = '0'
            } else {
                digits[index] = digits[index] + 1
                break
            }
        }
    }
    val split = digits.size - decimals
    val text = StringBuilder()
    for (i in 0 until split) text.append(digits[i])
    if (decimals > 0) {
        text.append('.')
        for (i in split until digits.size) text.append(digits[i])
    }
    val zero = text.all { it == '0' || it == '.' }
    return if (value < 0.0 && !zero) "-$text" else text.toString()
}

/** Inserts `,` every three integer digits. */
private fun group(text: String): String {
    val sign = if (text.startsWith('-')) "-" else ""
    val rest = text.removePrefix("-")
    val point = rest.indexOf('.')
    val intPart = if (point < 0) rest else rest.substring(0, point)
    val grouped = StringBuilder()
    for ((index, c) in intPart.withIndex()) {
        if (index > 0 && (intPart.length - index) % 3 == 0) grouped.append(',')
        grouped.append(c)
    }
    return if (point < 0) "$sign$grouped" else "$sign$grouped.${rest.substring(point + 1)}"
}

/** A parsed ISO 8601 date or date-time, kept in the offset it was written in. */
public data class DateTime(
    public val year: Long,
    public val month: Int,
    public val day: Int,
    public val hour: Int,
    public val minute: Int,
    public val second: Int,
    public val millisecond: Int,
    /** Minutes east of UTC; null for a local (offset-less) time, read as UTC. */
    public val offsetMinutes: Long?,
) {
    /** Days since 1970-01-01 of the written date (proleptic Gregorian). */
    private fun days(): Long = daysFromCivil(year, month, day)

    /** 0 = Monday. */
    public fun weekday(): Int = (days() + 3).mod(7L).toInt()

    /** `Date.prototype.toISOString()`: the UTC instant with milliseconds. */
    public fun toIsoUtc(): String {
        val minutes = days() * 1440 + hour * 60L + minute - (offsetMinutes ?: 0)
        val days = minutes.floorDiv(1440L)
        val minuteOfDay = minutes.mod(1440L)
        val (year, month, day) = civilFromDays(days)
        return "${pad(year, 4)}-${pad(month, 2)}-${pad(day, 2)}T${pad(minuteOfDay / 60, 2)}:" +
            "${pad(minuteOfDay % 60, 2)}:${pad(second, 2)}.${pad(millisecond, 3)}Z"
    }

    public companion object {
        /** `YYYY-MM-DD`, optionally `THH:MM[:SS[.fff]]` and `Z` or `±HH:MM`. Impossible dates are rejected. */
        public fun parse(text: String): DateTime? {
            val trimmed = text.trimWhiteSpace()
            val at = trimmed.indexOfFirst { it == 'T' || it == 't' || it == ' ' }
            val date = if (at < 0) trimmed else trimmed.substring(0, at)
            val time = if (at < 0) null else trimmed.substring(at + 1)
            val parts = date.split('-', limit = 3)
            val year = digits(parts[0], 4)?.toLong() ?: return null
            val month = digits(parts.getOrNull(1) ?: return null, 2)?.toInt() ?: return null
            val day = digits(parts.getOrNull(2) ?: return null, 2)?.toInt() ?: return null
            if (month !in 1..12 || day == 0 || day > daysInMonth(year, month)) return null
            if (time == null) return DateTime(year, month, day, 0, 0, 0, 0, null)
            val clockAndFraction: String
            val offset: Long?
            val zoneAt = time.lastIndexOfAny(charArrayOf('+', '-'))
            if (time.endsWith('Z') || time.endsWith('z')) {
                clockAndFraction = time.dropLast(1)
                offset = 0
            } else if (zoneAt >= 0) {
                clockAndFraction = time.substring(0, zoneAt)
                val zone = time.substring(zoneAt)
                val sign = if (zone.startsWith('-')) -1 else 1
                val body = zone.substring(1)
                val colon = body.indexOf(':')
                val hours = digits(if (colon < 0) body else body.substring(0, colon), 2)?.toLong() ?: return null
                val minutes = digits(if (colon < 0) "00" else body.substring(colon + 1), 2)?.toLong() ?: return null
                offset = sign * (hours * 60 + minutes)
            } else {
                clockAndFraction = time
                offset = null
            }
            val point = clockAndFraction.indexOf('.')
            val clock = if (point < 0) clockAndFraction else clockAndFraction.substring(0, point)
            val fraction = if (point < 0) null else clockAndFraction.substring(point + 1)
            val fields = clock.split(':')
            val hour = digits(fields[0], 2)?.toInt() ?: return null
            val minute = digits(fields.getOrNull(1) ?: return null, 2)?.toInt() ?: return null
            val second = fields.getOrNull(2)?.let { digits(it, 2)?.toInt() ?: return null } ?: 0
            if (fields.size > 3 || hour > 23 || minute > 59 || second > 59) return null
            var millisecond = 0
            if (fraction != null) {
                if (fraction.isEmpty() || !fraction.all { it in '0'..'9' }) return null
                millisecond = (fraction + "000").take(3).toInt()
            }
            return DateTime(year, month, day, hour, minute, second, millisecond, offset)
        }
    }
}

private fun digits(text: String, len: Int): String? =
    text.takeIf { it.length == len && it.all { c -> c in '0'..'9' } }

private fun isLeap(year: Long): Boolean = (year % 4 == 0L && year % 100 != 0L) || year % 400 == 0L

private fun daysInMonth(year: Long, month: Int): Int = when (month) {
    2 -> if (isLeap(year)) 29 else 28
    4, 6, 9, 11 -> 30
    else -> 31
}

/** Howard Hinnant's `days_from_civil`. */
private fun daysFromCivil(year: Long, month: Int, day: Int): Long {
    val y = if (month <= 2) year - 1 else year
    val era = y.floorDiv(400L)
    val yoe = y - era * 400
    val m = month.toLong()
    val doy = (153 * (if (m > 2) m - 3 else m + 9) + 2) / 5 + day - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146_097 + doe - 719_468
}

/** Howard Hinnant's `civil_from_days`: (year, month, day) of [days] since 1970-01-01. */
internal fun civilFromDays(days: Long): Triple<Long, Int, Int> {
    val z = days + 719_468
    val era = z.floorDiv(146_097L)
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val day = (doy - (153 * mp + 2) / 5 + 1).toInt()
    val month = (if (mp < 10) mp + 3 else mp - 9).toInt()
    return Triple(yoe + era * 400 + (if (month <= 2) 1 else 0), month, day)
}

private val MONTHS = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)
private val DAYS = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
private val DATE_TOKENS =
    listOf("yyyy", "yy", "MMMM", "MMM", "MM", "M", "EEEE", "E", "dd", "d", "HH", "H", "hh", "h", "mm", "ss", "a")

/**
 * TR35 tokens `yyyy yy MMMM MMM MM M EEEE E dd d HH H hh h mm ss a`, in the written offset; `ISO` gives the UTC
 * instant. An unparseable or impossible date formats as `""`.
 */
private fun formatDate(args: JsonObject): JsonElement {
    val rawFormat = arg(args, "format")
    val format = if (rawFormat.isNull) "yyyy-MM-dd" else toText(rawFormat)
    val date = DateTime.parse(toText(arg(args, "value"))) ?: return JsonPrimitive("")
    if (format == "ISO") return JsonPrimitive(date.toIsoUtc())
    val hour12 = if (date.hour % 12 == 0) 12 else date.hour % 12
    val out = StringBuilder()
    var at = 0
    while (at < format.length) {
        val token = DATE_TOKENS.firstOrNull { format.startsWith(it, at) }
        if (token == null) {
            out.append(format[at])
            at += 1
            continue
        }
        val month = MONTHS[date.month - 1]
        out.append(
            when (token) {
                "yyyy" -> date.year.toString()
                "yy" -> pad(date.year.mod(100L), 2)
                "MMMM" -> month
                "MMM" -> month.substring(0, 3)
                "MM" -> pad(date.month, 2)
                "M" -> date.month.toString()
                "EEEE" -> DAYS[date.weekday()]
                "E" -> DAYS[date.weekday()].substring(0, 3)
                "dd" -> pad(date.day, 2)
                "d" -> date.day.toString()
                "HH" -> pad(date.hour, 2)
                "H" -> date.hour.toString()
                "hh" -> pad(hour12, 2)
                "h" -> hour12.toString()
                "mm" -> pad(date.minute, 2)
                "ss" -> pad(date.second, 2)
                else -> if (date.hour < 12) "AM" else "PM"
            },
        )
        at += token.length
    }
    return JsonPrimitive(out.toString())
}

/**
 * Explicit `zero`/`one`/`two` win for 0, 1 and 2; otherwise the English plural category (`one` for exactly 1),
 * falling back to `other`.
 */
private fun pluralize(args: JsonObject): JsonElement {
    val value = toNumber(arg(args, "value")) ?: 0.0
    val category = when {
        value == 0.0 && "zero" in args -> "zero"
        value == 1.0 && "one" in args -> "one"
        value == 2.0 && "two" in args -> "two"
        value == 1.0 -> "one"
        else -> "other"
    }
    val text = args[category]?.takeIf { !it.isNull } ?: args["other"]
    return JsonPrimitive(if (text == null) "" else toText(text))
}

private fun boolList(args: JsonObject, name: String): List<Boolean> {
    val values = arg(args, "values")
    if (values is JsonArray && values.size >= 2) return values.map(::toBool)
    throw A2uiError.expression("$name requires at least 2 values")
}

private fun allOf(args: JsonObject): JsonElement = JsonPrimitive(boolList(args, "and").all { it })

private fun anyOf(args: JsonObject): JsonElement = JsonPrimitive(boolList(args, "or").any { it })

private fun negation(args: JsonObject): JsonElement = JsonPrimitive(!toBool(arg(args, "value")))

/**
 * The URL `openUrl` may open: `http:`/`https:` (also `mailto:`, `tel:`), after trimming; null for a non-string or
 * empty one. Other schemes are an expression error, so `javascript:` and `file:` never reach the platform.
 */
public fun checkedUrl(url: JsonElement?): String? {
    val text = url.asString?.trimWhiteSpace()?.takeIf { it.isNotEmpty() } ?: return null
    val colon = text.indexOf(':')
    val scheme = if (colon < 0) null else text.substring(0, colon).asciiLowercase()
    return when {
        (scheme == "http" || scheme == "https") && text.startsWith("//", colon + 1) -> text
        scheme == "mailto" || scheme == "tel" -> text
        else -> throw A2uiError.expression("Unsupported URL scheme in '$text'")
    }
}

// --- Text helpers (Rust's semantics) ---

/** Rust's `str::trim`: strips Unicode `White_Space` from both ends. */
internal fun String.trimWhiteSpace(): String = trim { isWhiteSpace(it) }

private fun isWhiteSpace(c: Char): Boolean = when (c) {
    in '\u0009'..'\u000d', ' ', '\u0085', '\u00a0', '\u1680', in '\u2000'..'\u200a',
    '\u2028', '\u2029', '\u202f', '\u205f', '\u3000' -> true
    else -> false
}

private fun Char.isAsciiAlphabetic(): Boolean = this in 'a'..'z' || this in 'A'..'Z'

private fun Char.isAsciiAlphanumeric(): Boolean = isAsciiAlphabetic() || this in '0'..'9'

private fun String.asciiLowercase(): String = buildString(length) {
    for (c in this@asciiLowercase) append(if (c in 'A'..'Z') c + 32 else c)
}

private fun asciiEqualsIgnoreCase(a: String, b: String): Boolean = a.asciiLowercase() == b.asciiLowercase()

/** Unicode scalar values in [text] (Rust's `chars().count()`). */
private fun codePointCount(text: String): Int {
    var count = 0
    var i = 0
    while (i < text.length) {
        i += if (text[i].isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate()) 2 else 1
        count++
    }
    return count
}

/** [value] zero-padded to [width] like Rust's `{:0width$}` (a sign counts toward the width). */
private fun pad(value: Long, width: Int): String =
    if (value < 0) "-" + (-value).toString().padStart(width - 1, '0') else value.toString().padStart(width, '0')

private fun pad(value: Int, width: Int): String = pad(value.toLong(), width)

/** Rust's `f64::from_str` grammar for finite decimals: `[+-]?(d+(.d*)?|.d+)([eE][+-]?d+)?`. */
private fun isRustFloat(text: String): Boolean {
    var i = 0
    if (i < text.length && (text[i] == '+' || text[i] == '-')) i++
    val intStart = i
    while (i < text.length && text[i] in '0'..'9') i++
    var mantissaDigits = i - intStart
    if (i < text.length && text[i] == '.') {
        i++
        val fracStart = i
        while (i < text.length && text[i] in '0'..'9') i++
        mantissaDigits += i - fracStart
    }
    if (mantissaDigits == 0) return false
    if (i < text.length && (text[i] == 'e' || text[i] == 'E')) {
        i++
        if (i < text.length && (text[i] == '+' || text[i] == '-')) i++
        val expStart = i
        while (i < text.length && text[i] in '0'..'9') i++
        if (i == expStart) return false
    }
    return i == text.length
}

// --- Numbers as serde_json and Rust's formatting write them ---

/**
 * A JSON number's text as serde_json reads and Rust writes it for interpolation: an integer literal that fits u64
 * (or i64, below zero) as is; any other number is an f64, whole ones below 1e21 written out in full (`{:.0}`), the
 * rest in serde_json's shortest form.
 */
private fun numberText(content: String): String {
    serdeInteger(content)?.let { return it }
    val value = content.toDoubleOrNull() ?: return content
    if (!value.isFinite()) return content
    return if (value % 1.0 == 0.0 && abs(value) < 1e21) {
        (if (value < 0.0 || 1.0 / value < 0.0) "-" else "") + exactDecimal(value).first
    } else {
        floatText(value)
    }
}

/** The canonical text of an integer literal serde_json keeps as u64/i64; null when it reads it as an f64. */
private fun serdeInteger(content: String): String? {
    val negative = content.startsWith('-')
    val body = if (negative) content.substring(1) else content
    if (body.isEmpty() || !body.all { it in '0'..'9' }) return null
    val magnitude = body.toULongOrNull() ?: return null
    if (!negative) return magnitude.toString()
    // `-0` and magnitudes past i64::MIN become f64.
    if (magnitude == 0uL || magnitude > 9_223_372_036_854_775_808uL) return null
    return "-$magnitude"
}

/** serde_json's compact JSON (`Value::to_string`): numbers as it holds them, its string escapes. */
private fun writeJson(out: StringBuilder, value: JsonElement) {
    when {
        value.isNull -> out.append("null")
        value is JsonObject -> {
            out.append('{')
            var first = true
            for ((key, item) in value) {
                if (!first) out.append(',')
                first = false
                writeJsonString(out, key)
                out.append(':')
                writeJson(out, item)
            }
            out.append('}')
        }
        value is JsonArray -> {
            out.append('[')
            for ((index, item) in value.withIndex()) {
                if (index > 0) out.append(',')
                writeJson(out, item)
            }
            out.append(']')
        }
        value.isString -> writeJsonString(out, value.asString!!)
        value.isBoolean -> out.append(value.asBoolean.toString())
        else -> {
            val content = (value as JsonPrimitive).content
            val number = content.toDoubleOrNull()
            out.append(serdeInteger(content) ?: if (number != null && number.isFinite()) floatText(number) else content)
        }
    }
}

private const val HEX = "0123456789abcdef"

private fun writeJsonString(out: StringBuilder, text: String) {
    out.append('"')
    for (c in text) {
        when (c) {
            '"' -> out.append("\\\"")
            '\\' -> out.append("\\\\")
            '\b' -> out.append("\\b")
            '\u000c' -> out.append("\\f")
            '\n' -> out.append("\\n")
            '\r' -> out.append("\\r")
            '\t' -> out.append("\\t")
            else -> if (c < ' ') {
                out.append("\\u00").append(HEX[c.code shr 4]).append(HEX[c.code and 15])
            } else {
                out.append(c)
            }
        }
    }
    out.append('"')
}

/**
 * serde_json's f64 text (zmij, ryu's layout): the shortest round-trip digits, plain from 1e-5 up to 1e16 (whole
 * numbers with `.0`), exponent notation outside (`1e+16`, `1.5e-6`).
 */
private fun floatText(value: Double): String {
    if (value == 0.0) return if (1.0 / value < 0.0) "-0.0" else "0.0"
    val sign = if (value < 0.0) "-" else ""
    val (digits, k) = shortestDigits(abs(value))
    val length = digits.length
    val kk = length + k // 10^(kk-1) <= value < 10^kk
    val exponent = if (kk - 1 < 0) "e${kk - 1}" else "e+${kk - 1}"
    val body = when {
        k >= 0 && kk <= 16 -> digits + "0".repeat(k) + ".0"
        kk in 1..16 -> digits.substring(0, kk) + "." + digits.substring(kk)
        kk in -4..0 -> "0." + "0".repeat(-kk) + digits
        length == 1 -> digits + exponent
        else -> digits[0] + "." + digits.substring(1) + exponent
    }
    return sign + body
}

/** The shortest digits `d` (no trailing zeros) and exponent `k` with `d × 10^k` reading back as [value] (> 0). */
private fun shortestDigits(value: Double): Pair<String, Int> {
    val (intPart, fraction) = exactDecimal(value)
    val all = (intPart + fraction).trimStart('0')
    val lastExponent = -fraction.length
    for (precision in 1 until all.length) {
        var kept = all.substring(0, precision)
        var exponent = lastExponent + all.length - precision
        if (roundsUp(kept, all, precision)) {
            kept = increment(kept)
            if (kept.length > precision) {
                kept = kept.dropLast(1)
                exponent += 1
            }
        }
        if ("${kept}e$exponent".toDouble() == value) return trimZeros(kept, exponent)
    }
    return trimZeros(all, lastExponent)
}

private fun trimZeros(digits: String, exponent: Int): Pair<String, Int> {
    val trimmed = digits.trimEnd('0')
    return trimmed to exponent + (digits.length - trimmed.length)
}

/** Whether cutting [all] after [at] digits (keeping [kept]) rounds up, ties to even. */
private fun roundsUp(kept: String, all: String, at: Int): Boolean {
    val first = all[at]
    return first > '5' ||
        (first == '5' && ((at + 1 until all.length).any { all[it] != '0' } || (kept.last() - '0') % 2 == 1))
}

/** [digits] plus one in the last place (may grow by a digit). */
private fun increment(digits: String): String {
    val chars = digits.toCharArray()
    var index = chars.size - 1
    while (index >= 0) {
        if (chars[index] == '9') {
            chars[index] = '0'
            index--
        } else {
            chars[index] = chars[index] + 1
            return chars.concatToString()
        }
    }
    return "1" + chars.concatToString()
}

/** Rust's `format!("{:.precision$}", value)` for a non-negative finite [value]: exact digits, ties to even. */
private fun rustFixed(value: Double, precision: Int): String {
    val (intPart, fraction) = exactDecimal(value)
    if (fraction.length <= precision) {
        return if (precision == 0) intPart else intPart + "." + fraction.padEnd(precision, '0')
    }
    var digits = intPart + fraction.substring(0, precision)
    if (roundsUp(digits, intPart + fraction, digits.length)) digits = increment(digits)
    val split = digits.length - precision
    return if (precision == 0) digits else digits.substring(0, split) + "." + digits.substring(split)
}

/**
 * The exact decimal expansion of |[value]| (finite): the integer digits (`"0"` when below one) and the fraction
 * digits (no trailing zeros; empty for a whole number). A double is `m × 2^e`, so `m × 5^-e` gives the digits of
 * `m / 2^-e` shifted by `-e` places.
 */
private fun exactDecimal(value: Double): Pair<String, String> {
    val bits = value.toRawBits()
    val biased = ((bits ushr 52) and 0x7ff).toInt()
    var mantissa = bits and 0xF_FFFF_FFFF_FFFFL
    var exponent = if (biased == 0) -1074 else biased - 1075
    if (biased != 0) mantissa = mantissa or (1L shl 52)
    if (mantissa == 0L) return "0" to ""
    while (mantissa and 1L == 0L) {
        mantissa = mantissa ushr 1
        exponent++
    }
    val big = DecimalMagnitude(mantissa)
    if (exponent >= 0) {
        big.timesPower(2, exponent)
        return big.toString() to ""
    }
    big.timesPower(5, -exponent)
    val text = big.toString()
    val places = -exponent
    val padded = if (text.length <= places) "0".repeat(places - text.length + 1) + text else text
    return padded.substring(0, padded.length - places) to padded.substring(padded.length - places)
}

/** A non-negative integer in base 10^9 limbs, least significant first. */
private class DecimalMagnitude(value: Long) {
    private val limbs = ArrayList<Long>()

    init {
        var rest = value
        while (rest > 0) {
            limbs.add(rest % LIMB)
            rest /= LIMB
        }
    }

    fun timesPower(base: Int, exponent: Int) {
        // The largest power of `base` below 2^31, so a limb product stays below 2^63.
        val (chunk, chunkExponent) = if (base == 2) (1L shl 30) to 30 else 1_220_703_125L to 13
        var left = exponent
        while (left >= chunkExponent) {
            times(chunk)
            left -= chunkExponent
        }
        if (left > 0) {
            var factor = 1L
            repeat(left) { factor *= base }
            times(factor)
        }
    }

    private fun times(factor: Long) {
        var carry = 0L
        for (i in limbs.indices) {
            val product = limbs[i] * factor + carry
            limbs[i] = product % LIMB
            carry = product / LIMB
        }
        while (carry > 0) {
            limbs.add(carry % LIMB)
            carry /= LIMB
        }
    }

    override fun toString(): String {
        if (limbs.isEmpty()) return "0"
        val out = StringBuilder(limbs.last().toString())
        for (i in limbs.size - 2 downTo 0) out.append(limbs[i].toString().padStart(9, '0'))
        return out.toString()
    }

    private companion object {
        const val LIMB = 1_000_000_000L
    }
}
