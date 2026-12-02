package com.horizonloop.a2ui

import androidx.a2ui.model.protocol.A2uiClientErrorMessage
import androidx.a2ui.model.protocol.A2uiClientEventMessage
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The A2UI 1.0 <-> v0.9.1 translation (Robolectric for the platform's org.json). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class A2uiV10Test {
    private fun one(json: String): JSONObject = A2uiV10.toRenderer(json).single().let(::JSONObject)

    @Test
    fun renamesReservedKeysInComponents() {
        val out = one(
            """
            {"version":"1.0","updateComponents":{"surfaceId":"s","components":[
              {"id":"name","component":"TextField","value":{"@path":"/form/name"},
               "label":{"@call":"formatString","args":{"value":"Hi"},"catalogId":"x"},
               "@accessibility":{"label":"Name"},"@checks":[{"condition":{"@call":"required","args":{"value":{"@path":"/form/name"}}},"message":"Required"}],
               "@catalogId":"x","@metadata":{"a":1}}
            ]}}
            """,
        )
        assertEquals(A2uiV10.RENDERER_VERSION, out.getString("version"))
        val component = out.getJSONObject("updateComponents").getJSONArray("components").getJSONObject(0)
        assertEquals("/form/name", component.getJSONObject("value").getString("path"))
        val label = component.getJSONObject("label")
        assertEquals("formatString", label.getString("call"))
        assertFalse("FunctionCall.catalogId has no v0.9.1 counterpart", label.has("catalogId"))
        assertEquals("Name", component.getJSONObject("accessibility").getString("label"))
        val check = component.getJSONArray("checks").getJSONObject(0)
        assertEquals("required", check.getJSONObject("condition").getString("call"))
        assertEquals("/form/name", check.getJSONObject("condition").getJSONObject("args").getJSONObject("value").getString("path"))
        for (key in listOf("@accessibility", "@checks", "@catalogId", "@metadata")) assertFalse(key, component.has(key))
    }

    @Test
    fun splitsCreateSurfaceWithInlineComponentsAndData() {
        val out = A2uiV10.toRenderer(
            """
            {"version":"1.0","createSurface":{"surfaceId":"s","sendDataModel":true,"metadata":{"x":1},
              "components":[{"id":"root","component":"Text","text":{"@path":"/t"}}],"dataModel":{"t":"Hello"}}}
            """,
        ).map(::JSONObject)
        assertEquals(listOf("createSurface", "updateComponents", "updateDataModel"), out.map { it.keys().asSequence().first { k -> k != "version" } })
        val create = out[0].getJSONObject("createSurface")
        assertEquals("a missing catalogId is the HorizonUI catalog", HorizonA2ui.CatalogId, create.getString("catalogId"))
        assertTrue(create.getBoolean("sendDataModel"))
        assertFalse(create.has("metadata"))
        assertEquals("/t", out[1].getJSONObject("updateComponents").getJSONArray("components").getJSONObject(0)
            .getJSONObject("text").getString("path"))
        val data = out[2].getJSONObject("updateDataModel")
        assertEquals("/", data.getString("path"))
        assertEquals("Hello", data.getJSONObject("value").getString("t"))
    }

    @Test
    fun nullValueDeletes() {
        val data = one("""{"version":"1.0","updateDataModel":{"surfaceId":"s","path":"/a","value":null}}""")
            .getJSONObject("updateDataModel")
        assertEquals("/a", data.getString("path"))
        assertFalse("v0.9.1 deletes when value is absent", data.has("value"))
    }

    @Test
    fun rejectsMessagesWithoutCounterpart() {
        for (message in listOf("callRendererFunction", "agentFunctionResponse")) {
            assertThrows(A2uiV10.UnsupportedMessage::class.java) {
                A2uiV10.toRenderer("""{"version":"1.0","$message":{"surfaceId":"s"}}""")
            }
        }
    }

    @Test
    fun passesV09Through() {
        val message = """{"version":"v0.9","deleteSurface":{"surfaceId":"s"}}"""
        assertEquals(JSONObject(message).toString(), A2uiV10.toRenderer(message).single())
    }

    @Test
    fun eventsGoOutAs10WithItemMetadata() {
        val action = A2uiV10.withItemData(
            mapOf("event" to mapOf("name" to "toggle", "context" to mapOf("plan" to "p"))),
            mapOf("itemId" to "p4"),
        )
        @Suppress("UNCHECKED_CAST")
        val context = (action["event"] as Map<String, Any?>)["context"] as Map<String, Any?>
        val json = JSONObject(
            A2uiV10.toAgent(A2uiClientEventMessage("toggle", "s", "plan", 0L, context)),
        )
        assertEquals("1.0", json.getString("version"))
        val out = json.getJSONObject("action")
        assertEquals("toggle", out.getString("name"))
        assertEquals("s", out.getString("surfaceId"))
        assertEquals("plan", out.getString("sourceComponentId"))
        assertEquals("1970-01-01T00:00:00.000Z", out.getString("timestamp"))
        assertEquals("p", out.getJSONObject("context").getString("plan"))
        assertFalse(out.getJSONObject("context").has("@horizonui.itemId"))
        assertEquals("p4", out.getJSONObject("metadata").getJSONObject("extensions").getJSONObject("horizonui").getString("itemId"))
    }

    @Test
    fun eventsWithoutItemDataHaveNoMetadata() {
        val json = JSONObject(A2uiV10.toAgent(A2uiClientEventMessage("go", "s", "b", 0L, mapOf("a" to 1))))
        assertFalse(json.getJSONObject("action").has("metadata"))
    }

    @Test
    fun errorsGoOutAs10() {
        val json = JSONObject(
            A2uiV10.toAgent(A2uiClientErrorMessage("VALIDATION_FAILED", "s", "bad", mapOf("path" to "/components/x"))),
        )
        assertEquals("1.0", json.getString("version"))
        val error = json.getJSONObject("error")
        assertEquals("VALIDATION_FAILED", error.getString("code"))
        assertEquals("/components/x", error.getString("path"))
    }
}
