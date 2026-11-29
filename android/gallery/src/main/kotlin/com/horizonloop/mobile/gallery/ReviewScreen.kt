package com.horizonloop.mobile.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.horizonloop.mobile.hzSeparatorInset
import androidx.compose.ui.unit.sp
import com.horizonloop.mobile.HzActionBar
import com.horizonloop.mobile.HzButton
import com.horizonloop.mobile.HzButtonVariant
import com.horizonloop.mobile.HzCard
import com.horizonloop.mobile.HzDiffHunk
import com.horizonloop.mobile.HzDiffKind
import com.horizonloop.mobile.HzDiffLine
import com.horizonloop.mobile.HzIcon
import com.horizonloop.mobile.HzIconButton
import com.horizonloop.mobile.HzIcons
import com.horizonloop.mobile.HzListGroup
import com.horizonloop.mobile.HzNavBar
import com.horizonloop.mobile.HzRow
import com.horizonloop.mobile.HzRowLead
import com.horizonloop.mobile.HzSegmented
import com.horizonloop.mobile.HzTag
import com.horizonloop.mobile.HzText
import com.horizonloop.mobile.HzTheme
import com.horizonloop.mobile.HzTone
import com.horizonloop.mobile.HzType

private val diff = listOf(
    Triple("38", HzDiffKind.Context, "export function prorate("),
    Triple("39", HzDiffKind.Context, "  usage: Usage,"),
    Triple("40", HzDiffKind.Remove, "  now = Date.now(),"),
    Triple("40", HzDiffKind.Add, "  clock: Clock,"),
    Triple("41", HzDiffKind.Context, ") {"),
    Triple("42", HzDiffKind.Remove, "  const days = 30;"),
    Triple("42", HzDiffKind.Add, "  const period ="),
    Triple("43", HzDiffKind.Add, "    periodAt(clock.now());"),
    Triple("44", HzDiffKind.Add, "  const days ="),
    Triple("45", HzDiffKind.Add, "    daysInPeriod(period);"),
    Triple("46", HzDiffKind.Context, "  return usage.days / days;"),
)

/** Review changes: summary card, Changes / Files / Tests, the diff, and the Request changes / Approve tray. */
@Composable
fun ReviewScreen(safe: PaddingValues, onBack: () -> Unit) {
    val colors = HzTheme.colors
    var segment by rememberSaveable { mutableIntStateOf(0) }
    val mono14 = HzType.code.merge(fontWeight = FontWeight.Medium, fontSize = 14.sp)
    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize().padding(top = safe.calculateTopPadding())) {
            HzNavBar(title = "Review changes", onBack = onBack, actions = { HzIconButton(HzIcons.More, "More", onClick = {}) })
            ScrollBody(safe, bottom = 88.dp, top = 8.dp) {
                Column(Modifier.padding(horizontal = Margin)) {
                    HzCard(Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            HzText("Fix flaky invoice test", Modifier.weight(1f), style = HzType.navTitle, maxLines = 1)
                            HzTag("touches billing", tone = HzTone.Risk, dot = true)
                        }
                        Row(
                            Modifier.padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HzIcon(HzIcons.GitBranch, size = 16.dp, tint = colors.muted)
                            HzText("apollo/pin-invoice-clock → main", style = HzType.footnote, color = colors.muted, maxLines = 1)
                        }
                        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            HzText("3 files", style = mono14)
                            HzText("+42", style = mono14, color = colors.okFg)
                            HzText("−18", style = mono14, color = colors.riskFg)
                        }
                    }
                    HzSegmented(
                        listOf("Changes", "Files", "Tests"),
                        segment,
                        { segment = it },
                        Modifier.padding(vertical = 16.dp),
                        textStyle = HzType.chip.merge(fontSize = 15.sp),
                    )
                    HzListGroup {
                        FileRow("invoice/proration.ts", "src · TypeScript", "+14", "−6", expanded = true)
                        Column(Modifier.hzSeparatorInset(Dp.Unspecified)) {
                            HzDiffHunk("@@ -38,7 +38,9 @@ prorate()")
                            Column(Modifier.padding(bottom = 8.dp)) {
                                diff.forEach { (n, kind, text) -> HzDiffLine(text, kind, number = n) }
                            }
                        }
                    }
                    HzListGroup(Modifier.padding(top = 12.dp)) {
                        FileRow("invoice/clock.ts", "src · new file", "+20", "−4")
                        FileRow("totals.test.ts", "test/invoice", "+8", "−8")
                    }
                }
            }
        }
        HzActionBar(bottomTray(safe)) {
            HzButton("Request changes", {}, Modifier.weight(1f), variant = HzButtonVariant.Secondary, contentPadding = 12.dp)
            HzButton("Approve", onBack, Modifier.weight(1f), leadingIcon = HzIcons.Check, contentPadding = 12.dp)
        }
    }
}

@Composable
private fun FileRow(path: String, dir: String, adds: String, dels: String, expanded: Boolean = false) {
    val colors = HzTheme.colors
    val count = HzType.code.merge(fontWeight = FontWeight.Medium, lineHeight = 16.sp)
    HzRow(
        title = path,
        subtitle = dir,
        titleStyle = HzType.code.merge(fontWeight = FontWeight.Medium, fontSize = 14.sp),
        lead = { HzRowLead(HzIcons.FileCode) },
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HzText(adds, style = count, color = colors.okFg)
                HzText(dels, style = count, color = colors.riskFg)
            }
        },
        chevron = true,
        chevronIcon = if (expanded) HzIcons.ChevronDown else HzIcons.ChevronRight,
        onClick = {},
    )
}
