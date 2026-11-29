package com.horizonloop.sample.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.horizonloop.mobile.HzButton
import com.horizonloop.mobile.HzButtonVariant
import com.horizonloop.mobile.HzCard
import com.horizonloop.mobile.HzChip
import com.horizonloop.mobile.HzLargeTitle
import com.horizonloop.mobile.HzListGroup
import com.horizonloop.mobile.HzRow
import com.horizonloop.mobile.HzSectionLabel
import com.horizonloop.mobile.HzSegmented
import com.horizonloop.mobile.HzSwitchRow
import com.horizonloop.mobile.HzTag
import com.horizonloop.mobile.HzText
import com.horizonloop.mobile.HzTheme
import com.horizonloop.mobile.HzTone
import com.horizonloop.mobile.HzType

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            HzTheme {
                SampleScreen()
            }
        }
    }
}

/** A few Horizon Mobile components on one screen: title, card, chips, segmented control, list rows, buttons. */
@Composable
fun SampleScreen() {
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var notify by rememberSaveable { mutableStateOf(true) }
    var autoApprove by rememberSaveable { mutableStateOf(false) }
    var mine by rememberSaveable { mutableStateOf(true) }
    Column(
        Modifier
            .fillMaxSize()
            .background(HzTheme.colors.bg)
            .safeDrawingPadding()
            .padding(horizontal = 16.dp),
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            HzLargeTitle("Agents", subtitle = "3 running, 1 waiting for you", top = 8.dp)
            HzCard(Modifier.padding(top = 8.dp).fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HzTag("Running", tone = HzTone.Ok, dot = true)
                    HzTag("Needs review", tone = HzTone.Warn)
                }
                Spacer(Modifier.height(12.dp))
                HzText("Refactor the billing module", style = HzType.headline)
                HzText("Apollo Deep · 12 files changed", style = HzType.footnote, color = HzTheme.colors.muted)
            }
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HzChip("Mine", selected = mine, onClick = { mine = !mine })
                HzChip("Shared", selected = !mine, onClick = { mine = !mine })
            }
            HzSegmented(
                options = listOf("All", "Running", "Done"),
                selectedIndex = filter,
                onSelect = { filter = it },
                modifier = Modifier.padding(top = 16.dp),
            )
            HzSectionLabel("Notifications")
            HzListGroup {
                HzSwitchRow("Approvals", checked = notify, onCheckedChange = { notify = it })
                HzSwitchRow("Auto-approve read-only", checked = autoApprove, onCheckedChange = { autoApprove = it })
                HzRow("Quiet hours", subtitle = "22:00 to 07:00", chevron = true, onClick = {})
            }
        }
        // Actions in the thumb zone: primary first.
        Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HzButton("Start a session", onClick = {}, modifier = Modifier.fillMaxWidth())
            HzButton("Browse runs", onClick = {}, modifier = Modifier.fillMaxWidth(), variant = HzButtonVariant.Secondary)
        }
    }
}
