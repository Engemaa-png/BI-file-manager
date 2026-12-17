package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.model.SearchSummary
import com.engemaa.fileflow.core.index.IndexEntry
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexState
import com.engemaa.fileflow.core.index.SearchMode
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.operations.SearchHit
import com.engemaa.fileflow.core.operations.SearchOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.feature.browser.ports.asSearchHit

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

    private fun group(id: String, name: String, builtAt: Long = 1L) =
        IndexGroup(id = id, name = name, state = IndexState(builtAt = builtAt, entries = 10))

    @Test
    fun theChoiceNeedsAnIndexThatWasBuilt() {
        assertFalse(BrowserUiState().indexesAvailable)
        assertFalse(BrowserUiState(indexGroups = listOf(IndexGroup(id = "a", name = "Never"))).indexesAvailable)
        assertTrue(BrowserUiState(indexGroups = listOf(group("a", "Python"))).indexesAvailable)
    }

    @Test
    fun aLiveScanStillCountsWhatItWalked() {
        val state = BrowserUiState(
            searchMode = SearchMode.SMART,
            searchOutcome = SearchOutcome("notes", listOf(hit("notes.txt")), 42, false),
        )
        assertEquals(SearchSummary.LiveScan(hits = 1, scanned = 42), state.searchSummary)
    }

    @Test
    fun aSmartScanCountsMatchesAcrossTheIndexes() {
        val groups = listOf(group("a", "Python"), group("b", "Folders"))
        val state = BrowserUiState(
            searchMode = SearchMode.SMART,
            indexGroups = groups,
            searchGroupsAsked = 2,
            searchOutcome = SearchOutcome("notes", listOf(hit("notes.txt")), 42_000, false),
        )
        assertEquals(SearchSummary.FromIndexes(hits = 1, asked = 2), state.searchSummary)

        val none = state.copy(searchOutcome = SearchOutcome("x", emptyList(), 42_000, false))
        assertEquals(SearchSummary.FromIndexes(hits = 0, asked = 2), none.searchSummary)
    }

    @Test
    fun aScanInsideOneIndexNamesIt() {
        val groups = listOf(group("a", "Python"), group("b", "Folders"))
        val state = BrowserUiState(
            searchMode = SearchMode.IN_GROUP,
            indexGroups = groups,
            searchGroupId = "b",
            searchGroupsAsked = 1,
            searchOutcome = SearchOutcome("x", listOf(hit("a"), hit("b")), 42_000, false),
        )
        assertEquals(SearchSummary.FromGroup(hits = 2, groupName = "Folders"), state.searchSummary)
    }

    @Test
    fun aSmartScanThatFellBackCountsTheScan() {
        val state = BrowserUiState(
            searchMode = SearchMode.SMART,
            indexGroups = listOf(group("a", "Python")),
            searchFellBack = true,
            searchOutcome = SearchOutcome("x", listOf(hit("a")), 42, false),
        )
        assertEquals(SearchSummary.LiveScan(hits = 1, scanned = 42), state.searchSummary)
    }

    @Test
    fun theListKnowsWhenItIsShowingACollection() {
        val collection = com.engemaa.fileflow.core.model.Collection(id = "c1", name = "Reading")
        val inPlace = BrowserUiState(
            collections = listOf(collection),
            collectionPlaceId = "c1",
        )

        assertTrue(inPlace.inCollectionPlace)
        assertEquals("Reading", inPlace.collectionPlace?.name)
        assertFalse(BrowserUiState(collections = listOf(collection)).inCollectionPlace)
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
