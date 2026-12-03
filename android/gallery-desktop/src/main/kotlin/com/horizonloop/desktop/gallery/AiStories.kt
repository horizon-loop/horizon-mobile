package com.horizonloop.desktop.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.HzAttachment
import com.horizonloop.desktop.HzChatMessageData
import com.horizonloop.desktop.HzChatRole
import com.horizonloop.desktop.HzChatThread
import com.horizonloop.desktop.HzControlState
import com.horizonloop.desktop.HzDefaultCommands
import com.horizonloop.desktop.HzDefaultMentions
import com.horizonloop.desktop.HzFileKind
import com.horizonloop.desktop.HzModelPicker
import com.horizonloop.desktop.HzPermissionAction
import com.horizonloop.desktop.HzPermissionPrompt
import com.horizonloop.desktop.HzPlanChecklist
import com.horizonloop.desktop.HzPlanItem
import com.horizonloop.desktop.HzPlanStatus
import com.horizonloop.desktop.HzPlanVariant
import com.horizonloop.desktop.HzPromptComposer
import com.horizonloop.desktop.HzRisk
import com.horizonloop.desktop.HzStepStatus
import com.horizonloop.desktop.HzTheme
import com.horizonloop.desktop.HzThought
import com.horizonloop.desktop.HzThoughtStep
import com.horizonloop.desktop.HzToolResultKind
import com.horizonloop.desktop.HzToolRun
import com.horizonloop.desktop.HzToolRunData
import com.horizonloop.desktop.HzToolStatus
import com.horizonloop.desktop.hzDepth
import com.horizonloop.desktop.tokens.HzDesktopTokens

/** Web `DEMO_ANSWER`. */
val DEMO_ANSWER = """
    |I moved the rate handling in **InvoiceService.kt** onto `RateTable`. `post()` now fails fast when a rate is missing instead of falling back to 1.0.
    |
    |### What changed
    |
    |- Removed the inline rate map and the `defaultRate` fallback
    |- `post()` calls `rateTable.lookup(currency)` and throws `MissingRateException`
    |- Added a test for the missing-rate path
    |
    |```kotlin
    |fun post(invoice: Invoice): Receipt {
    |    val rate = rateTable.lookup(invoice.currency)
    |        ?: throw MissingRateException(invoice.currency)
    |    return ledger.record(invoice, rate)
    |}
    |```
    |
    || File | Change |
    ||---|---|
    || InvoiceService.kt | use RateTable |
    || InvoiceServiceTest.kt | missing-rate test |
    |
    |> A missing rate used to be silent. Check the ledger export before deploying.
    |
    |Details are in the [rate table notes](https://docs.example.com/billing/rate-table).
""".trimMargin()

private const val EDIT_DIFF = "@@ InvoiceService.kt\n-    val rate = rates[invoice.currency] ?: defaultRate\n+    val rate = rateTable.lookup(invoice.currency)\n+        ?: throw MissingRateException(invoice.currency)"

/** Web `DEMO_TOOL_CALLS` (first two) as the default conversation uses them. */
private val DEMO_TOOL_CALLS = listOf(
    HzToolRunData(
        "t1", "read_file", "Read InvoiceService.kt", HzToolStatus.Success, 120,
        args = listOf("path" to "billing/InvoiceService.kt", "lines" to "1-214"),
        result = "class InvoiceService(\n    private val ledger: Ledger,\n    private val rateTable: RateTable,\n) {\n    fun post(invoice: Invoice): Receipt {",
        resultKind = HzToolResultKind.Code,
    ),
    HzToolRunData(
        "t2", "edit_file", "Edit InvoiceService.kt", HzToolStatus.Success, 340,
        args = listOf("path" to "billing/InvoiceService.kt", "replacements" to "1"), result = EDIT_DIFF, resultKind = HzToolResultKind.Diff,
    ),
)

/** Web `DEMO_MESSAGES`: a refactor request, then Apollo thinks, reads and edits, and answers. */
val DEMO_MESSAGES = listOf(
    HzChatMessageData(
        "m1", HzChatRole.User, "Refactor InvoiceService to use RateTable and fail fast when a rate is missing.",
        attachments = listOf(HzAttachment("a1", "InvoiceService.kt", HzFileKind.Kotlin, tokens = 1850)), createdAt = "10:42",
    ),
    HzChatMessageData(
        "m2", HzChatRole.Assistant, DEMO_ANSWER, model = "Apollo Deep", createdAt = "10:42",
        thinking = HzThought(
            steps = listOf(
                HzThoughtStep("read", "Reading InvoiceService.kt", HzStepStatus.Done),
                HzThoughtStep("find", "Finding RateTable usages", HzStepStatus.Done),
                HzThoughtStep("plan", "Planning the edit", HzStepStatus.Done),
            ),
            elapsedMs = 8000,
        ),
        toolCalls = DEMO_TOOL_CALLS,
    ),
)

/** The composer story's `ATTACHED`. */
private val ATTACHED = listOf(
    HzAttachment("1", "InvoiceService.kt", HzFileKind.Kotlin, tokens = 1850),
    HzAttachment("2", "RateTable.kt", HzFileKind.Kotlin, tokens = 640),
    HzAttachment("3", "ledger-export.png", size = "48 KB"),
)

/** The tools story's `TOOL_STATES` and `EXPANDED`. */
private val TOOL_STATES = listOf(
    HzToolRunData("p", "search", "Search for defaultRate", HzToolStatus.Pending),
    HzToolRunData("r", "web", "Fetch the rate table notes", HzToolStatus.Running),
    HzToolRunData("s", "read_file", "Read RateTable.kt", HzToolStatus.Success, 90),
    HzToolRunData("e", "bash", "./build test --only InvoiceServiceTest", HzToolStatus.Error, 5100),
    HzToolRunData("d", "edit_file", "Edit LedgerExport.kt", HzToolStatus.Denied),
)
private val EXPANDED = HzToolRunData(
    "x", "edit_file", "Edit InvoiceService.kt", HzToolStatus.Success, 340,
    args = listOf("path" to "billing/InvoiceService.kt", "replacements" to "1"), result = EDIT_DIFF, resultKind = HzToolResultKind.Diff,
)

/** Web `PermissionPrompt` `DEFAULT_ACTION`. */
val DEFAULT_ACTION = HzPermissionAction(
    "bash", "Run the InvoiceService tests", "./build test --only InvoiceServiceTest", listOf("billing/InvoiceServiceTest.kt"), HzRisk.Medium,
)

/** Web `DEMO_PLAN`. */
private val DEMO_PLAN = listOf(
    HzPlanItem("p1", "Read InvoiceService and its call sites", HzPlanStatus.Done),
    HzPlanItem("p2", "Replace the inline rate map with RateTable.lookup", HzPlanStatus.Done, "billing/InvoiceService.kt"),
    HzPlanItem("p3", "Throw MissingRateException when a rate is absent", HzPlanStatus.Active, "Editing post()"),
    HzPlanItem("p4", "Add a test for the missing-rate path"),
    HzPlanItem("p5", "Run InvoiceServiceTest"),
)

/** The plan story's `PLAN_STATES`: every status, with a nested step. */
private val PLAN_STATES = listOf(
    HzPlanItem("a", "Read InvoiceService.kt", HzPlanStatus.Done),
    HzPlanItem("b", "Drop the defaultRate fallback", HzPlanStatus.Skipped, "Still used by the export job"),
    HzPlanItem(
        "c", "Update the call sites", HzPlanStatus.Active,
        children = listOf(
            HzPlanItem("c1", "billing/InvoiceService.kt", HzPlanStatus.Done),
            HzPlanItem("c2", "billing/LedgerExport.kt", HzPlanStatus.Active),
        ),
    ),
    HzPlanItem("d", "Run InvoiceServiceTest", HzPlanStatus.Failed, "1 failing"),
    HzPlanItem("e", "Summarise the change"),
)

/** A theme block's pick on the surface: the element 8 in from the corner. */
@Composable
internal fun SurfacePick(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(HzTheme.colors.surface).padding(8.dp)) { content() }
}

/** Stories: chat, composer, model picker, tool runs, permission prompt (`playground/src/sections/ai.tsx`). */
val aiStories: List<Story>
    get() = listOf(
        Story("chat-thread", 1160, 656) {
            SurfacePick {
                val shape = RoundedCornerShape(HzDesktopTokens.Radius.card)
                Column(Modifier.size(1144.dp, 640.dp).hzDepth(HzTheme.shadows.elevation1, shape, HzTheme.colors.surface).clip(shape)) {
                    HzChatThread(DEMO_MESSAGES, Modifier.weight(1f).fillMaxWidth(), autoScroll = false)
                    Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) { HzPromptComposer() }
                }
            }
        },
        Story("prompt-composer", 592, 118) {
            SurfacePick { HzPromptComposer(Modifier.width(576.dp)) }
        },
        Story("prompt-composer-slash", 592, 392) {
            SurfacePick {
                Column(Modifier.width(576.dp)) {
                    Spacer(Modifier.height(240.dp))
                    HzPromptComposer(
                        text = rememberTextFieldState("/te"), state = HzControlState.Focused,
                        commands = HzDefaultCommands, mentions = HzDefaultMentions, defaultAttachments = ATTACHED,
                    )
                }
            }
        },
        Story("model-picker", 592, 290) {
            SurfacePick {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
                    HzModelPicker(defaultOpen = true)
                    HzModelPicker(compact = true)
                }
            }
        },
        Story("tool-run", 592, 220) {
            SurfacePick {
                Column(Modifier.width(576.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (call in TOOL_STATES) HzToolRun(call, Modifier.fillMaxWidth())
                }
            }
        },
        Story("tool-run-expanded", 592, 278) {
            SurfacePick { HzToolRun(EXPANDED, Modifier.width(576.dp), defaultOpen = true) }
        },
        Story("plan-checklist", 592, 226) {
            SurfacePick { HzPlanChecklist(DEMO_PLAN, Modifier.width(576.dp), title = "Plan") }
        },
        Story("plan-checklist-states", 592, 284) {
            SurfacePick { HzPlanChecklist(PLAN_STATES, Modifier.width(576.dp), title = "Refactor plan", onToggle = {}) }
        },
        Story("plan-checklist-capsules", 592, 117) {
            SurfacePick {
                HzPlanChecklist(
                    PLAN_STATES.filter { it.children.isEmpty() }, Modifier.width(576.dp), title = "Refactor plan",
                    variant = HzPlanVariant.Capsules,
                )
            }
        },
        Story("permission-prompt", 592, 240) {
            SurfacePick {
                HzPermissionPrompt(
                    DEFAULT_ACTION, Modifier.width(576.dp),
                    description = "The run checks the InvoiceService change. Nothing is written outside the workspace.",
                )
            }
        },
        Story("permission-prompt-high-risk", 592, 240) {
            SurfacePick {
                HzPermissionPrompt(
                    HzPermissionAction(
                        "bash", "Discard local edits", "git reset --hard HEAD",
                        listOf("billing/InvoiceService.kt", "billing/RateTable.kt"), HzRisk.High,
                    ),
                    Modifier.width(576.dp),
                    title = "Apollo wants to reset the working tree",
                    description = "Uncommitted changes in billing/ will be discarded.",
                )
            }
        },
    )
