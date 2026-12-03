package com.horizonloop.a2ui.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// The message processor: applies agent → renderer messages to surfaces (create, update components, update data,
// delete), answers `callRendererFunction`, settles `agentFunctionResponse`, validates what arrives, and queues every
// renderer → agent message (actions, agent function calls, function responses, errors) in an outbox the host drains.

/** The deepest JSON nesting a component may carry. */
public const val MAX_VALUE_DEPTH: Int = 50

/**
 * Which completeness rules a processor enforces. [STRICT] is the validator's view (every `updateComponents` must
 * leave a complete tree); [RELAXED] is progressive rendering, where components may arrive before their parents and
 * references may dangle until they are filled in.
 */
public data class ValidationConfig(
    val allowOrphanComponents: Boolean,
    val allowDanglingReferences: Boolean,
    val allowMissingRoot: Boolean,
    /**
     * Components, properties and functions the resolved catalog does not declare. Undeclared functions are then
     * routed to the agent.
     */
    val allowUnknownElements: Boolean,
    /** Deepest component nesting from the root. */
    val maxDepth: Int,
) {
    public companion object {
        public val STRICT: ValidationConfig = ValidationConfig(
            allowOrphanComponents = false,
            allowDanglingReferences = false,
            allowMissingRoot = false,
            allowUnknownElements = false,
            maxDepth = 64,
        )
        public val RELAXED: ValidationConfig = ValidationConfig(
            allowOrphanComponents = true,
            allowDanglingReferences = true,
            allowMissingRoot = true,
            allowUnknownElements = true,
            maxDepth = 64,
        )
    }
}

/** One surface: its components (as sent, by id, in arrival order), data model and settings. */
public class Surface internal constructor(
    public val id: String,
    public val catalogId: String?,
    public val sendDataModel: Boolean,
    public val metadata: JsonElement?,
    public val data: DataModel,
) {
    public var components: JsonObject = JsonObject(emptyMap())
        internal set
    public val agent: AgentCalls = AgentCalls()

    /** Bumped on every change, so views know when to redraw. */
    public var version: Long = 1
        internal set

    /** Evaluation errors already reported to the agent since the last change. */
    internal val reported = HashSet<String>()

    public fun component(id: String): JsonObject? = components[id] as? JsonObject

    public fun hasRoot(): Boolean = "root" in components
}

/** Applies messages; see the file comment. The default is the Basic Catalog with relaxed validation. */
public class MessageProcessor(catalogs: List<Catalog> = listOf(Catalog.basic())) {
    private var catalogs: CatalogSet = LinkedHashMap<String, Catalog>().also { map ->
        for (catalog in catalogs) map[catalog.id] = catalog
    }.sortedByKey()
    private val functions = Functions()
    private val surfaces = mutableListOf<Surface>()
    private var config = ValidationConfig.RELAXED
    private val outbox = mutableListOf<RendererMessage>()
    private val effects = mutableListOf<Effect>()

    /**
     * Whether a user gesture is in progress. A host that relays an agent's `callRendererFunction` within one sets it,
     * so functions that require user activation may run for the agent; otherwise they are refused.
     */
    public var userActivation: Boolean = false

    public fun withValidation(config: ValidationConfig): MessageProcessor = apply { this.config = config }

    public fun validation(): ValidationConfig = config

    public fun setValidation(config: ValidationConfig) {
        this.config = config
    }

    /** Registers a catalog. A different catalog under an id already in use is a catalog error. */
    public fun addCatalog(catalog: Catalog) {
        val existing = catalogs[catalog.id]
        if (existing != null && existing.document != catalog.document) {
            throw A2uiError.catalog("A different catalog is already registered as '${catalog.id}'")
        }
        catalogs = (catalogs + (catalog.id to catalog)).sortedByKey()
    }

    public fun catalogs(): CatalogSet = catalogs

    /** The renderer functions; register host capabilities here. */
    public fun functions(): Functions = functions

    public fun surfaces(): List<Surface> = surfaces

    public fun surface(id: String): Surface? = surfaces.firstOrNull { it.id == id }

    /** Takes the queued renderer → agent messages. */
    public fun drainOutbox(): List<RendererMessage> = outbox.toList().also { outbox.clear() }

    /** Takes the queued effects (URLs to open). */
    public fun drainEffects(): List<Effect> = effects.toList().also { effects.clear() }

    /** Whether outbound messages or effects are waiting. */
    public fun hasOutbound(): Boolean = outbox.isNotEmpty() || effects.isNotEmpty()

    /** `a2uiRendererCapabilities` for transport metadata. */
    public fun capabilities(includeInlineCatalogs: Boolean = false): JsonObject {
        val current = catalogs.values.filter { it.protocolVersion == PROTOCOL_VERSION }
        val capabilities = LinkedHashMap<String, JsonElement>()
        capabilities["supportedCatalogIds"] = JsonArray(current.map { JsonPrimitive(it.id) })
        if (includeInlineCatalogs) {
            capabilities["inlineCatalogs"] = JsonArray(current.filter { it.document !is JsonNull }.map { it.document })
        }
        return jsonObjectOf(PROTOCOL_VERSION to JsonObject(capabilities))
    }

    /** `a2uiRendererDataModel`: the data models of the surfaces that asked for `sendDataModel`. */
    public fun dataModelMetadata(): JsonObject {
        val models = LinkedHashMap<String, JsonElement>()
        for (surface in surfaces) if (surface.sendDataModel) models[surface.id] = surface.data.root()
        return jsonObjectOf("version" to JsonPrimitive(PROTOCOL_VERSION), "surfaces" to JsonObject(models))
    }

    /**
     * Parses and applies text: one JSON envelope, a JSON array of envelopes, `{"messages": [...]}`, or JSON Lines.
     * Every failure is also queued as an `error` message. Lines after a failing line still apply.
     */
    public fun processStr(text: String): List<A2uiError> {
        val whole = try {
            A2uiJson.parse(text)
        } catch (_: A2uiError) {
            null
        }
        if (whole != null) {
            return try {
                process(whole)
                emptyList()
            } catch (error: A2uiError) {
                listOf(error)
            }
        }
        val errors = mutableListOf<A2uiError>()
        for (raw in text.split('\n')) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            try {
                val value = try {
                    A2uiJson.parse(line)
                } catch (error: A2uiError) {
                    throw report(error)
                }
                process(value)
            } catch (error: A2uiError) {
                errors.add(error)
            }
        }
        return errors
    }

    /**
     * Applies one envelope, an array of envelopes or a `{"messages": [...]}` wrapper. Stops at the first failure,
     * which is thrown and queued as an `error` message; the failing message changes nothing.
     */
    public fun process(input: JsonElement) {
        val messages = input as? JsonArray ?: input.field("messages") as? JsonArray
        if (messages != null) {
            for (message in messages) process(message)
            return
        }
        val message = try {
            AgentMessage.fromJson(input)
        } catch (error: A2uiError) {
            throw report(error)
        }
        val surfaceId = message.surfaceId()
        try {
            apply(message)
        } catch (error: A2uiError) {
            throw report(if (surfaceId != null && error.functionCallId == null) error.withSurface(surfaceId) else error)
        }
    }

    private fun report(error: A2uiError): A2uiError {
        outbox.add(RendererMessage.Error(error))
        return error
    }

    private fun apply(message: AgentMessage) {
        when (message) {
            is AgentMessage.CreateSurface -> createSurface(message)
            is AgentMessage.UpdateComponents -> {
                val surface = surface(message.surfaceId) ?: throw notFound(message.surfaceId)
                surface.components = candidate(surface, message.components, "/components")
                touch(surface)
            }
            is AgentMessage.UpdateDataModel -> {
                val surface = surface(message.surfaceId) ?: throw notFound(message.surfaceId)
                if (message.value is JsonNull) surface.data.delete(message.path) else surface.data.set(message.path, message.value)
                touch(surface)
            }
            is AgentMessage.DeleteSurface -> {
                val index = surfaces.indexOfFirst { it.id == message.surfaceId }
                if (index >= 0) surfaces.removeAt(index).agent.cancel()
            }
            is AgentMessage.CallRendererFunction -> {
                val outcome = callRendererFunction(message)
                outbox.add(RendererMessage.RendererFunctionResponse(message.functionCallId, outcome))
            }
            is AgentMessage.AgentFunctionResponse -> {
                val response = message.response
                val surface = surfaces.firstOrNull { it.agent.isPending(response.functionCallId) } ?: return
                surface.agent.settle(response.functionCallId, response.outcome)
                touch(surface)
                val outcome = response.outcome
                if (outcome is FunctionOutcome.Failure) {
                    val text = "Agent function failed: ${outcome.error.message} (${outcome.error.code})"
                    report(A2uiError.expression(text).withCall(response.functionCallId))
                }
            }
        }
    }

    private fun createSurface(create: AgentMessage.CreateSurface) {
        if (surface(create.surfaceId) != null) {
            throw A2uiError.integrity("Surface '${create.surfaceId}' already exists")
        }
        if (create.catalogId != null) envCatalog(create.catalogId, null, "Surface")
        val surface = Surface(
            id = create.surfaceId,
            catalogId = create.catalogId,
            sendDataModel = create.sendDataModel,
            metadata = create.metadata,
            data = DataModel(create.dataModel ?: JsonObject(emptyMap())),
        )
        if (create.components.isNotEmpty()) surface.components = candidate(surface, create.components, "/components")
        surfaces.add(surface)
    }

    private fun envCatalog(explicit: String?, default: String?, what: String): Catalog =
        Env.detached(JsonNull, catalogs, functions, default).catalog(explicit, what)

    /** [surface]'s components with [components] merged in, checked component by component and then as a tree. */
    private fun candidate(surface: Surface, components: List<JsonElement>, at: String): JsonObject {
        val seen = LinkedHashMap<String, Int>()
        val merged = LinkedHashMap<String, JsonElement>(surface.components)
        for ((index, raw) in components.withIndex()) {
            val path = "$at/$index"
            val component = normalizeEnvelope(surface, raw)
            val id = checkComponent(surface, component, path)
            if (id in seen) {
                throw A2uiError.integrity("Duplicate component id '$id' in one message").withPath("$path/id")
            }
            seen[id] = index
            merged[id] = component
        }
        val candidate = JsonObject(merged)
        checkTree(surface, candidate, seen, at)
        return candidate
    }

    /**
     * Older agents write the envelope keys without the `@` sigil. `catalogId` and `metadata` count as `@catalogId`
     * and `@metadata` when the component they would route to does not declare a property of that name.
     */
    private fun normalizeEnvelope(surface: Surface, component: JsonElement): JsonElement {
        var obj = component as? JsonObject ?: return component
        val name = obj["component"].asString ?: ""
        fun declares(catalogId: String?, key: String): Boolean {
            val catalog = try {
                envCatalog(catalogId, surface.catalogId, "Component")
            } catch (_: A2uiError) {
                return false
            }
            return catalog.component(name)?.properties?.containsKey(key) == true
        }
        val legacyCatalog = obj["catalogId"].asString
        if ("@catalogId" !in obj && legacyCatalog != null && legacyCatalog in catalogs && !declares(legacyCatalog, "catalogId")) {
            obj = obj.without("catalogId").with("@catalogId", JsonPrimitive(legacyCatalog))
        }
        val catalogId = obj["@catalogId"].asString
        if ("@metadata" !in obj && obj["metadata"].field("extensions") != null && !declares(catalogId, "metadata")) {
            val metadata = obj["metadata"]!!
            obj = obj.without("metadata").with("@metadata", metadata)
        }
        return obj
    }

    private fun defFor(surface: Surface, component: JsonObject): ComponentDef? {
        val explicit = component["@catalogId"].asString
        val what = "Component '${component["id"].asString ?: ""}'"
        val catalog = envCatalog(explicit, surface.catalogId, what)
        return catalog.component(component["component"].asString ?: "")
    }

    /** Checks one component on its own; returns its id. */
    private fun checkComponent(surface: Surface, component: JsonElement, path: String): String {
        fun invalid(at: String, message: String) = A2uiError.validation(message).withPath("$path$at")
        val obj = component as? JsonObject ?: throw invalid("", "A component must be an object")
        val id = obj["id"].asString ?: throw invalid("/id", "A component needs a string id")
        val strict = !config.allowUnknownElements
        if (strict && !isIdentifier(id)) throw invalid("/id", "Component id '$id' is not a valid UAX #31 identifier")
        val name = obj["component"].asString
            ?: throw invalid("/component", "Component '$id' needs a string 'component' type")
        if (name == "Surface") throw invalid("/component", "'Surface' is reserved for the surface container")
        val catalogKey = obj["@catalogId"]
        if (catalogKey != null && !catalogKey.isString) {
            throw invalid("/@catalogId", "@catalogId of component '$id' must be a string")
        }
        val metadata = obj["@metadata"]
        if (metadata != null) {
            try {
                checkMetadata(metadata, "@metadata of component '$id'")
            } catch (error: A2uiError) {
                throw error.withPath("$path/@metadata")
            }
        }
        val a11y = obj["@accessibility"]
        if (a11y != null && a11y !is JsonObject) {
            throw invalid("/@accessibility", "@accessibility of component '$id' must be an object")
        }
        obj.keys.firstOrNull { it.startsWith('@') && it !in ENVELOPE_KEYS }?.let { key ->
            throw invalid("/$key", "Unknown envelope key '$key' on component '$id'")
        }
        if (depth(component) > MAX_VALUE_DEPTH) {
            val message = "Global recursion limit exceeded: component '$id' nests deeper than $MAX_VALUE_DEPTH"
            throw A2uiError.recursion(message).withPath(path).withCode(ErrorCode.RECURSION_LIMIT_EXCEEDED)
        }
        val def = try {
            defFor(surface, obj)
        } catch (error: A2uiError) {
            throw error.withPath(path)
        }
        val catalogId = obj["@catalogId"].asString ?: surface.catalogId ?: ""
        if (def == null) {
            if (strict) throw invalid("/component", "Unknown component '$name' in catalog '$catalogId'")
        } else {
            if (strict) {
                def.required.firstOrNull { it != "component" && it !in obj }?.let { missing ->
                    throw invalid("/$missing", "Component '$id' ($name) is missing required property '$missing'")
                }
            }
            for ((key, value) in obj) {
                if (key.startsWith('@') || key == "id" || key == "component") continue
                val schema = def.properties[key]
                if (schema == null) {
                    if (strict) throw invalid("/$key", "Unknown property '$key' on component '$id' ($name)")
                    continue
                }
                if (strict) {
                    literalMismatch(def, key, schema, value)?.let { expected ->
                        throw invalid("/$key", "Property '$key' of component '$id' ($name) must be $expected")
                    }
                }
            }
        }
        for ((key, value) in obj) {
            if (key == "id" || key == "component" || key == "@catalogId" || key == "@metadata") continue
            checkDynamic(surface, value, "$path/$key", null)
        }
        return id
    }

    /** Checks bindings and calls inside a property value: reserved keys, function names and catalogs. */
    private fun checkDynamic(surface: Surface, value: JsonElement, path: String, inherited: String?) {
        when (value) {
            is JsonArray -> value.forEachIndexed { index, item -> checkDynamic(surface, item, "$path/$index", inherited) }
            is JsonObject -> {
                val binding = value["@path"]
                if (binding != null) {
                    if (!binding.isString || value.size != 1) {
                        throw A2uiError.validation("A data binding is exactly {\"@path\": \"<pointer>\"}").withPath(path)
                    }
                    return
                }
                val name = value["@call"]
                if (name != null) return checkCall(surface, value, name, path, inherited)
                for ((key, item) in value) {
                    if (key.startsWith('@') && !key.startsWith("@@")) {
                        throw A2uiError.validation("Unknown directive '$key'").withPath("$path/$key")
                    }
                    checkDynamic(surface, item, "$path/$key", inherited)
                }
            }
            else -> {}
        }
    }

    private fun checkCall(surface: Surface, call: JsonObject, nameValue: JsonElement, path: String, inherited: String?) {
        fun invalid(message: String) = A2uiError.validation(message).withPath(path)
        val name = nameValue.asString ?: throw invalid("@call must be a string")
        val argsPath = "$path/args"
        val args = when (val raw = call["args"]) {
            null -> null
            is JsonObject -> raw
            else -> throw invalid("args of '$name' must be an object")
        }
        if (name.startsWith('@')) {
            if (name != "@index") throw invalid("Unknown system function '$name'")
        } else {
            if (!isIdentifier(name)) throw invalid("Function name '$name' is not a valid UAX #31 identifier")
            val explicit = when (val id = call["catalogId"]) {
                null -> null
                else -> id.asString ?: throw invalid("catalogId of call '$name' must be a string")
            }
            val catalog = envCatalog(explicit ?: inherited, surface.catalogId, "Function call '$name'")
            val def = catalog.function(name)
            if (def == null) {
                if (!config.allowUnknownElements) throw invalid("Unrecognized function '$name'")
            } else {
                val declared = def.args.field("properties") as? JsonObject
                for (required in (def.args.field("required") as? JsonArray).orEmpty()) {
                    val key = required.asString ?: ""
                    if (args == null || key !in args) {
                        throw A2uiError.validation("Function '$name' is missing argument '$key'").withPath("$argsPath/$key")
                    }
                }
                if (declared != null && args != null) {
                    for ((key, value) in args) {
                        val schema = declared[key] ?: continue
                        if (!literalMatches(schema, value)) {
                            throw A2uiError.validation("Argument '$key' of '$name' has the wrong type")
                                .withPath("$argsPath/$key")
                        }
                    }
                }
            }
            val template = args?.get("value")?.asString
            if (name == "formatString" && template != null) {
                val parts = try {
                    parseTemplate(template)
                } catch (error: A2uiError) {
                    throw A2uiError.validation(error.message).withPath(argsPath)
                }
                for (part in parts) checkTemplateCall(surface, part, catalog.id, argsPath)
            }
        }
        args?.forEach { (key, value) -> checkDynamic(surface, value, "$argsPath/$key", null) }
    }

    private fun checkTemplateCall(surface: Surface, expr: Expr, catalogId: String, path: String) {
        if (expr !is Expr.Call) return
        if (!expr.name.startsWith('@')) {
            val catalog = envCatalog(catalogId, surface.catalogId, "Function call")
            if (catalog.function(expr.name) == null && !config.allowUnknownElements) {
                throw A2uiError.validation("Unrecognized function '${expr.name}'").withPath(path)
            }
        }
        for ((_, arg) in expr.args) checkTemplateCall(surface, arg, catalogId, path)
    }

    private class Frame(val id: String, val parentId: String, val parentType: String, val inTemplate: Boolean, val level: Int)

    /**
     * Tree rules over the merged components: cycles, dangling references, root, depth, composition constraints,
     * `@index` only under list templates, orphans. [indices] maps the ids of this message to their position in it,
     * for error paths under [at].
     */
    private fun checkTree(surface: Surface, components: JsonObject, indices: Map<String, Int>, at: String) {
        val config = config
        fun pathOf(id: String): String? = indices[id]?.let { "$at/$it" }
        fun A2uiError.at(id: String): A2uiError = pathOf(id)?.let { withPath(it) } ?: this
        val edges = LinkedHashMap<String, List<Pair<String, Boolean>>>()
        val types = HashMap<String, Pair<String, ComponentDef?>>()
        for ((id, component) in components) {
            val obj = component as? JsonObject ?: continue
            val def = defFor(surface, obj)
            types[id] = (obj["component"].asString ?: "") to def
            if (def == null) continue
            val templates = referenceValues(def, component).mapNotNull { it.field("componentId").asString }.toSet()
            edges[id] = componentRefs(def, component).map { child -> child to (child in templates) }
        }
        val sortedEdges = edges.sortedByKey()
        val state = HashMap<String, Int>()
        for (start in listOf("root") + sortedEdges.keys) {
            if (start in sortedEdges) visit(start, sortedEdges, state)
        }
        for ((parent, children) in sortedEdges) {
            for ((child, _) in children) {
                if (child !in components && !config.allowDanglingReferences) {
                    throw A2uiError.integrity(
                        "Dangling reference: component '$parent' references missing component '$child'",
                    ).at(parent)
                }
            }
        }
        if ("root" !in components) {
            if (config.allowMissingRoot) return
            throw A2uiError.validation("Surface '${surface.id}' has no component with id 'root'")
        }
        val reachable = HashMap<String, Boolean>()
        val stack = mutableListOf(Frame("root", "Surface", "Surface", false, 1))
        while (stack.isNotEmpty()) {
            val frame = stack.removeAt(stack.size - 1)
            val id = frame.id
            if (frame.level > config.maxDepth) {
                throw A2uiError.recursion("Component tree is deeper than ${config.maxDepth} levels")
                    .withCode(ErrorCode.RECURSION_LIMIT_EXCEEDED)
            }
            val (name, def) = types[id] ?: continue
            val allowedParents = def?.allowedParents
            if (allowedParents != null && frame.parentType !in allowedParents) {
                throw A2uiError.validation(
                    "Component '$id' ($name) cannot be placed under parent '${frame.parentId}' (${frame.parentType}). " +
                        "Allowed parents: ${pythonList(allowedParents)}.",
                ).withCode(ErrorCode.UNALLOWED_PARENT).at(id)
            }
            val seenInTemplate = reachable[id]
            if (seenInTemplate == true || seenInTemplate == frame.inTemplate) continue
            reachable[id] = frame.inTemplate || (seenInTemplate ?: false)
            if (!frame.inTemplate && usesIndex(components.getValue(id))) {
                throw A2uiError.validation(
                    "@index function can only be evaluated inside a collection template iteration scope.",
                ).at(id)
            }
            val children = sortedEdges[id].orEmpty()
            for ((child, template) in children.asReversed()) {
                stack.add(Frame(child, id, name, frame.inTemplate || template, frame.level + 1))
            }
            for ((child, _) in children) {
                val childName = types[child]?.first ?: continue
                val allowedChildren = def?.allowedChildren
                if (allowedChildren != null && childName !in allowedChildren) {
                    val error = A2uiError.validation(
                        "Container '$id' ($name) cannot contain child '$child' ($childName). " +
                            "Allowed children: ${pythonList(allowedChildren)}.",
                    ).withCode(ErrorCode.UNALLOWED_CHILD)
                    val slot = (components[id] as? JsonObject)?.let { childSlot(it, child) }
                    val path = pathOf(id)
                    throw when {
                        path != null && slot != null -> error.withPath(path + slot)
                        path != null -> error.withPath(path)
                        else -> error
                    }
                }
            }
        }
        if (!config.allowOrphanComponents) {
            components.keys.firstOrNull { it !in reachable }?.let { orphan ->
                throw A2uiError.integrity("Component '$orphan' is not reachable from 'root'").at(orphan)
            }
        }
    }

    private fun callRendererFunction(call: AgentMessage.CallRendererFunction): FunctionOutcome {
        fun reject(message: String) = FunctionOutcome.Failure(FunctionError(ErrorCode.INVALID_FUNCTION_CALL, message))
        val obj = call.call
        val name = obj["@call"].asString ?: return reject("callFunction needs '@call'")
        val catalogId = obj["catalogId"].asString ?: return reject("callFunction needs 'catalogId'")
        var data: JsonElement = JsonObject(emptyMap())
        var surface: Surface? = null
        if (call.surfaceId != null) {
            surface = surface(call.surfaceId) ?: return reject("No active surface '${call.surfaceId}'")
            data = surface.data.root()
        }
        val catalog = catalogs[catalogId] ?: return reject("Catalog not found: $catalogId")
        if (catalog.protocolVersion != PROTOCOL_VERSION) {
            return reject(
                "Catalog '$catalogId' protocol version ${catalog.protocolVersion} does not match message protocol " +
                    "version $PROTOCOL_VERSION",
            )
        }
        AgentCallCheck(catalogs, functions, surface?.catalogId, userActivation).refusal(obj)?.let { return reject(it) }
        if (!functions.has(name)) return reject("Function '$name' is not registered on this renderer")
        val env = Env.detached(data, catalogs, functions, surface?.catalogId)
        env.agentCaller = true
        env.userActivation = userActivation
        return try {
            FunctionOutcome.Success(env.call(obj, Scope.Root, Mode.Binding, null))
        } catch (error: A2uiError) {
            val code = if (error.kind == ErrorKind.Catalog) ErrorCode.INVALID_FUNCTION_CALL else ErrorCode.EXECUTION_ERROR
            FunctionOutcome.Failure(FunctionError(code, error.message))
        }
    }

    /** An evaluation environment for [surface], wired to the agent channel and the effect queue. */
    public fun env(surface: Surface): Env =
        Env(surface.id, surface.data.root(), catalogs, functions, surface.catalogId, surface.agent, outbox, effects)

    /** The catalog definition of a stored component. */
    public fun componentDef(surface: Surface, component: JsonObject): ComponentDef? = try {
        defFor(surface, component)
    } catch (_: A2uiError) {
        null
    }

    /**
     * Resolves a component instance and reports new evaluation errors to the agent (once each until the surface
     * changes). Errors from agent functions were reported when their answer arrived.
     */
    public fun resolve(surface: Surface, id: String, scope: Scope): Resolved? {
        val component = surface.component(id) ?: return null
        val resolved = resolveComponent(env(surface), componentDef(surface, component), component, scope)
        for (error in resolved.errors) {
            if (error.functionCallId == null && surface.reported.add("$id:${error.message}")) {
                outbox.add(RendererMessage.Error(error.withSurface(surface.id).withCode(ErrorCode.EXPRESSION_ERROR)))
            }
        }
        return resolved
    }

    /** The instances [list] (a `ChildList` or id) expands to in [scope]. */
    public fun children(surface: Surface, list: JsonElement, scope: Scope): List<Pair<String, Scope>> =
        expandChildren(env(surface), list, scope)

    /** The child instances of instance [id]: every `Child`/`ChildList` it holds, expanded in [scope]. */
    public fun childInstances(surface: Surface, id: String, scope: Scope): List<Pair<String, Scope>> {
        val component = surface.components[id] as? JsonObject ?: return emptyList()
        val def = componentDef(surface, component) ?: return emptyList()
        val env = env(surface)
        return referenceValues(def, component).flatMap { expandChildren(env, it, scope) }
    }

    /**
     * Every instance reachable from `root`, depth first: `(instance key, component id, scope)`. Stops at cycles and
     * at the depth limit.
     */
    public fun instances(surface: Surface): List<Triple<String, String, Scope>> {
        val out = mutableListOf<Triple<String, String, Scope>>()
        val stack = mutableListOf(Triple("root", Scope.Root, 0))
        val path = mutableListOf<String>()
        while (stack.isNotEmpty()) {
            val (id, scope, level) = stack.removeAt(stack.size - 1)
            while (path.size > level) path.removeAt(path.size - 1)
            if (level > config.maxDepth || id in path || id !in surface.components) continue
            out.add(Triple(instanceKey(id, scope), id, scope))
            val children = childInstances(surface, id, scope)
            path.add(id)
            for ((child, childScope) in children.asReversed()) stack.add(Triple(child, childScope, level + 1))
        }
        return out
    }

    /**
     * Runs the action stored at [key] on instance [id] (a user gesture): an `event` is queued for the agent and
     * returned; a `functionCall` runs locally (its data model writes applied) or on the agent. Failures are reported.
     */
    public fun dispatchAction(surfaceId: String, id: String, key: String, scope: Scope): ActionEvent? {
        val surface = surface(surfaceId) ?: throw notFound(surfaceId)
        val component = surface.component(id) ?: throw A2uiError.validation("No component '$id'")
        val action = component[key] ?: throw A2uiError.validation("Component '$id' has no '$key'")
        return runAction(surfaceId, id, action, scope, null)
    }

    /** Runs an action value on behalf of instance [id] with optional `action.metadata` (see [dispatchAction]). */
    public fun runAction(surfaceId: String, id: String, action: JsonElement, scope: Scope, metadata: JsonElement? = null): ActionEvent? {
        val surface = surface(surfaceId) ?: throw notFound(surfaceId)
        val outcome = runCatching { env(surface).action(action, id, scope, metadata) }
        // Writes of steps that ran stay applied even when a later step fails.
        val writes = effects.filterIsInstance<Effect.Write>()
        effects.removeAll { it is Effect.Write }
        for (write in writes) {
            val target = surface(write.surfaceId) ?: throw notFound(write.surfaceId)
            try {
                target.data.set(write.path, write.value)
            } catch (error: A2uiError) {
                throw error.withSurface(write.surfaceId)
            }
            touch(target)
        }
        val event = outcome.getOrElse { error ->
            if (error !is A2uiError) throw error
            val code = if (error.code == ErrorCode.INVALID_ACTION || error.functionCallId != null) {
                error.code
            } else {
                ErrorCode.EXECUTION_ERROR
            }
            throw report(error.withSurface(surfaceId).withCode(code))
        }
        if (event != null) outbox.add(RendererMessage.Action(event))
        return event
    }

    /** Two-way binding: writes a user's input at [path] (relative to [scope]). Creates the path when missing. */
    public fun write(surfaceId: String, path: String, scope: Scope, value: JsonElement) {
        val absolute = resolvePath(scope.path, path)
        val surface = surface(surfaceId) ?: throw notFound(surfaceId)
        surface.data.set(absolute, value)
        touch(surface)
    }
}

private fun touch(surface: Surface) {
    surface.version += 1
    surface.reported.clear()
}

private fun notFound(surfaceId: String): A2uiError =
    A2uiError.integrity("Surface not found for message: $surfaceId").withSurface(surfaceId)

/** `['a', 'b']`, the reference validators' spelling. */
private fun pythonList(items: List<String>): String = items.joinToString(", ", "[", "]") { "'$it'" }

private fun depth(value: JsonElement): Int = when (value) {
    is JsonArray -> 1 + (value.maxOfOrNull { depth(it) } ?: 0)
    is JsonObject -> 1 + (value.values.maxOfOrNull { depth(it) } ?: 0)
    else -> 0
}

private fun visit(id: String, edges: Map<String, List<Pair<String, Boolean>>>, state: MutableMap<String, Int>) {
    when (state[id]) {
        1 -> throw A2uiError.recursion("Circular reference detected at component '$id'")
        null -> {}
        else -> return
    }
    state[id] = 1
    for ((child, _) in edges[id].orEmpty()) visit(child, edges, state)
    state[id] = 2
}

/** Where a parent holds [child]: `/children/2` for a list, `/child` for a single reference. */
private fun childSlot(parent: JsonObject, child: String): String? {
    for ((key, value) in parent) {
        when {
            value.isString -> if (value.asString == child && key != "id" && key != "component") return "/$key"
            value is JsonArray -> {
                val index = value.indexOfFirst { it.asString == child }
                if (index >= 0) return "/$key/$index"
            }
        }
    }
    return null
}

/** Whether a component calls `@index` anywhere outside nested template scopes. */
private fun usesIndex(value: JsonElement): Boolean = when {
    value is JsonObject -> value["@call"].asString == "@index" || value.values.any { usesIndex(it) }
    value is JsonArray -> value.any { usesIndex(it) }
    value.isString -> value.asString!!.contains("\${@index")
    else -> false
}

/** Whether a literal argument fits the declared JSON type; bindings and calls are checked when they run. */
private fun literalMatches(schema: JsonElement, value: JsonElement): Boolean {
    if (value.field("@path") != null || value.field("@call") != null) return true
    return when (schema.field("type").asString) {
        "string" -> value.isString
        "number" -> value.isNumber
        "integer" -> value.asDouble?.let { it % 1.0 == 0.0 } ?: false
        "boolean" -> value.isBoolean
        "array" -> value is JsonArray
        "object" -> value is JsonObject
        else -> true
    }
}

/** What a literal property value should have been, when it does not fit its declared type or enum. */
private fun literalMismatch(def: ComponentDef, key: String, schema: JsonElement, value: JsonElement): String? {
    if (value.field("@path") != null || value.field("@call") != null) return null
    val kind = def.dynamic[key]
    val fits = when (kind) {
        DynKind.String -> value.isString
        DynKind.Number -> value.isNumber
        DynKind.Boolean -> value.isBoolean
        DynKind.StringList -> value is JsonArray && value.all { it.isString }
        null -> literalMatches(schema, value)
    }
    if (!fits) {
        return if (kind != null) "a $kind or a binding" else "of type ${schema.field("type").asString ?: "?"}"
    }
    val allowed = schema.field("enum") as? JsonArray ?: return null
    return if (value !in allowed) "one of ${A2uiJson.encode(allowed)}" else null
}

/**
 * `callRendererFunction` may run only functions the catalog lets the agent call, and so may every call nested in its
 * arguments and every call in the templates of template functions (`formatString`). Functions that require user
 * activation run for the agent only while [userActivation] holds. A refusal of the agent (`rendererOnly`, no user
 * activation) anywhere in the call wins over an unknown catalog or function, a malformed template or an argument
 * that does not fit the function's `args` schema, which are reported next. Nested calls resolve their catalog as the
 * evaluator does: their own `catalogId`, else the surface default; template calls take their function's catalog.
 */
private class AgentCallCheck(
    private val catalogs: CatalogSet,
    private val functions: Functions,
    private val defaultCatalog: String?,
    private val userActivation: Boolean,
) {
    private var refusal: String? = null
    private var invalid: String? = null

    fun refusal(call: JsonObject): String? {
        visit(call, call["catalogId"].asString)
        return refusal ?: invalid
    }

    private fun visit(value: JsonElement, inherited: String?) {
        when (value) {
            is JsonObject -> {
                val name = value["@call"].asString
                if (name != null && !name.startsWith('@')) {
                    val catalogId = value["catalogId"].asString ?: inherited ?: defaultCatalog
                    checkCall(name, catalogId, value["args"])
                }
                // Nested calls name their own catalog or take the surface default, as the evaluator resolves them.
                for ((key, item) in value) if (key != "catalogId") visit(item, null)
            }
            is JsonArray -> for (item in value) visit(item, null)
            else -> Unit
        }
    }

    private fun checkCall(name: String, catalogId: String?, args: JsonElement?) {
        val catalog = catalogId?.let { catalogs[it] }
        val def = catalog?.function(name)
        when {
            catalogId == null -> Unit // the evaluator reports the missing catalog
            catalog == null -> invalid("Catalog not found: $catalogId")
            def == null -> invalid("Function not found: $name")
            !def.allowedCallers.agentMayCall() ->
                refuse("Function '$name' cannot be called by agent (allowedCallers is rendererOnly).")
            def.requiresUserActivation && !userActivation ->
                refuse("Function '$name' requires user activation context to execute.")
            else -> argumentMismatch(name, def.args, args)?.let(::invalid)
        }
        val template = args.field("value").asString
        if (catalog != null && functions.isTemplate(name) && template != null) {
            val parts = try {
                parseTemplate(template)
            } catch (error: A2uiError) {
                invalid(error.message)
                return
            }
            for (part in parts) visitTemplate(part, catalog.id)
        }
    }

    private fun visitTemplate(expr: Expr, catalogId: String) {
        if (expr !is Expr.Call) return
        if (!expr.name.startsWith('@')) checkCall(expr.name, catalogId, null)
        for ((_, arg) in expr.args) visitTemplate(arg, catalogId)
    }

    private fun refuse(message: String) {
        if (refusal == null) refusal = message
    }

    private fun invalid(message: String) {
        if (invalid == null) invalid = message
    }
}

/** Why literal [args] do not fit a function's `args` [schema] (required keys, top-level types), or null. */
private fun argumentMismatch(name: String, schema: JsonElement?, args: JsonElement?): String? {
    if (schema == null || args !is JsonObject) return null
    (schema.field("required") as? JsonArray)?.forEach { key ->
        val required = key.asString ?: return@forEach
        if (required !in args) return "Invalid arguments for '$name': '$required' is required"
    }
    val properties = schema.field("properties") as? JsonObject ?: return null
    for ((key, value) in args) {
        val property = properties[key] ?: continue
        if (!literalMatches(property, value)) {
            return "Invalid argument '$key' for '$name': expected ${property.field("type").asString}"
        }
    }
    return null
}

/** Aliases the Basic Catalog under another id (test fixtures that name it `"basic"`). */
public fun basicAs(id: String): Catalog = if (id == BASIC_CATALOG_ID) Catalog.basic() else Catalog.basic().withId(id)
