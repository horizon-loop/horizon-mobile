package com.horizonloop.mobile.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.horizonloop.mobile.HzButton
import com.horizonloop.mobile.HzButtonSize
import com.horizonloop.mobile.HzButtonVariant
import com.horizonloop.mobile.HzCard
import com.horizonloop.mobile.HzIconButton
import com.horizonloop.mobile.HzIcons
import com.horizonloop.mobile.HzLargeTitle
import com.horizonloop.mobile.HzLeadTint
import com.horizonloop.mobile.HzListGroup
import com.horizonloop.mobile.HzNavBar
import com.horizonloop.mobile.HzRow
import com.horizonloop.mobile.HzRowLead
import com.horizonloop.mobile.HzSectionLabel
import com.horizonloop.mobile.HzTag
import com.horizonloop.mobile.HzText
import com.horizonloop.mobile.HzTheme
import com.horizonloop.mobile.HzTone
import com.horizonloop.mobile.HzType

private data class RunningAgent(val title: String, val meta: String, val progress: Float, val time: String)

private val running = listOf(
    RunningAgent("Fix flaky invoice test", "billing-service · step 3 of 7", 0.42f, "4m"),
    RunningAgent("Migrate charts to v3 API", "web-console · step 6 of 9", 0.68f, "11m"),
    RunningAgent("Add dark tokens to Tag", "design-system · step 1 of 4", 0.15f, "1m"),
)

@Composable
fun AgentsScreen(safe: PaddingValues, nav: Navigator) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(top = safe.calculateTopPadding())) {
            HzNavBar(actions = { HzIconButton(HzIcons.Search, "Search agents", onClick = {}) })
            ScrollBody(safe, bottom = 96.dp) {
                Column(Modifier.padding(horizontal = Margin)) {
                    HzLargeTitle("Agents", subtitle = "3 running · 1 needs you")
                    NeedsYouCard(
                        onDeny = {},
                        onReview = { nav.push(Route.Session(Conversation.Publish, approve = true)) },
                    )
                    HzSectionLabel("Running")
                    HzListGroup {
                        running.forEach { agent ->
                            HzRow(
                                title = agent.title,
                                subtitle = agent.meta,
                                lead = { HzRowLead(HzIcons.Bot, tint = HzLeadTint.Ai) },
                                trailing = { HzTag(agent.time, tone = HzTone.Accent, dot = true) },
                                onClick = { nav.push(Route.Session(Conversation.Invoice)) },
                                below = { Progress(agent.progress) },
                            )
                        }
                    }
                    HzSectionLabel("Done today")
                    HzListGroup {
                        HzRow(
                            title = "Retry webhooks with backoff",
                            subtitle = "billing-service · PR #212 opened",
                            lead = { HzRowLead(HzIcons.Check, tint = HzLeadTint.Ok) },
                            chevron = true,
                            onClick = { nav.push(Route.Review) },
                        )
                        HzRow(
                            title = "Split search index by locale",
                            subtitle = "web-console · merged",
                            lead = { HzRowLead(HzIcons.Check, tint = HzLeadTint.Ok) },
                            chevron = true,
                            onClick = { nav.push(Route.Review) },
                        )
                    }
                }
            }
        }
        HzButton(
            text = "New task",
            onClick = { nav.push(Route.Session(Conversation.Invoice)) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = Margin, bottom = safe.calculateBottomPadding() + 84.dp),
            variant = HzButtonVariant.Ai,
            leadingIcon = HzIcons.Sparkle,
        )
    }
}

@Composable
private fun NeedsYouCard(onDeny: () -> Unit, onReview: () -> Unit) {
    val colors = HzTheme.colors
    HzCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HzRowLead(HzIcons.ShieldAlert, tint = HzLeadTint.Risk)
                Column {
                    HzText("Apollo wants to run a command", style = HzType.headline, maxLines = 1)
                    // Inline <code> in a 16/22 block: the line keeps the block's 22pt height.
                    HzText("npm publish --tag next", style = HzType.code.merge(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 22.sp))
                    HzText("billing-service · 2 min ago", style = HzType.footnote, color = colors.muted)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HzButton("Deny", onDeny, Modifier.weight(1f), variant = HzButtonVariant.Secondary, size = HzButtonSize.Small)
                HzButton("Review", onReview, Modifier.weight(1f), variant = HzButtonVariant.Primary, size = HzButtonSize.Small)
            }
        }
    }
}

/** A 120 × 4 progress track (sunken fill) with an accent bar, 6 under the subtitle. */
@Composable
private fun Progress(value: Float) {
    Box(
        Modifier
            .padding(top = 6.dp)
            .width(120.dp)
            .height(4.dp)
            .background(HzTheme.depths.sunken.fill.first(), CircleShape),
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(value).background(HzTheme.colors.accent, CircleShape))
    }
}
