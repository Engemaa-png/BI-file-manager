package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchRenameTest {

    private fun file(name: String, directory: Boolean = false) = StorageFile(
        id = "id-" + name,
        name = name,
        parentId = "root",
        isDirectory = directory,
        size = null,
        modifiedAt = null,
        mimeType = null,
        providerId = "filesystem",
    )

    @Test
    fun `name and extension placeholders keep the extension`() {
        val steps = BatchRename.plan(listOf(file("holiday.png")), "trip {name}").steps

        assertEquals("trip holiday.png", steps.single().newName)
        assertNull(steps.single().problem)
    }

    @Test
    fun `the counter starts where it is told and is padded`() {
        val steps = BatchRename.plan(
            files = listOf(file("a.txt"), file("b.txt")),
            pattern = "note {n}",
            start = 7,
            padding = 3,
        ).steps

        assertEquals(listOf("note 007.txt", "note 008.txt"), steps.map { it.newName })
    }

    @Test
    fun `a pattern without the extension placeholder keeps the extension once`() {
        val steps = BatchRename.plan(listOf(file("report.md")), "{name} {n}").steps

        assertEquals("report 1.md", steps.single().newName)
    }

    @Test
    fun `the extension placeholder can be dropped`() {
        val steps = BatchRename.plan(listOf(file("report.md")), "{name} {n}.{ext}").steps

        assertEquals("report 1.md", steps.single().newName)
    }

    @Test
    fun `a folder keeps its name as it is`() {
        val steps = BatchRename.plan(listOf(file("Photos", directory = true)), "album {n}").steps

        assertEquals("album 1", steps.single().newName)
    }

    @Test
    fun `two files asking for one name are both refused`() {
        val steps = BatchRename.plan(listOf(file("a.txt"), file("b.txt")), "same").steps

        assertEquals(2, steps.count { it.problem != null })
        assertFalse(BatchRename.canApply(steps))
    }

    @Test
    fun `a pattern that leaves nothing is refused`() {
        val steps = BatchRename.plan(listOf(file("a.txt")), "   ").steps

        assertTrue(steps.single().problem != null)
        assertFalse(BatchRename.canApply(steps))
    }

    @Test
    fun `a pattern with a slash is refused`() {
        val steps = BatchRename.plan(listOf(file("a.txt")), "folder/{name}").steps

        assertTrue(steps.single().problem != null)
    }

    @Test
    fun `only names that change are listed as changes`() {
        val steps = BatchRename.plan(listOf(file("same.txt")), "{name}").steps

        assertTrue(BatchRename.changes(steps).isEmpty())
    }
}
