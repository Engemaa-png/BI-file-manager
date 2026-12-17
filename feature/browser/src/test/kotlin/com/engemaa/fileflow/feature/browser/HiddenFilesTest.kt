package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.model.StorageFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.feature.browser.list.isHiddenName
import com.engemaa.fileflow.feature.browser.list.visibleFiles

/**
 * Which files belong on screen when the dot files are hidden.
 *
 * They are in the folder either way, so this is only about what he sees, and it has to be
 * the same answer everywhere the list is read: the count, the selection and the actions.
 */
class HiddenFilesTest {

    private fun file(name: String, directory: Boolean = false) = StorageFile(
        id = "root/" + name,
        name = name,
        parentId = "root",
        isDirectory = directory,
        size = if (directory) null else 1L,
        modifiedAt = null,
        mimeType = null,
        providerId = "test",
    )

    @Test
    fun `a name that starts with a dot is hidden`() {
        assertTrue(isHiddenName(".nomedia"))
        assertTrue(isHiddenName(".thumbnails"))
        assertTrue(isHiddenName(".config"))
    }

    @Test
    fun `an ordinary name is not`() {
        assertFalse(isHiddenName("note.txt"))
        assertFalse(isHiddenName("Photos"))
        assertFalse(isHiddenName("a.b.txt"))
    }

    @Test
    fun `the two folder links are never hidden and never a dot file`() {
        assertFalse(isHiddenName("."))
        assertFalse(isHiddenName(".."))
    }

    @Test
    fun `hidden files are left out of the list, folders included`() {
        val files = listOf(file(".nomedia"), file("note.txt"), file(".thumbnails", directory = true))
        val shown = visibleFiles(files, showHidden = false)
        assertEquals(listOf("note.txt"), shown.map { it.name })
    }

    @Test
    fun `asking for them puts every one back, in the order it came`() {
        val files = listOf(file(".nomedia"), file("note.txt"), file(".thumbnails", directory = true))
        val shown = visibleFiles(files, showHidden = true)
        assertEquals(listOf(".nomedia", "note.txt", ".thumbnails"), shown.map { it.name })
    }
}
