package com.horizonloop.a2ui.core

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FunctionsTest {
    private val functions = Functions()
    private val context = CallContext("s", JsonNull, Scope.Root, Mode.Binding, null)

    private fun call(name: String, args: String): JsonElement =
        functions.get(name)!!(A2uiJson.parse(args).jsonObject, context)

    private fun text(name: String, args: String): String = call(name, args).asString!!

    @Test
    fun formatsNumbersLikeIntl() {
        assertEquals("1,234.57", text("formatNumber", """{"value": 1234.567, "decimals": 2}"""))
        assertEquals("1235", text("formatNumber", """{"value": 1234.5, "decimals": 0, "grouping": false}"""))
        assertEquals("1,234,567.891", text("formatNumber", """{"value": 1234567.891}"""))
        assertEquals("-$1,234.50", text("formatCurrency", """{"value": -1234.5, "currency": "usd"}"""))
        assertEquals("CHF\u00a05.00", text("formatCurrency", """{"value": 5, "currency": "CHF"}"""))
    }

    @Test
    fun formatsDatesInWrittenOffset() {
        fun date(value: String, format: String) = text("formatDate", """{"value": "$value", "format": "$format"}""")
        assertEquals("2026-09-04 23:30", date("2026-09-04T23:30:00-05:00", "yyyy-MM-dd HH:mm"))
        assertEquals("2026-09-05T04:30:00.000Z", date("2026-09-04T23:30:00-05:00", "ISO"))
        assertEquals("Friday, September 4", date("2026-09-04", "EEEE, MMMM d"))
        assertEquals("", date("2026-02-30", "yyyy"))
        assertEquals("1:05 PM", date("2026-09-04T13:05:00Z", "h:mm a"))
    }

    @Test
    fun coercesBooleans() {
        assertTrue(toBool(A2uiJson.parse("""{"valid": true}""")) && toBool(JsonPrimitive("TRUE")) && toBool(JsonPrimitive(2)))
        assertFalse(toBool(JsonPrimitive("yes")) || toBool(JsonPrimitive(0)) || toBool(A2uiJson.parse("{}")) || toBool(JsonNull))
    }

    /** Reference values from Rust's `{:.N}` rounding as `fixed` uses it. */
    @Test
    fun roundsLikeRust() {
        val cases = listOf(
            "1.005" to 2 to "1.00", "2.5" to 0 to "3", "0.5" to 0 to "1", "-0.5" to 0 to "-1",
            "1e21" to 2 to "1000000000000000000000.00", "123.456" to 20 to "123.45600000000000306954",
            "0.1" to 20 to "0.10000000000000000555", "5e-324" to 3 to "0.000", "-0.0004" to 3 to "0.000",
            "999.9995" to 3 to "1000.000", "0.125" to 2 to "0.13", "1.45" to 1 to "1.4",
        )
        for ((input, shown) in cases) {
            val (value, decimals) = input
            assertEquals(shown, text("formatNumber", """{"value": $value, "decimals": $decimals, "grouping": false}"""), value)
        }
        assertEquals("0", text("formatNumber", """{"value": -0.0001}"""))
        assertFailsWith<A2uiError> { call("formatNumber", """{"value": 1, "decimals": 21}""") }
    }

    /**
     * Reference values from serde_json 1.0.151 (what Rust's `to_text` writes), limited to literals its default float
     * parser rounds correctly (it is off by one ulp on some long ones, e.g. `9007199254740993.0`).
     */
    @Test
    fun writesNumbersAsSerde() {
        val cases = listOf(
            "0" to "0", "-0" to "-0", "5" to "5", "-5" to "-5", "1.0" to "1", "1.5" to "1.5", "1e2" to "100",
            "1E21" to "1e+21", "0.1" to "0.1",
            "1e-7" to "1e-7", "0.000001" to "1e-6", "0.00001" to "0.00001", "1.5e300" to "1.5e+300",
            "-2.5e-10" to "-2.5e-10", "18446744073709551615" to "18446744073709551615",
            "18446744073709551616" to "18446744073709551616", "-9223372036854775808" to "-9223372036854775808",
            "-9223372036854775809" to "-9223372036854775808", "0.30000000000000004" to "0.30000000000000004",
            "123456.789" to "123456.789", "1e16" to "10000000000000000", "12345678901234567.5" to "12345678901234568",
            """[1.0,1e2,-0,"a\u0001\n/é"]""" to """[1.0,100.0,-0.0,"a\u0001\n/é"]""",
            """{"b":1,"a":[true,null,2.50]}""" to """{"b":1,"a":[true,null,2.5]}""",
            "[1e15,1.5e16,1.2345678901234568e20,1.5e-5,1.5e-6,5e-324,1.7976931348623157e308,9007199254740994.0]" to
                "[1000000000000000.0,1.5e+16,1.2345678901234568e+20,0.000015,1.5e-6,5e-324,1.7976931348623157e+308,9007199254740994.0]",
        )
        for ((json, shown) in cases) assertEquals(shown, toText(A2uiJson.parse(json)), json)
        assertEquals("", toText(JsonNull))
        assertEquals("", toText(null))
        assertEquals("1.5", toText(number(1.5)))
        assertEquals("3", toText(number(3.0)))
    }

    @Test
    fun readsNumbersWithRustsGrammar() {
        assertEquals(12.5, toNumber(JsonPrimitive(" 12.5\u00a0")))
        assertEquals(5.0, toNumber(JsonPrimitive("+5.")))
        assertEquals(0.5, toNumber(JsonPrimitive(".5e0")))
        for (bad in listOf("", ".", "1e", "0x10", "1d", "inf", "NaN", "1e400", "1_000")) {
            assertNull(toNumber(JsonPrimitive(bad)), bad)
        }
        assertEquals(1.0, toNumber(JsonPrimitive(true)))
        assertNull(toNumber(JsonNull))
    }

    @Test
    fun validatesAndCombines() {
        assertEquals("""{"valid":false}""", A2uiJson.encode(call("required", """{"value": ""}""")))
        assertEquals("""{"valid":true}""", A2uiJson.encode(call("length", """{"value": "héllo😀", "min": 6, "max": 6}""")))
        assertEquals("""{"valid":false}""", A2uiJson.encode(call("numeric", """{"value": 5, "min": "x"}""")))
        assertEquals("""{"valid":true}""", A2uiJson.encode(call("email", """{"value": "a.b+c@ex-ample.co"}""")))
        assertEquals("INVALID_EMAIL", call("email", """{"value": "a@b.c"}""").jsonObject["code"].asString)
        assertEquals("""{"valid":true}""", A2uiJson.encode(call("regex", """{"value": "abc123", "pattern": "^[a-z]+\\d+$"}""")))
        assertFailsWith<A2uiError> { call("regex", """{"value": "a", "pattern": "(a+)+"}""") }
        assertEquals(JsonPrimitive(true), call("and", """{"values": [true, "TRUE", 1]}"""))
        assertEquals(JsonPrimitive(false), call("or", """{"values": [false, 0]}"""))
        assertEquals(JsonPrimitive(true), call("not", """{"value": "no"}"""))
        assertEquals("and requires at least 2 values", assertFailsWith<A2uiError> { call("and", """{"values": [true]}""") }.message)
        assertEquals("items", text("pluralize", """{"value": 0, "one": "item", "other": "items"}"""))
        assertEquals("none", text("pluralize", """{"value": 0, "zero": "none", "other": "items"}"""))
        assertEquals("item", text("pluralize", """{"value": "1", "one": "item", "other": "items"}"""))
        assertEquals("¥1,235", text("formatCurrency", """{"value": 1234.5, "currency": "JPY"}"""))
    }

    @Test
    fun checksUrlsAndWrites() {
        assertEquals("https://example.com", checkedUrl(JsonPrimitive("  https://example.com ")))
        assertEquals("mailto:a@b.c", checkedUrl(JsonPrimitive("mailto:a@b.c")))
        assertNull(checkedUrl(JsonPrimitive(" ")))
        assertNull(checkedUrl(JsonPrimitive(5)))
        assertEquals(
            "Unsupported URL scheme in 'javascript:alert(1)'",
            assertFailsWith<A2uiError> { checkedUrl(JsonPrimitive("javascript:alert(1)")) }.message,
        )
        assertFailsWith<A2uiError> { checkedUrl(JsonPrimitive("http:example.com")) }
        assertFailsWith<A2uiError> { context.write("/x", JsonPrimitive(1)) }
        val effects = mutableListOf<Effect>()
        CallContext("s", JsonNull, Scope.Root.item("/items", 2), Mode.Action, effects).write("name", JsonPrimitive(1))
        assertEquals(listOf<Effect>(Effect.Write("s", "/items/2/name", JsonPrimitive(1))), effects)
        assertTrue(functions.has("formatString") && functions.has("email") && !functions.has("nope"))
        val copy = functions.copy().apply { register("nope") { _, _ -> JsonNull } }
        assertTrue(copy.has("nope") && !functions.has("nope"))
    }

    @Test
    fun parsesDateTimes() {
        val date = DateTime.parse("2026-09-04T23:30:15.5+02:30")!!
        assertEquals(DateTime(2026, 9, 4, 23, 30, 15, 500, 150), date)
        assertEquals(4, date.weekday())
        assertEquals("2026-09-04T21:00:15.500Z", date.toIsoUtc())
        assertEquals("0000-01-01T00:00:00.000Z", DateTime.parse("0000-01-01")!!.toIsoUtc())
        assertEquals("-001-12-31T23:00:00.000Z", DateTime.parse("0000-01-01T00:00+01:00")!!.toIsoUtc())
        for (bad in listOf("2026-9-04", "2025-02-29", "2026-09-04T24:00", "2026-09-04T12:00:00:00", "2026-09-04T12:00.")) {
            assertNull(DateTime.parse(bad), bad)
        }
        assertEquals(Triple(1970L, 1, 1), civilFromDays(0))
    }
}
