package com.engemaa.fileflow.core.archive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveCharsetTest {

    @Test
    fun `an unknown or missing name falls back to UTF-8`() {
        assertEquals(ArchiveCharset.UTF8, ArchiveCharset.ofName(null))
        assertEquals(ArchiveCharset.UTF8, ArchiveCharset.ofName("NOT_A_CHARSET"))
    }

    @Test
    fun `a stored name is read back as the same choice`() {
        assertEquals(ArchiveCharset.WINDOWS_1251, ArchiveCharset.ofName("WINDOWS_1251"))
    }

    @Test
    fun `every offered choice can be produced on this phone`() {
        val usable = ArchiveCharset.usable()
        assertTrue(usable.contains(ArchiveCharset.UTF8))
        usable.forEach { charset ->
            assertTrue(charset.charsetOrNull() != null)
        }
    }

    @Test
    fun `a name that was read in the wrong charset is spotted`() {
        assertTrue(ArchiveCharset.looksMisread("caf\uFFFD.txt"))
        // A byte in the control range is what a DOS name turns into when it is taken as UTF-8.
        assertTrue(ArchiveCharset.looksMisread("caf\u008E.txt"))
        assertFalse(ArchiveCharset.looksMisread("holiday-photos.txt"))
    }
}
