package com.horizonloop.mobile.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.horizonloop.mobile.GeistMono
import com.horizonloop.mobile.HzButton
import com.horizonloop.mobile.HzButtonVariant
import com.horizonloop.mobile.HzCodeBlock
import com.horizonloop.mobile.HzComposer
import com.horizonloop.mobile.HzDiffKind
import com.horizonloop.mobile.HzDiffLine
import com.horizonloop.mobile.HzIcon
import com.horizonloop.mobile.HzIconButton
import com.horizonloop.mobile.HzIcons
import com.horizonloop.mobile.HzLeadTint
import com.horizonloop.mobile.HzListGroup
import com.horizonloop.mobile.HzNavBar
import com.horizonloop.mobile.HzRow
import com.horizonloop.mobile.HzRowLead
import com.horizonloop.mobile.HzSheet
import com.horizonloop.mobile.HzSwitch
import com.horizonloop.mobile.HzTag
import com.horizonloop.mobile.HzText
import com.horizonloop.mobile.HzTheme
import com.horizonloop.mobile.HzTone
import com.horizonloop.mobile.HzType
import com.horizonloop.mobile.hzDepth
import com.horizonloop.mobile.hzToggleable

/** The conversations the gallery can open. */
enum class Conversation { Invoice, Publish }

private val BubbleShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 6.dp, bottomStart = 20.dp)

/**
 * A session with an agent: nav bar, the message stream, the composer tray. The Publish conversation asks for
 * approval; [approveOnStart] opens the Approve sheet over it.
 */
@Composable
fun SessionScreen(
    safe: PaddingValues,
    conversation: Conversation,
    onBack: () -> Unit,
    approveOnStart: Boolean = false,
    onReview: () -> Unit = {},
) {
    var approve by rememberSaveable { mutableStateOf(approveOnStart) }
    val composer = rememberTextFieldState()
    Box(Modifier.fillMaxSize().background(HzTheme.colors.bg)) {
        Column(Modifier.fillMaxSize().padding(top = safe.calculateTopPadding())) {
            HzNavBar(
                title = "Fix flaky invoice test",
                subtitle = if (conversation == Conversation.Invoice) "Apollo · billing-service" else null,
                onBack = onBack,
                actions = { HzIconButton(HzIcons.More, "More", onClick = {}) },
            )
            when (conversation) {
                Conversation.Invoice -> ScrollBody(safe, bottom = 88.dp, top = 8.dp) { InvoiceStream(onReview) }
                Conversation.Publish -> ScrollBody(safe, bottom = 88.dp) { PublishStream() }
            }
        }
        HzComposer(
            state = composer,
            placeholder = "Ask Apollo…",
            onAttach = {},
            onSend = { composer.clearText() },
            modifier = bottomTray(safe, sides = 12.dp),
        )
        HzSheet(visible = approve, onDismiss = { approve = false }, title = "Run a command?", windowInsets = safe.asInsets()) {
            ApproveSheetContent(onRun = { approve = false }, onDeny = { approve = false })
        }
    }
}

private fun PaddingValues.asInsets() =
    androidx.compose.foundation.layout.WindowInsets(bottom = calculateBottomPadding())

@Composable
private fun InvoiceStream(onReview: () -> Unit) {
    val colors = HzTheme.colors
    Column(Modifier.padding(horizontal = Margin)) {
        HzText(
            "Today 09:41",
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
            style = HzType.caption,
            color = colors.muted,
            textAlign = TextAlign.Center,
        )
        Box(Modifier.fillMaxWidth().padding(bottom = 24.dp), contentAlignment = Alignment.CenterEnd) {
            HzText(
                "The invoice totals test fails about one run in five on CI. Can you find out why and fix it?",
                Modifier
                    .widthIn(max = 300.dp)
                    .hzDepth(HzTheme.depths.card.copy(fill = HzTheme.depths.raised.fill, stops = HzTheme.depths.raised.stops), BubbleShape)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                style = HzType.body,
            )
        }
        Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(24.dp).background(colors.aiTint, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                HzIcon(HzIcons.Sparkle, size = 16.dp, tint = colors.ai2)
            }
            HzText("Apollo", style = HzType.buttonSmall)
        }
        Paragraph("Found it. `invoiceTotals` reads `Date.now()`, so runs that cross midnight UTC land in the next tax period. I pinned the clock and re-ran the suite.")
        HzListGroup(Modifier.padding(bottom = 12.dp)) {
            HzRow(
                title = "Ran 3 tests",
                subtitle = "pnpm test invoice · 4.2s",
                subtitleStyle = HzType.footnote,
                lead = { HzRowLead(HzIcons.Terminal) },
                trailing = { HzTag("2 passed, 1 failed", tone = HzTone.Warn, dot = true) },
                chevron = true,
                onClick = onReview,
            )
        }
        // ICU keeps "30-day" together; browsers may break after the hyphen. The zero-width space allows that break.
        Paragraph("`prorates a partial month` still assumes 30-\u200Bday months. Switching it to the billing calendar:")
        HzCodeBlock(
            path = "src/invoice/proration.ts",
            modifier = Modifier.padding(bottom = 12.dp),
            trailing = { HzTag("+2 −1") },
        ) {
            HzDiffLine("const used = usage.days;", HzDiffKind.Context)
            HzDiffLine("const days = 30;", HzDiffKind.Remove)
            HzDiffLine("const days =", HzDiffKind.Add)
            HzDiffLine("  daysInPeriod(period);", HzDiffKind.Add)
            HzDiffLine("return used / days;", HzDiffKind.Context)
        }
        Row(Modifier.height(32.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (alpha in listOf(1f, 0.6f, 0.3f)) {
                    Box(Modifier.size(6.dp).background(colors.ai2.copy(alpha = alpha), CircleShape))
                }
            }
            HzText("Re-running the invoice suite…", style = HzType.subhead, color = colors.muted)
        }
    }
}

@Composable
private fun Paragraph(text: String) {
    HzText(
        inlineCode(text, HzTheme.colors.hover),
        Modifier.padding(bottom = 12.dp),
        style = HzType.body.merge(lineHeight = 24.sp),
    )
}

@Composable
private fun PublishStream() {
    Column(Modifier.padding(horizontal = Margin)) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.CenterEnd) {
            HzText(
                "Bump the version and publish a pre-release so web-console can try the fix.",
                Modifier
                    .widthIn(max = maxWidth * 0.78f)
                    .hzDepth(HzTheme.depths.raised, BubbleShape)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                style = HzType.body,
            )
        }
        HzText(
            "Version bumped to 2.4.1-next.0. Publishing needs your OK.",
            Modifier.padding(top = 8.dp, bottom = 16.dp), // the bubble's 8 bottom margin collapses into the 16
            style = HzType.body,
        )
    }
}

/** The Approve sheet: what will run, where, an "always allow" switch row, then Run once / Deny. */
@Composable
fun ApproveSheetContent(onRun: () -> Unit, onDeny: () -> Unit) {
    val colors = HzTheme.colors
    var always by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        HzRowLead(HzIcons.ShieldAlert, tint = HzLeadTint.Risk, large = true)
        Column {
            HzText("Run npm publish?", style = HzType.title.merge(letterSpacing = (-0.22).sp))
            HzText("Apollo asks before commands that leave your machine.", style = HzType.subhead, color = colors.muted)
        }
    }
    HzText(
        buildAnnotatedString {
            withStyle(SpanStyle(color = colors.muted)) { append("$ ") }
            append("npm publish --tag next")
        },
        Modifier
            .padding(bottom = 16.dp)
            .fillMaxWidth()
            .hzDepth(HzTheme.depths.sunken, RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        style = HzType.codeLarge,
    )
    Row(Modifier.padding(start = 4.dp, end = 4.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (label in listOf("Repo", "Publishes", "Registry")) HzText(label, style = HzType.subhead, color = colors.muted)
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HzText("billing-service", style = HzType.subhead.merge(fontFamily = GeistMono, fontSize = 14.sp))
            HzText("@acme/billing 2.4.1-next.0", style = HzType.subhead)
            HzText("npmjs.com · public", style = HzType.subhead)
        }
    }
    val hair = colors.hair
    Row(
        Modifier
            .padding(bottom = 20.dp)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .drawBehind {
                val h = 1.dp.toPx()
                drawRect(hair, Offset.Zero, Size(size.width, h))
                drawRect(hair, Offset(0f, size.height - h), Size(size.width, h))
            }
            .hzToggleable(always, null) { always = it }
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HzText(
            buildAnnotatedString {
                append("Always allow ")
                withStyle(SpanStyle(fontFamily = GeistMono, fontSize = 14.sp)) { append("npm publish --tag next") }
                append(" here")
            },
            Modifier.weight(1f),
            style = HzType.subhead,
        )
        HzSwitch(always, null)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HzButton("Run once", onRun, Modifier.fillMaxWidth().testTag("run-once"))
        HzButton("Deny", onDeny, Modifier.fillMaxWidth(), variant = HzButtonVariant.Ghost)
    }
}
