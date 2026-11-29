package com.horizonloop.desktop.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.HzButton
import com.horizonloop.desktop.HzButtonVariant
import com.horizonloop.desktop.HzCard
import com.horizonloop.desktop.HzGroove
import com.horizonloop.desktop.HzIcons
import com.horizonloop.desktop.HzKbd
import com.horizonloop.desktop.HzKbdSize
import com.horizonloop.desktop.HzKey
import com.horizonloop.desktop.HzOrientation
import com.horizonloop.desktop.HzSize
import com.horizonloop.desktop.HzSurface
import com.horizonloop.desktop.HzText
import com.horizonloop.desktop.HzTheme
import com.horizonloop.desktop.HzTray
import com.horizonloop.desktop.HzTrayPadding
import com.horizonloop.desktop.HzTrayRadius
import com.horizonloop.desktop.HzType
import com.horizonloop.desktop.hzDepth
import com.horizonloop.desktop.tokens.HzDesktopTokens

/** Stories: surface-levels, card-elevations, tray-groove, well. */
val surfaceStories: List<Story>
    get() = listOf(
        Story("surface-levels", 1216, 278) {
            SpecimenFrame("Levels 0 to 4 on canvas") {
                // web: bg-hz-canvas rounded-hz-card p-12, a grid of five 112-tall tiles 56 apart.
                Row(
                    Modifier.fillMaxWidth().background(HzTheme.colors.canvas, RoundedCornerShape(HzDesktopTokens.Radius.card)).padding(48.dp),
                    horizontalArrangement = Arrangement.spacedBy(56.dp),
                ) {
                    for ((level, label) in listOf("0 flat", "1 card", "2 raised", "3 popover", "4 dialog").withIndex()) {
                        HzSurface(level, Modifier.weight(1f).height(112.dp)) {
                            HzText(label, Modifier.align(Alignment.BottomStart).padding(12.dp), HzType.sm, HzTheme.colors.fgMuted)
                        }
                    }
                }
            }
        },
        Story("card-elevations", 1160, 348) {
            PickFrame(background = { it.canvas }) { CardGrid(Modifier.width(1144.dp).target()) }
        },
        Story("tray-groove", 1216, 217) {
            SpecimenFrame("Tray, Groove and Kbd (tactile layer)") {
                Stack(24.dp) {
                    HzTray {
                        HzKey(HzIcons.PanelLeft, "Toggle sidebar")
                        HzKey(HzIcons.Search, "Search")
                        HzGroove()
                        HzKey(HzIcons.Play, "Run")
                        HzKey(HzIcons.Build, "Build", pressed = true)
                        HzGroove()
                        HzKbd(listOf("⌘", "K"), size = HzKbdSize.Md)
                    }
                    Inline(12.dp) {
                        HzTray(padding = HzTrayPadding.Sm, radius = HzTrayRadius.Full) {
                            val key = Modifier.size(HzTheme.sizes.keySm).hzDepth(HzTheme.shadows.key, CircleShape, HzTheme.gradients.key)
                            Box(key)
                            HzGroove()
                            Box(key)
                        }
                        HzKbd(listOf("⌘", "K"))
                        HzKbd(listOf("⇧", "⌘", "P"))
                        HzKbd(listOf("Ctrl", "Alt", "L"), size = HzKbdSize.Md)
                    }
                    HzGroove(orientation = HzOrientation.Horizontal)
                }
            }
        },
        Story("well", 176, 46) {
            PickFrame { CompactToolbar(searchModifier = Modifier.target(), searchOnly = true) }
        },
    )

private const val CARD_BODY = "All 42 checks passed. Ready to deploy."

/** data.tsx Cards, first grid: elevations 0–4, interactive, with actions, disabled; three columns 16 apart. */
@Composable
private fun CardGrid(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        for (row in (0 until 8).chunked(3)) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                for (i in row) GridCard(i, Modifier.weight(1f).fillMaxHeight())
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun GridCard(i: Int, m: Modifier) {
    when (i) {
        in 0..4 -> HzCard(m, elevation = i, title = "Elevation $i", description = "Hairline at 0, shadow above") { Body() }
        5 -> HzCard(m, title = "Interactive", description = "Hover lifts one level", onClick = {}) { Body() }
        6 -> HzCard(
            m, title = "With actions", description = "The title is the button", onClick = {},
            actions = { HzButton("Details", {}, variant = HzButtonVariant.Ghost, size = HzSize.Sm) },
        ) { Body() }
        else -> HzCard(m, title = "Disabled", description = "Dimmed, not focusable", onClick = {}, enabled = false) { Body() }
    }
}

@Composable
private fun Body() = HzText(CARD_BODY, step = HzType.md, color = HzTheme.colors.fgMuted)
