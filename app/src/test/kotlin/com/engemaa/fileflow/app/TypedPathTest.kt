package com.engemaa.fileflow.app

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Reading a folder path someone typed.
 *
 * The rules here decide whether the app opens a folder or refuses, so they are tested as
 * rules rather than by tapping: what a full path looks like, what a trailing slash means, and
 * what "~" stands for.
 */
class TypedPathTest {

    private val home = "/storage/emulated/0"

    private fun check(
        typed: String,
        here: Set<String> = emptySet(),
        files: Set<String> = emptySet(),
    ) = TypedPath.check(
        typed = typed,
        home = home,
        exists = { candidate -> candidate in here || candidate in files },
        isDirectory = { candidate -> candidate in here },
    )

    @Test
    fun `a full path to a folder is the one it opens`() {
        assertEquals(TypedPathResult.OK, check("/storage/emulated/0/DCIM", here = setOf("/storage/emulated/0/DCIM")))
    }

    @Test
    fun `a trailing slash is the same folder, not a different one`() {
        assertEquals("/storage/emulated/0/DCIM", TypedPath.normalise("/storage/emulated/0/DCIM/", home))
        assertEquals("/storage/emulated/0", TypedPath.normalise("/storage/emulated/0///", home))
        // The root is still the root.
        assertEquals("/", TypedPath.normalise("/", home))
    }

    @Test
    fun `a tilde stands for the storage the app opens at`() {
        assertEquals("/storage/emulated/0/DCIM", TypedPath.normalise("~/DCIM", home))
        // With nowhere to expand to, it is not a path the app can use.
        assertEquals(TypedPathResult.NOT_ABSOLUTE, TypedPath.check("~/DCIM", null, { true }, { true }))
    }

    @Test
    fun `what is typed is trimmed before it is judged`() {
        assertEquals("/storage/emulated/0/DCIM", TypedPath.normalise("  /storage/emulated/0/DCIM  ", home))
    }

    @Test
    fun `nothing typed is nothing to open`() {
        assertEquals(TypedPathResult.EMPTY, check(""))
        assertEquals(TypedPathResult.EMPTY, check("   "))
    }

    @Test
    fun `a path that does not start at the root is not a path`() {
        assertEquals(TypedPathResult.NOT_ABSOLUTE, check("DCIM/Camera"))
        assertEquals(TypedPathResult.NOT_ABSOLUTE, check("storage/emulated/0"))
    }

    @Test
    fun `a path that is not there says so instead of opening something else`() {
        assertEquals(TypedPathResult.NOT_FOUND, check("/storage/emulated/0/Nope", here = setOf("/storage/emulated/0")))
    }

    @Test
    fun `a file is not a folder to open`() {
        assertEquals(
            TypedPathResult.NOT_A_FOLDER,
            check("/storage/emulated/0/note.txt", files = setOf("/storage/emulated/0/note.txt")),
        )
    }

    @Test
    fun `the line under the field is different for each answer`() {
        val lines = TypedPathResult.entries.map { TypedPath.message(it, "/storage/emulated/0/DCIM") }
        assertEquals(lines.size, lines.toSet().size)
    }

    @Test
    fun `the folder's name is what the trail and the tab say`() {
        assertEquals("DCIM", TypedPath.folderName("/storage/emulated/0/DCIM"))
        assertEquals("DCIM", TypedPath.folderName("/storage/emulated/0/DCIM/"))
        // A root has no last name, so it says itself rather than nothing.
        assertEquals("/", TypedPath.folderName("/"))
    }
}
