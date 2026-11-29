package com.horizonloop.mobile.gallery

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.horizonloop.mobile.HzChip
import com.horizonloop.mobile.HzIcon
import com.horizonloop.mobile.HzIconButton
import com.horizonloop.mobile.HzIcons
import com.horizonloop.mobile.HzLargeTitle
import com.horizonloop.mobile.HzLeadTint
import com.horizonloop.mobile.HzListGroup
import com.horizonloop.mobile.HzNavBar
import com.horizonloop.mobile.HzRow
import com.horizonloop.mobile.HzRowLead
import com.horizonloop.mobile.HzSectionLabel
import com.horizonloop.mobile.HzText
import com.horizonloop.mobile.HzTheme
import com.horizonloop.mobile.HzToast
import com.horizonloop.mobile.HzType
import com.horizonloop.mobile.hzClickable
import com.horizonloop.mobile.hzDepth
import com.horizonloop.mobile.hzSeparatorInset
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class Run(val title: String, val meta: String, val time: String, val icon: ImageVector, val tint: HzLeadTint)

private val today = listOf(
    Run("Add usage chart to billing overview", "web-console · a41c9e2 · 3m 02s", "now", HzIcons.Loader, HzLeadTint.Accent),
    Run("Bump tokens to 1.1 and regenerate themes", "design-system · c7d0e54 · 1m 47s", "10:58", HzIcons.CircleX, HzLeadTint.Risk),
    Run("Deploy #4821: ship usage-based pricing page", "web-console · 7be2f90 · 6m 31s", "10:41", HzIcons.Rocket, HzLeadTint.Risk),
    Run("Fix webhook retry backoff for Stripe events", "billing-service · 9f3b21c · 4m 18s", "09:26", HzIcons.CircleCheck, HzLeadTint.Ok),
    Run("Migrate invoices table to bigint ids", "billing-service · 2d81aa6 · 8m 54s", "08:13", HzIcons.CircleCheck, HzLeadTint.Ok),
)

private val yesterday = listOf(
    Run("Split Button into Button and IconButton", "design-system · 51c0d3e · 2m 09s", "18:37", HzIcons.CircleCheck, HzLeadTint.Ok),
    Run("Deploy #4817: dunning emails v2", "billing-service · e04b7c1 · 5m 40s", "16:05", HzIcons.Rocket, HzLeadTint.Ok),
)

private val filters = listOf("All", "Failed", "Running", "Deploys", "Scheduled")

/** Runs: filter chips, today's and yesterday's runs; the failed run starts swiped open and the rollback toast shows. */
@Composable
fun RunsScreen(safe: PaddingValues, nav: Navigator, swipedOpen: Boolean = true, toast: Boolean = true) {
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var showToast by rememberSaveable { mutableStateOf(toast) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(top = safe.calculateTopPadding())) {
            HzNavBar(actions = { HzIconButton(HzIcons.Filter, "Filter runs", onClick = {}) })
            ScrollBody(safe, bottom = 96.dp) {
                HzLargeTitle("Runs", Modifier.padding(horizontal = Margin))
                Row(
                    Modifier
                        .padding(top = 4.dp) // the title's 4 bottom margin collapses into the strip's 8
                        .horizontalScroll(rememberScrollState())
                        // The strip runs to the right screen edge; 4 above and below make the 36 chips 44 targets.
                        .padding(start = Margin, top = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    filters.forEachIndexed { i, label ->
                        HzChip(
                            text = label,
                            selected = filter == i,
                            onClick = { filter = i },
                            trailing = if (label == "Failed") {
                                {
                                    HzText(
                                        "2",
                                        style = HzType.code.merge(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 12.sp),
                                        color = HzTheme.colors.riskFg,
                                    )
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
                Column(Modifier.padding(horizontal = Margin)) {
                    HzSectionLabel("Today")
                    HzListGroup {
                        today.forEachIndexed { i, run ->
                            if (i == 1) SwipeRow(run, swipedOpen) else RunRow(run, nav)
                        }
                    }
                    HzSectionLabel("Yesterday")
                    HzListGroup { yesterday.forEach { RunRow(it, nav) } }
                }
            }
        }
        if (showToast) {
            HzToast(
                text = "Deploy #4821 rolled back",
                modifier = bottomTray(safe, above = 80.dp),
                icon = HzIcons.RotateCcw,
                iconTint = HzTheme.colors.riskFg,
                actionLabel = "Undo",
                onAction = { showToast = false },
            )
        }
    }
}

@Composable
private fun RunRow(run: Run, nav: Navigator, modifier: Modifier = Modifier) {
    HzRow(
        title = run.title,
        modifier = modifier,
        subtitle = run.meta,
        subtitleStyle = HzType.code,
        lead = { HzRowLead(run.icon, tint = run.tint) },
        trailing = { HzText(run.time, style = HzType.footnote, color = HzTheme.colors.muted, maxLines = 1) },
        chevron = true,
        onClick = { nav.push(Route.Review) },
    )
}

private val ActionWidth = 72.dp

/** A run row with Retry and Logs behind it: drag left to reveal (144), right to close. */
@Composable
private fun SwipeRow(run: Run, open: Boolean) {
    val reveal = with(LocalDensity.current) { (ActionWidth * 2).toPx() }
    val offset = remember { Animatable(if (open) -reveal else 0f) }
    val scope = rememberCoroutineScope()
    Box(
        Modifier
            .fillMaxWidth()
            .hzSeparatorInset(60.dp),
    ) {
        Row(Modifier.matchParentSize(), horizontalArrangement = Arrangement.End) {
            SwipeAction("Retry", HzIcons.RotateCcw, accent = true) { scope.launch { offset.animateTo(0f) } }
            SwipeAction("Logs", HzIcons.FileText, accent = false) { scope.launch { offset.animateTo(0f) } }
        }
        Box(
            Modifier
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .background(HzTheme.colors.card)
                .draggable(
                    state = rememberDraggableState { d -> scope.launch { offset.snapTo((offset.value + d).coerceIn(-reveal, 0f)) } },
                    orientation = Orientation.Horizontal,
                    onDragStopped = { v -> offset.animateTo(if (offset.value < -reveal / 2 || v < -800f) -reveal else 0f) },
                ),
        ) {
            HzRow(
                title = run.title,
                subtitle = run.meta,
                subtitleStyle = HzType.code,
                lead = { HzRowLead(run.icon, tint = run.tint) },
                trailing = { HzText(run.time, style = HzType.footnote, color = HzTheme.colors.muted, maxLines = 1) },
                chevron = true,
            )
        }
    }
}

@Composable
private fun SwipeAction(label: String, icon: ImageVector, accent: Boolean, onClick: () -> Unit) {
    val colors = HzTheme.colors
    val depth = if (accent) HzTheme.depths.accent else HzTheme.depths.raised.copy(ring = null, litEdge = null, drops = emptyList())
    val fg: Color = if (accent) colors.accentFg else colors.fg
    Column(
        Modifier
            .width(ActionWidth)
            .fillMaxHeight()
            .hzClickable(RectangleShape, onClick = onClick)
            .hzDepth(depth, RectangleShape),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HzIcon(icon, size = 18.dp, tint = fg)
        HzText(label, style = HzType.footnote.merge(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 16.sp), color = fg)
    }
}
