package com.engemaa.fileflow.feature.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.feature.browser.search.PathEntry
import com.engemaa.fileflow.feature.browser.search.PathQuery

/**
 * A path typed into the search field.
 *
 * The field takes both: a word searches, a path with a leading "/", "~", "./" or "../" goes
 * somewhere. These are the rules that decide which, and where the path starts.
 */
class PathEntryTest {

    @Test
    fun `a word is a search, not a path`() {
        assertFalse(PathEntry.looksLikeAPath("report"))
        assertFalse(PathEntry.looksLikeAPath("tax 2025"))
        assertFalse(PathEntry.looksLikeAPath("DCIM/Camera"))
        assertNull(PathEntry.parse("report"))
    }

    @Test
    fun `the four ways of starting a path are paths`() {
        assertTrue(PathEntry.looksLikeAPath("/DCIM"))
        assertTrue(PathEntry.looksLikeAPath("~/DCIM"))
        assertTrue(PathEntry.looksLikeAPath("./Camera"))
        assertTrue(PathEntry.looksLikeAPath("../Download"))
    }

    @Test
    fun `a leading slash starts at the top`() {
        assertEquals(PathQuery(PathQuery.Base.TOP, listOf("DCIM", "Camera")), PathEntry.parse("/DCIM/Camera"))
    }

    @Test
    fun `a tilde is the top said another way`() {
        assertEquals(PathQuery(PathQuery.Base.TOP, listOf("DCIM")), PathEntry.parse("~/DCIM"))
        assertEquals(PathQuery(PathQuery.Base.TOP, emptyList()), PathEntry.parse("~"))
        assertEquals(PathQuery(PathQuery.Base.TOP, emptyList()), PathEntry.parse("/"))
    }

    @Test
    fun `a dot is the folder he is looking at`() {
        assertEquals(PathQuery(PathQuery.Base.CURRENT, listOf("Camera")), PathEntry.parse("./Camera"))
        assertEquals(PathQuery(PathQuery.Base.CURRENT, emptyList()), PathEntry.parse("./"))
    }

    @Test
    fun `two dots are the folder above`() {
        assertEquals(PathQuery(PathQuery.Base.PARENT, listOf("Download")), PathEntry.parse("../Download"))
        assertEquals(PathQuery(PathQuery.Base.PARENT, emptyList()), PathEntry.parse("../"))
    }

    @Test
    fun `the last part is what he is still typing`() {
        val query = PathEntry.parse("/DCIM/Cam")!!
        assertEquals("Cam", PathEntry.prefixOf(query))
        assertEquals(listOf("DCIM"), PathEntry.settledParts(query))
    }

    @Test
    fun `empty and repeated slashes do not add folders`() {
        assertEquals(PathQuery(PathQuery.Base.TOP, listOf("DCIM")), PathEntry.parse("//DCIM//"))
    }
}
