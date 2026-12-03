package com.horizonloop.a2ui.conformance

import com.horizonloop.a2ui.conformance.data.Fixtures
import com.horizonloop.a2ui.core.A2uiError
import com.horizonloop.a2ui.core.A2uiJson
import com.horizonloop.a2ui.core.Catalog
import com.horizonloop.a2ui.core.HORIZON_CATALOG_ID
import com.horizonloop.a2ui.core.MessageProcessor
import com.horizonloop.a2ui.core.ValidationConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * The HorizonUI catalog: it loads, and the shared fixtures (ios/Tests/HorizonA2UITests/Fixtures, converted by
 * tools/a2ui-suites.py) validate strictly and resolve without errors. Port of horizon-gpui's tests/horizon_catalog.rs;
 * its drift check against the web repo is tools/sync-a2ui-catalog.py's job here.
 */
class HorizonCatalogTest {
    @Test
    fun catalogLoadsWithBasicAndHorizonComponents() {
        val catalog = Catalog.horizon()
        assertEquals(HORIZON_CATALOG_ID, catalog.id)
        assertEquals("1.0", catalog.protocolVersion)
        for (name in listOf(
            "Text", "Row", "Column", "ChoicePicker", "Modal", "CheckBox", "PermissionPrompt", "DiffReview", "ToolRun",
            "Blueprint", "Question", "ReviewFinding",
        )) {
            assertNotNull(catalog.component(name), "$name missing")
        }
        val column = catalog.component("Column")!!
        assertTrue(column.properties.containsKey("gap"), "Column carries HorizonUI's gap")
        assertTrue(column.refs.any { it.steps.size == 1 }, "Column.children is a ChildList")
        assertTrue("onDecision" in catalog.component("PermissionPrompt")!!.actions)
        assertTrue("onApplyFix" in catalog.component("ReviewFinding")!!.actions)
    }

    @Test
    fun fixturesValidateAndResolve() {
        var count = 0
        for ((name, text) in Fixtures.byName) {
            val messages = A2uiJson.parse(text)
            // basic-catalog-all.json targets the Basic Catalog, the HorizonUI fixtures the HorizonUI catalog.
            val processor = MessageProcessor(listOf(Catalog.horizon(), Catalog.basic()))
                .withValidation(ValidationConfig.STRICT)
            try {
                processor.process(messages)
            } catch (error: A2uiError) {
                fail("$name: $error at ${error.path}")
            }
            for (surface in processor.surfaces()) {
                val instances = processor.instances(surface)
                assertTrue(instances.size > 1, "$name renders nothing")
                for ((key, id, scope) in instances) {
                    val resolved = processor.resolve(surface, id, scope)!!
                    assertTrue(resolved.errors.isEmpty(), "$name $key: ${resolved.errors}")
                }
            }
            count += 1
        }
        // HorizonUI's seven shared fixtures plus basic-catalog-all.
        assertEquals(8, count)
    }
}
