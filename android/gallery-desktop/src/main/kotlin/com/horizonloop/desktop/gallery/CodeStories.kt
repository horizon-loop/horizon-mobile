package com.horizonloop.desktop.gallery

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.HzCodeBlock
import com.horizonloop.desktop.HzCodeLanguage
import com.horizonloop.desktop.HzCodeLine
import com.horizonloop.desktop.HzCodeToken
import com.horizonloop.desktop.HzDiff
import com.horizonloop.desktop.HzDiffFile
import com.horizonloop.desktop.HzDiffHunk
import com.horizonloop.desktop.HzDiffHunkStatus
import com.horizonloop.desktop.HzDiffReview
import com.horizonloop.desktop.HzDiffView
import com.horizonloop.desktop.HzFileKind
import com.horizonloop.desktop.hzHighlight

/** The code section's `SNIPPET`. */
private val SNIPPET = """
    |fun post(invoice: Invoice): Receipt {
    |    val rate = rateTable.lookup(invoice.currency)
    |        ?: throw MissingRateException(invoice.currency)
    |    return ledger.record(invoice, rate)
    |}
""".trimMargin()

/** The code section's `PATCH`. */
private const val PATCH = "@@ -41,3 +41,4 @@ fun post\n-    val rate = rates[invoice.currency] ?: defaultRate\n+    val rate = rateTable.lookup(invoice.currency)\n+        ?: throw MissingRateException(invoice.currency)\n     val amount = invoice.total.convert(rate)"

/** A Kotlin line (web fixtures `kotlinLine`, `add`, `del`). */
private fun kt(text: String, diff: HzDiff? = null): HzCodeLine =
    (hzHighlight(text, HzCodeLanguage.Kotlin).firstOrNull() ?: HzCodeLine(emptyList())).copy(diff = diff)

private fun add(text: String) = kt(text, HzDiff.Add)
private fun del(text: String) = kt(text, HzDiff.Remove)

/** Web `DEMO_DIFF`: the InvoiceService to RateTable refactor, 2 files, 3 hunks, +18 and −7. */
private val DEMO_DIFF = listOf(
    HzDiffFile(
        "billing/InvoiceService.kt",
        listOf(
            HzDiffHunk(
                "h1", "@@ -10,6 +10,5 @@ class InvoiceService",
                listOf(
                    kt("class InvoiceService("),
                    kt("    private val ledger: Ledger,"),
                    del("    private val rates: Map<Currency, Rate>,"),
                    del("    private val defaultRate: Rate = Rate.ONE,"),
                    add("    private val rateTable: RateTable,"),
                    kt(") {"),
                    kt("    private val log = Logger.get<InvoiceService>()"),
                ),
            ),
            HzDiffHunk(
                "h2", "@@ -41,6 +40,8 @@ fun post",
                listOf(
                    kt("    fun post(invoice: Invoice): Receipt {"),
                    del("        val rate = rates[invoice.currency] ?: defaultRate"),
                    add("        val rate = rateTable.lookup(invoice.currency)"),
                    add("            ?: throw MissingRateException(invoice.currency)"),
                    kt("        val amount = invoice.total.convert(rate)"),
                    del("        ledger.record(invoice, amount)"),
                    del("        return Receipt(invoice.id, amount)"),
                    add("        val entry = ledger.record(invoice, amount)"),
                    add("        log.info(\"posted \" + invoice.id + \" at \" + rate.value)"),
                    add("        return Receipt(invoice.id, entry.amount)"),
                    kt("    }"),
                ),
            ),
        ),
        HzFileKind.Kotlin,
    ),
    HzDiffFile(
        "billing/RateTable.kt",
        listOf(
            HzDiffHunk(
                "h3", "@@ -4,6 +4,16 @@ class RateTable",
                listOf(
                    kt("    private val cache = HashMap<Currency, Rate>()"),
                    kt(""),
                    kt("    fun lookup(currency: Currency): Rate? {"),
                    del("        return cache[currency]"),
                    del("    }"),
                    add("        cache[currency]?.let { return it }"),
                    add("        val rate = source.fetch(currency) ?: return null"),
                    add("        cache[currency] = rate"),
                    add("        return rate"),
                    add("    }"),
                    add(""),
                    add("    /** Rate for the pair, or throws when none is published. */"),
                    add("    fun require(currency: Currency): Rate ="),
                    add("        lookup(currency) ?: throw MissingRateException(currency)"),
                    add(""),
                    add("    /** Drops every cached rate, used when the feed reconnects. */"),
                    add("    fun clear() = cache.clear()"),
                    kt("}"),
                ),
            ),
        ),
        HzFileKind.Kotlin,
    ),
)

/** The diff section's plain line (`line()`): one unhighlighted token. */
private fun plain(text: String, diff: HzDiff? = null) = HzCodeLine(if (text.isEmpty()) emptyList() else listOf(HzCodeToken(text)), diff = diff)

/** The diff section's `REVIEWED`: one hunk accepted, one rejected, one pending. */
private val REVIEWED = listOf(
    HzDiffFile(
        "billing/InvoiceService.kt",
        listOf(
            HzDiffHunk(
                "a", "@@ -41,3 +41,4 @@ fun post",
                listOf(plain("val rate = rates[invoice.currency]", HzDiff.Remove), plain("val rate = rateTable.lookup(invoice.currency)", HzDiff.Add)),
                HzDiffHunkStatus.Accepted,
            ),
            HzDiffHunk("b", "@@ -58,2 +59,3 @@ fun refund", listOf(plain("return ledger.reverse(receipt)", HzDiff.Add)), HzDiffHunkStatus.Rejected),
            HzDiffHunk(
                "c", "@@ -70,2 +72,3 @@ fun export",
                listOf(plain("val rows = ledger.rows()"), plain("log.info(\"exporting\")", HzDiff.Add), plain("return rows")),
            ),
        ),
        HzFileKind.Kotlin, added = 2, removed = 1,
    ),
)

/** Stories: code blocks and diff reviews (`playground/src/sections/ai.tsx` CodeDemo, DiffDemo). */
val codeStories: List<Story>
    get() = listOf(
        Story("code-block", 592, 168) {
            SurfacePick {
                HzCodeBlock(
                    SNIPPET, Modifier.width(576.dp), language = HzCodeLanguage.Kotlin, filename = "InvoiceService.kt",
                    showLineNumbers = true, onApply = {}, onInsert = {},
                )
            }
        },
        Story("code-block-diff", 592, 168) {
            SurfacePick {
                HzCodeBlock(PATCH, Modifier.width(576.dp), language = HzCodeLanguage.Diff, filename = "InvoiceService.kt", showLineNumbers = true)
            }
        },
        Story("code-block-wrap", 592, 108) {
            SurfacePick {
                HzCodeBlock(
                    "./build test --only InvoiceServiceTest --retries 2 --report-dir build/reports/tests --fail-fast --parallel",
                    Modifier.width(576.dp), language = HzCodeLanguage.Bash, wrap = true,
                )
            }
        },
        Story("diff-review", 784, 982) {
            SurfacePick { HzDiffReview(DEMO_DIFF, Modifier.width(768.dp), onAcceptAll = {}, onRejectAll = {}) }
        },
        Story("diff-review-split", 784, 1102) {
            SurfacePick { HzDiffReview(DEMO_DIFF, Modifier.width(768.dp), defaultView = HzDiffView.Split) }
        },
        Story("diff-review-decided", 784, 266) {
            SurfacePick { HzDiffReview(REVIEWED, Modifier.width(768.dp)) }
        },
    )
