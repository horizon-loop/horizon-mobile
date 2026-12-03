package com.horizonloop.a2ui.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.Clock

// Wire messages. Agent → renderer envelopes are parsed from JSON by hand so errors name the offending field;
// renderer → agent messages serialize to the `renderer_to_agent.json` shape with [RendererMessage.toJson].

public const val VERSION: String = "1.0"

/** One agent → renderer message. */
public sealed class AgentMessage {
    public data class CreateSurface(
        val surfaceId: String,
        val catalogId: String? = null,
        val sendDataModel: Boolean = false,
        val components: List<JsonElement> = emptyList(),
        val dataModel: JsonElement? = null,
        val metadata: JsonElement? = null,
    ) : AgentMessage()

    public data class UpdateComponents(val surfaceId: String, val components: List<JsonElement>) : AgentMessage()

    public data class UpdateDataModel(val surfaceId: String, val path: String, val value: JsonElement) : AgentMessage()

    public data class DeleteSurface(val surfaceId: String) : AgentMessage()

    public data class CallRendererFunction(
        val surfaceId: String?,
        val functionCallId: String,
        /** `{"@call", "catalogId", "args"}`. */
        val call: JsonObject,
    ) : AgentMessage()

    public data class AgentFunctionResponse(val response: FunctionResponse) : AgentMessage()

    public fun surfaceId(): String? = when (this) {
        is CreateSurface -> surfaceId
        is UpdateComponents -> surfaceId
        is UpdateDataModel -> surfaceId
        is DeleteSurface -> surfaceId
        is CallRendererFunction -> surfaceId
        is AgentFunctionResponse -> null
    }

    public companion object {
        /** Parses one envelope `{"version": "1.0", "<type>": {...}}`. */
        public fun fromJson(envelope: JsonElement): AgentMessage {
            val obj = envelope as? JsonObject ?: throw A2uiError.parse("A message must be a JSON object")
            val version = obj["version"] ?: throw A2uiError.validation("Missing required version field")
            if (version.asString != VERSION) {
                val text = version.asString ?: A2uiJson.encode(version)
                throw A2uiError.validation("Unsupported protocol version '$text'")
            }
            val present = MESSAGE_KEYS.filter { it in obj }
            if (present.size > 1) throw A2uiError.validation("Message contains multiple conflicting update actions")
            val kind = present.firstOrNull() ?: run {
                val legacy = LEGACY_KEYS.firstOrNull { it in obj }
                if (legacy != null) {
                    throw A2uiError.validation("action '$legacy' is not supported in protocol version $VERSION")
                }
                throw A2uiError.validation("Message has no known message type")
            }
            obj.keys.firstOrNull { it != "version" && it != kind }?.let {
                throw A2uiError.validation("Unknown message field '$it'")
            }
            val body = obj[kind] as? JsonObject ?: throw A2uiError.validation("$kind must be an object")
            try {
                return parseBody(kind, body)
            } catch (error: A2uiError) {
                if (kind == "callRendererFunction" || kind == "agentFunctionResponse" || error.functionCallId != null) {
                    throw error
                }
                throw error.withSurface(body["surfaceId"].asString ?: "")
            }
        }
    }
}

/** An agent function's answer: a value or an error. */
public sealed class FunctionOutcome {
    public data class Success(val value: JsonElement) : FunctionOutcome()

    public data class Failure(val error: FunctionError) : FunctionOutcome()
}

public data class FunctionResponse(val functionCallId: String, val outcome: FunctionOutcome)

public data class FunctionError(val code: String, val message: String)

private val MESSAGE_KEYS = listOf(
    "createSurface", "updateComponents", "updateDataModel", "deleteSurface", "callRendererFunction",
    "agentFunctionResponse",
)
private val LEGACY_KEYS = listOf("beginRendering", "surfaceUpdate", "dataModelUpdate", "deleteSurface")

private fun invalid(field: String, message: String): A2uiError = A2uiError.validation(message).withPath("/$field")

private fun parseBody(kind: String, body: JsonObject): AgentMessage = when (kind) {
    "createSurface" -> {
        allowKeys(body, kind, listOf("surfaceId", "catalogId", "sendDataModel", "components", "dataModel", "metadata"))
        val metadata = body["metadata"]
        if (metadata != null) {
            try {
                checkMetadata(metadata, "metadata")
            } catch (error: A2uiError) {
                throw error.withPath("/metadata")
            }
        }
        val surfaceId = surfaceId(body)
        val catalogId = optionalString(body, "catalogId")
        val sendDataModel = when (val send = body["sendDataModel"]) {
            null -> false
            else -> send.asBoolean ?: throw invalid("sendDataModel", "sendDataModel must be a boolean")
        }
        val components = when (val list = body["components"]) {
            null -> emptyList()
            is JsonArray -> list.toList()
            else -> throw invalid("components", "components must be an array")
        }
        val dataModel = when (val model = body["dataModel"]) {
            null -> null
            is JsonObject -> model
            else -> throw invalid("dataModel", "dataModel must be an object")
        }
        AgentMessage.CreateSurface(surfaceId, catalogId, sendDataModel, components, dataModel, metadata)
    }
    "updateComponents" -> {
        allowKeys(body, kind, listOf("surfaceId", "components"))
        val components = body["components"] as? JsonArray
            ?: throw invalid("components", "updateComponents.components must be an array")
        AgentMessage.UpdateComponents(surfaceId(body), components.toList())
    }
    "updateDataModel" -> {
        allowKeys(body, kind, listOf("surfaceId", "path", "value"))
        val surfaceId = surfaceId(body)
        val path = optionalString(body, "path") ?: "/"
        if (path.isNotEmpty() && !path.startsWith('/')) {
            throw invalid("path", "updateDataModel.path must be a JSON Pointer, got '$path'")
        }
        AgentMessage.UpdateDataModel(surfaceId, path, body["value"] ?: JsonNull)
    }
    "deleteSurface" -> {
        allowKeys(body, kind, listOf("surfaceId"))
        AgentMessage.DeleteSurface(surfaceId(body))
    }
    "callRendererFunction" -> {
        val functionCallId = requiredString(body, "functionCallId")
        fun reject(field: String, message: String): A2uiError =
            invalid(field, message).withCode(ErrorCode.INVALID_FUNCTION_CALL).withCall(functionCallId)
        try {
            allowKeys(body, kind, listOf("surfaceId", "functionCallId", "callFunction"))
        } catch (error: A2uiError) {
            throw reject("", error.message)
        }
        val call = body["callFunction"] as? JsonObject
            ?: throw reject("callFunction", "callRendererFunction.callFunction must be an object")
        if (!call["@call"].isString) throw reject("callFunction/@call", "callFunction.@call must be a string")
        if (!call["catalogId"].isString) throw reject("callFunction/catalogId", "callFunction.catalogId is required")
        val args = call["args"]
        if (args != null && args !is JsonObject) throw reject("callFunction/args", "callFunction.args must be an object")
        val surfaceId = try {
            optionalString(body, "surfaceId")
        } catch (error: A2uiError) {
            throw error.withCall(functionCallId)
        }
        AgentMessage.CallRendererFunction(surfaceId, functionCallId, call)
    }
    else -> AgentMessage.AgentFunctionResponse(functionResponse(body))
}

private fun functionResponse(body: JsonObject): FunctionResponse {
    allowKeys(body, "agentFunctionResponse", listOf("functionCallId", "value", "error"))
    val functionCallId = requiredString(body, "functionCallId")
    val value = body["value"]
    val error = body["error"]
    val outcome = when {
        value != null && error == null -> FunctionOutcome.Success(value)
        value == null && error != null -> FunctionOutcome.Failure(
            FunctionError(
                code = error.field("code").asString ?: "EXECUTION_ERROR",
                message = error.field("message").asString ?: "",
            ),
        )
        else -> throw A2uiError.validation("agentFunctionResponse needs exactly one of value and error")
            .withCall(functionCallId)
    }
    return FunctionResponse(functionCallId, outcome)
}

private fun allowKeys(body: JsonObject, kind: String, allowed: List<String>) {
    if (kind == "createSurface" && "theme" in body) {
        throw A2uiError.validation("createSurface.theme was removed in protocol version 1.0")
    }
    body.keys.firstOrNull { it !in allowed }?.let { throw A2uiError.validation("Unknown field '$it' in $kind") }
}

private fun surfaceId(body: JsonObject): String {
    val id = body["surfaceId"] ?: throw A2uiError.validation("surfaceId is required").withPath("/surfaceId")
    return id.asString ?: throw A2uiError.validation("surfaceId must be a string").withPath("/surfaceId")
}

private fun requiredString(body: JsonObject, key: String): String =
    optionalString(body, key) ?: throw A2uiError.validation("$key is required").withPath("/$key")

private fun optionalString(body: JsonObject, key: String): String? {
    val value = body[key] ?: return null
    return value.asString ?: throw A2uiError.validation("$key must be a string").withPath("/$key")
}

/** `metadata` holds only `extensions`, whose keys are UAX #31 identifiers. */
public fun checkMetadata(metadata: JsonElement, at: String) {
    val obj = metadata as? JsonObject ?: throw A2uiError.validation("$at must be an object")
    obj.keys.firstOrNull { it != "extensions" }?.let {
        throw A2uiError.validation("$at may only hold 'extensions', found '$it'")
    }
    val extensions = obj["extensions"] ?: return
    val map = extensions as? JsonObject ?: throw A2uiError.validation("$at.extensions must be an object")
    map.keys.firstOrNull { !isIdentifier(it) }?.let {
        throw A2uiError.validation("Extension key '$it' in $at is not a valid UAX #31 identifier")
    }
}

/** A user action sent to the agent. */
public data class ActionEvent(
    val name: String,
    val surfaceId: String,
    val sourceComponentId: String,
    /** ISO 8601, UTC. */
    val timestamp: String,
    val userMessage: String?,
    val context: JsonObject,
    val metadata: JsonElement?,
)

/** One renderer → agent message. */
public sealed class RendererMessage {
    public data class Action(val event: ActionEvent) : RendererMessage()

    public data class CallAgentFunction(
        val surfaceId: String,
        val functionCallId: String,
        val call: JsonElement,
    ) : RendererMessage()

    public data class RendererFunctionResponse(
        val functionCallId: String,
        val outcome: FunctionOutcome,
    ) : RendererMessage()

    public data class Error(val error: A2uiError) : RendererMessage()

    public fun toJson(): JsonObject {
        val (key, body) = when (this) {
            is Action -> {
                val body = LinkedHashMap<String, JsonElement>()
                body["name"] = JsonPrimitive(event.name)
                body["surfaceId"] = JsonPrimitive(event.surfaceId)
                body["sourceComponentId"] = JsonPrimitive(event.sourceComponentId)
                body["timestamp"] = JsonPrimitive(event.timestamp)
                event.userMessage?.let { body["userMessage"] = JsonPrimitive(it) }
                body["context"] = event.context
                event.metadata?.let { body["metadata"] = it }
                "action" to JsonObject(body)
            }
            is CallAgentFunction -> "callAgentFunction" to jsonObjectOf(
                "surfaceId" to JsonPrimitive(surfaceId),
                "functionCallId" to JsonPrimitive(functionCallId),
                "callFunction" to call,
            )
            is RendererFunctionResponse -> "rendererFunctionResponse" to when (outcome) {
                is FunctionOutcome.Success -> jsonObjectOf(
                    "functionCallId" to JsonPrimitive(functionCallId),
                    "value" to outcome.value,
                )
                is FunctionOutcome.Failure -> jsonObjectOf(
                    "functionCallId" to JsonPrimitive(functionCallId),
                    "error" to jsonObjectOf(
                        "code" to JsonPrimitive(outcome.error.code),
                        "message" to JsonPrimitive(outcome.error.message),
                    ),
                )
            }
            is Error -> "error" to error.toWire()
        }
        return jsonObjectOf("version" to JsonPrimitive(VERSION), key to body)
    }
}

/** The current UTC time as ISO 8601 with milliseconds. */
public fun nowIso8601(): String {
    val millis = Clock.System.now().toEpochMilliseconds()
    val days = millis.floorDiv(86_400_000L)
    val msOfDay = millis.mod(86_400_000L)
    val (year, month, day) = civilFromDays(days)
    fun pad(value: Long, width: Int) = value.toString().padStart(width, '0')
    return "${pad(year, 4)}-${pad(month.toLong(), 2)}-${pad(day.toLong(), 2)}T${pad(msOfDay / 3_600_000, 2)}:" +
        "${pad(msOfDay / 60_000 % 60, 2)}:${pad(msOfDay / 1000 % 60, 2)}.${pad(msOfDay % 1000, 3)}Z"
}
