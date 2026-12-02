package com.horizonloop.core

/**
 * The web library's demo content for the agent components (horizon-ui `ai/fixtures.ts`: `DEMO_BLUEPRINT`,
 * `DEMO_QUESTION`, `DEMO_FINDINGS`, `DEMO_DECISIONS`), one story across them: the agent explains how an A2UI reply
 * reaches the screen (Blueprint), asks how the payment client should retry (Question) and reviews the retry change
 * (ReviewFinding). The galleries, docs and tests draw them.
 */
object HzAgentSamples {
    const val blueprintTitle = "How a reply reaches the screen"

    val blueprintGroups = listOf(
        HzBlueprintGroup("host", "Agent host"),
        HzBlueprintGroup("client", "Client app"),
        HzBlueprintGroup("renderer", "Renderer", parent = "client"),
    )

    val blueprintNodes = listOf(
        HzBlueprintNode("model", "Model", "tool use", HzBlueprintKind.Agent, "host"),
        HzBlueprintNode("sdk", "A2UI SDK", "catalog", HzBlueprintKind.Service, "host"),
        HzBlueprintNode("tools", "Tool server", "MCP", HzBlueprintKind.External),
        HzBlueprintNode("stream", "SSE stream", "JSONL", HzBlueprintKind.Stream),
        HzBlueprintNode("processor", "Processor", "messages", HzBlueprintKind.Function, "renderer"),
        HzBlueprintNode("registry", "Registry", "by type", HzBlueprintKind.Service, "renderer"),
        HzBlueprintNode("data", "Data model", "bindings", HzBlueprintKind.Store, "client"),
        HzBlueprintNode("views", "HorizonUI", "67 views", HzBlueprintKind.Library, "client"),
    )

    val blueprintEdges = listOf(
        HzBlueprintEdge("model", "sdk", "emit()"),
        HzBlueprintEdge("sdk", "stream", "JSONL"),
        HzBlueprintEdge("model", "tools", "call", HzBlueprintEdgeKind.Async),
        HzBlueprintEdge("stream", "processor", "createSurface"),
        HzBlueprintEdge("processor", "registry", "type"),
        HzBlueprintEdge("registry", "views", "Question", HzBlueprintEdgeKind.Dependency),
        HzBlueprintEdge("processor", "data", "update"),
        HzBlueprintEdge("data", "stream", "userAction", HzBlueprintEdgeKind.Async),
    )

    val blueprintFlows = listOf(
        HzBlueprintFlow(
            "render", "Render a reply",
            listOf(
                HzBlueprintStep("model", "sdk", "The model answers with a tool call; the SDK turns it into A2UI messages."),
                HzBlueprintStep("sdk", "stream", "The SDK writes the messages to the stream, one JSON line each."),
                HzBlueprintStep("stream", "processor", "The processor takes the stream's message and opens a surface."),
                HzBlueprintStep("processor", "registry", "The registry finds each component's view by its type."),
                HzBlueprintStep("registry", "views", "HorizonUI draws the Question with its own view."),
            ),
        ),
        HzBlueprintFlow(
            "answer", "Send an answer",
            listOf(
                HzBlueprintStep("processor", "data", "The user's pick is written to the bound path in the data model."),
                HzBlueprintStep("data", "stream", "The action goes back up the stream with the answer in its context."),
            ),
        ),
    )

    const val questionTitle = "Which retry policy should the payment client use?"
    const val questionDescription = "Recommend exponential backoff: the gateway rate-limits bursts of retries."

    val questionOptions = listOf(
        HzQuestionOption(
            "backoff", "Exponential backoff, 3 tries",
            description = "Waits 0.5 s, 1 s, then 2 s; a failed checkout shows its error after at most 3.5 s.",
            pros = listOf("Stays under the gateway's 10-per-second limit", "Recovers from the usual 1–2 s blips"),
            cons = listOf("Slowest failure: 3.5 s of spinner", "Needs jitter to avoid synced retries"),
            recommended = true, effort = HzEffort.Low, detail = "12 lines in `retry.ts`",
        ),
        HzQuestionOption(
            "fixed", "Fixed 1 s, 5 tries", effort = HzEffort.Low,
            description = "Simple and predictable; up to 5 s before the error shows, and bursts hit the rate limit.",
        ),
        HzQuestionOption(
            "none", "Fail fast, no retry", effort = HzEffort.Low,
            description = "The error shows at once; on flaky networks about 2 % of checkouts fail.",
        ),
    )

    val questionValue = listOf("backoff")

    val questionThread = listOf(
        HzThreadReply("You", "Does backoff keep the checkout spinner up longer?", meta = "rev 1", id = "q1"),
        HzThreadReply(
            "Agent", "Only when a try fails: the spinner reads “Retrying…” after the first timeout, and the error shows by 3.5 s.",
            meta = "rev 2", agent = true, id = "q2",
        ),
    )

    /** The playground's several-answers question ("Which platforms get the fix first?"). */
    val platformOptions = listOf(
        HzQuestionOption("web", "Web", recommended = true),
        HzQuestionOption("android", "Android", recommended = true),
        HzQuestionOption("ios", "iOS"),
        HzQuestionOption("desktop", "Desktop"),
    )

    /** The playground's yes/no question ("Ship the fix behind a feature flag?"). */
    val flagOptions = listOf(
        HzQuestionOption("flag", "Behind a flag", description = "Roll out to 5 % first."),
        HzQuestionOption("ship", "No flag, ship it", description = "One change, no cleanup later."),
    )

    private const val RETRY_CODE = """export async function charge(req: ChargeRequest) {
  for (let attempt = 1; attempt <= 3; attempt++) {
    try {
      return await gateway.post("/charges", req.body, {
        timeout: 4_000,
      });
    } catch (err) {
      if (!isTimeout(err) || attempt === 3) throw err;
    }"""

    val findings = listOf(
        HzFinding(
            "double-charge", HzFindingSeverity.Blocker, "A retry can charge the card twice", "src/payments/retry.ts", 43, endLine = 45,
            reviewer = "Reviewer", category = "correctness", code = RETRY_CODE, codeStart = 40,
            reasoning = "The loop retries `gateway.post` after a timeout without an idempotency key. If the gateway took the first " +
                "charge but its reply timed out, attempt 2 charges the card again. Make one key per charge, outside the loop, and send " +
                "it on every attempt.",
            fix = listOf(
                " export async function charge(req: ChargeRequest) {",
                "+  const key = req.idempotencyKey ?? randomUUID();",
                "   for (let attempt = 1; attempt <= 3; attempt++) {",
                "     try {",
                "       return await gateway.post(\"/charges\", req.body, {",
                "-        timeout: 4_000,",
                "+        timeout: 4_000, headers: { \"Idempotency-Key\": key },",
                "       });",
            ),
            replies = listOf(
                HzThreadReply("Dana", "Do refunds need the key too?", meta = "author", id = "r1"),
                HzThreadReply("Reviewer", "Yes: refunds call the same `post`, so this fix covers them.", agent = true, id = "r2"),
            ),
        ),
        HzFinding(
            "retry-after", HzFindingSeverity.Major, "Backoff ignores the gateway's Retry-After header", "src/payments/retry.ts", 52,
            reviewer = "Reviewer", category = "correctness", codeStart = 50,
            code = "function delay(attempt: number) {\n  return 500 * 2 ** (attempt - 1);\n}",
            reasoning = "A 429 from the gateway says how long to wait in `Retry-After`. The fixed schedule retries sooner and gets throttled again.",
        ),
        HzFinding(
            "max-attempts", HzFindingSeverity.Minor, "Max attempts 3 is written twice, on lines 41 and 47", "src/payments/retry.ts", 41,
            reviewer = "Reviewer", category = "maintainability", code = RETRY_CODE, codeStart = 40,
            reasoning = "Name it once, `MAX_ATTEMPTS`, so the loop and the last-attempt check cannot drift apart.",
        ),
        HzFinding(
            "timeout", HzFindingSeverity.Nit, "Timeout literal duplicates GATEWAY_TIMEOUT_MS", "src/payments/retry.ts", 44,
            reviewer = "Reviewer", category = "style", code = RETRY_CODE, codeStart = 40,
            reasoning = "`4_000` is `GATEWAY_TIMEOUT_MS` from `config.ts`; use the constant.",
        ),
        HzFinding(
            "catch", HzFindingSeverity.Minor, "catch swallows errors that are not Error objects", "src/payments/retry.ts", 46,
            reviewer = "Reviewer", category = "correctness", status = HzFindingStatus.Resolved, resolution = "Fixed in 3f2c1a9",
        ),
    )

    const val applyHint = "Apply commits the fix to this branch"

    const val decisionTitle = "How should I fix the flaky test?"

    /** DecisionCard's options (web `DEMO_DECISIONS`) as Question rows. */
    val decisions = listOf(
        HzQuestionOption(
            "fake-clock", "Inject a fake clock", recommended = true, effort = HzEffort.Medium,
            description = "The test waits on the real clock for the retry window. A fake clock removes the race.",
            pros = listOf("Fixes the cause, not the symptom", "Test runs in milliseconds"), cons = listOf("Touches InvoiceService's constructor"),
        ),
        HzQuestionOption(
            "retry", "Retry up to 3 times", effort = HzEffort.Low,
            description = "Wrap the test in a retry rule so one slow run no longer fails the build.",
            pros = listOf("One-line change"), cons = listOf("Hides the race", "Triples worst-case runtime"),
        ),
        HzQuestionOption(
            "integration", "Rewrite as an integration test", effort = HzEffort.High,
            description = "Run the scenario against a real database and message queue.",
            pros = listOf("Covers the whole posting path"), cons = listOf("Needs a test container", "Slower CI"),
        ),
    )
}
