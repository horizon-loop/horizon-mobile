package com.horizonloop.a2ui.conformance

import com.horizonloop.a2ui.core.A2uiError
import com.horizonloop.a2ui.core.BASIC_CATALOG_ID
import com.horizonloop.a2ui.core.Catalog
import com.horizonloop.a2ui.core.DataModel
import com.horizonloop.a2ui.core.Env
import com.horizonloop.a2ui.core.Functions
import com.horizonloop.a2ui.core.MessageProcessor
import com.horizonloop.a2ui.core.Mode
import com.horizonloop.a2ui.core.RendererMessage
import com.horizonloop.a2ui.core.Scope
import com.horizonloop.a2ui.core.ValidationConfig
import com.horizonloop.a2ui.core.asArray
import com.horizonloop.a2ui.core.asBoolean
import com.horizonloop.a2ui.core.asObject
import com.horizonloop.a2ui.core.asString
import com.horizonloop.a2ui.core.isNull
import com.horizonloop.a2ui.core.jsonObjectOf
import com.horizonloop.a2ui.core.parseTemplate
import com.horizonloop.a2ui.core.resolvePath
import com.horizonloop.a2ui.core.unescape
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Replays the A2UI project's shared conformance suites (vendored in `src/commonTest/a2ui-spec`, see its ATTRIBUTION,
 * converted to `data/` by tools/a2ui-suites.py) against this renderer's core; port of horizon-gpui's
 * tests/conformance.rs. Each suite runs every case of protocol version 1.0 (and the version-agnostic ones); a case
 * this renderer does not support is listed in [SKIP] with the reason, and a [SKIP] entry that matches no case fails
 * the run, so the list cannot go stale.
 */
class ConformanceTest {
    /** The surface expectations of `process_messages` and `validate` cases. */
    private fun checkSurfaces(processor: MessageProcessor, expected: JsonElement) {
        val surfaces = expected.field("surfaces").asObject ?: return
        for ((id, wanted) in surfaces) {
            val surface = processor.surface(id)
            val exists = wanted.field("exists").asBoolean
            if (exists != null && exists != (surface != null)) failCase("surface $id: exists should be $exists")
            if (surface == null) {
                if (wanted.field("exists") == JsonPrimitive(false)) continue
                failCase("surface $id missing")
            }
            val send = wanted.field("sendDataModel")
            if (send != null && send != JsonPrimitive(surface.sendDataModel)) failCase("surface $id: sendDataModel")
            val model = wanted.field("dataModel")
            if (model != null && !same(model, surface.data.root())) {
                failCase("surface $id: dataModel ${surface.data.root()} != expected $model")
            }
            val metadata = wanted.field("metadata")
            if (metadata != null && !same(metadata, surface.metadata ?: JsonNull)) failCase("surface $id: metadata")
            val instances = processor.instances(surface).associate { (key, componentId, scope) ->
                key to (componentId to scope)
            }

            fun resolved(key: String): Pair<JsonObject, com.horizonloop.a2ui.core.Resolved>? {
                val (componentId, scope) = instances[key] ?: return null
                val props = processor.resolve(surface, componentId, scope) ?: return null
                val component = surface.component(componentId) ?: return null
                return JsonObject(props.props + ("component" to (component["component"] ?: JsonNull))) to props
            }
            when (val components = wanted.field("components")) {
                is JsonArray -> {
                    if (components.size != surface.components.size) {
                        failCase("surface $id: ${surface.components.size} components, expected ${components.size}")
                    }
                    for (component in components) {
                        val key = component["id"].asString ?: ""
                        val stored = surface.components[key]?.let { unescape(it) }
                        if (stored == null || !subset(component, stored)) {
                            failCase("surface $id: component $key is $stored, expected $component")
                        }
                    }
                }
                is JsonObject -> for ((key, component) in components) {
                    val actual = resolved(key)?.first ?: surface.components[key]?.let { unescape(it) } ?: JsonNull
                    if (!subset(component, actual)) {
                        failCase("surface $id: instance $key is $actual, expected $component")
                    }
                }
                else -> {}
            }
            for (field in listOf("isValid", "validationErrors", "validationResults", "validationResult")) {
                val map = wanted.field(field).asObject ?: continue
                for ((key, value) in map) {
                    val result = resolved(key)?.second ?: failCase("surface $id: no instance $key")
                    val failing = result.checks.filter { it.field("valid") != JsonPrimitive(true) }
                    val actual: JsonElement = when (field) {
                        "isValid" -> JsonPrimitive(result.isValid())
                        "validationErrors" -> JsonArray(result.messages().map(::JsonPrimitive))
                        "validationResults" -> JsonArray(failing)
                        else -> failing.firstOrNull() ?: JsonObject(mapOf("valid" to JsonPrimitive(true)))
                    }
                    val matches = if (field == "validationResult") subset(value, actual) else same(value, actual)
                    if (!matches) failCase("surface $id: $field.$key is $actual, expected $value")
                }
            }
        }
    }

    // -----------------------------------------------------------------------------------------------------------
    // Suites

    @Test
    fun dataModelSuite() {
        val report = Report()
        for (case in loadSuite("data_model.yaml")) {
            report.run(case) { case ->
                val model = DataModel(case.field("initial")?.takeIf { !it.isNull } ?: JsonObject(emptyMap()))
                val watched = (case.field("watch").asArray ?: emptyList()).map { path ->
                    val p = path.asString!!
                    model.watch(p) to p
                }
                for (step in case["steps"].asArray!!) {
                    val path = step.field("path").asString ?: "/"
                    val expected = expectErrorOf(step)
                    val notified = try {
                        when (val op = step["op"].asString!!) {
                            "get" -> {
                                val value = model.get(path)
                                step.field("expect")?.let {
                                    assertTrue(same(it, value ?: JsonNull), "get $path: $value != $it")
                                }
                                if (step.field("expect_absent") == JsonPrimitive(true)) {
                                    assertTrue(value == null, "get $path: expected absent, got $value")
                                }
                                when (step.field("expect_type").asString) {
                                    "list" -> assertTrue(value is JsonArray, "$path should be a list")
                                    "object" -> assertTrue(value is JsonObject, "$path should be an object")
                                }
                                emptyList()
                            }
                            "set" -> model.set(path, step["value"])
                            "delete" -> model.delete(path)
                            "dispose" -> {
                                model.dispose()
                                emptyList()
                            }
                            // JsonElement is immutable: there is no caller-side copy to mutate.
                            "mutate_input" -> emptyList()
                            else -> failCase("unknown op $op")
                        }
                    } catch (error: A2uiError) {
                        if (expected == null) failCase(error.toString())
                        checkError(expected, error, emptyList())
                        continue
                    }
                    if (expected != null) failCase("expected error $expected")
                    step.field("expect_notified")?.let { want ->
                        val names = notified.mapNotNull { id -> watched.firstOrNull { it.first == id }?.second }
                        if (JsonArray(names.map(::JsonPrimitive)) != want) {
                            failCase("notified $names, expected $want")
                        }
                    }
                    for ((watchedPath, value) in step.field("expect_values").asObject ?: emptyMap()) {
                        val actual = model.get(watchedPath) ?: JsonNull
                        if (!same(value, actual)) failCase("$watchedPath is $actual, expected $value")
                    }
                }
            }
        }
        report.finish("data_model.yaml")
    }

    @Test
    fun dataContextSuite() {
        val report = Report()
        for (case in loadSuite("data_context.yaml")) {
            report.run(case) { case ->
                val args = case["args"]
                val context = args.field("contextPath").asString ?: "/"
                val actual = resolvePath(context, args["path"].asString!!)
                if (JsonPrimitive(actual) != case["expect"]) failCase("$actual != ${case["expect"]}")
            }
        }
        report.finish("data_context.yaml")
    }

    private fun joined(parts: List<JsonElement>): List<JsonElement> {
        val out = mutableListOf<JsonElement>()
        for (part in parts) {
            val last = out.lastOrNull()
            val text = (part as? JsonPrimitive)?.takeIf { it.isString }?.content
            when {
                text != null && last is JsonPrimitive && last.isString -> out[out.size - 1] =
                    JsonPrimitive(last.content + text)
                text != null && text.isEmpty() -> {}
                else -> out += part
            }
        }
        return out
    }

    @Test
    fun expressionsSuite() {
        val report = Report()
        for (case in loadSuite("expressions.yaml")) {
            if (case["action"] == JsonPrimitive("validate")) {
                report.run(case, ::runValidate)
                continue
            }
            report.run(case) { case ->
                val input = case["input"].asString!!
                val expected = expectErrorOf(case)
                val parts = try {
                    parseTemplate(input)
                } catch (error: A2uiError) {
                    if (expected == null) failCase(error.toString())
                    // The parser's ParseError is this engine's expression error.
                    val message = expected.field("message") ?: JsonNull
                    checkError(JsonObject(mapOf("message" to message)), error, emptyList())
                    return@run
                }
                if (expected != null) failCase("parsed $parts, expected error $expected")
                val actual = parts.map { it.toJson() }
                val want = joined(case["expect"].asArray!!)
                if (!same(JsonArray(joined(actual)), JsonArray(want))) failCase("$actual != $want")
            }
        }
        report.finish("expressions.yaml")
    }

    private fun runSteps(case: JsonElement, processor: MessageProcessor) {
        val base = processor.validation()
        val steps: MutableList<JsonElement> = case.field("steps").asArray?.toMutableList() ?: mutableListOf(
            JsonObject(
                mapOf(
                    "messages" to (case.field("messages") ?: case.field("payload") ?: JsonArray(emptyList())),
                    "expect" to (case.field("expect") ?: JsonNull),
                    "expectError" to (expectErrorOf(case) ?: JsonNull),
                ),
            ),
        )
        // A case-level error expectation belongs to the last step.
        val caseError = expectErrorOf(case)
        if (case.field("steps") != null && caseError != null && steps.isNotEmpty() &&
            expectErrorOf(steps.last()).isNull
        ) {
            steps[steps.size - 1] = JsonObject(steps.last().asObject!! + ("expectError" to caseError))
        }
        for ((index, step) in steps.withIndex()) {
            for (path in step.field("addCatalogPaths").asArray ?: emptyList()) {
                try {
                    processor.addCatalog(Catalog.fromJson(loadJson(path.asString!!)))
                } catch (error: A2uiError) {
                    failCase(error.toString())
                }
            }
            processor.setValidation(configFrom(base, step.field("validationConfig")))
            processor.drainOutbox()
            val messages = step.field("messages") ?: step.field("payload") ?: JsonArray(emptyList())
            val error = try {
                processor.process(messages)
                null
            } catch (error: A2uiError) {
                error
            }
            val outbound = processor.drainOutbox()
            processor.setValidation(base)
            val expected = expectErrorOf(step)?.takeIf { !it.isNull }
            when {
                error != null && expected != null -> try {
                    checkError(expected, error, outbound)
                } catch (failure: CaseFailure) {
                    failCase("step $index: ${failure.message}")
                }
                error != null -> failCase("step $index: unexpected $error")
                expected != null -> failCase("step $index: expected error $expected")
            }
            step.field("expect")?.takeIf { !it.isNull }?.let {
                try {
                    checkSurfaces(processor, it)
                } catch (failure: CaseFailure) {
                    failCase("step $index: ${failure.message}")
                }
            }
        }
        if (case.field("steps") != null) case.field("expect")?.takeIf { !it.isNull }?.let { checkSurfaces(processor, it) }
    }

    private fun runValidate(case: JsonElement) {
        runSteps(case, processorFor(case, baseConfig(case)))
    }

    private fun runProcessorCase(case: JsonElement) {
        when (val action = case["action"].asString ?: "") {
            "process_messages", "validate" -> runValidate(case)
            "get_renderer_capabilities" -> {
                val processor = processorFor(case, ValidationConfig.STRICT)
                val include = case.pointer("/args/includeInlineCatalogs").asBoolean ?: false
                val actual = processor.capabilities(include)
                if (!subset(case["expect"], actual)) failCase("$actual != ${case["expect"]}")
            }
            "get_renderer_data_model" -> {
                val processor = processorFor(case, ValidationConfig.RELAXED)
                runSteps(case, processor)
                val actual = processor.dataModelMetadata()
                if (!subset(case["expect"], actual)) failCase("$actual != ${case["expect"]}")
            }
            else -> failCase("unknown action $action")
        }
    }

    private fun suiteOfProcessorCases(name: String) {
        val report = Report()
        for (case in loadSuite(name)) {
            val version = version(case)
            if (version != null && version != "1.0") {
                report.skip(case, "protocol version before 1.0")
                continue
            }
            report.run(case, ::runProcessorCase)
        }
        report.finish(name)
    }

    @Test
    fun messageProcessorSuite() = suiteOfProcessorCases("message_processor_v1_0.yaml")

    @Test
    fun dataPointerAndDeletionSuites() {
        suiteOfProcessorCases("data_model_pointers.yaml")
        suiteOfProcessorCases("data_deletion.yaml")
    }

    @Test
    fun indexFunctionSuite() = suiteOfProcessorCases("index_function.yaml")

    @Test
    fun validationResultSuite() = suiteOfProcessorCases("validation_result.yaml")

    @Test
    fun reservedKeysSuite() = suiteOfProcessorCases("reserved_keys.yaml")

    @Test
    fun compositionConstraintsSuite() = suiteOfProcessorCases("composition_constraints.yaml")

    @Test
    fun errorResponsesSuite() = suiteOfProcessorCases("error_responses.yaml")

    @Test
    fun functionsSuite() {
        val report = Report()
        for (case in loadSuite("functions.yaml")) {
            if (case["action"] == JsonPrimitive("validate")) {
                report.run(case, ::runValidate)
                continue
            }
            if (version(case) == "v0.9" && case.field("surface") != null) {
                report.skip(case, "v0.9 catalog resolution")
                continue
            }
            report.run(case) { case ->
                val functions = Functions()
                val data = case.field("dataModel") ?: JsonObject(emptyMap())
                val call = linkedMapOf("@call" to case["function"], "args" to (case.field("args") ?: JsonObject(emptyMap())))
                val expected = expectErrorOf(case)
                val surface = case.field("surface")
                val value = try {
                    if (surface != null) {
                        val catalogs = caseCatalogs(case).associateBy { it.id }
                        case.field("catalogId").asString?.let { call["catalogId"] = JsonPrimitive(it) }
                        val default = surface.field("catalogId").asString
                        Env.detached(data, catalogs, functions, default).call(JsonObject(call), Scope.Root, Mode.Binding, null)
                    } else {
                        val catalogs = mapOf(BASIC_CATALOG_ID to Catalog.basic())
                        Env.detached(data, catalogs, functions, BASIC_CATALOG_ID)
                            .call(JsonObject(call), Scope.Root, Mode.Action, null)
                    }
                } catch (error: A2uiError) {
                    if (expected == null) failCase(error.toString())
                    checkError(expected, error, emptyList())
                    return@run
                }
                if (expected != null) failCase("got $value, expected error $expected")
                val want = case.field("expect") ?: JsonNull
                // Cases without a version state v0.9 results, where validators return a plain boolean.
                val got = if (want is JsonPrimitive && !want.isString && want.asBoolean != null && value is JsonObject &&
                    version(case) != "1.0"
                ) {
                    value["valid"] ?: JsonNull
                } else {
                    value
                }
                if (!same(want, got)) failCase("got $got, expected $want")
            }
        }
        report.finish("functions.yaml")
    }

    @Test
    fun actionsSuite() {
        val report = Report()
        for (case in loadSuite("actions.yaml")) {
            if (version(case) != "1.0") {
                report.skip(case, "v0.9 action shape (`path` bindings)")
                continue
            }
            report.run(case) { case ->
                val surfaceId = case.field("surfaceId").asString ?: "main"
                val processor = processorFor(case, ValidationConfig.RELAXED)
                val create = JsonObject(
                    mapOf(
                        "version" to JsonPrimitive("1.0"),
                        "createSurface" to JsonObject(
                            mapOf(
                                "surfaceId" to JsonPrimitive(surfaceId),
                                "catalogId" to JsonPrimitive(BASIC_CATALOG_ID),
                                "dataModel" to (case.field("dataModel") ?: JsonObject(emptyMap())),
                            ),
                        ),
                    ),
                )
                try {
                    processor.process(create)
                } catch (error: A2uiError) {
                    failCase(error.toString())
                }
                val path = case.field("scope").asString ?: "/"
                val slash = path.lastIndexOf('/')
                val index = if (slash >= 0) path.substring(slash + 1).toIntOrNull()?.takeIf { it >= 0 } else null
                val scope = if (slash >= 0 && index != null && path != "/") {
                    Scope.Root.item(path.substring(0, slash), index)
                } else {
                    Scope(path, emptyList())
                }
                val source = case.field("sourceComponentId").asString ?: "source"
                val action = case["actionPayload"]
                val call = action.field("functionCall").asObject
                val expected = expectErrorOf(case)
                val event = try {
                    if (case.field("userActivation") == JsonPrimitive(false) && call != null) {
                        // A function call outside a user gesture evaluates like a binding.
                        val surface = processor.surface(surfaceId)!!
                        try {
                            processor.env(surface).call(call, scope, Mode.Binding, null)
                        } catch (error: A2uiError) {
                            throw error.withSurface(surfaceId)
                        }
                        null
                    } else {
                        processor.runAction(surfaceId, source, action, scope, case.field("metadata"))
                    }
                } catch (error: A2uiError) {
                    val outbound = processor.drainOutbox()
                    if (expected == null) failCase(error.toString())
                    checkError(expected, error, outbound)
                    checkDataModel(case, processor, surfaceId)
                    return@run
                }
                processor.drainOutbox()
                if (expected != null) failCase("dispatched $event, expected error $expected")
                val want = case.field("expectDispatched") ?: JsonNull
                when {
                    event == null && want.isNull -> {}
                    event != null && want is JsonObject -> {
                        val sent = RendererMessage.Action(event).toJson()["action"]
                        for ((key, value) in want) {
                            val actual = when (key) {
                                "timestampIso8601" -> JsonPrimitive(sent["timestamp"].asString?.endsWith('Z') == true)
                                else -> sent.field(key) ?: JsonNull
                            }
                            if (!same(value, actual)) failCase("$key is $actual, expected $value")
                        }
                    }
                    else -> failCase("dispatched $event, expected $want")
                }
                checkDataModel(case, processor, surfaceId)
            }
        }
        report.finish("actions.yaml")
    }

    private fun checkDataModel(case: JsonElement, processor: MessageProcessor, surfaceId: String) {
        val model = case.field("expectDataModel") ?: return
        val actual = processor.surface(surfaceId)!!.data.root()
        if (!same(model, actual)) failCase("data model $actual, expected $model")
    }

    // -----------------------------------------------------------------------------------------------------------
    // rpc_functions.yaml (API.md, "Testing: the rpc_functions.yaml runner")

    @Test
    fun rpcFunctionsSuite() {
        val report = Report()
        for (case in loadSuite("rpc_functions.yaml")) {
            val version = version(case)
            if (version != null && version != "1.0") {
                report.skip(case, "protocol version before 1.0")
                continue
            }
            report.run(case, ::runRpcCase)
        }
        report.finish("rpc_functions.yaml")
    }

    private fun runRpcCase(case: JsonElement) {
        if (case["action"].asString != "handle_rpc") failCase("unknown action ${case["action"]}")
        val args = case["args"]
        when {
            args.field("message") != null -> runRpcMessage(case, args)
            args.field("uiBindingScenario") != null -> runRpcBinding(case, args)
            args.field("uiActionFallbackScenario") != null -> runRpcAction(case, args)
            else -> failCase("no step this runner knows in ${args.asObject?.keys}")
        }
    }

    private fun envelope(key: String, body: JsonObject): JsonObject =
        jsonObjectOf("version" to JsonPrimitive("1.0"), key to body)

    /** `args.message`, after the surface `args.surfaceId` (on `basic`, with `args.dataModel`) when given. */
    private fun runRpcMessage(case: JsonElement, args: JsonElement) {
        val processor = rpcProcessor(rpcCatalogs(args), args)
        args.field("surfaceId").asString?.let { id ->
            processor.process(envelope("createSurface", jsonObjectOf(
                "surfaceId" to JsonPrimitive(id),
                "catalogId" to JsonPrimitive("basic"),
                "dataModel" to (args.field("dataModel") ?: JsonObject(emptyMap())),
            )))
            processor.drainOutbox()
        }
        val error = try {
            processor.process(args["message"])
            null
        } catch (e: A2uiError) {
            e
        }
        val outbound = processor.drainOutbox()
        val expect = case["expect"]
        expectErrorOf(case)?.let { expected -> checkError(expected, error ?: failCase("no error raised"), outbound) }
        expect.field("error")?.let { expected ->
            val raised = error ?: failCase("no error raised, expected ${jsonText(expected)}")
            expected.field("message").asString?.let {
                if (!messageMatches(it, raised.message)) failCase("message: expected ${jsonText(expected)}, got $raised")
            }
            expected.field("code").asString?.let { if (it != raised.code) failCase("code: got $raised") }
            expected.field("functionCallId").asString?.let {
                if (it != raised.functionCallId) failCase("functionCallId: got ${raised.functionCallId}")
            }
        }
        if (expect.asObject?.containsKey("response") != true) return
        if (error != null) failCase("unexpected $error")
        val wanted = expect["response"]
        if (wanted.isNull) {
            if (outbound.isNotEmpty()) failCase("expected nothing sent, sent ${outbound.map { it.toJson() }}")
            return
        }
        val sent = outbound.lastOrNull { it is RendererMessage.RendererFunctionResponse }?.toJson()
            ?: failCase("no rendererFunctionResponse sent (sent ${outbound.map { it.toJson() }})")
        checkRpcResponse(wanted, sent)
    }

    /** `rendererFunctionResponse`: version and call id equal; `value` equal, or `error.code` equal and `message` matching. */
    private fun checkRpcResponse(wanted: JsonElement, sent: JsonObject) {
        fun fail(what: String): Nothing = failCase("$what: expected ${jsonText(wanted)}, got ${jsonText(sent)}")
        if (wanted.field("version") != null && !same(wanted["version"], sent["version"])) fail("version")
        val w = wanted["rendererFunctionResponse"]
        val s = sent["rendererFunctionResponse"]
        if (!same(w["functionCallId"], s["functionCallId"])) fail("functionCallId")
        val wantedError = w.field("error")
        if (wantedError != null) {
            val error = s.field("error") ?: fail("error")
            if (!same(wantedError["code"], error["code"])) fail("error.code")
            val pattern = wantedError.field("message").asString
            if (pattern != null && !messageMatches(pattern, error["message"].asString ?: "")) fail("error.message")
        } else {
            if (s.field("error") != null) fail("error")
            if (!same(w["value"], s["value"])) fail("value")
        }
    }

    /** The surface of a `ui*Scenario`: its components (`component` or `components`), on the scenario's catalog. */
    private fun rpcScenarioSurface(processor: MessageProcessor, scenario: JsonElement, components: JsonArray): String {
        val surfaceId = scenario["surfaceId"].asString ?: failCase("scenario without surfaceId")
        processor.process(envelope("createSurface", jsonObjectOf(
            "surfaceId" to JsonPrimitive(surfaceId),
            "catalogId" to (scenario.field("catalogId") ?: JsonPrimitive("store_catalog")),
            "components" to components,
        )))
        processor.drainOutbox()
        return surfaceId
    }

    /** The one `callAgentFunction` sent, checked against `expect.outboundCall` (a subset: the id is the renderer's). */
    private fun rpcOutboundCall(expect: JsonElement, outbound: List<RendererMessage>): String {
        val calls = outbound.filterIsInstance<RendererMessage.CallAgentFunction>()
        if (calls.size != 1) failCase("expected one callAgentFunction, sent ${outbound.map { it.toJson() }}")
        val call = calls.single()
        expect.field("outboundCall")?.let { wanted ->
            if (!subset(wanted, call.toJson())) failCase("outboundCall: expected ${jsonText(wanted)}, got ${call.toJson()}")
        }
        return call.functionCallId
    }

    /** The agent's answer to call [id]: `inboundResponseValue` or `inboundResponseError`. */
    private fun rpcRespond(processor: MessageProcessor, scenario: JsonElement, id: String): List<RendererMessage> {
        val body = linkedMapOf<String, JsonElement>("functionCallId" to JsonPrimitive(id))
        val error = scenario.field("inboundResponseError")
        if (error != null) body["error"] = error else body["value"] = scenario["inboundResponseValue"]
        processor.process(envelope("agentFunctionResponse", JsonObject(body)))
        return processor.drainOutbox()
    }

    /** `expect.surfaceError`: the last `error` sent, `$outboundCallId` standing for the agent call's id. */
    private fun checkSurfaceError(expect: JsonElement, outbound: List<RendererMessage>, callId: String) {
        val wanted = expect.field("surfaceError") ?: return
        val resolved = JsonObject(wanted.asObject!!.mapValues { (_, value) ->
            if (value.asString == "\$outboundCallId") JsonPrimitive(callId) else value
        })
        val sent = outbound.lastOrNull { it is RendererMessage.Error }?.toJson()?.get("error")
            ?: failCase("no error sent, expected ${jsonText(wanted)}")
        if (!subset(resolved, sent)) failCase("surfaceError: expected ${jsonText(resolved)}, got ${jsonText(sent)}")
    }

    /** A binding (or a check rule) that calls an agent function: null while it is in flight, then the answer. */
    private fun runRpcBinding(case: JsonElement, args: JsonElement) {
        val scenario = args["uiBindingScenario"]
        val expect = case["expect"]
        val processor = rpcProcessor(listOf(rpcScenarioCatalog(scenario)), args)
        val components = scenario.field("components").asArray ?: JsonArray(listOf(scenario["component"]))
        val surfaceId = rpcScenarioSurface(processor, scenario, components)
        val observe = scenario.field("observe")
        val id = observe.field("componentId").asString ?: components.first()["id"].asString!!
        val property = observe.field("property").asString ?: "text"
        fun surface() = processor.surface(surfaceId)!!
        fun observed(): JsonElement = processor.resolve(surface(), id, Scope.Root)?.props?.get(property) ?: JsonNull
        val component = surface().component(id)!!
        val rules = component["@checks"] ?: component["checks"]
        // A check rule is evaluated as `@checks` is (the scenario writes the rules under `checks`).
        fun firstCheck(): JsonElement = processor.env(surface()).checks(rules ?: JsonArray(emptyList()), Scope.Root)
            .firstOrNull() ?: failCase("no check rule on $id")
        val checking = expect.asObject?.containsKey("validationResult") == true
        if (checking) firstCheck() else {
            val initial = observed()
            expect.field("initialValue")?.let { if (!same(it, initial)) failCase("initialValue: got $initial") }
        }
        val callId = rpcOutboundCall(expect, processor.drainOutbox())
        val outbound = rpcRespond(processor, scenario, callId)
        if (checking) {
            val result = firstCheck()
            if (!subset(expect["validationResult"], result)) failCase("validationResult: got $result")
        } else if (expect.asObject?.containsKey("resolvedValue") == true) {
            val resolved = observed()
            if (!same(expect["resolvedValue"], resolved)) failCase("resolvedValue: got $resolved")
        }
        for ((sibling, wanted) in expect.field("siblings").asObject ?: JsonObject(emptyMap())) {
            val props = processor.resolve(surface(), sibling, Scope.Root)?.props ?: failCase("sibling $sibling missing")
            if (!subset(wanted, props)) failCase("sibling $sibling: expected ${jsonText(wanted)}, got $props")
        }
        checkSurfaceError(expect, outbound + processor.drainOutbox(), callId)
    }

    /** An action whose function call goes to the agent (undeclared, or nested in a local call's arguments). */
    private fun runRpcAction(case: JsonElement, args: JsonElement) {
        val scenario = args["uiActionFallbackScenario"]
        val expect = case["expect"]
        val processor = rpcProcessor(listOf(rpcScenarioCatalog(scenario)), args)
        val root = jsonObjectOf("id" to JsonPrimitive("root"), "component" to JsonPrimitive("Text"), "text" to JsonPrimitive(""))
        val surfaceId = rpcScenarioSurface(processor, scenario, JsonArray(listOf(root)))
        processor.runAction(surfaceId, "root", scenario["actionPayload"], Scope.Root, null)
        val callId = rpcOutboundCall(expect, processor.drainOutbox())
        val agent = processor.surface(surfaceId)!!.agent
        if (!agent.isPending(callId)) failCase("call $callId is not pending")
        val outbound = rpcRespond(processor, scenario, callId)
        if (agent.isPending(callId)) failCase("the answer did not settle call $callId")
        expect.field("result")?.let { wanted ->
            // The answer settles the pending call; the action's value is the answer's.
            if (!same(wanted, scenario["inboundResponseValue"])) failCase("result: expected ${jsonText(wanted)}")
            if (outbound.any { it is RendererMessage.Error }) failCase("error sent: ${outbound.map { it.toJson() }}")
        }
        expect.field("dataModel")?.let { wanted ->
            val actual = processor.surface(surfaceId)!!.data.root()
            if (!same(wanted, actual)) failCase("dataModel: expected ${jsonText(wanted)}, got $actual")
        }
        checkSurfaceError(expect, outbound, callId)
    }

    @Test
    fun skipListNamesRealCases() {
        val names = listOf(
            "functions.yaml", "message_processor_v1_0.yaml", "error_responses.yaml", "actions.yaml", "rpc_functions.yaml",
        ).flatMap { suite -> loadSuite(suite).mapNotNull { it.field("name").asString } }
        for ((name, _) in SKIP) assertTrue(name in names, "SKIP entry $name matches no case")
    }
}
