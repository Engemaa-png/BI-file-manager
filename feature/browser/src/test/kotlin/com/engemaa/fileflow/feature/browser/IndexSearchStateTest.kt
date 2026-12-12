package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.index.IndexEntry
import com.engemaa.fileflow.core.index.IndexState
import com.engemaa.fileflow.core.index.SearchMode
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.operations.SearchHit
import com.engemaa.fileflow.core.operations.SearchOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the results say about where they came from.
 *
 * A live scan and an index are two different promises: one is the disk at this
 * moment, the other is a picture that has an age. The count line has to tell them
 * apart, and the choice has to stay away until there is an index to read.
 */
class IndexSearchStateTest {

    private fun hit(name: String) = SearchHit(
        file = StorageFile(
            id = "id-" + name,
            name = name,
            parentId = "folder",
            isDirectory = false,
            size = 1,
            modifiedAt = 0,
            mimeType = null,
            providerId = "test",
        ),
        folderPath = "Docs",
    )

    @Test
    fun noIndexMeansNoChoice() {
        assertFalse(BrowserUiState().indexAvailable)
        assertFalse(BrowserUiState(indexState = IndexState()).indexAvailable)
        assertTrue(BrowserUiState(indexState = IndexState(builtAt = 1L, entries = 3)).indexAvailable)
    }

    @Test
    fun aLiveScanStillCountsWhatItWalked() {
        val state = BrowserUiState(
            searchMode = SearchMode.LIVE,
            searchOutcome = SearchOutcome("notes", listOf(hit("notes.txt")), 42, false),
        )
        assertEquals("1 matches in 42 items", state.searchSummary)
    }

    @Test
    fun anIndexOnlyCountsTheMatches() {
        val state = BrowserUiState(
            searchMode = SearchMode.INDEX,
            searchOutcome = SearchOutcome("notes", listOf(hit("notes.txt")), 42_000, false),
        )
        assertEquals("1 match in the index", state.searchSummary)

        val none = state.copy(searchOutcome = SearchOutcome("x", emptyList(), 42_000, false))
        assertEquals("No matches in the index", none.searchSummary)

        val two = state.copy(
            searchOutcome = SearchOutcome("x", listOf(hit("a"), hit("b")), 42_000, false),
        )
        assertEquals("2 matches in the index", two.searchSummary)
    }

    @Test
    fun anIndexRowBecomesAResultWithItsFolder() {
        val entry = IndexEntry(
            fileId = "f1",
            providerId = "test",
            name = "report.pdf",
            folderId = "docs",
            path = "Docs/2026/report.pdf",
            isDirectory = false,
            sizeBytes = 900L,
            modifiedAt = 12L,
        )

        val result = entry.asSearchHit()

        assertEquals("report.pdf", result.file.name)
        assertEquals("docs", result.file.parentId)
        assertEquals("Docs/2026", result.folderPath)
        assertEquals(900L, result.file.size)
        assertEquals(12L, result.file.modifiedAt)
    }
}
