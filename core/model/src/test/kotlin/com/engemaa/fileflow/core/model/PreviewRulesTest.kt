package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewRulesTest {

    @Test
    fun `pictures are pictures`() {
        assertEquals(PreviewKind.IMAGE, PreviewRules.kindFor("photo.jpg"))
        assertEquals(PreviewKind.IMAGE, PreviewRules.kindFor("SHOT.PNG"))
        assertEquals(PreviewKind.ARCHIVE, PreviewRules.kindFor("backup.zip"))
        assertEquals(PreviewKind.ARCHIVE, PreviewRules.kindFor("Photos.7Z"))
    }

    @Test
    fun `text files are text, whatever their language`() {
        assertEquals(PreviewKind.TEXT, PreviewRules.kindFor("notes.md"))
        assertEquals(PreviewKind.TEXT, PreviewRules.kindFor("build.gradle.kts"))
        assertEquals(PreviewKind.TEXT, PreviewRules.kindFor("data.json"))
    }

    @Test
    fun `everything else is not previewed in the app`() {
        assertEquals(PreviewKind.NONE, PreviewRules.kindFor("video.mp4"))
        assertEquals(PreviewKind.NONE, PreviewRules.kindFor("Photos", isDirectory = true))
    }

    @Test
    fun `a huge picture is not decoded`() {
        assertTrue(PreviewRules.fitsImageLimit(1024L))
        assertTrue(PreviewRules.fitsImageLimit(null))
        assertFalse(PreviewRules.fitsImageLimit(PreviewRules.MAX_IMAGE_BYTES + 1))
    }
}
