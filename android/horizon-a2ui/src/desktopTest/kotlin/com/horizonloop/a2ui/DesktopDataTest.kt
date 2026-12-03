package com.horizonloop.a2ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import com.horizonloop.a2ui.core.RendererMessage
import com.horizonloop.desktop.HzDialogStage
import com.horizonloop.desktop.HzTheme
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The desktop metrics, data, feedback and step views (DesktopData.kt): their props drawn, two-way bindings writing the
 * data model, and actions sent with the names and `horizonui` metadata the web renderer sends.
 */
class DesktopDataTest {
    private class Run(val test: ComposeUiTest) {
        val sent = mutableListOf<A2uiOutbound>()
        val session = A2uiSession(onSend = { sent += it })
        val events: List<JsonObject>
            get() = sent.filter { it.message is RendererMessage.Action }.map { it.json["action"]!!.jsonObject }
        val errors: List<String> get() = sent.filter { it.message is RendererMessage.Error }.map { it.text }

        fun event(name: String) = events.single { it["name"]!!.jsonPrimitive.content == name }
        fun meta(event: JsonObject, key: String) =
            event["metadata"]!!.jsonObject["extensions"]!!.jsonObject["horizonui"]!!.jsonObject[key]!!.jsonPrimitive.content
        fun data(key: String): JsonElement? = session.surface("s")!!.data.root().jsonObject[key]
    }

    private fun run(components: String, data: String = "{}", body: Run.() -> Unit) = runComposeUiTest {
        val r = Run(this)
        r.session.process(
            """[{"version":"1.0","createSurface":{"surfaceId":"s","catalogId":"${HorizonA2ui.CatalogId}"}},
                {"version":"1.0","updateDataModel":{"surfaceId":"s","path":"/","value":$data}},
                {"version":"1.0","updateComponents":{"surfaceId":"s","components":$components}}]""",
        )
        setContent { HzTheme(dark = true, reducedMotion = true) { HzDialogStage { HorizonA2uiSurface(r.session, "s") } } }
        waitForIdle()
        r.body()
        assertEquals(emptyList<String>(), r.errors)
    }

    private fun act(name: String) = """{"event":{"name":"$name"}}"""

    @Test fun metricsAndFeedbackDrawTheirProps() = run(
        """[{"id":"root","component":"Column","children":["d","st","sp","pb","ia","bn","es","ps","tl","pg","rt"]},
            {"id":"d","component":"DeltaPill","value":"1,204","delta":12.5},
            {"id":"st","component":"Stat","label":"Revenue","value":"€42k","unit":"/mo","delta":-3,"spark":[1,3,2,5]},
            {"id":"sp","component":"Sparkline","data":[1,2,3,2],"tone":"success"},
            {"id":"pb","component":"ProgressBar","value":40,"label":"Upload","showValue":true},
            {"id":"ia","component":"InlineAlert","tone":"warning","title":"Heads up","text":"Quota at 90%"},
            {"id":"bn","component":"Banner","tone":"info","title":"Maintenance","text":"Tonight","onDismiss":${act("dismiss")}},
            {"id":"es","component":"EmptyState","title":"No runs","description":"Start one"},
            {"id":"ps","component":"ProgressSteps","steps":[{"label":"Plan","status":"done"},{"label":"Build","status":"pending"}]},
            {"id":"tl","component":"Timeline","items":[{"title":"Deployed","time":"12:01","description":"v2","status":"done"}]},
            {"id":"pg","component":"PropertyGrid","collapsibleGroups":true,"rows":[{"key":"Region","value":"eu-west-1","group":"Infra","mono":true}]},
            {"id":"rt","component":"ResourceTable","rows":[{"id":"r1","name":"assets","type":"bucket","status":"syncing","updated":"2m","size":"4 GB"}]}]""",
    ) {
        for (text in listOf("1,204", "€42k", "/mo", "Upload", "40%", "Heads up", "Quota at 90%", "Maintenance", "No runs",
            "Start one", "Plan", "Build", "Deployed", "12:01", "INFRA", "eu-west-1", "assets", "Syncing", "4 GB")) {
            test.onAllNodesWithText(text).fetchSemanticsNodes().let { assertTrue("missing $text", it.isNotEmpty()) }
        }
        test.onNode(hasContentDescription("Dismiss")).performClick()
        test.waitForIdle()
        event("dismiss")
        // A collapsible group folds.
        test.onNode(hasContentDescription("Infra, expanded")).performClick()
        test.waitForIdle()
        assertTrue(test.onAllNodesWithText("eu-west-1").fetchSemanticsNodes().isEmpty())
    }

    @Test fun errorCardFiresRetryAndReport() = run(
        """[{"id":"root","component":"ErrorCard","title":"Build failed","message":"exit 1","stack":"at main()",
             "onRetry":${act("retry")},"onReport":${act("report")}}]""",
    ) {
        test.onNodeWithText("Build failed").assertExists()
        test.onNodeWithText("Show details").performClick()
        test.waitForIdle()
        test.onNodeWithText("at main()").assertExists()
        test.onNodeWithText("Retry").performClick()
        test.onNodeWithText("Report").performClick()
        test.waitForIdle()
        event("retry"); event("report")
    }

    @Test fun treeWritesSelectionAndActivatesWithNodeId() = run(
        """[{"id":"root","component":"Tree","selected":{"@path":"/sel"},"expanded":["src"],"nodes":[
              {"id":"src","label":"src","children":[{"id":"main","label":"Main.kt"}]},{"id":"readme","label":"README.md"}],
            "onActivate":{"event":{"name":"open","context":{"from":"tree"}}}}]""",
        """{"sel":""}""",
    ) {
        test.onNodeWithText("Main.kt").assertExists()
        // A double click activates (desktop tree); the first click selects.
        test.onNodeWithText("README.md").performClick()
        test.onNodeWithText("README.md").performClick()
        test.waitForIdle()
        assertEquals("readme", data("sel")!!.jsonPrimitive.content)
        val open = event("open")
        assertEquals("tree", open["context"]!!.jsonObject["from"]!!.jsonPrimitive.content)
        assertEquals("readme", meta(open, "nodeId"))
    }

    @Test fun dataGridWritesSelectionAndActivatesWithRowId() = run(
        """[{"id":"root","component":"DataGrid","selectable":true,"selected":{"@path":"/sel"},
             "columns":[{"key":"name","header":"Name","sortable":true},{"key":"n","header":"Count","align":"right"}],
             "rows":[{"id":"a","name":"Alpha","n":3},{"id":"b","name":"Beta","n":12}],"onRowActivate":${act("row")}}]""",
        """{"sel":["a"]}""",
    ) {
        test.onNodeWithText("COUNT", useUnmergedTree = true).assertExists()
        test.onNodeWithText("12").assertExists()
        test.onNodeWithText("Beta").performClick()
        test.waitForIdle()
        assertEquals("b", meta(event("row"), "rowId"))
        // The header box selects every row: the bound list holds both, in row order.
        test.onAllNodes(isToggleable())[0].performClick()
        test.waitForIdle()
        assertEquals(listOf("a", "b"), data("sel")!!.jsonArray.map { it.jsonPrimitive.content })
    }

    // As the web (`defaultValue={p.value}`): `value` opens items at first, opening more is view state, nothing is
    // written back; `type` is multiple by default.
    @Test fun accordionOpensItsValueAndKeepsTheRest() = run(
        """[{"id":"root","component":"Accordion","value":{"@path":"/open"},"items":[
              {"value":"a","title":"First","content":"ca"},{"value":"b","title":"Second","content":"cb"}]},
            {"id":"ca","component":"Text","text":"Alpha body"},{"id":"cb","component":"Text","text":"Beta body"}]""",
        """{"open":["a"]}""",
    ) {
        test.onNodeWithText("Alpha body").assertExists()
        test.onNodeWithText("Second").performClick()
        test.waitForIdle()
        test.onNodeWithText("Alpha body").assertExists()
        test.onNodeWithText("Beta body").assertExists()
        assertEquals(listOf("a"), data("open")!!.jsonArray.map { it.jsonPrimitive.content })
    }

    @Test fun singleAccordionClosesTheOtherItem() = run(
        """[{"id":"root","component":"Accordion","type":"single","value":["a"],"items":[
              {"value":"a","title":"First","content":"ca"},{"value":"b","title":"Second","content":"cb"}]},
            {"id":"ca","component":"Text","text":"Alpha body"},{"id":"cb","component":"Text","text":"Beta body"}]""",
    ) {
        test.onNodeWithText("Second").performClick()
        test.waitForIdle()
        test.onNodeWithText("Alpha body").assertDoesNotExist()
        test.onNodeWithText("Beta body").assertExists()
    }

    @Test fun stepperWritesCurrentAndFinishes() = run(
        """[{"id":"root","component":"Stepper","current":{"@path":"/step"},"children":["one","two"],
             "steps":[{"id":"s1","label":"Account"},{"id":"s2","label":"Confirm"}],"onFinish":${act("finish")}},
            {"id":"one","component":"Text","text":"Step one body"},{"id":"two","component":"Text","text":"Step two body"}]""",
        """{"step":0}""",
    ) {
        test.onNodeWithText("Step one body").assertExists()
        test.onNodeWithText("Next").performClick()
        test.waitForIdle()
        assertEquals(1.0, data("step")!!.jsonPrimitive.content.toDouble(), 0.0)
        test.onNodeWithText("Step two body").assertExists()
        test.onNode(hasText("Finish")).performClick()
        test.waitForIdle()
        event("finish")
    }

    // The web draws Finish with no handler when there is no onFinish: enabled, and a click sends nothing.
    @Test fun stepperFinishWithoutOnFinishSendsNothing() = run(
        """[{"id":"root","component":"Stepper","current":1,"children":["one","two"],
             "steps":[{"id":"s1","label":"Account"},{"id":"s2","label":"Confirm"}]},
            {"id":"one","component":"Text","text":"Step one body"},{"id":"two","component":"Text","text":"Step two body"}]""",
    ) {
        test.onNode(hasText("Finish")).assertIsEnabled().performClick()
        test.waitForIdle()
        assertEquals(emptyList<JsonObject>(), events)
    }
}
