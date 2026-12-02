package com.horizonloop.mobile

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.horizonloop.core.HzBlueprintEdge
import com.horizonloop.core.HzBlueprintEdgeKind
import com.horizonloop.core.HzBlueprintFlow
import com.horizonloop.core.HzBlueprintFlowView
import com.horizonloop.core.HzBlueprintGroup
import com.horizonloop.core.HzBlueprintKind
import com.horizonloop.core.HzBlueprintLayout
import com.horizonloop.core.HzBlueprintNode
import com.horizonloop.core.HzBlueprintView
import com.horizonloop.core.HzBox
import com.horizonloop.core.HzFlowEdgeState
import com.horizonloop.core.hzBlueprintFlowView
import com.horizonloop.core.hzLayoutBlueprint
import com.horizonloop.core.hzRoundedPath
import com.horizonloop.core.hzRouteEnd
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/** A node kind's chip fill, glyph colour and glyph (phone palette). */
@Composable
private fun HzBlueprintKind.chip(): Triple<Color, Color, ImageVector> = with(HzTheme.colors) {
    when (this@chip) {
        HzBlueprintKind.Agent -> Triple(ai2.copy(alpha = 0.12f), ai2, HzIcons.Sparkles)
        HzBlueprintKind.Service -> Triple(accentTint, accentText, HzIcons.Box)
        HzBlueprintKind.Stream -> Triple(warnTint, warnFg, HzIcons.Broadcast)
        HzBlueprintKind.Function -> Triple(press, muted, HzIcons.Cpu)
        HzBlueprintKind.Store -> Triple(okTint, okFg, HzIcons.Database)
        HzBlueprintKind.Library -> Triple(accentTint, accentText, HzIcons.Layers)
        HzBlueprintKind.External -> Triple(Color.Transparent, subtle, HzIcons.Globe)
    }
}

private fun Modifier.at(b: HzBox): Modifier = offset(b.x.dp, b.y.dp).size(b.w.dp, b.h.dp)

/** The current step's ring: 2 `accent` and a 6 `accent` 18% halo around [radius]. */
private fun Modifier.currentRing(accent: Color, radius: Dp): Modifier = drawBehind {
    for ((spread, color) in listOf(6.dp to accent.copy(alpha = 0.18f), 2.dp to accent)) {
        val s = spread.toPx()
        drawRoundRect(color, Offset(-s, -s), Size(size.width + 2 * s, size.height + 2 * s), androidx.compose.ui.geometry.CornerRadius(radius.toPx() + s))
    }
}

/**
 * An architecture diagram (web `ai/Blueprint.tsx`, "Wells and keys", in its narrow layout): one level at a time, laid
 * out top to bottom (see [hzLayoutBlueprint]); the overview shows the top-level groups as closed cards, tapping one
 * opens it (a breadcrumb leads back), and edges that leave the open level end at "from" / "to" ports. Groups sink as
 * wells, typed nodes sit as flat cards, labelled edges join them (solid data, dashed async, dotted dependency). A flow
 * walks the diagram step by step: the current edge animates, past steps stay lit, the next ones are faint; the step
 * text sits over Back and Next.
 *
 * Drag pans, pinch zooms (0.4–2) at the fingers; the zoom pill shows the scale and fits again (down only, centred
 * across, top aligned). [flow], [step] and [level] ("" for the overview) are controlled when set, with their
 * callbacks; [height] is the canvas height (default 380). [fullscreen] (with [onFullscreenChange]) is controlled when
 * set; the card then fills its host's height, the canvas taking what the header and step bar leave.
 */
@Composable
fun HzBlueprint(
    title: String,
    nodes: List<HzBlueprintNode>,
    modifier: Modifier = Modifier,
    groups: List<HzBlueprintGroup> = emptyList(),
    edges: List<HzBlueprintEdge> = emptyList(),
    flows: List<HzBlueprintFlow> = emptyList(),
    flow: String? = null,
    defaultFlow: String? = null,
    onFlowChange: (String) -> Unit = {},
    step: Int? = null,
    defaultStep: Int = 0,
    onStepChange: (Int) -> Unit = {},
    level: String? = null,
    defaultLevel: String = "",
    onLevelChange: (String) -> Unit = {},
    onNodeClick: (String) -> Unit = {},
    height: Dp = 380.dp,
    fullscreen: Boolean? = null,
    onFullscreenChange: (Boolean) -> Unit = {},
) {
    val c = HzTheme.colors
    var ownFlow by remember { mutableStateOf(defaultFlow ?: flows.firstOrNull()?.id ?: "") }
    var ownStep by remember { mutableStateOf(defaultStep) }
    var ownLevel by remember { mutableStateOf(defaultLevel) }
    var ownFull by remember { mutableStateOf(false) }
    val full = fullscreen ?: ownFull
    fun setFlow(id: String) { ownFlow = id; onFlowChange(id) }
    fun setStep(i: Int) { ownStep = i; onStepChange(i) }
    fun setLevel(id: String) { ownLevel = id; onLevelChange(id) }
    val groupById = remember(groups) { groups.associateBy { it.id } }
    val levelId = (level ?: ownLevel).takeIf { it in groupById } ?: ""
    val layout = remember(nodes, groups, edges, levelId) { hzLayoutBlueprint(nodes, groups, edges, levelId, narrow = true) }
    val current = flows.firstOrNull { it.id == (flow ?: ownFlow) } ?: flows.firstOrNull()
    val steps = current?.steps.orEmpty()
    val index = if (steps.isEmpty()) 0 else (step ?: ownStep).coerceIn(0, steps.size - 1)
    val fv = hzBlueprintFlowView(layout, edges, steps, index)
    fun go(i: Int) = setStep(i.coerceIn(0, max(0, steps.size - 1)))
    var view by remember { mutableStateOf(HzBlueprintView(1f, 0f, 0f)) }
    var touched by remember(layout) { mutableStateOf(false) }
    var canvas by remember { mutableStateOf(Size.Zero) }
    val viewW = if (canvas.width > 0) canvas.width else layout.width
    val viewH = if (canvas.height > 0) canvas.height else height.value
    LaunchedEffect(layout, viewW, viewH) { if (!touched) view = HzBlueprintView.fit(layout, viewW, viewH) }
    val crumbs = remember(levelId, groups) {
        generateSequence(groupById[levelId]) { g -> g.parent?.let { groupById[it] } }.take(64).toList().asReversed()
    }
    val cardShape = RoundedCornerShape(if (full) 0.dp else 12.dp)

    Column(
        modifier
            .fillMaxWidth()
            .then(if (full) Modifier.fillMaxHeight() else Modifier)
            .testTag(HzAgentTags.Blueprint)
            .semantics { contentDescription = title }
            .agentCard(cardShape)
            .clip(cardShape),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HzText(title, Modifier.weight(1f).semantics { heading() }, style = AgentType.mdSemibold, color = c.fg)
                KeyButton(if (full) HzIcons.Minimize else HzIcons.Maximize, if (full) "Exit full screen" else "Full screen") {
                    ownFull = !full
                    onFullscreenChange(!full)
                }
            }
            if (levelId != "" || current != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        if (levelId != "") Breadcrumb(crumbs, { setLevel(groupById[levelId]?.parent ?: "") }) { setLevel(it) }
                    }
                    if (current != null) FlowMenu(flows, current) { setFlow(it); setStep(0) }
                }
            }
        }

        BlueprintCanvas(
            layout, fv, view, { touched = true; view = it }, { canvas = it },
            onFit = { touched = false; view = HzBlueprintView.fit(layout, viewW, viewH) },
            onOpen = { setLevel(it) }, onNodeClick = onNodeClick,
            modifier = if (full) Modifier.weight(1f) else Modifier.height(height),
        )

        if (steps.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        steps.indices.forEach { i ->
                            Box(
                                Modifier.height(6.dp).width(if (i == index) 16.dp else 6.dp).background(
                                    when {
                                        i < index -> c.accent.copy(alpha = 0.5f)
                                        i == index -> c.accent
                                        else -> c.grab
                                    },
                                    CircleShape,
                                ),
                            )
                        }
                    }
                    HzText("Step ${index + 1} of ${steps.size}", style = agentText(11, 14, 600), color = c.accentText, maxLines = 1)
                    Spacer(Modifier.weight(1f))
                    if (fv.chip != null) {
                        Box(Modifier.height(18.dp).background(c.accentTint, CircleShape).padding(horizontal = 7.dp), contentAlignment = Alignment.Center) {
                            HzText(fv.chip, style = agentText(11, 14, 500, mono = true), color = c.accentText, maxLines = 1)
                        }
                    }
                }
                HzText(steps[index].text, style = AgentType.sm, color = c.fg)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).alpha(if (index > 0) 1f else 0.45f)) {
                        HzButton(
                            "Back", { go(index - 1) }, Modifier.fillMaxWidth(), variant = HzButtonVariant.Secondary, size = HzButtonSize.Small,
                            leadingIcon = HzIcons.ChevronLeft, enabled = index > 0,
                        )
                    }
                    Box(Modifier.weight(1f).alpha(if (index < steps.size - 1) 1f else 0.45f)) {
                        HzButton(
                            "Next", { go(index + 1) }, Modifier.fillMaxWidth().testTag(HzAgentTags.BlueprintNext), size = HzButtonSize.Small,
                            enabled = index < steps.size - 1,
                        )
                    }
                }
            }
        }
    }
}

/** A 26 round raised key with a 14 icon (full screen). */
@Composable
private fun KeyButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(26.dp).semantics { contentDescription = label }.hzClickable(CircleShape, onClick = onClick).hzDepth(HzTheme.depths.raised, CircleShape),
        contentAlignment = Alignment.Center,
    ) { HzIcon(icon, size = 14.dp, tint = HzTheme.colors.fg) }
}

/** The flow button: a raised pill (play, the flow's name, chevron) that opens the list of flows under it. */
@Composable
private fun FlowMenu(flows: List<HzBlueprintFlow>, current: HzBlueprintFlow, onPick: (String) -> Unit) {
    val c = HzTheme.colors
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.widthIn(max = 224.dp).height(26.dp).semantics { contentDescription = "Flow: ${current.label}" }
                .hzClickable(CircleShape) { open = !open }.hzDepth(HzTheme.depths.raised, CircleShape).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HzIcon(HzIcons.Play, size = 14.dp, tint = c.fg)
            HzText(current.label, Modifier.weight(1f, fill = false), style = AgentType.smMedium, color = c.fg, maxLines = 1)
            HzIcon(HzIcons.ChevronDown, size = 14.dp, tint = c.fg)
        }
        if (open) {
            val gap = with(LocalDensity.current) { 32.dp.roundToPx() }
            Popup(alignment = Alignment.TopEnd, offset = IntOffset(0, gap), onDismissRequest = { open = false }, properties = PopupProperties(focusable = true)) {
                Column(Modifier.width(220.dp).hzDepth(HzTheme.depths.sheet, RoundedCornerShape(16.dp)).padding(6.dp)) {
                    for (f in flows) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp)
                                .hzClickable(RoundedCornerShape(10.dp), role = Role.RadioButton) { open = false; onPick(f.id) }
                                .semantics { selected = f.id == current.id }
                                .padding(horizontal = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HzText(f.label, Modifier.weight(1f), style = HzType.subhead, color = c.fg, maxLines = 1)
                            if (f.id == current.id) HzIcon(HzIcons.Check, size = 16.dp, tint = c.accent)
                        }
                    }
                }
            }
        }
    }
}

/** "‹ Overview / Client app". */
@Composable
private fun Breadcrumb(crumbs: List<HzBlueprintGroup>, onUp: () -> Unit, onLevel: (String) -> Unit) {
    val c = HzTheme.colors
    Row(Modifier.semantics { contentDescription = "Diagram level" }, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        AgentRoundButton(HzIcons.ChevronLeft, "Up one level", onUp, Modifier.offset(x = (-4).dp), size = 20.dp, tint = c.muted)
        HzText("Overview", Modifier.hzClickable(null) { onLevel("") }, style = AgentType.sm, color = c.muted, maxLines = 1)
        crumbs.forEachIndexed { i, g ->
            HzText("/", style = AgentType.sm, color = c.subtle, maxLines = 1)
            if (i == crumbs.size - 1) HzText(g.label, style = AgentType.smMedium, color = c.fg, maxLines = 1)
            else HzText(g.label, Modifier.hzClickable(null) { onLevel(g.id) }, style = AgentType.sm, color = c.muted, maxLines = 1)
        }
    }
}

/** The canvas: the dot grid, the diagram under the view's pan and zoom, and the zoom pill. */
@Composable
private fun BlueprintCanvas(
    layout: HzBlueprintLayout,
    fv: HzBlueprintFlowView,
    view: HzBlueprintView,
    onView: (HzBlueprintView) -> Unit,
    onSize: (Size) -> Unit,
    onFit: () -> Unit,
    onOpen: (String) -> Unit,
    onNodeClick: (String) -> Unit,
    modifier: Modifier,
) {
    val c = HzTheme.colors
    val density = LocalDensity.current.density
    val currentView by rememberUpdatedState(view)
    val grid = c.grab
    Box(
        modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Diagram" }
            .clip(RoundedCornerShape(0.dp))
            .background(c.panel)
            .drawBehind {
                val step = 16.dp.toPx()
                var y = step / 2
                while (y < size.height) {
                    var x = step / 2
                    while (x < size.width) { drawCircle(grid, 0.75.dp.toPx(), Offset(x, y)); x += step }
                    y += step
                }
            }
            .onSizeChanged { onSize(Size(it.width / density, it.height / density)) }
            .pointerInput(layout) {
                // Drag pans (a press that moves 4 or more is a drag: it takes the tap); two fingers pinch.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var dragged = false
                    var last = down.position
                    var pinch: Float? = null
                    while (true) {
                        val e = awaitPointerEvent()
                        val pressed = e.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size >= 2) {
                            val (a, b) = pressed
                            val d = hypot(a.position.x - b.position.x, a.position.y - b.position.y)
                            val p = pinch
                            if (p != null && p > 0f) {
                                onView(currentView.zoomAt(d / p, (a.position.x + b.position.x) / 2 / density, (a.position.y + b.position.y) / 2 / density))
                            }
                            pinch = d
                            dragged = true
                            e.changes.forEach { it.consume() }
                            continue
                        }
                        pinch = null
                        val ch = pressed.first()
                        if (!dragged && (ch.position - down.position).getDistance() < 4 * density) continue
                        if (!dragged) last = ch.position
                        dragged = true
                        val delta = ch.position - last
                        last = ch.position
                        onView(currentView.copy(x = currentView.x + delta.x / density, y = currentView.y + delta.y / density))
                        ch.consume()
                    }
                }
            },
    ) {
        Box(
            Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .requiredSize(layout.width.dp, layout.height.dp)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = view.x * density
                    translationY = view.y * density
                    scaleX = view.zoom
                    scaleY = view.zoom
                },
        ) { Diagram(layout, fv, onOpen, onNodeClick) }
        Row(
            Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 10.dp).height(26.dp)
                .agentCard(CircleShape).padding(start = 8.dp, end = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HzText("${(view.zoom * 100).roundToInt()}%", style = AgentType.monoXs, color = c.muted, maxLines = 1)
            AgentRoundButton(HzIcons.Scan, "Fit to view", onFit, size = 22.dp, tint = c.muted)
        }
    }
}

@Composable
private fun Diagram(layout: HzBlueprintLayout, fv: HzBlueprintFlowView, onOpen: (String) -> Unit, onNodeClick: (String) -> Unit) {
    val c = HzTheme.colors
    for (g in layout.groups.filter { !it.collapsed }) {
        val outer = g.depth <= 1
        val shape = RoundedCornerShape(if (outer) 16.dp else 12.dp)
        Box(
            Modifier.at(g.box).testTag(HzAgentTags.BlueprintGroup)
                .then(if (outer) Modifier.hzDepth(HzTheme.depths.sunken, shape) else Modifier.background(c.card.copy(alpha = 0.45f), shape).dashedBorder(c.grab, 12.dp)),
        ) {
            Row(
                Modifier.align(Alignment.TopEnd).padding(top = 9.dp, end = 12.dp)
                    .hzClickable(null) { onOpen(g.group.id) }
                    .semantics(mergeDescendants = true) { contentDescription = "Open ${g.group.label}, ${g.nodes} ${if (g.nodes == 1) "node" else "nodes"}" },
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val label = agentText(10, 12, 500, mono = true).copy(letterSpacing = 0.1.em)
                HzText(g.group.label.uppercase(), style = label, color = c.subtle, maxLines = 1)
                HzText("${g.count}", Modifier.alpha(0.7f), style = label.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = c.subtle, maxLines = 1)
            }
        }
    }
    Edges(layout, fv, Modifier.requiredSize(layout.width.dp, layout.height.dp))
    for (g in layout.groups.filter { it.collapsed }) {
        val shape = RoundedCornerShape(12.dp)
        Row(
            Modifier.at(g.box).testTag(HzAgentTags.BlueprintGroup)
                .then(if (g.vid in fv.lit) Modifier.currentRing(c.accent, 12.dp) else Modifier)
                .hzDepth(HzTheme.depths.sunken, shape)
                .hzClickable(shape) { onOpen(g.group.id) }
                .semantics(mergeDescendants = true) { contentDescription = "Open ${g.group.label}, ${g.nodes} ${if (g.nodes == 1) "node" else "nodes"}" }
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                HzText(g.group.label, style = AgentType.baseMedium, color = c.fg, maxLines = 1)
                HzText("${g.nodes} ${if (g.nodes == 1) "node" else "nodes"}", style = AgentType.monoXs, color = c.muted, maxLines = 1)
            }
            HzIcon(HzIcons.ChevronRight, size = 14.dp, tint = c.subtle)
        }
    }
    for (n in layout.nodes) {
        val shape = RoundedCornerShape(12.dp)
        val external = n.node.kind == HzBlueprintKind.External
        val lit = n.vid in fv.lit
        val (chipBg, chipFg, icon) = n.node.kind.chip()
        Row(
            Modifier.at(n.box).testTag(HzAgentTags.BlueprintNode)
                .then(if (lit) Modifier.currentRing(c.accent, 12.dp) else Modifier)
                .then(
                    when {
                        external -> Modifier.dashedBorder(c.grab, 12.dp)
                        else -> Modifier.hzDepth(HzTheme.depths.card, shape)
                    },
                )
                .hzClickable(shape) { onNodeClick(n.node.id) }
                .semantics(mergeDescendants = true) {
                    contentDescription = "${n.node.kind.text}: ${n.node.label}"
                    if (lit) selected = true
                }
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(28.dp).background(chipBg, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                HzIcon(icon, size = 16.dp, tint = chipFg)
            }
            Column(Modifier.weight(1f)) {
                HzText(n.node.label, style = AgentType.baseMedium, color = c.fg, maxLines = 1)
                if (n.node.detail != null) HzText(n.node.detail, style = AgentType.monoXs, color = c.muted, maxLines = 1)
            }
        }
    }
    for (p in layout.ports) {
        Row(
            Modifier.at(p.box).background(c.card, CircleShape).dashedBorder(c.grab, (p.box.h / 2).dp).padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (p.incoming) HzIcon(HzIcons.CornerDownRight, size = 12.dp, tint = c.muted)
            HzText(p.label, style = AgentType.xs, color = c.muted, maxLines = 1)
        }
    }
    for (e in layout.edges) {
        val l = e.label ?: continue
        val st = fv.edgeState[e.key] ?: HzFlowEdgeState.Off
        val (bg, fg, ring) = when (st) {
            HzFlowEdgeState.Off -> Triple(c.card, c.muted, c.hair)
            HzFlowEdgeState.Current -> Triple(c.accentTint, c.accentText, c.accent.copy(alpha = 0.35f))
            else -> Triple(c.card, c.accentText, c.accent.copy(alpha = 0.35f))
        }
        val shape = RoundedCornerShape(6.dp)
        Box(
            Modifier
                .offset(l.x.dp, l.y.dp)
                .layout { measurable, constraints ->
                    val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    layout(p.width, p.height) { p.place(-p.width / 2, -p.height / 2) }
                }
                .alpha(if (st == HzFlowEdgeState.Next) 0.75f else 1f)
                .height(18.dp)
                .drawBehind {
                    val w = 1.dp.toPx()
                    drawRoundRect(ring, Offset(-w, -w), Size(size.width + 2 * w, size.height + 2 * w), androidx.compose.ui.geometry.CornerRadius(6.dp.toPx() + w))
                }
                .background(bg, shape)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) { HzText(l.text, style = agentText(11, 18), color = fg, maxLines = 1) }
    }
}

@Composable
private fun Edges(layout: HzBlueprintLayout, fv: HzBlueprintFlowView, modifier: Modifier) {
    val c = HzTheme.colors
    val t = rememberInfiniteTransition(label = "hz-flow")
    val phase by t.animateFloat(0f, 10f, infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Restart), label = "hz-flow")
    Canvas(modifier) {
        val d = density
        for (e in layout.edges) {
            val st = fv.edgeState[e.key] ?: HzFlowEdgeState.Off
            val path = hzRoundedPath(e.points, d)
            val color = when (st) {
                HzFlowEdgeState.Off -> c.grab
                HzFlowEdgeState.Next -> c.accent.copy(alpha = 0.45f)
                else -> c.accent
            }
            val dash = when (st) {
                HzFlowEdgeState.Current -> floatArrayOf(6f, 4f)
                HzFlowEdgeState.Next -> floatArrayOf(4f, 4f)
                else -> when (e.kind) {
                    HzBlueprintEdgeKind.Data -> null
                    HzBlueprintEdgeKind.Async -> floatArrayOf(5f, 5f)
                    HzBlueprintEdgeKind.Dependency -> floatArrayOf(1.5f, 4f)
                }
            }
            val effect = dash?.let { PathEffect.dashPathEffect(FloatArray(it.size) { i -> it[i] * d }, if (st == HzFlowEdgeState.Current) phase * d else 0f) }
            if (st == HzFlowEdgeState.Current) {
                for ((w, a) in listOf(8f to 0.12f, 5f to 0.2f)) {
                    drawPath(path, c.accent.copy(alpha = a), style = Stroke(w * d, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect))
                }
            }
            drawPath(path, color, style = Stroke((if (st == HzFlowEdgeState.Current) 2.25f else 1.5f) * d, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect))
            val (end, dir) = hzRouteEnd(e.points)
            val (ux, uy) = dir
            val tx = end.first * d
            val ty = end.second * d
            drawPath(
                Path().apply {
                    moveTo(tx, ty)
                    lineTo(tx - ux * 8 * d - uy * 4 * d, ty - uy * 8 * d + ux * 4 * d)
                    lineTo(tx - ux * 8 * d + uy * 4 * d, ty - uy * 8 * d - ux * 4 * d)
                    close()
                },
                if (st == HzFlowEdgeState.Off) c.grab else c.accent,
            )
        }
    }
}
