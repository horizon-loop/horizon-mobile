package com.horizonloop.a2ui

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The catalogs and the Horizon Mobile views, every fixture rendered without `error` messages (and captured dark and
 * light to `android/build/a2ui-shots/<fixture>-<theme>.png`), inputs writing the data model, item actions carrying
 * `metadata.extensions.horizonui`.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w390dp-h2400dp-xhdpi")
class HorizonA2uiTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun everyCatalogComponentHasAView() {
        val catalog = HorizonA2ui.catalog()
        assertEquals(HorizonA2ui.CatalogId, catalog.id)
        assertEquals(67, catalog.components.size)
        assertEquals(
            "components without a Horizon Mobile view",
            emptyList<String>(),
            catalog.components.keys.filter { HorizonA2ui.renderers[it] == null },
        )
    }

    @Test
    fun catalogsAreHorizonUiAndBasic() {
        assertEquals(listOf(HorizonA2ui.CatalogId, HorizonA2ui.BasicCatalogId), HorizonA2ui.catalogs().map { it.id })
        assertEquals(18, HorizonA2ui.basicCatalog().components.size)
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
        val harness = A2uiHarness(rule)
        harness.process(A2uiHarness.fixture(fixture))
        harness.shots(fixture)
        assertEquals("$fixture error messages", emptyList<String>(), harness.errors)
    }

    @Test
    fun textFieldWritesTheDataModel() {
        val harness = A2uiHarness(rule)
        harness.process(A2uiHarness.fixture("basic-catalog-all"))
        rule.onNode(hasSetTextAction() and hasContentDescription("Name")).performTextReplacement("Maria Ionescu")
        harness.settle()
        rule.onNode(hasText("Book table")).performClick()
        harness.settle()
        val book = harness.events.single { it["name"]?.jsonPrimitive?.content == "book" }
        assertEquals("Maria Ionescu", book["context"]!!.jsonObject["name"]!!.jsonPrimitive.content)
        assertEquals(emptyList<String>(), harness.errors)
    }

    @Test
    fun itemActionsCarryHorizonUiMetadata() {
        val harness = A2uiHarness(rule)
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
        val open = harness.events.single { it["name"]?.jsonPrimitive?.content == "open" }
        assertEquals("tree", open["context"]!!.jsonObject["from"]!!.jsonPrimitive.content)
        assertEquals(
            "readme",
            open["metadata"]!!.jsonObject["extensions"]!!.jsonObject["horizonui"]!!.jsonObject["nodeId"]!!
                .jsonPrimitive.content,
        )
        assertEquals(emptyList<String>(), harness.errors)
    }
}
