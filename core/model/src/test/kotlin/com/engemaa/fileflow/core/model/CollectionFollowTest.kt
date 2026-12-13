package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A pointer follows its file.
 *
 * A collection is a claim about where a file is, so when the file is moved or
 * renamed the pointer has to move with it rather than turn into a row that says the
 * file has gone.
 */
class CollectionFollowTest {

    private val entry = CollectionEntry(
        providerId = "filesystem",
        fileId = "/storage/emulated/0/Download/report.pdf",
        name = "report.pdf",
        isDirectory = false,
    )
    private val other = entry.copy(fileId = "/storage/emulated/0/Download/notes.txt", name = "notes.txt")
    private val collection = Collection(id = "c1", name = "Reading", entries = listOf(entry, other))

    @Test
    fun aMovedFileKeepsItsPlaceInTheCollection() {
        val moved = CollectionRules.withFollowedEntry(
            collection = collection,
            providerId = entry.providerId,
            fileId = entry.fileId,
            newFileId = "/storage/emulated/0/Documents/report.pdf",
            newName = "report.pdf",
        )

        assertEquals(2, moved.entries.size)
        assertEquals("/storage/emulated/0/Documents/report.pdf", moved.entries[0].fileId)
        assertEquals(other, moved.entries[1])
    }

    @Test
    fun aRenameChangesTheNameTheCollectionShows() {
        val renamed = CollectionRules.withFollowedEntry(
            collection = collection,
            providerId = entry.providerId,
            fileId = entry.fileId,
            newFileId = entry.fileId,
            newName = "report 2026.pdf",
        )

        assertEquals("report 2026.pdf", renamed.entries[0].name)
    }

    @Test
    fun aFileNobodyHoldsChangesNothing() {
        val untouched = CollectionRules.withFollowedEntry(
            collection = collection,
            providerId = entry.providerId,
            fileId = "/storage/emulated/0/elsewhere.bin",
            newFileId = "/storage/emulated/0/other.bin",
            newName = "other.bin",
        )

        assertEquals(collection, untouched)
    }
}
