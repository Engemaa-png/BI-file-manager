package com.engemaa.fileflow.feature.browser.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a saved search looks like once it is stored, and what comes back out.
 *
 * The stored form is text, so the cases that matter are the ones that would break the shape:
 * a name with a tab in it, a backslash, a newline, and a line that lost a field.
 */
class SavedSearchesTest {

    private fun search(name: String, query: String = "notes", id: String = "1") =
        SavedSearch(id = id, name = name, query = query)

    @Test
    fun `a saved search comes back exactly as it went in`() {
        val searches = listOf(
            search("Work invoices", "type:pdf in:Work", id = "a"),
            search("Pictures", "type:image", id = "b"),
        )
        assertEquals(searches, SavedSearches.decode(SavedSearches.encode(searches)))
    }

    @Test
    fun `a name with a tab, a backslash and a newline survives`() {
        val awkward = search("ta\tb \\ c\nd", "ext:txt")
        assertEquals(listOf(awkward), SavedSearches.decode(SavedSearches.encode(listOf(awkward))))
    }

    @Test
    fun `the query keeps its filters, because that is the question he saved`() {
        val filtered = search("Big PDFs", "type:pdf bigger:10MB")
        val back = SavedSearches.decode(SavedSearches.encode(listOf(filtered))).single()
        assertEquals("type:pdf bigger:10MB", back.query)
    }

    @Test
    fun `nothing stored reads as no saved searches`() {
        assertEquals(emptyList<SavedSearch>(), SavedSearches.decode(null))
        assertEquals(emptyList<SavedSearch>(), SavedSearches.decode(""))
        assertEquals(emptyList<SavedSearch>(), SavedSearches.decode("   \n  "))
    }

    @Test
    fun `a line that lost a field is dropped instead of run as half a question`() {
        val stored = "a\tWork invoices\ttype:pdf in:Work\nb\tBroken"
        val back = SavedSearches.decode(stored)
        assertEquals(1, back.size)
        assertEquals("Work invoices", back.single().name)
    }

    @Test
    fun `the list stops at the most that is worth keeping`() {
        val many = (1..60).map { search("Search $it", "q$it", id = "id$it") }
        assertEquals(SavedSearches.MOST, SavedSearches.decode(SavedSearches.encode(many)).size)
    }

    @Test
    fun `a question already saved is known, so it is not saved twice`() {
        val searches = listOf(search("Work", "type:pdf in:Work"))
        assertTrue(SavedSearches.holds(searches, "  type:pdf in:Work "))
        assertFalse(SavedSearches.holds(searches, "type:image"))
    }
}
