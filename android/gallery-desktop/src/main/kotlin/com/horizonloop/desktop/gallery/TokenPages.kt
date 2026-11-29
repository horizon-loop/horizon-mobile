package com.horizonloop.desktop.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.hzDepth
import com.horizonloop.desktop.tokens.HzDesktopTokens
import com.horizonloop.desktop.tokens.HzDesktopTokens.Space
import com.horizonloop.desktop.tokens.HzDesktopTokens.Type
import com.horizonloop.desktop.tokens.HzShadowLayer
import kotlin.math.roundToInt

@Composable
fun ColoursPage() {
    val t = LocalGallery.current
    Page("Colour", "Every --color-hz-* token of the ${if (t.dark) "dark" else "light"} theme, in source order.") {
        Grid(t.colors.all, columns = 6, rowGap = Space.s4) { (name, color) ->
            Row(Modifier.height(36.dp), horizontalArrangement = Arrangement.spacedBy(Space.s8), verticalAlignment = Alignment.CenterVertically) {
                val shape = RoundedCornerShape(HzDesktopTokens.Radius.chip)
                Box(Modifier.size(28.dp).background(color, shape).border(1.dp, t.colors.line, shape))
                Column {
                    Text(name, Type.sm)
                    Text(color.hex(), Type.xs, color = t.colors.fgMuted, mono = true)
                }
            }
        }
    }
}

@Composable
fun DepthPage() {
    val t = LocalGallery.current
    val c = t.colors
    val g = t.gradients
    val shape = RoundedCornerShape(HzDesktopTokens.Radius.key)
    Page("Depth", "Shadow tokens as layered CSS box-shadows, the gradient tokens, and the pairs the web components use.") {
        Section("Shadows") {
            Grid(t.shadows.all, columns = 8, rowGap = Space.s16) { (name, layers) ->
                Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
                    Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(88.dp, 40.dp).shadowSample(name, layers, shape))
                    }
                    Text(name, Type.sm, weight = Type.Weight.medium)
                    Text("${layers.size} layer${if (layers.size == 1) "" else "s"}", Type.xs, color = c.fgMuted)
                }
            }
        }
        Section("Gradients") {
            Grid(g.all, columns = 6, rowGap = Space.s16) { (name, gradient) ->
                Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
                    Box(Modifier.fillMaxWidth().height(40.dp).hzDepth(emptyList(), shape, gradient).border(1.dp, c.lineSoft, shape))
                    Text(name, Type.sm, weight = Type.Weight.medium)
                    Text("${gradient.angle.roundToInt()}° · ${gradient.stops.size} stops", Type.xs, color = c.fgMuted)
                }
            }
        }
        Section("In use") {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s16), verticalAlignment = Alignment.CenterVertically) {
                val control = Modifier.width(96.dp).height(HzDesktopTokens.Size.controlMd)
                Sample("Primary", control.hzDepth(t.shadows.fill, shape, g.ink), c.onInk)
                Sample("Accent", control.hzDepth(t.shadows.fill, shape, g.accent), c.fgOnAccent)
                Sample("Secondary", control.hzDepth(t.shadows.key, shape, g.key), c.fg)
                Sample("Pressed", control.hzDepth(t.shadows.keyDown, shape, c.keyDown), c.fg)
                // A toolbar tray holding a raised key (the selected item); its corners stay concentric (P3).
                val pad = Space.s4
                Row(
                    Modifier.height(HzDesktopTokens.Size.key)
                        .hzDepth(t.shadows.tray, RoundedCornerShape(HzDesktopTokens.Radius.key + pad), g.tray)
                        .padding(pad),
                    horizontalArrangement = Arrangement.spacedBy(pad),
                ) {
                    val item = Modifier.width(72.dp).height(HzDesktopTokens.Size.key - pad * 2)
                    Sample("Key", item.hzDepth(t.shadows.key, shape, g.key), c.fg)
                    Sample("Tray", item, c.fgMuted)
                }
                // Switches: the well track (on: accent fill; off: plus the 1px line-strong ring), the thumb knob.
                for (on in listOf(true, false)) {
                    val ring = HzShadowLayer(0.dp, 0.dp, 0.dp, 1.dp, c.lineStrong, inset = false)
                    Box(
                        Modifier.width(36.dp).height(20.dp)
                            .then(
                                if (on) Modifier.hzDepth(t.shadows.well, CircleShape, c.accent)
                                else Modifier.hzDepth(listOf(ring) + t.shadows.well, CircleShape, c.well),
                            )
                            .padding(Space.s2),
                        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
                    ) { Box(Modifier.size(16.dp).hzDepth(t.shadows.thumb, CircleShape, g.thumb)) }
                }
                Box(
                    Modifier.width(160.dp).height(HzDesktopTokens.Size.field)
                        .hzDepth(t.shadows.well, RoundedCornerShape(HzDesktopTokens.Radius.field), c.well)
                        .padding(horizontal = Space.s12),
                    contentAlignment = Alignment.CenterStart,
                ) { Text("Well", Type.sm, color = c.fgSubtle) }
            }
        }
    }
}

/** A shadow token on the fill the web pairs it with (key on the key gradient, fill on ink, and so on). */
@Composable
private fun Modifier.shadowSample(name: String, layers: List<HzShadowLayer>, shape: Shape): Modifier {
    val t = LocalGallery.current
    val c = t.colors
    val g = t.gradients
    return when (name) {
        "key", "btn" -> hzDepth(layers, shape, g.key)
        "key-down" -> hzDepth(layers, shape, c.keyDown)
        "fill" -> hzDepth(layers, shape, g.ink)
        "tray" -> hzDepth(layers, shape, g.tray)
        "thumb" -> hzDepth(layers, shape, g.thumb)
        "well", "inset" -> hzDepth(layers, shape, c.well)
        else -> hzDepth(layers, shape, c.surface)
    }
}

@Composable
private fun Sample(label: String, modifier: Modifier, color: Color) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(label, Type.sm, color = color, weight = Type.Weight.medium)
    }
}

@Composable
fun TypePage() {
    val c = LocalGallery.current.colors
    Page("Type", "Inter and JetBrains Mono, the web's --text-hz-* steps (size / line height, px).") {
        Section("Scale") {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s12)) {
                for ((name, step) in Type.all) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.width(120.dp)) {
                            Text(name, Type.sm, weight = Type.Weight.medium)
                            Text("${step.size.value.roundToInt()} / ${step.lineHeight.value.roundToInt()}", Type.xs, color = c.fgMuted, mono = true)
                        }
                        Text("Review the plan before the agent runs it", step)
                    }
                }
            }
        }
        Section("Weights") {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s32)) {
                Text("Regular 400", Type.lg, weight = Type.Weight.regular)
                Text("Medium 500", Type.lg, weight = Type.Weight.medium)
                Text("Semibold 600", Type.lg, weight = Type.Weight.semibold)
            }
        }
        Section("Mono") {
            Text("val depth = Modifier.hzDepth(shadow.key, shape, gradient.key)  // 0O 1lI {}[]", Type.base, mono = true)
            Text("12:04:31  run 7f3a2c  exit 0  1.24s", Type.sm, color = c.fgMuted, mono = true)
        }
        Section("Tracking") {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s32)) {
                Text("Tight heading", Type.xl, weight = Type.Weight.semibold, tracking = Type.Tracking.tight)
                Text("Normal body", Type.base, tracking = Type.Tracking.normal)
                Text("Wide label", Type.sm, tracking = Type.Tracking.wide)
                Caps("Caps label")
            }
        }
    }
}

@Composable
fun MetricsPage() {
    val c = LocalGallery.current.colors
    Page("Radius, space, size", "Corner radii, the spacing scale (P1) and control heights at comfortable density.") {
        Section("Radius") {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s24)) {
                for ((name, r) in HzDesktopTokens.Radius.all) {
                    val shape = RoundedCornerShape(r)
                    Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
                        Box(Modifier.size(64.dp).background(c.surface, shape).border(1.dp, c.lineStrong, shape))
                        Text(name, Type.sm, weight = Type.Weight.medium)
                        Text("${r.value.roundToInt()}", Type.xs, color = c.fgMuted, mono = true)
                    }
                }
            }
        }
        Section("Space") {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
                for ((name, v) in Space.all) {
                    Row(Modifier.height(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Type.xs, Modifier.width(48.dp), color = c.fgMuted, mono = true)
                        Box(Modifier.width(v).height(10.dp).background(c.accent, RoundedCornerShape(2.dp)))
                    }
                }
            }
        }
        Section("Size") {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s16), verticalAlignment = Alignment.Bottom) {
                for ((name, h) in HzDesktopTokens.Size.all) {
                    val shape = RoundedCornerShape(HzDesktopTokens.Radius.control)
                    Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
                        Box(
                            Modifier.width(72.dp).height(h).background(c.surface, shape).border(1.dp, c.line, shape),
                            contentAlignment = Alignment.Center,
                        ) { Text("${h.value.roundToInt()}", Type.xs, color = c.fgMuted, mono = true) }
                        Text(name, Type.xs)
                    }
                }
            }
        }
    }
}

/** [items] in rows of [columns] equal cells. */
@Composable
private fun <T> Grid(items: List<T>, columns: Int, rowGap: androidx.compose.ui.unit.Dp, cell: @Composable (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(rowGap)) {
        for (row in items.chunked(columns)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s16)) {
                for (item in row) Box(Modifier.weight(1f)) { cell(item) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** `#RRGGBB`, plus the alpha as a percentage when translucent. */
private fun Color.hex(): String {
    val rgb = (toArgb() and 0xFFFFFF).toString(16).uppercase().padStart(6, '0')
    return if (alpha >= 1f) "#$rgb" else "#$rgb · ${(alpha * 100).roundToInt()}%"
}
