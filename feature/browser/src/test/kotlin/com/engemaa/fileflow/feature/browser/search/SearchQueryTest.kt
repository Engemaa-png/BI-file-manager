package com.engemaa.fileflow.feature.browser.search

import com.engemaa.fileflow.core.model.SearchKind
import com.engemaa.fileflow.core.model.StorageFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The filters he can type, and the line that says why a row is in the answer.
 *
 * A colon in a file name is not a filter, an unknown filter is not silently dropped, and a
 * filter that cannot be read as one stays a word: a search field that quietly ignores what he
 * typed is worse than one that searches for it.
 */
class SearchQueryTest {

    private fun file(
        name: String,
        size: Long? = 1000L,
        modifiedAt: Long? = 1_700_000_000_000L,
        directory: Boolean = false,
    ) = StorageFile(
        id = name,
        name = name,
        parentId = "root",
        isDirectory = directory,
        size = size,
        modifiedAt = modifiedAt,
        mimeType = null,
        providerId = "test",
    )

    @Test
    fun `words stay words and filters come out`() {
        val parsed = SearchQuery.parse("holiday type:image ext:jpg tag:work in:DCIM")
        assertEquals("holiday", parsed.text)
        assertEquals(setOf(SearchKind.IMAGES), parsed.filters.kinds)
        assertEquals(setOf("jpg"), parsed.filters.extensions)
        assertEquals(setOf("work"), parsed.filters.tags)
        assertEquals(listOf("dcim"), parsed.filters.folders)
    }

    @Test
    fun `a colon in a name is part of the name`() {
        val parsed = SearchQuery.parse("notes:2024")
        assertEquals("notes:2024", parsed.text)
        assertTrue(parsed.filters.isEmpty)
    }

    @Test
    fun `an unknown filter is searched for as a word`() {
        val parsed = SearchQuery.parse("report from:bob")
        assertEquals("report from:bob", parsed.text)
        assertTrue(parsed.filters.isEmpty)
    }

    @Test
    fun `a known filter with a value it cannot read is named`() {
        val parsed = SearchQuery.parse("after:someday size:huge")
        assertEquals(listOf("after:someday", "size:huge"), parsed.unknown)
        assertTrue(parsed.filters.isEmpty)
    }

    @Test
    fun `a size with a sign means what it says`() {
        val big = SearchQuery.parse("size:>10mb").filters
        assertEquals(10L * 1024 * 1024, big.minBytes)
        assertNull(big.maxBytes)
        assertFalse(SearchQuery.keeps(file("small.txt", size = 1000), "", emptySet(), big))
        assertTrue(SearchQuery.keeps(file("big.txt", size = 20L * 1024 * 1024), "", emptySet(), big))

        val small = SearchQuery.parse("size:<1mb").filters
        assertTrue(SearchQuery.keeps(file("small.txt", size = 1000), "", emptySet(), small))
        assertFalse(SearchQuery.keeps(file("big.txt", size = 2L * 1024 * 1024), "", emptySet(), small))
    }

    @Test
    fun `a year is a moment and both sides of it work`() {
        val after = SearchQuery.parse("after:2025").filters
        val in2024 = file("a.txt", modifiedAt = 1_700_000_000_000L)
        assertFalse(SearchQuery.keeps(in2024, "", emptySet(), after))
        val before = SearchQuery.parse("before:2025").filters
        assertTrue(SearchQuery.keeps(in2024, "", emptySet(), before))
    }

    @Test
    fun `a tag filter looks at his tags and nothing else`() {
        val filters = SearchQuery.parse("tag:work").filters
        assertTrue(SearchQuery.keeps(file("a.txt"), "", setOf("Work"), filters))
        assertFalse(SearchQuery.keeps(file("a.txt"), "", setOf("holiday"), filters))
    }

    @Test
    fun `a folder filter looks at where it is`() {
        val filters = SearchQuery.parse("in:DCIM").filters
        assertTrue(SearchQuery.keeps(file("a.jpg"), "Internal / DCIM / Camera", emptySet(), filters))
        assertFalse(SearchQuery.keeps(file("a.jpg"), "Internal / Documents", emptySet(), filters))
    }

    @Test
    fun `the row says why it matched`() {
        val notes = file("notes.txt")
        assertEquals(SearchQuery.Why.NAME_START, SearchQuery.why(notes, "Internal", emptySet(), "not"))
        assertEquals(SearchQuery.Why.NAME, SearchQuery.why(notes, "Internal", emptySet(), "ote"))
        assertEquals(SearchQuery.Why.PATH, SearchQuery.why(notes, "Internal / Work", emptySet(), "work"))
        assertEquals(SearchQuery.Why.TAG, SearchQuery.why(notes, "Internal", setOf("work"), "work"))
        assertEquals(SearchQuery.Why.KIND, SearchQuery.why(notes, "Internal", emptySet(), "txt"))
        assertNull(SearchQuery.why(notes, "Internal", emptySet(), "nothing"))
    }
}
