package com.horizonloop.desktop.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.HzAlign
import com.horizonloop.desktop.HzButton
import com.horizonloop.desktop.HzButtonVariant
import com.horizonloop.desktop.HzCheckbox
import com.horizonloop.desktop.HzDialog
import com.horizonloop.desktop.HzDialogSize
import com.horizonloop.desktop.HzDialogStage
import com.horizonloop.desktop.HzFormField
import com.horizonloop.desktop.HzIcon
import com.horizonloop.desktop.HzIconButton
import com.horizonloop.desktop.HzIcons
import com.horizonloop.desktop.HzPopover
import com.horizonloop.desktop.HzSelect
import com.horizonloop.desktop.HzSelectOption
import com.horizonloop.desktop.HzSide
import com.horizonloop.desktop.HzSize
import com.horizonloop.desktop.HzText
import com.horizonloop.desktop.HzTextField
import com.horizonloop.desktop.HzTheme
import com.horizonloop.desktop.HzType
import com.horizonloop.desktop.tokens.HzDesktopTokens

private val noop = {}

/**
 * The playground's `Stage` (overlays.tsx): a canvas card that contains the dialog, the workspace text behind. Shots
 * open the dialog at once; in the gallery app it starts closed under an "Open dialog" trigger, as on the web.
 */
@Composable
private fun Stage(height: Dp, dialog: @Composable (open: Boolean, setOpen: (Boolean) -> Unit) -> Unit) {
    val c = HzTheme.colors
    val shot = LocalStoryShot.current
    var open by remember { mutableStateOf(shot) }
    HzDialogStage(
        Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(HzDesktopTokens.Radius.card)).background(c.canvas),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HzText("Workspace content behind the overlay", step = HzType.sm, color = c.fgMuted)
            if (!shot) HzButton("Open dialog", { open = true })
        }
        dialog(open) { open = it }
    }
}

/** The web `Popover` demo content: status select, "Assigned to me", Reset / Apply. */
@Composable
private fun FilterContent() {
    var status by remember { mutableStateOf("open") }
    var mine by remember { mutableStateOf(true) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HzFormField(label = "Status") {
            HzSelect(listOf(HzSelectOption("open", "Open"), HzSelectOption("closed", "Closed")), status, { status = it })
        }
        HzCheckbox(mine, { mine = it }, label = "Assigned to me")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            HzButton("Reset", noop, variant = HzButtonVariant.Ghost, size = HzSize.Sm)
            HzButton("Apply", noop, variant = HzButtonVariant.Primary, size = HzSize.Sm)
        }
    }
}

/** Stories: popover, dialog, dialog-not-dismissible. */
val overlayStories: List<Story>
    get() = listOf(
        Story("popover", 1176, 312) {
            ThemeBlockFrame {
                val c = HzTheme.colors
                val shot = LocalStoryShot.current
                var plain by remember { mutableStateOf(shot) }
                var arrowed by remember { mutableStateOf(shot) }
                Row(Modifier.fillMaxWidth().heightIn(min = 280.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HzText("No arrow", step = HzType.xs, color = c.fgSubtle)
                        HzPopover(
                            open = plain, onOpenChange = { plain = it }, side = HzSide.Right,
                            trigger = { toggle ->
                                HzIconButton(HzIcons.Filter, "Filter", toggle, variant = HzButtonVariant.Secondary, tooltip = false)
                            },
                        ) { FilterContent() }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HzText("Arrow, align center", step = HzType.xs, color = c.fgSubtle)
                        HzPopover(
                            open = arrowed, onOpenChange = { arrowed = it }, side = HzSide.Right, align = HzAlign.Center, arrow = true,
                            trigger = { toggle ->
                                HzButton("Filter", toggle, variant = HzButtonVariant.Secondary, leading = { HzIcon(HzIcons.Filter) })
                            },
                        ) {
                            HzFormField(label = "Search in") {
                                HzTextField(rememberTextFieldState("src/components"), Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }
        },
        Story("dialog", 1176, 452) {
            ThemeBlockFrame {
                Stage(420.dp) { open, setOpen ->
                    val name = rememberTextFieldState("invoice-service.ts")
                    HzDialog(
                        open = open, onOpenChange = setOpen, title = "Rename file", description = "Update references in 4 files.",
                        footer = {
                            HzButton("Cancel", { setOpen(false) }, variant = HzButtonVariant.Ghost)
                            HzButton("Rename", { setOpen(false) }, variant = HzButtonVariant.Primary)
                        },
                    ) {
                        HzFormField(label = "New name") { HzTextField(name, Modifier.fillMaxWidth()) }
                    }
                }
            }
        },
        Story("dialog-not-dismissible", 1176, 412) {
            ThemeBlockFrame {
                Stage(380.dp) { open, setOpen ->
                    HzDialog(
                        open = open, onOpenChange = setOpen, size = HzDialogSize.Sm, dismissible = false,
                        title = "Delete 12 files?", description = "This removes them from the working tree.",
                        footer = {
                            HzButton("Cancel", { setOpen(false) }, variant = HzButtonVariant.Ghost)
                            HzButton("Delete", { setOpen(false) }, variant = HzButtonVariant.Danger)
                        },
                    ) {
                        HzText(
                            "Not dismissible: no close button, Escape and outside clicks are ignored.",
                            step = HzType.md, color = HzTheme.colors.fgMuted,
                        )
                    }
                }
            }
        },
    )
