package com.horizonloop.desktop.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.HzContextMenu
import com.horizonloop.desktop.HzDropdownMenu
import com.horizonloop.desktop.HzIconButton
import com.horizonloop.desktop.HzIcons
import com.horizonloop.desktop.HzMenuItem
import com.horizonloop.desktop.HzMenuOption
import com.horizonloop.desktop.HzSide
import com.horizonloop.desktop.HzText
import com.horizonloop.desktop.HzTheme
import com.horizonloop.desktop.HzTooltip
import com.horizonloop.desktop.HzType
import com.horizonloop.desktop.tokens.HzDesktopTokens

/** `playground/src/sections/overlays.tsx` `dropdownItems`; the Edit submenu opens with the menu when [shot]. */
private fun dropdownItems(shot: Boolean) = listOf(
    HzMenuItem.Item("copy-path", "Copy path", HzIcons.Copy, shortcut = "⌘⇧C"),
    HzMenuItem.Item("copy-link", "Copy link", HzIcons.Link),
    HzMenuItem.Item("open-window", "Open in new window", HzIcons.ExternalLink, enabled = false),
    HzMenuItem.Submenu(
        "edit", "Edit", HzIcons.Edit, initiallyOpen = shot,
        items = listOf(
            HzMenuItem.Item("rename", "Rename", shortcut = "F2"),
            HzMenuItem.Item("duplicate", "Duplicate", shortcut = "⌘D"),
            HzMenuItem.Item("move", "Move to…"),
        ),
    ),
    HzMenuItem.Separator("s1"),
    HzMenuItem.Checkbox("wrap", "Wrap lines", checked = true),
    HzMenuItem.Checkbox("minimap", "Minimap", checked = false),
    HzMenuItem.Separator("s2"),
    HzMenuItem.Item("delete", "Delete", HzIcons.Trash, danger = true),
)

/** `ContextSpecimen`'s items: edit actions, a model radio group and a danger item. */
@Composable
private fun contextItems(): List<HzMenuItem> {
    var tier by remember { mutableStateOf("apollo-balanced") }
    return listOf(
        HzMenuItem.Item("cut", "Cut", HzIcons.Cut, shortcut = "⌘X"),
        HzMenuItem.Item("copy", "Copy", HzIcons.Copy, shortcut = "⌘C"),
        HzMenuItem.Item("paste", "Paste", HzIcons.Clipboard, shortcut = "⌘V", enabled = false),
        HzMenuItem.Separator("s1"),
        HzMenuItem.Label("model", "Model"),
        HzMenuItem.Radio(
            "tier", tier,
            listOf(
                HzMenuOption("apollo-fast", "Apollo Fast"),
                HzMenuOption("apollo-balanced", "Apollo Balanced"),
                HzMenuOption("apollo-deep", "Apollo Deep"),
            ),
        ) { tier = it },
        HzMenuItem.Separator("s2"),
        HzMenuItem.Item("delete", "Delete", HzIcons.Trash, danger = true),
    )
}

/** The specimen's right-click target: `h-24 w-72 rounded-hz-card border border-dashed border-hz-line-strong`. */
@Composable
private fun RightClickTarget() {
    val c = HzTheme.colors
    Box(
        Modifier.size(288.dp, 96.dp).drawBehind {
            val w = 1.dp.toPx()
            val r = HzDesktopTokens.Radius.card.toPx() - w / 2
            drawRoundRect(
                c.lineStrong,
                topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2),
                size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
                cornerRadius = CornerRadius(r),
                style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx()))),
            )
        },
        contentAlignment = Alignment.Center,
    ) {
        HzText("Right-click here", step = HzType.sm, color = c.fgMuted)
    }
}

/** Stories: dropdown-menu, context-menu, tooltip. */
val menuStories: List<Story>
    get() = listOf(
        Story("dropdown-menu", 580, 432) {
            val shot = LocalStoryShot.current
            ThemeBlockFrame { HzDropdownMenu(dropdownItems(shot), initiallyOpen = shot) }
        },
        Story("context-menu", 580, 432) {
            // The specimen dispatches a contextmenu event 40, 30 inside the target.
            ThemeBlockFrame {
                val at = if (LocalStoryShot.current) DpOffset(40.dp, 30.dp) else null
                HzContextMenu(contextItems(), initialPosition = at) { RightClickTarget() }
            }
        },
        Story("tooltip", 220, 80) {
            // `Tips` in data.tsx: a themed block (canvas, padding 16) holding `flex h-24 items-end gap-6 pl-2`. The
            // crop is the two buttons and their open tooltips: the block starts 10 in, 40 above the crop; left of it
            // is the Specimen card.
            val c = HzTheme.colors
            Box(Modifier.fillMaxSize().background(c.surface)) {
                Box(
                    Modifier
                        .wrapContentSize(Alignment.TopStart, unbounded = true)
                        .offset(10.dp, (-40).dp)
                        .size(400.dp, 160.dp)
                        .background(c.canvas, RoundedCornerShape(HzDesktopTokens.Radius.card))
                        .padding(16.dp),
                ) {
                    Row(
                        Modifier.height(96.dp).padding(start = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        HzTooltip("Run tests", shortcut = listOf("⌘", "R"), initiallyOpen = LocalStoryShot.current) {
                            HzIconButton(HzIcons.Play, "Run tests", {}, tooltip = false)
                        }
                        HzTooltip("Rerun failed", side = HzSide.Right, initiallyOpen = LocalStoryShot.current) {
                            HzIconButton(HzIcons.Rerun, "Rerun failed", {}, tooltip = false)
                        }
                    }
                }
            }
        },
    )
