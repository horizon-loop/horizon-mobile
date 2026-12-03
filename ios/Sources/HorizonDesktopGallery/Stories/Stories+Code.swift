#if os(macOS)
import HorizonCore
import HorizonDesktop
import SwiftUI

// CodeBlock and DiffReview (sections ai-code, ai-diff): the playground's `sections/ai.tsx` CodeDemo and DiffDemo.

/// The code section's `SNIPPET`.
private let snippet = """
fun post(invoice: Invoice): Receipt {
    val rate = rateTable.lookup(invoice.currency)
        ?: throw MissingRateException(invoice.currency)
    return ledger.record(invoice, rate)
}
"""

/// The code section's `PATCH`.
private let patch = """
@@ -41,3 +41,4 @@ fun post
-    val rate = rates[invoice.currency] ?: defaultRate
+    val rate = rateTable.lookup(invoice.currency)
+        ?: throw MissingRateException(invoice.currency)
     val amount = invoice.total.convert(rate)
"""

extension DesktopStories {
    @MainActor static var codeStories: [DesktopStory] {
        [
            DesktopStory("code-block", section: "ai-code", width: 592, height: 168) {
                CropFrame(\.surface, pad: 8) {
                    HzCodeBlock(code: snippet, language: "kotlin", filename: "InvoiceService.kt", showLineNumbers: true,
                                onApply: {}, onInsert: {})
                }
            },
            DesktopStory("code-block-diff", section: "ai-code", width: 592, height: 168) {
                CropFrame(\.surface, pad: 8) {
                    HzCodeBlock(code: patch, filename: "InvoiceService.kt", variant: .diff, showLineNumbers: true)
                }
            },
            DesktopStory("code-block-wrap", section: "ai-code", width: 592, height: 108) {
                CropFrame(\.surface, pad: 8) {
                    HzCodeBlock(code: "./build test --only InvoiceServiceTest --retries 2 --report-dir "
                                + "build/reports/tests --fail-fast --parallel",
                                language: "bash", wrap: true)
                }
            },
            DesktopStory("diff-review", section: "ai-diff", width: 784, height: 982) {
                CropFrame(\.surface, pad: 8) { HzDiffReview(files: demoDiff, onAcceptAll: {}, onRejectAll: {}) }
            },
            DesktopStory("diff-review-split", section: "ai-diff", width: 784, height: 1102) {
                CropFrame(\.surface, pad: 8) { HzDiffReview(files: demoDiff, defaultView: .split) }
            },
            DesktopStory("diff-review-decided", section: "ai-diff", width: 784, height: 266) {
                CropFrame(\.surface, pad: 8) { HzDiffReview(files: reviewed) }
            },
        ]
    }
}

/// A Kotlin line (web fixtures `kotlinLine`, `add`, `del`).
private func kt(_ text: String, _ diff: HzCodeLine.Diff? = nil) -> HzCodeLine {
    var line = HzSyntax.highlight(text, language: .kotlin).first ?? HzCodeLine([])
    line.diff = diff
    return line
}

private func add(_ text: String) -> HzCodeLine { kt(text, .add) }
private func del(_ text: String) -> HzCodeLine { kt(text, .remove) }

/// The diff section's plain line (`line()`): one unhighlighted token.
private func plain(_ text: String, _ diff: HzCodeLine.Diff? = nil) -> HzCodeLine {
    HzCodeLine(text.isEmpty ? [] : [HzCodeToken(text)], diff: diff)
}

/// Web `DEMO_DIFF`: the InvoiceService to RateTable refactor, 2 files, 3 hunks, +18 and −7.
private let demoDiff: [HzDiffFile] = [
    HzDiffFile("billing/InvoiceService.kt", kind: .kotlin, hunks: [
        HzDiffHunk("h1", header: "@@ -10,6 +10,5 @@ class InvoiceService", lines: [
            kt("class InvoiceService("),
            kt("    private val ledger: Ledger,"),
            del("    private val rates: Map<Currency, Rate>,"),
            del("    private val defaultRate: Rate = Rate.ONE,"),
            add("    private val rateTable: RateTable,"),
            kt(") {"),
            kt("    private val log = Logger.get<InvoiceService>()"),
        ]),
        HzDiffHunk("h2", header: "@@ -41,6 +40,8 @@ fun post", lines: [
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
        ]),
    ]),
    HzDiffFile("billing/RateTable.kt", kind: .kotlin, hunks: [
        HzDiffHunk("h3", header: "@@ -4,6 +4,16 @@ class RateTable", lines: [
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
        ]),
    ]),
]

/// The diff section's `REVIEWED`: one hunk accepted, one rejected, one pending.
private let reviewed: [HzDiffFile] = [
    HzDiffFile("billing/InvoiceService.kt", kind: .kotlin, hunks: [
        HzDiffHunk("a", header: "@@ -41,3 +41,4 @@ fun post",
                   lines: [plain("val rate = rates[invoice.currency]", .remove),
                           plain("val rate = rateTable.lookup(invoice.currency)", .add)],
                   status: .accepted),
        HzDiffHunk("b", header: "@@ -58,2 +59,3 @@ fun refund", lines: [plain("return ledger.reverse(receipt)", .add)],
                   status: .rejected),
        HzDiffHunk("c", header: "@@ -70,2 +72,3 @@ fun export",
                   lines: [plain("val rows = ledger.rows()"), plain("log.info(\"exporting\")", .add),
                           plain("return rows")]),
    ], added: 2, removed: 1),
]
#endif
