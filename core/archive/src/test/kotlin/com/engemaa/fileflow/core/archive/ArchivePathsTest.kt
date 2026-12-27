package com.engemaa.fileflow.core.archive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchivePathsTest {

    @Test
    fun `plain paths are kept`() {
        assertEquals("notes.txt", ArchivePaths.sanitizeOrNull("notes.txt"))
        assertEquals("docs/report.pdf", ArchivePaths.sanitizeOrNull("docs/report.pdf"))
        assertEquals("docs/report.pdf", ArchivePaths.sanitizeOrNull("./docs/report.pdf"))
        assertEquals("docs/report.pdf", ArchivePaths.sanitizeOrNull("docs//report.pdf"))
    }

    @Test
    fun `traversal and absolute paths are rejected`() {
        assertNull(ArchivePaths.sanitizeOrNull("../secret.txt"))
        assertNull(ArchivePaths.sanitizeOrNull("docs/../../secret.txt"))
        assertNull(ArchivePaths.sanitizeOrNull("/etc/passwd"))
        assertNull(ArchivePaths.sanitizeOrNull("C:/Windows/system32"))
        assertNull(ArchivePaths.sanitizeOrNull(""))
        assertNull(ArchivePaths.sanitizeOrNull("./"))
    }

    @Test
    fun `windows separators are treated as separators`() {
        val backslash = 92.toChar()
        assertEquals("docs/report.pdf", ArchivePaths.sanitizeOrNull("docs" + backslash + "report.pdf"))
        assertNull(ArchivePaths.sanitizeOrNull(".." + backslash + "secret.txt"))
    }

    @Test
    fun `a folder counts as selected when something inside it is selected`() {
        assertTrue(ArchivePaths.isSelectedFolder("docs", setOf("docs/report.pdf")))
        assertFalse(ArchivePaths.isSelectedFolder("docs", setOf("other/report.pdf")))
    }

    @Test
    fun `a path that steps out and comes back is judged by where it lands`() {
        // "a/../b" is the same file as "b", so it is inside the folder and is written.
        assertEquals("b", ArchivePaths.sanitizeOrNull("a/../b"))
        assertFalse(ArchivePaths.isDangerous("a/../b"))
    }

    @Test
    fun `a path that climbs above the folder escapes however it is spelled`() {
        listOf(
            "../x",
            "a/../../x",
            "a/b/../../../x",
            "a\\..\\..\\x",
            "/etc/passwd",
            "C:/Windows/x",
            "./../x",
        ).forEach { name ->
            assertTrue(name, ArchivePaths.isDangerous(name))
            assertEquals(name, null, ArchivePaths.sanitizeOrNull(name))
        }
    }

    @Test
    fun `a name that resolves to nothing is useless but not an attack`() {
        listOf("", ".", "./", "a/..").forEach { name ->
            assertFalse(name, ArchivePaths.isDangerous(name))
            assertEquals(name, null, ArchivePaths.sanitizeOrNull(name))
        }
    }
}
