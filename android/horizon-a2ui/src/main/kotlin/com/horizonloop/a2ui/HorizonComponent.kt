package com.horizonloop.a2ui

import androidx.a2ui.compose.runtime.A2uiComponentProperties
import androidx.a2ui.compose.runtime.A2uiComponentReference
import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.a2ui.compose.runtime.A2uiComponentState
import androidx.a2ui.compose.runtime.A2uiProperty
import androidx.a2ui.compose.runtime.ChildListA2uiProperty
import androidx.a2ui.compose.runtime.DynamicA2uiProperty
import androidx.a2ui.compose.runtime.StaticA2uiProperty
import androidx.a2ui.compose.runtime.observeA2uiComponentState
import androidx.a2ui.compose.ui.A2uiComponent
import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A HorizonUI catalog component: its props come from `catalog.json` ([HorizonCatalogDefinition]), its view is
 * [content], which reads them through [HzProps].
 */
internal class HorizonComponent(
    override val name: String,
    override val description: String,
    override val properties: List<A2uiProperty<*>>,
    private val content: @Composable A2uiComponentScope.(props: HzProps, modifier: Modifier) -> Unit,
) : A2uiComponent {
    private val byKey = properties.associateBy { it.key }

    @Composable
    override fun A2uiComponentScope.Content(properties: A2uiComponentProperties, modifier: Modifier) {
        content(HzProps(this, properties, byKey), modifier)
    }
}

/**
 * A Basic Catalog component with props its androidx contract lacks: the HorizonUI catalog's optional props on
 * Button, Card, Divider, Slider, Tabs and TextField, and the 1.0 basic props the v0.9 contract has no field for
 * (`TextField.placeholder`, `Slider.steps`, `Video.posterUrl`). The view reads them from [LocalHzExtras].
 *
 * An extra with the key of a base prop replaces it in the schema the agent sees and the renderer validates against
 * (the HorizonUI catalog widens some: `Button.child` and `Card.child` optional, more `Button.variant`s); the base
 * view still reads the payload through its own property.
 */
internal class WithExtras(
    private val base: A2uiComponent,
    extras: List<A2uiProperty<*>>,
    override val description: String = base.description,
) : A2uiComponent {
    override val name: String get() = base.name
    override val properties: List<A2uiProperty<*>> =
        base.properties.map { prop -> extras.firstOrNull { it.key == prop.key } ?: prop } +
            extras.filter { extra -> base.properties.none { it.key == extra.key } }
    private val byKey = properties.associateBy { it.key }

    @Composable
    override fun A2uiComponentScope.isReady(properties: A2uiComponentProperties): Boolean =
        with(base) { isReady(properties) }

    @Composable
    override fun A2uiComponentScope.Content(properties: A2uiComponentProperties, modifier: Modifier) {
        CompositionLocalProvider(LocalHzExtras provides HzProps(this, properties, byKey)) {
            with(base) { Content(properties, modifier) }
        }
    }
}

/** The extra props of the [WithExtras] component being drawn (null in a plain Basic Catalog component). */
internal val LocalHzExtras = staticCompositionLocalOf<HzProps?> { null }

/**
 * Typed access to a component's props by key: literals and data bindings alike (dynamic props are bound, so the
 * view recomposes when the data model changes).
 */
@Stable
public class HzProps internal constructor(
    public val scope: A2uiComponentScope,
    private val raw: A2uiComponentProperties,
    private val byKey: Map<String, A2uiProperty<*>>,
) {
    /** Whether the payload sets [key]. */
    public operator fun contains(key: String): Boolean = byKey[key]?.let { it in raw } ?: false

    @Composable
    public fun value(key: String): Any? {
        val property = byKey[key] ?: return null
        if (property !in raw) return null
        return when (property) {
            is DynamicA2uiProperty<*> -> with(scope) { raw.bind(property as DynamicA2uiProperty<Any>) }
            is StaticA2uiProperty<*> -> raw[property]
            else -> null
        }
    }

    @Composable
    public fun string(key: String): String? = when (val value = value(key)) {
        null -> null
        is String -> value
        is Number -> if (value.toDouble() % 1.0 == 0.0) value.toLong().toString() else value.toString()
        else -> value.toString()
    }

    @Composable
    public fun number(key: String): Double? = when (val value = value(key)) {
        is Number -> value.toDouble()
        is String -> value.toDoubleOrNull()
        else -> null
    }

    @Composable
    public fun bool(key: String): Boolean? = when (val value = value(key)) {
        is Boolean -> value
        is String -> value.toBooleanStrictOrNull()
        else -> null
    }

    @Composable
    public fun stringList(key: String): List<String>? =
        (value(key) as? List<*>)?.mapNotNull { it?.toString() }

    /** A list prop (rows, items, files ...): its items as maps or scalars. */
    @Composable
    public fun list(key: String): List<Any?> = value(key) as? List<Any?> ?: emptyList()

    /** An object prop as a map. */
    @Composable
    @Suppress("UNCHECKED_CAST")
    public fun map(key: String): Map<String, Any?>? = value(key) as? Map<String, Any?>

    /** Writes a new value to the data model path [key] is bound to (null when [key] is a literal). */
    @Composable
    @Suppress("UNCHECKED_CAST")
    public fun writer(key: String): ((Any?) -> Unit)? {
        val property = byKey[key] as? DynamicA2uiProperty<Any> ?: return null
        if (property !in raw) return null
        return with(scope) { raw.bindUpdater(property) }
    }

    /** A component id prop (a slot such as `child`, `actions`, `footer`). */
    public fun child(key: String): String? =
        (byKey[key] as? StaticA2uiProperty<*>)?.takeIf { it in raw }?.let { raw[it] as? String }

    /** A ChildList prop: static ids or a data template. */
    @Composable
    public fun children(key: String = "children"): List<A2uiComponentReference> {
        val property = byKey[key] as? ChildListA2uiProperty ?: return emptyList()
        if (property !in raw) return emptyList()
        return with(scope) { raw.bindChildReferences(property) }.orEmpty()
    }

    /** The action payload of [key], or null when the payload sets none (hide the control that fires it). */
    @Suppress("UNCHECKED_CAST")
    public fun action(key: String): Map<String, Any?>? =
        (byKey[key] as? StaticA2uiProperty<*>)?.takeIf { it in raw }?.let { raw[it] as? Map<String, Any?> }

    /**
     * Fires the action [key]. [item] is the data the HorizonUI catalog sends in `metadata.extensions.horizonui`
     * (`nodeId`, `rowId`, ...); see [A2uiV10.withItemData].
     */
    public fun perform(key: String, item: Map<String, Any?> = emptyMap()) {
        val action = action(key) ?: return
        scope.dispatchAction(if (item.isEmpty()) action else A2uiV10.withItemData(action, item))
    }

    /** The first failing `@checks` rule's message. */
    @Composable
    public fun error(): String? {
        val property = byKey[A2uiBasicCatalogV1.TextField.ChecksProperty.key] ?: return null
        if (property !in raw) return null
        @Suppress("UNCHECKED_CAST")
        val checks = with(scope) { raw.bind(property as DynamicA2uiProperty<List<A2uiBasicCatalogV1.CheckRule>>) }
        return checks?.firstOrNull { !it.condition }?.message
    }

    /** The `gap` step (0 1 2 3 4 6 8, 4dp each) on the phone's spacing scale; [defaultStep] when unset. */
    @Composable
    internal fun gap(defaultStep: Double): Dp = ((number("gap") ?: defaultStep).coerceIn(0.0, 8.0) * 4).dp
}

/** Draws the component with [id] (a slot prop) in this component's data context. */
@Composable
public fun A2uiComponentScope.HzChild(id: String, modifier: Modifier = Modifier) {
    ChildState(observeA2uiComponentState(id), modifier)
}

/** Draws a ChildList entry. */
@Composable
public fun A2uiComponentScope.HzChild(reference: A2uiComponentReference, modifier: Modifier = Modifier) {
    ChildState(observeA2uiComponentState(reference), modifier)
}

@Composable
private fun ChildState(state: A2uiComponentState, modifier: Modifier) {
    if (state is A2uiComponentState.Success) A2uiComponent(state.component, modifier)
}
