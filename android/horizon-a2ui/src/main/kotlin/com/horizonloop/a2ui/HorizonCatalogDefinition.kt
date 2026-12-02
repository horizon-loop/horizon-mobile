package com.horizonloop.a2ui

import androidx.a2ui.compose.runtime.A2uiProperty
import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1
import androidx.a2ui.model.schema.A2uiAnySchema
import org.json.JSONArray
import org.json.JSONObject

/**
 * The HorizonUI catalog definition (`catalog.json`, A2UI 1.0, synced from the web library and packed in the jar)
 * as androidx.a2ui component properties. The props' schemas map onto the renderer's property kinds:
 * `DynamicString` / `DynamicNumber` / `DynamicBoolean` / `DynamicStringList` -> the dynamic kinds, `Action` ->
 * action, `ChildList` -> child list, `ComponentId` / `Child` -> component id, `Checkable` -> `checks`, string enums
 * -> string enum, literal-or-binding data (lists, objects) -> a dynamic value of any shape.
 */
internal class HorizonCatalogDefinition private constructor(json: String) {
    val id: String
    val instructions: String?
    val functionNames: Set<String>
    /** Component name -> description and properties, in catalog order. */
    val components: Map<String, Component>

    class Component(val description: String, val properties: List<A2uiProperty<*>>)

    init {
        val root = JSONObject(json)
        id = root.optString("catalogId").ifEmpty { HorizonA2ui.CatalogId }
        instructions = root.optString("instructions").ifEmpty { null }
        functionNames = root.optJSONObject("functions")?.keys()?.asSequence()?.toSet().orEmpty()
        val catalogComponents = root.getJSONObject("components")
        components = catalogComponents.keys().asSequence().associateWith { name ->
            val schema = catalogComponents.getJSONObject(name)
            val (props, required) = collect(schema)
            Component(
                description = schema.optString("description"),
                properties = props.mapNotNull { (key, propSchema) ->
                    property(key, propSchema, key in required)
                },
            )
        }
    }

    /** The props and required keys of a component schema, through `allOf` and `$ref`s to `Checkable`. */
    private fun collect(schema: JSONObject): Pair<List<Pair<String, JSONObject>>, Set<String>> {
        val props = mutableListOf<Pair<String, JSONObject>>()
        val required = mutableSetOf<String>()
        fun visit(node: JSONObject) {
            if (node.optString("\$ref").endsWith("/Checkable")) props += "@checks" to JSONObject()
            node.optJSONObject("properties")?.let { p -> p.keys().forEach { props += it to p.getJSONObject(it) } }
            node.optJSONArray("required")?.strings()?.let(required::addAll)
            node.optJSONArray("allOf")?.let { all -> for (i in 0 until all.length()) visit(all.getJSONObject(i)) }
        }
        visit(schema)
        return props.distinctBy { it.first } to required
    }

    private fun property(key: String, schema: JSONObject, required: Boolean): A2uiProperty<*>? {
        val description = schema.optString("description").ifEmpty { null }
        val ref = schema.optString("\$ref").substringAfterLast('/')
        return when {
            key == "component" -> null
            key == "@checks" || key == "checks" -> A2uiBasicCatalogV1.TextField.ChecksProperty
            ref == "DynamicString" -> A2uiProperty.dynamicString(key, required, description)
            ref == "DynamicNumber" -> A2uiProperty.dynamicNumber(key, required, description)
            ref == "DynamicBoolean" -> A2uiProperty.dynamicBoolean(key, required, description)
            ref == "DynamicStringList" -> A2uiProperty.dynamicStringList(key, required, description)
            ref == "DynamicValue" || ref == "DataBinding" -> A2uiProperty.dynamicValue(key, required, description)
            ref == "Action" -> A2uiProperty.action(key, required, description)
            ref == "ChildList" -> A2uiProperty.childList(key, required, description)
            ref == "ComponentId" || ref == "Child" -> A2uiProperty.componentId(key, required, description)
            ref == "Weight" || key == "weight" -> A2uiProperty.number(key, required, description)
            schema.has("oneOf") || schema.has("anyOf") ->
                // Literal-or-binding data (rows, items, files ...): any shape, bound when it is a binding.
                A2uiProperty.dynamicCustom(key, A2uiAnySchema(description), { it }, required)
            schema.has("enum") && schema.optString("type") == "string" ->
                A2uiProperty.stringEnum(key, schema.getJSONArray("enum").strings(), required, description)
            schema.optString("type") == "string" -> A2uiProperty.string(key, required, description)
            schema.optString("type") in setOf("number", "integer") -> A2uiProperty.number(key, required, description)
            schema.optString("type") == "boolean" -> A2uiProperty.boolean(key, required, description)
            else -> A2uiProperty.any(key, required, description)
        }
    }

    companion object {
        val shared: HorizonCatalogDefinition by lazy {
            val json = HorizonCatalogDefinition::class.java.getResourceAsStream("/com/horizonloop/a2ui/catalog.json")
                ?.use { it.readBytes().decodeToString() }
                ?: error("horizon-a2ui: com/horizonloop/a2ui/catalog.json is missing from the jar")
            HorizonCatalogDefinition(json)
        }
    }
}

internal fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
