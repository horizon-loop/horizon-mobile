package com.horizonloop.a2ui.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

// Catalogs: the components and functions a surface may use, loaded from A2UI 1.0 `catalog.json` documents. The
// renderer reads what it needs for routing and validation: each component's properties, which of them reference
// other components (`ComponentId`, `Child`, `ChildList`), its composition constraints, and each function's callers,
// activation policy and return type.

public const val BASIC_CATALOG_ID: String = "https://a2ui.org/specification/v1_0/catalogs/basic/catalog.json"
public const val HORIZON_CATALOG_ID: String = "https://horizonui.dev/a2ui/v1/catalog.json"
public const val PROTOCOL_VERSION: String = "1.0"

/** Who may call a function. */
public enum class AllowedCallers {
    RendererOnly,
    AgentOnly,
    RendererOrAgent,
    ;

    public fun rendererMayCall(): Boolean = this != AgentOnly

    public fun agentMayCall(): Boolean = this != RendererOnly
}

public data class FunctionDef(
    val name: String,
    /** `string`, `number`, `boolean`, `array`, `object`, `validationResult`, `any` or `void`. */
    val returnType: String,
    val allowedCallers: AllowedCallers,
    val requiresUserActivation: Boolean,
    /** The JSON Schema of `args`, when declared. */
    val args: JsonElement?,
)

/** How a property references other components. */
public enum class RefKind {
    /** One component id (`ComponentId`, `Child`). */
    Single,

    /** A `ChildList`: an array of ids, or a template `{componentId, path}`. */
    List,
}

/** One step from a component object to a reference. */
public sealed class RefStep {
    public data class Key(val key: String) : RefStep()

    /** Every item of an array. */
    public data object Each : RefStep()
}

/** Where a component holds references: `children` (list), `child` (single), `tabs[*].child` (single). */
public data class RefPath(val steps: List<RefStep>, val kind: RefKind)

/** How a resolved dynamic property is coerced. */
public enum class DynKind { String, Number, Boolean, StringList }

public data class ComponentDef(
    val name: String,
    val description: String?,
    /** Properties, merged across `allOf` branches (in key order). */
    val properties: Map<String, JsonElement>,
    val required: List<String>,
    val refs: List<RefPath>,
    /** Properties typed `DynamicString`, `DynamicNumber`, ... : resolved values are coerced to that type. */
    val dynamic: Map<String, DynKind>,
    /** Properties typed `Action`: kept as written and run when the user triggers them. */
    val actions: List<String>,
    /** Whether the component takes `@checks` (it composes `Checkable`). */
    val checkable: Boolean,
    val allowedParents: List<String>?,
    val allowedChildren: List<String>?,
)

/** A loaded catalog; components and functions in key order. */
public data class Catalog(
    val id: String,
    val protocolVersion: String,
    val instructions: String?,
    val components: Map<String, ComponentDef>,
    val functions: Map<String, FunctionDef>,
    /** The catalog's `$defs` (leaf definitions such as `Weight`). */
    val defs: JsonElement,
    /** The document it was loaded from. */
    val document: JsonElement,
) {
    /** The same catalog under another id (fixtures that alias the basic catalog as `"basic"`). */
    public fun withId(id: String): Catalog = copy(id = id)

    public fun component(name: String): ComponentDef? = components[name]

    public fun function(name: String): FunctionDef? = functions[name]

    public companion object {
        private val BASIC: Catalog by lazy { fromJson(A2uiJson.parse(A2uiData.BASIC_CATALOG)) }
        private val HORIZON: Catalog by lazy { fromJson(A2uiJson.parse(A2uiData.HORIZON_CATALOG)) }

        /** The A2UI 1.0 Basic Catalog, vendored from the A2UI project (Apache-2.0), parsed once. */
        public fun basic(): Catalog = BASIC

        /**
         * The HorizonUI catalog (generated from the web components: the 18 basic components drawn with HorizonUI plus
         * the HorizonUI agent-facing components), parsed once.
         */
        public fun horizon(): Catalog = HORIZON

        /**
         * Loads an A2UI catalog document. `catalogId` (or `$id`) is required; `protocolVersion` defaults to `0.9` as
         * the specification says.
         */
        public fun fromJson(document: JsonElement): Catalog {
            val obj = document as? JsonObject ?: throw A2uiError.catalog("A catalog must be a JSON object")
            val id = (obj["catalogId"] ?: obj["\$id"]).asString
                ?: throw A2uiError.catalog("A catalog needs a string catalogId")
            val loader = Loader(obj["\$defs"] ?: JsonNull)
            val components = LinkedHashMap<String, ComponentDef>()
            (obj["components"] as? JsonObject)?.forEach { (name, schema) -> components[name] = loader.componentDef(name, schema) }
            val functions = LinkedHashMap<String, FunctionDef>()
            (obj["functions"] as? JsonObject)?.forEach { (name, schema) -> functions[name] = functionDef(name, schema) }
            return Catalog(
                id = id,
                protocolVersion = obj["protocolVersion"].asString ?: "0.9",
                instructions = obj["instructions"].asString,
                components = components.sortedByKey(),
                functions = functions.sortedByKey(),
                defs = loader.defs,
                document = document,
            )
        }

        /** A catalog with only an id and version (capability stubs, tests). */
        public fun stub(id: String, protocolVersion: String): Catalog =
            Catalog(id, protocolVersion, null, emptyMap(), emptyMap(), JsonNull, JsonNull)
    }
}

/** `value[key]` when [this] is an object. */
internal fun JsonElement?.field(key: String): JsonElement? = (this as? JsonObject)?.get(key)

private class Loader(val defs: JsonElement) {
    private class Draft {
        var properties = LinkedHashMap<String, JsonElement>()
        val required = mutableListOf<String>()
        var checkable = false
    }

    fun componentDef(name: String, schema: JsonElement): ComponentDef {
        val draft = Draft()
        mergeObject(schema, draft, 0)
        val properties = draft.properties.sortedByKey()
        val refs = mutableListOf<RefPath>()
        for ((key, property) in properties) collectRefs(property, listOf(RefStep.Key(key)), refs, 0)
        val dynamic = LinkedHashMap<String, DynKind>()
        val actions = mutableListOf<String>()
        for ((key, property) in properties) {
            when (commonType(property)) {
                "DynamicString" -> dynamic[key] = DynKind.String
                "DynamicNumber" -> dynamic[key] = DynKind.Number
                "DynamicBoolean" -> dynamic[key] = DynKind.Boolean
                "DynamicStringList" -> dynamic[key] = DynKind.StringList
                "Action" -> actions.add(key)
            }
        }
        return ComponentDef(
            name = name,
            description = schema.field("description").asString,
            properties = properties,
            required = draft.required,
            refs = refs,
            dynamic = dynamic,
            actions = actions,
            checkable = draft.checkable,
            allowedParents = stringList(schema.field("allowedParents")),
            allowedChildren = stringList(schema.field("allowedChildren")),
        )
    }

    /** Merges `properties` and `required` of an object schema and its `allOf` branches into [draft]. */
    private fun mergeObject(schema: JsonElement, draft: Draft, depth: Int) {
        if (depth > 8) return
        val reference = schema.field("\$ref").asString
        if (reference != null) {
            if (commonTypeName(reference) == "Checkable") draft.checkable = true
            resolveLocal(reference)?.let { mergeObject(it, draft, depth + 1) }
        }
        (schema.field("properties") as? JsonObject)?.forEach { (key, property) ->
            if (key == "@checks") draft.checkable = true
            draft.properties[key] = property
        }
        for (required in stringList(schema.field("required")).orEmpty()) {
            if (required !in draft.required) draft.required.add(required)
        }
        (schema.field("allOf") as? JsonArray)?.forEach { mergeObject(it, draft, depth + 1) }
    }

    private fun collectRefs(schema: JsonElement, steps: List<RefStep>, out: MutableList<RefPath>, depth: Int) {
        if (depth > 8) return
        val reference = schema.field("\$ref").asString
        if (reference != null) {
            when (commonTypeName(reference)) {
                "ComponentId", "Child" -> return run { out.add(RefPath(steps, RefKind.Single)) }
                "ChildList" -> return run { out.add(RefPath(steps, RefKind.List)) }
            }
            resolveLocal(reference)?.let { collectRefs(it, steps, out, depth + 1) }
        }
        schema.field("items")?.let { collectRefs(it, steps + RefStep.Each, out, depth + 1) }
        (schema.field("properties") as? JsonObject)?.forEach { (key, property) ->
            collectRefs(property, steps + RefStep.Key(key), out, depth + 1)
        }
        for (combiner in listOf("allOf", "anyOf", "oneOf")) {
            (schema.field(combiner) as? JsonArray)?.forEach { collectRefs(it, steps, out, depth + 1) }
        }
        // Rust's `Vec::dedup`: drop consecutive duplicates.
        var i = 1
        while (i < out.size) if (out[i] == out[i - 1]) out.removeAt(i) else i++
    }

    /** `#/$defs/Name` within this catalog. */
    private fun resolveLocal(reference: String): JsonElement? {
        if (!reference.startsWith("#/\$defs/")) return null
        return defs.field(reference.removePrefix("#/\$defs/"))
    }

    /** The `common_types.json` definition a property schema stands for, through local `$ref`s and `allOf`. */
    private fun commonType(schema: JsonElement): String? {
        val reference = schema.field("\$ref").asString
        if (reference != null) return commonTypeName(reference) ?: resolveLocal(reference)?.let { commonType(it) }
        val branches = schema.field("allOf") as? JsonArray ?: return null
        return branches.firstNotNullOfOrNull { commonType(it) }
    }
}

private val COMMON_TYPES = listOf(
    "ComponentId", "Child", "ChildList", "DynamicString", "DynamicNumber", "DynamicBoolean", "DynamicStringList",
    "DynamicValue", "AccessibilityAttributes", "CheckRule", "Checkable", "Action", "DataBinding", "FunctionCall",
)

/**
 * `common_types.json#/$defs/Child` → `Child`. A local `#/$defs/<Name>` with a common type's name counts too
 * (hand-written catalogs often reference `#/$defs/ChildList`).
 */
private fun commonTypeName(reference: String): String? {
    if (reference.startsWith("common_types.json#/\$defs/")) return reference.removePrefix("common_types.json#/\$defs/")
    if (reference.startsWith("#/\$defs/")) return reference.removePrefix("#/\$defs/").takeIf { it in COMMON_TYPES }
    return null
}

private fun stringList(value: JsonElement?): List<String>? = (value as? JsonArray)?.mapNotNull { it.asString }

private fun functionDef(name: String, schema: JsonElement): FunctionDef {
    val allowedCallers = when (val callers = schema.field("allowedCallers").asString) {
        null, "rendererOnly" -> AllowedCallers.RendererOnly
        "agentOnly" -> AllowedCallers.AgentOnly
        "rendererOrAgent" -> AllowedCallers.RendererOrAgent
        else -> throw A2uiError.catalog("Function '$name' has unknown allowedCallers '$callers'")
    }
    return FunctionDef(
        name = name,
        returnType = schema.field("returnType").asString ?: "any",
        allowedCallers = allowedCallers,
        requiresUserActivation = schema.field("requiresUserActivation").asBoolean ?: false,
        args = schema.field("properties").field("args"),
    )
}

/** UAX #31 identifier: `^[\p{XID_Start}_][\p{XID_Continue}]*$`. */
public fun isIdentifier(name: String): Boolean {
    val points = scalars(name)
    if (points.isEmpty()) return false
    val first = points[0]
    if (first != '_'.code && !isXidStart(first)) return false
    for (i in 1 until points.size) if (!isXidContinue(points[i])) return false
    return true
}

/** Every id [component] references. Template children report their `componentId`. */
public fun componentRefs(def: ComponentDef, component: JsonElement): List<String> {
    val ids = mutableListOf<String>()
    for (value in referenceValues(def, component)) {
        when (value) {
            is JsonArray -> value.forEach { item -> item.asString?.let(ids::add) }
            is JsonObject -> value["componentId"].asString?.let(ids::add)
            else -> value.asString?.let(ids::add)
        }
    }
    return ids
}

/** The reference values [component] holds, as written: ids, id arrays and template objects, in schema order. */
public fun referenceValues(def: ComponentDef, component: JsonElement): List<JsonElement> {
    val out = mutableListOf<JsonElement>()
    for (path in def.refs) collectRefValues(component, path.steps, 0, path.kind, out)
    return out
}

private fun collectRefValues(value: JsonElement, steps: List<RefStep>, index: Int, kind: RefKind, out: MutableList<JsonElement>) {
    if (index == steps.size) {
        val fits = when (kind) {
            RefKind.Single -> value.isString
            RefKind.List -> value is JsonArray || value is JsonObject
        }
        if (fits) out.add(value)
        return
    }
    when (val step = steps[index]) {
        is RefStep.Key -> value.field(step.key)?.let { collectRefValues(it, steps, index + 1, kind, out) }
        RefStep.Each -> (value as? JsonArray)?.forEach { collectRefValues(it, steps, index + 1, kind, out) }
    }
}
