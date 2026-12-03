package com.horizonloop.a2ui.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

// A surface's data model: one JSON value addressed by JSON Pointers (RFC 6901), with upsert writes that create
// missing containers, and watchers notified when the value at or around their path changes.

/** The largest list index a write may create; past it a write fails instead of allocating a huge padded list. */
public const val MAX_LIST_INDEX: Int = 10_000

private val FORBIDDEN_SEGMENTS = listOf("__proto__", "constructor", "prototype")

/** `//a///b/` → `/a/b`, `` → `/`: empty segments are dropped. */
public fun normalizePath(path: String): String {
    val out = StringBuilder(path.length + 1)
    for (segment in path.split('/')) {
        if (segment.isEmpty()) continue
        out.append('/').append(segment)
    }
    if (out.isEmpty()) out.append('/')
    return out.toString()
}

/**
 * Resolves [path] against the data context [context] (an absolute pointer). Absolute paths ignore the context; `""`
 * and `"."` are the context itself; `.` and `..` segments of relative paths step in place and up.
 */
public fun resolvePath(context: String, path: String): String {
    if (path.startsWith('/')) return normalizePath(path)
    val segments = context.split('/').filter { it.isNotEmpty() }.toMutableList()
    for (segment in path.split('/')) {
        when (segment) {
            "", "." -> {}
            ".." -> segments.removeLastOrNull()
            else -> segments.add(segment)
        }
    }
    return if (segments.isEmpty()) "/" else segments.joinToString("") { "/$it" }
}

/** The unescaped segments of a pointer (`~1` → `/`, then `~0` → `~`). Rejects forbidden segments and bad escapes. */
public fun pathSegments(path: String): List<String> = path.split('/').filter { it.isNotEmpty() }.map { raw ->
    val segment = StringBuilder(raw.length)
    var i = 0
    while (i < raw.length) {
        val c = raw[i++]
        if (c != '~') {
            segment.append(c)
            continue
        }
        when (raw.getOrNull(i++)) {
            '0' -> segment.append('~')
            '1' -> segment.append('/')
            else -> throw A2uiError.data("Invalid escape in JSON Pointer '$path'")
        }
    }
    val text = segment.toString()
    if (text in FORBIDDEN_SEGMENTS) throw A2uiError.data("Forbidden path segment '$text' in '$path'")
    text
}

/** `0`, `1`, `42`; not `01`, `-1` or `+1`. */
internal fun listIndex(segment: String): Int? {
    val valid = segment.isNotEmpty() && segment.all { it in '0'..'9' } && (segment[0] != '0' || segment.length == 1)
    return if (valid) segment.toIntOrNull() else null
}

/** Reads [segments] from [root]. `null` counts as absent. */
public fun lookup(root: JsonElement, segments: List<String>): JsonElement? {
    var current: JsonElement = root
    for (segment in segments) {
        current = when (current) {
            is JsonObject -> current[segment] ?: return null
            is JsonArray -> current.getOrNull(listIndex(segment) ?: return null) ?: return null
            else -> return null
        }
    }
    return if (current is JsonNull) null else current
}

public typealias WatchId = Long

private class Watcher(val id: WatchId, val segments: List<String>)

/** One JSON value with pointer reads, upsert writes and watchers. */
public class DataModel(root: JsonElement = JsonNull) {
    private var root: JsonElement = root
    private val watchers = mutableListOf<Watcher>()
    private var nextWatch: WatchId = 0

    /** The whole model. */
    public fun root(): JsonElement = root

    /** The value at [path] (null when absent or `null`). */
    public fun get(path: String): JsonElement? = lookup(root, pathSegments(path))

    /**
     * Writes [value] at [path], creating missing objects and lists on the way (a list when the next segment is an
     * index). Returns the watchers whose value changed, in registration order.
     */
    public fun set(path: String, value: JsonElement): List<WatchId> {
        val segments = pathSegments(path)
        val existing = lookup(root, segments)
        if (existing == value || (value is JsonNull && existing == null)) return emptyList()
        val before = snapshotDescendants(segments)
        checkWrite(root, segments, path)
        root = written(root, segments, 0, value)
        return changed(segments, before)
    }

    /**
     * Removes the value at [path]: an object key is removed, a list item becomes `null` so later indices keep their
     * meaning. Absent paths are a no-op.
     */
    public fun delete(path: String): List<WatchId> {
        val segments = pathSegments(path)
        if (segments.isEmpty()) {
            val changed = !(root is JsonObject && (root as JsonObject).isEmpty())
            val before = snapshotDescendants(segments)
            root = JsonObject(emptyMap())
            return if (changed) changed(segments, before) else emptyList()
        }
        if (lookup(root, segments) == null) return emptyList()
        val before = snapshotDescendants(segments)
        root = deleted(root, segments, 0)
        return changed(segments, before)
    }

    /** Watches [path]: [set] and [delete] report the id when the value there changes. */
    public fun watch(path: String): WatchId {
        val segments = pathSegments(path)
        nextWatch += 1
        watchers.add(Watcher(nextWatch, segments))
        return nextWatch
    }

    public fun unwatch(id: WatchId) {
        watchers.removeAll { it.id == id }
    }

    /** Detaches every watcher. */
    public fun dispose() {
        watchers.clear()
    }

    /** The values of the watchers strictly below [segments], before a write. */
    private fun snapshotDescendants(segments: List<String>): List<Pair<WatchId, JsonElement?>> = watchers
        .filter { it.segments.size > segments.size && it.segments.startsWith(segments) }
        .map { it.id to lookup(root, it.segments) }

    /**
     * After a write that changed the value at [segments]: the watchers at it and above it, and those below it whose
     * value differs from [before].
     */
    private fun changed(segments: List<String>, before: List<Pair<WatchId, JsonElement?>>): List<WatchId> = watchers
        .filter { watcher ->
            if (segments.startsWith(watcher.segments)) return@filter true
            val old = before.firstOrNull { it.first == watcher.id } ?: return@filter false
            old.second != lookup(root, watcher.segments)
        }
        .map { it.id }
}

private fun List<String>.startsWith(prefix: List<String>): Boolean =
    size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

/** [current] with [value] written at `segments[index..]`, creating containers (and padding lists with `null`). */
private fun written(current: JsonElement?, segments: List<String>, index: Int, value: JsonElement): JsonElement {
    if (index == segments.size) return value
    val segment = segments[index]
    val container = if (current == null || current is JsonNull) {
        if (listIndex(segment) != null) JsonArray(emptyList()) else JsonObject(emptyMap())
    } else {
        current
    }
    return when (container) {
        is JsonObject -> container.with(segment, written(container[segment], segments, index + 1, value))
        is JsonArray -> {
            val position = listIndex(segment) ?: error("checked")
            val list = ArrayList<JsonElement>(container)
            while (list.size <= position) list.add(JsonNull)
            list[position] = written(list[position], segments, index + 1, value)
            JsonArray(list)
        }
        else -> error("checked")
    }
}

/** [current] without the value at `segments[index..]` (known present). */
private fun deleted(current: JsonElement, segments: List<String>, index: Int): JsonElement {
    val segment = segments[index]
    val last = index == segments.size - 1
    return when (current) {
        is JsonObject -> if (last) current.without(segment) else current.with(segment, deleted(current[segment]!!, segments, index + 1))
        is JsonArray -> {
            val position = listIndex(segment)!!
            val list = ArrayList<JsonElement>(current)
            list[position] = if (last) JsonNull else deleted(list[position], segments, index + 1)
            JsonArray(list)
        }
        else -> error("looked up")
    }
}

/** Checks the whole walk of a write first, so a refused write changes nothing. */
private fun checkWrite(root: JsonElement, segments: List<String>, path: String) {
    var current: JsonElement? = root
    for (segment in segments) {
        // A missing or null value becomes a list when the segment is an index, else an object.
        val asList = when (current) {
            null, is JsonNull -> listIndex(segment) != null
            is JsonArray -> true
            is JsonObject -> false
            else -> throw A2uiError.data("Cannot set path '$path': a value on the way is not a container")
        }
        if (!asList) {
            current = (current as? JsonObject)?.get(segment)
            continue
        }
        val position = listIndex(segment)
            ?: throw A2uiError.data("Cannot set path '$path': non-numeric segment '$segment' in a list")
        if (position > MAX_LIST_INDEX) {
            throw A2uiError.data("Cannot set path '$path': list index $position exceeds $MAX_LIST_INDEX")
        }
        current = (current as? JsonArray)?.getOrNull(position)
    }
}
