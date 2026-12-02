package com.horizonloop.mobile.gallery

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.horizonloop.mobile.HzIcons
import com.horizonloop.mobile.HzLargeTitle
import com.horizonloop.mobile.HzLeadTint
import com.horizonloop.mobile.HzListGroup
import com.horizonloop.mobile.HzNavBar
import com.horizonloop.mobile.HzRow
import com.horizonloop.mobile.HzRowLead
import com.horizonloop.mobile.HzSectionLabel
import com.horizonloop.mobile.HzTag
import com.horizonloop.mobile.HzTone

/** Inbox (no reference screen): what waits on you, and the way into the component gallery. */
@Composable
fun InboxScreen(safe: PaddingValues, nav: Navigator) {
    Column(Modifier.fillMaxSize().padding(top = safe.calculateTopPadding())) {
        HzNavBar()
        ScrollBody(safe, bottom = 96.dp) {
            Column(Modifier.padding(horizontal = Margin)) {
                HzLargeTitle("Inbox", subtitle = "2 need you")
                HzListGroup {
                    HzRow(
                        title = "Run npm publish?",
                        subtitle = "Apollo · billing-service",
                        lead = { HzRowLead(HzIcons.ShieldAlert, tint = HzLeadTint.Risk) },
                        trailing = { HzTag("approve", tone = HzTone.Risk, dot = true) },
                        onClick = { nav.push(Route.Session(Conversation.Publish, approve = true)) },
                    )
                    HzRow(
                        title = "Review changes",
                        subtitle = "Fix flaky invoice test · 3 files",
                        lead = { HzRowLead(HzIcons.GitBranch, tint = HzLeadTint.Accent) },
                        chevron = true,
                        onClick = { nav.push(Route.Review) },
                    )
                }
                HzSectionLabel("Gallery")
                HzListGroup {
                    HzRow(
                        title = "Components",
                        subtitle = "Every Horizon Mobile control",
                        lead = { HzRowLead(HzIcons.Sparkle, tint = HzLeadTint.Ai) },
                        chevron = true,
                        onClick = { nav.push(Route.Components) },
                    )
                    HzRow(
                        title = "Agent components",
                        subtitle = "Blueprint, question, review finding, decision",
                        lead = { HzRowLead(HzIcons.Sparkles, tint = HzLeadTint.Ai) },
                        chevron = true,
                        onClick = { nav.push(Route.AgentComponents) },
                    )
                }
            }
        }
    }
}
