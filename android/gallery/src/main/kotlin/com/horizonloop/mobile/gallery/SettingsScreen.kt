package com.horizonloop.mobile.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.horizonloop.mobile.HzCard
import com.horizonloop.mobile.HzIcon
import com.horizonloop.mobile.HzIcons
import com.horizonloop.mobile.HzLargeTitle
import com.horizonloop.mobile.HzLeadTint
import com.horizonloop.mobile.HzListGroup
import com.horizonloop.mobile.HzRow
import com.horizonloop.mobile.HzRowLead
import com.horizonloop.mobile.HzSectionLabel
import com.horizonloop.mobile.HzSegmented
import com.horizonloop.mobile.HzSwitchRow
import com.horizonloop.mobile.HzText
import com.horizonloop.mobile.HzTheme
import com.horizonloop.mobile.HzType
import com.horizonloop.mobile.hzClickable

/** Settings: account, agent and notification switches, the app theme (live), about, sign out. */
@Composable
fun SettingsScreen(safe: PaddingValues, themeMode: Int, onThemeMode: (Int) -> Unit) {
    val colors = HzTheme.colors
    var askCommands by rememberSaveable { mutableStateOf(true) }
    var autoReadOnly by rememberSaveable { mutableStateOf(false) }
    var approvals by rememberSaveable { mutableStateOf(true) }
    var failures by rememberSaveable { mutableStateOf(true) }
    Column(Modifier.fillMaxSize().padding(top = safe.calculateTopPadding())) {
        ScrollBody(safe, bottom = 96.dp) {
            Column(Modifier.padding(horizontal = Margin)) {
                HzLargeTitle("Settings", top = 8.dp)
                // The title's 4 bottom margin collapses into the card's 12.
                HzCard(Modifier.padding(top = 8.dp).fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(48.dp)
                                .background(
                                    Brush.linearGradient(listOf(colors.ai1, colors.ai2), start = Offset.Zero, end = Offset.Infinite),
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            HzText("AL", style = HzType.navTitle.merge(lineHeight = 17.sp, letterSpacing = 0.34.sp), color = colors.accentFg)
                        }
                        Column(Modifier.weight(1f)) {
                            HzText("Ada Lovelace", style = HzType.navTitle, maxLines = 1)
                            HzText("ada@example.com", style = HzType.footnote, color = colors.muted, maxLines = 1)
                        }
                        HzIcon(HzIcons.ChevronRight, size = 18.dp, tint = colors.muted)
                    }
                }
                HzSectionLabel("Agents", top = 20.dp)
                HzListGroup {
                    HzRow(
                        title = "Default model",
                        lead = { HzRowLead(HzIcons.Sparkle, tint = HzLeadTint.Ai) },
                        trailing = { Value("Apollo Deep") },
                        chevron = true,
                        onClick = {},
                    )
                    HzSwitchRow("Ask before running commands", askCommands, { askCommands = it }, lead = { HzRowLead(HzIcons.Terminal) })
                    HzSwitchRow("Auto-approve read-only tools", autoReadOnly, { autoReadOnly = it }, lead = { HzRowLead(HzIcons.Eye) })
                }
                HzSectionLabel("Notifications", top = 20.dp)
                HzListGroup {
                    HzSwitchRow("Approvals", approvals, { approvals = it }, lead = { HzRowLead(HzIcons.ShieldCheck, tint = HzLeadTint.Accent) })
                    HzSwitchRow("Run failures", failures, { failures = it }, lead = { HzRowLead(HzIcons.TriangleAlert, tint = HzLeadTint.Risk) })
                    HzRow(
                        title = "Quiet hours",
                        lead = { HzRowLead(HzIcons.Moon) },
                        trailing = { Value("22:00–07:00") },
                        chevron = true,
                        onClick = {},
                    )
                }
                HzSectionLabel("Appearance", top = 20.dp)
                HzCard(Modifier.fillMaxWidth()) {
                    HzSegmented(listOf("Light", "Dark", "System"), themeMode, onThemeMode)
                }
                HzSectionLabel("About", top = 20.dp)
                HzListGroup {
                    HzRow(
                        title = "Version",
                        lead = { HzRowLead(HzIcons.Info) },
                        trailing = { HzText("1.1.0", style = HzType.code.merge(fontSize = 14.sp), color = colors.muted) },
                    )
                }
                HzListGroup(Modifier.padding(top = 20.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .hzClickable(null, onClick = {}),
                        contentAlignment = Alignment.Center,
                    ) {
                        HzText("Sign out", style = HzType.headline, color = colors.risk)
                    }
                }
            }
        }
    }
}

@Composable
private fun Value(text: String) {
    HzText(text, style = HzType.subhead, color = HzTheme.colors.muted, maxLines = 1)
}
