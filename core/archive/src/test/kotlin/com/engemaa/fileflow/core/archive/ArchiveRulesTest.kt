package com.engemaa.fileflow.core.archive

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveRulesTest {

    private fun sourceOf(path: String, content: String) = object : ZipSource {
        override val path: String = path
        override fun open(): InputStream = ByteArrayInputStream(content.toByteArray())
    }

    @Test
    fun `pictures, video and packed things are already compressed`() {
        listOf("a/photo.JPG", "clip.mp4", "song.flac", "old.zip", "app.apk").forEach {
            assertTrue(it, ArchiveRules.isAlreadyCompressed(it))
        }
        listOf("notes.txt", "main.kt", "report.pdf", "noextension").forEach {
            assertFalse(it, ArchiveRules.isAlreadyCompressed(it))
        }
    }

    @Test
    fun `an exception pattern matches by name, ignoring case`() {
        assertTrue(ArchiveRules.matches(listOf("*.tmp"), "build.tmp"))
        assertTrue(ArchiveRules.matches(listOf("*.TMP"), "build.tmp"))
        assertFalse(ArchiveRules.matches(listOf("*.tmp"), "build.txt"))
    }

    @Test
    fun `a pattern with no wildcard matches the whole name`() {
        assertTrue(ArchiveRules.matches(listOf("notes.txt"), "notes.txt"))
        assertFalse(ArchiveRules.matches(listOf("notes.txt"), "old-notes.txt"))
    }

    @Test
    fun `a question mark matches one character`() {
        assertTrue(ArchiveRules.matches(listOf("photo?.jpg"), "photo1.jpg"))
        assertFalse(ArchiveRules.matches(listOf("photo?.jpg"), "photo10.jpg"))
    }

    @Test
    fun `a dot in a pattern is a dot and not any character`() {
        assertFalse(ArchiveRules.matches(listOf("a.txt"), "axtxt"))
    }

    @Test
    fun `store really stores, so the entry does not shrink`() {
        val text = "the cat sat on the mat ".repeat(500)
        val archive = ByteArrayOutputStream()
        ZipCreator().create(
            archive,
            listOf(sourceOf("notes.txt", text)),
            level = CompressionLevel.STORE,
        )

        val entries = ZipArchiveReader().list(ByteArrayInputStream(archive.toByteArray()))
        assertEquals(1, entries.size)
        // Deflate at level 0 wraps the bytes without compressing them, so the packed size is
        // the whole text plus a little framing, never less than it.
        assertTrue(entries.first().compressedSize >= text.toByteArray().size.toLong())
    }

    @Test
    fun `maximum really packs, so repeated text comes out far smaller`() {
        val text = "the cat sat on the mat ".repeat(500)
        val archive = ByteArrayOutputStream()
        ZipCreator().create(
            archive,
            listOf(sourceOf("notes.txt", text)),
            level = CompressionLevel.MAXIMUM,
        )

        val entries = ZipArchiveReader().list(ByteArrayInputStream(archive.toByteArray()))
        assertTrue(entries.first().compressedSize < text.toByteArray().size / 4)
    }
}
