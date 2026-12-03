package com.horizonloop.a2ui.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ExpressionTest {
    private fun parts(input: String): JsonElement = JsonArray(parseTemplate(input).map { it.toJson() })

    private fun assertJson(expected: String, actual: JsonElement) =
        assertTrue(jsonEquals(A2uiJson.parse(expected), actual), "$actual != $expected")

    @Test
    fun parsesPathsCallsAndLiterals() {
        assertJson("""["a ", {"path": "x"}, " b"]""", parts("a \${x} b"))
        assertJson("""["${'$'}{x} y"]""", parts("\\\${x} \${'y'}"))
        assertJson(
            """[{"call": "f", "returnType": "any",
            "args": {"a": 1, "b": {"call": "g", "args": {}, "returnType": "any"}}}]""",
            parts("\${f(a: 1, b: g())}"),
        )
        assertJson("""[-0.05, " ", 7, " ", 0]""", parts("\${-.5E-1} \${007} \${-0}"))
        assertEquals("""[-0.05," ",7," ",0]""", A2uiJson.encode(parts("\${-.5E-1} \${007} \${-0}")))
        assertTrue("Invalid number literal" in assertFailsWith<A2uiError> { parseTemplate("\${1.2.3}") }.message)
        assertTrue("out of range" in assertFailsWith<A2uiError> { parseTemplate("\${1e999}") }.message)
    }
}
