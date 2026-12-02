package com.horizonloop.a2ui

import androidx.a2ui.compose.runtime.A2uiComponentProperties
import androidx.a2ui.compose.runtime.A2uiComponentReference
import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.a2ui.compose.runtime.A2uiComponentState
import androidx.a2ui.compose.runtime.A2uiProperty
import androidx.a2ui.compose.runtime.ProvideActionInterceptor
import androidx.a2ui.compose.runtime.observeA2uiComponentState
import androidx.a2ui.compose.ui.A2uiComponent
import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1
import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1.AccessibilityAttributes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.horizonloop.mobile.HzCard
import com.horizonloop.mobile.HzSegmented
import com.horizonloop.mobile.HzText
import com.horizonloop.mobile.HzTheme
import com.horizonloop.mobile.HzType
import com.horizonloop.mobile.hzClickable
import com.horizonloop.mobile.tokens.HzTokens
import com.horizonloop.a2ui.horizon.MobileSheet

// Basic Catalog layout views: Row, Column, List, Card, Tabs, Modal, Divider.

/** A resolved child: its state, and its `weight` when it has one. */
private class Child(val state: A2uiComponentState) {
    val component = (state as? A2uiComponentState.Success)?.component
    val weight: Float? = component?.properties?.get(A2uiBasicCatalogV1.WeightProperty)?.toFloat()
    val type: String? get() = component?.type
}

@Composable
private fun A2uiComponentScope.resolve(references: List<A2uiComponentReference>): List<Child> =
    references.map { Child(observeA2uiComponentState(it)) }

@Composable
private fun Child.Draw(modifier: Modifier = Modifier) {
    component?.let { A2uiComponent(it, modifier) }
}

/**
 * `Row` on the phone, `gap` on the 4dp step scale (default 2): a row made only of buttons is the shared button bar;
 * `wrap` flows onto new lines; weighted children share the width; any other row that does not fit on one line stacks.
 */
internal object MobileRow : A2uiBasicCatalogV1.Row {
    @Composable
    override fun A2uiComponentScope.Content(properties: A2uiComponentProperties, modifier: Modifier) {
        val children = properties.bindChildReferences(A2uiBasicCatalogV1.Row.ChildrenProperty).orEmpty()
        val justify = properties[A2uiBasicCatalogV1.Row.JustifyProperty] ?: A2uiBasicCatalogV1.Row.Justify.Default
        val align = properties[A2uiBasicCatalogV1.Row.AlignProperty] ?: A2uiBasicCatalogV1.Row.Align.Default
        RowContent(children, justify, align, properties.bind(A2uiBasicCatalogV1.Row.AccessibilityProperty), modifier)
    }

    @Composable
    override fun A2uiComponentScope.TypedContent(
        children: List<A2uiComponentReference>,
        justify: A2uiBasicCatalogV1.Row.Justify,
        align: A2uiBasicCatalogV1.Row.Align,
        accessibility: AccessibilityAttributes?,
        modifier: Modifier,
    ) = RowContent(children, justify, align, accessibility, modifier)

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun A2uiComponentScope.RowContent(
        references: List<A2uiComponentReference>,
        justify: A2uiBasicCatalogV1.Row.Justify,
        align: A2uiBasicCatalogV1.Row.Align,
        accessibility: AccessibilityAttributes?,
        modifier: Modifier,
    ) {
        val extras = extras()
        val gap = extras?.gap(2.0) ?: 8.dp
        val children = resolve(references)
        val m = modifier.a2uiAccessibility(accessibility)
        val vertical = when (align) {
            A2uiBasicCatalogV1.Row.Align.Center -> Alignment.CenterVertically
            A2uiBasicCatalogV1.Row.Align.End -> Alignment.Bottom
            else -> Alignment.Top
        }
        when {
            children.size > 1 && children.all { it.type == "Button" } -> ButtonBar(references, m)
            extras?.bool("wrap") == true -> FlowRow(
                m.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalArrangement = Arrangement.spacedBy(gap),
                itemVerticalAlignment = vertical,
            ) { children.forEach { it.Draw() } }
            children.any { it.weight != null } -> Row(
                m.fillMaxWidth(),
                horizontalArrangement = rowArrangement(justify, gap),
                verticalAlignment = vertical,
            ) {
                for (child in children) {
                    val weight = child.weight
                    child.Draw(if (weight != null && weight > 0f) Modifier.weight(weight) else Modifier)
                }
            }
            else -> FitsOrStacks(gap, justify, align, m) { children.forEach { it.Draw() } }
        }
    }
}

private fun rowArrangement(justify: A2uiBasicCatalogV1.Row.Justify, gap: Dp): Arrangement.Horizontal = when (justify) {
    A2uiBasicCatalogV1.Row.Justify.Center -> Arrangement.spacedBy(gap, Alignment.CenterHorizontally)
    A2uiBasicCatalogV1.Row.Justify.End -> Arrangement.spacedBy(gap, Alignment.End)
    A2uiBasicCatalogV1.Row.Justify.SpaceBetween -> Arrangement.SpaceBetween
    A2uiBasicCatalogV1.Row.Justify.SpaceAround -> Arrangement.SpaceAround
    A2uiBasicCatalogV1.Row.Justify.SpaceEvenly -> Arrangement.SpaceEvenly
    else -> Arrangement.spacedBy(gap)
}

/**
 * The children side by side (placed by [justify], aligned by [align]) when their widths fit the row, else stacked
 * full width, at least 8dp apart (the iOS renderer's `ViewThatFits`).
 */
@Composable
private fun FitsOrStacks(
    gap: Dp,
    justify: A2uiBasicCatalogV1.Row.Justify,
    align: A2uiBasicCatalogV1.Row.Align,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        val spacing = gap.roundToPx()
        val n = placeables.size
        val total = placeables.sumOf { it.width } + spacing * (n - 1).coerceAtLeast(0)
        if (!constraints.hasBoundedWidth || total <= constraints.maxWidth) {
            val width = if (constraints.hasBoundedWidth && justify != A2uiBasicCatalogV1.Row.Justify.Start &&
                justify != A2uiBasicCatalogV1.Row.Justify.Stretch
            ) constraints.maxWidth else total.coerceAtLeast(constraints.minWidth)
            val height = (placeables.maxOfOrNull { it.height } ?: 0).coerceAtLeast(constraints.minHeight)
            val free = (width - total).coerceAtLeast(0)
            val (start, between) = when (justify) {
                A2uiBasicCatalogV1.Row.Justify.Center -> free / 2 to spacing
                A2uiBasicCatalogV1.Row.Justify.End -> free to spacing
                A2uiBasicCatalogV1.Row.Justify.SpaceBetween ->
                    0 to if (n > 1) spacing + free / (n - 1) else spacing
                A2uiBasicCatalogV1.Row.Justify.SpaceAround -> (free / n / 2) to spacing + free / n
                A2uiBasicCatalogV1.Row.Justify.SpaceEvenly -> (free / (n + 1)) to spacing + free / (n + 1)
                else -> 0 to spacing
            }
            layout(width, height) {
                var x = start
                for (p in placeables) {
                    val y = when (align) {
                        A2uiBasicCatalogV1.Row.Align.Center -> (height - p.height) / 2
                        A2uiBasicCatalogV1.Row.Align.End -> height - p.height
                        else -> 0
                    }
                    p.place(x, y)
                    x += p.width + between
                }
            }
        } else {
            val stackGap = maxOf(spacing, 8.dp.roundToPx())
            val width = constraints.maxWidth
            val height = placeables.sumOf { it.height } + stackGap * (n - 1).coerceAtLeast(0)
            layout(width, height) {
                var y = 0
                for (p in placeables) {
                    p.place(0, y)
                    y += p.height + stackGap
                }
            }
        }
    }
}

/** `Column`: the children top to bottom on the gap scale (default 2), stretched full width unless aligned. */
internal object MobileColumn : A2uiBasicCatalogV1.Column {
    @Composable
    override fun A2uiComponentScope.Content(properties: A2uiComponentProperties, modifier: Modifier) {
        val children = properties.bindChildReferences(A2uiBasicCatalogV1.Column.ChildrenProperty).orEmpty()
        val justify = properties[A2uiBasicCatalogV1.Column.JustifyProperty]
            ?: A2uiBasicCatalogV1.Column.Justify.Default
        // A2UI lays a column's children out stretched unless `align` says otherwise.
        val align = if (A2uiBasicCatalogV1.Column.AlignProperty in properties) {
            properties[A2uiBasicCatalogV1.Column.AlignProperty]
        } else {
            null
        } ?: A2uiBasicCatalogV1.Column.Align.Stretch
        ColumnContent(children, justify, align, properties.bind(A2uiBasicCatalogV1.Column.AccessibilityProperty), modifier)
    }

    @Composable
    override fun A2uiComponentScope.TypedContent(
        children: List<A2uiComponentReference>,
        justify: A2uiBasicCatalogV1.Column.Justify,
        align: A2uiBasicCatalogV1.Column.Align,
        accessibility: AccessibilityAttributes?,
        modifier: Modifier,
    ) = ColumnContent(children, justify, align, accessibility, modifier)

    @Composable
    private fun A2uiComponentScope.ColumnContent(
        references: List<A2uiComponentReference>,
        justify: A2uiBasicCatalogV1.Column.Justify,
        align: A2uiBasicCatalogV1.Column.Align,
        accessibility: AccessibilityAttributes?,
        modifier: Modifier,
    ) {
        val gap = extras()?.gap(2.0) ?: 8.dp
        val arrangement = when (justify) {
            A2uiBasicCatalogV1.Column.Justify.Center -> Arrangement.spacedBy(gap, Alignment.CenterVertically)
            A2uiBasicCatalogV1.Column.Justify.End -> Arrangement.spacedBy(gap, Alignment.Bottom)
            A2uiBasicCatalogV1.Column.Justify.SpaceBetween -> Arrangement.SpaceBetween
            A2uiBasicCatalogV1.Column.Justify.SpaceAround -> Arrangement.SpaceAround
            A2uiBasicCatalogV1.Column.Justify.SpaceEvenly -> Arrangement.SpaceEvenly
            else -> Arrangement.spacedBy(gap)
        }
        StackColumn(references, arrangement, align.value, accessibility, modifier)
    }
}

@Composable
private fun A2uiComponentScope.StackColumn(
    references: List<A2uiComponentReference>,
    arrangement: Arrangement.Vertical,
    align: String,
    accessibility: AccessibilityAttributes?,
    modifier: Modifier,
) {
    val horizontal = when (align) {
        "center" -> Alignment.CenterHorizontally
        "end" -> Alignment.End
        else -> Alignment.Start
    }
    val children = resolve(references)
    Column(
        modifier.fillMaxWidth().a2uiAccessibility(accessibility),
        verticalArrangement = arrangement,
        horizontalAlignment = horizontal,
    ) {
        for (child in children) child.Draw(if (align == "stretch") Modifier.fillMaxWidth() else Modifier)
    }
}

/** `List`: the children 8dp apart, top to bottom, or side by side scrolling horizontally. */
internal object MobileList : A2uiBasicCatalogV1.List {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        children: List<A2uiComponentReference>,
        direction: A2uiBasicCatalogV1.List.Direction,
        align: A2uiBasicCatalogV1.List.Align,
        accessibility: AccessibilityAttributes?,
        modifier: Modifier,
    ) {
        if (direction == A2uiBasicCatalogV1.List.Direction.Vertical) {
            StackColumn(children, Arrangement.spacedBy(HzTokens.Space.sm), align.value, accessibility, modifier)
            return
        }
        val resolved = resolve(children)
        Row(
            modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).a2uiAccessibility(accessibility),
            horizontalArrangement = Arrangement.spacedBy(HzTokens.Space.sm),
            verticalAlignment = when (align) {
                A2uiBasicCatalogV1.List.Align.Center -> Alignment.CenterVertically
                A2uiBasicCatalogV1.List.Align.End -> Alignment.Bottom
                else -> Alignment.Top
            },
        ) { resolved.forEach { it.Draw() } }
    }
}

private val OptionalChild = A2uiProperty.componentId("child")

/**
 * `Card`: a flat `HzCard` with the HorizonUI header (title, description, trailing actions), the child and a footer.
 * Interactive cards press like rows. Inside another card it draws no second card, only its content.
 */
internal object MobileCard : A2uiBasicCatalogV1.Card {
    @Composable
    override fun A2uiComponentScope.Content(properties: A2uiComponentProperties, modifier: Modifier) {
        CardContent(properties[OptionalChild], properties.bind(A2uiBasicCatalogV1.Card.AccessibilityProperty), modifier)
    }

    @Composable
    override fun A2uiComponentScope.TypedContent(
        childId: String,
        accessibility: AccessibilityAttributes?,
        modifier: Modifier,
    ) = CardContent(childId, accessibility, modifier)

    @Composable
    private fun A2uiComponentScope.CardContent(childId: String?, accessibility: AccessibilityAttributes?, modifier: Modifier) {
        val extras = extras()
        // Text stays at least 16 from the card edge, so `sm` pads like `md`.
        val padding = when (extras?.string("padding")) {
            "none" -> 0.dp
            "lg" -> HzTokens.Space.xl
            else -> HzTokens.Space.lg
        }
        val interactive = extras?.bool("interactive") == true && extras.action("onClick") != null
        val disabled = extras?.bool("disabled") == true
        val shape = RoundedCornerShape(HzTokens.Radius.card)
        val m = modifier
            .a2uiAccessibility(accessibility)
            .then(if (interactive) Modifier.hzClickable(shape, enabled = !disabled) { extras.perform("onClick") } else Modifier)
            .then(if (disabled) Modifier.alpha(0.5f) else Modifier)
        val body: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(HzTokens.Space.lg)) {
                CardHeader(extras)
                childId?.let { HzChild(it, Modifier.fillMaxWidth()) }
                extras?.child("footer")?.let { HzChild(it) }
            }
        }
        if (LocalCardInset.current != null) {
            Box(m) { body() }
        } else {
            HzCard(m.fillMaxWidth(), contentPadding = PaddingValues(padding)) {
                CompositionLocalProvider(LocalCardInset provides padding) { body() }
            }
        }
    }

    @Composable
    private fun A2uiComponentScope.CardHeader(extras: HzProps?) {
        val title = extras?.string("title")
        val description = extras?.string("description")
        val actions = extras?.child("actions")
        if (title == null && description == null && actions == null) return
        Row(horizontalArrangement = Arrangement.spacedBy(HzTokens.Space.md)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (title != null) {
                    HzText(title, Modifier.semantics { heading() }, style = HzType.navTitle, color = HzTheme.colors.fg)
                }
                if (description != null) Caption(description)
            }
            if (actions != null) HzChild(actions)
        }
    }
}

/** `Tabs`: `HzSegmented` (pill) or text tabs over a hairline with an ink underline (underline). */
internal object MobileTabs : A2uiBasicCatalogV1.Tabs {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        tabs: List<A2uiBasicCatalogV1.Tabs.Tab>,
        accessibility: AccessibilityAttributes?,
        modifier: Modifier,
    ) {
        val extras = extras()
        var selection by remember { mutableIntStateOf(0) }
        val style = if (extras?.string("size") == "sm") HzType.chip else HzType.subheadStrong
        Column(
            modifier.fillMaxWidth().a2uiAccessibility(accessibility),
            verticalArrangement = Arrangement.spacedBy(HzTokens.Space.lg),
        ) {
            if (extras?.string("variant") == "underline") {
                val hair = HzTheme.colors.hair
                Row(
                    Modifier.fillMaxWidth().drawBehind {
                        drawRect(hair, Offset(0f, size.height - 1.dp.toPx()), size.copy(height = 1.dp.toPx()))
                    },
                    horizontalArrangement = Arrangement.spacedBy(HzTokens.Space.xl),
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val on = index == selection
                        val ink = HzTheme.colors.fg
                        Box(
                            Modifier
                                .heightIn(min = HzTokens.Size.minTarget)
                                .semantics { role = Role.Tab; selected = on }
                                .hzClickable(null, role = Role.Tab) { selection = index }
                                .drawBehind {
                                    if (on) {
                                        val h = 2.dp.toPx()
                                        drawRoundRect(
                                            ink, Offset(0f, size.height - h), size.copy(height = h),
                                            androidx.compose.ui.geometry.CornerRadius(h / 2),
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            HzText(tab.title, style = style, color = if (on) HzTheme.colors.fg else HzTheme.colors.muted, maxLines = 1)
                        }
                    }
                }
            } else {
                HzSegmented(tabs.map { it.title }, selection, { selection = it }, textStyle = style)
            }
            tabs.getOrNull(selection)?.let { HzChild(it.childId, Modifier.fillMaxWidth()) }
        }
    }
}

/**
 * `Modal`: the trigger in place; an action from it (a Button in the trigger) also opens the content in a Horizon
 * bottom sheet.
 */
internal object MobileModal : A2uiBasicCatalogV1.Modal {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        triggerId: String,
        contentId: String,
        accessibility: AccessibilityAttributes?,
        modifier: Modifier,
    ) {
        var open by remember { mutableStateOf(false) }
        Box(modifier.a2uiAccessibility(accessibility)) {
            ProvideActionInterceptor(onIntercept = { open = true; false }) { HzChild(triggerId) }
        }
        MobileSheet(visible = open, onDismiss = { open = false }) {
            CompositionLocalProvider(LocalCardInset provides null, LocalFillButtons provides false) {
                HzChild(contentId, Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * `Divider`: the hairline (dashed when asked); a label turns it into the mono caps section label with the line
 * running on after it.
 */
internal object MobileDivider : A2uiBasicCatalogV1.Divider {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        axis: A2uiBasicCatalogV1.Divider.Axis,
        accessibility: AccessibilityAttributes?,
        modifier: Modifier,
    ) {
        val extras = extras()
        val hair = HzTheme.colors.hair
        val dashed = extras?.string("variant") == "dashed"
        val label = extras?.string("label")
        val m = modifier.a2uiAccessibility(accessibility)
        when {
            axis == A2uiBasicCatalogV1.Divider.Axis.Vertical ->
                Box(m.width(1.dp).fillMaxHeight().heightIn(min = 16.dp).background(hair))
            !label.isNullOrEmpty() -> Row(
                m.fillMaxWidth().padding(start = 4.dp, top = HzTokens.Space.sm),
                horizontalArrangement = Arrangement.spacedBy(HzTokens.Space.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HzText(
                    label.uppercase(),
                    Modifier.semantics { heading() },
                    style = HzType.sectionLabel,
                    color = HzTheme.colors.muted,
                    maxLines = 1,
                )
                Line(Modifier.weight(1f), dashed)
            }
            else -> Line(m.fillMaxWidth(), dashed)
        }
    }

    @Composable
    private fun Line(modifier: Modifier, dashed: Boolean) {
        val hair = HzTheme.colors.hair
        if (dashed) {
            Canvas(modifier.height(1.dp)) {
                val dash = 4.dp.toPx()
                drawLine(
                    hair, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)),
                )
            }
        } else {
            Box(modifier.height(1.dp).background(hair, CircleShape))
        }
    }
}
