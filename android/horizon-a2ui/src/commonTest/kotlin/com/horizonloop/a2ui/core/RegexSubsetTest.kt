package com.horizonloop.a2ui.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RegexSubsetTest {
    private fun code(pattern: String): String? = try {
        SubsetRegex(pattern)
        null
    } catch (err: RegexError) {
        assertTrue(err.message.contains(err.code), err.message)
        assertEquals(err.message, err.toString())
        err.code
    }

    private fun matches(pattern: String, value: String): Boolean = regexTest(pattern, value)

    private fun r(a: Int, b: Int) = CpRange(a, b)

    @Test
    fun constants() {
        assertEquals(256, MAX_PATTERN_CODE_POINTS)
        assertEquals(4096, MAX_VALUE_CODE_POINTS)
    }

    @Test
    fun grammarAcceptance() {
        for (pattern in listOf(
            "",
            "abc",
            """^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$""",
            """^(?:cat|dog)s?$""",
            """^(?=.*[A-Z])(?=.*\d)[A-Za-z\d]{8,}$""",
            """^(?!.*\s).+$""",
            """^\d{3}-\d{4}$""",
            """^[\x20-\x7E\u00A0-\u00FF]+$""",
            """^\u{1F600}+$""",
            """\bword\b""",
            """\Binner\B""",
            """[\b]""",
            """\0""",
            """[\0-\x1F]""",
            "[-a-z]",
            "[a-z-]",
            "[^0-9]",
            "a*?b+?c??d{1,3}?e{2,}?",
            """\t\n\v\f\r""",
            """\^\$\\\.\*\+\?\(\)\[\]\{\}\|\/""",
            """[\-]""",
        )) {
            assertNull(code(pattern), pattern)
        }
    }

    @Test
    fun unsupportedSyntaxRejections() {
        for (pattern in listOf(
            """(a)\1""", """(a)(b)\2""", """\k<id>""", "(?<=a)b", "(?<!a)b", """(?<id>\w+)""", "(?i)abc",
            "(?m)^abc$", """\p{L}""", """\P{N}""", """\cA""", """\01""", """\1""", """\a""", """\-""", "[a&&b]",
            "[a--b]", "[[a-z]]", """[\B]""", "a{", "a{invalid}", "a{1,x}", "{", "}", "]", "^*", "$+", """\b?""",
            "(?=a)+", "(?!a)*", "a++", "a*+", """\uD800""", """\u{DFFF}""",
        )) {
            assertEquals(UNSUPPORTED_SYNTAX, code(pattern), pattern)
        }
    }

    @Test
    fun syntaxRejections() {
        for (pattern in listOf(
            "[invalid(", "(unclosed", "(?:unclosed", "abc)", "[z-a]", """[\d-z]""", "a{5,2}", "*abc", "+abc",
            "?abc", "abc\\", """\xGG""", """\u123G""", """\u{}""", """\u{110000}""", "a{65536}", "a{0,65536}",
            "[a-", "[^]",
        )) {
            assertTrue(parseRegexSubset(pattern).isFailure, pattern)
            assertEquals(UNSUPPORTED_SYNTAX, code(pattern), pattern)
        }
    }

    @Test
    fun rule1PatternTooLong() {
        assertNull(code("a".repeat(256)))
        assertEquals(PATTERN_TOO_LONG, code("a".repeat(257)))
        assertNull(code("😀".repeat(256)))
        assertEquals(PATTERN_TOO_LONG, code("😀".repeat(257)))
        // Length is checked before parsing.
        assertEquals(PATTERN_TOO_LONG, code("a".repeat(256) + "("))
    }

    @Test
    fun rule2NestedQuantifier() {
        for (pattern in listOf(
            "(a+)+", "(a*)*", "(a+)*", "(a*){2,5}", "(?:a+){2}", "([a-z]*)*", "(a|b+)+", "((?:a+))+", """(\d+){2,}""",
        )) {
            assertEquals(NESTED_QUANTIFIER, code(pattern), pattern)
        }
        for (pattern in listOf("(?:ab+)?c", "(a+){0,1}", """(\d{1,3}){1,4}""", "(a{1,2})+")) {
            assertNull(code(pattern), pattern)
        }
    }

    @Test
    fun rule3OverlappingAlternation() {
        for (pattern in listOf("(a|ab)+", "(a|ab)*c", """(\d|[0-5])+""", """(\w|\d)+""", "([a-m]|[g-z])*")) {
            assertEquals(OVERLAPPING_ALTERNATION, code(pattern), pattern)
        }
        for (pattern in listOf("(a|b)*c", "(cat|dog)+", "(a|ab)", "(a|ab)?", """(\d|[a-f])+""")) {
            assertNull(code(pattern), pattern)
        }
    }

    @Test
    fun rule4AdjacentOverlap() {
        for (pattern in listOf(
            """\d+\d+""", ".*.*", """\d+\s*\d+""", """\w+\d+""", "a+a+", ".*a*.*", """\s*.*""", """(\d+)(\d+)""",
            """\d+\b\d+""",
        )) {
            assertEquals(ADJACENT_OVERLAP, code(pattern), pattern)
        }
        for (pattern in listOf(
            """\w+\s+\w+""", """^[a-z]+@[a-z]+\.com$""", """^(?=.*\d).{8,}$""", """\d+-\d+""", """[a-z]+\d+""",
        )) {
            assertNull(code(pattern), pattern)
        }
    }

    @Test
    fun analysisHelpers() {
        val tree = parseRegexSubset("""((?:a?b)+)(?=\d+)""").getOrThrow()
        assertFalse(nullable(tree))
        assertEquals(listOf(r(0x61, 0x62)), first(tree))
        assertEquals(listOf(r(0x61, 0x62)), chars(tree))
        assertTrue(hasUnbounded(tree))

        val grouped = parseRegexSubset("(((a)))").getOrThrow()
        assertTrue(unwrap(grouped) is Node.CharSet)
        assertNull(checkRegexSafety(grouped))

        val merged = normalizeRanges(listOf(r(10, 5), r(0xD7FE, 0xE001), r(1, 3), r(4, 6)))
        assertEquals(listOf(r(1, 6), r(0xD7FE, 0xD7FF), r(0xE000, 0xE001)), merged)
        assertTrue(complementRanges(listOf(r(0, 0x10FFFF))).isEmpty())
        assertTrue(rangesOverlap(listOf(r(1, 5)), listOf(r(5, 9))))
        assertFalse(rangesOverlap(listOf(r(1, 4)), listOf(r(5, 9))))
    }

    @Test
    fun matchingSemantics() {
        assertFalse(matches("^abc$", "abc\n"))
        assertFalse(matches("""^\d+$""", "١٢٣"))
        assertFalse(matches("""^\w+$""", "café"))
        assertFalse(matches("""\b""", "é"))
        assertTrue(matches("""\B""", "é"))
        assertTrue(matches("^.$", "😀"))
        assertTrue(matches("""^\u{1F600}+$""", "😀😀"))
    }

    @Test
    fun valueCap() {
        assertTrue(matches("^a+$", "a".repeat(4096)))
        assertFalse(matches("^a+$", "a".repeat(4097)))
        assertTrue(matches("^😀+$", "😀".repeat(4096)))
        assertFalse(matches("^😀+$", "😀".repeat(4097)))
        // Pattern errors win over the value cap.
        assertEquals(NESTED_QUANTIFIER, assertFailsWith<RegexError> { regexTest("(a+)+", "a".repeat(4097)) }.code)
    }

    @Test
    fun conformanceFunctionsYaml() {
        val ok = listOf(
            Triple("^[0-9]+$", "12345", true),
            Triple("^[0-9]+$", "abc", false),
            Triple("^abc$", "abc\n", false),
            Triple("^\\d+$", "١٢٣", false),
            Triple("^\\w+$", "café", false),
            Triple("^a.b$", "a\nb", false),
            Triple("^abc$", "ABC", false),
            Triple("\\b", "é", false),
            Triple("abc", "xxabcxx", true),
            Triple("^.$", "😀", true),
            Triple("^\\u{1F600}+$", "😀😀", true),
            Triple("(?:ab+)?c", "abbc", true),
            Triple("(a|b)*c", "abac", true),
            Triple("\\w+\\s+\\w+", "hello world", true),
            Triple("^[a-z]+@[a-z]+\\.com$", "ada@example.com", true),
            Triple("^(?=.*\\d).{8,}$", "secret42", true),
        )
        for ((pattern, value, expected) in ok) assertEquals(expected, matches(pattern, value), "$pattern on $value")
        val a256 = "a".repeat(256)
        assertTrue(matches(a256, a256))
        assertTrue(matches("^a+$", "a".repeat(4096)))
        assertFalse(matches("^a+$", "a".repeat(4097)))

        val err = listOf(
            Triple("[invalid(", "abc", UNSUPPORTED_SYNTAX),
            Triple("(a)\\1", "aa", UNSUPPORTED_SYNTAX),
            Triple("(?<=a)b", "ab", UNSUPPORTED_SYNTAX),
            Triple("(?<n>a)", "a", UNSUPPORTED_SYNTAX),
            Triple("(?i)a", "a", UNSUPPORTED_SYNTAX),
            Triple("\\p{L}", "a", UNSUPPORTED_SYNTAX),
            Triple("(a+)+$", "aaa", NESTED_QUANTIFIER),
            Triple("(a*){2,5}", "aaa", NESTED_QUANTIFIER),
            Triple("(a|ab)*c", "abc", OVERLAPPING_ALTERNATION),
            Triple("(\\d|[0-5])+", "123", OVERLAPPING_ALTERNATION),
            Triple("\\d+\\d+", "12", ADJACENT_OVERLAP),
            Triple("\\d+\\s*\\d+", "12", ADJACENT_OVERLAP),
        )
        for ((pattern, value, expected) in err) {
            val error = assertFailsWith<RegexError>(pattern) { regexTest(pattern, value) }
            assertEquals(expected, error.code, pattern)
            assertTrue(error.message.contains(expected))
        }
        assertEquals(PATTERN_TOO_LONG, assertFailsWith<RegexError> { regexTest("a".repeat(257), "a") }.code)
    }

    @Test
    fun matcherEcmascriptSemantics() {
        val cases = listOf(
            Triple("", "", true),
            Triple("", "x", true),
            Triple("abc", "ab", false),
            Triple("^(?:cat|dog)s?$", "dogs", true),
            Triple("^(?:cat|dog)s?$", "cow", false),
            Triple("""^(?!.*\s).+$""", "abc", true),
            Triple("""^(?!.*\s).+$""", "a b", false),
            Triple("^(?=a)a", "ab", true),
            Triple("^(?=b)a", "ab", false),
            Triple("""^(?=.*[A-Z])(?=.*\d)[A-Za-z\d]{8,}$""", "Passw0rdX", true),
            Triple("""^(?=.*[A-Z])(?=.*\d)[A-Za-z\d]{8,}$""", "password1", false),
            Triple("""^\s$""", "\u2028", true),
            Triple("""^\s$""", "\uFEFF", true),
            Triple("""^\s$""", "\u0085", false),
            Triple("""^\S$""", "x", true),
            Triple("^.$", "\r", false),
            Triple("^.$", "\u2029", false),
            Triple("^.$", "\u0085", true),
            Triple("""^\D\W$""", "x-", true),
            Triple("[^0-9]", "5", false),
            Triple("[^0-9]", "x", true),
            Triple("""^[\x20-\x7E\u00A0-\u00FF]+$""", "héllo", true),
            Triple("""^[\x20-\x7E\u00A0-\u00FF]+$""", "日", false),
            Triple("""^\d{3}-\d{4}$""", "555-1234", true),
            Triple("""^\d{3}-\d{4}$""", "55-1234", false),
            Triple("""\bword\b""", "a word.", true),
            Triple("""\bword\b""", "swordfish", false),
            Triple("""\Binner\B""", "winners", true),
            Triple("""\Binner\B""", "inner", false),
            Triple("""^\b$""", "", false),
            Triple("""^\B$""", "", true),
            Triple("""[\b]""", "\u0008", true),
            Triple("""\0""", "\u0000", true),
            Triple("""^\t\n\v\f\r$""", "\t\n\u000B\u000C\r", true),
            Triple("""^\^\$\\\.\*\+\?\(\)\[\]\{\}\|\/$""", """^$\.*+?()[]{}|/""", true),
            Triple("""^[\-]$""", "-", true),
            Triple("^[-a-z]+$", "a-z", true),
            Triple("^a+?$", "aaa", true),
            Triple("^a{2,3}?$", "aaa", true),
            Triple("^a{2,3}?$", "aaaa", false),
            Triple("^(?:ab){2}$", "abab", true),
            Triple("^(?:ab){2}$", "ab", false),
            Triple("^a{0}$", "", true),
            Triple("^(?:a?)*$", "aaa", true),
            Triple("^(?:a?)*$", "aab", false),
            Triple("^(?:a?){3,}$", "", true),
            Triple("^(?:(?=a))*a$", "a", true),
            Triple("^(?:a|b){1,65535}$", "abba", true),
            Triple("^(?:a{100}){3}$", "a".repeat(300), true),
            Triple("^(?:a{100}){3}$", "a".repeat(299), false),
            Triple("^(?:a|ab)(?:c|bcd)$", "abcd", true),
            Triple("^(?:a{1,2})+$", "aaaaa", true),
            Triple("^(?=(a+))a*b$", "aaab", true),
            Triple("^(?!(a+)b)a+c$", "aaac", true),
            Triple("ABC", "abc", false),
            Triple("""^\u{10FFFF}$""", "\uDBFF\uDFFF", true),
            Triple("^[😀-😂]$", "😁", true),
        )
        for ((pattern, value, expected) in cases) {
            assertEquals(expected, matches(pattern, value), "$pattern on $value")
        }
    }

    @Test
    fun lazyAndGreedyChooseAlternatives() {
        assertTrue(matches("^a*?b$", "aaab"))
        assertTrue(matches("^(?:a|b)*?c$", "ababc"))
        assertFalse(matches("^a??$", "aa"))
    }

    @Test
    fun regexIsReusable() {
        val re = SubsetRegex("""^[a-z]+\d$""")
        assertTrue(re.isMatch("abc1"))
        assertFalse(re.isMatch("abc"))
        assertTrue(re.isMatch("z9"))
    }
}
