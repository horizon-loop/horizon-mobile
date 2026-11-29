package com.horizonloop.sample.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.horizonloop.desktop.HzBadge
import com.horizonloop.desktop.HzButton
import com.horizonloop.desktop.HzButtonVariant
import com.horizonloop.desktop.HzCard
import com.horizonloop.desktop.HzCheckbox
import com.horizonloop.desktop.HzFormField
import com.horizonloop.desktop.HzSegmentedControl
import com.horizonloop.desktop.HzSegmentedOption
import com.horizonloop.desktop.HzSwitch
import com.horizonloop.desktop.HzText
import com.horizonloop.desktop.HzTextField
import com.horizonloop.desktop.HzTheme
import com.horizonloop.desktop.HzTitleBar
import com.horizonloop.desktop.HzTone
import com.horizonloop.desktop.HzType
import com.horizonloop.desktop.HzWindow
import com.horizonloop.desktop.LocalHzWindowControls

/** One HzWindow (native traffic lights on macOS, a drawn title bar on Windows and Linux) with a few components. */
fun main() = application {
    HzWindow(
        onCloseRequest = ::exitApplication,
        title = "Horizon Sample",
        state = rememberWindowState(width = 720.dp, height = 520.dp),
    ) {
        HzTheme(dark = isSystemInDarkTheme()) {
            SampleScreen()
        }
    }
}

@Composable
fun SampleScreen() {
    val c = HzTheme.colors
    var mode by remember { mutableStateOf("agent") }
    var autoApprove by remember { mutableStateOf(false) }
    var notify by remember { mutableStateOf(true) }
    val name = rememberTextFieldState("Refactor billing")
    Column(Modifier.fillMaxSize().background(c.canvas)) {
        if (LocalHzWindowControls.current != null) HzTitleBar(project = "horizon-sample", branch = "main")
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            HzText("New session", step = HzType.xl, weight = HzType.semibold)
            HzCard(Modifier.width(480.dp), title = "Session", description = "Runs on your machine.") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HzFormField(label = "Name") { HzTextField(name) }
                    HzSegmentedControl(
                        options = listOf(
                            HzSegmentedOption("ask", "Ask"),
                            HzSegmentedOption("agent", "Agent"),
                            HzSegmentedOption("plan", "Plan"),
                        ),
                        value = mode,
                        onValueChange = { mode = it },
                    )
                    HzCheckbox(autoApprove, { autoApprove = it }, label = "Auto-approve read-only tools")
                    HzSwitch(notify, { notify = it }, label = "Notify when done")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HzButton("Start", onClick = {}, variant = HzButtonVariant.Primary)
                HzButton("Cancel", onClick = {})
                HzBadge("Beta", tone = HzTone.Ai)
            }
        }
    }
}
