package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MimeTypesTest {

    @Test
    fun `known extensions map to their type`() {
        assertEquals("text/plain", MimeTypes.forFileName("notes.txt"))
        assertEquals("text/markdown", MimeTypes.forFileName("README.md"))
        assertEquals("application/json", MimeTypes.forFileName("data.json"))
    }

    @Test
    fun `the extension is matched whatever its case`() {
        assertEquals("text/plain", MimeTypes.forFileName("NOTES.TXT"))
        assertEquals("image/png", MimeTypes.forFileName("shot.PNG"))
    }

    @Test
    fun `a name with no extension is text`() {
        assertEquals(MimeTypes.TEXT, MimeTypes.forFileName("notes"))
        assertEquals(MimeTypes.TEXT, MimeTypes.forFileName(".hidden"))
    }

    @Test
    fun `an unknown extension has no type, so the provider decides`() {
        assertNull(MimeTypes.forFileName("archive.xyz"))
    }
}
