package com.horizonloop.a2ui

import com.horizonloop.a2ui.core.RendererMessage
import com.horizonloop.a2ui.core.Scope
import com.horizonloop.a2ui.core.asObject
import com.horizonloop.a2ui.core.asString
import com.horizonloop.a2ui.core.jsonObjectOf
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The session without drawing: messages in, renderer → agent messages out, two-way writes, item metadata. */
class A2uiSessionTest {
    private val sent = mutableListOf<A2uiOutbound>()
    private val session = A2uiSession(onSend = { sent += it })

    private val form = """
        {"version":"1.0","createSurface":{"surfaceId":"s","catalogId":"${HorizonA2ui.BasicCatalogId}",
          "sendDataModel":true,"dataModel":{"form":{"name":"Ana"}},
          "components":[
            {"id":"root","component":"Column","children":["name","send"]},
            {"id":"name","component":"TextField","label":"Name","value":{"@path":"/form/name"}},
            {"id":"send","component":"Button","child":"label",
             "action":{"event":{"name":"submit","context":{"name":{"@path":"/form/name"}}}}},
            {"id":"label","component":"Text","text":"Send"}]}}
    """.trimIndent()

    @Test
    fun appliesMessagesAndListsSurfaces() {
        assertEquals(emptyList(), session.process(form))
        assertEquals(listOf("s"), session.surfaceIds)
        assertTrue(session.surface("s")!!.hasRoot())
        assertEquals(emptyList(), sent)
    }

    @Test
    fun writesTheDataModelAndSendsActionsWithTheDataModel() {
        session.process(form)
        val revision = session.revision
        session.write("s", "/form/name", Scope.Root, JsonPrimitive("Maria"))
        assertTrue(session.revision > revision)
        session.dispatch("s", "send", "action", Scope.Root)
        val action = sent.single()
        assertTrue(action.message is RendererMessage.Action)
        val payload = action.json["action"]!!.jsonObject
        assertEquals("submit", payload["name"]!!.jsonPrimitive.content)
        assertEquals("Maria", payload["context"]!!.jsonObject["name"]!!.jsonPrimitive.content)
        assertEquals("1.0", action.json["version"].asString)
        val dataModel = assertNotNull(action.dataModel)
        assertEquals("Maria", dataModel["surfaces"].asObject!!["s"].asObject!!["form"].asObject!!["name"].asString)
    }

    @Test
    fun itemActionsCarryMetadata() {
        session.process(form)
        val metadata = jsonObjectOf("extensions" to jsonObjectOf("horizonui" to jsonObjectOf("itemId" to JsonPrimitive("a"))))
        session.dispatch("s", "send", "action", Scope.Root, metadata)
        val payload = sent.single().json["action"]!!.jsonObject
        assertEquals("a", payload["metadata"].asObject!!["extensions"].asObject!!["horizonui"].asObject!!["itemId"].asString)
    }

    @Test
    fun failuresAreReturnedAndSent() {
        val errors = session.process("""{"version":"1.0","updateComponents":{"surfaceId":"nope","components":[]}}""")
        assertEquals(1, errors.size)
        val error = sent.single()
        assertTrue(error.message is RendererMessage.Error)
        assertEquals("INTEGRITY_ERROR", error.json["error"].asObject!!["code"].asString)
        assertNull(error.dataModel)
    }

    @Test
    fun openUrlCallsReachTheHost() {
        val opened = mutableListOf<String>()
        session.openUrl = { opened += it }
        session.process(
            """
            {"version":"1.0","createSurface":{"surfaceId":"u","catalogId":"${HorizonA2ui.BasicCatalogId}","components":[
              {"id":"root","component":"Button","child":"t","action":{"functionCall":
                {"@call":"openUrl","args":{"url":"https://horizonui.dev"}}}},
              {"id":"t","component":"Text","text":"Open"}]}}
            """.trimIndent(),
        )
        session.dispatch("u", "root", "action", Scope.Root)
        assertEquals(listOf("https://horizonui.dev"), opened)
        assertEquals(emptyList(), sent.filter { it.message is RendererMessage.Error }.map { it.text })
    }

    private val agentUpdate =
        """{"version":"1.0","updateDataModel":{"surfaceId":"s","path":"/form/note","value":"from the agent"}}"""

    private fun name(session: A2uiSession): String? =
        session.surface("s")!!.data.root().asObject!!["form"].asObject!!["name"].asString

    @Test
    fun aRestoredSessionReplaysTheUsersEditsAndSendsNothing() {
        session.process(form)
        session.write("s", "/form/name", Scope.Root, JsonPrimitive("Maria"))
        session.process(agentUpdate)
        val record = session.record()

        val resent = mutableListOf<A2uiOutbound>()
        val restored = A2uiSession(onSend = { resent += it }, restore = record)
        assertTrue(restored.replaying)
        restored.process(form)
        assertEquals("Maria", name(restored))
        restored.process(agentUpdate)
        assertEquals(false, restored.replaying)
        assertEquals("Maria", name(restored))
        assertEquals(emptyList(), resent)
        // The restored session keeps the journal for the next process death.
        assertEquals(record, restored.record())
    }

    @Test
    fun otherInputsDropTheJournal() {
        session.process(form)
        session.write("s", "/form/name", Scope.Root, JsonPrimitive("Maria"))
        val restored = A2uiSession(restore = session.record())
        restored.process(form.replace("Ana", "Ioana"))
        assertEquals(false, restored.replaying)
        assertEquals("Ioana", name(restored))
    }
}
