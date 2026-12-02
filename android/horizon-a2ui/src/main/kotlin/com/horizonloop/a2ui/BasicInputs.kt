package com.horizonloop.a2ui

import android.widget.DatePicker
import android.widget.TimePicker
import androidx.a2ui.compose.runtime.A2uiComponentProperties
import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.a2ui.compose.runtime.A2uiComponentState
import androidx.a2ui.compose.runtime.A2uiProperty
import androidx.a2ui.compose.runtime.observeA2uiComponentState
import androidx.a2ui.compose.ui.A2uiComponent
import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1
import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1.AccessibilityAttributes
import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1.CheckRule
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.horizonloop.a2ui.horizon.MobileSheet
import com.horizonloop.a2ui.horizon.mobileFieldWell
import com.horizonloop.mobile.HzButton
import com.horizonloop.mobile.HzButtonSize
import com.horizonloop.mobile.HzButtonVariant
import com.horizonloop.mobile.HzChip
import com.horizonloop.mobile.HzField
import com.horizonloop.mobile.HzIcon
import com.horizonloop.mobile.HzIcons
import com.horizonloop.mobile.HzListGroup
import com.horizonloop.mobile.HzRow
import com.horizonloop.mobile.HzText
import com.horizonloop.mobile.HzTheme
import com.horizonloop.mobile.HzType
import com.horizonloop.mobile.LocalHzContentColor
import com.horizonloop.mobile.hzClickable
import com.horizonloop.mobile.hzDepth
import com.horizonloop.mobile.hzToggleable
import com.horizonloop.mobile.tokens.HzDepth
import com.horizonloop.mobile.tokens.HzTokens
import androidx.compose.runtime.CompositionLocalProvider
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

// Basic Catalog input views: Button, TextField, CheckBox, ChoicePicker, Slider, DateTimeInput.

private fun List<CheckRule>.firstError(): String? = firstOrNull { !it.condition }?.message

/** The `checks` of a component, empty when it sets none, null while they resolve. */
@Composable
private fun A2uiComponentScope.checks(
    properties: A2uiComponentProperties,
    property: androidx.a2ui.compose.runtime.DynamicA2uiProperty<List<CheckRule>>,
): List<CheckRule>? = if (property in properties) properties.bind(property) else emptyList()

private val OptionalButtonChild = A2uiProperty.componentId("child")

/**
 * `Button`: the kit's pill (52, or 36 for `sm`) in the variant's depth. `label` (or a Text child) with an optional
 * leading HorizonUI icon; any other child sits in the same pill. Loading shows the spinner and ignores taps; failing
 * checks disable it.
 */
internal object MobileButton : A2uiBasicCatalogV1.Button {
    @Composable
    override fun A2uiComponentScope.Content(properties: A2uiComponentProperties, modifier: Modifier) {
        val action = properties[A2uiBasicCatalogV1.Button.ActionProperty] ?: return
        ButtonContent(
            childId = properties[OptionalButtonChild],
            variant = properties[A2uiBasicCatalogV1.Button.VariantProperty]?.value ?: "default",
            action = action,
            accessibility = properties.bind(A2uiBasicCatalogV1.Button.AccessibilityProperty),
            checks = checks(properties, A2uiBasicCatalogV1.Button.ChecksProperty).orEmpty(),
            modifier = modifier,
        )
    }

    @Composable
    override fun A2uiComponentScope.TypedContent(
        childId: String,
        variant: A2uiBasicCatalogV1.Button.Variant,
        action: Map<String, Any?>,
        accessibility: AccessibilityAttributes?,
        checks: List<CheckRule>,
        modifier: Modifier,
    ) = ButtonContent(childId, variant.value, action, accessibility, checks, modifier)

    @Composable
    private fun A2uiComponentScope.ButtonContent(
        childId: String?,
        variant: String,
        action: Map<String, Any?>,
        accessibility: AccessibilityAttributes?,
        checks: List<CheckRule>,
        modifier: Modifier,
    ) {
        val extras = extras()
        val kind = when (extras?.string("variant") ?: variant) {
            "primary" -> HzButtonVariant.Primary
            "borderless", "ghost" -> HzButtonVariant.Ghost
            "accent" -> HzButtonVariant.Accent
            "danger" -> HzButtonVariant.Danger
            "ai" -> HzButtonVariant.Ai
            else -> HzButtonVariant.Secondary
        }
        val small = extras?.string("size") == "sm"
        val size = if (small) HzButtonSize.Small else HzButtonSize.Regular
        val child = childId?.let { observeA2uiComponentState(it) as? A2uiComponentState.Success }?.component
        val childText = if (child?.type == "Text") {
            with(child.scope) { child.properties.bind(A2uiBasicCatalogV1.Text.TextProperty) }
        } else {
            null
        }
        val title = extras?.string("label") ?: childText
        val leading = extras?.string("leading")
        val loading = extras?.bool("loading") == true
        val fullWidth = LocalFillButtons.current || extras?.bool("fullWidth") == true
        val enabled = checks.all { it.condition } && extras?.bool("disabled") != true && !loading
        val press = { dispatchAction(action) }
        val m = modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .then(if (enabled || loading) Modifier else Modifier.alpha(0.5f))
            .a2uiAccessibility(accessibility)
        if (title != null && !loading) {
            HzButton(
                title, press, m, variant = kind, size = size,
                leadingIcon = leading?.let(::namedVector), enabled = enabled,
                contentPadding = if (fullWidth) 12.dp else size.padding,
            )
            return
        }
        // The spinner or a non-text child: the same pill drawn here.
        val depth = kind.depth()
        val iconOnly = child?.type == "Icon" && title == null
        val iconSize = if (small) HzTokens.Size.iconXSmall else HzTokens.Size.iconSmall
        Row(
            m.heightIn(min = size.height)
                .widthIn(min = size.height)
                .hzClickable(CircleShape, enabled = enabled, onClick = press)
                .then(if (depth != null) Modifier.hzDepth(depth, CircleShape) else Modifier)
                .padding(horizontal = if (iconOnly) 0.dp else if (fullWidth) 12.dp else size.padding),
            horizontalArrangement = Arrangement.spacedBy(size.gap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalHzContentColor provides kind.content()) {
                if (loading) Spinner(iconSize) else if (leading != null) NamedIcon(leading, size = iconSize)
                if (title != null) {
                    HzText(title, style = if (small) HzType.buttonSmall else HzType.headline, maxLines = 1)
                } else if (child != null) {
                    A2uiComponent(child)
                }
            }
        }
    }
}

@Composable
private fun HzButtonVariant.depth(): HzDepth? = with(HzTheme.depths) {
    when (this@depth) {
        HzButtonVariant.Primary -> ink
        HzButtonVariant.Secondary -> raised
        HzButtonVariant.Ghost -> null
        HzButtonVariant.Danger -> danger
        HzButtonVariant.Accent -> accent
        HzButtonVariant.Ai -> ai
    }
}

@Composable
private fun HzButtonVariant.content() = with(HzTheme.colors) {
    when (this@content) {
        HzButtonVariant.Primary -> onInk
        HzButtonVariant.Secondary, HzButtonVariant.Ghost -> fg
        else -> accentFg
    }
}

/**
 * `TextField`: the HzField well (sunken r14 52, or the 44 pill for `sm`) with a multi-line (`longText`), secure
 * (`obscured`) or number field, the 1.0 `placeholder`, and the HorizonUI extras: a leading icon, mono text, a clear
 * key while it has a value, disabled. The label is optional (1.0).
 */
internal object MobileTextField : A2uiBasicCatalogV1.TextField {
    @Composable
    override fun A2uiComponentScope.isReady(properties: A2uiComponentProperties): Boolean =
        checks(properties, A2uiBasicCatalogV1.TextField.ChecksProperty) != null

    @Composable
    override fun A2uiComponentScope.Content(properties: A2uiComponentProperties, modifier: Modifier) {
        val onValueChange = properties.bindUpdater(A2uiBasicCatalogV1.TextField.ValueProperty)
        TextFieldContent(
            label = properties.bind(A2uiBasicCatalogV1.TextField.LabelProperty),
            value = properties.bind(A2uiBasicCatalogV1.TextField.ValueProperty),
            variant = properties[A2uiBasicCatalogV1.TextField.VariantProperty]
                ?: A2uiBasicCatalogV1.TextField.Variant.Default,
            onValueChange = onValueChange ?: {},
            enabled = onValueChange != null,
            accessibility = properties.bind(A2uiBasicCatalogV1.TextField.AccessibilityProperty),
            checks = checks(properties, A2uiBasicCatalogV1.TextField.ChecksProperty).orEmpty(),
            modifier = modifier,
        )
    }

    @Composable
    override fun A2uiComponentScope.TypedContent(
        label: String,
        value: String?,
        variant: A2uiBasicCatalogV1.TextField.Variant,
        validationRegexp: String?,
        onValueChange: (String) -> Unit,
        enabled: Boolean,
        accessibility: AccessibilityAttributes?,
        checks: List<CheckRule>,
        modifier: Modifier,
    ) = TextFieldContent(label, value, variant, onValueChange, enabled, accessibility, checks, modifier)

    @Composable
    private fun A2uiComponentScope.TextFieldContent(
        label: String?,
        value: String?,
        variant: A2uiBasicCatalogV1.TextField.Variant,
        onValueChange: (String) -> Unit,
        enabled: Boolean,
        accessibility: AccessibilityAttributes?,
        checks: List<CheckRule>,
        modifier: Modifier,
    ) {
        val extras = extras()
        val state = rememberTextFieldState(value.orEmpty())
        val latest by rememberUpdatedState(value.orEmpty())
        val write by rememberUpdatedState(onValueChange)
        LaunchedEffect(value) {
            if (value != null && state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
        }
        LaunchedEffect(state) {
            snapshotFlow { state.text.toString() }.collect { if (it != latest) write(it) }
        }
        val disabled = extras?.bool("disabled") == true
        val long = variant == A2uiBasicCatalogV1.TextField.Variant.LongText
        val pill = extras?.string("size") == "sm" && !long
        val style = if (extras?.bool("mono") == true) HzType.codeLarge else HzType.body
        val placeholder = extras?.string("placeholder").orEmpty()
        val leading = extras?.string("leading")
        val clearable = extras?.bool("clearable") == true && !disabled
        FieldFrame(label, checks.firstError(), modifier.a2uiAccessibility(accessibility)) {
            if (leading == null && !clearable && variant == A2uiBasicCatalogV1.TextField.Variant.ShortText) {
                // The plain field is the kit's own.
                HzField(
                    state, placeholder,
                    Modifier.fillMaxWidth().semantics { contentDescription = label ?: placeholder }
                        .then(if (disabled) Modifier.alpha(0.5f) else Modifier),
                    pill = pill, textStyle = style,
                )
                return@FieldFrame
            }
            WellField(state, variant, placeholder, style, leading, clearable, pill, enabled && !disabled, label)
        }
    }

    @Composable
    private fun WellField(
        state: TextFieldState,
        variant: A2uiBasicCatalogV1.TextField.Variant,
        placeholder: String,
        style: androidx.compose.ui.text.TextStyle,
        leading: String?,
        clearable: Boolean,
        pill: Boolean,
        enabled: Boolean,
        label: String?,
    ) {
        val colors = HzTheme.colors
        val long = variant == A2uiBasicCatalogV1.TextField.Variant.LongText
        val modifier = Modifier
            .fillMaxWidth()
            .mobileFieldWell(pill)
            .then(if (long) Modifier.heightIn(min = 22.dp * 3 + 30.dp) else Modifier)
            .then(if (enabled) Modifier else Modifier.alpha(0.5f))
            .semantics { contentDescription = label ?: placeholder }
        val decorator: @Composable (@Composable () -> Unit) -> Unit = { inner ->
            Row(
                Modifier.padding(vertical = if (long) 15.dp else 0.dp)
                    .heightIn(min = if (pill) HzTokens.Size.fieldPill else HzTokens.Size.field - if (long) 30.dp else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = if (long) Alignment.Top else Alignment.CenterVertically,
            ) {
                if (leading != null) NamedIcon(leading, size = HzTokens.Size.iconSmall, tint = colors.muted)
                Box(Modifier.weight(1f), contentAlignment = if (long) Alignment.TopStart else Alignment.CenterStart) {
                    if (state.text.isEmpty()) HzText(placeholder, style = style, color = colors.muted, maxLines = 1)
                    inner()
                }
                if (clearable && state.text.isNotEmpty()) {
                    Box(
                        Modifier.size(HzTokens.Size.minTarget).offset(x = 12.dp)
                            .hzClickable(null, onClickLabel = "Clear") { state.setTextAndPlaceCursorAtEnd("") },
                        contentAlignment = Alignment.Center,
                    ) { HzIcon(HzIcons.CircleX, size = HzTokens.Size.iconSmall, tint = colors.muted) }
                }
            }
        }
        val textStyle = style.merge(color = colors.fg)
        val cursor = SolidColor(colors.accent)
        if (variant == A2uiBasicCatalogV1.TextField.Variant.Obscured) {
            BasicSecureTextField(
                state, modifier, enabled = enabled, textStyle = textStyle, cursorBrush = cursor,
                decorator = { decorator(it) },
            )
        } else {
            BasicTextField(
                state, modifier, enabled = enabled, textStyle = textStyle, cursorBrush = cursor,
                lineLimits = if (long) TextFieldLineLimits.MultiLine(3, 8) else TextFieldLineLimits.SingleLine,
                keyboardOptions = if (variant == A2uiBasicCatalogV1.TextField.Variant.Number) {
                    KeyboardOptions(keyboardType = KeyboardType.Decimal)
                } else {
                    KeyboardOptions.Default
                },
                decorator = { decorator(it) },
            )
        }
    }
}

/**
 * `CheckBox`: a 56dp row (the whole row toggles) with a 22dp box (sunken, ink with a check when on), the label, the
 * HorizonUI `description` and `disabled`, and the first failing check.
 */
internal object MobileCheckBox : A2uiBasicCatalogV1.CheckBox {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        label: String,
        value: Boolean,
        onValueChange: (Boolean) -> Unit,
        enabled: Boolean,
        accessibility: AccessibilityAttributes?,
        checks: List<CheckRule>,
        modifier: Modifier,
    ) {
        val extras = extras()
        var local by remember { mutableStateOf<Boolean?>(null) }
        val on = if (enabled) value else local ?: value
        val disabled = extras?.bool("disabled") == true
        Column(modifier.fillMaxWidth().a2uiAccessibility(accessibility), verticalArrangement = Arrangement.spacedBy(HzTokens.Space.xs)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = HzTokens.Size.row)
                    .hzToggleable(on, null, enabled = !disabled, role = Role.Checkbox) {
                        if (enabled) onValueChange(it) else local = it
                    }
                    .padding(vertical = HzTokens.Space.sm)
                    .then(if (disabled) Modifier.alpha(0.5f) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(HzTokens.Space.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CheckMark(on)
                Column(Modifier.weight(1f)) {
                    HzText(label, style = HzType.bodyStrong, color = HzTheme.colors.fg)
                    extras?.string("description")?.let { Caption(it) }
                }
            }
            checks.firstError()?.let { HzText(it, style = HzType.caption, color = HzTheme.colors.risk) }
        }
    }
}

/** `ChoicePicker`: `HzChip`s (chips), else an `HzListGroup` of rows with a check on the chosen ones; a filter field. */
internal object MobileChoicePicker : A2uiBasicCatalogV1.ChoicePicker {
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun A2uiComponentScope.TypedContent(
        label: String?,
        options: List<A2uiBasicCatalogV1.ChoicePicker.Option>,
        value: List<String>,
        variant: A2uiBasicCatalogV1.ChoicePicker.Variant,
        displayStyle: A2uiBasicCatalogV1.ChoicePicker.DisplayStyle,
        filterable: Boolean,
        onValueChange: (List<String>) -> Unit,
        enabled: Boolean,
        accessibility: AccessibilityAttributes?,
        checks: List<CheckRule>,
        modifier: Modifier,
    ) {
        var local by remember { mutableStateOf<List<String>?>(null) }
        val selection = if (enabled) value else local ?: value
        val single = variant == A2uiBasicCatalogV1.ChoicePicker.Variant.MutuallyExclusive
        fun toggle(option: String) {
            val next = when {
                single -> listOf(option)
                option in selection -> selection - option
                else -> selection + option
            }
            if (enabled) onValueChange(next) else local = next
        }
        val filter = rememberTextFieldState()
        val query = filter.text.toString()
        val shown = options.filter { query.isEmpty() || it.label.contains(query, ignoreCase = true) }
        FieldFrame(label, checks.firstError(), modifier.a2uiAccessibility(accessibility)) {
            if (filterable) HzField(filter, "Filter", Modifier.fillMaxWidth(), leadingIcon = HzIcons.Search, pill = true)
            if (displayStyle == A2uiBasicCatalogV1.ChoicePicker.DisplayStyle.Chips) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(HzTokens.Space.sm),
                    verticalArrangement = Arrangement.spacedBy(HzTokens.Space.sm),
                ) {
                    for (option in shown) HzChip(option.label, option.value in selection, { toggle(option.value) })
                }
            } else {
                HzListGroup(Modifier.fillMaxWidth()) {
                    for (option in shown) {
                        val on = option.value in selection
                        HzRow(
                            option.label,
                            Modifier.semantics { stateDescription = if (on) "Selected" else "Not selected" },
                            onClick = { toggle(option.value) },
                            trailing = if (on) {
                                { HzIcon(HzIcons.Check, size = HzTokens.Size.iconSmall, tint = HzTheme.colors.accent) }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * `Slider`: the phone slider row with the value readout (`showValue`), the 1.0 `steps`, tick marks under the track
 * (`marks`), the AI fill (`tone`), disabled.
 */
internal object MobileSlider : A2uiBasicCatalogV1.Slider {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        label: String?,
        min: Float,
        max: Float,
        value: Float,
        onValueChange: (Float) -> Unit,
        enabled: Boolean,
        accessibility: AccessibilityAttributes?,
        checks: List<CheckRule>,
        modifier: Modifier,
    ) {
        val extras = extras()
        val steps = extras?.number("steps")?.takeIf { it > 0 }
        val step = steps?.let { (max - min) / it.toFloat() }
        var local by remember { mutableStateOf<Float?>(null) }
        val current = if (enabled) value else local ?: value
        val disabled = extras?.bool("disabled") == true
        val marks = extras?.list("marks").orEmpty().mapNotNull { (it as? Number)?.toFloat() }
        val fill = if (extras?.string("tone") == "ai") HzTheme.depths.ai else HzTheme.depths.accent
        FieldFrame(label, checks.firstError(), modifier.a2uiAccessibility(accessibility)) {
            Row(
                Modifier.fillMaxWidth().then(if (disabled) Modifier.alpha(0.5f) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(HzTokens.Space.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SliderTrack(current, min, max, step, marks, fill, !disabled, Modifier.weight(1f)) {
                    if (enabled) onValueChange(it) else local = it
                }
                if (extras?.bool("showValue") != false) {
                    HzText(
                        formatSliderValue(current, step),
                        Modifier.widthIn(min = 36.dp),
                        style = HzType.code,
                        color = HzTheme.colors.muted,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    )
                }
            }
        }
    }
}

private fun formatSliderValue(value: Float, step: Float?): String =
    if ((step == null || step % 1f == 0f) && value % 1f == 0f) value.roundToInt().toString()
    else String.format(Locale.US, "%.1f", value)

/**
 * The phone slider in the kit's language: a sunken 6dp track, the accent fill up to a raised 28dp knob, the whole
 * 44dp row draggable; values snap to [step]. [marks] draw as ticks under the track.
 */
@Composable
private fun SliderTrack(
    value: Float,
    min: Float,
    max: Float,
    step: Float?,
    marks: List<Float>,
    fill: HzDepth,
    enabled: Boolean,
    modifier: Modifier,
    onChange: (Float) -> Unit,
) {
    val knob = 28.dp
    var width by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val knobPx = with(density) { knob.toPx() }
    val usable = (width - knobPx).coerceAtLeast(1f)
    val span = max - min
    val fraction = if (span > 0) ((value - min) / span).coerceIn(0f, 1f) else 0f
    val x = usable * fraction
    val change by rememberUpdatedState(onChange)
    fun at(px: Float) {
        val position = ((px - knobPx / 2) / usable).coerceIn(0f, 1f)
        var next = min + position * span
        if (step != null && step > 0) next = min + ((next - min) / step).roundToInt() * step
        next = next.coerceIn(min, max)
        if (next != value) change(next)
    }
    val colors = HzTheme.colors
    val depths = HzTheme.depths
    Box(
        modifier
            .height(HzTokens.Size.minTarget)
            .onSizeChanged { width = it.width }
            .semantics { stateDescription = formatSliderValue(value, step) }
            .then(
                if (enabled) {
                    Modifier
                        .pointerInput(usable, span, step) { detectTapGestures { at(it.x) } }
                        .pointerInput(usable, span, step) { detectHorizontalDragGestures { change, _ -> at(change.position.x) } }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(6.dp).hzDepth(depths.sunken, CircleShape))
        if (span > 0) {
            for (mark in marks.filter { it in min..max }) {
                val mx = with(density) { (knobPx / 2 + usable * (mark - min) / span).toDp() }
                Box(Modifier.offset(x = mx - 0.75.dp, y = 10.dp).size(1.5.dp, 6.dp).background(colors.muted))
            }
        }
        Box(Modifier.size(with(density) { (x + knobPx / 2).toDp() }, 6.dp).hzDepth(fill, CircleShape))
        Box(
            Modifier
                .offset { IntOffset(x.roundToInt(), 0) }
                .size(knob)
                .hzDepth(depths.raised.copy(fill = listOf(colors.knob), stops = listOf(0f)), CircleShape),
        )
    }
}

/**
 * `DateTimeInput`: a row with the label and the value in a raised pill; tapping it opens a Horizon sheet with the
 * platform date and / or time picker and a Done key. Values are UTC, as the renderer parses and writes them.
 */
internal object MobileDateTimeInput : A2uiBasicCatalogV1.DateTimeInput {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        value: Long?,
        onValueChange: ((Long?) -> Unit)?,
        enableDate: Boolean,
        enableTime: Boolean,
        min: Long?,
        max: Long?,
        label: String?,
        accessibility: AccessibilityAttributes?,
        checks: List<CheckRule>,
        modifier: Modifier,
    ) {
        var open by remember { mutableStateOf(false) }
        var local by remember { mutableStateOf<Long?>(null) }
        val current = if (onValueChange != null) value else local ?: value
        val showDate = enableDate || !enableTime
        val display = current?.let { formatUtc(it, if (showDate && enableTime) "MMM d, yyyy HH:mm" else if (showDate) "MMM d, yyyy" else "HH:mm") }
        Column(modifier.fillMaxWidth().a2uiAccessibility(accessibility), verticalArrangement = Arrangement.spacedBy(HzTokens.Space.xs)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = HzTokens.Size.row),
                horizontalArrangement = Arrangement.spacedBy(HzTokens.Space.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HzText(label.orEmpty(), Modifier.weight(1f), style = HzType.bodyStrong, color = HzTheme.colors.fg)
                Box(
                    Modifier
                        .heightIn(min = HzTokens.Size.minTarget)
                        .hzClickable(CircleShape, onClickLabel = label) { open = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.height(HzTokens.Size.chip).hzDepth(HzTheme.depths.raised, CircleShape)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        HzText(
                            display ?: "Select",
                            style = HzType.chip,
                            color = if (display == null) HzTheme.colors.muted else HzTheme.colors.fg,
                            maxLines = 1,
                        )
                    }
                }
            }
            checks.firstError()?.let { HzText(it, style = HzType.caption, color = HzTheme.colors.risk) }
        }
        MobileSheet(visible = open, onDismiss = { open = false }) {
            val set: (Long) -> Unit = { if (onValueChange != null) onValueChange(it) else local = it }
            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = current ?: System.currentTimeMillis() }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(HzTokens.Space.lg), horizontalAlignment = Alignment.CenterHorizontally) {
                if (showDate) {
                    AndroidView(factory = { context ->
                        DatePicker(context).apply {
                            min?.let { minDate = it }
                            max?.let { maxDate = it }
                            init(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH)) { _, y, m, d ->
                                utc.set(y, m, d)
                                set(utc.timeInMillis)
                            }
                        }
                    })
                }
                if (enableTime) {
                    AndroidView(factory = { context ->
                        TimePicker(context).apply {
                            setIs24HourView(true)
                            hour = utc.get(Calendar.HOUR_OF_DAY)
                            minute = utc.get(Calendar.MINUTE)
                            setOnTimeChangedListener { _, h, m ->
                                utc.set(Calendar.HOUR_OF_DAY, h)
                                utc.set(Calendar.MINUTE, m)
                                set(utc.timeInMillis)
                            }
                        }
                    })
                }
                HzButton("Done", { open = false }, Modifier.fillMaxWidth())
            }
        }
    }

    private fun formatUtc(millis: Long, pattern: String): String =
        SimpleDateFormat(pattern, Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(millis)
}
