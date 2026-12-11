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
}
