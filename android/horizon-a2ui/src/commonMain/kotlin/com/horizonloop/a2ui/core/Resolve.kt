package com.horizonloop.a2ui.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// Resolution of one component instance: its dynamic properties against the data model in its scope, its checks, its
// accessibility attributes, and the children its `ChildList`s expand to (templates repeat per list item).

/** Component keys that belong to the envelope, not to the component's own properties. */
public val ENVELOPE_KEYS: List<String> = listOf("id", "component", "@catalogId", "@accessibility", "@metadata", "@checks")

/** Resolved `@accessibility`, with defaults inferred from the component when not given. */
public data class Accessibility(
    val label: String? = null,
    val description: String? = null,
    /** `off`, `polite` or `assertive`. */
    val live: String? = null,
    val hidden: Boolean = false,
)

/** One resolved component instance. */
public data class Resolved(
    /** Properties with bindings and calls evaluated (actions and child references kept as written). */
    val props: JsonObject = JsonObject(emptyMap()),
    /** One `ValidationResult` per `@checks` rule, in order. */
    val checks: List<JsonElement> = emptyList(),
    val a11y: Accessibility = Accessibility(),
    /** Evaluation failures; the failing properties resolved to `null`. */
    val errors: List<A2uiError> = emptyList(),
) {
    /** No check failed with severity `error` (warnings and infos do not block). */
    public fun isValid(): Boolean = checks.all { check ->
        check.field("valid").asBoolean == true || check.field("severity").asString.let { it != null && it != "error" }
    }

    /** Messages of the failed checks with severity `error` (what blocks the component). */
    public fun messages(): List<String> = failed("error")

    /** Messages of failed checks with severity `warning` or `info`. */
    public fun notices(): List<String> = failed("warning") + failed("info")

    private fun failed(severity: String): List<String> = checks
        .filter { it.field("valid").asBoolean != true }
        .filter { (it.field("severity").asString ?: "error") == severity }
        .mapNotNull { it.field("message").asString }

    public fun str(key: String): String? = props[key].asString

    /** A property as display text (`""` when absent). */
    public fun text(key: String): String = props[key]?.let { toText(it) } ?: ""

    public fun number(key: String): Double? = props[key]?.let { toNumber(it) }

    public fun bool(key: String): Boolean? = props[key]?.takeIf { it !is JsonNull }?.let { toBool(it) }
}

/**
 * Resolves [component] (a component object) in [scope]. [def] drives coercion and tells actions and references
 * apart; without it every property is resolved as a `DynamicValue`.
 */
public fun resolveComponent(env: Env, def: ComponentDef?, component: JsonObject, scope: Scope): Resolved {
    val props = LinkedHashMap<String, JsonElement>()
    val errors = mutableListOf<A2uiError>()
    for ((key, value) in component) {
        if (key in ENVELOPE_KEYS) continue
        val kept = if (def != null) {
            key in def.actions || def.refs.any { path -> path.steps.size == 1 && path.steps[0] == RefStep.Key(key) }
        } else {
            isAction(value)
        }
        if (kept) {
            props[key] = value
            continue
        }
        props[key] = try {
            coerce(env.resolve(value, scope, Mode.Binding), def?.dynamic?.get(key))
        } catch (error: A2uiError) {
            errors.add(error)
            JsonNull
        }
    }
    val checks = component["@checks"]?.let { env.checks(it, scope) } ?: emptyList()
    val a11y = accessibility(env, component["@accessibility"], scope, errors)
    return Resolved(JsonObject(props), checks, a11y, errors)
}

/** `{"event": ..}` or `{"functionCall": ..}`. */
public fun isAction(value: JsonElement): Boolean {
    val obj = value as? JsonObject ?: return false
    return obj.size == 1 && (obj["event"] is JsonObject || obj["functionCall"] is JsonObject)
}

private fun coerce(value: JsonElement, kind: DynKind?): JsonElement = when {
    value is JsonNull -> JsonNull
    // Numbers become text; other values pass, as in the reference binders.
    kind == DynKind.String && value.isNumber -> JsonPrimitive(toText(value))
    kind == DynKind.Boolean -> JsonPrimitive(toBool(value))
    kind == DynKind.Number -> toNumber(value)?.let { number(it) } ?: JsonNull
    kind == DynKind.StringList && value is JsonArray -> JsonArray(value.map { JsonPrimitive(toText(it)) })
    else -> value
}

private fun accessibility(env: Env, attributes: JsonElement?, scope: Scope, errors: MutableList<A2uiError>): Accessibility {
    val obj = attributes as? JsonObject ?: return Accessibility()
    fun text(key: String): String? {
        val value = obj[key] ?: return null
        return try {
            val resolved = env.resolve(value, scope, Mode.Binding)
            if (resolved is JsonNull) null else toText(resolved)
        } catch (error: A2uiError) {
            errors.add(error)
            null
        }
    }
    val label = text("label")
    val description = text("description")
    val hidden = obj["hidden"]?.let { hidden ->
        try {
            toBool(env.resolve(hidden, scope, Mode.Binding))
        } catch (_: A2uiError) {
            false
        }
    } ?: false
    return Accessibility(label, description, obj["live"].asString, hidden)
}

/**
 * The instances a `ChildList` (or a single id) stands for: ids in the same scope, or the template once per item of
 * the bound list, each in the item's scope.
 */
public fun expandChildren(env: Env, list: JsonElement, scope: Scope): List<Pair<String, Scope>> = when (list) {
    is JsonArray -> list.mapNotNull { item -> item.asString?.let { it to scope } }
    is JsonObject -> {
        val id = list["componentId"].asString
        val path = list["path"].asString
        if (id == null || path == null) {
            emptyList()
        } else {
            val absolute = resolvePath(scope.path, path)
            val items = try {
                env.read(absolute, scope)
            } catch (_: A2uiError) {
                JsonNull
            }
            when (items) {
                is JsonArray -> items.indices.map { index -> id to scope.item(absolute, index) }
                is JsonObject -> items.keys.mapIndexed { index, key ->
                    val escaped = key.replace("~", "~0").replace("/", "~1")
                    id to scope.item(absolute, index).copy(path = "${absolute.trimEnd('/')}/$escaped")
                }
                else -> emptyList()
            }
        }
    }
    else -> list.asString?.let { listOf(it to scope) } ?: emptyList()
}

/** The id of an instance: the component id plus `_<index>` per enclosing template (`row_0`, `cell_2_1`). */
public fun instanceKey(id: String, scope: Scope): String = scope.indices.fold(id) { key, index -> "${key}_$index" }

/** Unescapes `@@key` → `@key` in plain objects (the stored form of literal `@` keys), leaving bindings and calls. */
public fun unescape(value: JsonElement): JsonElement = when (value) {
    is JsonObject -> JsonObject(LinkedHashMap<String, JsonElement>().also { out ->
        for ((key, item) in value) out[if (key.startsWith("@@")) key.substring(1) else key] = unescape(item)
    })
    is JsonArray -> JsonArray(value.map { unescape(it) })
    else -> value
}
