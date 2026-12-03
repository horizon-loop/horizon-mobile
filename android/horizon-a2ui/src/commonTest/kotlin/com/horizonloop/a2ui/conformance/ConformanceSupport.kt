package com.horizonloop.a2ui.conformance

import com.horizonloop.a2ui.conformance.data.Files
import com.horizonloop.a2ui.conformance.data.Suites
import com.horizonloop.a2ui.core.A2uiError
import com.horizonloop.a2ui.core.A2uiJson
import com.horizonloop.a2ui.core.Catalog
import com.horizonloop.a2ui.core.ErrorKind
import com.horizonloop.a2ui.core.MessageProcessor
import com.horizonloop.a2ui.core.RendererMessage
import com.horizonloop.a2ui.core.SubsetRegex
import com.horizonloop.a2ui.core.ValidationConfig
import com.horizonloop.a2ui.core.asArray
import com.horizonloop.a2ui.core.asBoolean
import com.horizonloop.a2ui.core.asDouble
import com.horizonloop.a2ui.core.asObject
import com.horizonloop.a2ui.core.asString
import com.horizonloop.a2ui.core.isNull
import com.horizonloop.a2ui.core.jsonEquals
import com.horizonloop.a2ui.core.jsonNumber
import com.horizonloop.a2ui.core.jsonObjectOf
import com.horizonloop.a2ui.core.toText
import com.horizonloop.a2ui.core.lookup
import com.horizonloop.a2ui.core.pathSegments
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.assertTrue
import kotlin.test.fail

// Port of horizon-gpui's tests/conformance.rs helpers: the suites and files come from the generated `data` objects
// (tools/a2ui-suites.py) instead of the file system.

internal fun loadSuite(name: String): List<JsonElement> {
    val text = Suites.byName[name] ?: fail("suite file $name")
    val cases = A2uiJson.parse(text).asArray ?: fail("suite is a list")
    assertTrue(cases.isNotEmpty(), "$name has no cases")
    return cases
}

internal fun loadJson(relative: String): JsonElement =
    A2uiJson.parse(Files.byName[relative] ?: fail("missing fixture $relative"))

/** Cases this renderer does not run, with the reason. */
internal val SKIP: List<Pair<String, String>> = listOf(
    // functions.yaml
    "test_function_invalid_argument_schema_error" to "argument values are not validated against full JSON Schema",
    "test_evaluate_function_v10_catalog_of_other_protocol_version_errors" to "needs a v0.9 catalog build path",
    // message_processor_v1_0.yaml
    "test_v091_version_string_compatibility" to "this renderer speaks protocol 1.0 only",
    "test_v10_get_renderer_data_model_excludes_surface_without_default_from_v09" to "this renderer speaks 1.0 only",
    "test_v10_get_renderer_data_model_filters_by_surface_protocol_version" to "this renderer speaks 1.0 only",
    "test_v10_update_components_mismatched_catalog_protocol_version_error" to "v0.9 catalogs are not loaded",
    "test_v10_inline_catalog_id_and_metadata_standard_only_beside_inline_id" to "inline catalogs declaring `id`",
    "test_v10_component_catalog_override" to "stub catalogs that declare no components",
    "test_v10_at_prefixed_envelope_coexists_with_custom_component_properties" to "legacy envelope routing",
    "test_v10_legacy_catalog_id_routes_by_default_catalog_schema" to "legacy unprefixed catalogId routing",
    "test_v10_legacy_catalog_id_routes_when_target_declares_non_string_catalog_id" to "legacy catalogId routing",
    "test_v10_custom_envelope_properties_declared_in_combiner_branches" to "catalog combiner branches are not merged",
    // rpc_functions.yaml: an SDK's programmatic agent-call client. This renderer calls agent functions only from
    // bindings, checks and actions (the test_rpc_ui_* cases), with call ids it makes itself and no timeouts.
    "test_rpc_call_agent_function_dispatch" to PROGRAMMATIC_CLIENT,
    "test_rpc_agent_function_response_correlates_pending_call" to PROGRAMMATIC_CLIENT,
    "test_rpc_call_agent_function_timeout_handling" to PROGRAMMATIC_CLIENT,
    "test_rpc_call_agent_function_duplicate_call_id_error" to PROGRAMMATIC_CLIENT,
    "test_rpc_call_agent_function_cancelled" to PROGRAMMATIC_CLIENT,
    "test_rpc_call_agent_function_disposed" to PROGRAMMATIC_CLIENT,
    "test_rpc_call_agent_function_no_listener" to PROGRAMMATIC_CLIENT,
    "test_rpc_call_agent_function_late_response_after_timeout_ignored" to PROGRAMMATIC_CLIENT,
    "test_rpc_call_agent_function_late_response_after_dispose_ignored" to PROGRAMMATIC_CLIENT,
)

private const val PROGRAMMATIC_CLIENT: String =
    "a programmatic callAgentFunction client (caller-chosen call ids, timeouts, cancel/dispose, listener checks)"

/** A failed expectation inside a case (Rust's `Err(String)`). */
internal class CaseFailure(message: String) : Exception(message)

internal fun failCase(message: String): Nothing = throw CaseFailure(message)

internal class Report {
    var passed = 0
    val skipped = mutableListOf<String>()
    val failed = mutableListOf<String>()

    fun run(case: JsonElement, run: (JsonElement) -> Unit) {
        val name = case.field("name").asString ?: "?"
        val skip = SKIP.firstOrNull { it.first == name }
        if (skip != null) {
            skipped += "$name: ${skip.second}"
            return
        }
        try {
            run(case)
            passed += 1
        } catch (failure: CaseFailure) {
            failed += "$name: ${failure.message}"
        } catch (error: A2uiError) {
            failed += "$name: unexpected $error"
        } catch (panic: Throwable) {
            failed += "$name: panicked ($panic)"
        }
    }

    fun skip(case: JsonElement, reason: String) {
        skipped += "${case.field("name").asString ?: "?"}: $reason"
    }

    fun finish(suite: String) {
        println("$suite: $passed passed, ${skipped.size} skipped, ${failed.size} failed")
        for (skipped in skipped) println("  skipped $skipped")
        assertTrue(failed.isEmpty(), "$suite failures:\n${failed.joinToString("\n")}")
    }
}

// ---------------------------------------------------------------------------------------------------------------
// JSON access (serde_json's `value["key"]`, `get`, `pointer`)

internal fun JsonElement?.field(key: String): JsonElement? = (this as? JsonObject)?.get(key)

internal operator fun JsonElement?.get(key: String): JsonElement = field(key) ?: JsonNull

internal fun JsonElement?.pointer(pointer: String): JsonElement? =
    pointer.split('/').drop(1).fold(this) { value, key -> value.field(key) }

internal fun jsonText(value: JsonElement?): String = value?.toString() ?: "null"

internal fun version(case: JsonElement): String? =
    (case.field("protocolVersion") ?: case.pointer("/catalog/protocolVersion")).asString

/** JSON equality where numbers compare by value (`1` == `1.0`). */
internal fun same(a: JsonElement?, b: JsonElement?): Boolean = jsonEquals(a ?: JsonNull, b ?: JsonNull)

/** `expected` holds a subset of `actual`'s keys (recursively for objects); `null` matches an absent key. */
internal fun subset(expected: JsonElement, actual: JsonElement): Boolean =
    if (expected is JsonObject && actual is JsonObject) {
        expected.all { (key, value) ->
            val got = actual[key]
            if (got != null) subset(value, got) else value.isNull
        }
    } else {
        same(expected, actual)
    }

internal fun messageMatches(pattern: String, message: String): Boolean =
    pattern in message || runCatching { SubsetRegex(pattern).isMatch(message) }.getOrDefault(false)

internal fun categoryMatches(category: String, kind: ErrorKind): Boolean = when (category) {
    "ValidationError" -> kind == ErrorKind.Validation || kind == ErrorKind.Integrity || kind == ErrorKind.Recursion
    "IntegrityError" -> kind == ErrorKind.Integrity || kind == ErrorKind.Recursion
    "RecursionError" -> kind == ErrorKind.Recursion
    "CatalogError" -> kind == ErrorKind.Catalog
    "DataError" -> kind == ErrorKind.Data
    "ExpressionError" -> kind == ErrorKind.Expression
    "ParseError" -> kind == ErrorKind.Parse
    else -> false
}

private fun describe(error: A2uiError): String =
    "A2uiError(kind=${error.kind}, code=${error.code}, message=${error.message}, surfaceId=${error.surfaceId}, " +
        "path=${error.path}, functionCallId=${error.functionCallId})"

/** Checks an `expectError` block against an error and the error messages the processor queued. */
internal fun checkError(expected: JsonElement, error: A2uiError, outbound: List<RendererMessage>) {
    fun fail(what: String): Nothing = failCase("$what: expected ${jsonText(expected)}, got ${describe(error)}")
    expected.field("category").asString?.let { if (!categoryMatches(it, error.kind)) fail("category") }
    expected.field("message").asString?.let { if (!messageMatches(it, error.message)) fail("message") }
    expected.field("code").asString?.let { if (it != error.code) fail("code") }
    for (key in listOf("surfaceId", "path", "functionCallId")) {
        val actual = when (key) {
            "surfaceId" -> error.surfaceId
            "path" -> error.path
            else -> error.functionCallId
        }
        val value = expected.field(key).asString
        if (value != null && actual != value) fail(key)
    }
    val rendererError = expected.field("rendererError") ?: return
    val sent = outbound.lastOrNull { it is RendererMessage.Error }?.toJson() ?: fail("no renderer error sent")
    val wanted = rendererError["error"]
    val got = sent["error"]
    for (key in listOf("code", "surfaceId", "functionCallId", "path")) {
        val value = wanted.field(key)
        if (value != null && got.field(key) != value) {
            failCase("rendererError.$key: expected ${jsonText(rendererError)}, got ${jsonText(sent)}")
        }
    }
    val message = wanted.field("message").asString
    if (message != null && !messageMatches(message, got.field("message").asString ?: "")) {
        failCase("rendererError.message: expected ${jsonText(rendererError)}, got ${jsonText(sent)}")
    }
}

internal fun expectErrorOf(value: JsonElement): JsonElement? = value.field("expectError") ?: value.field("expect_error")

// ---------------------------------------------------------------------------------------------------------------
// Catalogs and processors

/** A catalog from a case. Inline documents without a version take the case's (1.0); files keep the A2UI default. */
internal fun loadCatalog(document: JsonElement, inline: Boolean): Catalog? {
    val obj = document.asObject ?: return null
    if (obj["catalogId"] != null && obj.size == 2 && obj.containsKey("protocolVersion")) {
        val version = obj["protocolVersion"].asString ?: "1.0"
        return Catalog.stub(obj["catalogId"].asString ?: return null, version)
    }
    val doc = if (inline && obj["protocolVersion"] == null) {
        JsonObject(obj + ("protocolVersion" to JsonPrimitive("1.0")))
    } else {
        obj
    }
    return try {
        Catalog.fromJson(doc)
    } catch (_: A2uiError) {
        null
    }
}

internal fun caseCatalogs(case: JsonElement): List<Catalog> {
    val catalogs = mutableListOf<Catalog>()
    val paths = (case.field("catalogPaths").asArray ?: emptyList()) + listOfNotNull(case.field("catalogPath"))
    for (path in paths) {
        val p = path.asString ?: ""
        if (p == "catalogs/basic/v1/catalog.json") {
            catalogs += Catalog.basic()
        } else {
            loadCatalog(loadJson(p), false)?.let { catalogs += it }
        }
    }
    for (document in case.field("catalogs").asArray ?: emptyList()) {
        loadCatalog(document, true)?.let { catalogs += it }
    }
    val catalog = case.field("catalog")
    if (catalog != null) {
        val schema = catalog.field("catalogSchema")
        if (schema != null) {
            loadCatalog(schema, true)?.let { catalogs += it }
        } else if (catalog.field("catalogId") != null) {
            loadCatalog(catalog, true)?.let { catalogs += it }
        }
    }
    return catalogs
}

/** Every catalog id the messages of a case name. */
internal fun namedCatalogIds(value: JsonElement?, out: MutableList<String>) {
    when (value) {
        is JsonObject -> for ((key, item) in value) {
            if (key == "catalogId" || key == "@catalogId") item.asString?.let { out += it }
            namedCatalogIds(item, out)
        }
        is JsonArray -> value.forEach { namedCatalogIds(it, out) }
        else -> {}
    }
}

internal fun expectsCatalogError(case: JsonElement): Boolean {
    val text = case.toString()
    return "CatalogError" in text || "CATALOG_NOT_FOUND" in text
}

/** The Basic Catalog plus the two local test functions `actions.yaml` calls. */
internal fun basicWithTestFunctions(): Catalog {
    val document = Catalog.basic().document.asObject!!
    val functions = document["functions"].asObject!!.toMutableMap()
    for (name in listOf("incrementCounter", "failingAction")) {
        functions[name] = A2uiJson.parse(
            """{"type":"object","returnType":"void","properties":{"@call":{"const":"$name"}}}""",
        )
    }
    return Catalog.fromJson(JsonObject(document + ("functions" to JsonObject(functions))))
}

/**
 * The case's catalogs; ids the messages name that no catalog defines become aliases of the Basic Catalog (the
 * reference harnesses do the same), unless the case is about a missing catalog.
 */
internal fun processorFor(case: JsonElement, config: ValidationConfig): MessageProcessor {
    val catalogs = caseCatalogs(case)
    val processor = MessageProcessor(emptyList()).withValidation(config)
    if (catalogs.isEmpty()) processor.addCatalog(basicWithTestFunctions())
    for (catalog in catalogs) {
        try {
            processor.addCatalog(catalog)
        } catch (_: A2uiError) {
        }
    }
    if (!expectsCatalogError(case)) {
        val ids = mutableListOf<String>()
        namedCatalogIds(case.field("steps"), ids)
        namedCatalogIds(case.field("messages"), ids)
        namedCatalogIds(case.field("payload"), ids)
        for (id in ids) {
            if (!processor.catalogs().containsKey(id)) processor.addCatalog(Catalog.basic().withId(id))
        }
    }
    val functions = processor.functions()
    functions.register("incrementCounter") { args, context ->
        val path = args["path"].asString ?: "/count"
        val current = lookup(context.data, pathSegments(path)).asDouble ?: 0.0
        context.write(path, jsonNumber(current + (args["step"].asDouble ?: 1.0)))
        JsonNull
    }
    functions.register("failingAction") { _, _ -> throw A2uiError.execution("failingAction always fails") }
    return processor
}

internal fun configFrom(base: ValidationConfig, overrides: JsonElement?): ValidationConfig {
    if (overrides == null) return base
    fun flag(key: String) = overrides.field(key).asBoolean ?: false
    return ValidationConfig.STRICT.copy(
        allowOrphanComponents = flag("allowOrphanComponents"),
        allowDanglingReferences = flag("allowDanglingReferences"),
        allowMissingRoot = flag("allowMissingRoot"),
        allowUnknownElements = flag("allowUnknownElements"),
    )
}

internal fun baseConfig(case: JsonElement): ValidationConfig {
    val base = if (case.field("strictMode") == JsonPrimitive(false)) ValidationConfig.RELAXED else ValidationConfig.STRICT
    return configFrom(base, case.field("validationConfig"))
}

// ---------------------------------------------------------------------------------------------------------------
// rpc_functions.yaml (`action: handle_rpc`). The suite names functions its reference harness provides; this one
// provides them as below (API.md, "Testing: the rpc_functions.yaml runner", documents the steps).

/** The harness's catalogs: functions without a `catalogId` in `functionMetadata` are declared in each. */
internal val RPC_DEFAULT_CATALOGS: List<String> = listOf("basic", "media_catalog", "system_catalog", "store_catalog")

/** The harness's renderer functions (each runs only where a catalog of the case declares it). */
internal val RPC_FUNCTIONS: Map<String, (JsonObject) -> JsonElement> = mapOf(
    "playMedia" to { _ -> A2uiJson.parse("""{"playing":true,"timestamp":0}""") },
    "openExternalUrl" to { _ -> A2uiJson.parse("""{"opened":true}""") },
    "failingFunction" to { _ -> throw A2uiError.execution("An error occurred during function execution.") },
    "syncState" to { _ -> JsonNull },
    "internalStateReset" to { _ -> JsonNull },
    "echoArgs" to { args -> args },
    "tagValue" to { args -> JsonPrimitive("tagged:" + toText(args["value"])) },
    "agentSecret" to { _ -> JsonPrimitive("AGENT_OK") },
    "secretRendererOnly" to { _ -> JsonPrimitive("SECRET") },
    "calculateTax" to { args -> jsonNumber((args["amount"].asDouble ?: 0.0) * 0.2) },
)

/** Template functions (formatted like `formatString`). */
internal val RPC_TEMPLATE_FUNCTIONS: List<String> = listOf("renderTemplate")

private fun rpcFunctionSchema(name: String, metadata: JsonElement): JsonObject {
    val schema = linkedMapOf<String, JsonElement>("type" to JsonPrimitive("object"))
    metadata.field("returnType")?.let { schema["returnType"] = it }
    metadata.field("allowedCallers")?.let { schema["allowedCallers"] = it }
    metadata.field("requiresUserActivation")?.let { schema["requiresUserActivation"] = it }
    val properties = linkedMapOf<String, JsonElement>("@call" to jsonObjectOf("const" to JsonPrimitive(name)))
    metadata.field("parameters")?.let { properties["args"] = it }
    schema["properties"] = JsonObject(properties)
    return JsonObject(schema)
}

/**
 * The catalogs of a `callRendererFunction` case: [RPC_DEFAULT_CATALOGS], each metadata function's own `catalogId`
 * and `args.catalogId` (at `args.catalogVersion`), declaring the `functionMetadata` functions: one with a
 * `catalogId` there, the others in every default catalog and in `args.catalogId`.
 */
internal fun rpcCatalogs(args: JsonElement): List<Catalog> {
    val metadata = args.field("functionMetadata").asObject ?: JsonObject(emptyMap())
    val extra = args.field("catalogId").asString
    val ids = LinkedHashMap<String, String>() // id -> protocol version
    for (id in RPC_DEFAULT_CATALOGS) ids[id] = "1.0"
    if (extra != null) ids[extra] = args.field("catalogVersion").asString ?: "1.0"
    for ((_, entry) in metadata) entry.field("catalogId").asString?.let { ids.getOrPut(it) { "1.0" } }
    return ids.map { (id, version) ->
        val functions = LinkedHashMap<String, JsonElement>()
        for ((name, entry) in metadata) {
            val own = entry.field("catalogId").asString
            if (own == id || (own == null && (id in RPC_DEFAULT_CATALOGS || id == extra))) {
                functions[name] = rpcFunctionSchema(name, entry)
            }
        }
        Catalog.fromJson(jsonObjectOf(
            "catalogId" to JsonPrimitive(id),
            "protocolVersion" to JsonPrimitive(version),
            "components" to JsonObject(emptyMap()),
            "functions" to JsonObject(functions),
        ))
    }
}

/**
 * The catalog of a `uiBindingScenario` / `uiActionFallbackScenario`: the Basic Catalog under the scenario's
 * `catalogId`, plus its `localFunctions` (declared, run here; an `effect.setData` writes `value` at `path`).
 */
internal fun rpcScenarioCatalog(scenario: JsonElement): Catalog {
    val id = scenario.field("catalogId").asString ?: "store_catalog"
    val document = Catalog.basic().document.asObject!!
    val functions = document["functions"].asObject!!.toMutableMap()
    for ((name, local) in scenario.field("localFunctions").asObject ?: JsonObject(emptyMap())) {
        functions[name] = rpcFunctionSchema(name, jsonObjectOf(
            "returnType" to (local.field("returnType") ?: JsonPrimitive("any")),
            "allowedCallers" to JsonPrimitive("rendererOrAgent"),
        ))
    }
    val renamed = document + ("catalogId" to JsonPrimitive(id)) + ("functions" to JsonObject(functions))
    return Catalog.fromJson(JsonObject(renamed))
}

/** A processor for an rpc case: relaxed validation, the harness's functions and templates, the user activation. */
internal fun rpcProcessor(catalogs: List<Catalog>, args: JsonElement): MessageProcessor {
    val processor = MessageProcessor(catalogs).withValidation(ValidationConfig.RELAXED)
    processor.userActivation = args.field("userActivationPresent").asBoolean ?: false
    val functions = processor.functions()
    for ((name, function) in RPC_FUNCTIONS) functions.register(name) { callArgs, _ -> function(callArgs) }
    for (name in RPC_TEMPLATE_FUNCTIONS) functions.registerTemplate(name)
    val scenario = args.field("uiActionFallbackScenario")
    for ((name, local) in scenario.field("localFunctions").asObject ?: JsonObject(emptyMap())) {
        functions.register(name) { _, context ->
            val set = local.field("effect").field("setData")
            if (set != null) context.write(set.field("path").asString ?: "/", set.field("value") ?: JsonNull)
            JsonPrimitive(true)
        }
    }
    return processor
}
