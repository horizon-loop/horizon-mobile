package com.horizonloop.a2ui

import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The catalogs, every fixture rendered without renderer errors (and captured dark and light to
 * `android/build/a2ui-shots/<fixture>-<theme>.png`), inputs writing the data model, item actions carrying
 * `metadata.extensions.horizonui`.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w390dp-h2400dp-xhdpi")
class HorizonA2uiTest {
    @get:Rule val rule = createComposeRule()

    private var harness: A2uiHarness? = null

    private fun harness() = A2uiHarness(rule).also { harness = it }

    @After fun close() {
        harness?.close()
    }

    @Test
    fun catalogHasAViewForEveryComponent() {
        val definition = HorizonCatalogDefinition.shared
        assertEquals(67, definition.components.size)
        val catalog = HorizonA2ui.catalog(ApplicationProvider.getApplicationContext())
        assertEquals(HorizonA2ui.CatalogId, catalog.id)
        assertEquals(definition.components.keys, catalog.components.map { it.name }.toSet())
        assertEquals("components drawn by the children-only fallback", emptyList<String>(), HorizonA2ui.missingViews)
        assertEquals(definition.functionNames, catalog.functions.map { it.definition.name }.toSet())
    }

    @Test
    fun basicCatalogsUnderBothIds() {
        val catalogs = HorizonA2ui.catalogs(ApplicationProvider.getApplicationContext())
        assertEquals(
            listOf(HorizonA2ui.CatalogId, HorizonA2ui.BasicCatalogId, A2uiBasicCatalogV1.CatalogId),
            catalogs.map { it.id },
        )
        for (basic in catalogs.drop(1)) {
            assertEquals(18, basic.components.size)
            val textField = basic.components["TextField"]!!
            assertTrue(textField.properties.any { it.key == "placeholder" })
            assertTrue(basic.components["Slider"]!!.properties.any { it.key == "steps" })
            assertTrue(basic.components["Video"]!!.properties.any { it.key == "posterUrl" })
        }
    }

    @Test fun approvalCard() = renders("approval-card")

    @Test fun basicCatalogAll() = renders("basic-catalog-all")

    @Test fun diffReview() = renders("diff-review")

    @Test fun runSummary() = renders("run-summary")

    @Test fun settingsForm() = renders("settings-form")

    @Test fun blueprint() = renders("blueprint")

    @Test fun question() = renders("question")

    @Test fun reviewFinding() = renders("review-finding")

    private fun renders(fixture: String) {
        val harness = harness()
        harness.process(A2uiHarness.fixture(fixture))
        harness.shots(fixture)
        assertEquals("$fixture renderer errors", emptyList<String>(), harness.errors)
    }

    @Test
    fun textFieldWritesTheDataModel() {
        val harness = harness()
        harness.process(A2uiHarness.fixture("basic-catalog-all"))
        rule.onNode(hasSetTextAction() and hasContentDescription("Name")).performTextReplacement("Maria Ionescu")
        harness.settle()
        rule.onNode(hasText("Book table")).performClick()
        harness.settle()
        val book = harness.events.single { it.type == "book" }
        assertEquals("Maria Ionescu", book.context["name"])
        assertEquals(emptyList<String>(), harness.errors)
    }

    @Test
    fun itemActionsCarryHorizonUiMetadata() {
        val harness = harness()
        harness.process(
            """
            [{"version":"1.0","createSurface":{"surfaceId":"tree","catalogId":"${HorizonA2ui.CatalogId}"}},
             {"version":"1.0","updateComponents":{"surfaceId":"tree","components":[
               {"id":"root","component":"Tree","nodes":[
                 {"id":"src","label":"src","children":[{"id":"main","label":"Main.kt"}]},
                 {"id":"readme","label":"README.md"}],
                "onActivate":{"event":{"name":"open","context":{"from":"tree"}}}}]}}]
            """,
        )
        rule.onNode(hasText("README.md")).performClick()
        harness.settle()
        val open = harness.events.single { it.type == "open" }
        val action = JSONObject(A2uiV10.toAgent(open)).getJSONObject("action")
        assertEquals("tree", action.getJSONObject("context").getString("from"))
        assertEquals(
            "readme",
            action.getJSONObject("metadata").getJSONObject("extensions").getJSONObject("horizonui").getString("nodeId"),
        )
        assertEquals(emptyList<String>(), harness.errors)
    }
}
