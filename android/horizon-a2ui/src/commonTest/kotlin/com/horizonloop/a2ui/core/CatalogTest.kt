package com.horizonloop.a2ui.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CatalogTest {
    @Test
    fun basicCatalogHasEighteenComponentsAndTheirRefs() {
        val basic = Catalog.basic()
        assertEquals(BASIC_CATALOG_ID, basic.id)
        assertEquals(18, basic.components.size)
        val tabs = basic.component("Tabs")!!
        assertEquals(listOf(RefStep.Key("tabs"), RefStep.Each, RefStep.Key("child")), tabs.refs[0].steps)
        assertTrue(basic.component("Button")!!.checkable)
        assertTrue("action" in basic.component("Button")!!.required)
        assertTrue(basic.function("openUrl")!!.requiresUserActivation)
        assertTrue(isIdentifier("user_card") && isIdentifier("größe") && !isIdentifier("user-card"))
    }
}
