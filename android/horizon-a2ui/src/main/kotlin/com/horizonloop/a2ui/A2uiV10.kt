package com.horizonloop.a2ui

import androidx.a2ui.compose.runtime.A2uiMessageParser
import androidx.a2ui.model.processor.A2uiMessageProcessor
import androidx.a2ui.model.processor.processInput
import androidx.a2ui.model.protocol.A2uiClientErrorMessage
import androidx.a2ui.model.protocol.A2uiClientEventMessage
import androidx.a2ui.model.protocol.A2uiClientToServerMessage
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * A2UI 1.0 on the androidx.a2ui renderer, which speaks protocol v0.9 / v0.9.1 (1.0.0-alpha02). Every difference
 * between the two versions that HorizonA2ui handles is in this file, so moving to a 1.0 renderer means deleting it
 * and passing messages straight through:
 *
 * Agent -> renderer ([toRenderer]):
 * - the envelope `version` "1.0" becomes "v0.9.1";
 * - the reserved `@` keys become the v0.9.1 names: component `@accessibility` / `@checks` -> `accessibility` /
 *   `checks`, data binding `{"@path"}` -> `{"path"}`, function call `{"@call", "args"}` -> `{"call", "args"}`;
 *   `@catalogId` and `@metadata` on components are dropped (v0.9.1 has one catalog per surface, no metadata);
 * - `createSurface` with inline `components` / `dataModel` (1.0) becomes `createSurface` followed by
 *   `updateComponents` / `updateDataModel`; its `metadata` is dropped; a missing `catalogId` (optional in 1.0) is the
 *   HorizonUI catalog;
 * - `updateDataModel` with `"value": null` (delete in 1.0) omits `value` (delete in v0.9.1);
 * - agent-side functions don't exist in v0.9.1: `callRendererFunction` and `agentFunctionResponse` are rejected
 *   with [UnsupportedMessage], and function calls the renderer can't run locally fail in the renderer;
 * - the `@index` system function (1.0) has no v0.9.1 counterpart and fails in the renderer.
 *
 * Renderer -> agent ([toAgent]):
 * - messages are written as 1.0 (`"version": "1.0"`, ISO timestamps);
 * - item actions: v0.9.1 actions have no `metadata`, so components put the data the HorizonUI catalog sends in
 *   `metadata.extensions.horizonui` (a node's `nodeId`, a row's `rowId`, ...) into the event context under
 *   `@horizonui.<key>` ([withItemData]); [toAgent] moves those entries back into the metadata.
 */
public object A2uiV10 {
    /** The protocol version agents send and receive. */
    public const val VERSION: String = "1.0"

    /** The protocol version of the androidx.a2ui renderer that [toRenderer] targets. */
    public const val RENDERER_VERSION: String = "v0.9.1"

    internal const val ITEM_PREFIX = "@horizonui."

    /** A 1.0 message the v0.9.1 renderer cannot take. */
    public class UnsupportedMessage(message: String) : IllegalArgumentException(message)

    /**
     * One A2UI 1.0 payload (a message object, or an array of them) as v0.9.1 message strings for
     * `androidx.a2ui.compose.runtime.A2uiMessageParser`. v0.9 / v0.9.1 messages pass through unchanged.
     */
    public fun toRenderer(json: String, defaultCatalogId: String = HorizonA2ui.CatalogId): List<String> {
        val trimmed = json.trim()
        val messages = if (trimmed.startsWith("[")) JSONArray(trimmed).objects() else listOf(JSONObject(trimmed))
        return messages.flatMap { toRenderer(it, defaultCatalogId) }.map { it.toString() }
    }

    /** Feeds a 1.0 payload to [processor]; parse errors are reported through the processor like any other. */
    public fun process(processor: A2uiMessageProcessor, json: String, defaultCatalogId: String = HorizonA2ui.CatalogId) {
        val parser = A2uiMessageParser()
        for (message in toRenderer(json, defaultCatalogId)) processor.processInput(parser, message)
    }

    private fun toRenderer(message: JSONObject, defaultCatalogId: String): List<JSONObject> {
        val version = message.optString("version")
        if (version != VERSION && version != "v1.0") return listOf(message)
        fun envelope(key: String, body: JSONObject) = JSONObject().put("version", RENDERER_VERSION).put(key, body)
        return when {
            message.has("createSurface") -> {
                val create = message.getJSONObject("createSurface")
                val surfaceId = create.getString("surfaceId")
                val out = mutableListOf(
                    envelope("createSurface", JSONObject()
                        .put("surfaceId", surfaceId)
                        .put("catalogId", create.optString("catalogId").ifEmpty { defaultCatalogId })
                        .put("sendDataModel", create.optBoolean("sendDataModel"))),
                )
                create.optJSONArray("components")?.let { components ->
                    out += envelope("updateComponents", JSONObject()
                        .put("surfaceId", surfaceId).put("components", components(components)))
                }
                create.opt("dataModel")?.let { value ->
                    out += envelope("updateDataModel", JSONObject()
                        .put("surfaceId", surfaceId).put("path", "/").put("value", value(value)))
                }
                out
            }
            message.has("updateComponents") -> {
                val update = message.getJSONObject("updateComponents")
                listOf(envelope("updateComponents", JSONObject()
                    .put("surfaceId", update.getString("surfaceId"))
                    .put("components", components(update.getJSONArray("components")))))
            }
            message.has("updateDataModel") -> {
                val update = message.getJSONObject("updateDataModel")
                val body = JSONObject().put("surfaceId", update.getString("surfaceId"))
                update.optString("path").takeIf { it.isNotEmpty() }?.let { body.put("path", it) }
                // 1.0 deletes with `"value": null`; v0.9.1 deletes when `value` is absent.
                if (update.has("value") && !update.isNull("value")) body.put("value", value(update.get("value")))
                listOf(envelope("updateDataModel", body))
            }
            message.has("deleteSurface") -> listOf(envelope("deleteSurface", message.getJSONObject("deleteSurface")))
            else -> throw UnsupportedMessage(
                "A2UI 1.0 message ${message.keys().asSequence().filter { it != "version" }.toList()} has no " +
                    "counterpart in the $RENDERER_VERSION renderer (no agent-side functions before 1.0)",
            )
        }
    }

    private fun components(components: JSONArray): JSONArray = JSONArray().apply {
        for (component in components.objects()) {
            val out = JSONObject()
            for (key in component.keys()) {
                when (key) {
                    "@accessibility" -> out.put("accessibility", value(component.get(key)))
                    "@checks" -> out.put("checks", value(component.get(key)))
                    "@catalogId", "@metadata" -> Unit
                    else -> out.put(key, value(component.get(key)))
                }
            }
            put(out)
        }
    }

    /** Dynamic values inside props: `{"@path"}` and `{"@call"}` take their v0.9.1 names, recursively. */
    private fun value(value: Any): Any = when (value) {
        is JSONObject -> JSONObject().also { out ->
            for (key in value.keys()) {
                val renamed = when (key) {
                    "@path" -> "path"
                    "@call" -> "call"
                    else -> key
                }
                // FunctionCall.catalogId (1.0) has no v0.9.1 counterpart.
                if (key == "catalogId" && value.has("@call")) continue
                out.put(renamed, value(value.get(key)))
            }
        }
        is JSONArray -> JSONArray().also { out -> for (i in 0 until value.length()) out.put(value(value.get(i))) }
        else -> value
    }

    /**
     * An action payload (`{"event": {...}}`) with item data for `metadata.extensions.horizonui`, carried in the
     * event context until the renderer has action metadata (see the file comment).
     */
    public fun withItemData(action: Map<String, Any?>, data: Map<String, Any?>): Map<String, Any?> {
        @Suppress("UNCHECKED_CAST")
        val event = action["event"] as? Map<String, Any?> ?: return action
        @Suppress("UNCHECKED_CAST")
        val context = (event["context"] as? Map<String, Any?>).orEmpty() +
            data.mapKeys { ITEM_PREFIX + it.key }
        return action + ("event" to (event + ("context" to context)))
    }

    /** A renderer message as the A2UI 1.0 JSON an agent reads. */
    public fun toAgent(message: A2uiClientToServerMessage): String = when (message) {
        is A2uiClientEventMessage -> {
            val context = JSONObject()
            val item = JSONObject()
            for ((key, entry) in message.context) {
                if (key.startsWith(ITEM_PREFIX)) item.put(key.removePrefix(ITEM_PREFIX), JSONObject.wrap(entry))
                else context.put(key, JSONObject.wrap(entry))
            }
            val action = JSONObject()
                .put("name", message.type)
                .put("surfaceId", message.surfaceId)
                .put("sourceComponentId", message.componentId)
                .put("timestamp", iso(message.timestamp))
                .put("context", context)
            if (item.length() > 0) {
                action.put("metadata", JSONObject().put("extensions", JSONObject().put("horizonui", item)))
            }
            JSONObject().put("version", VERSION).put("action", action).toString()
        }
        is A2uiClientErrorMessage -> JSONObject().put("version", VERSION).put("error", JSONObject()
            .put("code", message.code)
            .put("surfaceId", message.surfaceId)
            .put("message", message.message)
            .apply { for ((key, entry) in message.context) put(key, JSONObject.wrap(entry)) })
            .toString()
    }

    private fun iso(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(millis))

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
}
