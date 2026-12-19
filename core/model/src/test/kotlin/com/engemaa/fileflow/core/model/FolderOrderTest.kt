package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Where folders sit, which he now chooses in Settings.
 *
 * Three orders, one list: folders above the files, files above the folders, or both mixed in
 * whatever order the sort gives them.
 */
class FolderOrderTest {

    private fun file(name: String, directory: Boolean = false) = StorageFile(
        id = name,
        name = name,
        parentId = "root",
        isDirectory = directory,
        size = if (directory) null else 10L,
        modifiedAt = 0L,
        mimeType = if (directory) "inode/directory" else "text/plain",
        providerId = "device",
    )

    private val items = listOf(
        file("b.txt"),
        file("Music", directory = true),
        file("a.txt"),
        file("Photos", directory = true),
    )

    @Test
    fun `folders above the files by name`() {
        val sorted = FileSorter.sort(items, SortSpec(field = SortField.NAME))
        assertEquals(listOf("Music", "Photos", "a.txt", "b.txt"), sorted.map { it.name })
    }

    @Test
    fun `files above the folders, each group still sorted`() {
        val sorted = FileSorter.sort(
            items,
            SortSpec(field = SortField.NAME, folders = FolderOrder.FILES_FIRST),
        )
        assertEquals(listOf("a.txt", "b.txt", "Music", "Photos"), sorted.map { it.name })
    }

    @Test
    fun `mixed, so a folder sits where its name puts it`() {
        val sorted = FileSorter.sort(
            items,
            SortSpec(field = SortField.NAME, folders = FolderOrder.MIXED),
        )
        assertEquals(listOf("a.txt", "b.txt", "Music", "Photos"), sorted.map { it.name })
        val withAnEarlyFolder = listOf(file("Aaa", directory = true), file("b.txt"))
        assertEquals(
            listOf("Aaa", "b.txt"),
            FileSorter.sort(
                withAnEarlyFolder,
                SortSpec(field = SortField.NAME, folders = FolderOrder.MIXED),
            ).map { it.name },
        )
    }

    @Test
    fun `the choice survives a direction change`() {
        val sorted = FileSorter.sort(
            items,
            SortSpec(
                field = SortField.NAME,
                direction = SortDirection.DESCENDING,
                folders = FolderOrder.FILES_FIRST,
            ),
        )
        assertEquals(listOf("b.txt", "a.txt", "Photos", "Music"), sorted.map { it.name })
    }
}
