package com.horizonloop.desktop.gallery

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.horizonloop.desktop.HzCommandPalette
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.HzAgentState
import com.horizonloop.desktop.HzAgentStatus
import com.horizonloop.desktop.HzAppFrame
import com.horizonloop.desktop.HzAttachment
import com.horizonloop.desktop.HzAvatar
import com.horizonloop.desktop.HzAvatarSize
import com.horizonloop.desktop.HzBadge
import com.horizonloop.desktop.HzBadgeSize
import com.horizonloop.desktop.HzBottomTool
import com.horizonloop.desktop.HzBreadcrumb
import com.horizonloop.desktop.HzBreadcrumbs
import com.horizonloop.desktop.HzBreadcrumbsSize
import com.horizonloop.desktop.HzButton
import com.horizonloop.desktop.HzButtonVariant
import com.horizonloop.desktop.HzCard
import com.horizonloop.desktop.HzCardPadding
import com.horizonloop.desktop.HzChatMessageData
import com.horizonloop.desktop.HzChatRole
import com.horizonloop.desktop.HzChatThread
import com.horizonloop.desktop.HzCodeEditor
import com.horizonloop.desktop.HzCodeLanguage
import com.horizonloop.desktop.HzColumn
import com.horizonloop.desktop.HzColumnAlign
import com.horizonloop.desktop.HzContextMeter
import com.horizonloop.desktop.HzDataGrid
import com.horizonloop.desktop.HzDialog
import com.horizonloop.desktop.HzDialogSize
import com.horizonloop.desktop.HzDialogStage
import com.horizonloop.desktop.HzDiff
import com.horizonloop.desktop.HzDiffFile
import com.horizonloop.desktop.HzDiffReview
import com.horizonloop.desktop.HzDockPanel
import com.horizonloop.desktop.HzDockPanelTab
import com.horizonloop.desktop.HzEditorTab
import com.horizonloop.desktop.HzEditorTabs
import com.horizonloop.desktop.HzFileKind
import com.horizonloop.desktop.HzFlowDirection
import com.horizonloop.desktop.HzFlowEdge
import com.horizonloop.desktop.HzFlowKind
import com.horizonloop.desktop.HzFlowNode
import com.horizonloop.desktop.HzFlowStatus
import com.horizonloop.desktop.HzFormField
import com.horizonloop.desktop.HzGridDensity
import com.horizonloop.desktop.HzIcon
import com.horizonloop.desktop.HzIcons
import com.horizonloop.desktop.HzInsight
import com.horizonloop.desktop.HzInsightCarousel
import com.horizonloop.desktop.HzMention
import com.horizonloop.desktop.HzModelOption
import com.horizonloop.desktop.HzModelPicker
import com.horizonloop.desktop.HzParameterField
import com.horizonloop.desktop.HzParameterOption
import com.horizonloop.desktop.HzParameterPanel
import com.horizonloop.desktop.HzPathBar
import com.horizonloop.desktop.HzPermissionAction
import com.horizonloop.desktop.HzPermissionPrompt
import com.horizonloop.desktop.HzProblem
import com.horizonloop.desktop.HzProblemsList
import com.horizonloop.desktop.HzPromptComposer
import com.horizonloop.desktop.HzRisk
import com.horizonloop.desktop.HzRunControl
import com.horizonloop.desktop.HzSearchField
import com.horizonloop.desktop.HzSegmentedControl
import com.horizonloop.desktop.HzSegmentedOption
import com.horizonloop.desktop.HzSessionItem
import com.horizonloop.desktop.HzSessionList
import com.horizonloop.desktop.HzSettingsLayout
import com.horizonloop.desktop.HzSettingsNode
import com.horizonloop.desktop.HzSeverity
import com.horizonloop.desktop.HzSheet
import com.horizonloop.desktop.HzSidebar
import com.horizonloop.desktop.HzSidebarItem
import com.horizonloop.desktop.HzSidebarSection
import com.horizonloop.desktop.HzSize
import com.horizonloop.desktop.HzSlashCommand
import com.horizonloop.desktop.HzSort
import com.horizonloop.desktop.HzStatus
import com.horizonloop.desktop.HzStatusBar
import com.horizonloop.desktop.HzStatusBarItem
import com.horizonloop.desktop.HzStatusDot
import com.horizonloop.desktop.HzStepStatus
import com.horizonloop.desktop.HzSwitch
import com.horizonloop.desktop.HzSwitchSize
import com.horizonloop.desktop.HzTerminal
import com.horizonloop.desktop.HzTerminalLine
import com.horizonloop.desktop.HzTerminalTone
import com.horizonloop.desktop.HzText
import com.horizonloop.desktop.HzTheme
import com.horizonloop.desktop.HzThought
import com.horizonloop.desktop.HzThoughtStep
import com.horizonloop.desktop.HzTitleBar
import com.horizonloop.desktop.HzToastData
import com.horizonloop.desktop.HzToastPosition
import com.horizonloop.desktop.HzToaster
import com.horizonloop.desktop.HzToasterState
import com.horizonloop.desktop.HzTokenUsage
import com.horizonloop.desktop.HzTone
import com.horizonloop.desktop.HzToolRunData
import com.horizonloop.desktop.HzToolStatus
import com.horizonloop.desktop.HzTree
import com.horizonloop.desktop.HzType
import com.horizonloop.desktop.HzVcsMarker
import com.horizonloop.desktop.HzWorkflowGraph
import com.horizonloop.desktop.hzDiffHunk
import com.horizonloop.desktop.hzHighlight
import com.horizonloop.desktop.rememberHzAppFrameState
import com.horizonloop.desktop.rememberHzDataGridState

// ---------------------------------------------------------------------------------------------------------------
// Shared
// ---------------------------------------------------------------------------------------------------------------

/** The playground's bare screen section: `bg-hz-canvas p-3` at the 1440 x 900 viewport. */
@Composable
private fun ScreenFrame(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(HzTheme.colors.canvas).padding(12.dp)) { content() }
}

/** Apollo's tiers as the screens list them (`MODELS`, `MODEL_TIERS`). */
private val MODEL_TIERS = listOf(
    HzModelOption("apollo-deep", "Apollo Deep", "Hardest refactors and long investigations", "200K", "Most capable", 1, 3),
    HzModelOption("apollo-balanced", "Apollo Balanced", "Everyday edits, reviews and tests", "200K", null, 2, 2),
    HzModelOption("apollo-fast", "Apollo Fast", "Quick questions and small fixes", "128K", "Fastest", 3, 1),
)

// ---------------------------------------------------------------------------------------------------------------
// IDE (playground `AdeScreen`)
// ---------------------------------------------------------------------------------------------------------------

private val COMMANDS = listOf(
    HzSlashCommand("explain", "Explain the selected code"),
    HzSlashCommand("fix", "Fix the failing test or error"),
    HzSlashCommand("test", "Write tests for this file"),
    HzSlashCommand("refactor", "Restructure without changing behaviour"),
)
private val MENTIONS = listOf(
    HzMention("m-invoice", "InvoiceService.kt", HzFileKind.Kotlin, "billing/"),
    HzMention("m-rate", "RateTable.kt", HzFileKind.Kotlin, "billing/"),
    HzMention("m-readme", "README.md", HzFileKind.Md),
)

/** The file in the editor; line 6 is the caret line, mid-edit under the lookup, with the ghost suggestion. */
private val SOURCE = listOf(
    "package billing.service",
    "",
    "class InvoiceService(private val rateTable: RateTable) {",
    "    fun post(invoice: Invoice): Receipt {",
    "        val rate = rateTable.lookup(invoice.currency)",
    "            ",
    "        val total = invoice.lines.sumOf { it.minor } * rate",
    "        return ledger.record(invoice.id, total)",
    "    }",
    "",
    "    fun refund(receipt: Receipt) = ledger.reverse(receipt)",
    "}",
).joinToString("\n")

private val LINES = hzHighlight(SOURCE, HzCodeLanguage.Kotlin).mapIndexed { i, line ->
    when (i) {
        4 -> line.copy(marker = HzVcsMarker.Modified)
        5 -> line.copy(ghost = "?: throw MissingRateException()", marker = HzVcsMarker.Added)
        else -> line
    }
}

private val ATTACHMENTS = listOf(
    HzAttachment("f1", "InvoiceService.kt", HzFileKind.Kotlin, tokens = 1240),
    HzAttachment("f2", "RateTable.kt", HzFileKind.Kotlin, tokens = 1850),
)

private val MESSAGES = listOf(
    HzChatMessageData("u1", HzChatRole.User, "Use RateTable in post(); fail on a missing rate.", createdAt = "10:42"),
    HzChatMessageData(
        "a1", HzChatRole.Assistant,
        "```kotlin\nval rate = rateTable.lookup(invoice.currency)\n```\n\nNext: throw `MissingRateException`, then run",
        streaming = true, model = "Apollo Balanced", createdAt = "10:42",
        thinking = HzThought(
            steps = listOf(
                HzThoughtStep("read", "Reading InvoiceService.kt", HzStepStatus.Done),
                HzThoughtStep("usages", "Finding RateTable usages", HzStepStatus.Done),
                HzThoughtStep("plan", "Planning the edit", HzStepStatus.Done),
            ),
            elapsedMs = 6000, defaultCollapsed = true,
        ),
        toolCalls = listOf(HzToolRunData("t2", "edit_file", "Edit InvoiceService.kt", HzToolStatus.Running)),
    ),
)

private val DIFF = listOf(
    HzDiffFile(
        "billing/service/InvoiceService.kt",
        listOf(
            hzDiffHunk(
                "h1", 4, 4, "class InvoiceService",
                listOf(
                    null to "    fun post(invoice: Invoice): Receipt {",
                    HzDiff.Remove to "        val rate = rates[invoice.currency]",
                    HzDiff.Add to "        val rate = rateTable.lookup(invoice.currency)",
                    null to "        val total = invoice.lines.sumOf { it.minor } * rate",
                ),
            ),
        ),
        HzFileKind.Kotlin,
    ),
    HzDiffFile(
        "billing/service/InvoiceServiceTest.kt",
        listOf(
            hzDiffHunk(
                "h2", 31, 31, "class InvoiceServiceTest",
                listOf(
                    null to "    @Test fun `rounds half up`() { /* ... */ }",
                    HzDiff.Add to "    @Test fun `missing rate throws MissingRateException`() {",
                    HzDiff.Add to "        assertFailsWith<MissingRateException> { service.post(invoiceIn(\"XTS\")) }",
                    HzDiff.Add to "    }",
                ),
            ),
        ),
        HzFileKind.Kotlin,
    ),
)

private val IDE_TERMINAL = listOf(
    HzTerminalLine("./build test --only InvoiceServiceTest", prompt = true),
    HzTerminalLine("Compiling 14 sources", HzTerminalTone.Muted),
    HzTerminalLine("✓ InvoiceServiceTest › posts a converted line item  (42 ms)", HzTerminalTone.Success),
    HzTerminalLine("✓ InvoiceServiceTest › rounds half up  (18 ms)", HzTerminalTone.Success),
    HzTerminalLine("✗ InvoiceServiceTest › missing rate throws MissingRateException", HzTerminalTone.Danger),
    HzTerminalLine("    expected MissingRateException, but nothing was thrown", HzTerminalTone.Danger),
    HzTerminalLine("    at InvoiceService.post (InvoiceService.kt:5)", HzTerminalTone.Muted),
    HzTerminalLine("3 checks · 2 ok · 1 failed", HzTerminalTone.Info),
)

private val PROBLEMS = listOf(
    HzProblem("p1", HzSeverity.Error, "Expected MissingRateException, but nothing was thrown", "InvoiceServiceTest.kt", 34, source = "test"),
    HzProblem("p2", HzSeverity.Warning, "Result of rateTable.lookup() may be null", "InvoiceService.kt", 5, source = "compiler", quickFix = "Throw MissingRateException"),
    HzProblem("p3", HzSeverity.Info, "Parameter 'receipt' could be a value class", "InvoiceService.kt", 11, source = "lint"),
)

private val IDE_TABS = listOf(
    HzEditorTab("invoice", "InvoiceService.kt", HzFileKind.Kotlin, dirty = true),
    HzEditorTab("rates", "RateTable.kt", HzFileKind.Kotlin),
    HzEditorTab("json", "rates.json", HzFileKind.Json, preview = true),
    HzEditorTab("readme", "README.md", HzFileKind.Md, pinned = true),
)

/** The IDE with an Apollo chat docked on the right (web `AdeScreen`). Everything is prop-driven; nothing runs. */
@Composable
fun AdeScreen(onSettings: () -> Unit = {}) {
    val frame = rememberHzAppFrameState(leftWidth = 220.dp, rightWidth = 460.dp)
    var tab by remember { mutableStateOf("invoice") }
    var review by remember { mutableStateOf(false) }
    val text = rememberTextFieldState()
    var attachments by remember { mutableStateOf(ATTACHMENTS) }
    val tool = frame.bottomTool
    HzDialogStage(Modifier.fillMaxSize()) {
        ScreenFrame {
            HzAppFrame(
                Modifier.fillMaxSize(),
                state = frame,
                titleBar = {
                    HzTitleBar(
                        project = "kotlin-service", branch = "feature/rate-table", aiActive = true, onStop = {}, onSettings = onSettings,
                        runWidget = { HzRunControl(configurations = CONFIGURATIONS) },
                    )
                },
                left = { HzDockPanel("Files") { HzTree(DEFAULT_NODES, Modifier.fillMaxWidth(), defaultExpanded = DEFAULT_EXPANDED, defaultSelected = DEFAULT_SELECTED, label = "Files") } },
                right = {
                    HzDockPanel(
                        "Apollo", scroll = false,
                        tools = {
                            HzButton("Review changes (2)", { review = true }, size = HzSize.Sm, leading = { HzIcon(HzIcons.Diff) })
                        },
                    ) {
                        Column(Modifier.fillMaxSize()) {
                            HzAgentStatus(
                                HzAgentState.Acting, Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
                                detail = "Editing InvoiceService.kt", model = "apollo-balanced", elapsedMs = 42_000,
                            )
                            HzChatThread(
                                MESSAGES, Modifier.weight(1f).fillMaxWidth(),
                                footer = {
                                    HzPermissionPrompt(
                                        HzPermissionAction("bash", "Run the InvoiceService tests", "./build test --only InvoiceServiceTest", risk = HzRisk.Medium),
                                    )
                                },
                            )
                            Box(Modifier.padding(12.dp)) {
                                HzPromptComposer(
                                    text = text, commands = COMMANDS, mentions = MENTIONS, models = MODEL_TIERS, defaultModel = "apollo-balanced",
                                    attachments = attachments, onAttachmentsChange = { attachments = it },
                                    contextMeter = { HzContextMeter(compact = true) },
                                    placeholder = "Ask Apollo, or type / for commands",
                                )
                            }
                        }
                    }
                },
                bottom = {
                    HzDockPanel(
                        "Run", scroll = false,
                        tabs = listOf(HzDockPanelTab("console", "Console"), HzDockPanelTab("issues", "Issues", PROBLEMS.size)),
                        activeTab = tool.id,
                        onActiveTabChange = { id -> frame.bottomTool = HzBottomTool.entries.first { it.id == id } },
                    ) {
                        if (tool == HzBottomTool.Console) {
                            HzTerminal(IDE_TERMINAL, Modifier.fillMaxSize(), cwd = "~/kotlin-service")
                        } else {
                            HzProblemsList(PROBLEMS, Modifier.fillMaxSize())
                        }
                    }
                },
                statusBar = {
                    HzStatusBar(
                        left = {
                            HzBreadcrumbs(
                                listOf(HzBreadcrumb("kotlin-service"), HzBreadcrumb("billing"), HzBreadcrumb("InvoiceService.kt")),
                                maxItems = 5, size = HzBreadcrumbsSize.Sm,
                            )
                        },
                        right = {
                            HzStatusBarItem("6:13", mono = true)
                            HzStatusBarItem("UTF-8")
                            HzStatusBarItem("feature/rate-table", icon = HzIcons.GitBranch)
                            HzStatusBarItem("Apollo · working", leading = { HzStatusDot(HzStatus.Ai, pulse = !HzTheme.reducedMotion) }, shimmer = true)
                        },
                    )
                },
            ) {
                HzEditorTabs(IDE_TABS, active = tab, onActiveChange = { tab = it })
                HzPathBar(PATH)
                HzCodeEditor(
                    LINES, Modifier.weight(1f).fillMaxWidth(), caretLine = 6,
                    inlineHints = mapOf(6 to { HzBadge("Apollo", tone = HzTone.Ai, size = HzBadgeSize.Sm, icon = HzIcons.Sparkles) }),
                )
            }
        }
        HzSheet(review, { review = it }, title = "Review changes", description = "2 files changed by Apollo", width = 640.dp) {
            HzDiffReview(DIFF)
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Agent dashboard (playground `AgentDashboard`)
// ---------------------------------------------------------------------------------------------------------------

/** One run of the dashboard grid. */
private class Run(val id: String, val name: String, val status: String, val seconds: Int, val owner: String, val cost: Double)

private val DASH_RUNS = listOf(
    Run("r1", "Nightly triage", "running", 312, "Ada Lovelace", 1.84),
    Run("r2", "Rate table refactor", "waiting", 905, "Grace Hopper", 3.2),
    Run("r3", "Flaky rounding test", "failed", 188, "Alan Turing", 0.74),
    Run("r4", "Ledger export docs", "passed", 421, "Barbara Liskov", 0.92),
    Run("r5", "Webhook retry audit", "passed", 1260, "Edsger Dijkstra", 4.15),
    Run("r6", "Billing import cleanup", "passed", 96, "Donald Knuth", 0.31),
    Run("r7", "Schema migration plan", "passed", 733, "Ada Lovelace", 2.08),
)

private val RUN_STATUS = mapOf(
    "running" to (HzTone.Accent to "Running"),
    "waiting" to (HzTone.Warning to "Waiting for you"),
    "failed" to (HzTone.Danger to "Failed"),
    "passed" to (HzTone.Success to "Passed"),
)

private fun mmss(s: Int) = "${s / 60}m ${(s % 60).toString().padStart(2, '0')}s"

private val DASH_COLUMNS: List<HzColumn<Run>> = listOf(
    HzColumn("name", "Run", sortable = true, minWidth = 180.dp, value = { it.name }),
    HzColumn("status", "Status", width = 150.dp, value = { it.status }, render = {
        val (tone, label) = RUN_STATUS.getValue(it.status)
        HzBadge(label, tone = tone, size = HzBadgeSize.Sm)
    }),
    HzColumn("seconds", "Duration", width = 120.dp, align = HzColumnAlign.End, mono = true, sortable = true, value = { it.seconds }, render = {
        HzText(mmss(it.seconds), step = HzType.sm, mono = true, tabular = true, maxLines = 1)
    }),
    HzColumn("owner", "Owner", width = 190.dp, value = { it.owner }, render = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            HzAvatar(it.owner, size = HzAvatarSize.S20)
            HzText(it.owner, maxLines = 1)
        }
    }),
    HzColumn("cost", "Cost", width = 80.dp, align = HzColumnAlign.End, mono = true, sortable = true, value = { it.cost }, render = {
        HzText("$" + "%.2f".format(it.cost), step = HzType.sm, mono = true, tabular = true, maxLines = 1)
    }),
)

private val SECTIONS = listOf(
    HzSidebarSection(
        "workspace", "Workspace",
        listOf(
            HzSidebarItem("agents", "Agents", HzIcons.Bot),
            HzSidebarItem("runs", "Runs", HzIcons.Play),
            HzSidebarItem("workflows", "Workflows", HzIcons.GitBranch),
            HzSidebarItem("datasets", "Datasets", HzIcons.Database),
        ),
    ),
    HzSidebarSection("admin", "Admin", listOf(HzSidebarItem("usage", "Usage", HzIcons.Chart), HzSidebarItem("settings", "Settings", HzIcons.Settings))),
)

private val SESSIONS = listOf(
    HzSessionItem("s1", "Move InvoiceService onto RateTable", HzAgentState.Acting, "now", "rate-table-refactor", 42, 31),
    HzSessionItem("s2", "Approve the ledger export change", HzAgentState.Waiting, "2m", "ledger-export", 8, 2, unread = true),
)

private val NODES = listOf(
    HzFlowNode("t", "Nightly schedule", HzFlowKind.Trigger, HzFlowStatus.Done, "02:00 UTC"),
    HzFlowNode("c", "Any failures?", HzFlowKind.Condition, HzFlowStatus.Done, "14 failing tests"),
    HzFlowNode("a", "Triage agent", HzFlowKind.Agent, HzFlowStatus.Running, "Grouping failures"),
    HzFlowNode("o", "Post summary", HzFlowKind.Output, detail = "All green"),
)
private val EDGES = listOf(HzFlowEdge("t", "c"), HzFlowEdge("c", "a", "yes"), HzFlowEdge("c", "o", "no"))

private val INSIGHTS = listOf(
    HzInsight("flaky", "Test flakiness", "2.1%", -18.4f, tone = HzTone.Success, series = listOf(4.2f, 4.0f, 3.8f, 3.9f, 3.4f, 3.1f, 2.9f, 2.6f, 2.4f, 2.2f, 2.1f)),
    HzInsight("build", "Build time", "6m 12s", 4.3f, tone = HzTone.Warning, series = listOf(5.4f, 5.5f, 5.5f, 5.7f, 5.6f, 5.9f, 6.0f, 5.9f, 6.1f, 6.2f)),
    HzInsight("success", "Agent success rate", "87%", 5.2f, tone = HzTone.Success, series = listOf(78f, 80f, 79f, 82f, 83f, 85f, 84f, 86f, 87f)),
)

/**
 * A row whose [first] child takes the room [second] (exactly [secondWidth] wide) leaves, both as tall as the taller
 * one (CSS flex `align-items: stretch`), [gap] apart.
 */
@Composable
private fun StretchRow(secondWidth: Dp, gap: Dp, first: @Composable () -> Unit, second: @Composable () -> Unit) {
    // The second column's children keep their own heights (web: a flex column without growing children), so only
    // the first child is stretched: at least as tall as the second.
    Layout({ first(); second() }) { (a, b), cons ->
        val w2 = secondWidth.roundToPx()
        val g = gap.roundToPx()
        val w1 = (cons.maxWidth - w2 - g).coerceAtLeast(0)
        val pb = b.measure(Constraints.fixedWidth(w2))
        val pa = a.measure(Constraints(minWidth = w1, maxWidth = w1, minHeight = pb.height))
        layout(cons.maxWidth, maxOf(pa.height, pb.height)) {
            pa.place(0, 0)
            pb.place(w1 + g, 0)
        }
    }
}

/**
 * The agent operations dashboard (web `AgentDashboard`): runs, sessions, spend and the active workflow, with one AI
 * toast. The search field is a button in disguise: a click, Enter or a typed character opens the command palette (the
 * character starting its query); ⌘K toggles it from anywhere.
 */
@Composable
fun AgentDashboard() {
    val toaster = remember {
        HzToasterState().apply {
            show(HzToastData("dashboard-ai", "Apollo finished Rate table refactor", "12 files changed. Review the diff.", HzTone.Ai, durationMs = null))
        }
    }
    val search = rememberTextFieldState()
    val query = rememberTextFieldState()
    var palette by remember { mutableStateOf(false) }
    val grid = rememberHzDataGridState(HzSort("seconds", descending = true))
    fun openPalette(start: String) {
        query.setTextAndPlaceCursorAtEnd(start)
        palette = true
    }
    HzDialogStage(Modifier.fillMaxSize()) {
        ScreenFrame {
            Row(Modifier.fillMaxSize().background(HzTheme.colors.canvas)) {
                HzSidebar(
                    SECTIONS, Modifier.fillMaxHeight(), defaultValue = "runs",
                    header = { HzText("Horizon Loop", step = HzType.base, color = HzTheme.colors.fg, weight = HzType.medium, maxLines = 1) },
                    footer = { Spacer(Modifier.height(4.dp)) },
                )
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Row(
                        Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HzBreadcrumbs(listOf(HzBreadcrumb("Workspace"), HzBreadcrumb("Runs")))
                        Spacer(Modifier.weight(1f))
                        Box(
                            Modifier
                                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(pass = PointerEventPass.Initial); openPalette("") } }
                                .onPreviewKeyEvent { e ->
                                    if (e.type != KeyEventType.KeyDown || e.isMetaPressed || e.isCtrlPressed || e.isAltPressed) return@onPreviewKeyEvent false
                                    val ch = e.utf16CodePoint
                                    when {
                                        e.key == Key.Enter || e.key == Key.NumPadEnter -> { openPalette(""); true }
                                        ch > 32 && !Character.isISOControl(ch) -> { openPalette(String(Character.toChars(ch))); true }
                                        else -> false
                                    }
                                },
                        ) {
                            HzSearchField(search, Modifier.width(288.dp), placeholder = "Search runs", shortcut = listOf("⌘", "K"), readOnly = true)
                        }
                        HzButton("New agent", {}, variant = HzButtonVariant.Ai, leading = { HzIcon(HzIcons.Sparkles) })
                    }
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HzInsightCarousel(INSIGHTS)
                        StretchRow(
                            320.dp, 12.dp,
                            first = {
                                HzCard(Modifier.fillMaxSize(), title = "Runs", description = "Last 24 hours", padding = HzCardPadding.Sm) {
                                    HzDataGrid(DASH_RUNS, DASH_COLUMNS, { it.id }, Modifier.fillMaxWidth(), state = grid, density = HzGridDensity.Compact, label = "Runs")
                                }
                            },
                            second = {
                                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    HzCard(Modifier.fillMaxWidth(), padding = HzCardPadding.Sm) { HzSessionList(SESSIONS, defaultValue = "s1") }
                                    HzTokenUsage(Modifier.fillMaxWidth(), cost = 18.42, period = "Today", input = 1_240_000, output = 182_000, cached = 640_000)
                                }
                            },
                        )
                        HzCard(Modifier.fillMaxWidth(), title = "Nightly triage", description = "Active workflow", padding = HzCardPadding.Sm) {
                            HzWorkflowGraph(NODES, EDGES, Modifier.fillMaxWidth(), direction = HzFlowDirection.Horizontal)
                        }
                    }
                }
            }
        }
        HzToaster(toaster, position = HzToastPosition.BottomLeft)
        HzCommandPalette(palette, { palette = it }, query = query)
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Settings (playground `SettingsScreen`)
// ---------------------------------------------------------------------------------------------------------------

private val SETTINGS_TREE = listOf(
    HzSettingsNode("workspace", "Workspace", listOf(HzSettingsNode("workspace-appearance", "Appearance"), HzSettingsNode("workspace-shortcuts", "Shortcuts"))),
    HzSettingsNode(
        "editor", "Editor",
        listOf(HzSettingsNode("editor-general", "General"), HzSettingsNode("editor-font", "Font"), HzSettingsNode("editor-theme", "Theme"), HzSettingsNode("editor-formatting", "Formatting")),
    ),
    HzSettingsNode("extensions", "Extensions", badge = { HzBadge("12", tone = HzTone.Neutral, size = HzBadgeSize.Sm) }),
    HzSettingsNode("source", "Source control", listOf(HzSettingsNode("source-git", "Git"), HzSettingsNode("source-remotes", "Remotes"))),
    HzSettingsNode("build", "Build"),
    HzSettingsNode(
        "apollo", "Apollo",
        listOf(HzSettingsNode("apollo-models", "Models"), HzSettingsNode("apollo-context", "Context"), HzSettingsNode("apollo-permissions", "Permissions")),
    ),
)

private val APPROVAL = listOf(HzSegmentedOption("ask", "Ask every time"), HzSegmentedOption("edits", "Allow edits"), HzSegmentedOption("all", "Allow all"))

private val FIELDS = listOf(
    HzParameterField("temperature", "Temperature", 0f, 2f, 0.1f, 0.7f, "Lower is more precise"),
    HzParameterField("maxOutput", "Maximum output", 1f, 64f, 1f, 16f, "Longest single answer", format = { "${it.toInt()}K tokens" }),
)
private val OPTIONS = listOf(HzParameterOption("stream", "Stream responses", true), HzParameterOption("sources", "Show sources", false))

/** The Apollo › Models page. */
@Composable
private fun ModelsPage() {
    var model by remember { mutableStateOf("apollo-balanced") }
    var approval by remember { mutableStateOf("ask") }
    var openFiles by remember { mutableStateOf(true) }
    var inline by remember { mutableStateOf(true) }
    var background by remember { mutableStateOf(false) }
    Column(Modifier.widthIn(max = 576.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        HzFormField(label = "Default model", hint = "Used for new conversations") {
            HzModelPicker(models = MODEL_TIERS, value = model, onValueChange = { model = it })
        }
        HzFormField(label = "Approval mode", hint = "When Apollo may run commands and change files") {
            HzSegmentedControl(APPROVAL, approval, { approval = it }, Modifier.fillMaxWidth())
        }
        HzParameterPanel(FIELDS, Modifier.fillMaxWidth(), options = OPTIONS, title = "Generation")
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HzSwitch(openFiles, { openFiles = it }, label = "Include open files as context", size = HzSwitchSize.Sm)
            HzSwitch(inline, { inline = it }, label = "Suggest edits inline while typing", size = HzSwitchSize.Sm)
            HzSwitch(background, { background = it }, label = "Run in the background when the window closes", size = HzSwitchSize.Sm)
        }
    }
}

/**
 * The IDE with the settings dialog over it (web `SettingsScreen`): open from the start, as when the screen is shown
 * alone; the title bar's Settings key reopens it.
 */
@Composable
fun SettingsScreen(defaultOpen: Boolean = true) {
    var open by remember { mutableStateOf(defaultOpen) }
    HzDialogStage(Modifier.fillMaxSize()) {
        ScreenFrame {
            HzAppFrame(
                Modifier.fillMaxSize(),
                titleBar = { DemoTitleBar(onSettings = { open = true }) },
                statusBar = { DemoStatusBar() },
                left = { FilesPanel() },
            ) {
                HzEditorTabs(DEMO_TABS)
                HzPathBar(PATH)
                HzCodeEditor(DEMO_CODE_LINES, Modifier.weight(1f).fillMaxWidth())
            }
        }
        HzDialog(open, { open = it }, title = "Settings", size = HzDialogSize.Xl) {
            HzSettingsLayout(
                SETTINGS_TREE, Modifier.fillMaxWidth().height(660.dp), defaultSelected = "apollo-models", modified = true, autoFocusSearch = true,
                onCancel = { open = false }, onOk = { open = false },
            ) { ModelsPage() }
        }
    }
}

/** Stories: the three reference screens at the 1440 x 900 viewport. */
val screenStories: List<Story>
    get() = listOf(
        Story("screen-ide", 1440, 900) { AdeScreen() },
        Story("screen-agent-dashboard", 1440, 900) { AgentDashboard() },
        Story("screen-settings", 1440, 900) { SettingsScreen() },
    )
