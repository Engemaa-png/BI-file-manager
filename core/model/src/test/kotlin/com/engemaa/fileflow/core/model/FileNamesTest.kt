package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileNamesTest {

    @Test
    fun `plain names are valid`() {
        assertTrue(FileNames.isValid("notes.txt"))
        assertTrue(FileNames.isValid("My Folder"))
    }

    @Test
    fun `separators and empty names are rejected`() {
        assertFalse(FileNames.isValid(""))
        assertFalse(FileNames.isValid("   "))
        assertFalse(FileNames.isValid("a/b"))
        assertFalse(FileNames.isValid("a" + 92.toChar() + "b"))
        assertFalse(FileNames.isValid("."))
        assertFalse(FileNames.isValid(".."))
        assertFalse(FileNames.isValid("tab\there"))
    }

    @Test
    fun `names longer than the limit are rejected`() {
        assertFalse(FileNames.isValid("a".repeat(FileNames.MAX_LENGTH + 1)))
        assertTrue(FileNames.isValid("a".repeat(FileNames.MAX_LENGTH)))
    }

    @Test
    fun `extension and base name are split on the last dot`() {
        assertEquals("gz", FileNames.extensionOf("archive.tar.gz"))
        assertEquals("archive.tar", FileNames.baseName("archive.tar.gz"))
        assertEquals("", FileNames.extensionOf("README"))
        assertEquals("", FileNames.extensionOf(".gitignore"))
        assertEquals(".gitignore", FileNames.baseName(".gitignore"))
        assertEquals("", FileNames.extensionOf("folder.txt", isDirectory = true))
    }

    @Test
    fun `suffix keeps the extension`() {
        assertEquals("notes (1).txt", FileNames.withSuffix("notes.txt", 1))
        assertEquals("folder (2)", FileNames.withSuffix("folder", 2, isDirectory = true))
        assertEquals(".gitignore (1)", FileNames.withSuffix(".gitignore", 1))
    }

    @Test
    fun `unique name skips names already taken`() {
        val taken = setOf("report.pdf", "report (1).pdf", "Report (2).PDF")
        assertEquals("report (3).pdf", FileNames.uniqueName("report.pdf", taken))
        assertEquals("other.txt", FileNames.uniqueName("other.txt", taken))
    }
}
