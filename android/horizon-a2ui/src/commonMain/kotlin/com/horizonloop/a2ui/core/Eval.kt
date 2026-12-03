package com.horizonloop.a2ui.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// Evaluation of dynamic values against a surface's data model: data bindings (`{"@path"}`), function calls
// (`{"@call"}`, local or routed to the agent), `formatString` templates, `@index`, check rules and actions.

/** Every catalog the renderer knows, by id (in id order). */
public typealias CatalogSet = Map<String, Catalog>

/**
 * Calls routed to the agent with `callAgentFunction`, per surface. Reactive calls (bindings, checks) with the same
 * catalog, name and arguments share one request and its answer; action calls always send a new request.
 */
public class AgentCalls {
    private class Settled(val outcome: FunctionOutcome, val functionCallId: String)

    private var nextId: Long = 0
    internal val inFlight = HashMap<String, String>()
    private val settled = HashMap<String, Settled>()

    /** Call id → the sharing key (null for action calls). */
    internal val pending = HashMap<String, String?>()

    internal fun nextCallId(surfaceId: String): String {
        nextId += 1
        return "$surfaceId-call-$nextId"
    }

    /** Records the agent's answer. Returns whether the call was pending here. */
    public fun settle(functionCallId: String, outcome: FunctionOutcome): Boolean {
        if (functionCallId !in pending) return false
        val key = pending.remove(functionCallId)
        if (key != null) {
            inFlight.remove(key)
            settled[key] = Settled(outcome, functionCallId)
        }
        return true
    }

    /** Forgets every pending call (surface deleted); late answers are then ignored. */
    public fun cancel() {
        pending.clear()
        inFlight.clear()
    }

    public fun isPending(functionCallId: String): Boolean = functionCallId in pending

    /** The settled answer of a shared call: its value, or the error and the call id it came with. */
    internal fun settledOutcome(key: String): Pair<FunctionOutcome, String>? =
        settled[key]?.let { it.outcome to it.functionCallId }
}

/** Everything an evaluation reads, and the channels it writes to. */
public class Env(
    public val surfaceId: String,
    public val data: JsonElement,
    public val catalogs: CatalogSet,
    public val functions: Functions,
    public val defaultCatalog: String?,
    /** Agent routing; null when the renderer cannot reach the agent. */
    public val agent: AgentCalls?,
    internal val outbox: MutableList<RendererMessage>?,
    internal val effects: MutableList<Effect>?,
) {
    /** Set when an evaluation returned a placeholder for an agent call still in flight. */
    public var pending: Boolean = false

    /** The agent is the caller (`callRendererFunction`): `agentOnly` functions run, as checked beforehand. */
    internal var agentCaller: Boolean = false

    /** A user gesture is in progress: functions that require user activation run outside actions too. */
    internal var userActivation: Boolean = false

    /** How many calls deep the evaluation is (1 = the action's own call). */
    private var depth = 0

    /** Stops an action at an agent call whose value a later step needs (the rest does not run). */
    private class ActionHalted : Exception()

    public companion object {
        /** An environment that only reads [data] (no agent, no effects). */
        public fun detached(data: JsonElement, catalogs: CatalogSet, functions: Functions, defaultCatalog: String?): Env =
            Env("", data, catalogs, functions, defaultCatalog, null, null, null)
    }

    /**
     * Resolves a dynamic value: bindings and calls are evaluated, plain objects and arrays recursively, `@@key`
     * unescapes to `@key`.
     */
    public fun resolve(value: JsonElement, scope: Scope, mode: Mode): JsonElement = when (value) {
        is JsonObject -> {
            val path = value["@path"]
            if (path != null) {
                read(path.asString ?: throw A2uiError.expression("@path must be a string"), scope)
            } else if ("@call" in value) {
                call(value, scope, mode, null)
            } else {
                val out = LinkedHashMap<String, JsonElement>(value.size)
                for ((key, item) in value) {
                    val name = when {
                        key.startsWith("@@") -> key.substring(1)
                        key.startsWith('@') -> throw A2uiError.expression("Unknown directive '$key'")
                        else -> key
                    }
                    out[name] = resolve(item, scope, mode)
                }
                JsonObject(out)
            }
        }
        is JsonArray -> JsonArray(value.map { resolve(it, scope, mode) })
        else -> value
    }

    /** The data at [path] (relative to the scope), `null` when absent. */
    public fun read(path: String, scope: Scope): JsonElement {
        val absolute = resolvePath(scope.path, path)
        val segments = try {
            pathSegments(absolute)
        } catch (error: A2uiError) {
            throw A2uiError.expression(error.message)
        }
        return lookup(data, segments) ?: JsonNull
    }

    /** Evaluates a `FunctionCall` object. [inherited] is the catalog of an enclosing `formatString` template. */
    public fun call(call: JsonObject, scope: Scope, mode: Mode, inherited: String?): JsonElement {
        val name = call["@call"].asString ?: throw A2uiError.expression("@call must be a string")
        val explicit = when (val id = call["catalogId"]) {
            null -> null
            else -> id.asString ?: throw A2uiError.validation("catalogId must be a string")
        }
        depth++
        try {
            val args = when (val raw = call["args"]) {
                null -> JsonObject(emptyMap())
                is JsonObject -> {
                    val resolved = LinkedHashMap<String, JsonElement>(raw.size)
                    for ((key, value) in raw) resolved[key] = resolve(value, scope, mode)
                    JsonObject(resolved)
                }
                else -> throw A2uiError.expression("args of '$name' must be an object")
            }
            return invoke(name, explicit ?: inherited, args, scope, mode)
        } finally {
            depth--
        }
    }

    /** The catalog a call or component resolves to: its own id, else the surface default. */
    public fun catalog(explicit: String?, what: String): Catalog {
        val id = explicit ?: defaultCatalog
            ?: throw A2uiError.catalog("$what has no catalogId and the surface has no default catalogId")
        val catalog = catalogs[id]
        if (catalog == null || catalog.protocolVersion != PROTOCOL_VERSION) {
            throw A2uiError.catalog("Catalog not found: $id")
        }
        return catalog
    }

    private fun invoke(name: String, catalogId: String?, args: JsonObject, scope: Scope, mode: Mode): JsonElement {
        if (name.startsWith('@')) {
            if (name != "@index") throw A2uiError.expression("Unknown system function '$name'")
            val index = scope.indices.lastOrNull() ?: throw A2uiError.expression(
                "@index function can only be evaluated inside a collection template iteration scope.",
            )
            val offset = args["offset"].asDouble ?: 0.0
            return number(index.toDouble() + offset)
        }
        val catalog = catalog(catalogId, "Function call '$name'")
        val def = catalog.function(name)
        if (def != null) {
            if (!agentCaller && !def.allowedCallers.rendererMayCall()) {
                throw A2uiError.expression(
                    "Function '$name' cannot be called by renderer (allowedCallers is agentOnly)",
                )
            }
            if (def.requiresUserActivation && mode != Mode.Action && !userActivation) {
                throw A2uiError.expression("Function '$name' requires user activation context to execute.")
            }
        }
        if (def != null && functions.has(name)) {
            if (functions.isTemplate(name)) return formatString(args, scope, mode, catalog.id)
            return when (name) {
                "openUrl" -> {
                    val url = checkedUrl(args["url"] ?: JsonNull)
                    if (url != null) effects?.add(Effect.OpenUrl(url))
                    JsonNull
                }
                else -> {
                    val context = CallContext(surfaceId, data, scope, mode, effects)
                    functions.get(name)!!.invoke(args, context)
                }
            }
        }
        return routeToAgent(name, catalog.id, args, mode)
    }

    private fun routeToAgent(name: String, catalogId: String, args: JsonObject, mode: Mode): JsonElement {
        val agent = agent
        val outbox = outbox
        if (agent == null || outbox == null) {
            throw A2uiError.expression(
                "Function '$name' is not available: it is not implemented by the renderer and no agent connection exists",
            )
        }
        val call = jsonObjectOf("@call" to JsonPrimitive(name), "catalogId" to JsonPrimitive(catalogId), "args" to args)
        fun send(key: String?): String {
            val functionCallId = agent.nextCallId(surfaceId)
            agent.pending[functionCallId] = key
            outbox.add(RendererMessage.CallAgentFunction(surfaceId, functionCallId, call))
            return functionCallId
        }
        if (mode == Mode.Action) {
            send(null)
            // A later step needs this call's value, which arrives later: the action stops here (what ran stays).
            if (depth > 1) throw ActionHalted()
            return JsonNull
        }
        val key = A2uiJson.encode(call)
        val settled = agent.settledOutcome(key)
        if (settled != null) {
            return when (val outcome = settled.first) {
                is FunctionOutcome.Success -> outcome.value
                is FunctionOutcome.Failure -> throw A2uiError.expression(
                    "Agent function '$name' failed: ${outcome.error.message} (${outcome.error.code})",
                ).withCall(settled.second)
            }
        }
        pending = true
        if (key !in agent.inFlight) agent.inFlight[key] = send(key)
        return JsonNull
    }

    private fun formatString(args: JsonObject, scope: Scope, mode: Mode, catalogId: String): JsonElement {
        val template = when (val value = args["value"]) {
            null -> ""
            else -> value.asString ?: return JsonPrimitive(toText(value))
        }
        val out = StringBuilder()
        for (part in parseTemplate(template)) out.append(toText(expr(part, scope, mode, catalogId)))
        return JsonPrimitive(out.toString())
    }

    private fun expr(expr: Expr, scope: Scope, mode: Mode, catalogId: String): JsonElement = when (expr) {
        is Expr.Literal -> expr.value
        is Expr.Path -> read(expr.path, scope)
        is Expr.Call -> {
            depth++
            try {
                val resolved = LinkedHashMap<String, JsonElement>(expr.args.size)
                for ((key, value) in expr.args) resolved[key] = expr(value, scope, mode, catalogId)
                invoke(expr.name, catalogId, JsonObject(resolved), scope, mode)
            } finally {
                depth--
            }
        }
    }

    /** Evaluates `@checks` rules into `ValidationResult` objects, one per rule. */
    public fun checks(rules: JsonElement, scope: Scope): List<JsonElement> =
        (rules as? JsonArray)?.map { check(it, scope) } ?: emptyList()

    private fun check(rule: JsonElement, scope: Scope): JsonElement {
        val fallback = rule.field("message").asString
        fun failed(message: String?): JsonObject {
            val result = linkedMapOf<String, JsonElement>("valid" to JsonPrimitive(false), "severity" to JsonPrimitive("error"))
            if (message != null) result["message"] = JsonPrimitive(message)
            return JsonObject(result)
        }
        val condition = rule.field("condition") ?: return failed(fallback)
        val pathBound = condition.field("@path") != null
        pending = false
        val outcome = runCatching { resolve(condition, scope, Mode.Check) }
        val wasPending = pending
        pending = false
        if (wasPending) return jsonObjectOf("valid" to JsonPrimitive(true))
        val value = outcome.getOrElse { error ->
            if (error !is A2uiError) throw error
            return failed(fallback ?: error.message)
        }
        if (value is JsonObject && value["valid"].isBoolean) {
            if (value["valid"].asBoolean == true) return value
            val own = value["message"].asString
            val message = if (pathBound) own ?: fallback else fallback ?: own
            val result = LinkedHashMap(value)
            if (message != null) result["message"] = JsonPrimitive(message)
            if ("severity" !in result) result["severity"] = JsonPrimitive("error")
            return JsonObject(result)
        }
        return if (toBool(value)) jsonObjectOf("valid" to JsonPrimitive(true)) else failed(fallback)
    }

    /**
     * Runs an `Action` the user triggered on [source]. An `event` resolves its context and user message into an
     * [ActionEvent] for the agent; a `functionCall` runs (locally or on the agent) and returns null.
     */
    public fun action(action: JsonElement, source: String, scope: Scope, metadata: JsonElement?): ActionEvent? {
        fun invalid(message: String) = A2uiError.validation(message).withCode(ErrorCode.INVALID_ACTION)
        val obj = action as? JsonObject ?: throw invalid("An action must be an object")
        if (metadata != null) checkMetadata(metadata, "action metadata")
        val functionCall = obj["functionCall"]
        if (functionCall != null) {
            val call = functionCall as? JsonObject ?: throw invalid("action.functionCall must be an object")
            try {
                call(call, scope, Mode.Action, null)
            } catch (_: ActionHalted) {
                // An agent call the rest of the action waits on: it was sent; the rest does not run.
            }
            return null
        }
        val event = obj["event"] as? JsonObject ?: obj
        val name = event["name"].asString ?: throw invalid("action.event.name is required")
        val context = LinkedHashMap<String, JsonElement>()
        (event["context"] as? JsonObject)?.forEach { (key, value) -> context[key] = resolve(value, scope, Mode.Action) }
        val userMessage = when (val message = event["userMessage"]) {
            null -> null
            is JsonObject -> toText(resolve(message, scope, Mode.Action))
            else -> if (message.isString) toText(resolve(message, scope, Mode.Action)) else {
                throw invalid("action.event.userMessage must be a DynamicString")
            }
        }
        return ActionEvent(name, surfaceId, source, nowIso8601(), userMessage, JsonObject(context), metadata)
    }
}
