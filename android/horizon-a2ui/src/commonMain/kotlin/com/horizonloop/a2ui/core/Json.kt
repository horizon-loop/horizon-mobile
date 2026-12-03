package com.horizonloop.a2ui.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlin.math.abs

// JSON over kotlinx.serialization's tree (the engine's value type, serde_json's `Value` in the Rust original):
// objects keep the key order they were written in, `null` is `JsonNull`, numbers keep their text. Objects and arrays
// are immutable; writes copy (A2UI data models are small).

/** Parses and writes A2UI JSON. */
public object A2uiJson {
    private val json = Json { isLenient = false }

    /** Parses [text]; malformed JSON is a parse error. */
    public fun parse(text: String): JsonElement = try {
        json.parseToJsonElement(text)
    } catch (e: IllegalArgumentException) {
        throw A2uiError.parse("Invalid JSON: ${e.message?.lineSequence()?.firstOrNull().orEmpty()}")
    }

    /** Compact JSON text (numbers as they were written or made by [jsonNumber]). */
    public fun encode(value: JsonElement): String = value.toString()
}

/** `true` for JSON null (and Kotlin null). */
public val JsonElement?.isNull: Boolean get() = this == null || this is JsonNull

/** The object, or null for any other value. */
public val JsonElement?.asObject: JsonObject? get() = this as? JsonObject

/** The array, or null for any other value. */
public val JsonElement?.asArray: JsonArray? get() = this as? JsonArray

/** A string's text, or null for any other value (numbers and booleans included). */
public val JsonElement?.asString: String? get() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

/** A boolean, or null for any other value (the strings "true"/"false" included). */
public val JsonElement?.asBoolean: Boolean? get() =
    (this as? JsonPrimitive)?.takeIf { !it.isString && it !is JsonNull }?.booleanOrNull

/** Whether this is a JSON number. */
public val JsonElement?.isNumber: Boolean get() =
    this is JsonPrimitive && !isString && this !is JsonNull && booleanOrNull == null

/** Whether this is a JSON string. */
public val JsonElement?.isString: Boolean get() = this is JsonPrimitive && isString

/** Whether this is a JSON boolean. */
public val JsonElement?.isBoolean: Boolean get() = asBoolean != null

/** A number's value, or null for any other value (numeric strings included). */
public val JsonElement?.asDouble: Double? get() = if (isNumber) (this as JsonPrimitive).content.toDoubleOrNull() else null

/** A number's value as a Long when it is a whole number in range, else null. */
public val JsonElement?.asLong: Long? get() {
    val number = asDouble ?: return null
    return if (number % 1.0 == 0.0 && abs(number) < 9.007199254740992E15) number.toLong() else null
}

/** JSON equality where numbers compare by value (`1` == `1.0`) and object key order does not matter. */
public fun jsonEquals(a: JsonElement?, b: JsonElement?): Boolean = when {
    a.isNull || b.isNull -> a.isNull && b.isNull
    a.isNumber && b.isNumber -> a.asDouble == b.asDouble
    a is JsonArray && b is JsonArray -> a.size == b.size && a.indices.all { jsonEquals(a[it], b[it]) }
    a is JsonObject && b is JsonObject -> a.size == b.size && a.all { (k, v) -> b.containsKey(k) && jsonEquals(v, b[k]) }
    a is JsonPrimitive && b is JsonPrimitive -> a.isString == b.isString && a.content == b.content
    else -> false
}

/** A JSON number for [value]: an integer when it is whole and exact (`-0` becomes `0`), else the shortest decimal. */
public fun jsonNumber(value: Double): JsonPrimitive {
    if (value.isNaN() || value.isInfinite()) return JsonPrimitive(0)
    if (value % 1.0 == 0.0 && abs(value) < 9.007199254740992E15) return JsonPrimitive(value.toLong())
    return JsonPrimitive(RawNumber(jsonNumberText(value)))
}

/** A JSON number primitive with the given text (kotlinx writes a `Number`'s `toString()` as is). */
private class RawNumber(private val text: String) : Number() {
    override fun toByte(): Byte = toDouble().toInt().toByte()
    override fun toDouble(): Double = text.toDouble()
    override fun toFloat(): Float = toDouble().toFloat()
    override fun toInt(): Int = toDouble().toInt()
    override fun toLong(): Long = toDouble().toLong()
    override fun toShort(): Short = toDouble().toInt().toShort()
    override fun toString(): String = text
}

/**
 * [value] as JavaScript's `Number.prototype.toString` writes it: the shortest digits that read back the same, plain
 * between 1e-7 and 1e21, exponent notation (`1.5e-7`, `1e+21`) outside.
 */
public fun jsonNumberText(value: Double): String {
    if (value.isNaN()) return "NaN"
    if (value.isInfinite()) return if (value > 0) "Infinity" else "-Infinity"
    if (value == 0.0) return "0"
    val sign = if (value < 0) "-" else ""
    // Kotlin writes the shortest round-trip digits, as `1.2345E-7` or `123.45`.
    val text = abs(value).toString()
    val mantissa = text.substringBefore('E')
    val exponent = if ('E' in text) text.substringAfter('E').toInt() else 0
    val point = mantissa.indexOf('.').let { if (it < 0) mantissa.length else it }
    var digits = mantissa.replace(".", "")
    var n = point + exponent // value = 0.digits × 10^n
    val leading = digits.indexOfFirst { it != '0' }
    digits = digits.substring(leading)
    n -= leading
    digits = digits.trimEnd('0').ifEmpty { "0" }
    val k = digits.length
    val body = when {
        n in k..21 -> digits + "0".repeat(n - k)
        n in 1..21 -> digits.substring(0, n) + "." + digits.substring(n)
        n in -5..0 -> "0." + "0".repeat(-n) + digits
        else -> {
            val e = n - 1
            val exp = if (e < 0) "-${-e}" else "+$e"
            (if (k == 1) digits else digits[0] + "." + digits.substring(1)) + "e" + exp
        }
    }
    return sign + body
}

/** A JSON value as plain Kotlin: objects → `Map<String, Any?>` (key order kept), arrays → `List`, numbers → `Double`. */
public fun JsonElement?.toPlain(): Any? = when {
    this == null || this is JsonNull -> null
    this is JsonObject -> LinkedHashMap<String, Any?>().also { map -> for ((k, v) in this) map[k] = v.toPlain() }
    this is JsonArray -> map { it.toPlain() }
    isString -> asString
    isBoolean -> asBoolean
    else -> asDouble
}

/** Plain Kotlin (maps, lists, strings, numbers, booleans, null, JSON values) as a JSON value. */
public fun jsonOf(value: Any?): JsonElement = when (value) {
    null -> JsonNull
    is JsonElement -> value
    is String -> JsonPrimitive(value)
    is Boolean -> JsonPrimitive(value)
    is Double -> jsonNumber(value)
    is Float -> jsonNumber(value.toDouble())
    is Number -> JsonPrimitive(value.toLong())
    is Map<*, *> -> JsonObject(LinkedHashMap<String, JsonElement>().also { map ->
        for ((k, v) in value) map[k.toString()] = jsonOf(v)
    })
    is Iterable<*> -> JsonArray(value.map { jsonOf(it) })
    is Array<*> -> JsonArray(value.map { jsonOf(it) })
    else -> JsonPrimitive(value.toString())
}

/** An object from pairs, in order. */
public fun jsonObjectOf(vararg entries: Pair<String, JsonElement>): JsonObject = JsonObject(linkedMapOf(*entries))

/** [this] with [key] set to [value] (added last when new, in place when present). */
public fun JsonObject.with(key: String, value: JsonElement): JsonObject =
    JsonObject(LinkedHashMap(this).also { it[key] = value })

/** [this] without [key]. */
public fun JsonObject.without(key: String): JsonObject =
    if (key !in this) this else JsonObject(LinkedHashMap(this).also { it.remove(key) })
