package com.engemaa.fileflow.app

import com.engemaa.fileflow.app.data.TextDocuments
import com.engemaa.fileflow.app.screens.TextFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which files the editor opens, and how their bytes become text.
 *
 * The app is registered with Android for text, so this is the rule that decides whether a
 * file he tapped lands in the editor or is handed to another app.
 */
class TextFilesTest {

    @Test
    fun `a txt or md file is opened in the editor`() {
        assertTrue(TextFiles.wants("notes.txt"))
        assertTrue(TextFiles.wants("README.md"))
        assertTrue(TextFiles.wants("letter.MD"))
        assertTrue(TextFiles.wants("ideas.markdown"))
        assertTrue(TextFiles.wants("settings.json"))
    }

    @Test
    fun `something that is not text is left to another app`() {
        assertFalse(TextFiles.wants("photo.jpg"))
        assertFalse(TextFiles.wants("archive.zip"))
        assertFalse(TextFiles.wants("song.mp3"))
        assertFalse(TextFiles.wants(null))
    }

    @Test
    fun `a provider that says the type is worth believing`() {
        assertTrue(TextFiles.wants("no-extension", "text/plain"))
        assertTrue(TextFiles.wants("something", "text/markdown"))
        assertFalse(TextFiles.wants("something", "image/png"))
    }

    @Test
    fun `the type written back matches the file`() {
        assertEquals("text/markdown", TextFiles.mimeFor("notes.md"))
        assertEquals("text/plain", TextFiles.mimeFor("notes.txt"))
        assertEquals("text/plain", TextFiles.mimeFor("notes"))
    }

    @Test
    fun `a byte-order mark is dropped instead of sitting in front of the first line`() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            "hello".toByteArray(Charsets.UTF_8)
        assertEquals("hello", TextDocuments.decode(bytes))
    }

    @Test
    fun `bytes that are not valid utf-8 are shown rather than refused`() {
        val bytes = byteArrayOf('a'.code.toByte(), 0xC3.toByte(), 'b'.code.toByte())
        val text = TextDocuments.decode(bytes)
        assertTrue("the readable part survives", text.startsWith("a"))
        assertTrue("the rest of the line survives", text.endsWith("b"))
    }

    @Test
    fun `arabic text comes back exactly as it went in`() {
        val original = "الملف ده فيه كتابة عربي\nوسطر تاني"
        assertEquals(original, TextDocuments.decode(original.toByteArray(Charsets.UTF_8)))
    }
}
