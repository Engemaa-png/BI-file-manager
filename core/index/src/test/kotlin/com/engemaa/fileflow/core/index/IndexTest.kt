package com.engemaa.fileflow.core.index

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IndexTest {

    private fun entry(
        name: String = "report.txt",
        folderId: String = "folder-a",
        path: String = "Documents/" + name,
        isDirectory: Boolean = false,
        size: Long = 10L,
        modifiedAt: Long? = 1_000L,
    ) = IndexEntry(
        fileId = "id-" + name,
        providerId = "filesystem",
        name = name,
        folderId = folderId,
        path = path,
        isDirectory = isDirectory,
        sizeBytes = size,
        modifiedAt = modifiedAt,
    )

    @Test
    fun `a name match is a case-insensitive substring`() {
        val query = IndexQuery(text = "REPORT")

        assertTrue(query.matches(entry(name = "annual-report-2026.txt")))
        assertFalse(query.matches(entry(name = "notes.txt")))
    }

    @Test
    fun `an extension filter narrows the match, and alone it lists a kind`() {
        val filter = IndexQuery(text = "", extensions = setOf("txt"))

        assertTrue(filter.matches(entry(name = "notes.txt")))
        assertFalse(filter.matches(entry(name = "photo.jpg")))
        assertFalse(filter.matches(entry(name = "folder.txt", isDirectory = true)))
    }

    @Test
    fun `a query can leave folders out`() {
        val query = IndexQuery(text = "docs", includeDirectories = false)

        assertFalse(query.matches(entry(name = "docs", isDirectory = true)))
        assertTrue(query.matches(entry(name = "docs", isDirectory = false)))
    }

    @Test
    fun `everything covers every entry`() {
        val scope = IndexScope(kind = IndexScopeKind.EVERYTHING)

        assertTrue(scope.covers(entry(name = "anything.bin")))
        assertTrue(scope.covers(entry(name = "deep", path = "a/b/c/deep", isDirectory = true)))
    }

    @Test
    fun `a folder covers itself and what is under it, and nothing else`() {
        val scope = IndexScope(
            kind = IndexScopeKind.FOLDER,
            folderId = "folder-a",
            folderPath = "Documents",
        )

        assertTrue(scope.covers(entry(name = "here.txt", folderId = "folder-a")))
        assertTrue(scope.covers(entry(name = "deeper.txt", folderId = "other", path = "Documents/sub/deeper.txt")))
        assertFalse(scope.covers(entry(name = "elsewhere.txt", folderId = "other", path = "Pictures/elsewhere.txt")))
    }

    @Test
    fun `an extension scope only covers files of those extensions`() {
        val scope = IndexScope(kind = IndexScopeKind.EXTENSIONS, extensions = setOf("pdf", "epub"))

        assertTrue(scope.covers(entry(name = "book.pdf")))
        assertFalse(scope.covers(entry(name = "book.txt")))
        assertFalse(scope.covers(entry(name = "books", isDirectory = true)))
    }

    @Test
    fun `a scope says what it covers in words`() {
        assertEquals(
            "Everything the app can reach",
            IndexScope(kind = IndexScopeKind.EVERYTHING).describe(),
        )
        assertEquals(
            "Only .epub, .pdf",
            IndexScope(kind = IndexScopeKind.EXTENSIONS, extensions = setOf("pdf", "epub")).describe(),
        )
    }

    @Test
    fun `an index with a clock frequency is due when its period has passed`() {
        val daily = IndexState(builtAt = 0L, entries = 10, frequency = IndexFrequency.DAILY)
        val built = daily.copy(builtAt = 1_000_000L)

        assertTrue("nothing built yet is always due", daily.due(1_000_000L))
        assertFalse(built.due(1_000_000L + 60_000L))
        assertTrue(built.due(1_000_000L + IndexFrequency.DAILY.millis))
    }

    @Test
    fun `an index that only runs when asked or on opening is never due by the clock`() {
        val manual = IndexState(builtAt = 1L, frequency = IndexFrequency.MANUAL)
        val onOpen = IndexState(builtAt = 1L, frequency = IndexFrequency.ON_OPEN)

        assertFalse(manual.due(Long.MAX_VALUE / 2))
        assertFalse(onOpen.due(Long.MAX_VALUE / 2))
    }

    @Test
    fun `the line above the results says how old the index is`() {
        val now = 10L * 24L * 60L * 60L * 1000L
        val hour = 60L * 60L * 1000L

        assertEquals("No index yet", IndexState().describe(now))
        assertEquals("42 items, built a moment ago", IndexState(builtAt = now - 1000L, entries = 42).describe(now))
        assertEquals("42 items, built 2 hours ago", IndexState(builtAt = now - 2 * hour, entries = 42).describe(now))
        assertEquals("7 items, built 3 days ago", IndexState(builtAt = now - 3 * 24 * hour, entries = 7).describe(now))
    }

    @Test
    fun `a hit that is gone says so instead of opening into an error`() {
        assertEquals("Still there", IndexRevalidation.verdict(true))
        assertTrue(IndexRevalidation.verdict(false).contains("Gone"))
    }

    @Test
    fun `each search mode names itself, because the results have to say which ran`() {
        assertEquals("Live scan", SearchMode.LIVE.label)
        assertEquals("Index", SearchMode.INDEX.label)
    }
}
