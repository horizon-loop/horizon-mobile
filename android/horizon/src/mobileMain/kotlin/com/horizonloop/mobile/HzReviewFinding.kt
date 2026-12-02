package com.horizonloop.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.horizonloop.core.HzFinding
import com.horizonloop.core.HzFindingSeverity
import com.horizonloop.core.HzFindingStatus
import com.horizonloop.core.HzThreadReply
import com.horizonloop.core.baseName
import com.horizonloop.core.fixRows
import com.horizonloop.core.foundBy
import com.horizonloop.core.span
import kotlinx.coroutines.delay

/** The severity badge's tint, text colour and glyph: blocker solid risk, major warn, minor accent, nit neutral. */
@Composable
private fun HzFindingSeverity.badge(): Triple<Color, Color, ImageVector> = with(HzTheme.colors) {
    when (this@badge) {
        HzFindingSeverity.Blocker -> Triple(risk, accentFg, HzIcons.CircleAlert)
        HzFindingSeverity.Major -> Triple(warnTint, warnFg, HzIcons.TriangleAlert)
        HzFindingSeverity.Minor -> Triple(accentTint, accentText, HzIcons.Info)
        HzFindingSeverity.Nit -> Triple(press, muted, HzIcons.Minus)
    }
}

@Composable
private fun HzFindingSeverity.lineTint(): Color = with(HzTheme.colors) {
    when (this@lineTint) {
        HzFindingSeverity.Blocker -> risk.copy(alpha = 0.11f)
        HzFindingSeverity.Major -> warn.copy(alpha = 0.12f)
        HzFindingSeverity.Minor -> accent.copy(alpha = 0.11f)
        HzFindingSeverity.Nit -> press
    }
}

@Composable
private fun SeverityBadge(severity: HzFindingSeverity, modifier: Modifier = Modifier) {
    val (bg, fg, icon) = severity.badge()
    Row(
        modifier.height(18.dp).background(bg, CircleShape).padding(horizontal = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HzIcon(icon, size = 11.dp, tint = fg)
        HzText(severity.label, style = AgentType.xsMedium, color = fg, maxLines = 1)
    }
}

@Composable
private fun Location(finding: HzFinding) {
    val c = HzTheme.colors
    Row(
        Modifier.height(22.dp).background(c.press, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HzIcon(HzIcons.FileCode, size = 12.dp, tint = c.accentText)
        HzText("${finding.file}:${finding.span}", style = AgentType.monoSm, color = c.accentText, maxLines = 1)
    }
}

/** A code block: `bg` fill, a hairline ring, card radius, clipped; [head] in a 32 bar over a hairline. */
@Composable
private fun CodeFrame(head: @Composable RowScope.() -> Unit, body: @Composable () -> Unit) {
    val c = HzTheme.colors
    val shape = RoundedCornerShape(12.dp)
    val hair = c.hair
    Column(Modifier.fillMaxWidth().background(c.bg, shape).clip(shape).drawWithContent {
        drawContent()
        drawRoundRect(hair, cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx() * 2))
    }) {
        Row(
            Modifier.fillMaxWidth().height(32.dp).background(c.panel)
                .drawBehind { drawRect(hair, Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx())) }
                .padding(start = 12.dp, end = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = head,
        )
        body()
    }
}

/** A code body: mono 11/18 rows, 6 above and below, scrolling sideways with a fade from 85% to the right edge. */
@Composable
private fun CodeBody(label: String, rows: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = maxWidth
        Box(
            Modifier
                .fillMaxWidth()
                .semantics { contentDescription = label }
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(Brush.horizontalGradient(0.85f to Color.Black, 1f to Color.Transparent, startX = 0f, endX = size.width), blendMode = BlendMode.DstIn)
                }
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
        ) {
            Column(Modifier.widthIn(min = width).width(IntrinsicSize.Max)) { rows() }
        }
    }
}

private val CodeStyle = agentText(11, 18, mono = true)

@Composable
private fun Num(n: Int?, width: Dp) {
    HzText(n?.toString() ?: "", Modifier.width(width).padding(end = 8.dp), style = CodeStyle, color = HzTheme.colors.subtle, textAlign = TextAlign.End, maxLines = 1)
}

/** [text], struck through after its indent when [strike]. */
private fun code(text: String, strike: Boolean): AnnotatedString = buildAnnotatedString {
    val indent = if (strike) text.length - text.trimStart().length else 0
    append(text.substring(0, indent))
    if (strike) withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(text.substring(indent)) } else append(text.substring(indent))
    if (text.isEmpty()) append(" ")
}

@Composable
private fun CodeText(text: AnnotatedString) {
    BasicText(text, Modifier.padding(end = 12.dp), style = CodeStyle.copy(color = HzTheme.colors.fg), maxLines = 1, softWrap = false)
}

@Composable
private fun Excerpt(finding: HzFinding) {
    val c = HzTheme.colors
    val start = finding.codeStart ?: finding.line
    val lines = remember(finding.code) { (finding.code ?: "").split('\n') }
    val end = finding.endLine ?: finding.line
    val last = start + lines.size - 1
    val ext = finding.baseName.substringAfterLast('.', "")
    CodeFrame(head = {
        HzIcon(HzIcons.FileCode, size = 14.dp, tint = c.muted)
        HzText(finding.baseName, Modifier.weight(1f, fill = false), style = AgentType.smMedium, color = c.fg, maxLines = 1)
        if (ext.isNotEmpty()) HzText(ext.uppercase(), style = AgentType.caps, color = c.subtle, maxLines = 1)
        Spacer(Modifier.weight(1f))
        HzText("lines $start–$last", style = AgentType.xs, color = c.subtle, maxLines = 1)
    }) {
        CodeBody("${finding.baseName}, lines $start to $last") {
            val tint = finding.severity.lineTint()
            lines.forEachIndexed { i, l ->
                val n = start + i
                Row(Modifier.fillMaxWidth().then(if (n in finding.line..end) Modifier.background(tint) else Modifier)) {
                    Num(n, 30.dp)
                    CodeText(code(l, false))
                }
            }
        }
    }
}

@Composable
private fun Fix(finding: HzFinding) {
    val c = HzTheme.colors
    val rows = remember(finding.fix, finding.fixStart, finding.codeStart) { finding.fixRows() }
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1500); copied = false } }
    CodeFrame(head = {
        HzIcon(HzIcons.Wand, size = 14.dp, tint = c.ai2)
        HzText("Suggested fix", style = AgentType.smMedium, color = c.fg, maxLines = 1)
        Row {
            HzText("+${rows.count { it.sign == '+' }}", style = agentText(11, 14, 500, mono = true), color = c.okFg, maxLines = 1)
            HzText(" ", style = AgentType.monoXs, maxLines = 1)
            HzText("−${rows.count { it.sign == '-' }}", style = agentText(11, 14, 500, mono = true), color = c.riskFg, maxLines = 1)
        }
        Spacer(Modifier.weight(1f))
        AgentRoundButton(
            if (copied) HzIcons.Check else HzIcons.Copy, if (copied) "Copied" else "Copy fix",
            {
                clipboard.setText(AnnotatedString(rows.filter { it.sign != '-' }.joinToString("\n") { it.text }))
                copied = true
            },
            size = 26.dp, tint = if (copied) c.okFg else c.fg,
        )
    }) {
        CodeBody("Suggested fix") {
            for (r in rows) {
                Row(
                    Modifier.fillMaxWidth().then(
                        when (r.sign) {
                            '+' -> Modifier.background(c.okTint)
                            '-' -> Modifier.background(c.riskTint)
                            else -> Modifier
                        },
                    ),
                ) {
                    Num(r.oldNo, 30.dp)
                    Num(r.newNo, 30.dp)
                    HzText(
                        when (r.sign) { '+' -> "+"; '-' -> "−"; else -> "" }, Modifier.width(16.dp), style = CodeStyle,
                        color = if (r.sign == '+') c.okFg else c.riskFg, textAlign = TextAlign.Center, maxLines = 1,
                    )
                    CodeText(code(r.text, r.sign == '-'))
                }
            }
        }
    }
}

/** A resolved or dismissed finding: its icon, its title struck through over how it ended, and Reopen. */
@Composable
private fun RowScope.Settled(finding: HzFinding, status: HzFindingStatus, enabled: Boolean, onReopen: () -> Unit) {
    val c = HzTheme.colors
    HzIcon(
        if (status == HzFindingStatus.Dismissed) HzIcons.Ban else HzIcons.CircleCheck, size = 16.dp,
        tint = if (status == HzFindingStatus.Dismissed) c.subtle else c.ok,
    )
    Column(Modifier.weight(1f)) {
        BasicText(
            finding.title, style = AgentType.sm.copy(color = c.muted, textDecoration = TextDecoration.LineThrough),
            maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        HzText(finding.resolution ?: if (status == HzFindingStatus.Dismissed) "Dismissed" else "Resolved", style = AgentType.xs, color = c.subtle, maxLines = 1)
    }
    Box(
        Modifier.heightIn(min = 44.dp).semantics { contentDescription = "Reopen: ${finding.title}" }
            .hzClickable(CircleShape, enabled = enabled, onClick = onReopen).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { HzText("Reopen", style = AgentType.smMedium, color = c.fg, maxLines = 1) }
}

/**
 * One code review finding, ready to act on (web `ai/ReviewFinding.tsx`, "Finding card", in its narrow layout): the
 * [active] finding opens as a card (severity badge, title, "Found by" line, the file:line chip under them; the excerpt
 * with the flagged lines tinted; the reasoning; the suggested fix as a diff with Copy; Apply fix / Reply / Dismiss
 * sharing the row; the replies) and the rest of [findings] collapse into a list under it, where tapping one opens it.
 * A resolved or dismissed finding collapses, struck through, with Reopen.
 *
 * [active] is controlled when set (default: the first unresolved finding). Apply fix, Dismiss and Reopen show at once
 * and hold until the finding's own `status` changes; a reply shows at once and stays until its `replies` change.
 * Code is drawn plain (the phone kit has no syntax colours).
 */
@Composable
fun HzReviewFinding(
    findings: List<HzFinding>,
    modifier: Modifier = Modifier,
    active: String? = null,
    defaultActive: String? = null,
    onActiveChange: (String) -> Unit = {},
    onApplyFix: (String) -> Unit = {},
    onReply: (String, String) -> Unit = { _, _ -> },
    onDismiss: (String) -> Unit = {},
    onReopen: (String) -> Unit = {},
    enabled: Boolean = true,
) {
    val c = HzTheme.colors
    val local = remember { mutableStateMapOf<String, Pair<HzFindingStatus, HzFindingStatus>>() }
    fun statusOf(f: HzFinding) = local[f.id]?.takeIf { it.first == f.status }?.second ?: f.status
    val first = findings.firstOrNull { !statusOf(it).settled } ?: findings.firstOrNull()
    var own by remember { mutableStateOf(defaultActive ?: first?.id ?: "") }
    var replying by remember { mutableStateOf(false) }
    val echo = remember { mutableStateMapOf<String, Pair<List<HzThreadReply>, List<HzThreadReply>>>() }
    val f = findings.firstOrNull { it.id == (active ?: own) } ?: first ?: return
    val status = statusOf(f)
    val others = findings.filter { it.id != f.id }
    val otherFiles = others.map { it.baseName }.toSet()
    val closed = others.count { statusOf(it).settled }
    val echoed = echo[f.id]?.takeIf { it.first === f.replies }?.second.orEmpty()
    val shownReplies = f.replies + echoed
    fun set(x: HzFinding, s: HzFindingStatus) { local[x.id] = x.status to s }
    val busy = !enabled || status == HzFindingStatus.Applying

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (status.settled) {
            Row(
                Modifier.fillMaxWidth().testTag(HzAgentTags.Finding).semantics { stateDescription = status.name }
                    .agentCard().heightIn(min = 48.dp).padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SeverityBadge(f.severity)
                Settled(f, status, enabled) { set(f, HzFindingStatus.Open); onReopen(f.id) }
            }
        } else {
            Column(
                Modifier.fillMaxWidth().testTag(HzAgentTags.Finding)
                    .semantics { contentDescription = f.title; stateDescription = status.name }
                    .agentCard().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SeverityBadge(f.severity, Modifier.padding(top = 1.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        HzText(f.title, Modifier.semantics { heading() }, style = AgentType.mdSemibold, color = c.fg)
                        if (f.foundBy.isNotEmpty()) HzText(f.foundBy, style = AgentType.xs, color = c.subtle)
                    }
                }
                Location(f)
                if (f.code != null) Excerpt(f)
                if (f.reasoning != null) AgentText(f.reasoning, style = agentText(13, 19))
                if (f.fix.isNotEmpty()) Fix(f)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (f.fix.isNotEmpty()) {
                        HzButton(
                            "Apply fix", { set(f, HzFindingStatus.Resolved); onApplyFix(f.id) }, Modifier.weight(1f),
                            size = HzButtonSize.Small, contentPadding = 8.dp, leadingIcon = HzIcons.Check, enabled = enabled && status == HzFindingStatus.Open,
                        )
                    }
                    Box(Modifier.weight(1f).alpha(busy)) {
                        HzButton(
                            "Reply", { replying = true }, Modifier.fillMaxWidth(), variant = HzButtonVariant.Secondary,
                            size = HzButtonSize.Small, contentPadding = 8.dp, leadingIcon = HzIcons.Reply, enabled = !busy,
                        )
                    }
                    Box(Modifier.weight(1f).alpha(busy)) {
                        HzButton(
                            "Dismiss", { replying = false; set(f, HzFindingStatus.Dismissed); onDismiss(f.id) }, Modifier.fillMaxWidth(),
                            variant = HzButtonVariant.Ghost, size = HzButtonSize.Small, contentPadding = 8.dp, leadingIcon = HzIcons.X, enabled = !busy,
                        )
                    }
                }
                if (shownReplies.isNotEmpty() || replying) {
                    Column(Modifier.fillMaxWidth().hairlineTop(c.hair).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (shownReplies.isNotEmpty()) ThreadMessages(shownReplies)
                        if (replying) {
                            ReplyField(
                                "Reply to the reviewer…", "Reply to: ${f.title}",
                                onSend = { text ->
                                    echo[f.id] = f.replies to (echoed + HzThreadReply("You", text))
                                    onReply(f.id, text)
                                },
                                onCancel = { replying = false }, enabled = enabled, autoFocus = true,
                            )
                        }
                    }
                }
            }
        }
        if (others.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().agentCard().padding(vertical = 4.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HzText(
                        "${others.size} more ${if (others.size == 1) "finding" else "findings"}" + if (otherFiles.size == 1) " in ${otherFiles.first()}" else "",
                        Modifier.weight(1f), style = AgentType.smSemibold, color = c.fg, maxLines = 1,
                    )
                    if (closed > 0) HzText("$closed resolved", style = AgentType.xs, color = c.subtle, maxLines = 1)
                }
                for (x in others) {
                    val s = statusOf(x)
                    val hair = c.hair
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .testTag(HzAgentTags.OtherFinding)
                            .heightIn(min = 44.dp)
                            .drawBehind { drawRect(hair, Offset.Zero, Size(size.width, 1.dp.toPx())) }
                            .then(
                                if (s.settled) Modifier else Modifier.hzClickable(null, role = Role.Button) { replying = false; own = x.id; onActiveChange(x.id) }
                                    .semantics(mergeDescendants = true) { contentDescription = "${x.severity.label}: ${x.title}, ${x.baseName}:${x.span}" },
                            )
                            .padding(start = 14.dp, end = if (s.settled) 4.dp else 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (s.settled) {
                            Settled(x, s, enabled) { set(x, HzFindingStatus.Open); onReopen(x.id) }
                        } else {
                            SeverityBadge(x.severity)
                            HzText(x.title, Modifier.weight(1f), style = AgentType.sm, color = c.fg, maxLines = 1)
                            HzIcon(HzIcons.ChevronDown, size = 14.dp, tint = c.subtle)
                        }
                    }
                }
            }
        }
    }
}

/** 45% when [faded] (a disabled action). */
private fun Modifier.alpha(faded: Boolean): Modifier = graphicsLayer { alpha = if (faded) 0.45f else 1f }
