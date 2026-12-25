package com.engemaa.fileflow.extras

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The extras list, checked for the things a list shown in the app has to get right.
 */
class PluginListTest {

    @Test
    fun `every extra has an id, a title and a summary`() {
        PluginList.all().forEach { entry ->
            assertTrue(entry.id.isNotBlank())
            assertTrue(entry.title.isNotBlank())
            assertTrue(entry.summary.isNotBlank())
        }
    }

    @Test
    fun `ids are unique`() {
        val ids = PluginList.all().map { it.id }
        assertEquals(ids.size, ids.distinct().size)
    }

    @Test
    fun `the placeholder says it is coming soon`() {
        val placeholder = PluginList.all().first { it.id == "coming-soon" }
        assertEquals("Coming soon", placeholder.title)
        assertTrue("a placeholder is not available", !placeholder.available)
    }
}
