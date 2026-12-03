package com.horizonloop.a2ui.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DataModelTest {
    private fun json(text: String) = A2uiJson.parse(text)

    @Test
    fun resolvesRelativePaths() {
        assertEquals("/user/name", resolvePath("/user", "name"))
        assertEquals("/user", resolvePath("/user/", ""))
        assertEquals("/", resolvePath("/", "."))
        assertEquals("/a/c", resolvePath("/a/b", "../c"))
        assertEquals("/x/y", resolvePath("/a", "/x//y/"))
    }

    @Test
    fun upsertsAndNotifies() {
        val model = DataModel(json("""{"items": ["a"]}"""))
        val items = model.watch("/items")
        val second = model.watch("/items/1")
        assertEquals(listOf(items, second), model.set("/items/1", json("\"b\"")))
        assertEquals(emptyList(), model.set("/items/1", json("\"b\"")))
        val error = assertFailsWith<A2uiError> { model.set("/items/x", json("1")) }
        assertTrue("non-numeric segment" in error.message)
        assertEquals(listOf(items), model.delete("/items/0"))
        assertEquals(json("""{"items": [null, "b"]}"""), model.root())
    }
}
