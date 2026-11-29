package com.horizonloop.desktop

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.horizonloop.desktop.tokens.HzDesktopTokens
import com.horizonloop.desktop.tokens.HzTextStep

/** Test tags of the sheet. */
object HzSheetTags {
    const val Panel = "hz-sheet-panel"
}

/**
 * Modal panel that slides in from the right edge (web `overlays/Sheet.tsx`, side right): the scrim, then a panel
 * [width] wide (at most the container), full height, the dialog colour with the window radius on its left corners,
 * `shadow-hz-4`: a header (20 padding) with the `lg` semibold [title], the `md` muted [description] and a close button,
 * then the scrolling body (20 padding). Inside an [HzDialogStage] it is contained in the stage's box, elsewhere it
 * covers the window. Escape, the close button and a press on the scrim close it ([onOpenChange] false). It slides in
 * over d3 (at rest under reduced motion) and takes focus when the user opens it.
 */
@Composable
fun HzSheet(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    description: String? = null,
    width: Dp = 640.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val host = LocalHzDialogHost.current
    val startedOpen = remember { open }
    val overlay: @Composable () -> Unit = { SheetOverlay(onOpenChange, modifier, title, description, width, !startedOpen, content) }
    if (host != null) {
        val layer = remember { HzDialogLayer() }
        SideEffect { layer.content = overlay }
        DisposableEffect(host, open) {
            if (open) host.layers += layer
            onDispose { host.layers -= layer }
        }
    } else if (open) {
        Popup(
            popupPositionProvider = HzFullWindow,
            onDismissRequest = { onOpenChange(false) },
            properties = PopupProperties(focusable = true, dismissOnClickOutside = false),
            content = overlay,
        )
    }
}

@Composable
private fun SheetOverlay(
    onOpenChange: (Boolean) -> Unit,
    modifier: Modifier,
    title: String?,
    description: String?,
    width: Dp,
    takeFocus: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = HzTheme.colors
    val reduced = HzTheme.reducedMotion
    val t = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(HzDesktopTokens.Motion.d3Ms, easing = HzDesktopTokens.Motion.out)) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (!takeFocus) return@LaunchedEffect
        withFrameNanos { }
        runCatching { focus.requestFocus() }
    }
    val r = HzDesktopTokens.Radius.window
    val shape = RoundedCornerShape(topStart = r, bottomStart = r)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .drawBehind { drawRect(c.scrim.copy(alpha = c.scrim.alpha * t.value)) }
            .pointerInput(Unit) { detectTapGestures { onOpenChange(false) } }
            .onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown && e.key == Key.Escape) { onOpenChange(false); true } else false
            },
        contentAlignment = Alignment.CenterEnd,
    ) {
        Column(
            modifier
                .testTag(HzSheetTags.Panel)
                .width(minOf(width, maxWidth))
                .fillMaxHeight()
                .graphicsLayer { translationX = size.width * (1f - t.value) }
                .hzDepth(HzTheme.shadows.elevation4, shape, c.dialog)
                .clip(shape)
                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } }
                .semantics { dialog(); paneTitle = title ?: "Sheet" }
                .focusRequester(focus)
                .focusable()
                .focusGroup(),
        ) {
            Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    if (title != null) HzText(title, step = HzType.lg, color = c.fg, weight = HzType.semibold)
                    if (description != null) HzText(description, Modifier.padding(top = 4.dp), HzType.md, c.fgMuted)
                }
                HzIconButton(HzIcons.Close, "Close", { onOpenChange(false) }, size = HzSize.Sm)
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                content = content,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Diff review
// ---------------------------------------------------------------------------------------------------------------

/** One hunk of a changed file: its `@@` [header] and its lines (each with its [HzCodeLine.diff]). */
data class HzDiffHunk(val id: String, val header: String, val lines: List<HzCodeLine>)

/** One changed file (web `DiffFile`): the line totals follow from the hunks. */
data class HzDiffFile(val path: String, val hunks: List<HzDiffHunk>, val kind: HzFileKind? = null) {
    val added: Int get() = hunks.sumOf { h -> h.lines.count { it.diff == HzDiff.Add } }
    val removed: Int get() = hunks.sumOf { h -> h.lines.count { it.diff == HzDiff.Remove } }
}

/**
 * The changed files of a review (web `ai/DiffReview.tsx`, read-only): per file a header row (a chevron that folds the
 * file, its icon, the path in `sm` mono, +added and −removed) over its hunks on `inset` with card radius: the `@@`
 * header in `xs` mono muted on `panel`, then the lines in `sm` mono on 20, signed and tinted success / danger. Files
 * sit 12 apart.
 */
@Composable
fun HzDiffReview(files: List<HzDiffFile>, modifier: Modifier = Modifier) {
    val c = HzTheme.colors
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (f in files) androidx.compose.runtime.key(f.path) {
            var open by remember { mutableStateOf(true) }
            val shape = RoundedCornerShape(HzDesktopTokens.Radius.card)
            Column(Modifier.fillMaxWidth().background(c.inset, shape).clip(shape)) {
                Row(
                    Modifier.fillMaxWidth().height(36.dp).background(c.panel)
                        .clickable(remember { MutableInteractionSource() }, null) { open = !open }
                        .semantics { stateDescription = if (open) "expanded" else "collapsed" }
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HzIcon(HzIcons.ChevronRight, Modifier.rotate(if (open) 90f else 0f), 12.dp, c.fgSubtle)
                    HzFileIcon(f.kind ?: hzFileKindFromName(f.path))
                    HzText(f.path, Modifier.weight(1f), HzType.sm, c.fg, mono = true, maxLines = 1)
                    HzText("+${f.added}", step = HzType.xs, color = c.successFg, mono = true, tabular = true, maxLines = 1)
                    HzText("−${f.removed}", step = HzType.xs, color = c.dangerFg, mono = true, tabular = true, maxLines = 1)
                }
                if (open) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val view = maxWidth
                        Column(Modifier.horizontalScroll(rememberScrollState()).widthIn(min = view).width(IntrinsicSize.Max)) {
                            for (h in f.hunks) {
                                Box(Modifier.fillMaxWidth().background(c.panel.copy(alpha = 0.6f)).padding(horizontal = 12.dp, vertical = 4.dp)) {
                                    HzText(h.header, step = HzType.xs, color = c.fgMuted, mono = true, maxLines = 1)
                                }
                                for (line in h.lines) {
                                    val tint = when (line.diff) {
                                        HzDiff.Add -> c.successTint
                                        HzDiff.Remove -> c.dangerTint
                                        null -> Color.Transparent
                                    }
                                    val sign = when (line.diff) {
                                        HzDiff.Add -> "+"
                                        HzDiff.Remove -> "-"
                                        null -> " "
                                    }
                                    Row(Modifier.fillMaxWidth().background(tint).padding(horizontal = 12.dp)) {
                                        BasicText(
                                            buildAnnotatedString {
                                                withStyle(SpanStyle(color = c.fgSubtle)) { append("$sign ") }
                                                for (tk in line.tokens) {
                                                    withStyle(SpanStyle(color = tk.kind?.color(c) ?: c.fg, fontStyle = if (tk.kind == HzSyntax.Comment) FontStyle.Italic else null)) { append(tk.text) }
                                                }
                                            },
                                            style = hzTextStyle(HzTextStep(HzType.sm.size, 20.sp), color = c.fg, mono = true),
                                            softWrap = false, maxLines = 1,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }
}

/** Builds a hunk from its lines (web `hunk()` in the IDE screen): the header counts follow from what is shown. */
fun hzDiffHunk(id: String, oldStart: Int, newStart: Int, scope: String, lines: List<Pair<HzDiff?, String>>, language: HzCodeLanguage = HzCodeLanguage.Kotlin): HzDiffHunk {
    val old = lines.count { it.first != HzDiff.Add }
    val now = lines.count { it.first != HzDiff.Remove }
    val highlighted = lines.map { (d, text) -> (hzHighlight(text, language).firstOrNull() ?: HzCodeLine(emptyList())).copy(diff = d) }
    return HzDiffHunk(id, "@@ -$oldStart,$old +$newStart,$now @@ $scope", highlighted)
}
