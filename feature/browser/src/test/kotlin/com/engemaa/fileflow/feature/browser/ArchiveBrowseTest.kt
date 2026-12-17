package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.feature.browser.dialogs.ArchiveBrowse
import com.engemaa.fileflow.feature.browser.dialogs.PreviewEntry
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Walking inside an archive.
 *
 * He said the preview of a compressed file only showed the names inside, where it should let
 * him go in like a folder. These are the rows of one folder inside an archive: the folders
 * first, then the files, and nothing from deeper down until he opens the folder on the way.
 */
class ArchiveBrowseTest {

    private fun file(path: String, size: Long = 10L) = PreviewEntry(path = path, size = size, isDirectory = false)
    private fun dir(path: String) = PreviewEntry(path = path, size = 0L, isDirectory = true)

    // A zip usually lists files only; the folder rows are there to prove they are not needed.
    private val entries = listOf(
        file("notes.txt"),
        file("photos/b.png"),
        file("photos/2024/a.jpg"),
        dir("photos/"),
        dir("photos/2024/"),
        file("zed.txt"),
    )

    @Test
    fun `the top of the archive shows its folders and its own files`() {
        val here = ArchiveBrowse.at(entries, "")
        assertEquals(listOf("photos"), here.folders)
        assertEquals(listOf("notes.txt", "zed.txt"), here.files.map { ArchiveBrowse.nameOf(it.path) })
    }

    @Test
    fun `a folder shows what is inside it and not what is deeper`() {
        val here = ArchiveBrowse.at(entries, "photos")
        assertEquals(listOf("2024"), here.folders)
        assertEquals(listOf("b.png"), here.files.map { ArchiveBrowse.nameOf(it.path) })
    }

    @Test
    fun `the deepest folder shows its files`() {
        val here = ArchiveBrowse.at(entries, "photos/2024")
        assertEquals(emptyList<String>(), here.folders)
        assertEquals(listOf("a.jpg"), here.files.map { ArchiveBrowse.nameOf(it.path) })
    }

    @Test
    fun `going up stops at the top of the archive`() {
        assertEquals("photos", ArchiveBrowse.parentOf("photos/2024"))
        assertEquals("", ArchiveBrowse.parentOf("photos"))
        assertEquals("", ArchiveBrowse.parentOf(""))
        assertEquals(listOf("photos", "2024"), ArchiveBrowse.trail("photos/2024"))
        assertEquals(emptyList<String>(), ArchiveBrowse.trail(""))
    }
}
