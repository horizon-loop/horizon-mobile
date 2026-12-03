package com.horizonloop.a2ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableLongStateOf
import com.horizonloop.a2ui.core.A2uiError
import com.horizonloop.a2ui.core.A2uiJson
import com.horizonloop.a2ui.core.Catalog
import com.horizonloop.a2ui.core.Effect
import com.horizonloop.a2ui.core.MessageProcessor
import com.horizonloop.a2ui.core.RendererMessage
import com.horizonloop.a2ui.core.Scope
import com.horizonloop.a2ui.core.Surface
import com.horizonloop.a2ui.core.ValidationConfig
import com.horizonloop.a2ui.core.asArray
import com.horizonloop.a2ui.core.asBoolean
import com.horizonloop.a2ui.core.asLong
import com.horizonloop.a2ui.core.asObject
import com.horizonloop.a2ui.core.asString
import com.horizonloop.a2ui.core.jsonEquals
import com.horizonloop.a2ui.core.jsonObjectOf
import com.horizonloop.a2ui.core.resolvePath
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * A renderer → agent message: an `action`, a `callAgentFunction`, a `rendererFunctionResponse` or an `error`, as
 * the A2UI 1.0 JSON the agent reads ([json], [text]). [dataModel] is the `a2uiRendererDataModel` transport metadata,
 * present when the message's surface was created with `sendDataModel`.
 */
public class A2uiOutbound internal constructor(
    public val message: RendererMessage,
    public val dataModel: JsonObject?,
) {
    public val json: JsonObject by lazy { message.toJson() }
    public val text: String get() = json.toString()

    override fun toString(): String = text
}

/**
 * An A2UI 1.0 session: owns the [processor] (the protocol engine), applies the agent's messages, keeps every surface
 * as Compose state for [HorizonA2uiSurface], and hands every renderer → agent message to [onSend].
 *
 * ```
 * val session = remember { A2uiSession(onSend = { agent.send(it.text) }) }
 * LaunchedEffect(agent) { agent.messages.collect { session.process(it) } }
 * HzTheme { session.surfaceIds.forEach { HorizonA2uiSurface(session, it) } }
 * ```
 *
 * Use it on the main thread (it writes Compose snapshot state). It is a plain object: keep it where the app keeps its
 * agent connection (a ViewModel on Android) so surfaces and the user's edits survive configuration changes.
 *
 * Process death: save [record] (a small JSON text: how many inputs the session applied, their hashes, and a journal
 * of the user's data model edits) with the app's state, and pass it back as `restore` to the session made in the new
 * process. While the app replays its inputs (the same [process] calls, in order) the session applies each journaled
 * edit after the input it followed, so agent updates and user edits interleave as they did, and sends nothing (no
 * `callAgentFunction` or `error` again). An input that differs from the recorded one ends the replay and drops the
 * journal; [caughtUp] says the app has replayed all it had. Past [JOURNAL_CAP] distinct edits the journal stops.
 *
 * @param catalogs the catalogs agents may name: by default the HorizonUI catalog and the A2UI 1.0 Basic Catalog.
 * @param validation progressive rendering ([ValidationConfig.RELAXED], the default) or [ValidationConfig.STRICT].
 * @param onSend every renderer → agent message, in order.
 * @param restore a [record] saved by a session of an earlier process.
 */
@Stable
public class A2uiSession(
    catalogs: List<Catalog> = HorizonA2ui.catalogs(),
    validation: ValidationConfig = ValidationConfig.RELAXED,
    public val onSend: (A2uiOutbound) -> Unit = {},
    restore: String? = null,
) {
    /** The protocol engine. Register renderer functions on `processor.functions()`; call [changed] after changing surfaces through it. */
    public val processor: MessageProcessor = MessageProcessor(catalogs).apply { setValidation(validation) }

    /**
     * Opens the URLs of `openUrl` calls (user gestures). Null: the surfaces' `LocalUriHandler` opens them (the
     * platform browser, mail or dialler).
     */
    public var openUrl: ((String) -> Unit)? = null

    /** Set by the surfaces drawing this session: their `LocalUriHandler`. */
    internal var platformOpenUrl: ((String) -> Unit)? = null

    private val revisionState = mutableLongStateOf(0L)

    /** Bumped on every change; reading it subscribes a composable to the session. */
    public val revision: Long get() = revisionState.longValue

    /** The surfaces in creation order (Compose state). */
    public val surfaceIds: List<String>
        get() {
            revisionState.longValue
            return processor.surfaces().map { it.id }
        }

    /** A surface's current state (not followed: read [revision] in a composable to follow it). */
    public fun surface(surfaceId: String): Surface? = processor.surface(surfaceId)

    /**
     * Applies agent messages: one JSON envelope, a JSON array of envelopes, `{"messages": [...]}` or JSON Lines.
     * Returns the failures; each was also sent to the agent as an `error` message. A failing message changes nothing;
     * in JSON Lines, later lines still apply.
     */
    public fun process(text: String): List<A2uiError> {
        val errors = processor.processStr(text)
        applied(text)
        changed()
        return errors
    }

    /** Applies one message value (or an array of them). Returns the failure, also sent as an `error` message. */
    public fun process(message: JsonElement): A2uiError? {
        val error = try {
            processor.process(message)
            null
        } catch (e: A2uiError) {
            e
        }
        applied(message.toString())
        changed()
        return error
    }

    /**
     * Two-way binding: the user's input [value] written at [path] (relative to [scope]) of [surfaceId]'s data model.
     * A refused write is sent to the agent as an `error`.
     */
    public fun write(surfaceId: String, path: String, scope: Scope, value: JsonElement) {
        try {
            processor.write(surfaceId, path, scope, value)
            journal(surfaceId, resolvePath(scope.path, path), value)
        } catch (e: A2uiError) {
            send(RendererMessage.Error(e))
        }
        changed()
    }

    /**
     * The user triggered the action held at [key] of component [id] (in [scope]): an `event` goes to the agent, a
     * `functionCall` runs. [metadata] becomes `action.metadata` (item actions put their item in
     * `extensions.horizonui`). Failures are sent as `error` messages.
     */
    public fun dispatch(surfaceId: String, id: String, key: String, scope: Scope, metadata: JsonElement? = null) {
        caughtUp()
        val action = processor.surface(surfaceId)?.component(id)?.get(key)
        if (action != null) {
            val before = processor.surface(surfaceId)?.data?.root()
            try {
                processor.runAction(surfaceId, id, action, scope, metadata)
            } catch (_: A2uiError) {
                // The processor queued the `error` message.
            }
            // Local functions may have written the data model: journal the result.
            val after = processor.surface(surfaceId)?.data?.root()
            if (after != null && !jsonEquals(before, after)) journal(surfaceId, "/", after)
        }
        changed()
    }

    /** Sends the queued renderer → agent messages and opens the queued URLs. */
    public fun flush() {
        for (effect in processor.drainEffects()) {
            if (effect is Effect.OpenUrl) (openUrl ?: platformOpenUrl)?.invoke(effect.url)
        }
        for (message in processor.drainOutbox()) send(message)
    }

    /** Sends what changed to the agent and redraws the surfaces (after using [processor] directly). */
    public fun changed() {
        flush()
        revisionState.longValue++
    }

    internal fun flushIfNeeded() {
        if (processor.hasOutbound()) flush()
    }

    private fun send(message: RendererMessage) {
        if (replay != null) return
        val surfaceId = when (message) {
            is RendererMessage.Action -> message.event.surfaceId
            is RendererMessage.CallAgentFunction -> message.surfaceId
            is RendererMessage.Error -> message.error.surfaceId
            else -> null
        }
        val dataModel = surfaceId?.let { processor.surface(it) }?.takeIf { it.sendDataModel }?.let { surface ->
            JsonObject(linkedMapOf(
                "version" to JsonPrimitive("1.0"),
                "surfaces" to JsonObject(linkedMapOf(surface.id to surface.data.root())),
            ))
        }
        onSend(A2uiOutbound(message, dataModel))
    }

    // region Record and replay

    private class Edit(val after: Int, val surfaceId: String, val path: String, val value: JsonElement)

    private class Record(val hashes: List<String>, val edits: List<Edit>)

    /** The hash of every input applied, in order. */
    private val hashes = mutableListOf<String>()

    /** The user's edits, each after the number of inputs applied when it was made; null past [JOURNAL_CAP]. */
    private var edits: MutableList<Edit>? = mutableListOf()

    /** The record being replayed, until the inputs catch up with it. */
    private var replay: Record? = restore?.let(::readRecord)?.also { edits = it.edits.toMutableList() }

    /** Whether the session is replaying the inputs of a restored [record] (it sends nothing meanwhile). */
    public val replaying: Boolean get() = replay != null

    /** The inputs applied and the user's edits as JSON text, for `restore` after process death. */
    public fun record(): String {
        val journal = edits
        return jsonObjectOf(
            "version" to JsonPrimitive(1),
            "hashes" to JsonArray(hashes.map(::JsonPrimitive)),
            "edits" to JsonArray(journal.orEmpty().map { edit ->
                jsonObjectOf(
                    "after" to JsonPrimitive(edit.after),
                    "surfaceId" to JsonPrimitive(edit.surfaceId),
                    "path" to JsonPrimitive(edit.path),
                    "value" to edit.value,
                )
            }),
            "full" to JsonPrimitive(journal == null),
        ).toString()
    }

    /**
     * The app has replayed every input it had: a replay still short of the record ends here (the rest of the journal
     * is dropped). The user's first action says it too.
     */
    public fun caughtUp() {
        val record = replay ?: return
        replay = null
        if (hashes.size < record.hashes.size) edits?.removeAll { it.after > hashes.size }
    }

    private fun applied(input: String) {
        hashes += fnv1a(input)
        val record = replay ?: return
        val index = hashes.size - 1
        if (index >= record.hashes.size || record.hashes[index] != hashes[index]) {
            // Not the recorded inputs: go on as a fresh session.
            replay = null
            edits = mutableListOf()
            return
        }
        for (edit in record.edits) {
            if (edit.after != hashes.size) continue
            try {
                processor.write(edit.surfaceId, edit.path, Scope.Root, edit.value)
            } catch (_: A2uiError) {
                // The surface changed shape since: the edit no longer applies.
            }
        }
        if (hashes.size == record.hashes.size) replay = null
    }

    private fun journal(surfaceId: String, path: String, value: JsonElement) {
        val journal = edits ?: return
        val after = hashes.size
        // One edit per path between two inputs: the last value wins; a write of the whole model replaces them all.
        journal.removeAll { it.after == after && it.surfaceId == surfaceId && (it.path == path || path == "/") }
        journal += Edit(after, surfaceId, path, value)
        if (journal.size > JOURNAL_CAP) edits = null
    }

    private fun readRecord(text: String): Record? {
        val root = runCatching { A2uiJson.parse(text) }.getOrNull().asObject ?: return null
        if (root["full"].asBoolean == true) return null
        val hashes = root["hashes"].asArray?.mapNotNull { it.asString } ?: return null
        val edits = root["edits"].asArray?.mapNotNull { entry ->
            val edit = entry.asObject ?: return@mapNotNull null
            Edit(
                after = edit["after"].asLong?.toInt() ?: return@mapNotNull null,
                surfaceId = edit["surfaceId"].asString ?: return@mapNotNull null,
                path = edit["path"].asString ?: return@mapNotNull null,
                value = edit["value"] ?: JsonNull,
            )
        }.orEmpty()
        return Record(hashes, edits)
    }

    public companion object {
        /** The most distinct edits a [record] keeps; past it the session keeps none. */
        public const val JOURNAL_CAP: Int = 2000

        /** FNV-1a (64-bit) over the UTF-16 units of [text], as hex. */
        private fun fnv1a(text: String): String {
            var hash = -0x340d631b7bdddcdbL // 0xcbf29ce484222325
            for (c in text) {
                hash = hash xor c.code.toLong()
                hash *= 0x100000001b3L
            }
            return hash.toULong().toString(16)
        }
    }

    // endregion
}
