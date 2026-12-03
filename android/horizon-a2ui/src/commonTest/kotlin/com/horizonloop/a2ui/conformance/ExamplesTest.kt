package com.horizonloop.a2ui.conformance

import com.horizonloop.a2ui.conformance.data.Examples
import com.horizonloop.a2ui.core.A2uiError
import com.horizonloop.a2ui.core.A2uiJson
import com.horizonloop.a2ui.core.MessageProcessor
import com.horizonloop.a2ui.core.RendererMessage
import com.horizonloop.a2ui.core.ValidationConfig
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Replays the A2UI Basic Catalog's example message streams and the specification's contact form stream (vendored in
 * `src/commonTest/a2ui-spec`, see its ATTRIBUTION): every message validates strictly, and every instance of every
 * surface resolves without evaluation errors. Port of horizon-gpui's tests/examples.rs.
 */
class ExamplesTest {
    /** The instance count, or the failure. */
    private fun replay(name: String, messages: JsonElement): Result<Int> {
        // The incremental examples stream components before their parents arrive: completeness is checked at the end.
        val progressive = ValidationConfig.STRICT.copy(
            allowOrphanComponents = true,
            allowDanglingReferences = true,
            allowMissingRoot = true,
        )
        val config = if ("incremental" in name) progressive else ValidationConfig.STRICT
        val processor = MessageProcessor().withValidation(config)
        try {
            processor.process(messages)
        } catch (error: A2uiError) {
            return Result.failure(AssertionError("$name: $error at ${error.path}"))
        }
        var instances = 0
        for (surface in processor.surfaces()) {
            for ((key, id, scope) in processor.instances(surface)) {
                val resolved = processor.resolve(surface, id, scope)
                    ?: return Result.failure(AssertionError("$name: $key missing"))
                resolved.errors.firstOrNull()?.let { return Result.failure(AssertionError("$name: $key: $it")) }
                instances += 1
            }
        }
        processor.drainOutbox().firstOrNull { it is RendererMessage.Error }?.let {
            return Result.failure(AssertionError("$name: reported $it"))
        }
        return Result.success(instances)
    }

    @Test
    fun basicCatalogExamplesReplay() {
        val entries = Examples.byName.filterKeys { it.endsWith(".json") }.entries.sortedBy { it.key }
        assertTrue(entries.size >= 40, "examples missing")
        val failures = mutableListOf<String>()
        for ((name, text) in entries) {
            val example = A2uiJson.parse(text)
            replay(name, example["messages"]).fold(
                onSuccess = { assertTrue(it > 0, "$name rendered nothing") },
                onFailure = { failures += it.message ?: name },
            )
        }
        println("examples: ${entries.size - failures.size} passed, ${failures.size} failed")
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    @Test
    fun specificationContactFormStreamReplays() {
        val text = Examples.byName.getValue("contact_form_example.jsonl")
        val processor = MessageProcessor().withValidation(ValidationConfig.STRICT)
        val lines = text.lines().filter { it.isNotBlank() }
        // All but the last line build the form; the last deletes it.
        for (line in lines.dropLast(1)) assertTrue(processor.processStr(line).isEmpty(), line)
        val surface = assertNotNull(processor.surface("contact_form_1"), "surface created")
        assertEquals(JsonPrimitive("John"), surface.data.get("/contact/firstName"))
        val instances = processor.instances(surface)
        assertTrue(instances.any { it.first == "submit_button" })
        for ((_, id, scope) in instances) {
            assertTrue(processor.resolve(surface, id, scope)!!.errors.isEmpty(), id)
        }
        assertTrue(processor.processStr(lines.last()).isEmpty())
        assertNull(processor.surface("contact_form_1"))
    }
}
