package com.engemaa.fileflow.core.archive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArchiveDefaultsTest {

    @Test
    fun `an archive is a plain zip in a folder until he says otherwise`() {
        val defaults = ArchiveDefaults()

        assertEquals(ArchiveType.ZIP, defaults.type)
        assertEquals(CompressionLevel.NORMAL, defaults.level)
        assertEquals(true, defaults.wrapInFolder)
        assertNull(defaults.splitBytes)
        assertEquals(emptyList<String>(), defaults.exceptions)
        assertEquals("", defaults.name)
    }

    @Test
    fun `exceptions are trimmed, blank lines dropped and repeats removed`() {
        val cleaned = ArchiveDefaults(
            exceptions = listOf("  *.tmp ", "", "*.tmp", "   ", ".nomedia"),
        ).cleanExceptions()

        assertEquals(listOf("*.tmp", ".nomedia"), cleaned.exceptions)
    }

    @Test
    fun `an exception is kept as a pattern and never rewritten`() {
        // "*.tmp" is a pattern, not a path: turning it into "/.tmp" or dropping the star
        // would be inventing a rule he did not ask for.
        val cleaned = ArchiveDefaults(exceptions = listOf("*.tmp")).cleanExceptions()

        assertEquals(listOf("*.tmp"), cleaned.exceptions)
    }
}
