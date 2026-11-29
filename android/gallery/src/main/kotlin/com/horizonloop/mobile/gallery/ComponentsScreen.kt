package com.horizonloop.mobile.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.horizonloop.mobile.HzButton
import com.horizonloop.mobile.HzButtonSize
import com.horizonloop.mobile.HzButtonVariant
import com.horizonloop.mobile.HzCard
import com.horizonloop.mobile.HzChip
import com.horizonloop.mobile.HzField
import com.horizonloop.mobile.HzIconButton
import com.horizonloop.mobile.HzIcons
import com.horizonloop.mobile.HzLeadTint
import com.horizonloop.mobile.HzListGroup
import com.horizonloop.mobile.HzNavBar
import com.horizonloop.mobile.HzRow
import com.horizonloop.mobile.HzRowLead
import com.horizonloop.mobile.HzSectionLabel
import com.horizonloop.mobile.HzSegmented
import com.horizonloop.mobile.HzSheetSurface
import com.horizonloop.mobile.HzSwitchRow
import com.horizonloop.mobile.HzTabBar
import com.horizonloop.mobile.HzTabItem
import com.horizonloop.mobile.HzTag
import com.horizonloop.mobile.HzText
import com.horizonloop.mobile.HzTheme
import com.horizonloop.mobile.HzToast
import com.horizonloop.mobile.HzTone
import com.horizonloop.mobile.HzType

/** The component gallery, pushed from Inbox: a nav bar over [ComponentsPage]. */
@Composable
fun ComponentsScreen(safe: PaddingValues, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(HzTheme.colors.bg).padding(top = safe.calculateTopPadding())) {
        HzNavBar(title = "Components", onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            ComponentsPage(Modifier.padding(bottom = safe.calculateBottomPadding()))
        }
    }
}

/** Every Horizon Mobile component, in the order of the design's components board. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComponentsPage(modifier: Modifier = Modifier) {
    val colors = HzTheme.colors
    var segment by rememberSaveable { mutableIntStateOf(0) }
    var chip by rememberSaveable { mutableIntStateOf(0) }
    var ask by rememberSaveable { mutableStateOf(true) }
    var auto by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var bell by rememberSaveable { mutableStateOf(true) }
    Column(modifier.fillMaxWidth().background(colors.bg).padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 32.dp)) {
        HzText("Horizon Mobile", Modifier.padding(bottom = 4.dp), style = HzType.title.merge(letterSpacing = 0.sp))
        HzText(
            "HorizonUI 1.1's palette and soft depth, rebuilt for the thumb: 44pt targets, pills, one raised tray per screen.",
            Modifier,  // its 8 bottom margin collapses into the label's 24
            style = HzType.footnote,
            color = colors.muted,
        )

        HzSectionLabel("Buttons · 52 / 36")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HzButton("Approve changes", {}, Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HzButton("Request changes", {}, Modifier.weight(1f), variant = HzButtonVariant.Secondary)
                HzButton("Skip", {}, variant = HzButtonVariant.Ghost)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HzButton("Ask Apollo", {}, Modifier.weight(1f), variant = HzButtonVariant.Ai, leadingIcon = HzIcons.Sparkle)
                HzButton("Roll back", {}, Modifier.weight(1f), variant = HzButtonVariant.Danger)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HzButton("Review", {}, size = HzButtonSize.Small)
                HzButton("Deny", {}, variant = HzButtonVariant.Secondary, size = HzButtonSize.Small)
                HzButton("Later", {}, variant = HzButtonVariant.Ghost, size = HzButtonSize.Small)
                HzButton("Retry", {}, variant = HzButtonVariant.Accent, size = HzButtonSize.Small)
            }
        }

        HzSectionLabel("Icon buttons · 44")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HzIconButton(HzIcons.ChevronLeft, "Back", {})
            HzIconButton(HzIcons.Search, "Search", {})
            HzIconButton(HzIcons.Bell, if (bell) "Notifications on" else "Notifications off", { bell = !bell }, on = bell)
            HzIconButton(HzIcons.More, "More", {})
        }

        HzSectionLabel("Segmented · chips · tags")
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HzSegmented(listOf("Changes", "Files", "Tests"), segment, { segment = it })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Failed · 2", "Running", "Deploys").forEachIndexed { i, label ->
                    HzChip(label, chip == i, { chip = i })
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HzTag("passing", tone = HzTone.Ok, dot = true)
                HzTag("2 failing", tone = HzTone.Risk, dot = true)
                HzTag("waiting", tone = HzTone.Warn, dot = true)
                HzTag("running", tone = HzTone.Accent, dot = true)
                HzTag("draft")
            }
        }

        HzSectionLabel("Fields · switches")
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HzField(rememberTextFieldState(), "Search runs", Modifier.fillMaxWidth(), leadingIcon = HzIcons.Search, pill = true)
            HzField(rememberTextFieldState(), "Branch name", Modifier.fillMaxWidth())
            HzListGroup {
                HzSwitchRow("Ask before running commands", ask, { ask = it })
                HzSwitchRow("Auto-approve read-only tools", auto, { auto = it })
            }
        }

        HzSectionLabel("List rows · 56")
        HzListGroup {
            HzRow(
                title = "Fix flaky invoice test",
                subtitle = "billing-service · step 3 of 7",
                lead = { HzRowLead(HzIcons.Bot, tint = HzLeadTint.Ai) },
                trailing = { HzTag("4m", tone = HzTone.Accent, dot = true) },
                onClick = {},
            )
            HzRow(
                title = "Retry webhooks with backoff",
                subtitle = "PR #212 opened",
                lead = { HzRowLead(HzIcons.Check, tint = HzLeadTint.Ok) },
                chevron = true,
                onClick = {},
            )
            HzRow(
                title = "Bump image resizer to 4.2",
                subtitle = "worker · e5d2b10 · 4m 40s",
                subtitleStyle = HzType.footnote.merge(fontSize = 13.sp),
                lead = { HzRowLead(HzIcons.X, tint = HzLeadTint.Risk) },
                chevron = true,
                onClick = {},
            )
        }

        HzSectionLabel("Card")
        HzCard(Modifier.fillMaxWidth()) {
            HzText("Success rate, 7 days", style = HzType.headline)
            HzText("99.2%", Modifier.padding(top = 4.dp), style = HzType.largeTitle.merge(letterSpacing = 0.sp))
            HzText("+0.4 pts", style = HzType.footnote, color = colors.okFg)
        }

        HzSectionLabel("Toast")
        HzToast("Deploy #4821 rolled back", actionLabel = "Undo")

        HzSectionLabel("Tab bar · the raised tray")
        HzTabBar(
            items = listOf(
                HzTabItem("Agents", HzIcons.Bot),
                HzTabItem("Runs", HzIcons.Activity),
                HzTabItem("Inbox", HzIcons.Inbox, badge = "2"),
                HzTabItem("Settings", HzIcons.Settings),
            ),
            selectedIndex = tab,
            onSelect = { tab = it },
        )

        HzSectionLabel("Sheet")
        HzSheetSurface(
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 20.dp),
        ) {
            HzText("Run npm publish?", Modifier.padding(bottom = 8.dp), style = HzType.title.merge(letterSpacing = 0.sp))
            HzText(
                "Sheets carry decisions; their actions sit at the bottom, primary first.",
                Modifier.padding(bottom = 16.dp),
                style = HzType.footnote,
                color = colors.muted,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HzButton("Run once", {}, Modifier.fillMaxWidth())
                HzButton("Deny", {}, Modifier.fillMaxWidth(), variant = HzButtonVariant.Ghost)
            }
        }
    }
}
